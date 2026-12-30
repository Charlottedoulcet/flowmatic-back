package com.flowmatic.flowmatic_back.exception;

public class ExtractionFailedException extends RuntimeException {
  public ExtractionFailedException(String message) {
    super(message);
  }

  public ExtractionFailedException(String message, Throwable cause) {
    super(message, cause);
  }
}
