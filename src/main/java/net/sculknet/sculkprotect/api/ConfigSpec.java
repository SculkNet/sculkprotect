package net.sculknet.sculkprotect.api;

import java.util.regex.Pattern;

/** A configuration value supplied by an extension. A null default means optional. */
public record ConfigSpec<T>(String key, Class<T> type, T defaultValue) {
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_-]+(\\.[A-Za-z0-9_-]+)*");

    public ConfigSpec {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Configuration keys must be dot-separated names of letters, digits, '_' or '-': " + key);
        }
        if (type != String.class && type != Integer.class && type != Boolean.class) {
            throw new IllegalArgumentException(key + ": the type must be String, Integer, or Boolean");
        }
        if (defaultValue != null && !type.isInstance(defaultValue)) {
            throw new IllegalArgumentException(key + ": the default value does not match the type");
        }
    }

    public static ConfigSpec<String> string(String key, String defaultValue) {
        return new ConfigSpec<>(key, String.class, defaultValue);
    }

    public static ConfigSpec<Integer> integer(String key, Integer defaultValue) {
        return new ConfigSpec<>(key, Integer.class, defaultValue);
    }

    public static ConfigSpec<Boolean> bool(String key, Boolean defaultValue) {
        return new ConfigSpec<>(key, Boolean.class, defaultValue);
    }
}
