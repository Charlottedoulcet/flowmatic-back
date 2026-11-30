package com.flowmatic.flowmatic_back.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import jakarta.validation.ConstraintViolationException;

class GlobalExceptionHandlerTest {

  @RestController
  static class Boom {
    record Body(String name) {}

    @PostMapping("/body")
    String body(@RequestBody Body b) { return "ok"; }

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
  void uploadTooLargeIs413() throws Exception {
    mvc.perform(get("/size")).andExpect(status().isPayloadTooLarge())
        .andExpect(jsonPath("$.status").value(413));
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
    mvc.perform(get("/nope")).andExpect(status().isNotFound());
  }

  @Test
  void wrongMethodIs405() throws Exception {
    mvc.perform(post("/int")).andExpect(status().isMethodNotAllowed());
  }

  @Test
  void responseStatusExceptionKeepsItsStatus() throws Exception {
    mvc.perform(get("/rse")).andExpect(status().isIAmATeapot());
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
}
