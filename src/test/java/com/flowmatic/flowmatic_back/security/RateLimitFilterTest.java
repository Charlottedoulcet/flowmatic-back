package com.flowmatic.flowmatic_back.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class RateLimitFilterTest {

  private MockHttpServletRequest post(String uri, String body, String ip) {
    MockHttpServletRequest r = new MockHttpServletRequest("POST", uri);
    r.setRemoteAddr(ip);
    if (body != null) r.setContent(body.getBytes(StandardCharsets.UTF_8));
    return r;
  }

  private MockHttpServletResponse run(RateLimitFilter f, MockHttpServletRequest req) throws Exception {
    MockHttpServletResponse res = new MockHttpServletResponse();
    f.doFilter(req, res, new MockFilterChain());
    return res;
  }

  @Test
  void login_keyedByIpAndEmail_blocksWith429FrenchJson() throws Exception {
    RateLimitFilter f = RateLimitFilter.forLogin(new RateLimiter(2, 60_000, System::currentTimeMillis), unlimited());
    String body = "{\"email\":\"a@b.com\",\"password\":\"x\"}";

    assertThat(run(f, post("/api/auth/login", body, "1.1.1.1")).getStatus()).isEqualTo(200);
    assertThat(run(f, post("/api/auth/login", body, "1.1.1.1")).getStatus()).isEqualTo(200);
    MockHttpServletResponse blocked = run(f, post("/api/auth/login", body, "1.1.1.1"));

    assertThat(blocked.getStatus()).isEqualTo(429);
    assertThat(blocked.getContentAsString(StandardCharsets.UTF_8))
        .contains("\"status\":429").contains("Trop de tentatives");
    // other email, same IP: separate bucket
    assertThat(run(f, post("/api/auth/login", "{\"email\":\"c@d.com\",\"password\":\"x\"}", "1.1.1.1"))
        .getStatus()).isEqualTo(200);
  }

  @Test
  void login_bodyStillReadableDownstream() throws Exception {
    RateLimitFilter f = RateLimitFilter.forLogin(new RateLimiter(5, 60_000, System::currentTimeMillis), unlimited());
    MockHttpServletRequest req = post("/api/auth/login", "{\"email\":\"a@b.com\"}", "1.1.1.1");
    MockFilterChain chain = new MockFilterChain();
    f.doFilter(req, new MockHttpServletResponse(), chain);
    byte[] seen = ((jakarta.servlet.http.HttpServletRequest) chain.getRequest()).getInputStream().readAllBytes();
    assertThat(new String(seen, StandardCharsets.UTF_8)).isEqualTo("{\"email\":\"a@b.com\"}");
  }

  @Test
  void otherPathsAndMethodsAreIgnored() throws Exception {
    RateLimitFilter f = RateLimitFilter.forRegistration(new RateLimiter(1, 60_000, System::currentTimeMillis));
    for (int i = 0; i < 3; i++) {
      assertThat(run(f, post("/api/quotes", null, "1.1.1.1")).getStatus()).isEqualTo(200);
    }
  }

  @Test
  void extract_keyedByAuthenticatedUser() throws Exception {
    RateLimitFilter f = RateLimitFilter.forExtraction(new RateLimiter(1, 3_600_000, System::currentTimeMillis));
    SecurityContextHolder.getContext().setAuthentication(
        new UsernamePasswordAuthenticationToken("alice@x.com", null, java.util.List.of()));
    try {
      assertThat(run(f, post("/api/quotes/extract", null, "1.1.1.1")).getStatus()).isEqualTo(200);
      assertThat(run(f, post("/api/quotes/extract", null, "2.2.2.2")).getStatus()).isEqualTo(429);
      SecurityContextHolder.getContext().setAuthentication(
          new UsernamePasswordAuthenticationToken("bob@x.com", null, java.util.List.of()));
      assertThat(run(f, post("/api/quotes/extract", null, "1.1.1.1")).getStatus()).isEqualTo(200);
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  private static RateLimiter unlimited() {
    return new RateLimiter(1_000_000, 60_000, System::currentTimeMillis);
  }

  private static RateLimiter limiter(int max, long windowMs) {
    return new RateLimiter(max, windowMs, System::currentTimeMillis);
  }

  @Test
  void allThreeFilters_inOneChain_eachStillEnforcesItsLimit() throws Exception {
    RateLimitFilter register = RateLimitFilter.forRegistration(limiter(100, 60_000));
    RateLimitFilter login = RateLimitFilter.forLogin(limiter(2, 60_000), unlimited());
    RateLimitFilter extract = RateLimitFilter.forExtraction(limiter(1, 3_600_000));
    String body = "{\"email\":\"a@b.com\",\"password\":\"x\"}";
    SecurityContextHolder.getContext().setAuthentication(
        new UsernamePasswordAuthenticationToken("alice@x.com", null, java.util.List.of()));
    try {
      for (int i = 0; i < 2; i++) {
        MockHttpServletResponse res = new MockHttpServletResponse();
        new MockFilterChain(new jakarta.servlet.http.HttpServlet() {
          @Override protected void service(jakarta.servlet.http.HttpServletRequest q, jakarta.servlet.http.HttpServletResponse r) { }
        }, register, login, extract)
            .doFilter(post("/api/auth/login", body, "1.1.1.1"), res);
        assertThat(res.getStatus()).isEqualTo(200);
      }
      MockHttpServletResponse blocked = new MockHttpServletResponse();
      new MockFilterChain(new jakarta.servlet.http.HttpServlet() {
          @Override protected void service(jakarta.servlet.http.HttpServletRequest q, jakarta.servlet.http.HttpServletResponse r) { }
        }, register, login, extract)
          .doFilter(post("/api/auth/login", body, "1.1.1.1"), blocked);
      assertThat(blocked.getStatus()).isEqualTo(429);

      MockHttpServletResponse first = new MockHttpServletResponse();
      new MockFilterChain(new jakarta.servlet.http.HttpServlet() {
          @Override protected void service(jakarta.servlet.http.HttpServletRequest q, jakarta.servlet.http.HttpServletResponse r) { }
        }, register, login, extract)
          .doFilter(post("/api/quotes/extract", null, "1.1.1.1"), first);
      MockHttpServletResponse second = new MockHttpServletResponse();
      new MockFilterChain(new jakarta.servlet.http.HttpServlet() {
          @Override protected void service(jakarta.servlet.http.HttpServletRequest q, jakarta.servlet.http.HttpServletResponse r) { }
        }, register, login, extract)
          .doFilter(post("/api/quotes/extract", null, "1.1.1.1"), second);
      assertThat(first.getStatus()).isNotEqualTo(429);
      assertThat(second.getStatus()).isEqualTo(429);
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  @Test
  void login_ipOnlyLimiter_blocksEmailRotation() throws Exception {
    RateLimitFilter f = RateLimitFilter.forLogin(limiter(100, 60_000), limiter(3, 60_000));
    for (int i = 0; i < 3; i++) {
      assertThat(run(f, post("/api/auth/login", "{\"email\":\"u" + i + "@b.com\"}", "1.1.1.1")).getStatus())
          .isEqualTo(200);
    }
    assertThat(run(f, post("/api/auth/login", "{\"email\":\"u9@b.com\"}", "1.1.1.1")).getStatus())
        .isEqualTo(429);
    assertThat(run(f, post("/api/auth/login", "{\"email\":\"u9@b.com\"}", "2.2.2.2")).getStatus())
        .isEqualTo(200);
  }

  @Test
  void login_hugeOrMixedCaseEmail_keyIsBoundedAndCaseInsensitive() throws Exception {
    RateLimiter perEmail = limiter(1, 60_000);
    RateLimitFilter f = RateLimitFilter.forLogin(perEmail, unlimited());
    run(f, post("/api/auth/login", "{\"email\":\"" + "A".repeat(10_000) + "\"}", "1.1.1.1"));
    assertThat(perEmail.maxKeyLength()).isLessThanOrEqualTo(255);
    assertThat(run(f, post("/api/auth/login", "{\"email\":\"Bob@X.com\"}", "1.1.1.1")).getStatus())
        .isEqualTo(200);
    assertThat(run(f, post("/api/auth/login", "{\"email\":\"bob@x.COM\"}", "1.1.1.1")).getStatus())
        .isEqualTo(429);
  }

  @Test
  void extract_keyedByUserId_notEmail() throws Exception {
    RateLimitFilter f = RateLimitFilter.forExtraction(limiter(1, 3_600_000));
    com.flowmatic.flowmatic_back.entity.User u = new com.flowmatic.flowmatic_back.entity.User();
    u.setId(7L);
    u.setEmail("alice@x.com");
    u.setPassword("h");
    UserDetail principal = new UserDetail(u);
    SecurityContextHolder.getContext().setAuthentication(
        new UsernamePasswordAuthenticationToken(principal, null, java.util.List.of()));
    try {
      assertThat(run(f, post("/api/quotes/extract", null, "1.1.1.1")).getStatus()).isEqualTo(200);
      u.setEmail("renamed@x.com"); // same id, new email: still the same bucket
      assertThat(run(f, post("/api/quotes/extract", null, "1.1.1.1")).getStatus()).isEqualTo(429);
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  @Test
  void login_emailFlood_fillingIpEmailMap_doesNotBlockNewLegitimateLogin() throws Exception {
    RateLimitFilter f = RateLimitFilter.forLogin(new RateLimiter(10, 60_000, System::currentTimeMillis, 3), unlimited());
    for (int i = 0; i < 3; i++) {
      assertThat(run(f, post("/api/auth/login", "{\"email\":\"x" + i + "@b.com\"}", "9.9.9." + i)).getStatus())
          .isEqualTo(200);
    }
    assertThat(run(f, post("/api/auth/login", "{\"email\":\"new@b.com\"}", "5.5.5.5")).getStatus())
        .isEqualTo(200);
  }

  @Test
  void login_ipOnlyLimitStillEnforced_whenIpEmailMapIsFull() throws Exception {
    RateLimitFilter f = RateLimitFilter.forLogin(
        new RateLimiter(10, 60_000, System::currentTimeMillis, 1), limiter(3, 60_000));
    for (int i = 0; i < 3; i++) {
      assertThat(run(f, post("/api/auth/login", "{\"email\":\"u" + i + "@b.com\"}", "1.1.1.1")).getStatus())
          .isEqualTo(200);
    }
    assertThat(run(f, post("/api/auth/login", "{\"email\":\"u9@b.com\"}", "1.1.1.1")).getStatus())
        .isEqualTo(429);
  }

  @Test
  void login_afterWindow_fullIpEmailMapIsSweptAndTrackingResumes() throws Exception {
    java.util.concurrent.atomic.AtomicLong t = new java.util.concurrent.atomic.AtomicLong(1_000);
    RateLimitFilter f = RateLimitFilter.forLogin(new RateLimiter(1, 60_000, t::get, 1), unlimited());
    String a = "{\"email\":\"a@b.com\"}";
    String b = "{\"email\":\"b@b.com\"}";
    run(f, post("/api/auth/login", a, "1.1.1.1"));
    assertThat(run(f, post("/api/auth/login", b, "2.2.2.2")).getStatus()).isEqualTo(200); // untracked
    assertThat(run(f, post("/api/auth/login", b, "2.2.2.2")).getStatus()).isEqualTo(200); // still untracked
    t.addAndGet(60_001);
    assertThat(run(f, post("/api/auth/login", b, "2.2.2.2")).getStatus()).isEqualTo(200); // tracked now
    assertThat(run(f, post("/api/auth/login", b, "2.2.2.2")).getStatus()).isEqualTo(429);
  }

  private MockHttpServletRequest get(String uri, String ip) {
    MockHttpServletRequest r = new MockHttpServletRequest("GET", uri);
    r.setRemoteAddr(ip);
    return r;
  }

  @Test
  void publicQuote_limitsGetsPerIp_with429AndRetryAfter() throws Exception {
    RateLimitFilter f = RateLimitFilter.forPublicQuote(new RateLimiter(2, 60_000, System::currentTimeMillis), 60);

    assertThat(run(f, get("/api/public/quotes/" + "a".repeat(43), "1.1.1.1")).getStatus()).isEqualTo(200);
    // a different token from the same IP shares the bucket: guessing tokens is what we throttle
    assertThat(run(f, get("/api/public/quotes/" + "b".repeat(43), "1.1.1.1")).getStatus()).isEqualTo(200);
    MockHttpServletResponse blocked = run(f, get("/api/public/quotes/" + "c".repeat(43), "1.1.1.1"));

    assertThat(blocked.getStatus()).isEqualTo(429);
    assertThat(blocked.getHeader("Retry-After")).isEqualTo("60");
    assertThat(blocked.getContentAsString(StandardCharsets.UTF_8)).contains("\"status\":429");
    assertThat(run(f, get("/api/public/quotes/" + "a".repeat(43), "2.2.2.2")).getStatus()).isEqualTo(200);
  }

  @Test
  void publicQuote_ignoresOtherPathsAndMethods() throws Exception {
    RateLimitFilter f = RateLimitFilter.forPublicQuote(new RateLimiter(1, 60_000, System::currentTimeMillis), 60);
    for (int i = 0; i < 3; i++) {
      assertThat(run(f, get("/api/quotes/1", "1.1.1.1")).getStatus()).isEqualTo(200);
      assertThat(run(f, get("/api/public/other", "1.1.1.1")).getStatus()).isEqualTo(200);
      assertThat(run(f, post("/api/public/quotes/x", null, "1.1.1.1")).getStatus()).isEqualTo(200);
    }
  }

  @Test
  void otherLimiters_doNotSetRetryAfter() throws Exception {
    RateLimitFilter f = RateLimitFilter.forRegistration(new RateLimiter(1, 60_000, System::currentTimeMillis));
    run(f, post("/api/auth/register", null, "1.1.1.1"));
    assertThat(run(f, post("/api/auth/register", null, "1.1.1.1")).getHeader("Retry-After")).isNull();
  }

  @Test
  void publicQuote_withAFailClosedLimiter_answers429ForNewIpsWhenTheTableIsFull() throws Exception {
    RateLimitFilter f = RateLimitFilter.forPublicQuote(
        new RateLimiter(5, 60_000, System::currentTimeMillis, 1, true), 60);
    assertThat(run(f, get("/api/public/quotes/x", "1.1.1.1")).getStatus()).isEqualTo(200);

    MockHttpServletResponse res = run(f, get("/api/public/quotes/x", "2.2.2.2"));

    assertThat(res.getStatus()).isEqualTo(429);
    assertThat(res.getHeader("Retry-After")).isEqualTo("60");
  }

  // Spring routes on the decoded path, so the limiter must too: "%6C" is just "l".
  @Test
  void percentEncodedPaths_areLimitedLikeThePlainOnes() throws Exception {
    record Case(RateLimitFilter filter, String method, String plain, String encoded) { }
    for (Case c : new Case[] {
        new Case(RateLimitFilter.forRegistration(limiter(1, 60_000)), "POST",
            "/api/auth/register", "/api/auth/regist%65r"),
        new Case(RateLimitFilter.forLogin(limiter(1, 60_000), unlimited()), "POST",
            "/api/auth/login", "/api/auth/%6Cogin"),
        new Case(RateLimitFilter.forExtraction(limiter(1, 3_600_000)), "POST",
            "/api/quotes/extract", "/api/quotes/extr%61ct"),
        new Case(RateLimitFilter.forPublicQuote(limiter(1, 60_000), 60), "GET",
            "/api/public/quotes/abc", "/api/public/quot%65s/abc") }) {
      MockHttpServletRequest first = new MockHttpServletRequest(c.method(), c.plain());
      MockHttpServletRequest second = new MockHttpServletRequest(c.method(), c.encoded());

      assertThat(run(c.filter(), first).getStatus()).isEqualTo(200);
      assertThat(run(c.filter(), second).getStatus()).as(c.encoded()).isEqualTo(429);
    }
  }
}
