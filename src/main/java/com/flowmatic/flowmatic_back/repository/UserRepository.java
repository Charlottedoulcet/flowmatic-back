package com.flowmatic.flowmatic_back.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.flowmatic.flowmatic_back.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

  public Optional<User> findByEmail(String email);

  public Boolean existsByEmail(String email);

  public Boolean existsByEmailAndIdNot(String email, Long id);

  public List<User> findByAgencyId(Long agencyId);

  public Optional<User> findByIdAndAgencyId(Long id, Long agencyId);
}
