package com.flowmatic.flowmatic_back.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.flowmatic.flowmatic_back.exception.CloudinaryUploadException;

class CloudinaryServiceTest {

  @Test
  void returnsSecureUrl() {
    assertEquals("https://x/y.png", CloudinaryService.secureUrl(Map.of("secure_url", "https://x/y.png")));
  }

  @Test
  void missingOrBlankSecureUrlFails() {
    assertThrows(CloudinaryUploadException.class, () -> CloudinaryService.secureUrl(Map.of()));
    assertThrows(CloudinaryUploadException.class, () -> CloudinaryService.secureUrl(null));
    Map<String, Object> blank = new HashMap<>();
    blank.put("secure_url", " ");
    assertThrows(CloudinaryUploadException.class, () -> CloudinaryService.secureUrl(blank));
  }
}
