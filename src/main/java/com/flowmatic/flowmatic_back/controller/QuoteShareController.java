package com.flowmatic.flowmatic_back.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.flowmatic.flowmatic_back.dto.request.share.ShareLinkCreateRequest;
import com.flowmatic.flowmatic_back.dto.response.share.ShareLinkCreatedResponse;
import com.flowmatic.flowmatic_back.dto.response.share.ShareLinkStatusResponse;
import com.flowmatic.flowmatic_back.service.QuoteShareService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Tag(name = "Quote share links")
@RequestMapping("/api/quotes/{id}/share-link")
public class QuoteShareController {

  private final QuoteShareService shareService;

  public QuoteShareController(QuoteShareService shareService) {
    this.shareService = shareService;
  }

  @PostMapping
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Create (or regenerate) the public share link of a quote",
      description = "Revokes the previous link. The token is returned only in this response (only its hash is stored). "
          + "expiresInDays is optional: 1 to 365, default 30. The public page is served by the front at /p/{token}.")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Created: token and expiry"),
      @ApiResponse(responseCode = "400", description = "expiresInDays outside 1..365, or quote pending or cancelled"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed"),
      @ApiResponse(responseCode = "404", description = "Not found") })
  public ResponseEntity<ShareLinkCreatedResponse> create(
      @PathVariable Long id,
      @Valid @RequestBody(required = false) ShareLinkCreateRequest request,
      Authentication auth) {

    Integer days = request == null ? null : request.getExpiresInDays();
    return ResponseEntity.status(HttpStatus.CREATED).body(shareService.create(id, days, auth.getName()));
  }

  @GetMapping
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Metadata of the active share link of a quote (never the token)")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK (active=false when there is no active link)"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed"),
      @ApiResponse(responseCode = "404", description = "Not found") })
  public ResponseEntity<ShareLinkStatusResponse> status(@PathVariable Long id, Authentication auth) {
    return ResponseEntity.ok(shareService.getStatus(id, auth.getName()));
  }

  @DeleteMapping
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Revoke the share link of a quote (idempotent)")
  @ApiResponses({
      @ApiResponse(responseCode = "204", description = "Revoked, or there was no active link"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed"),
      @ApiResponse(responseCode = "404", description = "Not found") })
  public ResponseEntity<Void> revoke(@PathVariable Long id, Authentication auth) {
    shareService.revoke(id, auth.getName());
    return ResponseEntity.noContent().build();
  }
}
