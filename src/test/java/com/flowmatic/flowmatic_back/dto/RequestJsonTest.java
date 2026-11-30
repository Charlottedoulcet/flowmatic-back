package com.flowmatic.flowmatic_back.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteCreateRequest;

/** Uses the application's real ObjectMapper (Spring Boot auto-configuration + application.properties). */
@JsonTest
class RequestJsonTest {

  @Autowired ObjectMapper mapper;

  @Test
  void decimalParticipantCount_isRejectedInsteadOfTruncated() {
    assertThatThrownBy(() -> mapper.readValue("{\"participantCount\":2.5}", QuoteCreateRequest.class))
        .isInstanceOf(JsonMappingException.class);
  }

  @Test
  void integerParticipantCount_isAccepted() throws Exception {
    assertThat(mapper.readValue("{\"participantCount\":2}", QuoteCreateRequest.class).getParticipantCount())
        .isEqualTo(2);
  }
}
