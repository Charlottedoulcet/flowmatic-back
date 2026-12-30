package com.flowmatic.flowmatic_back.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UriUtils;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Reads or generates X-Request-Id, exposes it in the MDC (key "requestId", printed by logging.pattern.level) and
 * in the response header, and logs one INFO line per request. Runs before Spring Security so 401/403/429 are logged too.
 * Logs only method, path (no query string; share tokens redacted), status and duration: never bodies, headers, tokens or emails.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

  static final String HEADER = "X-Request-Id";
  static final String MDC_KEY = "requestId";
  // An incoming id ends up in logs: accept only a short, harmless charset so it cannot forge log lines.
  private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");
  private static final String SHARE_PREFIX = "/api/public/quotes/";
  private static final Logger log = LoggerFactory.getLogger(RequestIdFilter.class);

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String incoming = request.getHeader(HEADER);
    String id = incoming != null && SAFE_ID.matcher(incoming).matches() ? incoming : UUID.randomUUID().toString();
    MDC.put(MDC_KEY, id);
    response.setHeader(HEADER, id);
    long start = System.nanoTime();
    try {
      chain.doFilter(request, response);
    } finally {
      // Routes are relative to the servlet context path (server.servlet.context-path), so match without it.
      String context = request.getContextPath();
      String route = request.getRequestURI().substring(context.length());
      // ponytail: probes hit every few seconds, skipped to keep logs readable; remove the check to log them
      if (!route.startsWith("/actuator/health")) {
        // The share token is a bearer secret: it must never reach the logs.
        log.info("{} {} -> {} in {} ms", request.getMethod(), context + redact(route), response.getStatus(),
            (System.nanoTime() - start) / 1_000_000);
      }
      MDC.remove(MDC_KEY);
    }
  }

  // Compares a normalized path (decoded, no ";params", single slashes), so a disguised share URL is redacted too.
  private static String redact(String path) {
    String normalized;
    try {
      normalized = UriUtils.decode(path.replaceAll(";[^/]*", ""), StandardCharsets.UTF_8).replaceAll("/{2,}", "/");
    } catch (IllegalArgumentException e) {
      return "{unreadable path}"; // broken %-escape: cannot tell what it hides
    }
    return normalized.startsWith(SHARE_PREFIX) ? SHARE_PREFIX + "{redacted}" : path;
  }
}
