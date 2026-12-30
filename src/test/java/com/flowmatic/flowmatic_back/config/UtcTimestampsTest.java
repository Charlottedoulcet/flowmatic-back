package com.flowmatic.flowmatic_back.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowmatic.flowmatic_back.entity.Agency;
import com.flowmatic.flowmatic_back.repository.AgencyRepository;

/** The tests run on a non-UTC host (see surefire in pom.xml): what is stored and sent must still be UTC. */
@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = "jdbc:postgresql:.*")
@SpringBootTest
class UtcTimestampsTest {

  @Autowired AgencyRepository agencies;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;

  private Agency agency;

  @AfterEach
  void cleanUp() {
    agencies.deleteById(agency.getId());
  }

  @Test
  void storesAndReturnsTheRightInstant() throws Exception {
    agency = new Agency();
    agency.setName("utc");
    agency = agencies.save(agency);

    // the column has no zone: read its raw wall-clock text, which must be UTC
    String stored = jdbc.queryForObject("SELECT created_at::text FROM agencies WHERE id = ?", String.class,
        agency.getId());
    assertThat(LocalDateTime.parse(stored.replace(' ', 'T')).toInstant(ZoneOffset.UTC))
        .isCloseTo(Instant.now(), within(1, ChronoUnit.MINUTES));

    LocalDateTime read = agencies.findById(agency.getId()).orElseThrow().getCreatedAt();
    Instant returned = Instant.parse(json.readValue(json.writeValueAsString(read), String.class));
    assertThat(returned).isCloseTo(Instant.now(), within(1, ChronoUnit.MINUTES));
  }
}
