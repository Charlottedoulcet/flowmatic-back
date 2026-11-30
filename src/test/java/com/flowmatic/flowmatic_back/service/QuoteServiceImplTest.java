package com.flowmatic.flowmatic_back.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.flowmatic.flowmatic_back.dto.request.quote.QuoteCreateRequest;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteResponse;
import com.flowmatic.flowmatic_back.entity.Agency;
import com.flowmatic.flowmatic_back.entity.Quote;
import com.flowmatic.flowmatic_back.entity.QuoteStatusHistory;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteStatusHistoryResponse;
import com.flowmatic.flowmatic_back.repository.QuoteStatusHistoryRepository;
import org.mockito.ArgumentCaptor;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteUpdateRequest;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;
import com.flowmatic.flowmatic_back.exception.BadRequestException;
import com.flowmatic.flowmatic_back.exception.InvalidStatusTransitionException;
import com.flowmatic.flowmatic_back.exception.ResourceNotFoundException;
import com.flowmatic.flowmatic_back.mapper.QuoteMapper;
import com.flowmatic.flowmatic_back.repository.QuoteRepository;
import com.flowmatic.flowmatic_back.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class QuoteServiceImplTest {

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private QuoteMapper quoteMapper;

    @Mock
    private QuoteStatusHistoryRepository historyRepository;

    @Mock
    private com.flowmatic.flowmatic_back.repository.QuoteShareLinkRepository shareLinkRepository;

    @InjectMocks
    private QuoteServiceImpl quoteService;

    private Agency agency;
    private User user;

    @BeforeEach
    void setUp() {
        agency = new Agency();
        agency.setId(1L);
        agency.setName("Agence Test");

        user = new User();
        user.setId(10L);
        user.setEmail("employe@test.com");
        user.setFirstName("Alice");
        user.setLastName("Dupont");
        user.setAgency(agency);
    }

    @Test
    void createQuote_validRequest_createsQuoteWithReferenceNumber() {
        QuoteCreateRequest request = buildCreateRequest();
        Quote quote = new Quote();
        quote.setAgency(agency);
        QuoteResponse expectedResponse = new QuoteResponse();

        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteMapper.toEntity(request, agency, user)).thenReturn(quote);
        when(quoteRepository.save(quote)).thenAnswer(inv -> {
            Quote q = inv.getArgument(0);
            if (q.getId() == null) {
                q.setId(42L);
            }
            return q;
        });
        when(quoteMapper.toResponse(quote)).thenReturn(expectedResponse);

        QuoteResponse result = quoteService.createQuote(request, "employe@test.com");

        assertThat(quote.getReferenceNumber()).isEqualTo("DEV-%d-0042".formatted(Year.now().getValue()));
        assertThat(result).isEqualTo(expectedResponse);
        verify(quoteRepository, times(2)).save(quote);
    }

    @Test
    void createQuote_unknownEmail_throws() {
        when(userRepository.findByEmailIgnoreCase("inconnu@test.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> quoteService.createQuote(buildCreateRequest(), "inconnu@test.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteQuote_ownAgency_deletesSuccessfully() {
        Quote quote = buildQuote();

        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteRepository.findByIdAndAgencyIdForUpdate(1L, 1L)).thenReturn(Optional.of(quote));

        quoteService.deleteQuote(1L, "employe@test.com");

        verify(quoteRepository).delete(quote);
    }

    @Test
    void deleteQuote_otherAgency_throws() {
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteRepository.findByIdAndAgencyIdForUpdate(99L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> quoteService.deleteQuote(99L, "employe@test.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @ParameterizedTest
    @CsvSource({
        "PENDING,SENT", "PENDING,CANCELLED",
        "SENT,SIGNED", "SENT,CANCELLED",
        "SIGNED,PAID", "SIGNED,CANCELLED"
    })
    void updateStatus_validTransition_isApplied(QuoteStatus from, QuoteStatus to) {
        Quote quote = buildQuote();
        quote.setStatus(from);
        stubFind(quote);
        when(quoteRepository.save(quote)).thenReturn(quote);

        quoteService.updateStatus(1L, to, "employe@test.com");

        assertThat(quote.getStatus()).isEqualTo(to);
    }

    @ParameterizedTest
    @CsvSource({
        "PENDING,PENDING", "PENDING,SIGNED", "PENDING,PAID",
        "SENT,PENDING", "SENT,SENT", "SENT,PAID",
        "SIGNED,PENDING", "SIGNED,SENT", "SIGNED,SIGNED",
        "PAID,PENDING", "PAID,SENT", "PAID,SIGNED", "PAID,PAID", "PAID,CANCELLED",
        "CANCELLED,PENDING", "CANCELLED,SENT", "CANCELLED,SIGNED", "CANCELLED,PAID", "CANCELLED,CANCELLED"
    })
    void updateStatus_invalidTransition_throwsAndKeepsStatus(QuoteStatus from, QuoteStatus to) {
        Quote quote = buildQuote();
        quote.setStatus(from);
        stubFind(quote);

        assertThatThrownBy(() -> quoteService.updateStatus(1L, to, "employe@test.com"))
                .isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(quote.getStatus()).isEqualTo(from);
        verify(quoteRepository, never()).save(quote);
    }

    @ParameterizedTest
    @EnumSource(value = QuoteStatus.class, names = { "PENDING", "SENT" })
    void updateQuote_editableStatus_isAllowed(QuoteStatus status) {
        Quote quote = buildQuote();
        quote.setStatus(status);
        stubFind(quote);
        when(quoteRepository.save(quote)).thenReturn(quote);

        quoteService.updateQuote(1L, new QuoteUpdateRequest(), "employe@test.com");

        verify(quoteRepository).save(quote);
    }

    @ParameterizedTest
    @EnumSource(value = QuoteStatus.class, names = { "SIGNED", "PAID", "CANCELLED" })
    void updateQuote_lockedStatus_throwsBadRequest(QuoteStatus status) {
        Quote quote = buildQuote();
        quote.setStatus(status);
        stubFind(quote);

        assertThatThrownBy(() -> quoteService.updateQuote(1L, new QuoteUpdateRequest(), "employe@test.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Un devis signé, payé ou annulé ne peut plus être modifié");
        verify(quoteRepository, never()).save(quote);
    }

    @ParameterizedTest
    @EnumSource(value = QuoteStatus.class, names = { "PENDING", "SENT", "CANCELLED" })
    void deleteQuote_deletableStatus_isAllowed(QuoteStatus status) {
        Quote quote = buildQuote();
        quote.setStatus(status);
        stubFindForDelete(quote);

        quoteService.deleteQuote(1L, "employe@test.com");

        verify(quoteRepository).delete(quote);
    }

    @ParameterizedTest
    @EnumSource(value = QuoteStatus.class, names = { "SIGNED", "PAID" })
    void deleteQuote_signedOrPaid_throwsBadRequest(QuoteStatus status) {
        Quote quote = buildQuote();
        quote.setStatus(status);
        stubFindForDelete(quote);

        assertThatThrownBy(() -> quoteService.deleteQuote(1L, "employe@test.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Un devis signé ou payé ne peut pas être supprimé");
        verify(quoteRepository, never()).delete(quote);
    }

    @Test
    void updateStatus_toSigned_setsSignedAt() {
        Quote quote = buildQuote();
        quote.setStatus(QuoteStatus.SENT);
        stubFind(quote);
        when(quoteRepository.save(quote)).thenReturn(quote);

        quoteService.updateStatus(1L, QuoteStatus.SIGNED, "employe@test.com");

        assertThat(quote.getSignedAt()).isNotNull();
    }

    @Test
    void updateStatus_signedThenCancelled_keepsSignedAt() {
        Quote quote = buildQuote();
        quote.setStatus(QuoteStatus.SIGNED);
        LocalDateTime signedAt = LocalDateTime.of(2026, 1, 1, 10, 0);
        quote.setSignedAt(signedAt);
        stubFind(quote);
        when(quoteRepository.save(quote)).thenReturn(quote);

        quoteService.updateStatus(1L, QuoteStatus.CANCELLED, "employe@test.com");

        assertThat(quote.getSignedAt()).isEqualTo(signedAt);
    }

    @Test
    void deleteQuote_cancelledAfterSigned_throwsBadRequest() {
        Quote quote = buildQuote();
        quote.setStatus(QuoteStatus.CANCELLED);
        quote.setSignedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
        stubFindForDelete(quote);

        assertThatThrownBy(() -> quoteService.deleteQuote(1L, "employe@test.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Un devis signé ou payé ne peut pas être supprimé");
        verify(quoteRepository, never()).delete(quote);
    }

    @Test
    void createQuote_recordsCreationHistoryFromNullToPending() {
        Quote quote = new Quote();
        quote.setAgency(agency);
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteMapper.toEntity(any(), any(), any())).thenReturn(quote);
        when(quoteRepository.save(quote)).thenAnswer(inv -> {
            quote.setId(42L);
            return quote;
        });

        quoteService.createQuote(buildCreateRequest(), "employe@test.com");

        QuoteStatusHistory entry = savedHistory();
        assertThat(entry.getQuote()).isSameAs(quote);
        assertThat(entry.getFromStatus()).isNull();
        assertThat(entry.getToStatus()).isEqualTo(QuoteStatus.PENDING);
        assertThat(entry.getChangedBy()).isSameAs(user);
        assertThat(entry.getChangedAt()).isNotNull();
    }

    @ParameterizedTest
    @CsvSource({ "PENDING,SENT", "SENT,SIGNED", "SIGNED,PAID", "PENDING,CANCELLED", "SIGNED,CANCELLED" })
    void updateStatus_validTransition_recordsHistory(QuoteStatus from, QuoteStatus to) {
        Quote quote = buildQuote();
        quote.setStatus(from);
        stubFind(quote);
        when(quoteRepository.save(quote)).thenReturn(quote);

        quoteService.updateStatus(1L, to, "employe@test.com");

        QuoteStatusHistory entry = savedHistory();
        assertThat(entry.getQuote()).isSameAs(quote);
        assertThat(entry.getFromStatus()).isEqualTo(from);
        assertThat(entry.getToStatus()).isEqualTo(to);
        assertThat(entry.getChangedBy()).isSameAs(user);
        assertThat(entry.getChangedAt()).isNotNull();
    }

    @Test
    void updateStatus_invalidTransition_recordsNoHistory() {
        Quote quote = buildQuote();
        quote.setStatus(QuoteStatus.PAID);
        stubFind(quote);

        assertThatThrownBy(() -> quoteService.updateStatus(1L, QuoteStatus.SENT, "employe@test.com"))
                .isInstanceOf(InvalidStatusTransitionException.class);

        verify(historyRepository, never()).save(any());
    }

    @Test
    void deleteQuote_deletesItsHistory() {
        Quote quote = buildQuote();
        stubFindForDelete(quote);

        quoteService.deleteQuote(1L, "employe@test.com");

        verify(historyRepository).deleteByQuoteId(1L);
        verify(quoteRepository).delete(quote);
    }

    @Test
    void deleteQuote_deletesItsShareLinks_beforeTheQuote() {
        Quote quote = buildQuote();
        stubFindForDelete(quote);

        quoteService.deleteQuote(1L, "employe@test.com");

        var order = org.mockito.Mockito.inOrder(shareLinkRepository, quoteRepository);
        order.verify(shareLinkRepository).deleteByQuoteId(1L);
        order.verify(quoteRepository).delete(quote);
    }

    @Test
    void deleteQuote_locksTheQuoteRow_beforeDeletingDependentRows() {
        Quote quote = buildQuote();
        stubFindForDelete(quote);

        quoteService.deleteQuote(1L, "employe@test.com");

        // Without the lock a concurrent share-link creation could insert a row after the bulk delete -> FK error (500).
        var order = org.mockito.Mockito.inOrder(quoteRepository, historyRepository, shareLinkRepository);
        order.verify(quoteRepository).findByIdAndAgencyIdForUpdate(1L, 1L);
        order.verify(historyRepository).deleteByQuoteId(1L);
        order.verify(shareLinkRepository).deleteByQuoteId(1L);
        verify(quoteRepository, never()).findByIdAndAgencyId(any(), any());
    }

    @Test
    void deleteQuote_signed_keepsShareLinks() {
        Quote quote = buildQuote();
        quote.setStatus(QuoteStatus.SIGNED);
        stubFindForDelete(quote);

        assertThatThrownBy(() -> quoteService.deleteQuote(1L, "employe@test.com"))
                .isInstanceOf(BadRequestException.class);

        verify(shareLinkRepository, never()).deleteByQuoteId(any());
    }

    @Test
    void deleteQuote_signed_keepsHistory() {
        Quote quote = buildQuote();
        quote.setStatus(QuoteStatus.SIGNED);
        stubFindForDelete(quote);

        assertThatThrownBy(() -> quoteService.deleteQuote(1L, "employe@test.com"))
                .isInstanceOf(BadRequestException.class);

        verify(historyRepository, never()).deleteByQuoteId(any());
    }

    @Test
    void getHistory_mapsEntriesAndExposesOnlyIdAndNames() {
        Quote quote = buildQuote();
        stubFind(quote);
        QuoteStatusHistory created = history(null, QuoteStatus.PENDING, user, LocalDateTime.of(2026, 1, 1, 9, 0));
        QuoteStatusHistory sent = history(QuoteStatus.PENDING, QuoteStatus.SENT, null, LocalDateTime.of(2026, 1, 2, 9, 0));
        when(historyRepository.findByQuoteIdOrderByChangedAtAscIdAsc(1L)).thenReturn(List.of(created, sent));

        List<QuoteStatusHistoryResponse> result = quoteService.getHistory(1L, "employe@test.com");

        assertThat(result).hasSize(2);
        assertThat(result.get(0).fromStatus()).isNull();
        assertThat(result.get(0).toStatus()).isEqualTo(QuoteStatus.PENDING);
        assertThat(result.get(0).changedAt()).isEqualTo(LocalDateTime.of(2026, 1, 1, 9, 0));
        assertThat(result.get(0).changedBy().id()).isEqualTo(10L);
        assertThat(result.get(0).changedBy().firstName()).isEqualTo("Alice");
        assertThat(result.get(0).changedBy().lastName()).isEqualTo("Dupont");
        assertThat(result.get(1).fromStatus()).isEqualTo(QuoteStatus.PENDING);
        assertThat(result.get(1).changedBy()).isNull();
    }

    @Test
    void getHistory_quoteWithoutHistory_returnsEmptyList() {
        stubFind(buildQuote());
        when(historyRepository.findByQuoteIdOrderByChangedAtAscIdAsc(1L)).thenReturn(List.of());

        assertThat(quoteService.getHistory(1L, "employe@test.com")).isEmpty();
    }

    @Test
    void getHistory_otherAgency_throwsNotFound() {
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteRepository.findByIdAndAgencyId(99L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> quoteService.getHistory(99L, "employe@test.com"))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(historyRepository, never()).findByQuoteIdOrderByChangedAtAscIdAsc(any());
    }

    private QuoteStatusHistory savedHistory() {
        ArgumentCaptor<QuoteStatusHistory> captor = ArgumentCaptor.forClass(QuoteStatusHistory.class);
        verify(historyRepository).save(captor.capture());
        return captor.getValue();
    }

    private QuoteStatusHistory history(QuoteStatus from, QuoteStatus to, User by, LocalDateTime at) {
        QuoteStatusHistory h = new QuoteStatusHistory();
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setChangedBy(by);
        h.setChangedAt(at);
        return h;
    }

    private void stubFind(Quote quote) {
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteRepository.findByIdAndAgencyId(1L, 1L)).thenReturn(Optional.of(quote));
    }

    // deleteQuote loads the quote with the row lock (see the dedicated test), never with the plain finder.
    private void stubFindForDelete(Quote quote) {
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteRepository.findByIdAndAgencyIdForUpdate(1L, 1L)).thenReturn(Optional.of(quote));
    }

    private Quote buildQuote() {
        Quote quote = new Quote();
        quote.setId(1L);
        quote.setAgency(agency);
        quote.setCreatedBy(user);
        quote.setTitle("Voyage au Maroc");
        quote.setClientName("Jean Martin");
        return quote;
    }

    private QuoteCreateRequest buildCreateRequest() {
        QuoteCreateRequest request = new QuoteCreateRequest();
        request.setTitle("Voyage au Portugal");
        request.setClientName("Marie Curie");
        request.setParticipantCount(2);
        request.setDestination("Lisbonne");
        request.setStartDate(LocalDate.of(2026, 6, 1));
        request.setEndDate(LocalDate.of(2026, 6, 10));
        request.setPricePerPerson(new BigDecimal("1500.00"));
        return request;
    }

    // ---------- search / stats ----------

    @SuppressWarnings("unchecked")
    private org.springframework.data.domain.Page<Quote> pageOf(int total) {
        return new org.springframework.data.domain.PageImpl<>(java.util.List.of(new Quote()),
                org.springframework.data.domain.PageRequest.of(0, 10), total);
    }

    @SuppressWarnings("unchecked")
    private org.mockito.ArgumentCaptor<org.springframework.data.jpa.domain.Specification<Quote>> specCaptor() {
        return org.mockito.ArgumentCaptor.forClass(org.springframework.data.jpa.domain.Specification.class);
    }

    @Test
    void search_usesCallerAgencyNewestFirstAndReturnsPagedDto() {
        var spec = specCaptor();
        var pageable = org.mockito.ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteRepository.findAll(spec.capture(), pageable.capture())).thenReturn(pageOf(21));
        com.flowmatic.flowmatic_back.dto.response.quote.QuoteListResponse dto = new com.flowmatic.flowmatic_back.dto.response.quote.QuoteListResponse();
        when(quoteMapper.toListResponse(org.mockito.ArgumentMatchers.any(Quote.class))).thenReturn(dto);

        var result = quoteService.search("employe@test.com", QuoteStatus.SENT, "paris", "all", 2, 10);

        assertThat(result.content()).containsExactly(dto);
        assertThat(result.page()).isEqualTo(0);
        assertThat(result.size()).isEqualTo(10);
        assertThat(result.totalElements()).isEqualTo(21);
        assertThat(result.totalPages()).isEqualTo(3);
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageable.getValue().getSort().toString()).isEqualTo("createdAt: DESC,id: DESC");
        var probe = new com.flowmatic.flowmatic_back.repository.SpecProbe(spec.getValue());
        verify(probe.cb).equal(probe.agencyId, 1L);
        verify(probe.cb).equal(probe.status, QuoteStatus.SENT);
        verify(probe.cb, never()).equal(org.mockito.ArgumentMatchers.eq(probe.createdById), org.mockito.ArgumentMatchers.any(Object.class));
    }

    @Test
    void search_scopeMine_restrictsToCallerButStaysInAgency() {
        var spec = specCaptor();
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteRepository.findAll(spec.capture(), org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(pageOf(1));

        quoteService.search("employe@test.com", null, null, "mine", 0, 10);

        var probe = new com.flowmatic.flowmatic_back.repository.SpecProbe(spec.getValue());
        verify(probe.cb).equal(probe.agencyId, 1L);
        verify(probe.cb).equal(probe.createdById, 10L);
    }

    @ParameterizedTest
    @CsvSource({ "0,0", "-1,10", "0,51", "0,-5" })
    void search_invalidPageOrSize_throwsFrenchBadRequest(int page, int size) {
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> quoteService.search("employe@test.com", null, null, "all", page, size))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("page");
        verify(quoteRepository, never()).findAll(
                org.mockito.ArgumentMatchers.<org.springframework.data.jpa.domain.Specification<Quote>>any(),
                org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    void search_invalidScope_throwsFrenchBadRequest() {
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> quoteService.search("employe@test.com", null, null, "team", 0, 10))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Paramètre scope invalide : « mine » ou « all » attendu.");
    }

    @Test
    void getStats_scopeAll_zeroFillsStatusesAndGroupsRevenueByCurrency() {
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteRepository.countByStatusForAgency(1L)).thenReturn(java.util.List.<Object[]>of(
                new Object[] { QuoteStatus.PENDING, 2L }, new Object[] { QuoteStatus.PAID, 1L }));
        when(quoteRepository.paidRevenueForAgency(1L)).thenReturn(java.util.List.<Object[]>of(
                new Object[] { "EUR", new BigDecimal("300.00") }, new Object[] { null, new BigDecimal("50.00") },
                new Object[] { "USD", new BigDecimal("10.00") }));

        var stats = quoteService.getStats("employe@test.com", "all");

        assertThat(stats.total()).isEqualTo(3);
        assertThat(stats.countByStatus()).containsEntry(QuoteStatus.PENDING, 2L)
                .containsEntry(QuoteStatus.PAID, 1L).containsEntry(QuoteStatus.SIGNED, 0L)
                .hasSize(QuoteStatus.values().length);
        // null currency falls back to the entity default (EUR) and is merged
        assertThat(stats.revenueByCurrency()).containsEntry("EUR", new BigDecimal("350.00"))
                .containsEntry("USD", new BigDecimal("10.00"));
    }

    @Test
    void getStats_scopeMine_usesCreatorQueries() {
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteRepository.countByStatusForCreator(1L, 10L)).thenReturn(java.util.List.<Object[]>of(
                new Object[] { QuoteStatus.SIGNED, 4L }));
        when(quoteRepository.paidRevenueForCreator(1L, 10L)).thenReturn(java.util.List.of());

        var stats = quoteService.getStats("employe@test.com", "mine");

        assertThat(stats.total()).isEqualTo(4);
        assertThat(stats.revenueByCurrency()).isEmpty();
        verify(quoteRepository, never()).countByStatusForAgency(org.mockito.ArgumentMatchers.anyLong());
    }
}
