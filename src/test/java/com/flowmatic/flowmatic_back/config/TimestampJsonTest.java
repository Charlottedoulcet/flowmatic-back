package com.flowmatic.flowmatic_back.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;

import com.fasterxml.jackson.databind.ObjectMapper;

@JsonTest
class TimestampJsonTest {

  @Autowired ObjectMapper json;

  @Test
  void timestampsAreSentAsUtc() throws Exception {
    assertThat(json.writeValueAsString(LocalDateTime.of(2026, 1, 2, 14, 30))).isEqualTo("\"2026-01-02T14:30:00Z\"");
  }

  @Test
  void calendarDatesStayUnchanged() throws Exception {
    assertThat(json.writeValueAsString(LocalDate.of(2026, 4, 10))).isEqualTo("\"2026-04-10\"");
  }
}
