package com.flowmatic.flowmatic_back.dto.response.share;

import java.time.Instant;

/** The raw token is returned only here, once: it cannot be recovered afterwards (only its hash is stored). */
public record ShareLinkCreatedResponse(String token, Instant expiresAt) {
}
