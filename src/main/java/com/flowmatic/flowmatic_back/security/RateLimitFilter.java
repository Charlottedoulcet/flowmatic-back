package com.flowmatic.flowmatic_back.security;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.function.Function;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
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

/** Answers 429 when a POST to one given path exceeds its {@link RateLimiter}. */
public class RateLimitFilter extends OncePerRequestFilter {

  private final String path;
  private final RateLimiter limiter;
  private final boolean keyNeedsBody;
  private final Function<HttpServletRequest, String> keyFn;

  private RateLimitFilter(String path, RateLimiter limiter, boolean keyNeedsBody,
      Function<HttpServletRequest, String> keyFn) {
    this.path = path;
    this.limiter = limiter;
    this.keyNeedsBody = keyNeedsBody;
    this.keyFn = keyFn;
  }

  public static RateLimitFilter forRegistration(RateLimiter limiter) {
    return new RateLimitFilter("/api/auth/register", limiter, false, RateLimitFilter::clientIp);
  }

  /** Key = IP + email, so one attacker cannot brute-force an account and one office NAT is not locked out. */
  public static RateLimitFilter forLogin(RateLimiter limiter) {
    return new RateLimitFilter("/api/auth/login", limiter, true,
        req -> clientIp(req) + "|" + emailOf(req).toLowerCase());
  }

  /** Must run after authentication: key = authenticated user (the endpoint calls a paid API). */
  public static RateLimitFilter forExtraction(RateLimiter limiter) {
    return new RateLimitFilter("/api/quotes/extract", limiter, false, req -> {
      Authentication auth = SecurityContextHolder.getContext().getAuthentication();
      return auth != null ? auth.getName() : clientIp(req);
    });
  }

  // Raw socket address. Behind a reverse proxy set server.forward-headers-strategy=native (or framework):
  // the container then rewrites getRemoteAddr() from X-Forwarded-For, so this key follows that setting.
  private static String clientIp(HttpServletRequest request) {
    return request.getRemoteAddr();
  }

  private static String emailOf(HttpServletRequest request) {
    try {
      JsonNode email = new ObjectMapper().readTree(request.getInputStream()).get("email");
      return email != null && email.isTextual() ? email.asText() : "";
    } catch (IOException e) {
      return "";
    }
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (!"POST".equals(request.getMethod()) || !path.equals(request.getRequestURI())) {
      chain.doFilter(request, response);
      return;
    }
    HttpServletRequest effective = keyNeedsBody ? new CachedBodyRequest(request) : request;
    if (!limiter.tryAcquire(keyFn.apply(effective))) {
      response.setStatus(429);
      response.setContentType("application/json;charset=UTF-8");
      response.getWriter().write("{\"status\":429,\"error\":\"Too Many Requests\","
          + "\"message\":\"Trop de tentatives. Réessayez plus tard.\",\"timestamp\":\""
          + LocalDateTime.now() + "\"}");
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
