package com.flowmatic.flowmatic_back.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowmatic.flowmatic_back.dto.request.user.UserUpdateRequest;
import com.flowmatic.flowmatic_back.entity.Agency;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.Role;
import com.flowmatic.flowmatic_back.mapper.UserMapper;
import com.flowmatic.flowmatic_back.repository.QuoteRepository;
import com.flowmatic.flowmatic_back.repository.QuoteShareLinkRepository;
import com.flowmatic.flowmatic_back.repository.QuoteStatusHistoryRepository;
import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.security.filter.JWTAuthenticationFilter;
import com.flowmatic.flowmatic_back.security.filter.JWTAuthorizationFilter;
import com.flowmatic.flowmatic_back.service.UserServiceImpl;

/** Login, then an account update, then the old token is sent again: real filters and service, mocked database. */
class PasswordChangeRevokesTokensTest {

  private final JwtTokenService tokens = new JwtTokenService("0123456789abcdef0123456789abcdef", 60_000);
  private final UserRepository users = mock(UserRepository.class);
  private final UserServiceImpl service = new UserServiceImpl(users, mock(PasswordEncoder.class),
      mock(UserMapper.class), mock(QuoteRepository.class), mock(QuoteStatusHistoryRepository.class),
      mock(QuoteShareLinkRepository.class));
  private final User alice = new User();

  @BeforeEach
  void setUp() {
    Agency agency = new Agency();
    agency.setId(1L);
    alice.setId(5L);
    alice.setEmail("alice@x.com");
    alice.setPassword("old-hash");
    alice.setAgency(agency);
    alice.setRoles(new HashSet<>(Set.of(Role.ADMIN)));
    when(users.findById(5L)).thenReturn(Optional.of(alice));
    when(users.findByEmailIgnoreCase("alice@x.com")).thenReturn(Optional.of(alice));
    when(users.findByIdAndAgencyId(5L, 1L)).thenReturn(Optional.of(alice));
    when(users.save(any())).thenReturn(alice);
  }

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  private String login() throws Exception {
    var filter = new JWTAuthenticationFilter(mock(CustomAuthenticationManager.class), tokens) {
      void succeed(MockHttpServletResponse r, UserDetail d) throws java.io.IOException {
        successfulAuthentication(new MockHttpServletRequest(), r, new MockFilterChain(),
            new UsernamePasswordAuthenticationToken(d, null, d.getAuthorities()));
      }
    };
    MockHttpServletResponse res = new MockHttpServletResponse();
    filter.succeed(res, new UserDetail(alice));
    return new ObjectMapper().readTree(res.getContentAsString()).get("token").asText();
  }

  private int call(String token) throws Exception {
    SecurityContextHolder.clearContext();
    MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/quotes");
    req.addHeader("Authorization", "Bearer " + token);
    MockHttpServletResponse res = new MockHttpServletResponse();
    new JWTAuthorizationFilter(mock(AuthenticationManager.class), tokens, users)
        .doFilter(req, res, new MockFilterChain());
    return res.getStatus();
  }

  private void update(String newPassword) {
    UserUpdateRequest request = new UserUpdateRequest();
    request.setFirstName("Alice");
    request.setLastName("Martin");
    request.setEmail("alice@x.com");
    request.setRoles(Set.of("ADMIN"));
    request.setPassword(newPassword);
    service.updateUser(5L, request, "alice@x.com");
  }

  @Test
  void passwordChange_revokesOlderTokens_andNewLoginWorks() throws Exception {
    String before = login();
    assertThat(call(before)).isEqualTo(200);

    update("a-new-password");

    assertThat(call(before)).isEqualTo(401);
    assertThat(call(login())).isEqualTo(200);
  }

  @Test
  void updateWithoutPassword_keepsTheSession() throws Exception {
    String before = login();

    update(null);
    update("  ");

    assertThat(call(before)).isEqualTo(200);
  }

  // Deploying must not log everyone out: tokens issued before the claim existed stay valid until a password change.
  @Test
  void tokenWithoutVersionClaim_worksUntilThePasswordChanges() throws Exception {
    String legacy = com.auth0.jwt.JWT.create().withSubject("5").withClaim("roles", "ROLE_ADMIN")
        .sign(com.auth0.jwt.algorithms.Algorithm.HMAC256("0123456789abcdef0123456789abcdef"));
    assertThat(call(legacy)).isEqualTo(200);

    update("a-new-password");

    assertThat(call(legacy)).isEqualTo(401);
  }
}
