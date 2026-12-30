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
   * Only a user of the caller's agency is locked: a guessed id from elsewhere locks nothing.
   */
  @Query(value = "SELECT id FROM users WHERE id = :id AND agency_id = "
      + "(SELECT agency_id FROM users WHERE lower(email) = lower(:callerEmail)) FOR UPDATE", nativeQuery = true)
  Optional<Long> lockByIdInCallerAgency(@Param("id") Long id, @Param("callerEmail") String callerEmail);
}
