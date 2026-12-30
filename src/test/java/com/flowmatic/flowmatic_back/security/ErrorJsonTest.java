package com.flowmatic.flowmatic_back.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

class ErrorJsonTest {

  @Test
  void timestampCarriesItsZone() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();

    ErrorJson.write(response, 401, "Unauthorized", "non");

    assertThat(response.getContentAsString()).containsPattern("\"timestamp\":\"[0-9T:.-]+Z\"");
  }
}
