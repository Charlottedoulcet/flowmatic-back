package com.flowmatic.flowmatic_back.security;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.flowmatic.flowmatic_back.controller.PublicQuoteController;
import com.flowmatic.flowmatic_back.dto.response.share.PublicQuoteResponse;
import com.flowmatic.flowmatic_back.exception.ResourceNotFoundException;
import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.service.QuoteShareService;

/** Real SecurityConfig + real filters + real controller: the public route must work with no or a broken token. */
@WebMvcTest(controllers = PublicQuoteController.class)
@Import({ SecurityConfig.class, com.flowmatic.flowmatic_back.config.CorsConfig.class })
class PublicQuoteEndpointTest {

  private static final String TOKEN = "A".repeat(43);
  private static final String GONE = "Ce lien est invalide ou a expiré.";

  @Autowired MockMvc mvc;
  @MockitoBean JwtTokenService jwtTokenService;
  @MockitoBean UserRepository userRepository;
  @MockitoBean CustomAuthenticationManager customAuthenticationManager;
  @MockitoBean QuoteShareService shareService;

  private PublicQuoteResponse sample() {
    return new PublicQuoteResponse(
        new PublicQuoteResponse.AgencyView("Agence Soleil", null, "#112233", null, null),
        new PublicQuoteResponse.QuoteView("Safari", "Marie", "DEV-1", 2, "Kenya", null, null, null, null, "EUR",
            null, List.of(), List.of(), List.of(), List.of(), List.of()),
        Instant.parse("2026-07-01T00:00:00Z"));
  }

  @Test
  void validToken_isPublic_noAuthorizationNeeded() throws Exception {
    when(shareService.getPublicQuote(TOKEN)).thenReturn(sample());

    mvc.perform(get("/api/public/quotes/" + TOKEN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.agency.name").value("Agence Soleil"))
        .andExpect(jsonPath("$.quote.title").value("Safari"))
        .andExpect(jsonPath("$.validUntil").value("2026-07-01T00:00:00Z"));
  }

  @Test
  void response_isNeverCached_andNeverLeaksTheUrlAsReferrer() throws Exception {
    when(shareService.getPublicQuote(TOKEN)).thenReturn(sample());

    mvc.perform(get("/api/public/quotes/" + TOKEN))
        .andExpect(header().string("Cache-Control", containsString("no-store")))
        .andExpect(header().string("Referrer-Policy", "no-referrer"));
  }

  @Test
  void gone_is404WithTheFrenchMessage_andTheSameSecurityHeaders() throws Exception {
    when(shareService.getPublicQuote(anyString())).thenThrow(new ResourceNotFoundException(GONE));

    mvc.perform(get("/api/public/quotes/" + TOKEN))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.message").value(GONE))
        .andExpect(header().string("Cache-Control", containsString("no-store")))
        .andExpect(header().string("Referrer-Policy", "no-referrer"));
  }

  @Test
  void brokenOrStaleBearerToken_doesNotBreakThePublicRoute() throws Exception {
    when(shareService.getPublicQuote(TOKEN)).thenReturn(sample());
    when(jwtTokenService.verify("garbage")).thenThrow(new com.auth0.jwt.exceptions.JWTDecodeException("x"));
    when(jwtTokenService.verify("expired")).thenThrow(new com.auth0.jwt.exceptions.TokenExpiredException("x", Instant.now()));

    mvc.perform(get("/api/public/quotes/" + TOKEN).header("Authorization", "Bearer garbage"))
        .andExpect(status().isOk());
    mvc.perform(get("/api/public/quotes/" + TOKEN).header("Authorization", "Bearer expired"))
        .andExpect(status().isOk());
  }

  @Test
  void onlyGetOnTheTokenPath_isPublic() throws Exception {
    mvc.perform(post("/api/public/quotes/" + TOKEN)).andExpect(status().isUnauthorized());
    mvc.perform(delete("/api/public/quotes/" + TOKEN)).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/public/quotes/" + TOKEN + "/extra")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/public/quotes")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/public/other")).andExpect(status().isUnauthorized());
    verifyNoInteractions(shareService);
  }

  @Test
  void passesTheRawPathVariableToTheService() throws Exception {
    when(shareService.getPublicQuote(TOKEN)).thenReturn(sample());

    mvc.perform(get("/api/public/quotes/" + TOKEN));

    verify(shareService).getPublicQuote(TOKEN);
  }

  @Test
  void rateLimit_isWiredIntoTheChain_perIp_withRetryAfter_andSecurityHeaders() throws Exception {
    when(shareService.getPublicQuote(TOKEN)).thenReturn(sample());
    for (int i = 0; i < 60; i++) {
      mvc.perform(get("/api/public/quotes/" + TOKEN).with(ip("9.9.9.9"))).andExpect(status().isOk());
    }

    mvc.perform(get("/api/public/quotes/" + TOKEN).with(ip("9.9.9.9")))
        .andExpect(status().isTooManyRequests())
        .andExpect(header().string("Retry-After", "60"))
        .andExpect(header().string("Cache-Control", containsString("no-store")))
        .andExpect(header().string("Referrer-Policy", "no-referrer"));
    // another IP is unaffected
    mvc.perform(get("/api/public/quotes/" + TOKEN).with(ip("8.8.8.8"))).andExpect(status().isOk());
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor ip(String addr) {
    return r -> {
      r.setRemoteAddr(addr);
      return r;
    };
  }
}
