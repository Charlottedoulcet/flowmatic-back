package com.flowmatic.flowmatic_back.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.flowmatic.flowmatic_back.service.UserService;

class CustomAuthenticationManagerTest {

  @Test
  void unknownEmail_stillRunsBcryptAndFailsWithGenericMessage() {
    UserService userService = mock(UserService.class);
    BCryptPasswordEncoder encoder = mock(BCryptPasswordEncoder.class);
    when(encoder.encode(anyString())).thenReturn("$2a$10$dummy");
    when(userService.loadUserByUsername("ghost@x.com")).thenThrow(new UsernameNotFoundException("nope"));
    CustomAuthenticationManager manager = new CustomAuthenticationManager(userService, encoder);

    assertThatThrownBy(() -> manager.authenticate(
        new UsernamePasswordAuthenticationToken("ghost@x.com", "whatever")))
        .isInstanceOf(BadCredentialsException.class)
        .hasMessage("Identifiants invalides");

    verify(encoder, times(1)).matches("whatever", "$2a$10$dummy");
  }
}
