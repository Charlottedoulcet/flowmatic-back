package com.flowmatic.flowmatic_back.service;

import java.time.Duration;
import java.util.List;
import java.util.stream.StreamSupport;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowmatic.flowmatic_back.dto.response.image.ImageResultResponse;
import com.flowmatic.flowmatic_back.exception.ImageSearchException;
import com.flowmatic.flowmatic_back.exception.LogSafe;

@Service
public class ImageSearchService {

  private static final Logger log = LoggerFactory.getLogger(ImageSearchService.class);

  private final RestClient restClient;
  private final ObjectMapper objectMapper;

  @Value("${unsplash.access-key}")
  private String accessKey;

  public ImageSearchService(ObjectMapper objectMapper) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofSeconds(10));
    factory.setReadTimeout(Duration.ofSeconds(15));
    this.restClient = RestClient.builder().requestFactory(factory).build();
    this.objectMapper = objectMapper;
  }

  public List<ImageResultResponse> search(String query, int perPage) {
    try {
      String raw = restClient.get()
          .uri(
              "https://api.unsplash.com/search/photos?query={q}&per_page={n}&orientation=landscape&content_filter=high",
              query, perPage)
          .header("Authorization", "Client-ID " + accessKey)
          .retrieve()
          .body(String.class);

      JsonNode results = objectMapper.readTree(raw).path("results");

      return StreamSupport.stream(results.spliterator(), false)
          .map(p -> new ImageResultResponse(
              p.path("id").asText(),
              p.path("urls").path("regular").asText(),
              p.path("urls").path("small").asText(),
              p.path("user").path("name").asText(),
              p.path("user").path("links").path("html").asText() + "?utm_source=flowmatic&utm_medium=referral"))
          .toList();

    } catch (RestClientResponseException e) {
      throw toException(e);
    } catch (Exception e) {
      log.warn("Image search failed: {}", LogSafe.describe(e));
      throw new ImageSearchException("La recherche d'images a échoué. Veuillez réessayer.", e);
    }
  }

  static ImageSearchException toException(RestClientResponseException e) {
    int status = e.getStatusCode().value();
    if (status == 429) {
      log.warn("Unsplash rate limit reached (429)");
      return new ImageSearchException("Trop de recherches d'images. Réessayez dans quelques minutes.", e);
    }
    if (status == 401 || status == 403) {
      // bad or missing access key: a server-side config problem, not the user's
      log.error("Unsplash rejected our credentials (status {}): check unsplash.access-key", status);
    } else {
      log.warn("Unsplash returned status {}", status);
    }
    return new ImageSearchException("La recherche d'images a échoué. Veuillez réessayer.", e);
  }
}
