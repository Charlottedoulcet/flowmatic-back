package com.flowmatic.flowmatic_back.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

  /** Injected so that time-dependent rules (link expiry) can be tested with a fixed clock. */
  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }
}
