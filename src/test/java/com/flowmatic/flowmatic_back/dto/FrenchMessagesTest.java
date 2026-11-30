package com.flowmatic.flowmatic_back.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.flowmatic.flowmatic_back.dto.request.auth.RegisterRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.PaymentConditionRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteAccomodationRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.StatusUpdateRequest;
import com.flowmatic.flowmatic_back.dto.request.user.UserCreateRequest;
import com.flowmatic.flowmatic_back.dto.request.user.UserUpdateRequest;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

/** Every user-facing validation message is explicit French, whatever the server locale is. */
class FrenchMessagesTest {

  private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
  private Locale previous;

  @BeforeEach
  void forceEnglishLocale() {
    previous = Locale.getDefault();
    Locale.setDefault(Locale.ENGLISH); // would produce Hibernate's English defaults
  }

  @AfterEach
  void restoreLocale() {
    Locale.setDefault(previous);
  }

  private <T> Set<String> messages(T bean) {
    return validator.validate(bean).stream().map(v -> v.getMessage()).collect(Collectors.toSet());
  }

  @Test
  void register_blankAndInvalidEmail() {
    assertThat(messages(new RegisterRequest())).containsExactlyInAnyOrder(
        "Le nom de l'agence est obligatoire", "Le prénom est obligatoire", "Le nom est obligatoire",
        "L'adresse e-mail est obligatoire", "Le mot de passe est obligatoire");
    RegisterRequest r = new RegisterRequest();
    r.setAgencyName("A");
    r.setFirstName("A");
    r.setLastName("B");
    r.setPassword("12345678");
    r.setEmail("not-an-email");
    assertThat(messages(r)).containsExactly("L'adresse e-mail est invalide");
  }

  @Test
  void userCreateAndUpdate_blankFieldsEmptyRolesAndInvalidEmail() {
    assertThat(messages(new UserCreateRequest())).containsExactlyInAnyOrder(
        "Le prénom est obligatoire", "Le nom est obligatoire", "L'adresse e-mail est obligatoire",
        "Le mot de passe est obligatoire", "Au moins un rôle est requis");
    assertThat(messages(new UserUpdateRequest())).containsExactlyInAnyOrder(
        "Le prénom est obligatoire", "Le nom est obligatoire", "L'adresse e-mail est obligatoire",
        "Au moins un rôle est requis");
    UserUpdateRequest u = new UserUpdateRequest();
    u.setFirstName("A");
    u.setLastName("B");
    u.setRoles(Set.of("EMPLOYEE"));
    u.setEmail("not-an-email");
    assertThat(messages(u)).containsExactly("L'adresse e-mail est invalide");
  }

  @Test
  void accommodationDisplayOrder() {
    QuoteAccomodationRequest a = new QuoteAccomodationRequest();
    a.setName("H");
    a.setLocation("L");
    assertThat(messages(a)).containsExactly("L'ordre d'affichage est obligatoire");
    a.setDisplayOrder(0);
    assertThat(messages(a)).containsExactly("L'ordre d'affichage doit être >= 1");
  }

  @Test
  void typosFixed() {
    assertThat(messages(new StatusUpdateRequest())).containsExactly("Le statut est obligatoire");
    assertThat(messages(new PaymentConditionRequest())).contains("La description est obligatoire");
  }
}
