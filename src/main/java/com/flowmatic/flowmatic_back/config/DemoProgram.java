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
 * Long demo texts, read from {@code demo/program.txt}: a "# quote title" line, a
 * "~travel wishes" line, one "summary|description|transport|meals|included" line per day and "@hotel|description" lines.
 */
final class DemoProgram {

  private static final Map<String, List<String[]>> DAYS = new HashMap<>();
  private static final Map<String, String> HOTELS = new HashMap<>();
  private static final Map<String, String> WISHES = new HashMap<>();

  static {
    try {
      String file = new ClassPathResource("demo/program.txt").getContentAsString(StandardCharsets.UTF_8);
      List<String[]> current = null;
      String title = null;
      for (String line : file.lines().filter(l -> !l.isBlank()).toList()) {
        if (line.startsWith("# ")) {
          title = line.substring(2);
          current = DAYS.computeIfAbsent(title, key -> new ArrayList<>());
        } else if (line.startsWith("~")) {
          WISHES.put(title, line.substring(1));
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

  static String wishes(String quoteTitle) {
    return WISHES.get(quoteTitle);
  }

  static String hotel(String name) {
    return HOTELS.get(name);
  }
}
