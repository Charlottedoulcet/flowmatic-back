package com.flowmatic.flowmatic_back.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.flowmatic.flowmatic_back.entity.QuoteShareLink;

public interface QuoteShareLinkRepository extends JpaRepository<QuoteShareLink, Long> {

  @EntityGraph(attributePaths = { "quote", "quote.agency" })
  Optional<QuoteShareLink> findByTokenHash(String tokenHash);

  /** Not revoked (may be expired). */
  List<QuoteShareLink> findByQuoteIdAndRevokedAtIsNull(Long quoteId);

  @Modifying
  @Query("DELETE FROM QuoteShareLink l WHERE l.quote.id = :quoteId")
  void deleteByQuoteId(@Param("quoteId") Long quoteId);

  @Modifying
  @Query("UPDATE QuoteShareLink l SET l.createdBy = null WHERE l.createdBy.id = :userId")
  void nullifyCreatedBy(@Param("userId") Long userId);
}
