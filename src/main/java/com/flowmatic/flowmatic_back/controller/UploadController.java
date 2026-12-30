package com.flowmatic.flowmatic_back.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.flowmatic.flowmatic_back.service.CloudinaryService;

@RestController
@Tag(name = "Uploads")
@RequestMapping("/api/uploads")
public class UploadController {

  private final CloudinaryService cloudinaryService;

  public UploadController(CloudinaryService cloudinaryService) {
    this.cloudinaryService = cloudinaryService;
  }

  @PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @PreAuthorize("isAuthenticated()")
  @Operation(summary = "Upload an image (JPG, PNG or WebP, max 5 MB, 30 per hour per user)")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK"),
      @ApiResponse(responseCode = "400", description = "Unsupported format or image over 5 MB"),
      @ApiResponse(responseCode = "401", description = "Missing or invalid token"),
      @ApiResponse(responseCode = "429", description = "Too many requests"),
      @ApiResponse(responseCode = "413", description = "Multipart request over 10 MB"),
      @ApiResponse(responseCode = "502", description = "Upstream service failed") })
  public ResponseEntity<Map<String, String>> uploadImage(
      @RequestParam("file") MultipartFile file) {
    String url = cloudinaryService.uploadImage(file);
    return ResponseEntity.ok(Map.of("url", url));

  }
}
