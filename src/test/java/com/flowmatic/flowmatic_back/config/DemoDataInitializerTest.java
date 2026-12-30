package com.flowmatic.flowmatic_back.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.flowmatic.flowmatic_back.dto.response.image.ImageResultResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteListResponse;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;
import com.flowmatic.flowmatic_back.service.ImageSearchService;
import com.flowmatic.flowmatic_back.service.QuoteService;

import jakarta.validation.Validator;

@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = "jdbc:postgresql:.*")
@SpringBootTest(properties = "app.demo.enabled=true")
class DemoDataInitializerTest {

  @Autowired DemoDataInitializer initializer;
  @Autowired QuoteService quoteService;
  @Autowired Validator validator;
  @MockitoBean ImageSearchService images;

  @BeforeEach
  void stubImages() {
    when(images.search(anyString(), anyInt())).thenReturn(
        List.of(new ImageResultResponse("1", "https://example.com/a.jpg", "t", "p", "u")));
  }

  private List<QuoteListResponse> demoQuotes() {
    return quoteService.search(DemoDataInitializer.EMAIL, null, null, "all", 0, 50).content();
  }

  @Test
  void seedsOnceWithQuotesInEveryStatus() throws Exception {
    // the runner already ran at startup; a second run must not duplicate anything
    initializer.run(new DefaultApplicationArguments());

    List<QuoteListResponse> quotes = demoQuotes();
    assertEquals(12, quotes.size());
    for (QuoteStatus status : QuoteStatus.values()) {
      assertTrue(quotes.stream().anyMatch(q -> status.name().equals(String.valueOf(q.getStatus()))), status.name());
    }
  }

  @Test
  void everyDemoQuotePassesTheSameValidationAsTheApi() {
    DemoQuotes.all().forEach(d -> assertEquals(List.of(), validator.validate(d.request()).stream()
        .map(v -> d.request().getTitle() + ": " + v.getPropertyPath() + " " + v.getMessage()).toList()));
  }
}
