package com.flowmatic.flowmatic_back.security;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;

@Service
public class JwtTokenService {

  private static final int MIN_SECRET_BYTES = 32;

  private final Algorithm algorithm;
  private final long jwtExpiration;

  public JwtTokenService(@Value("${jwt.secret}") String jwtSecret,
      @Value("${jwt.expiration}") long jwtExpiration) {
    if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
      throw new IllegalStateException("jwt.secret must be at least " + MIN_SECRET_BYTES + " bytes long");
    }
    this.algorithm = Algorithm.HMAC256(jwtSecret);
    this.jwtExpiration = jwtExpiration;
  }

  /** The subject is the user id (stable), not the email (mutable, personal data). */
  public String createToken(Long userId, Long agencyId, Set<String> roles, int tokenVersion) {
    return JWT.create()
        .withSubject(String.valueOf(userId))
        .withClaim("agencyId", agencyId)
        .withClaim("roles", String.join(",", roles))
        .withClaim("tokenVersion", tokenVersion)
        .withExpiresAt(new Date(System.currentTimeMillis() + jwtExpiration))
        .sign(algorithm);
  }

  /** @throws JWTVerificationException if the signature is wrong or the token is expired or malformed */
  public DecodedJWT verify(String token) {
    return JWT.require(algorithm).build().verify(token);
  }
}
