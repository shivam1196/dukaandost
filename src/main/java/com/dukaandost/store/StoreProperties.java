package com.dukaandost.store;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Store settings from application.properties (prefix {@code dukaandost.store}).
 * Validated at startup: the app refuses to start if the store name is missing.
 *
 * @param name store name shown to customers, e.g. "Desi Threads"
 * @param tone how the assistant should sound, e.g. "friendly"
 */
@Validated
@ConfigurationProperties(prefix = "dukaandost.store")
public record StoreProperties(
        @NotBlank String name,
        @NotBlank String tone) {
}
