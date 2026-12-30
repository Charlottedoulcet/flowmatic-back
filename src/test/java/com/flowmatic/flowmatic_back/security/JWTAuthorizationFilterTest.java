package com.flowmatic.flowmatic_back.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.Role;
import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.security.filter.JWTAuthorizationFilter;

class JWTAuthorizationFilterTest {

  private static final String SECRET = "0123456789abcdef0123456789abcdef";

  private final JwtTokenService tokens = new JwtTokenService(SECRET, 60_000);
  private final UserRepository users = mock(UserRepository.class);
  private final JWTAuthorizationFilter filter =
      new JWTAuthorizationFilter(mock(org.springframework.security.authentication.AuthenticationManager.class),
          tokens, users);

  @BeforeEach
  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  private User user(Role... roles) {
    User u = new User();
    u.setId(5L);
    u.setEmail("alice@x.com");
    u.setPassword("h");
    u.setRoles(new HashSet<>(Set.of(roles)));
    return u;
  }

  private MockHttpServletResponse call(String bearer) throws Exception {
    MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/quotes");
    req.addHeader("Authorization", "Bearer " + bearer);
    MockHttpServletResponse res = new MockHttpServletResponse();
    filter.doFilter(req, res, new MockFilterChain());
    return res;
  }

  @Test
  void validToken_authenticatesWithEmailNameAndCurrentDbRoles() throws Exception {
    when(users.findById(5L)).thenReturn(Optional.of(user(Role.EMPLOYEE)));

    MockHttpServletResponse res = call(tokens.createToken(5L, 1L, Set.of("ROLE_ADMIN", "ROLE_EMPLOYEE"), 0));

    assertThat(res.getStatus()).isEqualTo(200);
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    assertThat(auth.getName()).isEqualTo("alice@x.com");
    // token claims ADMIN but the database says EMPLOYEE only: the database wins
    assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_EMPLOYEE");
  }

  @Test
  void deletedUser_is401() throws Exception {
    when(users.findById(5L)).thenReturn(Optional.empty());

    assertThat(call(tokens.createToken(5L, 1L, Set.of("ROLE_ADMIN"), 0)).getStatus()).isEqualTo(401);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  @Test
  void expiredToken_is401() throws Exception {
    String expired = JWT.create().withSubject("5").withClaim("roles", "ROLE_ADMIN")
        .withExpiresAt(new Date(System.currentTimeMillis() - 1000)).sign(Algorithm.HMAC256(SECRET));

    assertThat(call(expired).getStatus()).isEqualTo(401);
  }

  @Test
  void malformedToken_is401() throws Exception {
    assertThat(call("not.a.jwt").getStatus()).isEqualTo(401);
  }

  @Test
  void tokenWithoutRolesClaim_is401() throws Exception {
    String noRoles = JWT.create().withSubject("5")
        .withExpiresAt(new Date(System.currentTimeMillis() + 60_000)).sign(Algorithm.HMAC256(SECRET));

    assertThat(call(noRoles).getStatus()).isEqualTo(401);
  }

  @Test
  void legacyEmailSubject_is401() throws Exception {
    String legacy = JWT.create().withSubject("alice@x.com").withClaim("roles", "ROLE_ADMIN")
        .withExpiresAt(new Date(System.currentTimeMillis() + 60_000)).sign(Algorithm.HMAC256(SECRET));

    assertThat(call(legacy).getStatus()).isEqualTo(401);
  }

  @Test
  void noHeader_passesThroughUnauthenticated() throws Exception {
    MockHttpServletResponse res = new MockHttpServletResponse();
    filter.doFilter(new MockHttpServletRequest("GET", "/x"), res, new MockFilterChain());
    assertThat(res.getStatus()).isEqualTo(200);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }
}
