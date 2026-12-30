package com.flowmatic.flowmatic_back.security;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.flowmatic.flowmatic_back.controller.AgencyController;
import com.flowmatic.flowmatic_back.controller.QuoteController;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;
import com.flowmatic.flowmatic_back.entity.enums.Role;
import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.service.AgencyService;
import com.flowmatic.flowmatic_back.service.PdfExtractionService;
import com.flowmatic.flowmatic_back.service.QuoteService;

/** Real SecurityConfig + real JWTAuthorizationFilter + real controllers; only collaborators are mocked. */
@WebMvcTest(controllers = { QuoteController.class, AgencyController.class })
@Import({ SecurityConfig.class, com.flowmatic.flowmatic_back.config.CorsConfig.class })
class AuthenticatedEndpointsTest {

  @Autowired MockMvc mvc;
  @MockitoBean JwtTokenService jwtTokenService;
  @MockitoBean UserRepository userRepository;
  @MockitoBean CustomAuthenticationManager customAuthenticationManager;
  @MockitoBean QuoteService quoteService;
  @MockitoBean AgencyService agencyService;
  @MockitoBean PdfExtractionService pdfExtractionService;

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
  void getQuotes_passesAuthenticatedEmailToService() throws Exception {
    mvc.perform(get("/api/quotes").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isOk());
    verify(quoteService).search(eq("alice@x.com"), isNull(), isNull(), isNull(), eq(0), eq(10));
  }

  @Test
  void getQuotes_forwardsFiltersAndPaging() throws Exception {
    mvc.perform(get("/api/quotes?status=PAID&q=paris&scope=mine&page=2&size=25")
        .header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isOk());
    verify(quoteService).search(eq("alice@x.com"), eq(QuoteStatus.PAID), eq("paris"), eq("mine"), eq(2), eq(25));
  }

  @Test
  void getQuotes_unknownStatus_is400InFrench() throws Exception {
    mvc.perform(get("/api/quotes?status=BOGUS").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Paramètre invalide : status"));
  }

  @Test
  void getStats_passesEmailAndScope() throws Exception {
    mvc.perform(get("/api/quotes/stats?scope=mine").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isOk());
    verify(quoteService).getStats(eq("alice@x.com"), eq("mine"));
  }

  @Test
  void getHistory_returnsEntriesWithoutEmail() throws Exception {
    var entry = new com.flowmatic.flowmatic_back.dto.response.quote.QuoteStatusHistoryResponse(
        null, QuoteStatus.PENDING, java.time.LocalDateTime.of(2026, 1, 1, 9, 0),
        new com.flowmatic.flowmatic_back.dto.response.quote.QuoteStatusHistoryResponse.ChangedBy(5L, "Alice", "Dupont"));
    when(quoteService.getHistory(7L, "alice@x.com")).thenReturn(List.of(entry));

    mvc.perform(get("/api/quotes/7/history").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].fromStatus").doesNotExist())
        .andExpect(jsonPath("$[0].toStatus").value("PENDING"))
        .andExpect(jsonPath("$[0].changedAt").value(java.time.LocalDateTime.parse("2026-01-01T09:00:00")
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toString()))
        .andExpect(jsonPath("$[0].changedBy.id").value(5))
        .andExpect(jsonPath("$[0].changedBy.firstName").value("Alice"))
        .andExpect(jsonPath("$[0].changedBy.email").doesNotExist())
        .andExpect(jsonPath("$[0].changedBy.password").doesNotExist());
  }

  @Test
  void getHistory_noToken_is401() throws Exception {
    mvc.perform(get("/api/quotes/7/history")).andExpect(status().isUnauthorized());
  }

  @Test
  void getAgency_passesAuthenticatedEmailToService() throws Exception {
    mvc.perform(get("/api/agency").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isOk());
    verify(agencyService).getAgency(eq("alice@x.com"));
  }

  @Test
  void noToken_is401WithStandardErrorJson() throws Exception {
    mvc.perform(get("/api/quotes"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.error").value("Unauthorized"))
        .andExpect(jsonPath("$.message").exists())
        .andExpect(jsonPath("$.timestamp").exists());
  }

  @Test
  void invalidToken_is401WithStandardErrorJson() throws Exception {
    when(jwtTokenService.verify("bad")).thenThrow(new com.auth0.jwt.exceptions.JWTDecodeException("x"));
    mvc.perform(get("/api/quotes").header("Authorization", "Bearer bad"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.message").exists())
        .andExpect(jsonPath("$.timestamp").exists());
  }

  @Test
  void missingRole_is403WithStandardErrorJson() throws Exception {
    mvc.perform(get("/api/users").header("Authorization", loginAs(Role.EMPLOYEE)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.status").value(403))
        .andExpect(jsonPath("$.error").value("Forbidden"))
        .andExpect(jsonPath("$.message").exists())
        .andExpect(jsonPath("$.timestamp").exists());
  }
}
