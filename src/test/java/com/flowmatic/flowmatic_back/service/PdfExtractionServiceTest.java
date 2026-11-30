package com.flowmatic.flowmatic_back.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowmatic.flowmatic_back.exception.BadRequestException;
import com.flowmatic.flowmatic_back.exception.ExtractionFailedException;

class PdfExtractionServiceTest {

  private final PdfExtractionService service = new PdfExtractionService(
      new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false));

  private static String anthropic(String stopReason, String text) {
    return "{\"stop_reason\":\"" + stopReason + "\",\"content\":[{\"type\":\"text\",\"text\":"
        + new ObjectMapper().valueToTree(text) + "}]}";
  }

  @Test
  void magicBytes() {
    assertTrue(PdfExtractionService.isPdf("%PDF-1.7 rest".getBytes(StandardCharsets.US_ASCII)));
    assertFalse(PdfExtractionService.isPdf("<html>".getBytes(StandardCharsets.US_ASCII)));
    assertFalse(PdfExtractionService.isPdf(new byte[0]));
  }

  @Test
  void fakePdfContentTypeIsRejectedAsBadRequest() {
    var file = new MockMultipartFile("file", "a.pdf", "application/pdf", "not a pdf".getBytes());
    assertThrows(BadRequestException.class, () -> service.extractFromPdf(file));
  }

  @Test
  void nonPdfContentTypeIsRejectedAsBadRequest() {
    var file = new MockMultipartFile("file", "a.png", "image/png", "%PDF-1".getBytes());
    assertThrows(BadRequestException.class, () -> service.extractFromPdf(file));
  }

  @Test
  void stripsFences() {
    assertEquals("{\"a\":1}", PdfExtractionService.stripFences("```json\n{\"a\":1}\n```"));
    assertEquals("{\"a\":1}", PdfExtractionService.stripFences("```\n{\"a\":1}\n```"));
    assertEquals("{\"a\":1}", PdfExtractionService.stripFences("Voici:\n```json\n{\"a\":1}\n```\nFin"));
    assertEquals("{\"a\":1}", PdfExtractionService.stripFences("  {\"a\":1}  "));
    assertEquals("{\"a\":1}", PdfExtractionService.stripFences("Result: {\"a\":1} done"));
  }

  @Test
  void parsesValidResponse() {
    assertNotNull(service.parseResponse(anthropic("end_turn", "```json\n{}\n```")));
  }

  @Test
  void emptyContentFails() {
    assertThrows(ExtractionFailedException.class, () -> service.parseResponse("{\"content\":[]}"));
    assertThrows(ExtractionFailedException.class, () -> service.parseResponse("{}"));
    assertThrows(ExtractionFailedException.class, () -> service.parseResponse(null));
  }

  @Test
  void maxTokensSaysPdfTooLong() {
    var ex = assertThrows(ExtractionFailedException.class,
        () -> service.parseResponse(anthropic("max_tokens", "{")));
    assertTrue(ex.getMessage().contains("trop long"));
  }

  @Test
  void invalidJsonKeepsCauseAndHidesDetails() {
    var ex = assertThrows(ExtractionFailedException.class,
        () -> service.parseResponse(anthropic("end_turn", "not json at all")));
    assertNotNull(ex.getCause());
    assertFalse(ex.getMessage().contains("Unrecognized"));
    assertFalse(ex.getMessage().contains("not json"));
  }
}
