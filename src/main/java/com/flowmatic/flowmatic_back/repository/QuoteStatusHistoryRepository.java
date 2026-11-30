package com.flowmatic.flowmatic_back.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.flowmatic.flowmatic_back.entity.QuoteStatusHistory;

public interface QuoteStatusHistoryRepository extends JpaRepository<QuoteStatusHistory, Long> {

  @EntityGraph(attributePaths = "changedBy")
  List<QuoteStatusHistory> findByQuoteIdOrderByChangedAtAscIdAsc(Long quoteId);

  @Modifying
  @Query("DELETE FROM QuoteStatusHistory h WHERE h.quote.id = :quoteId")
  void deleteByQuoteId(@Param("quoteId") Long quoteId);

  @Modifying
  @Query("UPDATE QuoteStatusHistory h SET h.changedBy = null WHERE h.changedBy.id = :userId")
  void nullifyChangedBy(@Param("userId") Long userId);
}
