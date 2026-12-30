package com.flowmatic.flowmatic_back.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.flowmatic.flowmatic_back.controller.ImageSearchController;
import com.flowmatic.flowmatic_back.controller.UploadController;
import com.flowmatic.flowmatic_back.entity.User;
import com.flowmatic.flowmatic_back.entity.enums.Role;
import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.service.CloudinaryService;
import com.flowmatic.flowmatic_back.service.ImageSearchService;

/** Real SecurityConfig + real filters and controllers; the paid services are mocked. */
@WebMvcTest(controllers = { ImageSearchController.class, UploadController.class })
@Import({ SecurityConfig.class, com.flowmatic.flowmatic_back.config.CorsConfig.class })
class SecurityHardeningEndpointsTest {

  @Autowired MockMvc mvc;
  @MockitoBean JwtTokenService jwtTokenService;
  @MockitoBean UserRepository userRepository;
  @MockitoBean CustomAuthenticationManager customAuthenticationManager;
  @MockitoBean ImageSearchService imageSearchService;
  @MockitoBean CloudinaryService cloudinaryService;

  /** One user per test: the limiters live as long as the Spring context. */
  private String loginAs(long id) {
    User u = new User();
    u.setId(id);
    u.setEmail("u" + id + "@x.com");
    u.setPassword("h");
    u.setRoles(new HashSet<>(Set.of(Role.EMPLOYEE)));
    when(userRepository.findById(id)).thenReturn(Optional.of(u));
    var jwt = JWT.decode(JWT.create().withSubject(String.valueOf(id)).withClaim("roles", List.of("x"))
        .sign(Algorithm.HMAC256("0123456789abcdef0123456789abcdef")));
    when(jwtTokenService.verify("tok" + id)).thenReturn(jwt);
    return "Bearer tok" + id;
  }

  @Test
  void login_isPostOnly_otherMethodsNeverCheckThePassword() throws Exception {
    mvc.perform(put("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
        .content("{\"email\":\"a@b.com\",\"password\":\"guess\"}"))
        .andExpect(status().isUnauthorized());

    verify(customAuthenticationManager, never()).authenticate(any());
  }

  @Test
  void imageSearch_isLimitedPerUser_includingHeadAndEncodedPaths() throws Exception {
    String alice = loginAs(101);
    for (int i = 0; i < 30; i++) {
      mvc.perform(get("/api/images/search?query=paris").header("Authorization", alice)).andExpect(status().isOk());
    }

    mvc.perform(get("/api/images/search?query=paris").header("Authorization", alice))
        .andExpect(status().isTooManyRequests());
    mvc.perform(head("/api/images/search?query=paris").header("Authorization", alice))
        .andExpect(status().isTooManyRequests());
    mvc.perform(get(URI.create("/api/images/s%65arch?query=paris")).header("Authorization", alice))
        .andExpect(status().isTooManyRequests());
    mvc.perform(get("/api/images/search?query=paris").header("Authorization", loginAs(102)))
        .andExpect(status().isOk());
  }

  @Test
  void imageUpload_isLimitedPerUser() throws Exception {
    String alice = loginAs(201);
    when(cloudinaryService.uploadImage(any())).thenReturn("https://img");
    var file = new MockMultipartFile("file", "a.png", "image/png", new byte[] { 1 });
    for (int i = 0; i < 30; i++) {
      mvc.perform(multipart("/api/uploads/image").file(file).header("Authorization", alice))
          .andExpect(status().isOk());
    }

    mvc.perform(multipart("/api/uploads/image").file(file).header("Authorization", alice))
        .andExpect(status().isTooManyRequests());
    mvc.perform(multipart("/api/uploads/image").file(file).header("Authorization", loginAs(202)))
        .andExpect(status().isOk());
  }

  @Test
  void imageSearch_queryOver255Characters_is400_andNotSentUpstream() throws Exception {
    String alice = loginAs(301);

    mvc.perform(get("/api/images/search").param("query", "a".repeat(255)).header("Authorization", alice))
        .andExpect(status().isOk());
    mvc.perform(get("/api/images/search").param("query", "a".repeat(256)).header("Authorization", alice))
        .andExpect(status().isBadRequest());

    verify(imageSearchService, never()).search(org.mockito.ArgumentMatchers.eq("a".repeat(256)),
        org.mockito.ArgumentMatchers.anyInt());
  }
}
