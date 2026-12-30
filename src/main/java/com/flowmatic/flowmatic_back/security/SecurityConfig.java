package com.flowmatic.flowmatic_back.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfigurationSource;

import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.security.filter.JWTAuthenticationFilter;
import com.flowmatic.flowmatic_back.security.filter.JWTAuthorizationFilter;

import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

  private static final long MINUTE = 60_000;

  private final CustomAuthenticationManager customAuthenticationManager;
  private final CorsConfigurationSource corsConfigurationSource;
  private final JwtTokenService jwtTokenService;
  private final UserRepository userRepository;

  public SecurityConfig(CustomAuthenticationManager customAuthenticationManager,
      CorsConfigurationSource corsConfigurationSource,
      JwtTokenService jwtTokenService, UserRepository userRepository) {
    this.userRepository = userRepository;
    this.customAuthenticationManager = customAuthenticationManager;
    this.corsConfigurationSource = corsConfigurationSource;
    this.jwtTokenService = jwtTokenService;
  }

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

    JWTAuthenticationFilter authenticationFilter = new JWTAuthenticationFilter(
        customAuthenticationManager, jwtTokenService);
    // POST only: the default URL matcher accepted any method, so PUT/PATCH checked passwords past the limiter.
    authenticationFilter.setRequiresAuthenticationRequestMatcher(RateLimitFilter.LOGIN);

    http
        .csrf(csrf -> csrf.disable())
        .cors(cors -> cors.configurationSource(corsConfigurationSource))
        .addFilterBefore(RateLimitFilter.forRegistration(
            new RateLimiter(5, MINUTE, System::currentTimeMillis)), JWTAuthenticationFilter.class)
        .addFilterBefore(RateLimitFilter.forLogin(
            new RateLimiter(10, MINUTE, System::currentTimeMillis),
            new RateLimiter(30, MINUTE, System::currentTimeMillis)), JWTAuthenticationFilter.class)
        .addFilterBefore(RateLimitFilter.forPublicQuote(
            // fail closed: 100k live IPs in one minute is an attack, and this endpoint is token-guessable.
            // ponytail: per-instance counters (limit x N instances); a botnet of 100k IPs can make newcomers wait one window.
            new RateLimiter(60, MINUTE, System::currentTimeMillis, 100_000, true), MINUTE / 1000), JWTAuthenticationFilter.class)
        .addFilterAfter(RateLimitFilter.forExtraction(
            new RateLimiter(10, 60 * MINUTE, System::currentTimeMillis)), AuthorizationFilter.class)
        // Unsplash (50 requests/h on the free plan) and Cloudinary are shared quotas: cap each user.
        .addFilterAfter(RateLimitFilter.forImageSearch(
            new RateLimiter(30, 60 * MINUTE, System::currentTimeMillis)), AuthorizationFilter.class)
        .addFilterAfter(RateLimitFilter.forImageUpload(
            new RateLimiter(30, 60 * MINUTE, System::currentTimeMillis)), AuthorizationFilter.class)
        .authorizeHttpRequests(auth -> auth
            .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
            .requestMatchers("/error").permitAll()
            .requestMatchers("/actuator/health/**").permitAll()
            // exactly one segment after /quotes/: the share token. Read-only, GET only.
            .requestMatchers(HttpMethod.GET, "/api/public/quotes/*").permitAll()
            .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
            .requestMatchers("/api/quotes/**").hasAnyRole("EMPLOYEE")
            .requestMatchers("/api/users/**").hasRole("ADMIN")
            .requestMatchers(HttpMethod.GET, "/api/agency").authenticated()
            .requestMatchers("/api/agency/**").hasRole("ADMIN")
            .requestMatchers("/api/uploads/**").authenticated()
            .anyRequest().authenticated())
        .addFilter(authenticationFilter)
        .addFilterAfter(
            new JWTAuthorizationFilter(customAuthenticationManager, jwtTokenService, userRepository),
            JWTAuthenticationFilter.class)
        // The page URL carries the share token: keep it out of the Referer sent to any third party.
        .headers(headers -> headers.referrerPolicy(
            referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
        .sessionManagement(session -> session
            .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(ex -> ex
            .authenticationEntryPoint((request, response, authException) ->
                ErrorJson.write(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized",
                    "Authentification requise"))
            .accessDeniedHandler((request, response, accessDenied) ->
                ErrorJson.write(response, HttpServletResponse.SC_FORBIDDEN, "Forbidden", "Accès refusé")));

    return http.build();
  }
}
