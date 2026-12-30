package com.flowmatic.flowmatic_back.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.flowmatic.flowmatic_back.dto.request.quote.QuoteCreateRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteUpdateRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.StatusUpdateRequest;
import com.flowmatic.flowmatic_back.dto.response.PagedResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.ExtractionResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteStatsResponse;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteListResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteStatusHistoryResponse;
import java.util.List;
import com.flowmatic.flowmatic_back.service.PdfExtractionService;
import com.flowmatic.flowmatic_back.service.QuoteService;

import jakarta.validation.Valid;

@RestController
@Tag(name = "Quotes")
@RequestMapping("/api/quotes")
public class QuoteController {

  private final QuoteService quoteService;
  private final PdfExtractionService pdfExtractionService;

  public QuoteController(QuoteService quoteService, PdfExtractionService pdfExtractionService) {
    this.quoteService = quoteService;
    this.pdfExtractionService = pdfExtractionService;
  }

  @GetMapping
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Search the agency quotes (filters + pagination, newest first)")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK"),
      @ApiResponse(responseCode = "400", description = "Invalid status, scope, page or size"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed") })
  public ResponseEntity<PagedResponse<QuoteListResponse>> getAllQuotes(
      @Parameter(description = "Only quotes with this status") @RequestParam(required = false) QuoteStatus status,
      @Parameter(description = "Case-insensitive text searched in client name, client email, destination and reference number")
      @RequestParam(required = false) String q,
      @Parameter(description = "mine = quotes created by the caller, all = whole agency (default)",
          schema = @Schema(allowableValues = { "mine", "all" }))
      @RequestParam(required = false) String scope,
      @Parameter(description = "0-based page index") @RequestParam(defaultValue = "0") int page,
      @Parameter(description = "Page size, 1 to 50") @RequestParam(defaultValue = "10") int size,
      Authentication auth) {

    return ResponseEntity.ok(quoteService.search(auth.getName(), status, q, scope, page, size));
  }

  @GetMapping("/stats")
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Quote counts per status and PAID revenue per currency (price x participants)")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK"),
      @ApiResponse(responseCode = "400", description = "Invalid scope"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed") })
  public ResponseEntity<QuoteStatsResponse> getStats(
      @Parameter(description = "mine = quotes created by the caller, all = whole agency (default)",
          schema = @Schema(allowableValues = { "mine", "all" }))
      @RequestParam(required = false) String scope,
      Authentication auth) {

    return ResponseEntity.ok(quoteService.getStats(auth.getName(), scope));
  }

  @PatchMapping("/{id}/status")
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Change a quote status")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK"),
      @ApiResponse(responseCode = "400", description = "Invalid request"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed"),
      @ApiResponse(responseCode = "404", description = "Not found") })
  public ResponseEntity<QuoteListResponse> updateStatus(
      @PathVariable Long id,
      @Valid @RequestBody StatusUpdateRequest request,
      Authentication auth) {

    return ResponseEntity.ok(quoteService.updateStatus(id, request.getStatus(), auth.getName()));
  }

  @PostMapping
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Create a quote")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Created"),
      @ApiResponse(responseCode = "400", description = "Invalid request"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed") })
  public ResponseEntity<QuoteResponse> createQuote(
      @Valid @RequestBody QuoteCreateRequest request,
      Authentication auth) {

    QuoteResponse created = quoteService.createQuote(request, auth.getName());

    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Get a quote")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed"),
      @ApiResponse(responseCode = "404", description = "Not found") })
  public ResponseEntity<QuoteResponse> getQuoteById(
      @PathVariable Long id,
      Authentication auth) {

    return ResponseEntity.ok(quoteService.getQuoteById(id, auth.getName()));
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Update a quote")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK"),
      @ApiResponse(responseCode = "400", description = "Invalid request"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed"),
      @ApiResponse(responseCode = "404", description = "Not found") })
  public ResponseEntity<QuoteResponse> updateQuote(
      @PathVariable Long id,
      @Valid @RequestBody QuoteUpdateRequest request,
      Authentication auth) {

    return ResponseEntity.ok(quoteService.updateQuote(id, request, auth.getName()));
  }

  @DeleteMapping("/{id}")
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Delete a quote")
  @ApiResponses({
      @ApiResponse(responseCode = "204", description = "Deleted"),
      @ApiResponse(responseCode = "400", description = "Signed or paid quote cannot be deleted"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed"),
      @ApiResponse(responseCode = "404", description = "Not found") })
  public ResponseEntity<Void> deleteQuote(
      @PathVariable Long id,
      Authentication auth) {

    quoteService.deleteQuote(id, auth.getName());
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/{id}/history")
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Status change history of a quote, oldest first (empty for quotes created before the feature)")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed"),
      @ApiResponse(responseCode = "404", description = "Not found") })
  public ResponseEntity<List<QuoteStatusHistoryResponse>> getHistory(
      @PathVariable Long id,
      Authentication auth) {

    return ResponseEntity.ok(quoteService.getHistory(id, auth.getName()));
  }

  @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Extract quote data from a PDF with Claude (max 10/hour per user)")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK"),
      @ApiResponse(responseCode = "400", description = "Invalid request"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed"),
      @ApiResponse(responseCode = "413", description = "File too large"),
      @ApiResponse(responseCode = "429", description = "Too many requests"),
      @ApiResponse(responseCode = "502", description = "Upstream service failed") })
  public ResponseEntity<ExtractionResponse> extractFromPdf(
      @RequestParam("file") MultipartFile file) {
    ExtractionResponse extracted = pdfExtractionService.extractFromPdf(file);
    return ResponseEntity.ok(extracted);
  }
}
