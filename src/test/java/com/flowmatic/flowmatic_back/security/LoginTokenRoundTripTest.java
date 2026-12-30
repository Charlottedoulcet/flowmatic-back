package com.flowmatic.flowmatic_back.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowmatic.flowmatic_back.entity.Agency;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.Role;
import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.security.filter.JWTAuthenticationFilter;
import com.flowmatic.flowmatic_back.security.filter.JWTAuthorizationFilter;

/**
 * The token returned by login must work when the client sends it back the way the front does:
 * "Authorization: Bearer " + token. Regression: the back used to return "Bearer <jwt>" and the
 * front prefixed it again, giving "Bearer Bearer <jwt>" (rejected with 401).
 */
class LoginTokenRoundTripTest {

  private final JwtTokenService tokens = new JwtTokenService("0123456789abcdef0123456789abcdef", 60_000);

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void tokenReturnedByLogin_worksAsBearerOnProtectedRequests() throws Exception {
    Agency agency = new Agency();
    agency.setId(1L);
    User user = new User();
    user.setId(5L);
    user.setEmail("alice@x.com");
    user.setPassword("h");
    user.setAgency(agency);
    user.setRoles(new HashSet<>(Set.of(Role.EMPLOYEE)));

    // 1. login: capture what the client receives
    // anonymous subclass only to reach the protected successfulAuthentication
    var login = new JWTAuthenticationFilter(mock(CustomAuthenticationManager.class), tokens) {
      void succeed(MockHttpServletResponse r, UserDetail d) throws java.io.IOException {
        successfulAuthentication(new MockHttpServletRequest(), r, new MockFilterChain(),
            new UsernamePasswordAuthenticationToken(d, null, d.getAuthorities()));
      }
    };
    MockHttpServletResponse loginRes = new MockHttpServletResponse();
    login.succeed(loginRes, new UserDetail(user));
    String token = new ObjectMapper().readTree(loginRes.getContentAsString()).get("token").asText();

    // 2. protected request, built exactly like api.js does
    UserRepository users = mock(UserRepository.class);
    when(users.findById(5L)).thenReturn(Optional.of(user));
    JWTAuthorizationFilter authz = new JWTAuthorizationFilter(mock(AuthenticationManager.class), tokens, users);
    MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/quotes");
    req.addHeader("Authorization", "Bearer " + token);
    MockHttpServletResponse res = new MockHttpServletResponse();
    authz.doFilter(req, res, new MockFilterChain());

    assertThat(res.getStatus()).isEqualTo(200);
    assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("alice@x.com");
  }
}
