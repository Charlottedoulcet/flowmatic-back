package com.flowmatic.flowmatic_back.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.flowmatic.flowmatic_back.dto.request.agency.AgencyUpdateRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.PaymentConditionRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteCreateRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteDayRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteSupplementRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteUpdateRequest;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class QuoteRequestValidationTest {

  private static ValidatorFactory factory;
  private static Validator validator;

  @BeforeAll
  static void init() {
    factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  @AfterAll
  static void close() {
    factory.close();
  }

  private static <T> Set<String> invalidFields(T bean) {
    return validator.validate(bean).stream()
        .map(v -> v.getPropertyPath().toString())
        .collect(Collectors.toSet());
  }

  private static QuoteCreateRequest valid() {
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
  void validRequest_hasNoViolation() {
    assertThat(validator.validate(valid())).isEmpty();
  }

  @Test
  void tooLongTitle_isRejected() {
    QuoteCreateRequest r = valid();
    r.setTitle("x".repeat(256));
    assertThat(invalidFields(r)).contains("title");
  }

  @Test
  void invalidClientEmail_isRejected() {
    QuoteCreateRequest r = valid();
    r.setClientEmail("not-an-email");
    assertThat(invalidFields(r)).contains("clientEmail");
  }

  @Test
  void explicitNullCurrency_isRejected() {
    QuoteCreateRequest r = valid();
    r.setCurrency(null);
    assertThat(invalidFields(r)).contains("currency");
  }

  @Test
  void currencyLongerThan3_isRejected() {
    QuoteCreateRequest r = valid();
    r.setCurrency("EURO");
    assertThat(invalidFields(r)).contains("currency");
  }

  @Test
  void endBeforeStart_isRejected() {
    QuoteCreateRequest r = valid();
    r.setEndDate(LocalDate.of(2026, 5, 31));
    assertThat(invalidFields(r)).contains("endDateOnOrAfterStartDate");
  }

  @Test
  void sameDayTrip_isAccepted() {
    QuoteCreateRequest r = valid();
    r.setEndDate(r.getStartDate());
    assertThat(validator.validate(r)).isEmpty();
  }

  @Test
  void coverImageUrl_mustBeHttps() {
    QuoteCreateRequest r = valid();
    r.setCoverImageUrl("http://example.com/a.jpg");
    assertThat(invalidFields(r)).contains("coverImageUrl");
    r.setCoverImageUrl("javascript:alert(1)");
    assertThat(invalidFields(r)).contains("coverImageUrl");
    r.setCoverImageUrl("https://example.com/a.jpg");
    assertThat(validator.validate(r)).isEmpty();
  }

  @Test
  void childListsOver60_areRejected() {
    QuoteCreateRequest r = valid();
    QuoteDayRequest day = new QuoteDayRequest();
    day.setDayNumber(1);
    day.setDate("Jour 1");
    day.setTitle("Arrivee");
    r.setDays(Collections.nCopies(61, day));
    assertThat(invalidFields(r)).contains("days");
  }

  @Test
  void childFieldTooLong_isRejected() {
    QuoteCreateRequest r = valid();
    QuoteDayRequest day = new QuoteDayRequest();
    day.setDayNumber(1);
    day.setDate("Jour 1");
    day.setTitle("x".repeat(256));
    r.setDays(List.of(day));
    assertThat(invalidFields(r)).contains("days[0].title");
  }

  @Test
  void updateRequest_sharesTheSameRules() {
    QuoteUpdateRequest r = new QuoteUpdateRequest();
    r.setTitle("Voyage");
    r.setClientName("Marie");
    r.setParticipantCount(2);
    r.setDestination("Lisbonne");
    r.setStartDate(LocalDate.of(2026, 6, 10));
    r.setEndDate(LocalDate.of(2026, 6, 1));
    r.setPricePerPerson(BigDecimal.TEN);
    r.setCurrency(null);
    assertThat(invalidFields(r)).contains("currency", "endDateOnOrAfterStartDate");
  }

  @Test
  void agency_validValuesPass() {
    AgencyUpdateRequest r = new AgencyUpdateRequest();
    r.setLogoUrl("https://res.cloudinary.com/x/logo.png");
    r.setPrimaryColor("#1A2b3C");
    r.setSecondaryColor("#000000");
    r.setTermsAndConditions("CGV");
    assertThat(validator.validate(r)).isEmpty();
  }

  @Test
  void agency_badColorsLogoAndTermsAreRejected() {
    AgencyUpdateRequest r = new AgencyUpdateRequest();
    r.setLogoUrl("http://insecure/logo.png");
    r.setPrimaryColor("red");
    r.setSecondaryColor("#12345");
    r.setTermsAndConditions("x".repeat(20_001));
    Set<ConstraintViolation<AgencyUpdateRequest>> v = validator.validate(r);
    assertThat(v).extracting(c -> c.getPropertyPath().toString())
        .containsExactlyInAnyOrder("logoUrl", "primaryColor", "secondaryColor", "termsAndConditions");
  }

  @Test
  void coverImageUrl_emptyOrNull_isAccepted() {
    QuoteCreateRequest r = valid();
    r.setCoverImageUrl("");
    assertThat(validator.validate(r)).isEmpty();
    r.setCoverImageUrl(null);
    assertThat(validator.validate(r)).isEmpty();
  }

  @Test
  void agency_emptyOrNullLogoUrl_isAccepted() {
    AgencyUpdateRequest r = new AgencyUpdateRequest();
    r.setLogoUrl("");
    assertThat(validator.validate(r)).isEmpty();
    r.setLogoUrl(null);
    assertThat(validator.validate(r)).isEmpty();
  }

  @Test
  void currency_mustBe3UppercaseLetters() {
    QuoteCreateRequest r = valid();
    for (String bad : new String[] { "", "eu", "eur", "E1R" }) {
      r.setCurrency(bad);
      assertThat(invalidFields(r)).contains("currency");
    }
  }

  @Test
  void supplementCurrency_nullOk_butEmptyOrMalformedRejected() {
    QuoteSupplementRequest s = new QuoteSupplementRequest();
    s.setDescription("Chambre single");
    s.setCurrency(null);
    assertThat(validator.validate(s)).isEmpty();
    s.setCurrency("USD");
    assertThat(validator.validate(s)).isEmpty();
    s.setCurrency("");
    assertThat(invalidFields(s)).contains("currency");
    s.setCurrency("us");
    assertThat(invalidFields(s)).contains("currency");
  }

  @Test
  void nullElementInAnyChildList_isRejected() {
    List<QuoteCreateRequest> requests = List.of(valid(), valid(), valid(), valid(), valid());
    requests.get(0).setDays(Collections.singletonList(null));
    requests.get(1).setInclusions(Collections.singletonList(null));
    requests.get(2).setSupplements(Collections.singletonList(null));
    requests.get(3).setPaymentConditions(Collections.singletonList(null));
    requests.get(4).setAccommodations(Collections.singletonList(null));
    List<String> expected = List.of("days[0].<list element>", "inclusions[0].<list element>", "supplements[0].<list element>",
        "paymentConditions[0].<list element>", "accommodations[0].<list element>");
    for (int i = 0; i < requests.size(); i++) {
      assertThat(invalidFields(requests.get(i))).containsExactly(expected.get(i));
    }
  }

  private static PaymentConditionRequest payment(String pct) {
    PaymentConditionRequest p = new PaymentConditionRequest();
    p.setDescription("Acompte");
    p.setDueDateDescription("À la réservation");
    p.setPercentage(new BigDecimal(pct));
    return p;
  }

  @Test
  void paymentPercentages_summingOver100_areRejected() {
    QuoteCreateRequest r = valid();
    r.setPaymentConditions(List.of(payment("60"), payment("40.01")));
    assertThat(invalidFields(r)).containsExactly("paymentConditionPercentagesWithinHundred");
    r.setPaymentConditions(List.of(payment("60"), payment("40")));
    assertThat(validator.validate(r)).isEmpty();
  }

  @Test
  void duplicateDayNumbers_areRejected() {
    QuoteCreateRequest r = valid();
    r.setDays(List.of(day(1), day(2), day(1)));
    assertThat(invalidFields(r)).containsExactly("dayNumbersUnique");
    r.setDays(List.of(day(1), day(2)));
    assertThat(validator.validate(r)).isEmpty();
  }

  private static QuoteDayRequest day(int n) {
    QuoteDayRequest d = new QuoteDayRequest();
    d.setDayNumber(n);
    d.setDate("Jour " + n);
    d.setTitle("Titre");
    return d;
  }

  @Test
  void supplementPricePerPerson_mustNotBeNegative() {
    QuoteSupplementRequest s = new QuoteSupplementRequest();
    s.setDescription("Single");
    s.setPricePerPerson(new BigDecimal("-0.01"));
    assertThat(invalidFields(s)).containsExactly("pricePerPerson");
    s.setPricePerPerson(BigDecimal.ZERO);
    assertThat(validator.validate(s)).isEmpty();
  }

  @Test
  void supplementTotalPrice_mustNotBeNegative() {
    QuoteSupplementRequest s = new QuoteSupplementRequest();
    s.setDescription("Single");
    s.setTotalPrice(new BigDecimal("-1.00"));
    assertThat(invalidFields(s)).containsExactly("totalPrice");
    s.setTotalPrice(BigDecimal.ZERO);
    assertThat(validator.validate(s)).isEmpty();
  }
}
