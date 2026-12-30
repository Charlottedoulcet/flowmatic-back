package com.flowmatic.flowmatic_back.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowmatic.flowmatic_back.dto.response.quote.ExtractionResponse;
import com.flowmatic.flowmatic_back.exception.BadRequestException;
import com.flowmatic.flowmatic_back.exception.ExtractionFailedException;
import com.flowmatic.flowmatic_back.exception.LogSafe;

@Service
public class PdfExtractionService {

  private static final Logger log = LoggerFactory.getLogger(PdfExtractionService.class);
  private static final String GENERIC_FAILURE = "L'extraction du PDF a échoué. Veuillez réessayer.";

  private final RestClient restClient;
  private final ObjectMapper objectMapper;

  @Value("${ANTHROPIC_API_KEY}")
  private String apiKey;

  private static final String MODEL = "claude-sonnet-5-6";
  private static final String API_URL = "https://api.anthropic.com/v1/messages";
  private static final long MAX_PDF_SIZE_BYTES = 10 * 1024 * 1024;

  @Autowired
  public PdfExtractionService(ObjectMapper objectMapper) {
    this(objectMapper, defaultClient());
  }

  /** Lets tests inject a RestClient bound to a mock server. */
  PdfExtractionService(ObjectMapper objectMapper, RestClient restClient) {
    this.restClient = restClient;
    this.objectMapper = objectMapper;
  }

  private static RestClient defaultClient() {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofSeconds(10));
    factory.setReadTimeout(Duration.ofSeconds(180));
    return RestClient.builder().requestFactory(factory).build();
  }

  public ExtractionResponse extractFromPdf(MultipartFile file) {
    if (!"application/pdf".equals(file.getContentType())) {
      throw new BadRequestException("Seuls les fichiers PDF sont acceptés");
    }
    if (file.getSize() > MAX_PDF_SIZE_BYTES) {
      throw new BadRequestException("Le fichier PDF ne doit pas dépasser 10 Mo");
    }

    try {
      byte[] pdfBytes = file.getBytes();
      if (!isPdf(pdfBytes)) {
        throw new BadRequestException("Le fichier n'est pas un PDF valide");
      }
      String base64Pdf = Base64.getEncoder().encodeToString(pdfBytes);

      String prompt = new ClassPathResource("prompts/extraction-prompt.txt")
          .getContentAsString(StandardCharsets.UTF_8);

      Map<String, Object> requestBody = Map.of(
          "model", MODEL,
          "max_tokens", 32000, // thinking counts against this limit too
          // The extraction is mostly copying: more thinking only makes the user wait.
          "output_config", Map.of("effort", "low"),
          // A long extraction sent in one block leaves the connection silent for over a minute, and it gets cut.
          "stream", true,
          "messages", List.of(
              Map.of("role", "user", "content", List.of(
                  Map.of(
                      "type", "document",
                      "source", Map.of(
                          "type", "base64",
                          "media_type", "application/pdf",
                          "data", base64Pdf)),
                  Map.of("type", "text", "text", prompt)))));

      byte[] events = restClient.post()
          .uri(API_URL)
          .header("x-api-key", apiKey)
          .header("anthropic-version", "2023-06-01")
          .header("Content-Type", "application/json")
          .body(requestBody)
          .retrieve()
          .body(byte[].class);

      return parseResponse(assembleStream(events));

    } catch (IOException | RestClientException e) {
      log.warn("PDF extraction call failed: {}", LogSafe.describe(e));
      throw new ExtractionFailedException(GENERIC_FAILURE, e);
    }
  }

  /** Rebuilds the non-streamed response shape from the server-sent events. */
  private String assembleStream(byte[] events) throws IOException {
    if (events == null) {
      return null;
    }
    StringBuilder text = new StringBuilder();
    String stopReason = null;
    for (String line : new String(events, StandardCharsets.UTF_8).split("\r\n|\r|\n")) {
      if (!line.startsWith("data:")) {
        continue;
      }
      JsonNode delta = objectMapper.readTree(line.substring(5)).path("delta");
      text.append(delta.path("text").asText(""));
      stopReason = delta.path("stop_reason").asText(stopReason);
    }
    // No stop reason: the stream was cut or Anthropic sent an error event, so the text is incomplete.
    if (stopReason == null) {
      log.warn("Anthropic stream ended without a stop reason");
      throw new ExtractionFailedException(GENERIC_FAILURE);
    }
    return objectMapper.writeValueAsString(
        Map.of("stop_reason", stopReason, "content", List.of(Map.of("text", text.toString()))));
  }

  static boolean isPdf(byte[] bytes) {
    return bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F'
        && bytes[4] == '-';
  }

  /** Extracts the JSON object from model output, tolerating code fences and surrounding prose. */
  static String stripFences(String text) {
    String t = text.trim();
    int start = t.indexOf('{');
    int end = t.lastIndexOf('}');
    return start >= 0 && end > start ? t.substring(start, end + 1) : t;
  }

  ExtractionResponse parseResponse(String rawResponse) {
    try {
      if (rawResponse == null) {
        throw new ExtractionFailedException(GENERIC_FAILURE);
      }
      JsonNode root = objectMapper.readTree(rawResponse);
      JsonNode text = root.path("content").path(0).path("text");
      if (!text.isTextual()) {
        log.warn("Anthropic response has no text content");
        throw new ExtractionFailedException(GENERIC_FAILURE);
      }
      if ("max_tokens".equals(root.path("stop_reason").asText())) {
        log.warn("Anthropic response truncated (max_tokens)");
        throw new ExtractionFailedException("Le PDF est trop long pour être analysé en une fois.");
      }
      return objectMapper.readValue(stripFences(text.asText()), ExtractionResponse.class);
    } catch (IOException e) {
      log.warn("Could not parse extraction output: {}", e.getClass().getSimpleName());
      throw new ExtractionFailedException(GENERIC_FAILURE, e);
    }
  }
}
