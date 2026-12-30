package com.flowmatic.flowmatic_back.security.filter;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.security.ErrorJson;
import com.flowmatic.flowmatic_back.security.JwtTokenService;
import com.flowmatic.flowmatic_back.security.UserDetail;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class JWTAuthorizationFilter extends BasicAuthenticationFilter {

  private static final Logger log = LoggerFactory.getLogger(JWTAuthorizationFilter.class);

  private final JwtTokenService jwtTokenService;
  private final UserRepository userRepository;

  public JWTAuthorizationFilter(AuthenticationManager authenticationManager,
      JwtTokenService jwtTokenService, UserRepository userRepository) {
    super(authenticationManager);
    this.jwtTokenService = jwtTokenService;
    this.userRepository = userRepository;
  }

  /** Public share pages ignore any Authorization header: a stale or broken JWT must not turn them into a 401. */
  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return "GET".equals(request.getMethod()) && request.getRequestURI().startsWith("/api/public/");
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws IOException, ServletException {

    String header = request.getHeader("Authorization");

    if (header == null || !header.startsWith("Bearer ")) {
      chain.doFilter(request, response);
      return;
    }

    try {
      DecodedJWT jwt = jwtTokenService.verify(header.substring("Bearer ".length()));

      if (jwt.getClaim("roles").isMissing()) {
        throw new IllegalArgumentException("missing roles claim");
      }

      // Reload the user on every request: a deleted or demoted user loses access immediately,
      // and the roles come from the database, never from the token.
      // ponytail: one lookup per request; add a short-lived cache if it ever shows up in profiling.
      UserDetail user = userRepository.findById(Long.parseLong(jwt.getSubject()))
          .map(UserDetail::new)
          .orElseThrow(() -> new IllegalArgumentException("unknown user"));

      // Tokens issued before this claim existed count as version 0, so a deploy logs nobody out.
      Integer tokenVersion = jwt.getClaim("tokenVersion").asInt();
      if ((tokenVersion == null ? 0 : tokenVersion) != user.getUser().getTokenVersion()) {
        throw new IllegalArgumentException("revoked token");
      }

      SecurityContextHolder.getContext().setAuthentication(
          new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));

    } catch (JWTVerificationException | IllegalArgumentException e) {
      // NumberFormatException (non-numeric subject) is an IllegalArgumentException. Never log the token.
      log.debug("Rejected bearer token: {}", e.getClass().getSimpleName());
      SecurityContextHolder.clearContext();
      ErrorJson.write(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized", "Token invalide ou expiré");
      return;
    }

    chain.doFilter(request, response);
  }
}
