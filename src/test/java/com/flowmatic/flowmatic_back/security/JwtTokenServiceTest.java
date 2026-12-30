package com.flowmatic.flowmatic_back.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.auth0.jwt.interfaces.DecodedJWT;

class JwtTokenServiceTest {

  private static final String SECRET = "0123456789abcdef0123456789abcdef";

  @Test
  void shortSecret_failsStartup() {
    assertThatThrownBy(() -> new JwtTokenService("too-short", 1000))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void token_subjectIsUserIdAndClaimsRoundTrip() {
    JwtTokenService service = new JwtTokenService(SECRET, 60_000);

    DecodedJWT jwt = service.verify(service.createToken(42L, 7L, Set.of("ROLE_ADMIN"), 0));

    assertThat(jwt.getSubject()).isEqualTo("42");
    assertThat(jwt.getClaim("agencyId").asLong()).isEqualTo(7L);
    assertThat(jwt.getClaim("roles").asString()).isEqualTo("ROLE_ADMIN");
  }
}
