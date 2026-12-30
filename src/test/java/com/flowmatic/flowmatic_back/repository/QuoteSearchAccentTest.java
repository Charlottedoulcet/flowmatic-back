package com.flowmatic.flowmatic_back.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.flowmatic.flowmatic_back.entity.Agency;
import com.flowmatic.flowmatic_back.entity.Quote;

/** The accent folding happens in SQL, so it needs a real PostgreSQL: skipped when none is configured. */
@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = "jdbc:postgresql:.*")
@SpringBootTest
class QuoteSearchAccentTest {

  @Autowired QuoteRepository quotes;
  @Autowired AgencyRepository agencies;

  private Agency agency;
  private Quote quote;

  @BeforeEach
  void createQuote() {
    agency = new Agency();
    agency.setName("accents");
    agency = agencies.save(agency);
    quote = new Quote();
    quote.setAgency(agency);
    quote.setDestination("PÉROU");
    quote.setClientName("Franc\u0327ois Nun\u0303ez"); // decomposed accents, as some PDFs produce
    quote = quotes.save(quote);
  }

  @ParameterizedTest
  @ValueSource(strings = { "Český", "český", "cesky", "Łódź", "lodz" })
  void search_ignoresAccentsBeyondFrenchAndSpanish(String text) {
    quote.setReferenceNumber("Český Krumlov - Łódź");
    quotes.save(quote);

    assertThat(quotes.findAll(QuoteSpecifications.search(agency.getId(), null, null, text))).hasSize(1);
  }

  @AfterEach
  void cleanUp() {
    quotes.deleteById(quote.getId());
    agencies.deleteById(agency.getId());
  }

  @ParameterizedTest
  @ValueSource(strings = { "perou", "pérou", "Pérou", "francois", "François", "nunez" })
  void search_ignoresAccentsAndCase(String text) {
    assertThat(quotes.findAll(QuoteSpecifications.search(agency.getId(), null, null, text))).hasSize(1);
  }
}
