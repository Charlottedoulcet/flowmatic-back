package com.flowmatic.flowmatic_back.config;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.springframework.boot.jackson.JsonComponent;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

/**
 * Timestamps are stored as UTC {@link LocalDateTime} (see FlowmaticBackApplication). Sent without a zone, the browser
 * reads them as its own local time, so send them as instants ("...Z"). LocalDate is not concerned.
 */
@JsonComponent
public class LocalDateTimeAsInstantSerializer extends JsonSerializer<LocalDateTime> {

  @Override
  public void serialize(LocalDateTime value, JsonGenerator out, SerializerProvider serializers) throws IOException {
    out.writeString(value.toInstant(ZoneOffset.UTC).toString());
  }
}
