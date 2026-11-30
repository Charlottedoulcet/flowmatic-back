package com.flowmatic.flowmatic_back.exception;

import org.springframework.web.client.RestClientResponseException;

/** Describes an exception for logs without its message, body or stack (they can carry PII or provider text). */
public final class LogSafe {

  private LogSafe() {
  }

  public static String describe(Throwable t) {
    if (t == null) {
      return "none";
    }
    if (t instanceof RestClientResponseException r) {
      return t.getClass().getSimpleName() + " status=" + r.getStatusCode().value();
    }
    return t.getClass().getSimpleName();
  }
}
