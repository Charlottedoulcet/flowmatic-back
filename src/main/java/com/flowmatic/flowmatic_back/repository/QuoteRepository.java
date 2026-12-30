package com.flowmatic.flowmatic_back.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.flowmatic.flowmatic_back.entity.Quote;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

public interface QuoteRepository extends JpaRepository<Quote, Long>, JpaSpecificationExecutor<Quote> {

  @Override
  @EntityGraph(attributePaths = "createdBy")
  Page<Quote> findAll(Specification<Quote> spec, Pageable pageable);

  public List<Quote> findByAgencyId(Long agencyId);

  @Query("SELECT q FROM Quote q LEFT JOIN FETCH q.createdBy WHERE q.agency.id = :agencyId ORDER BY q.createdAt DESC, q.id DESC")
  List<Quote> findByAgencyIdWithCreatedBy(@Param("agencyId") Long agencyId);

  public List<Quote> findByAgencyIdAndCreatedById(Long agencyId, Long userId);

  public Optional<Quote> findByIdAndAgencyId(Long id, Long agencyId);

  /** Row lock, so concurrent writes on one quote (update, status, delete, share link) run one after the other. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT q FROM Quote q WHERE q.id = :id AND q.agency.id = :agencyId")
  Optional<Quote> findByIdAndAgencyIdForUpdate(@Param("id") Long id, @Param("agencyId") Long agencyId);

  public long countByAgencyId(Long agencyId);

  @Modifying
  @Query("UPDATE Quote q SET q.createdBy = null WHERE q.createdBy.id = :userId")
  void nullifyCreatedBy(@Param("userId") Long userId);

  // Stats rows: [status, count] and [currency, revenue]; revenue = price x participants (1 if missing), PAID only.
  @Query("SELECT q.status, COUNT(q) FROM Quote q WHERE q.agency.id = :agencyId GROUP BY q.status")
  List<Object[]> countByStatusForAgency(@Param("agencyId") Long agencyId);

  @Query("SELECT q.status, COUNT(q) FROM Quote q WHERE q.agency.id = :agencyId AND q.createdBy.id = :userId GROUP BY q.status")
  List<Object[]> countByStatusForCreator(@Param("agencyId") Long agencyId, @Param("userId") Long userId);

  @Query("SELECT q.currency, SUM(q.pricePerPerson * COALESCE(q.participantCount, 1)) FROM Quote q "
      + "WHERE q.agency.id = :agencyId AND q.status = com.flowmatic.flowmatic_back.entity.enums.QuoteStatus.PAID GROUP BY q.currency")
  List<Object[]> paidRevenueForAgency(@Param("agencyId") Long agencyId);

  @Query("SELECT q.currency, SUM(q.pricePerPerson * COALESCE(q.participantCount, 1)) FROM Quote q "
      + "WHERE q.agency.id = :agencyId AND q.createdBy.id = :userId AND q.status = com.flowmatic.flowmatic_back.entity.enums.QuoteStatus.PAID GROUP BY q.currency")
  List<Object[]> paidRevenueForCreator(@Param("agencyId") Long agencyId, @Param("userId") Long userId);

}
