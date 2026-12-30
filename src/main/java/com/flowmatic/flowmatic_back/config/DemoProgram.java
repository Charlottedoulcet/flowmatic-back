package com.flowmatic.flowmatic_back.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;

/**
 * Long demo texts, read from {@code demo/program.txt}: a "# quote title" line, then one
 * "summary|description|transport|meals|included" line per day and "@hotel|description" lines.
 */
final class DemoProgram {

  private static final Map<String, List<String[]>> DAYS = new HashMap<>();
  private static final Map<String, String> HOTELS = new HashMap<>();

  static {
    try {
      String file = new ClassPathResource("demo/program.txt").getContentAsString(StandardCharsets.UTF_8);
      List<String[]> current = null;
      for (String line : file.lines().filter(l -> !l.isBlank()).toList()) {
        if (line.startsWith("# ")) {
          current = DAYS.computeIfAbsent(line.substring(2), title -> new ArrayList<>());
        } else if (line.startsWith("@")) {
          String[] hotel = line.substring(1).split("\\|");
          HOTELS.put(hotel[0], hotel[1]);
        } else {
          current.add(line.split("\\|"));
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private DemoProgram() {
  }

  static String[] day(String quoteTitle, int index) {
    return DAYS.get(quoteTitle).get(index);
  }

  static String hotel(String name) {
    return HOTELS.get(name);
  }
}
