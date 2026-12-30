package com.flowmatic.flowmatic_back.security;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.http.HttpMethod;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Answers 429 when a request to one given endpoint exceeds its {@link RateLimiter}. Endpoints are matched with
 * Spring's path patterns (decoded segments), like routing: a percent-encoded URL cannot slip past a limit.
 */
public class RateLimitFilter extends OncePerRequestFilter {

  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final AtomicInteger INSTANCES = new AtomicInteger();

  private static final PathPatternRequestMatcher.Builder PATHS = PathPatternRequestMatcher.withDefaults();
  /** Also used by the login filter, so the URL that checks a password is exactly the URL that is limited. */
  static final RequestMatcher LOGIN = PATHS.matcher(HttpMethod.POST, "/api/auth/login");

  /** One limiter plus how to derive its key from a request. */
  private record Rule(RateLimiter limiter, Function<HttpServletRequest, String> keyFn) { }

  private final RequestMatcher endpoint;
  private final Long retryAfterSeconds; // null: no Retry-After header
  private final boolean keyNeedsBody;
  private final List<Rule> rules;
  private final String alreadyFiltered = RateLimitFilter.class.getName() + "." + INSTANCES.incrementAndGet();

  private RateLimitFilter(RequestMatcher endpoint, boolean keyNeedsBody, Rule... rules) {
    this(endpoint, null, keyNeedsBody, rules);
  }

  private RateLimitFilter(RequestMatcher endpoint, Long retryAfterSeconds, boolean keyNeedsBody, Rule... rules) {
    this.endpoint = endpoint;
    this.retryAfterSeconds = retryAfterSeconds;
    this.keyNeedsBody = keyNeedsBody;
    this.rules = List.of(rules);
  }

  // The default attribute name is per filter class, so several instances in one chain would skip each other.
  @Override
  protected String getAlreadyFilteredAttributeName() {
    return alreadyFiltered;
  }

  public static RateLimitFilter forRegistration(RateLimiter limiter) {
    return new RateLimitFilter(PATHS.matcher(HttpMethod.POST, "/api/auth/register"), false, new Rule(limiter, RateLimitFilter::clientIp));
  }

  /**
   * Two limits: IP + email (one attacker cannot brute-force an account, one office NAT is not locked out)
   * and IP alone (rotating emails from one IP, e.g. credential stuffing, cannot dodge the first limit).
   * The email is hashed so the key has a fixed size whatever the client sends.
   * Pass two separate instances: an email flood can fill the first one (new ip+email keys then go untracked,
   * never rejected) but cannot touch the IP-only one, whose key space is bounded by the number of IPs and which
   * follows the same allow-untracked-at-capacity rule.
   */
  public static RateLimitFilter forLogin(RateLimiter perIpAndEmail, RateLimiter perIp) {
    return new RateLimitFilter(LOGIN, true,
        new Rule(perIpAndEmail, req -> clientIp(req) + "|" + sha256(emailOf(req).toLowerCase(Locale.ROOT))),
        new Rule(perIp, RateLimitFilter::clientIp));
  }

  /** Must run after authentication: key = authenticated user (the endpoint calls a paid API). */
  public static RateLimitFilter forExtraction(RateLimiter limiter) {
    return perUser(PATHS.matcher(HttpMethod.POST, "/api/quotes/extract"), limiter);
  }

  /** Per user, after authentication. HEAD too: Spring MVC runs the GET handler (and the upstream call) for it. */
  public static RateLimitFilter forImageSearch(RateLimiter limiter) {
    return perUser(new OrRequestMatcher(PATHS.matcher(HttpMethod.GET, "/api/images/search"),
        PATHS.matcher(HttpMethod.HEAD, "/api/images/search")), limiter);
  }

  /** Per user, after authentication (paid storage). */
  public static RateLimitFilter forImageUpload(RateLimiter limiter) {
    return perUser(PATHS.matcher(HttpMethod.POST, "/api/uploads/image"), limiter);
  }

  private static RateLimitFilter perUser(RequestMatcher endpoint, RateLimiter limiter) {
    return new RateLimitFilter(endpoint, false, new Rule(limiter, req -> {
      Authentication auth = SecurityContextHolder.getContext().getAuthentication();
      if (auth == null) {
        return clientIp(req);
      }
      // user id, not email: an email can change, the id cannot
      return auth.getPrincipal() instanceof UserDetail d ? "user:" + d.getUser().getId() : auth.getName();
    }));
  }

  /** Public share links, per IP: slows down token guessing. Window length is advertised in Retry-After. */
  public static RateLimitFilter forPublicQuote(RateLimiter limiter, long retryAfterSeconds) {
    return new RateLimitFilter(PATHS.matcher(HttpMethod.GET, "/api/public/quotes/**"), retryAfterSeconds, false,
        new Rule(limiter, RateLimitFilter::clientIp));
  }

  // Raw socket address. Behind a reverse proxy set server.forward-headers-strategy=native (or framework):
  // the container then rewrites getRemoteAddr() from X-Forwarded-For, so this key follows that setting.
  private static String clientIp(HttpServletRequest request) {
    return request.getRemoteAddr();
  }

  private static String emailOf(HttpServletRequest request) {
    try {
      JsonNode email = MAPPER.readTree(request.getInputStream()).get("email");
      return email != null && email.isTextual() ? email.asText() : "";
    } catch (IOException e) {
      return "";
    }
  }

  private static String sha256(String value) {
    try {
      return HexFormat.of().formatHex(
          MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e); // SHA-256 is mandatory in every JVM
    }
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (!endpoint.matches(request)) {
      chain.doFilter(request, response);
      return;
    }
    HttpServletRequest effective = keyNeedsBody ? new CachedBodyRequest(request) : request;
    boolean allowed = true;
    for (Rule rule : rules) {
      allowed &= rule.limiter().tryAcquire(rule.keyFn().apply(effective));
    }
    if (!allowed) {
      if (retryAfterSeconds != null) {
        response.setHeader("Retry-After", retryAfterSeconds.toString());
      }
      ErrorJson.write(response, 429, "Too Many Requests", "Trop de tentatives. Réessayez plus tard.");
      return;
    }
    chain.doFilter(effective, response);
  }

  /** Buffers the (small, JSON) body so it can be read here and again by the login filter. */
  private static class CachedBodyRequest extends HttpServletRequestWrapper {
    private final byte[] body;

    CachedBodyRequest(HttpServletRequest request) throws IOException {
      super(request);
      this.body = request.getInputStream().readNBytes(16_384); // login bodies are tiny; caps memory
    }

    @Override
    public ServletInputStream getInputStream() {
      ByteArrayInputStream in = new ByteArrayInputStream(body);
      return new ServletInputStream() {
        @Override public int read() { return in.read(); }
        @Override public boolean isFinished() { return in.available() == 0; }
        @Override public boolean isReady() { return true; }
        @Override public void setReadListener(ReadListener l) { }
      };
    }
  }
}
