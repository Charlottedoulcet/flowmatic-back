package com.flowmatic.flowmatic_back.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.List;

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
import com.flowmatic.flowmatic_back.dto.response.quote.ExtractionResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteListResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteResponse;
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
  @Operation(summary = "List the agency quotes")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed") })
  public ResponseEntity<List<QuoteListResponse>> getAllQuotes(Authentication auth) {

    return ResponseEntity.ok(quoteService.getAllByAgency(auth.getName()));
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
