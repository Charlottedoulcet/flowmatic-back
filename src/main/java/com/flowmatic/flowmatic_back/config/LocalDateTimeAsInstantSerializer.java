package com.flowmatic.flowmatic_back.config;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.springframework.boot.jackson.JsonComponent;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

/**
 * Timestamps are stored as {@link LocalDateTime} in the server's zone (UTC in the container). Sent without a zone,
 * the browser reads them as its own local time, so send them as instants ("...Z"). LocalDate is not concerned.
 */
@JsonComponent
public class LocalDateTimeAsInstantSerializer extends JsonSerializer<LocalDateTime> {

  @Override
  public void serialize(LocalDateTime value, JsonGenerator out, SerializerProvider serializers) throws IOException {
    out.writeString(value.atZone(ZoneId.systemDefault()).toInstant().toString());
  }
}
