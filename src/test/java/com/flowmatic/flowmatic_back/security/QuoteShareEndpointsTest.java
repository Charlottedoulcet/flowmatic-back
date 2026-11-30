package com.flowmatic.flowmatic_back.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.flowmatic.flowmatic_back.controller.QuoteShareController;
import com.flowmatic.flowmatic_back.dto.response.share.ShareLinkCreatedResponse;
import com.flowmatic.flowmatic_back.dto.response.share.ShareLinkStatusResponse;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.Role;
import com.flowmatic.flowmatic_back.exception.ResourceNotFoundException;
import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.service.QuoteShareService;

/** Real SecurityConfig + real JWTAuthorizationFilter + real controller; the service is mocked. */
@WebMvcTest(controllers = QuoteShareController.class)
@Import({ SecurityConfig.class, com.flowmatic.flowmatic_back.config.CorsConfig.class })
class QuoteShareEndpointsTest {

  private static final Instant EXPIRES = Instant.parse("2026-07-01T10:00:00Z");

  @Autowired MockMvc mvc;
  @MockitoBean JwtTokenService jwtTokenService;
  @MockitoBean UserRepository userRepository;
  @MockitoBean CustomAuthenticationManager customAuthenticationManager;
  @MockitoBean QuoteShareService shareService;

  private String loginAs(Role role) {
    User u = new User();
    u.setId(5L);
    u.setEmail("alice@x.com");
    u.setPassword("h");
    u.setRoles(new HashSet<>(Set.of(role)));
    when(userRepository.findById(5L)).thenReturn(Optional.of(u));
    var jwt = JWT.decode(JWT.create().withSubject("5").withClaim("roles", List.of("x"))
        .sign(Algorithm.HMAC256("0123456789abcdef0123456789abcdef")));
    when(jwtTokenService.verify("tok")).thenReturn(jwt);
    return "Bearer tok";
  }

  @Test
  void create_withoutBody_usesDefault_andReturns201WithTokenAndExpiry() throws Exception {
    when(shareService.create(eq(7L), isNull(), eq("alice@x.com")))
        .thenReturn(new ShareLinkCreatedResponse("tok-abc", EXPIRES));

    mvc.perform(post("/api/quotes/7/share-link").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.token").value("tok-abc"))
        .andExpect(jsonPath("$.expiresAt").value("2026-07-01T10:00:00Z"));
  }

  @Test
  void create_forwardsExpiresInDays() throws Exception {
    when(shareService.create(7L, 90, "alice@x.com")).thenReturn(new ShareLinkCreatedResponse("t", EXPIRES));

    mvc.perform(post("/api/quotes/7/share-link").header("Authorization", loginAs(Role.EMPLOYEE))
        .contentType(MediaType.APPLICATION_JSON).content("{\"expiresInDays\":90}"))
        .andExpect(status().isCreated());
    verify(shareService).create(7L, 90, "alice@x.com");
  }

  @ParameterizedTest
  @ValueSource(strings = { "0", "-5", "366", "100000" })
  void create_daysOutOfRange_is400InFrench_andNothingIsCreated(String days) throws Exception {
    mvc.perform(post("/api/quotes/7/share-link").header("Authorization", loginAs(Role.EMPLOYEE))
        .contentType(MediaType.APPLICATION_JSON).content("{\"expiresInDays\":" + days + "}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value(
            "expiresInDays: La durée de validité doit être comprise entre 1 et 365 jours"));
    verify(shareService, never()).create(any(), any(), any());
  }

  @ParameterizedTest
  @ValueSource(strings = { "2.5", "\"abc\"" })
  void create_nonIntegerDays_is400(String days) throws Exception {
    mvc.perform(post("/api/quotes/7/share-link").header("Authorization", loginAs(Role.EMPLOYEE))
        .contentType(MediaType.APPLICATION_JSON).content("{\"expiresInDays\":" + days + "}"))
        .andExpect(status().isBadRequest());
    verify(shareService, never()).create(any(), any(), any());
  }

  @Test
  void create_unknownOrOtherAgencyQuote_is404() throws Exception {
    when(shareService.create(eq(99L), any(), any())).thenThrow(new ResourceNotFoundException("Devis avec l'id 99 introuvable"));

    mvc.perform(post("/api/quotes/99/share-link").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Devis avec l'id 99 introuvable"));
  }

  @Test
  void status_returnsMetadata_andNeverAToken() throws Exception {
    when(shareService.getStatus(7L, "alice@x.com"))
        .thenReturn(new ShareLinkStatusResponse(true, EXPIRES, Instant.parse("2026-06-01T10:00:00Z")));

    mvc.perform(get("/api/quotes/7/share-link").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.active").value(true))
        .andExpect(jsonPath("$.expiresAt").value("2026-07-01T10:00:00Z"))
        .andExpect(jsonPath("$.createdAt").value("2026-06-01T10:00:00Z"))
        .andExpect(jsonPath("$.token").doesNotExist());
  }

  @Test
  void status_noLink_is200Inactive() throws Exception {
    when(shareService.getStatus(7L, "alice@x.com")).thenReturn(new ShareLinkStatusResponse(false, null, null));

    mvc.perform(get("/api/quotes/7/share-link").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.active").value(false))
        .andExpect(jsonPath("$.expiresAt").isEmpty());
  }

  @Test
  void revoke_is204() throws Exception {
    mvc.perform(delete("/api/quotes/7/share-link").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isNoContent());
    verify(shareService).revoke(7L, "alice@x.com");
  }

  @Test
  void revoke_otherAgencyQuote_is404() throws Exception {
    org.mockito.Mockito.doThrow(new ResourceNotFoundException("Devis avec l'id 99 introuvable"))
        .when(shareService).revoke(99L, "alice@x.com");

    mvc.perform(delete("/api/quotes/99/share-link").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Devis avec l'id 99 introuvable"));
  }

  @Test
  void allThree_requireAToken_andTheEmployeeRole() throws Exception {
    mvc.perform(post("/api/quotes/7/share-link")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/quotes/7/share-link")).andExpect(status().isUnauthorized());
    mvc.perform(delete("/api/quotes/7/share-link")).andExpect(status().isUnauthorized());
    String admin = loginAs(Role.ADMIN);
    mvc.perform(post("/api/quotes/7/share-link").header("Authorization", admin)).andExpect(status().isForbidden());
    mvc.perform(get("/api/quotes/7/share-link").header("Authorization", admin)).andExpect(status().isForbidden());
    mvc.perform(delete("/api/quotes/7/share-link").header("Authorization", admin)).andExpect(status().isForbidden());
    verifyNoInteractions(shareService);
  }
}
