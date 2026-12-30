package com.flowmatic.flowmatic_back.exception;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  private Map<String, Object> buildError(int status, String error, String message) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", status);
    body.put("error", error);
    body.put("message", message);
    body.put("timestamp", LocalDateTime.now());
    return body;
  }

  @ExceptionHandler(ResourceNotFoundException.class)
  public ResponseEntity<Map<String, Object>> handleNotFound(ResourceNotFoundException ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(buildError(404, "Not Found", ex.getMessage()));
  }

  @ExceptionHandler(UnauthorizedException.class)
  public ResponseEntity<Map<String, Object>> handleUnauthorized(UnauthorizedException ex) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(buildError(403, "Forbidden", ex.getMessage()));
  }

  @ExceptionHandler(BadRequestException.class)
  public ResponseEntity<Map<String, Object>> handleBadRequest(BadRequestException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(400, "Bad Request", ex.getMessage()));
  }

  @ExceptionHandler(DuplicateResourceException.class)
  public ResponseEntity<Map<String, Object>> handleDuplicate(DuplicateResourceException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(buildError(409, "Conflict", ex.getMessage()));
  }

  @ExceptionHandler(InvalidStatusTransitionException.class)
  public ResponseEntity<Map<String, Object>> handleInvalidStatus(InvalidStatusTransitionException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(400, "Bad Request", ex.getMessage()));
  }

  @ExceptionHandler(ExtractionFailedException.class)
  public ResponseEntity<Map<String, Object>> handleExtraction(ExtractionFailedException ex) {
    log.warn("Upstream failure: {} ({})", ex.getMessage(), LogSafe.describe(ex.getCause()));
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(buildError(502, "Extraction Failed", ex.getMessage()));
  }

  @ExceptionHandler(CloudinaryUploadException.class)
  public ResponseEntity<Map<String, Object>> handleCloudinary(CloudinaryUploadException ex) {
    log.warn("Upstream failure: {} ({})", ex.getMessage(), LogSafe.describe(ex.getCause()));
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(buildError(502, "Upload Failed", ex.getMessage()));
  }

  @ExceptionHandler(ImageSearchException.class)
  public ResponseEntity<Map<String, Object>> handleImageSearch(ImageSearchException ex) {
    log.warn("Upstream failure: {} ({})", ex.getMessage(), LogSafe.describe(ex.getCause()));
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(buildError(502, "Image Search Failed", ex.getMessage()));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
    String message = ex.getBindingResult().getFieldErrors().stream()
        .map(err -> publicFieldName(err.getField()) + ": " + err.getDefaultMessage())
        .reduce("", (a, b) -> a.isEmpty() ? b : a + ", " + b);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(400, "Validation Error", message));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<Map<String, Object>> handleUnreadable(HttpMessageNotReadableException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(400, "Bad Request", "Corps de la requête invalide."));
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<Map<String, Object>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(400, "Bad Request", "Paramètre invalide : " + ex.getName()));
  }

  @ExceptionHandler({ MissingServletRequestPartException.class, MissingServletRequestParameterException.class })
  public ResponseEntity<Map<String, Object>> handleMissingPart(Exception ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(400, "Bad Request", "Élément requis manquant dans la requête."));
  }

  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<Map<String, Object>> handleTooLarge(MaxUploadSizeExceededException ex) {
    return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
        .body(buildError(413, "Payload Too Large", "Le fichier est trop volumineux (10 Mo maximum)."));
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<Map<String, Object>> handleAccessDenied(AccessDeniedException ex) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(buildError(403, "Forbidden", "Accès refusé."));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<Map<String, Object>> handleIntegrity(DataIntegrityViolationException ex) {
    Throwable root = ex.getMostSpecificCause();
    String constraint = ex.getCause() instanceof org.hibernate.exception.ConstraintViolationException cve
        ? cve.getConstraintName()
        : null;
    log.warn("Data integrity violation: cause={} constraint={}", root.getClass().getSimpleName(), constraint);
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(buildError(409, "Conflict", "Cette opération entre en conflit avec des données existantes."));
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<Map<String, Object>> handleConstraint(ConstraintViolationException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(400, "Validation Error", "Données invalides."));
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<Map<String, Object>> handleNoResource(NoResourceFoundException ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(buildError(404, "Not Found", "Ressource introuvable."));
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<Map<String, Object>> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex) {
    return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
        .headers(ex.getHeaders())
        .body(buildError(405, "Method Not Allowed", "Méthode HTTP non autorisée."));
  }

  /** Class-level @AssertTrue rules surface as a getter name; show the request field instead. */
  private static String publicFieldName(String field) {
    return switch (field) {
      case "endDateOnOrAfterStartDate" -> "endDate";
      case "paymentConditionPercentagesWithinHundred" -> "paymentConditions";
      case "dayNumbersUnique" -> "days";
      default -> field;
    };
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
    if (ex instanceof ErrorResponse er) {
      // Spring MVC exceptions and ResponseStatusException keep their own status
      HttpStatusCode code = er.getStatusCode();
      String reason = code instanceof HttpStatus hs ? hs.getReasonPhrase() : "Error";
      return ResponseEntity.status(code).headers(er.getHeaders())
          .body(buildError(code.value(), reason, frenchMessage(code.value())));
    }
    log.error("Unexpected error", ex);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(buildError(500, "Internal Server Error", "Une erreur inattendue s'est produite."));
  }

  private static String frenchMessage(int status) {
    return switch (status) {
      case 401 -> "Authentification requise.";
      case 403 -> "Accès refusé.";
      case 404 -> "Ressource introuvable.";
      case 405 -> "Méthode HTTP non autorisée.";
      case 406 -> "Format de réponse non supporté.";
      case 409 -> "Cette opération entre en conflit avec des données existantes.";
      case 413 -> "Le fichier est trop volumineux (10 Mo maximum).";
      case 415 -> "Type de contenu non supporté.";
      case 429 -> "Trop de requêtes. Réessayez plus tard.";
      default -> status >= 500 ? "Une erreur inattendue s'est produite." : "Requête invalide.";
    };
  }
}
