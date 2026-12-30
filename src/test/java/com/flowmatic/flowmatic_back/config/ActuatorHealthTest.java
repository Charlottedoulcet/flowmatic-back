package com.flowmatic.flowmatic_back.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.security.CustomAuthenticationManager;
import com.flowmatic.flowmatic_back.security.JwtTokenService;
import com.flowmatic.flowmatic_back.service.AgencyService;
import com.flowmatic.flowmatic_back.service.AuthService;
import com.flowmatic.flowmatic_back.service.CloudinaryService;
import com.flowmatic.flowmatic_back.service.ImageSearchService;
import com.flowmatic.flowmatic_back.service.PdfExtractionService;
import com.flowmatic.flowmatic_back.service.QuoteService;
import com.flowmatic.flowmatic_back.service.UserService;

/**
 * Whole application context minus the database (full context needs Postgres): real SecurityConfig, real
 * application.properties, real actuator. Repositories and services are mocked; placeholders get dummy values.
 */
@SpringBootTest(properties = {
    "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
        + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
        + "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration",
    "DB_USERNAME=x", "DB_PASSWORD=x", "JWT_SECRET=x", "JWT_EXPIRATION=1000", "UNSPLASH_ACCESS_KEY=x",
    "CLOUDINARY_CLOUD_NAME=x", "CLOUDINARY_API_KEY=x", "CLOUDINARY_API_SECRET=x" })
@AutoConfigureMockMvc
class ActuatorHealthTest {

  @Autowired MockMvc mvc;
  @MockitoBean JwtTokenService jwtTokenService;
  @MockitoBean UserRepository userRepository;
  @MockitoBean com.flowmatic.flowmatic_back.repository.AgencyRepository agencyRepository;
  @MockitoBean com.flowmatic.flowmatic_back.repository.QuoteRepository quoteRepository;
  @MockitoBean CustomAuthenticationManager customAuthenticationManager;
  @MockitoBean QuoteService quoteService;
  @MockitoBean com.flowmatic.flowmatic_back.service.QuoteShareService quoteShareService;
  @MockitoBean AgencyService agencyService;
  @MockitoBean PdfExtractionService pdfExtractionService;
  @MockitoBean AuthService authService;
  @MockitoBean UserService userService;
  @MockitoBean ImageSearchService imageSearchService;
  @MockitoBean CloudinaryService cloudinaryService;

  @Test
  void health_isPublic_andShowsStatusOnly() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components").doesNotExist())
        .andExpect(jsonPath("$.details").doesNotExist());
  }

  @Test
  void livenessAndReadiness_arePublic() throws Exception {
    mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
    mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
  }

  @Test
  void health_carriesTheRequestIdHeader() throws Exception {
    mvc.perform(get("/actuator/health").header("X-Request-Id", "probe-1"))
        .andExpect(header().string("X-Request-Id", "probe-1"));
  }

  @Test
  void cors_exposesRequestIdAndAuthorization_toBrowserJs() throws Exception {
    mvc.perform(get("/actuator/health").header("Origin", "http://localhost:5173"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Expose-Headers",
            org.hamcrest.Matchers.allOf(org.hamcrest.Matchers.containsString("X-Request-Id"),
                org.hamcrest.Matchers.containsString("Authorization"))));
  }

  @Test
  void otherActuatorEndpoints_areNotReachable() throws Exception {
    // unauthenticated: security answers 401 before anything is served
    mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
    mvc.perform(get("/actuator/beans")).andExpect(status().isUnauthorized());
  }

  @Test
  void otherActuatorEndpoints_areNotExposedEvenWithAToken() throws Exception {
    org.springframework.security.core.userdetails.User u = new org.springframework.security.core.userdetails.User(
        "x", "x", java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN")));
    for (String p : new String[] { "/actuator/env", "/actuator/beans", "/actuator/metrics" }) {
      mvc.perform(get(p).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(u)))
          .andExpect(status().isNotFound());
    }
  }
}
