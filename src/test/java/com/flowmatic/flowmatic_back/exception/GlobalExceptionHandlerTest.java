package com.flowmatic.flowmatic_back.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.flowmatic.flowmatic_back.LogCapture;

import jakarta.validation.ConstraintViolationException;

class GlobalExceptionHandlerTest {

  @RestController
  static class Boom {
    record Body(String name) {}

    @PostMapping("/body")
    String body(@RequestBody Body b) { return "ok"; }

    @PostMapping("/quote")
    String quote(@jakarta.validation.Valid @RequestBody com.flowmatic.flowmatic_back.dto.request.quote.QuoteCreateRequest q) {
      return "ok";
    }

    @GetMapping("/int")
    String num(@RequestParam int n) { return "ok"; }

    @GetMapping("/size")
    String size() { throw new MaxUploadSizeExceededException(1); }

    @GetMapping("/denied")
    String denied() { throw new AccessDeniedException("secret detail"); }

    @GetMapping("/integrity")
    String integrity() { throw new DataIntegrityViolationException("sql secret"); }

    @GetMapping("/constraint")
    String constraint() { throw new ConstraintViolationException("x", java.util.Set.of()); }

    @GetMapping("/rse")
    String rse() { throw new ResponseStatusException(HttpStatus.I_AM_A_TEAPOT, "teapot"); }

    @GetMapping("/integrity-detail")
    String integrityDetail() {
      throw new DataIntegrityViolationException("could not execute statement [insert ... 'a@b.com']",
          new org.hibernate.exception.ConstraintViolationException("insert ... 'a@b.com'",
              new SQLException("Key (email)=(a@b.com) already exists"), "uk_user_email"));
    }

    @GetMapping("/rse-429")
    String rse429() {
      throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "provider detail") {
        @Override
        public org.springframework.http.HttpHeaders getHeaders() {
          var h = new org.springframework.http.HttpHeaders();
          h.set("Retry-After", "30");
          return h;
        }
      };
    }

    @GetMapping("/upstream")
    String upstream() {
      throw new ExtractionFailedException("msg", new org.springframework.web.client.HttpClientErrorException(
          HttpStatus.UNAUTHORIZED, "x", new org.springframework.http.HttpHeaders(),
          "PROVIDER-BODY".getBytes(), null));
    }

    @GetMapping("/boom")
    String boom() { throw new IllegalStateException("db password leaked"); }

    @GetMapping("/bad-gateway")
    String badGateway() { throw new ExtractionFailedException("msg", new RuntimeException("cause")); }
  }

  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    mvc = MockMvcBuilders.standaloneSetup(new Boom()).setControllerAdvice(new GlobalExceptionHandler()).build();
  }

  @Test
  void malformedJsonIs400() throws Exception {
    mvc.perform(post("/body").contentType(MediaType.APPLICATION_JSON).content("{bad"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.message").isNotEmpty())
        .andExpect(jsonPath("$.timestamp").exists());
  }

  @Test
  void typeMismatchIs400() throws Exception {
    mvc.perform(get("/int").param("n", "abc")).andExpect(status().isBadRequest());
  }

  @Test
  void missingParamIs400() throws Exception {
    mvc.perform(get("/int")).andExpect(status().isBadRequest());
  }

  @Test
  void uploadTooLargeIs413WithFrenchMessage() throws Exception {
    mvc.perform(get("/size")).andExpect(status().isPayloadTooLarge())
        .andExpect(jsonPath("$.status").value(413))
        .andExpect(jsonPath("$.message").value("Le fichier est trop volumineux (10 Mo maximum)."));
  }

  @Test
  void accessDeniedIs403WithoutLeakingMessage() throws Exception {
    mvc.perform(get("/denied")).andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret"))));
  }

  @Test
  void integrityViolationIs409WithoutLeakingSql() throws Exception {
    mvc.perform(get("/integrity")).andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("sql"))));
  }

  @Test
  void constraintViolationIs400() throws Exception {
    mvc.perform(get("/constraint")).andExpect(status().isBadRequest());
  }

  @Test
  void unknownRouteIs404() throws Exception {
    mvc.perform(get("/nope")).andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.error").value("Not Found"))
        .andExpect(jsonPath("$.message").value("Ressource introuvable."))
        .andExpect(jsonPath("$.timestamp").exists());
  }

  @Test
  void wrongMethodIs405WithAllowHeader() throws Exception {
    mvc.perform(post("/int")).andExpect(status().isMethodNotAllowed())
        .andExpect(header().string("Allow", "GET"))
        .andExpect(jsonPath("$.status").value(405))
        .andExpect(jsonPath("$.error").value("Method Not Allowed"))
        .andExpect(jsonPath("$.message").value("Méthode HTTP non autorisée."))
        .andExpect(jsonPath("$.timestamp").exists());
  }

  @Test
  void responseStatusExceptionKeepsItsStatusWithFrenchMessage() throws Exception {
    mvc.perform(get("/rse")).andExpect(status().isIAmATeapot())
        .andExpect(jsonPath("$.status").value(418))
        .andExpect(jsonPath("$.message").value("Requête invalide."))
        .andExpect(jsonPath("$.timestamp").exists());
  }

  @Test
  void responseStatusExceptionKeepsHeadersAndUsesFrenchMessageByStatus() throws Exception {
    mvc.perform(get("/rse-429")).andExpect(status().isTooManyRequests())
        .andExpect(header().string("Retry-After", "30"))
        .andExpect(jsonPath("$.status").value(429))
        .andExpect(jsonPath("$.error").value("Too Many Requests"))
        .andExpect(jsonPath("$.message").value("Trop de requêtes. Réessayez plus tard."));
  }

  @Test
  void integrityViolationLogsOnlyCauseClassAndConstraint() throws Exception {
    try (var logs = new LogCapture(GlobalExceptionHandler.class)) {
      mvc.perform(get("/integrity-detail")).andExpect(status().isConflict());
      String text = logs.allText();
      assertTrue(text.contains("uk_user_email"));
      assertTrue(text.contains("SQLException"));
      assertFalse(text.contains("a@b.com"));
      assertTrue(logs.events().stream().allMatch(e -> e.getThrowableProxy() == null));
    }
  }

  @Test
  void upstreamFailureLogsStatusAndClassNotBody() throws Exception {
    try (var logs = new LogCapture(GlobalExceptionHandler.class)) {
      mvc.perform(get("/upstream")).andExpect(status().isBadGateway());
      String text = logs.allText();
      assertTrue(text.contains("401"));
      assertTrue(text.contains("HttpClientErrorException"));
      assertFalse(text.contains("PROVIDER-BODY"));
      assertTrue(logs.events().stream().allMatch(e -> e.getThrowableProxy() == null));
    }
  }

  @Test
  void unexpectedIs500WithGenericMessage() throws Exception {
    mvc.perform(get("/boom")).andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.message").value("Une erreur inattendue s'est produite."));
  }

  @Test
  void extractionFailureIs502() throws Exception {
    mvc.perform(get("/bad-gateway")).andExpect(status().isBadGateway());
  }

  @Test
  void quoteValidationMessages_namePublicFields() throws Exception {
    String json = "{\"title\":\"T\",\"clientName\":\"C\",\"participantCount\":2,\"destination\":\"D\","
        + "\"startDate\":\"2026-06-01\",\"endDate\":\"2026-06-02\",\"pricePerPerson\":10,\"currency\":\"EUR\","
        + "\"days\":[null,{\"dayNumber\":1,\"date\":\"a\",\"title\":\"a\"},{\"dayNumber\":1,\"date\":\"b\",\"title\":\"b\"}],"
        + "\"paymentConditions\":[{\"description\":\"a\",\"percentage\":70,\"dueDateDescription\":\"x\"},"
        + "{\"description\":\"b\",\"percentage\":70,\"dueDateDescription\":\"y\"}]}";
    mvc.perform(post("/quote").contentType(MediaType.APPLICATION_JSON).content(json))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("days[0]: ")))
        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("paymentConditions: ")))
        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("days: ")));
  }
}
