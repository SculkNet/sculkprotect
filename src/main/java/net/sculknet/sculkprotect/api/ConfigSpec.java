package net.sculknet.sculkprotect.api;

/** A configuration value supplied by an extension. A null default means optional. */
public record ConfigSpec(String key, Object defaultValue) {
    public ConfigSpec {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Configuration keys must not be blank");
        }
    }
}
