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
}
