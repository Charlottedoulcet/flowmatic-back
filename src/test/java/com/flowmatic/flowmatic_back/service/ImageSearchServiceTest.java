package com.flowmatic.flowmatic_back.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClientResponseException;

import com.flowmatic.flowmatic_back.exception.ImageSearchException;

class ImageSearchServiceTest {

  private static RestClientResponseException http(int status) {
    return new RestClientResponseException("provider secret text", status, "x", new HttpHeaders(),
        "body".getBytes(StandardCharsets.UTF_8), null);
  }

  @Test
  void rateLimitHasDedicatedMessage() {
    ImageSearchException ex = ImageSearchService.toException(http(429));
    assertNotEquals(ImageSearchService.toException(http(500)).getMessage(), ex.getMessage());
    assertFalse(ex.getMessage().contains("secret"));
  }

  @Test
  void keepsCauseAndHidesProviderText() {
    RestClientResponseException cause = http(401);
    ImageSearchException ex = ImageSearchService.toException(cause);
    assertSame(cause, ex.getCause());
    assertFalse(ex.getMessage().contains("secret"));
    assertEquals(ImageSearchService.toException(http(500)).getMessage(), ex.getMessage());
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(ints = { 401, 403 })
  void authFailuresLogAtErrorLevel(int status) {
    try (var logs = new com.flowmatic.flowmatic_back.LogCapture(ImageSearchService.class)) {
      ImageSearchService.toException(http(status));
      assertEquals(1, logs.at(ch.qos.logback.classic.Level.ERROR).size());
      assertEquals(0, logs.at(ch.qos.logback.classic.Level.WARN).size());
      assertFalse(logs.allText().contains("secret"));
    }
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(ints = { 429, 500 })
  void otherFailuresLogAtWarnLevel(int status) {
    try (var logs = new com.flowmatic.flowmatic_back.LogCapture(ImageSearchService.class)) {
      ImageSearchService.toException(http(status));
      assertEquals(1, logs.at(ch.qos.logback.classic.Level.WARN).size());
      assertEquals(0, logs.at(ch.qos.logback.classic.Level.ERROR).size());
    }
  }
}
