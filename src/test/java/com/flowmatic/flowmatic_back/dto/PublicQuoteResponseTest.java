package com.flowmatic.flowmatic_back.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowmatic.flowmatic_back.dto.response.share.PublicQuoteResponse;
import com.flowmatic.flowmatic_back.entity.Agency;
import com.flowmatic.flowmatic_back.entity.PaymentCondition;
import com.flowmatic.flowmatic_back.entity.Quote;
import com.flowmatic.flowmatic_back.entity.QuoteAccommodation;
import com.flowmatic.flowmatic_back.entity.QuoteDay;
import com.flowmatic.flowmatic_back.entity.QuoteInclusion;
import com.flowmatic.flowmatic_back.entity.QuoteSupplement;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;

/** The public view is a whitelist: this test lists every key a client may ever see. Adding a field must be deliberate. */
class PublicQuoteResponseTest {

  private static Set<String> keys(JsonNode node) {
    Set<String> keys = new TreeSet<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  @Test
  void jsonKeys_areExactlyTheClientPreviewWhitelist_andNoInternalValueLeaks() throws Exception {
    Agency agency = new Agency();
    agency.setId(77L);
    agency.setName("Agence Soleil");
    agency.setLogoUrl("https://img/logo.png");
    agency.setPrimaryColor("#112233");
    agency.setSecondaryColor("#445566");
    agency.setTermsAndConditions("CGV");
    User creator = new User();
    creator.setId(88L);
    creator.setEmail("internal.employee@agency.com");
    creator.setFirstName("Alice");
    creator.setLastName("Interne");
    Quote q = new Quote();
    q.setId(4242L);
    q.setAgency(agency);
    q.setCreatedBy(creator);
    q.setStatus(QuoteStatus.SIGNED);
    q.setClientName("Marie Client");
    q.setClientEmail("secret.client@mail.com");
    q.setReferenceNumber("DEV-2026-0001");
    q.setTitle("Safari");
    q.setParticipantCount(2);
    q.setDestination("Kenya");
    q.setTravelWishes("Voir des lions");
    q.setStartDate(LocalDate.of(2026, 9, 1));
    q.setEndDate(LocalDate.of(2026, 9, 8));
    q.setPricePerPerson(new BigDecimal("1999.00"));
    q.setCurrency("EUR");
    q.setCoverImageUrl("https://img/cover.jpg");
    q.setSignedAt(java.time.LocalDateTime.of(2026, 5, 1, 9, 0));
    QuoteDay day = new QuoteDay();
    day.setId(1001L);
    day.setQuote(q);
    day.setDayNumber(1);
    day.setDate("1 sept");
    day.setTitle("Arrivée");
    day.setSummary("s");
    day.setNightLocation("Nairobi");
    day.setDescription("d");
    day.setTransportDuration("2h");
    day.setAccommodationName("Lodge");
    day.setAccommodationLocation("Mara");
    day.setRoomType("Double");
    day.setMeals("PDJ");
    day.setIncludedInDay("Safari");
    q.setDays(new ArrayList<>(List.of(day)));
    QuoteAccommodation acc = new QuoteAccommodation();
    acc.setId(1002L);
    acc.setName("Lodge");
    acc.setLocation("Mara");
    acc.setRating("5");
    acc.setDescription("Beau");
    acc.setDisplayOrder(1);
    q.setAccommodations(new ArrayList<>(List.of(acc)));
    QuoteInclusion inc = new QuoteInclusion();
    inc.setId(1003L);
    inc.setDescription("Vols");
    inc.setIncluded(true);
    q.setInclusions(new ArrayList<>(List.of(inc)));
    QuoteSupplement sup = new QuoteSupplement();
    sup.setId(1004L);
    sup.setDescription("Single");
    sup.setPricePerPerson(new BigDecimal("100.00"));
    sup.setTotalPrice(new BigDecimal("200.00"));
    sup.setCurrency("EUR");
    q.setSupplements(new ArrayList<>(List.of(sup)));
    PaymentCondition pc = new PaymentCondition();
    pc.setId(1005L);
    pc.setDescription("Acompte");
    pc.setPercentage(new BigDecimal("30.00"));
    pc.setDueDateDescription("A la signature");
    q.setPaymentConditions(new ArrayList<>(List.of(pc)));

    String raw = new ObjectMapper().findAndRegisterModules()
        .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS) // Boot default
        .writeValueAsString(PublicQuoteResponse.from(q, Instant.parse("2026-07-01T00:00:00Z")));
    JsonNode json = new ObjectMapper().readTree(raw);

    assertThat(keys(json)).containsExactly("agency", "quote", "validUntil");
    assertThat(keys(json.get("agency"))).containsExactly("logoUrl", "name", "primaryColor", "secondaryColor",
        "termsAndConditions");
    assertThat(keys(json.get("quote"))).containsExactly("accommodations", "clientName", "coverImageUrl", "currency",
        "days", "destination", "endDate", "inclusions", "participantCount", "paymentConditions", "pricePerPerson",
        "referenceNumber", "startDate", "supplements", "title", "travelWishes");
    assertThat(keys(json.get("quote").get("days").get(0))).containsExactly("accommodationLocation",
        "accommodationName", "date", "dayNumber", "description", "includedInDay", "meals", "nightLocation",
        "roomType", "summary", "title", "transportDuration");
    assertThat(keys(json.get("quote").get("accommodations").get(0)))
        .containsExactly("description", "location", "name", "rating");
    assertThat(keys(json.get("quote").get("inclusions").get(0))).containsExactly("description", "included");
    assertThat(keys(json.get("quote").get("supplements").get(0)))
        .containsExactly("currency", "description", "pricePerPerson", "totalPrice");
    assertThat(keys(json.get("quote").get("paymentConditions").get(0)))
        .containsExactly("description", "dueDateDescription", "percentage");
    // belt and braces: none of the internal values appears anywhere in the payload
    assertThat(raw).doesNotContain("internal.employee@agency.com", "secret.client@mail.com", "Interne", "4242",
        "77", "88", "SIGNED", "1001");
    assertThat(json.get("quote").get("pricePerPerson").decimalValue()).isEqualByComparingTo("1999.00");
    assertThat(json.get("validUntil").asText()).isEqualTo("2026-07-01T00:00:00Z");
  }
}
