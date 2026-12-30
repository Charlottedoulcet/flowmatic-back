package com.flowmatic.flowmatic_back.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.flowmatic.flowmatic_back.dto.response.share.PublicQuoteResponse;
import com.flowmatic.flowmatic_back.dto.response.share.ShareLinkCreatedResponse;
import com.flowmatic.flowmatic_back.dto.response.share.ShareLinkStatusResponse;
import com.flowmatic.flowmatic_back.entity.Quote;
import com.flowmatic.flowmatic_back.entity.QuoteShareLink;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;
import com.flowmatic.flowmatic_back.exception.BadRequestException;
import com.flowmatic.flowmatic_back.exception.ResourceNotFoundException;
import com.flowmatic.flowmatic_back.repository.QuoteRepository;
import com.flowmatic.flowmatic_back.repository.QuoteShareLinkRepository;
import com.flowmatic.flowmatic_back.repository.UserRepository;

@Service
public class QuoteShareServiceImpl implements QuoteShareService {

  static final int DEFAULT_DAYS = 30;
  private static final int TOKEN_BYTES = 32;
  private static final Set<QuoteStatus> SHAREABLE = EnumSet.of(QuoteStatus.SENT, QuoteStatus.SIGNED, QuoteStatus.PAID);
  /** 32 bytes in unpadded base64url = 43 characters. Anything else cannot be one of our tokens. */
  private static final Pattern TOKEN_FORMAT = Pattern.compile("[A-Za-z0-9_-]{43}");
  /** One message for every failure: the caller must not learn whether a token existed, expired or was revoked. */
  static final String GONE = "Ce lien est invalide ou a expiré.";

  private final SecureRandom random = new SecureRandom();
  private final QuoteRepository quoteRepository;
  private final UserRepository userRepository;
  private final QuoteShareLinkRepository linkRepository;
  private final Clock clock;

  public QuoteShareServiceImpl(QuoteRepository quoteRepository, UserRepository userRepository,
      QuoteShareLinkRepository linkRepository, Clock clock) {
    this.quoteRepository = quoteRepository;
    this.userRepository = userRepository;
    this.linkRepository = linkRepository;
    this.clock = clock;
  }

  @Override
  @Transactional
  public ShareLinkCreatedResponse create(Long quoteId, Integer expiresInDays, String userEmail) {
    User user = findUser(userEmail);
    // Locked row: two simultaneous requests cannot both leave an active link behind.
    Quote quote = quoteRepository.findByIdAndAgencyIdForUpdate(quoteId, user.getAgency().getId())
        .orElseThrow(() -> notFound(quoteId));
    if (!SHAREABLE.contains(quote.getStatus())) {
      throw new BadRequestException(quote.getStatus() == QuoteStatus.PENDING
          ? "Marquez le devis comme envoyé avant de le partager"
          : "Un devis annulé ne peut pas être partagé");
    }
    Instant now = clock.instant();
    revokeActive(quoteId, now);

    byte[] bytes = new byte[TOKEN_BYTES];
    random.nextBytes(bytes);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

    QuoteShareLink link = new QuoteShareLink();
    link.setQuote(quote);
    link.setTokenHash(sha256(token));
    link.setCreatedAt(now);
    link.setExpiresAt(now.plus(Duration.ofDays(expiresInDays == null ? DEFAULT_DAYS : expiresInDays)));
    link.setCreatedBy(user);
    linkRepository.save(link);
    return new ShareLinkCreatedResponse(token, link.getExpiresAt());
  }

  @Override
  @Transactional(readOnly = true)
  public ShareLinkStatusResponse getStatus(Long quoteId, String userEmail) {
    if (!SHAREABLE.contains(findQuoteForUser(quoteId, userEmail).getStatus())) {
      return new ShareLinkStatusResponse(false, null, null); // the public read answers 404 for these
    }
    Instant now = clock.instant();
    return linkRepository.findByQuoteIdAndRevokedAtIsNull(quoteId).stream()
        .filter(l -> now.isBefore(l.getExpiresAt()))
        .max(Comparator.comparing(QuoteShareLink::getCreatedAt))
        .map(l -> new ShareLinkStatusResponse(true, l.getExpiresAt(), l.getCreatedAt()))
        .orElseGet(() -> new ShareLinkStatusResponse(false, null, null));
  }

  @Override
  @Transactional
  public void revoke(Long quoteId, String userEmail) {
    // Same row lock as create: a concurrent create must not commit a new active link after we returned.
    quoteRepository.findByIdAndAgencyIdForUpdate(quoteId, findUser(userEmail).getAgency().getId())
        .orElseThrow(() -> notFound(quoteId));
    revokeActive(quoteId, clock.instant());
  }

  @Override
  @Transactional(readOnly = true)
  public PublicQuoteResponse getPublicQuote(String token) {
    if (token == null || !TOKEN_FORMAT.matcher(token).matches()) {
      throw new ResourceNotFoundException(GONE);
    }
    QuoteShareLink link = linkRepository.findByTokenHash(sha256(token))
        .filter(l -> l.getRevokedAt() == null && clock.instant().isBefore(l.getExpiresAt()))
        .filter(l -> SHAREABLE.contains(l.getQuote().getStatus())) // ponytail: not shareable = same 404, no flag
        .orElseThrow(() -> new ResourceNotFoundException(GONE));
    return PublicQuoteResponse.from(link.getQuote(), link.getExpiresAt());
  }

  private void revokeActive(Long quoteId, Instant now) {
    List<QuoteShareLink> open = linkRepository.findByQuoteIdAndRevokedAtIsNull(quoteId);
    open.forEach(l -> l.setRevokedAt(now));
    linkRepository.saveAll(open);
  }

  private Quote findQuoteForUser(Long quoteId, String userEmail) {
    return quoteRepository.findByIdAndAgencyId(quoteId, findUser(userEmail).getAgency().getId())
        .orElseThrow(() -> notFound(quoteId));
  }

  private User findUser(String email) {
    return userRepository.findByEmailIgnoreCase(email)
        .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable: " + email));
  }

  private static ResourceNotFoundException notFound(Long quoteId) {
    return new ResourceNotFoundException("Devis avec l'id " + quoteId + " introuvable");
  }

  private static String sha256(String value) {
    try {
      return HexFormat.of().formatHex(
          MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e); // SHA-256 is mandatory in every JVM
    }
  }
}
