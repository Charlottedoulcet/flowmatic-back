package com.flowmatic.flowmatic_back.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import com.flowmatic.flowmatic_back.dto.request.agency.AgencyUpdateRequest;
import com.flowmatic.flowmatic_back.dto.response.agency.AgencyResponse;
import com.flowmatic.flowmatic_back.service.AgencyService;

@RestController
@RequestMapping("/api/agency")
public class AgencyController {

  private final AgencyService agencyService;

  public AgencyController(AgencyService agencyService) {
    this.agencyService = agencyService;
  }

  @GetMapping
  @PreAuthorize("isAuthenticated()")
  public ResponseEntity<AgencyResponse> getAgency(
      Authentication auth) {
    return ResponseEntity.ok(agencyService.getAgency(auth.getName()));
  }

  @PutMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<AgencyResponse> updateAgency(
      @Valid @RequestBody AgencyUpdateRequest request,
      Authentication auth) {
    return ResponseEntity.ok(agencyService.updateAgency(request, auth.getName()));
  }
}
