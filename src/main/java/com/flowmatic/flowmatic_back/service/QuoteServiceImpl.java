package com.flowmatic.flowmatic_back.service;

import java.time.LocalDateTime;
import java.time.Year;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.flowmatic.flowmatic_back.dto.request.quote.PaymentConditionRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteAccomodationRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteCreateRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteDayRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteInclusionRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteSupplementRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteUpdateRequest;
import com.flowmatic.flowmatic_back.dto.response.PagedResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteListResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteStatsResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteResponse;
import com.flowmatic.flowmatic_back.entity.PaymentCondition;
import com.flowmatic.flowmatic_back.entity.Quote;
import com.flowmatic.flowmatic_back.entity.QuoteAccommodation;
import com.flowmatic.flowmatic_back.entity.QuoteDay;
import com.flowmatic.flowmatic_back.entity.QuoteInclusion;
import com.flowmatic.flowmatic_back.entity.QuoteStatusHistory;
import com.flowmatic.flowmatic_back.entity.QuoteSupplement;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteStatusHistoryResponse;
import com.flowmatic.flowmatic_back.repository.QuoteStatusHistoryRepository;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;
import com.flowmatic.flowmatic_back.exception.BadRequestException;
import com.flowmatic.flowmatic_back.exception.InvalidStatusTransitionException;
import com.flowmatic.flowmatic_back.exception.ResourceNotFoundException;
import com.flowmatic.flowmatic_back.mapper.QuoteMapper;
import com.flowmatic.flowmatic_back.repository.QuoteRepository;
import com.flowmatic.flowmatic_back.repository.QuoteSpecifications;
import com.flowmatic.flowmatic_back.repository.UserRepository;

@Service
public class QuoteServiceImpl implements QuoteService {

  private final QuoteRepository quoteRepository;
  private final UserRepository userRepository;
  private final QuoteMapper quoteMapper;
  private final QuoteStatusHistoryRepository historyRepository;
  private final com.flowmatic.flowmatic_back.repository.QuoteShareLinkRepository shareLinkRepository;

  public QuoteServiceImpl(QuoteRepository quoteRepository, UserRepository userRepository, QuoteMapper quoteMapper,
      QuoteStatusHistoryRepository historyRepository,
      com.flowmatic.flowmatic_back.repository.QuoteShareLinkRepository shareLinkRepository) {
    this.shareLinkRepository = shareLinkRepository;
    this.quoteRepository = quoteRepository;
    this.userRepository = userRepository;
    this.quoteMapper = quoteMapper;
    this.historyRepository = historyRepository;
  }

  private static final int MAX_PAGE_SIZE = 50;

  @Override
  @Transactional(readOnly = true)
  public PagedResponse<QuoteListResponse> search(String userEmail, QuoteStatus status, String q, String scope,
      int page, int size) {
    User user = findUserByEmail(userEmail);
    boolean mine = isMine(scope);
    if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
      throw new BadRequestException("Paramètres de pagination invalides : page ≥ 0 et size entre 1 et " + MAX_PAGE_SIZE + ".");
    }
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
    Specification<Quote> spec = QuoteSpecifications.search(
        user.getAgency().getId(), mine ? user.getId() : null, status, q);
    return PagedResponse.of(quoteRepository.findAll(spec, pageable), quoteMapper::toListResponse);
  }

  @Override
  @Transactional(readOnly = true)
  public QuoteStatsResponse getStats(String userEmail, String scope) {
    User user = findUserByEmail(userEmail);
    Long agencyId = user.getAgency().getId();
    boolean mine = isMine(scope);
    List<Object[]> counts = mine ? quoteRepository.countByStatusForCreator(agencyId, user.getId())
        : quoteRepository.countByStatusForAgency(agencyId);
    List<Object[]> revenue = mine ? quoteRepository.paidRevenueForCreator(agencyId, user.getId())
        : quoteRepository.paidRevenueForAgency(agencyId);

    Map<QuoteStatus, Long> byStatus = new EnumMap<>(QuoteStatus.class);
    for (QuoteStatus s : QuoteStatus.values()) {
      byStatus.put(s, 0L);
    }
    counts.forEach(row -> byStatus.put((QuoteStatus) row[0], (Long) row[1]));
    Map<String, BigDecimal> byCurrency = new TreeMap<>();
    // a null currency means the entity default
    revenue.forEach(row -> byCurrency.merge(row[0] == null ? "EUR" : (String) row[0], (BigDecimal) row[1], BigDecimal::add));
    return new QuoteStatsResponse(byStatus.values().stream().mapToLong(Long::longValue).sum(), byStatus, byCurrency);
  }

  private static boolean isMine(String scope) {
    if (scope == null || scope.equalsIgnoreCase("all")) {
      return false;
    }
    if (scope.equalsIgnoreCase("mine")) {
      return true;
    }
    throw new BadRequestException("Paramètre scope invalide : « mine » ou « all » attendu.");
  }

  @Override
  @Transactional
  public QuoteListResponse updateStatus(Long quoteId, QuoteStatus newStatus, String userEmail) {
    User user = findUserByEmail(userEmail);
    Quote quote = findQuoteForUpdate(quoteId, user.getAgency().getId());
    QuoteStatus previous = quote.getStatus();
    validateStatusTransition(previous, newStatus);
    quote.setStatus(newStatus);
    recordHistory(quote, previous, newStatus, user);
    if (newStatus == QuoteStatus.SIGNED) {
      quote.setSignedAt(LocalDateTime.now());
    }
    return quoteMapper.toListResponse(quoteRepository.save(quote));
  }

  @Override
  @Transactional
  public QuoteResponse createQuote(QuoteCreateRequest request, String userEmail) {
    User user = findUserByEmail(userEmail);
    Quote quote = quoteMapper.toEntity(request, user.getAgency(), user);
    Quote saved = quoteRepository.save(quote);
    saved.setReferenceNumber(generateReferenceNumber(saved.getId()));
    saved = quoteRepository.save(saved);
    recordHistory(saved, null, saved.getStatus(), user);
    return quoteMapper.toResponse(saved);
  }

  @Override
  @Transactional(readOnly = true)
  public QuoteResponse getQuoteById(Long id, String userEmail) {
    User user = findUserByEmail(userEmail);
    Quote quote = findQuoteForAgency(id, user.getAgency().getId());
    return quoteMapper.toResponse(quote);
  }

  @Override
  @Transactional
  public QuoteResponse updateQuote(Long id, QuoteUpdateRequest request, String userEmail) {
    User user = findUserByEmail(userEmail);
    Quote quote = findQuoteForUpdate(id, user.getAgency().getId());
    if (quote.getStatus() != QuoteStatus.PENDING && quote.getStatus() != QuoteStatus.SENT) {
      throw new BadRequestException("Un devis signé, payé ou annulé ne peut plus être modifié");
    }

    quoteMapper.updateEntity(quote, request);

    replaceDays(quote, request);
    replaceInclusions(quote, request);
    replacePaymentConditions(quote, request);
    replaceSupplements(quote, request);
    replaceAccommodations(quote, request);

    Quote saved = quoteRepository.save(quote);
    return quoteMapper.toResponse(saved);
  }

  @Override
  @Transactional
  public void deleteQuote(Long id, String userEmail) {
    User user = findUserByEmail(userEmail);
    // The row lock also stops a share link from being inserted between the bulk deletes and the quote delete.
    Quote quote = findQuoteForUpdate(id, user.getAgency().getId());
    if (quote.getStatus() == QuoteStatus.SIGNED || quote.getStatus() == QuoteStatus.PAID
        || quote.getSignedAt() != null) {
      throw new BadRequestException("Un devis signé ou payé ne peut pas être supprimé");
    }
    historyRepository.deleteByQuoteId(quote.getId());
    shareLinkRepository.deleteByQuoteId(quote.getId());
    quoteRepository.delete(quote);
  }

  @Override
  @Transactional(readOnly = true)
  public List<QuoteStatusHistoryResponse> getHistory(Long id, String userEmail) {
    User user = findUserByEmail(userEmail);
    Quote quote = findQuoteForAgency(id, user.getAgency().getId());
    return historyRepository.findByQuoteIdOrderByChangedAtAscIdAsc(quote.getId()).stream()
        .map(h -> new QuoteStatusHistoryResponse(h.getFromStatus(), h.getToStatus(), h.getChangedAt(),
            h.getChangedBy() == null ? null
                : new QuoteStatusHistoryResponse.ChangedBy(h.getChangedBy().getId(), h.getChangedBy().getFirstName(),
                    h.getChangedBy().getLastName())))
        .toList();
  }

  private void recordHistory(Quote quote, QuoteStatus from, QuoteStatus to, User user) {
    QuoteStatusHistory entry = new QuoteStatusHistory();
    entry.setQuote(quote);
    entry.setFromStatus(from);
    entry.setToStatus(to);
    entry.setChangedBy(user);
    entry.setChangedAt(LocalDateTime.now());
    historyRepository.save(entry);
  }

  private void replaceDays(Quote quote, QuoteUpdateRequest request) {
    quote.getDays().clear();
    if (request.getDays() == null)
      return;
    for (QuoteDayRequest d : request.getDays()) {
      QuoteDay day = new QuoteDay();
      day.setQuote(quote);
      day.setDayNumber(d.getDayNumber());
      day.setDate(d.getDate());
      day.setTitle(d.getTitle());
      day.setSummary(d.getSummary());
      day.setNightLocation(d.getNightLocation());
      day.setDescription(d.getDescription());
      day.setTransportDuration(d.getTransportDuration());
      day.setAccommodationName(d.getAccommodationName());
      day.setAccommodationLocation(d.getAccommodationLocation());
      day.setRoomType(d.getRoomType());
      day.setMeals(d.getMeals());
      day.setIncludedInDay(d.getIncludedInDay());
      quote.getDays().add(day);
    }
  }

  private void replaceInclusions(Quote quote, QuoteUpdateRequest request) {
    quote.getInclusions().clear();
    if (request.getInclusions() == null)
      return;
    for (QuoteInclusionRequest i : request.getInclusions()) {
      QuoteInclusion inc = new QuoteInclusion();
      inc.setQuote(quote);
      inc.setDescription(i.getDescription());
      inc.setIncluded(i.getIncluded());
      quote.getInclusions().add(inc);
    }
  }

  private void replacePaymentConditions(Quote quote, QuoteUpdateRequest request) {
    quote.getPaymentConditions().clear();
    if (request.getPaymentConditions() == null)
      return;
    for (PaymentConditionRequest p : request.getPaymentConditions()) {
      PaymentCondition cond = new PaymentCondition();
      cond.setQuote(quote);
      cond.setDescription(p.getDescription());
      cond.setPercentage(p.getPercentage());
      cond.setDueDateDescription(p.getDueDateDescription());
      quote.getPaymentConditions().add(cond);
    }
  }

  private void replaceSupplements(Quote quote, QuoteUpdateRequest request) {
    quote.getSupplements().clear();
    if (request.getSupplements() == null)
      return;
    for (QuoteSupplementRequest s : request.getSupplements()) {
      QuoteSupplement sup = new QuoteSupplement();
      sup.setQuote(quote);
      sup.setDescription(s.getDescription());
      sup.setPricePerPerson(s.getPricePerPerson());
      sup.setTotalPrice(s.getTotalPrice());
      sup.setCurrency(s.getCurrency() != null ? s.getCurrency() : "EUR");
      quote.getSupplements().add(sup);
    }
  }

  private void replaceAccommodations(Quote quote, QuoteUpdateRequest request) {
    quote.getAccommodations().clear();
    if (request.getAccommodations() == null)
      return;
    for (QuoteAccomodationRequest a : request.getAccommodations()) {
      QuoteAccommodation acc = new QuoteAccommodation();
      acc.setQuote(quote);
      acc.setName(a.getName());
      acc.setLocation(a.getLocation());
      acc.setRating(a.getRating());
      acc.setDescription(a.getDescription());
      acc.setDisplayOrder(a.getDisplayOrder());
      quote.getAccommodations().add(acc);
    }
  }

  private User findUserByEmail(String email) {
    return userRepository.findByEmailIgnoreCase(email)
        .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable: " + email));
  }

  private Quote findQuoteForAgency(Long quoteId, Long agencyId) {
    return quoteRepository.findByIdAndAgencyId(quoteId, agencyId)
        .orElseThrow(() -> new ResourceNotFoundException("Devis avec l'id " + quoteId + " introuvable"));
  }

  /** Row lock: status checks and writes on one quote run one after the other, so none works on a stale status. */
  private Quote findQuoteForUpdate(Long quoteId, Long agencyId) {
    return quoteRepository.findByIdAndAgencyIdForUpdate(quoteId, agencyId)
        .orElseThrow(() -> new ResourceNotFoundException("Devis avec l'id " + quoteId + " introuvable"));
  }

  private void validateStatusTransition(QuoteStatus current, QuoteStatus next) {
    boolean valid = switch (current) {
      case PENDING -> Set.of(QuoteStatus.SENT, QuoteStatus.CANCELLED).contains(next);
      case SENT -> Set.of(QuoteStatus.SIGNED, QuoteStatus.CANCELLED).contains(next);
      case SIGNED -> Set.of(QuoteStatus.PAID, QuoteStatus.CANCELLED).contains(next);
      case PAID, CANCELLED -> false;
    };
    if (!valid) {
      throw new InvalidStatusTransitionException("Transition invalide : " + current + " → " + next);
    }
  }

  private String generateReferenceNumber(Long quoteId) {
    return "DEV-%d-%04d".formatted(Year.now().getValue(), quoteId);
  }
}
