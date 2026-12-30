package com.flowmatic.flowmatic_back.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import java.io.IOException;
import java.net.SocketTimeoutException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.flowmatic.flowmatic_back.LogCapture;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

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

  private static final String GENERIC = "L'extraction du PDF a échoué. Veuillez réessayer.";

  private PdfExtractionService serviceWith(MockRestServiceServer[] holder) {
    RestClient.Builder builder = RestClient.builder();
    holder[0] = MockRestServiceServer.bindTo(builder).build();
    var svc = new PdfExtractionService(new ObjectMapper(), builder.build());
    ReflectionTestUtils.setField(svc, "apiKey", "test-key");
    return svc;
  }

  private static MockMultipartFile validPdf() {
    return new MockMultipartFile("file", "a.pdf", "application/pdf", "%PDF-1.7 body".getBytes());
  }

  @ParameterizedTest
  @ValueSource(ints = { 401, 429, 500 })
  void anthropicHttpErrorsMapToGenericExtractionFailure(int status) {
    var server = new MockRestServiceServer[1];
    var svc = serviceWith(server);
    server[0].expect(requestTo("https://api.anthropic.com/v1/messages")).andExpect(method(HttpMethod.POST))
        .andRespond(withStatus(HttpStatus.valueOf(status)).body("PROVIDER-SECRET-TEXT"));

    try (var logs = new LogCapture(PdfExtractionService.class)) {
      var ex = assertThrows(ExtractionFailedException.class, () -> svc.extractFromPdf(validPdf()));
      assertEquals(GENERIC, ex.getMessage());
      assertFalse(ex.getMessage().contains("SECRET"));
      assertTrue(logs.allText().contains(String.valueOf(status)));
      assertFalse(logs.allText().contains("PROVIDER-SECRET-TEXT"));
    }
    server[0].verify();
  }

  @Test
  void anthropicTimeoutMapsToGenericExtractionFailure() {
    var server = new MockRestServiceServer[1];
    var svc = serviceWith(server);
    server[0].expect(requestTo("https://api.anthropic.com/v1/messages"))
        .andRespond(withException(new SocketTimeoutException("Read timed out")));

    var ex = assertThrows(ExtractionFailedException.class, () -> svc.extractFromPdf(validPdf()));
    assertEquals(GENERIC, ex.getMessage());
    assertNotNull(ex.getCause());
  }

  private static String event(String json) {
    return "event: x\ndata: " + json + "\n\n";
  }

  private static String textDelta(String text) {
    return event("{\"type\":\"content_block_delta\",\"delta\":{\"type\":\"text_delta\",\"text\":"
        + new ObjectMapper().valueToTree(text) + "}}");
  }

  private static String stop(String reason) {
    return event("{\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"" + reason + "\"}}");
  }

  private PdfExtractionService serviceStreaming(String events) {
    var server = new MockRestServiceServer[1];
    var svc = serviceWith(server);
    server[0].expect(requestTo("https://api.anthropic.com/v1/messages"))
        .andExpect(jsonPath("$.stream").value(true))
        .andRespond(withSuccess(events.getBytes(StandardCharsets.UTF_8), MediaType.TEXT_EVENT_STREAM));
    return svc;
  }

  @Test
  void streamedAnswerIsAssembled() {
    var svc = serviceStreaming(event("{\"type\":\"ping\"}") + textDelta("{\"title\":\"Séjour ")
        + textDelta("à Bali\"}") + stop("end_turn"));

    assertEquals("Séjour à Bali", svc.extractFromPdf(validPdf()).getTitle());
  }

  @Test
  void asksSonnetAtLowEffortWithRoomForThinking() {
    var server = new MockRestServiceServer[1];
    var svc = serviceWith(server);
    server[0].expect(requestTo("https://api.anthropic.com/v1/messages"))
        .andExpect(jsonPath("$.model").value("claude-sonnet-5-6"))
        .andExpect(jsonPath("$.output_config.effort").value("low"))
        .andExpect(jsonPath("$.max_tokens").value(32000))
        .andRespond(withSuccess((textDelta("{}") + stop("end_turn")).getBytes(StandardCharsets.UTF_8),
            MediaType.TEXT_EVENT_STREAM));

    svc.extractFromPdf(validPdf());

    server[0].verify();
  }

  @Test
  void streamCutBeforeTheEndFails() {
    // Valid JSON on purpose: only the missing stop_reason shows that the answer is incomplete.
    var svc = serviceStreaming(textDelta("{\"title\":\"Bali\"}"));

    var ex = assertThrows(ExtractionFailedException.class, () -> svc.extractFromPdf(validPdf()));
    assertEquals(GENERIC, ex.getMessage());
  }

  @Test
  void streamedMaxTokensSaysPdfTooLong() {
    var svc = serviceStreaming(textDelta("{") + stop("max_tokens"));

    var ex = assertThrows(ExtractionFailedException.class, () -> svc.extractFromPdf(validPdf()));
    assertTrue(ex.getMessage().contains("trop long"));
  }

  @Test
  void unicodeLineSeparatorStaysInsideTheText() {
    var svc = serviceStreaming(textDelta("{\"title\":\"A" + (char) 0x2028 + "B\"}") + stop("end_turn"));

    assertEquals("A" + (char) 0x2028 + "B", svc.extractFromPdf(validPdf()).getTitle());
  }

  @Test
  void promptAsksForIsoTripDates() throws IOException {
    String prompt = new ClassPathResource("prompts/extraction-prompt.txt").getContentAsString(StandardCharsets.UTF_8);
    assertTrue(prompt.contains("\"startDate\": string (yyyy-MM-dd format)"));
    assertTrue(prompt.contains("\"endDate\": string (yyyy-MM-dd format)"));
    assertFalse(prompt.contains("dd/MM/yyyy"));
  }

  @Test
  void promptPicksTheSmallestGroupPriceAndKeepsTheSingleSupplement() throws IOException {
    String prompt = new ClassPathResource("prompts/extraction-prompt.txt").getContentAsString(StandardCharsets.UTF_8);
    assertTrue(prompt.contains("use the price of the smallest group"));
    assertTrue(prompt.contains("single room supplement"));
  }

  @Test
  void promptKeepsCancellationOutOfPaymentConditions() throws IOException {
    String prompt = new ClassPathResource("prompts/extraction-prompt.txt").getContentAsString(StandardCharsets.UTF_8);
    assertTrue(prompt.contains("Cancellation terms are NOT a payment condition"));
    assertTrue(prompt.contains("only if every other payment has a percentage"));
    assertTrue(prompt.contains("With neither, paymentConditions is an empty array"));
    assertTrue(prompt.contains("one entry per stay, including hotels the PDF does not name"));
  }
}
