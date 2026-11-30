package com.flowmatic.flowmatic_back.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.flowmatic.flowmatic_back.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

  // Always case-insensitive: legacy rows may be stored with mixed case (the unique index is case-sensitive).
  public Optional<User> findByEmailIgnoreCase(String email);

  public Boolean existsByEmailIgnoreCase(String email);

  public Boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

  public List<User> findByAgencyId(Long agencyId);

  public Optional<User> findByIdAndAgencyId(Long id, Long agencyId);
}
