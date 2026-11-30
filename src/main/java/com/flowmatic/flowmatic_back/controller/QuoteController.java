package com.flowmatic.flowmatic_back.controller;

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
  public ResponseEntity<List<QuoteListResponse>> getAllQuotes(Authentication auth) {

    return ResponseEntity.ok(quoteService.getAllByAgency(auth.getName()));
  }

  @PatchMapping("/{id}/status")
  @PreAuthorize("hasRole('EMPLOYEE')")
  public ResponseEntity<QuoteListResponse> updateStatus(
      @PathVariable Long id,
      @Valid @RequestBody StatusUpdateRequest request,
      Authentication auth) {

    return ResponseEntity.ok(quoteService.updateStatus(id, request.getStatus(), auth.getName()));
  }

  @PostMapping
  @PreAuthorize("hasRole('EMPLOYEE')")
  public ResponseEntity<QuoteResponse> createQuote(
      @Valid @RequestBody QuoteCreateRequest request,
      Authentication auth) {

    QuoteResponse created = quoteService.createQuote(request, auth.getName());

    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasRole('EMPLOYEE')")
  public ResponseEntity<QuoteResponse> getQuoteById(
      @PathVariable Long id,
      Authentication auth) {

    return ResponseEntity.ok(quoteService.getQuoteById(id, auth.getName()));
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasRole('EMPLOYEE')")
  public ResponseEntity<QuoteResponse> updateQuote(
      @PathVariable Long id,
      @Valid @RequestBody QuoteUpdateRequest request,
      Authentication auth) {

    return ResponseEntity.ok(quoteService.updateQuote(id, request, auth.getName()));
  }

  @DeleteMapping("/{id}")
  @PreAuthorize("hasRole('EMPLOYEE')")
  public ResponseEntity<Void> deleteQuote(
      @PathVariable Long id,
      Authentication auth) {

    quoteService.deleteQuote(id, auth.getName());
    return ResponseEntity.noContent().build();
  }

  @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @PreAuthorize("hasRole('EMPLOYEE')")
  public ResponseEntity<ExtractionResponse> extractFromPdf(
      @RequestParam("file") MultipartFile file) {
    ExtractionResponse extracted = pdfExtractionService.extractFromPdf(file);
    return ResponseEntity.ok(extracted);
  }
}
