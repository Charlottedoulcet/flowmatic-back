package com.flowmatic.flowmatic_back.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.flowmatic.flowmatic_back.LogCapture;

import ch.qos.logback.classic.Level;
import jakarta.servlet.ServletException;

class RequestIdFilterTest {

  private final RequestIdFilter filter = new RequestIdFilter();

  /** Runs the filter and records the MDC value seen by the next filter in the chain. */
  private String run(MockHttpServletRequest req, MockHttpServletResponse res) throws Exception {
    List<String> seen = new ArrayList<>();
    filter.doFilter(req, res, new MockFilterChain() {
      @Override
      public void doFilter(jakarta.servlet.ServletRequest rq, jakarta.servlet.ServletResponse rs) {
        seen.add(MDC.get("requestId"));
        ((MockHttpServletResponse) rs).setStatus(201);
      }
    });
    return seen.get(0);
  }

  @Test
  void validIncomingId_isEchoedAndPutInMdc() throws Exception {
    MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/quotes");
    req.addHeader("X-Request-Id", "abc-123_DEF.4");
    MockHttpServletResponse res = new MockHttpServletResponse();

    String inMdc = run(req, res);

    assertThat(inMdc).isEqualTo("abc-123_DEF.4");
    assertThat(res.getHeader("X-Request-Id")).isEqualTo("abc-123_DEF.4");
  }

  @Test
  void missingId_isGenerated() throws Exception {
    MockHttpServletResponse res = new MockHttpServletResponse();

    String inMdc = run(new MockHttpServletRequest("GET", "/api/quotes"), res);

    assertThat(inMdc).isNotBlank();
    assertThat(res.getHeader("X-Request-Id")).isEqualTo(inMdc);
  }

  @Test
  void unsafeIncomingId_isReplaced_soLogsCannotBeForged() throws Exception {
    for (String bad : new String[] { "x\r\nINFO fake line", "a".repeat(65), "with space", "" }) {
      MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/quotes");
      req.addHeader("X-Request-Id", bad);
      MockHttpServletResponse res = new MockHttpServletResponse();

      run(req, res);

      assertThat(res.getHeader("X-Request-Id")).isNotEqualTo(bad).matches("[A-Za-z0-9._-]{1,64}");
    }
  }

  @Test
  void mdcIsCleared_afterRequest_andAfterAnException() throws Exception {
    run(new MockHttpServletRequest("GET", "/api/quotes"), new MockHttpServletResponse());
    assertThat(MDC.get("requestId")).isNull();

    assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest("GET", "/boom"),
        new MockHttpServletResponse(), (rq, rs) -> { throw new ServletException("boom"); }))
        .isInstanceOf(ServletException.class);
    assertThat(MDC.get("requestId")).isNull();
  }

  @Test
  void logsOneInfoLine_withMethodPathStatusDuration_andNoSensitiveData() throws Exception {
    try (LogCapture logs = new LogCapture(RequestIdFilter.class)) {
      MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/login");
      req.setQueryString("token=SECRET-QUERY");
      req.addHeader("Authorization", "Bearer SECRET-JWT");
      req.setContent("{\"email\":\"a@b.com\",\"password\":\"SECRET-PWD\"}".getBytes());

      run(req, new MockHttpServletResponse());

      assertThat(logs.at(Level.INFO)).hasSize(1);
      String line = LogCapture.text(logs.at(Level.INFO).get(0));
      assertThat(line).contains("POST").contains("/api/auth/login").contains("201").containsPattern("\\d+ ?ms");
      assertThat(line).doesNotContain("SECRET").doesNotContain("a@b.com");
    }
  }

  @Test
  void healthProbes_areNotLoggedAtInfo() throws Exception {
    try (LogCapture logs = new LogCapture(RequestIdFilter.class)) {
      run(new MockHttpServletRequest("GET", "/actuator/health"), new MockHttpServletResponse());
      run(new MockHttpServletRequest("GET", "/actuator/health/liveness"), new MockHttpServletResponse());

      assertThat(logs.at(Level.INFO)).isEmpty();
    }
  }

  @Test
  void publicShareToken_isRedactedFromTheLogLine() throws Exception {
    String token = "SECRETtoken" + "x".repeat(32);
    for (String uri : new String[] { "/api/public/quotes/" + token, "/api/public/quotes/" + token + "/extra",
        "/api/public/quotes/" }) {
      try (LogCapture logs = new LogCapture(RequestIdFilter.class)) {
        run(new MockHttpServletRequest("GET", uri), new MockHttpServletResponse());

        String line = LogCapture.text(logs.at(Level.INFO).get(0));
        assertThat(line).contains("GET /api/public/quotes/{redacted} -> 201").doesNotContain("SECRET");
      }
    }
  }

  @Test
  void otherPublicPaths_areLoggedAsIs() throws Exception {
    try (LogCapture logs = new LogCapture(RequestIdFilter.class)) {
      run(new MockHttpServletRequest("GET", "/api/public/quotesx"), new MockHttpServletResponse());

      assertThat(LogCapture.text(logs.at(Level.INFO).get(0))).contains("/api/public/quotesx").doesNotContain("redacted");
    }
  }

  @Test
  void publicShareToken_isRedacted_whenThePathIsDisguised() throws Exception {
    String token = "SECRETtoken" + "x".repeat(32);
    for (String uri : new String[] { "/api/public/quot%65s/" + token, "/api/%70ublic/quotes/" + token,
        "//api/public//quotes/" + token, "/api/public;a=b/quotes/" + token, "/api/public/quotes%2F" + token,
        "/api/public/quot%zzes/" + token }) {
      try (LogCapture logs = new LogCapture(RequestIdFilter.class)) {
        run(new MockHttpServletRequest("GET", uri), new MockHttpServletResponse());

        assertThat(LogCapture.text(logs.at(Level.INFO).get(0))).as(uri).doesNotContain("SECRET");
      }
    }
  }

  @Test
  void publicShareToken_isRedacted_underAServletContextPath() throws Exception {
    String token = "SECRETtoken" + "x".repeat(32);
    MockHttpServletRequest req = new MockHttpServletRequest("GET", "/flow/api/public/quotes/" + token);
    req.setContextPath("/flow");
    try (LogCapture logs = new LogCapture(RequestIdFilter.class)) {
      run(req, new MockHttpServletResponse());

      assertThat(LogCapture.text(logs.at(Level.INFO).get(0)))
          .contains("GET /flow/api/public/quotes/{redacted} -> 201").doesNotContain("SECRET");
    }
  }
}
