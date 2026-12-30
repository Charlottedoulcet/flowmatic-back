package com.flowmatic.flowmatic_back.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.stubbing.Stubber;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.flowmatic.flowmatic_back.dto.request.quote.QuoteUpdateRequest;
import com.flowmatic.flowmatic_back.entity.Agency;
import com.flowmatic.flowmatic_back.entity.Quote;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;
import com.flowmatic.flowmatic_back.exception.InvalidStatusTransitionException;
import com.flowmatic.flowmatic_back.mapper.QuoteMapper;
import com.flowmatic.flowmatic_back.repository.AgencyRepository;
import com.flowmatic.flowmatic_back.repository.QuoteRepository;
import com.flowmatic.flowmatic_back.repository.UserRepository;

/** Two real transactions on a real PostgreSQL (row locks): skipped when no database is configured. */
@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = "jdbc:postgresql:.*")
@SpringBootTest
class QuoteUpdateConcurrencyTest {

  @Autowired QuoteService quoteService;
  @Autowired QuoteRepository quotes;
  @Autowired UserRepository users;
  @Autowired AgencyRepository agencies;
  @Autowired JdbcTemplate jdbc;
  @MockitoSpyBean QuoteMapper quoteMapper;

  private final ExecutorService pool = Executors.newFixedThreadPool(2);
  private final CountDownLatch firstHasRead = new CountDownLatch(1);
  private final CountDownLatch letFirstCommit = new CountDownLatch(1);
  private Agency agency;
  private User user;
  private Quote quote;

  @BeforeEach
  void createSentQuote() {
    agency = new Agency();
    agency.setName("race");
    agency = agencies.save(agency);
    user = new User();
    user.setAgency(agency);
    user.setFirstName("Alice");
    user.setLastName("Martin");
    user.setEmail(UUID.randomUUID() + "@race.test");
    user.setPassword("hash");
    user = users.save(user);
    quote = new Quote();
    quote.setAgency(agency);
    quote.setStatus(QuoteStatus.SENT);
    quote = quotes.save(quote);
  }

  @AfterEach
  void cleanUp() {
    pool.shutdownNow();
    jdbc.update("DELETE FROM quote_status_history WHERE quote_id = ?", quote.getId());
    quotes.deleteById(quote.getId());
    users.deleteById(user.getId());
    agencies.deleteById(agency.getId());
  }

  /** Holds the first caller open, after it has read the quote and before it commits. */
  private Stubber holdFirstCall() {
    AtomicBoolean first = new AtomicBoolean(true);
    return doAnswer(call -> {
      if (first.getAndSet(false)) {
        firstHasRead.countDown();
        letFirstCommit.await(10, TimeUnit.SECONDS);
      }
      return call.callRealMethod();
    });
  }

  private Future<?> runBeside(Runnable first, Runnable second) throws Exception {
    Future<?> firstCall = pool.submit(first);
    assertThat(firstHasRead.await(10, TimeUnit.SECONDS)).isTrue();
    Future<?> secondCall = pool.submit(second);
    awaitDoneOrBlocked(secondCall);
    letFirstCommit.countDown();
    firstCall.get(10, TimeUnit.SECONDS);
    return secondCall;
  }

  /** Returns once the second call has committed (no lock) or PostgreSQL reports it waiting on a lock. */
  private void awaitDoneOrBlocked(Future<?> call) throws InterruptedException {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (!call.isDone() && jdbc.queryForObject(
        "SELECT count(*) FROM pg_stat_activity WHERE datname = current_database() AND wait_event_type = 'Lock'",
        Integer.class) == 0) {
      assertThat(System.nanoTime()).as("second call neither finished nor blocked").isLessThan(deadline);
      Thread.sleep(20);
    }
  }

  @Test
  void editRunningBesideASignature_doesNotPutTheQuoteBackToSent() throws Exception {
    holdFirstCall().when(quoteMapper).updateEntity(any(), any());
    QuoteUpdateRequest edit = new QuoteUpdateRequest();
    edit.setTitle("edited");

    runBeside(() -> quoteService.updateQuote(quote.getId(), edit, user.getEmail()),
        () -> quoteService.updateStatus(quote.getId(), QuoteStatus.SIGNED, user.getEmail()))
        .get(10, TimeUnit.SECONDS);

    Quote stored = quotes.findById(quote.getId()).orElseThrow();
    assertThat(stored.getStatus()).isEqualTo(QuoteStatus.SIGNED);
    assertThat(stored.getSignedAt()).isNotNull();
    assertThat(stored.getTitle()).isEqualTo("edited");
  }

  @Test
  void signatureRunningBesideACancellation_isRefused() throws Exception {
    holdFirstCall().when(quoteMapper).toListResponse(any());

    Future<?> signature = runBeside(
        () -> quoteService.updateStatus(quote.getId(), QuoteStatus.CANCELLED, user.getEmail()),
        () -> quoteService.updateStatus(quote.getId(), QuoteStatus.SIGNED, user.getEmail()));

    assertThatThrownBy(() -> signature.get(10, TimeUnit.SECONDS))
        .hasCauseInstanceOf(InvalidStatusTransitionException.class);
    assertThat(quotes.findById(quote.getId()).orElseThrow().getStatus()).isEqualTo(QuoteStatus.CANCELLED);
  }
}
