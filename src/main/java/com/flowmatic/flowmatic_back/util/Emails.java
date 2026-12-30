package com.flowmatic.flowmatic_back.util;

import java.util.Locale;

/** Single place that defines how a user email is stored and looked up: trimmed and lowercased. */
public final class Emails {

  private Emails() { }

  public static String normalize(String email) {
    return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
  }
}
