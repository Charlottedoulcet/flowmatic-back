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

  @Test
  void password_over72Bytes_rejectedOnEveryDto() {
    String ascii73 = "a".repeat(73);
    String multiByte = "é".repeat(40); // 40 characters but 80 UTF-8 bytes
    String ascii72 = "a".repeat(72);

    for (String bad : new String[] { ascii73, multiByte }) {
      RegisterRequest reg = new RegisterRequest();
      reg.setAgencyName("A");
      reg.setFirstName("A");
      reg.setLastName("B");
      reg.setEmail("a@b.com");
      reg.setPassword(bad);
      assertThat(validator.validate(reg)).extracting("message")
          .containsExactly("Le mot de passe est trop long (72 octets maximum)");

      UserCreateRequest create = new UserCreateRequest();
      create.setFirstName("A");
      create.setLastName("B");
      create.setEmail("a@b.com");
      create.setRoles(Set.of("EMPLOYEE"));
      create.setPassword(bad);
      assertThat(validator.validate(create)).hasSize(1);

      UserUpdateRequest update = new UserUpdateRequest();
      update.setFirstName("A");
      update.setLastName("B");
      update.setEmail("a@b.com");
      update.setRoles(Set.of("EMPLOYEE"));
      update.setPassword(bad);
      assertThat(validator.validate(update)).hasSize(1);
    }

    RegisterRequest ok = new RegisterRequest();
    ok.setAgencyName("A");
    ok.setFirstName("A");
    ok.setLastName("B");
    ok.setEmail("a@b.com");
    ok.setPassword(ascii72);
    assertThat(validator.validate(ok)).isEmpty();
  }
}
