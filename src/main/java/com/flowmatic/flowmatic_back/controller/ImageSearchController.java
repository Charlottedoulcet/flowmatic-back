package com.flowmatic.flowmatic_back.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.List;

import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.flowmatic.flowmatic_back.dto.response.image.ImageResultResponse;
import com.flowmatic.flowmatic_back.service.ImageSearchService;

@RestController
@Tag(name = "Images")
@RequestMapping("/api/images")
public class ImageSearchController {

  private final ImageSearchService imageSearchService;

  public ImageSearchController(ImageSearchService imageSearchService) {
    this.imageSearchService = imageSearchService;
  }

  @GetMapping("/search")
  @PreAuthorize("hasRole('EMPLOYEE')")
  @Operation(summary = "Search stock images (30 per hour per user, query up to 255 characters)")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK"),
      @ApiResponse(responseCode = "400", description = "Invalid request"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "403", description = "Role not allowed"),
      @ApiResponse(responseCode = "429", description = "Too many requests"),
      @ApiResponse(responseCode = "502", description = "Upstream service failed") })
  public ResponseEntity<List<ImageResultResponse>> search(
      @RequestParam @Size(max = 255, message = "La recherche ne peut pas dépasser 255 caractères") String query) {
    return ResponseEntity.ok(imageSearchService.search(query, 6));
  }

}
