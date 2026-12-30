package com.flowmatic.flowmatic_back.dto.response.share;

import java.time.Instant;

/** Metadata of the active link of a quote; never the token. Both dates are null when no link is active. */
public record ShareLinkStatusResponse(boolean active, Instant expiresAt, Instant createdAt) {
}
