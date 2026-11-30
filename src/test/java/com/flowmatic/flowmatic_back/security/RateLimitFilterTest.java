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
    RateLimitFilter f = RateLimitFilter.forLogin(new RateLimiter(2, 60_000, System::currentTimeMillis));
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
    RateLimitFilter f = RateLimitFilter.forLogin(new RateLimiter(5, 60_000, System::currentTimeMillis));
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
}
