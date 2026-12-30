package com.flowmatic.flowmatic_back.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.flowmatic.flowmatic_back.dto.response.share.ShareLinkCreatedResponse;
import com.flowmatic.flowmatic_back.dto.response.share.ShareLinkStatusResponse;
import com.flowmatic.flowmatic_back.entity.Agency;
import com.flowmatic.flowmatic_back.entity.Quote;
import com.flowmatic.flowmatic_back.entity.QuoteShareLink;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;
import com.flowmatic.flowmatic_back.exception.BadRequestException;
import com.flowmatic.flowmatic_back.exception.ResourceNotFoundException;
import com.flowmatic.flowmatic_back.repository.QuoteRepository;
import com.flowmatic.flowmatic_back.repository.QuoteShareLinkRepository;
import com.flowmatic.flowmatic_back.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class QuoteShareServiceImplTest {

  private static final Instant NOW = Instant.parse("2026-06-01T10:00:00Z");
  private static final String GONE = "Ce lien est invalide ou a expiré.";

  @Mock QuoteRepository quoteRepository;
  @Mock UserRepository userRepository;
  @Mock QuoteShareLinkRepository linkRepository;

  private final AtomicReference<Instant> now = new AtomicReference<>(NOW);
  private final List<QuoteShareLink> store = new ArrayList<>();
  private QuoteShareServiceImpl service;
  private Quote quote;
  private User user;

  /** The clock follows the 'now' reference so a test can move time forward. */
  private final Clock clock = new Clock() {
    @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(java.time.ZoneId zone) { return this; }
    @Override public Instant instant() { return now.get(); }
  };

  @BeforeEach
  void setUp() {
    Agency agency = new Agency();
    agency.setId(1L);
    agency.setName("Agence Test");
    user = new User();
    user.setId(10L);
    user.setEmail("employe@test.com");
    user.setAgency(agency);
    quote = new Quote();
    quote.setId(5L);
    quote.setAgency(agency);
    quote.setStatus(QuoteStatus.SENT);
    quote.setTitle("Safari");

    lenient().when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
    lenient().when(quoteRepository.findByIdAndAgencyId(5L, 1L)).thenReturn(Optional.of(quote));
    lenient().when(quoteRepository.findByIdAndAgencyIdForUpdate(5L, 1L)).thenReturn(Optional.of(quote));
    // tiny in-memory repository, so create / revoke / lookup are tested together
    lenient().when(linkRepository.save(any(QuoteShareLink.class))).thenAnswer(i -> {
      QuoteShareLink l = i.getArgument(0);
      if (!store.contains(l)) store.add(l);
      return l;
    });
    lenient().when(linkRepository.findByTokenHash(anyString())).thenAnswer(i -> store.stream()
        .filter(l -> l.getTokenHash().equals(i.getArgument(0))).findFirst());
    lenient().when(linkRepository.findByQuoteIdAndRevokedAtIsNull(anyLong())).thenAnswer(i -> store.stream()
        .filter(l -> l.getQuote().getId().equals(i.getArgument(0)) && l.getRevokedAt() == null).toList());
    service = new QuoteShareServiceImpl(quoteRepository, userRepository, linkRepository, clock);
  }

  private static String sha256(String s) throws Exception {
    return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
  }

  private ShareLinkCreatedResponse create() {
    return service.create(5L, null, "employe@test.com");
  }

  // ---- create ----

  @Test
  void create_returnsUrlSafeToken_andStoresOnlyItsSha256() throws Exception {
    ShareLinkCreatedResponse created = create();

    assertThat(created.token()).matches("[A-Za-z0-9_-]{43}"); // 32 random bytes, base64url, no padding
    assertThat(store).hasSize(1);
    QuoteShareLink saved = store.get(0);
    assertThat(saved.getTokenHash()).isEqualTo(sha256(created.token())).isNotEqualTo(created.token());
    assertThat(saved.getTokenHash()).doesNotContain(created.token());
  }

  @ParameterizedTest
  @CsvSource({ ",30", "1,1", "45,45", "365,365" })
  void create_expiryIsNowPlusDays_default30(Integer days, long expected) {
    ShareLinkCreatedResponse created = service.create(5L, days, "employe@test.com");

    assertThat(created.expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(expected)));
    assertThat(store.get(0).getExpiresAt()).isEqualTo(created.expiresAt());
  }

  @Test
  void create_recordsCreator_andCreationTime() {
    create();

    assertThat(store.get(0).getCreatedBy()).isSameAs(user);
    assertThat(store.get(0).getCreatedAt()).isEqualTo(NOW);
    assertThat(store.get(0).getQuote()).isSameAs(quote);
  }

  @Test
  void create_otherAgency_is404_andNothingIsSaved() {
    User stranger = new User();
    Agency other = new Agency();
    other.setId(2L);
    stranger.setAgency(other);
    org.mockito.Mockito.when(userRepository.findByEmailIgnoreCase("x@other.com")).thenReturn(Optional.of(stranger));
    org.mockito.Mockito.when(quoteRepository.findByIdAndAgencyIdForUpdate(5L, 2L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.create(5L, null, "x@other.com")).isInstanceOf(ResourceNotFoundException.class);
    verify(linkRepository, never()).save(any());
  }

  @Test
  void regenerate_revokesThePreviousLink_andOldTokenIsDead() {
    ShareLinkCreatedResponse first = create();
    now.set(NOW.plusSeconds(60));
    ShareLinkCreatedResponse second = create();

    assertThat(first.token()).isNotEqualTo(second.token());
    assertThat(store).hasSize(2);
    assertThat(store.get(0).getRevokedAt()).isEqualTo(NOW.plusSeconds(60));
    assertThat(store.get(1).getRevokedAt()).isNull();
    assertThatThrownBy(() -> service.getPublicQuote(first.token())).isInstanceOf(ResourceNotFoundException.class);
    assertThatCode(() -> service.getPublicQuote(second.token())).doesNotThrowAnyException();
  }

  @ParameterizedTest
  @CsvSource({
      "CANCELLED,Un devis annulé ne peut pas être partagé",
      "PENDING,Marquez le devis comme envoyé avant de le partager" })
  void create_nonShareableQuote_isRejected_andNothingIsSaved(QuoteStatus status, String message) {
    quote.setStatus(status);

    assertThatThrownBy(() -> create()).isInstanceOf(BadRequestException.class).hasMessage(message);
    verify(linkRepository, never()).save(any());
  }

  // ---- status ----

  @ParameterizedTest
  @EnumSource(value = QuoteStatus.class, names = { "PENDING", "CANCELLED" })
  void status_nonShareableQuote_isInactive_evenWithAnUnexpiredLink(QuoteStatus status) {
    create();
    quote.setStatus(status);

    assertThat(service.getStatus(5L, "employe@test.com")).isEqualTo(new ShareLinkStatusResponse(false, null, null));
  }

  @Test
  void status_noLink_isInactiveWithNullDates() {
    assertThat(service.getStatus(5L, "employe@test.com")).isEqualTo(new ShareLinkStatusResponse(false, null, null));
  }

  @Test
  void status_activeLink_exposesDatesOnly() {
    ShareLinkCreatedResponse created = create();

    ShareLinkStatusResponse status = service.getStatus(5L, "employe@test.com");

    assertThat(status).isEqualTo(new ShareLinkStatusResponse(true, created.expiresAt(), NOW));
  }

  @Test
  void status_expiredOrRevoked_isInactive() {
    create();
    now.set(NOW.plus(Duration.ofDays(30))); // exactly at expiry
    assertThat(service.getStatus(5L, "employe@test.com").active()).isFalse();

    now.set(NOW);
    assertThat(service.getStatus(5L, "employe@test.com").active()).isTrue();
    service.revoke(5L, "employe@test.com");
    assertThat(service.getStatus(5L, "employe@test.com")).isEqualTo(new ShareLinkStatusResponse(false, null, null));
  }

  @Test
  void status_otherAgency_is404() {
    org.mockito.Mockito.when(quoteRepository.findByIdAndAgencyId(99L, 1L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.getStatus(99L, "employe@test.com")).isInstanceOf(ResourceNotFoundException.class);
  }

  // ---- revoke ----

  @Test
  void revoke_killsTheToken_andIsIdempotent() {
    ShareLinkCreatedResponse created = create();

    service.revoke(5L, "employe@test.com");
    now.set(NOW.plusSeconds(5));
    service.revoke(5L, "employe@test.com"); // second call: no error, revocation time unchanged

    assertThat(store.get(0).getRevokedAt()).isEqualTo(NOW);
    assertThatThrownBy(() -> service.getPublicQuote(created.token())).isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void revoke_takesTheSamePerQuoteLockAsCreate_beforeTouchingTheLinks() {
    create();

    service.revoke(5L, "employe@test.com");

    // Without the lock a concurrent create could commit a fresh active link right after revoke returned 204.
    var order = org.mockito.Mockito.inOrder(quoteRepository, linkRepository);
    order.verify(quoteRepository).findByIdAndAgencyIdForUpdate(5L, 1L);
    order.verify(linkRepository).findByQuoteIdAndRevokedAtIsNull(5L);
    verify(quoteRepository, never()).findByIdAndAgencyId(any(), any());
  }

  @Test
  void revoke_otherAgency_is404() {
    org.mockito.Mockito.when(quoteRepository.findByIdAndAgencyIdForUpdate(99L, 1L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.revoke(99L, "employe@test.com")).isInstanceOf(ResourceNotFoundException.class);
  }

  // ---- public resolution ----

  @Test
  void publicQuote_validToken_returnsThePublicView() {
    ShareLinkCreatedResponse created = create();

    var response = service.getPublicQuote(created.token());

    assertThat(response).isNotNull();
  }

  @Test
  void publicQuote_expiryBoundary_aliveJustBefore_deadAtTheInstant() {
    ShareLinkCreatedResponse created = create();

    now.set(created.expiresAt().minusMillis(1));
    assertThatCode(() -> service.getPublicQuote(created.token())).doesNotThrowAnyException();

    now.set(created.expiresAt());
    assertThatThrownBy(() -> service.getPublicQuote(created.token())).isInstanceOf(ResourceNotFoundException.class);
  }

  @ParameterizedTest
  @EnumSource(value = QuoteStatus.class, names = { "PENDING", "CANCELLED" })
  void publicQuote_nonShareableQuote_isGone(QuoteStatus status) {
    ShareLinkCreatedResponse created = create();
    quote.setStatus(status);

    assertThatThrownBy(() -> service.getPublicQuote(created.token()))
        .isInstanceOf(ResourceNotFoundException.class).hasMessage(GONE);
  }

  @ParameterizedTest
  @EnumSource(value = QuoteStatus.class, names = { "SENT", "SIGNED", "PAID" })
  void publicQuote_shareableStatuses_areVisible(QuoteStatus status) {
    ShareLinkCreatedResponse created = create();
    quote.setStatus(status);

    assertThatCode(() -> service.getPublicQuote(created.token())).doesNotThrowAnyException();
  }

  @Test
  void publicQuote_unknownExpiredRevokedCancelledAndMalformed_failWithTheSameMessage() {
    ShareLinkCreatedResponse revoked = create();
    service.revoke(5L, "employe@test.com");
    ShareLinkCreatedResponse expired = create();
    now.set(expired.expiresAt());
    List<String> tokens = List.of("A".repeat(43), revoked.token(), expired.token(), "short", "x".repeat(44),
        "bad/chars" + "a".repeat(34));

    for (String token : tokens) {
      assertThatThrownBy(() -> service.getPublicQuote(token))
          .isInstanceOf(ResourceNotFoundException.class).hasMessage(GONE);
    }
    now.set(NOW);
    ShareLinkCreatedResponse cancelled = create();
    quote.setStatus(QuoteStatus.CANCELLED);
    assertThatThrownBy(() -> service.getPublicQuote(cancelled.token()))
        .isInstanceOf(ResourceNotFoundException.class).hasMessage(GONE);
  }

  @ParameterizedTest
  @ValueSource(strings = { "", "short", "bad/chars-bad/chars-bad/chars-bad/chars-bad", "ééééééééééééééééééééééééééééééééééééééééééé" })
  void publicQuote_malformedToken_neverReachesTheDatabase(String token) {
    assertThatThrownBy(() -> service.getPublicQuote(token)).isInstanceOf(ResourceNotFoundException.class);
    verify(linkRepository, never()).findByTokenHash(anyString());
  }

  @Test
  void publicQuote_nullToken_isGone() {
    assertThatThrownBy(() -> service.getPublicQuote(null)).isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void publicQuote_exposesTheLinkExpiryAsValidUntil() {
    ShareLinkCreatedResponse created = create();

    var json = new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules()
        .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS) // Boot default
        .valueToTree(service.getPublicQuote(created.token()));

    assertThat(json.get("validUntil").asText()).isEqualTo(created.expiresAt().toString());
  }
}
