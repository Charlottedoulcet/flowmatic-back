package com.flowmatic.flowmatic_back.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.flowmatic.flowmatic_back.dto.request.auth.RegisterRequest;
import com.flowmatic.flowmatic_back.dto.request.user.UserCreateRequest;
import com.flowmatic.flowmatic_back.dto.request.user.UserUpdateRequest;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

class PasswordValidationTest {

  private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

  @Test
  void register_sevenCharPassword_rejectedWithFrenchMessage() {
    RegisterRequest r = new RegisterRequest();
    r.setAgencyName("A");
    r.setFirstName("A");
    r.setLastName("B");
    r.setEmail("a@b.com");
    r.setPassword("1234567");
    assertThat(validator.validate(r)).extracting("message")
        .containsExactly("Le mot de passe doit contenir au moins 8 caractères");
    r.setPassword("12345678");
    assertThat(validator.validate(r)).isEmpty();
  }

  @Test
  void userCreate_sevenCharPassword_rejected() {
    UserCreateRequest r = new UserCreateRequest();
    r.setFirstName("A");
    r.setLastName("B");
    r.setEmail("a@b.com");
    r.setRoles(Set.of("EMPLOYEE"));
    r.setPassword("1234567");
    assertThat(validator.validate(r)).hasSize(1);
    r.setPassword("12345678");
    assertThat(validator.validate(r)).isEmpty();
  }

  @Test
  void userUpdate_sevenCharPassword_rejected() {
    UserUpdateRequest r = new UserUpdateRequest();
    r.setFirstName("A");
    r.setLastName("B");
    r.setEmail("a@b.com");
    r.setRoles(Set.of("EMPLOYEE"));
    r.setPassword("1234567");
    assertThat(validator.validate(r)).hasSize(1);
    r.setPassword(null);
    assertThat(validator.validate(r)).isEmpty();
  }
}
