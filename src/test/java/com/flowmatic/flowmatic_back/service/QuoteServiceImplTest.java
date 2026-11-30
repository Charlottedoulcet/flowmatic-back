package com.flowmatic.flowmatic_back.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.time.LocalDateTime;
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
        when(quoteRepository.findByIdAndAgencyId(1L, 1L)).thenReturn(Optional.of(quote));

        quoteService.deleteQuote(1L, "employe@test.com");

        verify(quoteRepository).delete(quote);
    }

    @Test
    void deleteQuote_otherAgency_throws() {
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteRepository.findByIdAndAgencyId(99L, 1L)).thenReturn(Optional.empty());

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
        stubFind(quote);

        quoteService.deleteQuote(1L, "employe@test.com");

        verify(quoteRepository).delete(quote);
    }

    @ParameterizedTest
    @EnumSource(value = QuoteStatus.class, names = { "SIGNED", "PAID" })
    void deleteQuote_signedOrPaid_throwsBadRequest(QuoteStatus status) {
        Quote quote = buildQuote();
        quote.setStatus(status);
        stubFind(quote);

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
        stubFind(quote);

        assertThatThrownBy(() -> quoteService.deleteQuote(1L, "employe@test.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Un devis signé ou payé ne peut pas être supprimé");
        verify(quoteRepository, never()).delete(quote);
    }

    private void stubFind(Quote quote) {
        when(userRepository.findByEmailIgnoreCase("employe@test.com")).thenReturn(Optional.of(user));
        when(quoteRepository.findByIdAndAgencyId(1L, 1L)).thenReturn(Optional.of(quote));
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
}
