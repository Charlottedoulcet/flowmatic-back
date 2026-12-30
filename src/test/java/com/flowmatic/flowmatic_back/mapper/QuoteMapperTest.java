package com.flowmatic.flowmatic_back.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.flowmatic.flowmatic_back.dto.request.quote.QuoteAccomodationRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteCreateRequest;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteListResponse;
import com.flowmatic.flowmatic_back.entity.Agency;
import com.flowmatic.flowmatic_back.entity.Quote;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteResponse;
import java.time.LocalDateTime;

class QuoteMapperTest {

  private final QuoteMapper mapper = Mappers.getMapper(QuoteMapper.class);

  @Test
  void toEntity_keepsAccommodationsAndLinksThemToQuote() {
    QuoteAccomodationRequest acc = new QuoteAccomodationRequest();
    acc.setName("Hotel Mamounia");
    acc.setLocation("Marrakech");
    acc.setDisplayOrder(1);
    QuoteCreateRequest request = new QuoteCreateRequest();
    request.setAccommodations(java.util.List.of(acc));

    Quote quote = mapper.toEntity(request, new Agency(), new User());

    assertThat(quote.getAccommodations()).hasSize(1);
    assertThat(quote.getAccommodations().get(0).getName()).isEqualTo("Hotel Mamounia");
    assertThat(quote.getAccommodations().get(0).getQuote()).isSameAs(quote);
  }

  @Test
  void toListResponse_exposesParticipantCount() {
    Quote quote = new Quote();
    quote.setParticipantCount(4);

    QuoteListResponse response = mapper.toListResponse(quote);

    assertThat(response.getParticipantCount()).isEqualTo(4);
  }

  @Test
  void responses_exposeSignedAt() {
    Quote quote = new Quote();
    LocalDateTime t = LocalDateTime.of(2026, 1, 1, 10, 0);
    quote.setSignedAt(t);

    assertThat(mapper.toListResponse(quote).getSignedAt()).isEqualTo(t);
    assertThat(mapper.toResponse(quote).getSignedAt()).isEqualTo(t);
  }

  @Test
  void toListResponse_exposesCurrencyAndDefaultsToEurWhenNull() {
    Quote usd = new Quote();
    usd.setCurrency("USD");
    Quote none = new Quote();
    none.setCurrency(null);

    assertThat(mapper.toListResponse(usd).getCurrency()).isEqualTo("USD");
    assertThat(mapper.toListResponse(none).getCurrency()).isEqualTo("EUR");
  }
}
