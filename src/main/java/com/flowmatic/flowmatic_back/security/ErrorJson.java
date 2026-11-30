package com.flowmatic.flowmatic_back.security;

import java.io.IOException;
import java.time.LocalDateTime;

import jakarta.servlet.http.HttpServletResponse;

/** Writes the API's standard error body {status,error,message,timestamp} from servlet-level code. */
public final class ErrorJson {

  private ErrorJson() { }

  public static void write(HttpServletResponse response, int status, String error, String message)
      throws IOException {
    response.setStatus(status);
    response.setContentType("application/json;charset=UTF-8");
    response.getWriter().write("{\"status\":" + status + ",\"error\":\"" + error + "\",\"message\":\""
        + message + "\",\"timestamp\":\"" + LocalDateTime.now() + "\"}");
  }
}
