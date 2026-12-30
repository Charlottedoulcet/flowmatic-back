package com.flowmatic.flowmatic_back.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.flowmatic.flowmatic_back.dto.response.share.PublicQuoteResponse;
import com.flowmatic.flowmatic_back.service.QuoteShareService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@Tag(name = "Public quote")
@RequestMapping("/api/public/quotes")
public class PublicQuoteController {

  private final QuoteShareService shareService;

  public PublicQuoteController(QuoteShareService shareService) {
    this.shareService = shareService;
  }

  @GetMapping("/{token}")
  @SecurityRequirements
  @Operation(summary = "Read-only client view of a shared quote (public, no Authorization header)",
      description = "Returns only what the client preview shows. Unknown, malformed, expired and revoked tokens, and "
          + "cancelled quotes, all return the same 404. Limited to 60 requests per minute per IP. "
          + "Never cached (Cache-Control: no-store) and sent with Referrer-Policy: no-referrer.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK"),
      @ApiResponse(responseCode = "404", description = "Invalid, expired or revoked link"),
      @ApiResponse(responseCode = "429", description = "Too many requests (see Retry-After)") })
  public ResponseEntity<PublicQuoteResponse> get(@PathVariable String token) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(shareService.getPublicQuote(token));
  }
}
