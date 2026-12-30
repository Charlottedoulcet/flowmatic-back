package com.flowmatic.flowmatic_back.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.flowmatic.flowmatic_back.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

  // Always case-insensitive: legacy rows may be stored with mixed case (the unique index is case-sensitive).
  public Optional<User> findByEmailIgnoreCase(String email);

  public Boolean existsByEmailIgnoreCase(String email);

  public Boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

  public List<User> findByAgencyId(Long agencyId);

  public Optional<User> findByIdAndAgencyId(Long id, Long agencyId);

  /**
   * Row lock until the transaction ends. Selects the id only, so no entity is cached before the lock is held:
   * call it before loading that user, and the load then sees what concurrent updates committed.
   */
  @Query(value = "SELECT id FROM users WHERE id = :id FOR UPDATE", nativeQuery = true)
  Optional<Long> lockById(@Param("id") Long id);
}
