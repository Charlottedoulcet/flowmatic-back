package com.flowmatic.flowmatic_back.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowmatic.flowmatic_back.security.filter.JWTAuthenticationFilter;

/** A failed login must use the API's error shape {status,error,message,timestamp}, not Spring's default. */
class LoginFailureResponseTest {

  private MockHttpServletResponse login(String body, boolean badCredentials) throws Exception {
    CustomAuthenticationManager manager = mock(CustomAuthenticationManager.class);
    if (badCredentials) {
      when(manager.authenticate(any())).thenThrow(new BadCredentialsException("Identifiants invalides"));
    }
    JWTAuthenticationFilter filter = new JWTAuthenticationFilter(manager,
        new JwtTokenService("0123456789abcdef0123456789abcdef", 60_000));
    // URL matching is Spring Security's job (and SecurityConfig sets it); only the failure body is under test
    filter.setRequiresAuthenticationRequestMatcher(request -> true);
    MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/login");
    req.setContent(body.getBytes());
    MockHttpServletResponse res = new MockHttpServletResponse();
    filter.doFilter(req, res, new MockFilterChain());
    return res;
  }

  private void assertApiError401(MockHttpServletResponse res) throws Exception {
    assertThat(res.getStatus()).isEqualTo(401);
    assertThat(res.getContentType()).startsWith("application/json");
    JsonNode json = new ObjectMapper().readTree(res.getContentAsString());
    assertThat(json.get("status").asInt()).isEqualTo(401);
    assertThat(json.get("error").asText()).isEqualTo("Unauthorized");
    assertThat(json.get("message").asText()).isEqualTo("Identifiants invalides");
    assertThat(json.has("timestamp")).isTrue();
    assertThat(json.has("path")).isFalse();
  }

  @Test
  void wrongCredentials_returnApiErrorShape() throws Exception {
    assertApiError401(login("{\"email\":\"a@b.com\",\"password\":\"nope\"}", true));
  }

  @Test
  void emptyBody_returnsApiErrorShape() throws Exception {
    assertApiError401(login("", false));
  }

  @Test
  void malformedJson_returnsApiErrorShape() throws Exception {
    assertApiError401(login("{bad", false));
  }
}
