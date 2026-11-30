package com.flowmatic.flowmatic_back.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.flowmatic.flowmatic_back.dto.request.auth.RegisterRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteAccomodationRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteCreateRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteDayRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteInclusionRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteSupplementRequest;
import com.flowmatic.flowmatic_back.dto.request.user.UserCreateRequest;
import com.flowmatic.flowmatic_back.dto.request.user.UserUpdateRequest;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

/** Values the database cannot store must be a 400 validation error, not a generic 409 from the DB. */
class FieldBoundsValidationTest {

  private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

  private <T> Set<String> invalidFields(T bean) {
    return validator.validate(bean).stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
  }

  private static QuoteCreateRequest quote() {
    QuoteCreateRequest r = new QuoteCreateRequest();
    r.setTitle("Voyage");
    r.setClientName("Marie");
    r.setParticipantCount(2);
    r.setDestination("Lisbonne");
    r.setStartDate(LocalDate.of(2026, 6, 1));
    r.setEndDate(LocalDate.of(2026, 6, 10));
    r.setPricePerPerson(new BigDecimal("100"));
    return r;
  }

  @Test
  void register_overLongFields_areRejected() {
    RegisterRequest r = new RegisterRequest();
    r.setAgencyName("x".repeat(256));
    r.setFirstName("x".repeat(101));
    r.setLastName("x".repeat(101));
    r.setEmail("x".repeat(250) + "@b.com");
    r.setPassword("12345678");
    assertThat(invalidFields(r)).containsExactlyInAnyOrder("agencyName", "firstName", "lastName", "email");
  }

  @Test
  void userCreateAndUpdate_overLongFields_areRejected() {
    UserCreateRequest c = new UserCreateRequest();
    c.setFirstName("x".repeat(10_000));
    c.setLastName("x".repeat(101));
    c.setEmail("x".repeat(250) + "@b.com");
    c.setPassword("12345678");
    c.setRoles(Set.of("EMPLOYEE"));
    assertThat(invalidFields(c)).containsExactlyInAnyOrder("firstName", "lastName", "email");

    UserUpdateRequest u = new UserUpdateRequest();
    u.setFirstName("x".repeat(101));
    u.setLastName("x".repeat(101));
    u.setEmail("x".repeat(250) + "@b.com");
    u.setRoles(Set.of("EMPLOYEE"));
    assertThat(invalidFields(u)).containsExactlyInAnyOrder("firstName", "lastName", "email");
  }

  @Test
  void userNames_at100Chars_areAccepted() {
    UserCreateRequest c = new UserCreateRequest();
    c.setFirstName("x".repeat(100));
    c.setLastName("x".repeat(100));
    c.setEmail("a@b.com");
    c.setPassword("12345678");
    c.setRoles(Set.of("EMPLOYEE"));
    assertThat(validator.validate(c)).isEmpty();
  }

  @Test
  void quotePrice_beyondNumeric10_2_isRejected() {
    QuoteCreateRequest r = quote();
    r.setPricePerPerson(new BigDecimal("1e30"));
    assertThat(invalidFields(r)).containsExactly("pricePerPerson");
    r.setPricePerPerson(new BigDecimal("100000000"));
    assertThat(invalidFields(r)).containsExactly("pricePerPerson");
    r.setPricePerPerson(new BigDecimal("99999999.99"));
    assertThat(validator.validate(r)).isEmpty();
  }

  @Test
  void supplementPrices_beyondNumeric10_2_areRejected() {
    QuoteSupplementRequest s = new QuoteSupplementRequest();
    s.setDescription("Single");
    s.setPricePerPerson(new BigDecimal("1e30"));
    s.setTotalPrice(new BigDecimal("1e30"));
    assertThat(invalidFields(s)).containsExactlyInAnyOrder("pricePerPerson", "totalPrice");
  }

  @Test
  void longTextFields_over5000Chars_areRejected() {
    String tooLong = "x".repeat(5001);
    QuoteCreateRequest r = quote();
    r.setTravelWishes(tooLong);
    QuoteDayRequest day = new QuoteDayRequest();
    day.setDayNumber(1);
    day.setDate("J1");
    day.setTitle("Arrivée");
    day.setDescription(tooLong);
    day.setIncludedInDay(tooLong);
    r.setDays(List.of(day));
    QuoteInclusionRequest inc = new QuoteInclusionRequest();
    inc.setDescription(tooLong);
    inc.setIncluded(true);
    r.setInclusions(List.of(inc));
    QuoteAccomodationRequest acc = new QuoteAccomodationRequest();
    acc.setName("Hôtel");
    acc.setLocation("Lisbonne");
    acc.setDisplayOrder(1);
    acc.setDescription(tooLong);
    r.setAccommodations(List.of(acc));
    assertThat(invalidFields(r)).containsExactlyInAnyOrder("travelWishes", "days[0].description",
        "days[0].includedInDay", "inclusions[0].description", "accommodations[0].description");

    r.setTravelWishes("x".repeat(5000));
    day.setDescription("x".repeat(5000));
    assertThat(invalidFields(r)).doesNotContain("travelWishes", "days[0].description");
  }
}
