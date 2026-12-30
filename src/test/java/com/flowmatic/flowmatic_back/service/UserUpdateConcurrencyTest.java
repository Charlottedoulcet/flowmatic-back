package com.flowmatic.flowmatic_back.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.flowmatic.flowmatic_back.dto.request.user.UserUpdateRequest;
import com.flowmatic.flowmatic_back.entity.Agency;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.Role;
import com.flowmatic.flowmatic_back.exception.ResourceNotFoundException;
import com.flowmatic.flowmatic_back.mapper.UserMapper;
import com.flowmatic.flowmatic_back.repository.AgencyRepository;
import com.flowmatic.flowmatic_back.repository.UserRepository;

/** Two real transactions on a real PostgreSQL (row locks): skipped when no database is configured. */
@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = "jdbc:postgresql:.*")
@SpringBootTest
class UserUpdateConcurrencyTest {

  @Autowired UserService userService;
  @Autowired UserRepository users;
  @Autowired AgencyRepository agencies;
  @Autowired JdbcTemplate jdbc;
  @Autowired PlatformTransactionManager transactionManager;
  @MockitoSpyBean UserMapper userMapper;

  private final ExecutorService pool = Executors.newFixedThreadPool(2);
  private User alice;
  private Agency agency;

  @AfterEach
  void cleanUp() {
    pool.shutdownNow();
    users.delete(users.findById(alice.getId()).orElseThrow());
    agencies.delete(agency);
  }

  private UserUpdateRequest request(String firstName, String password) {
    UserUpdateRequest request = new UserUpdateRequest();
    request.setFirstName(firstName);
    request.setLastName("Martin");
    request.setEmail(alice.getEmail());
    request.setRoles(Set.of("ADMIN"));
    request.setPassword(password);
    return request;
  }

  // Self-edit on purpose: the user is then both the caller and the target, loaded twice in the same transaction.
  @Test
  void updateRunningBesideAPasswordChange_doesNotRestoreTheOldVersionOrPassword() throws Exception {
    createAlice();

    CountDownLatch nameUpdateHasRead = new CountDownLatch(1);
    CountDownLatch letNameUpdateCommit = new CountDownLatch(1);
    AtomicBoolean first = new AtomicBoolean(true);
    doAnswer(call -> {
      if (first.getAndSet(false)) { // hold the first transaction open, after its reads and before its commit
        nameUpdateHasRead.countDown();
        letNameUpdateCommit.await(10, TimeUnit.SECONDS);
      }
      return call.callRealMethod();
    }).when(userMapper).toResponse(any());

    var nameUpdate = pool.submit(() -> userService.updateUser(alice.getId(), request("Alicia", null), alice.getEmail()));
    assertThat(nameUpdateHasRead.await(10, TimeUnit.SECONDS)).isTrue();
    var passwordChange = pool.submit(
        () -> userService.updateUser(alice.getId(), request("Alice", "a-new-password"), alice.getEmail()));
    Thread.sleep(1_000); // time for the password change to commit, or to block on the row lock
    letNameUpdateCommit.countDown();
    nameUpdate.get(10, TimeUnit.SECONDS);
    passwordChange.get(10, TimeUnit.SECONDS);

    User stored = users.findById(alice.getId()).orElseThrow();
    assertThat(stored.getTokenVersion()).isEqualTo(1);
    assertThat(stored.getPassword()).isNotEqualTo("old-hash");
  }

  // The row lock must not be reachable by guessing ids: another agency gets its 404 without touching the row.
  @Test
  void callerFromAnotherAgency_neverLocksOrWaitsOnTheTargetRow() throws Exception {
    createAlice();
    Agency otherAgency = new Agency();
    otherAgency.setName("other");
    otherAgency = agencies.save(otherAgency);
    User mallory = save(otherAgency);
    try {
      new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
        jdbc.queryForList("SELECT id FROM users WHERE id = ? FOR UPDATE", alice.getId());
        var foreignUpdate = pool.submit(
            () -> userService.updateUser(alice.getId(), request("Eve", null), mallory.getEmail()));

        assertThatThrownBy(() -> foreignUpdate.get(5, TimeUnit.SECONDS))
            .hasCauseInstanceOf(ResourceNotFoundException.class);
      });
    } finally {
      users.delete(users.findById(mallory.getId()).orElseThrow());
      agencies.delete(otherAgency);
    }
  }

  private void createAlice() {
    agency = new Agency();
    agency.setName("race");
    agency = agencies.save(agency);
    alice = save(agency);
  }

  private User save(Agency in) {
    User user = new User();
    user.setAgency(in);
    user.setFirstName("Alice");
    user.setLastName("Martin");
    user.setEmail(UUID.randomUUID() + "@race.test");
    user.setPassword("old-hash");
    user.setRoles(new HashSet<>(Set.of(Role.ADMIN)));
    return users.save(user);
  }
}

