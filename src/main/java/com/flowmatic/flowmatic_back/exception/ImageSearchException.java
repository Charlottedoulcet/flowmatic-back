package com.flowmatic.flowmatic_back.exception;

public class ImageSearchException extends RuntimeException {
  public ImageSearchException(String message) {
    super(message);
  }

  public ImageSearchException(String message, Throwable cause) {
    super(message, cause);
  }
}
