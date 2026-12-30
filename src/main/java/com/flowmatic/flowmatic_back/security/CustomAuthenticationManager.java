package com.flowmatic.flowmatic_back.security;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import org.springframework.stereotype.Component;

import com.flowmatic.flowmatic_back.service.UserService;

@Component
public class CustomAuthenticationManager implements AuthenticationManager {

  private final UserService userService;
  private final BCryptPasswordEncoder passwordEncoder;
  // Compared against when the email is unknown, so response time does not reveal which emails exist.
  private final String dummyHash;

  public CustomAuthenticationManager(UserService userservice, BCryptPasswordEncoder passwordEncoder) {
    this.userService = userservice;
    this.passwordEncoder = passwordEncoder;
    this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
  }

  @Override
  public Authentication authenticate(Authentication authentication) throws AuthenticationException {
    UserDetail userDetail;
    try {
      userDetail = (UserDetail) userService.loadUserByUsername(authentication.getName());
    } catch (UsernameNotFoundException e) {
      userDetail = null;
    }

    String rawPassword = String.valueOf(authentication.getCredentials());
    boolean matches = passwordEncoder.matches(rawPassword, userDetail != null ? userDetail.getPassword() : dummyHash);

    if (userDetail == null || !matches) {
      throw new BadCredentialsException("Identifiants invalides");
    }

    return new UsernamePasswordAuthenticationToken(
        userDetail,
        userDetail.getPassword(),
        userDetail.getAuthorities());
  }
}
