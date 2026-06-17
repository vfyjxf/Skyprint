package dev.vfyjxf.skyprint.core.id;

import java.util.Objects;
import java.util.regex.Pattern;

public record ResourceKey(String namespace, String path) {
    private static final Pattern namespacePattern = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern pathPattern = Pattern.compile("[a-z0-9_./-]+");

    public ResourceKey {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(path, "path");
        if (!namespacePattern.matcher(namespace).matches()) {
            throw new IllegalArgumentException("Invalid namespace: " + namespace);
        }
        if (!pathPattern.matcher(path).matches()) {
            throw new IllegalArgumentException("Invalid path: " + path);
        }
    }

    public static ResourceKey parse(String value) {
        Objects.requireNonNull(value, "value");
        int separator = value.indexOf(':');
        if (separator <= 0 || separator == value.length() - 1) {
            throw new IllegalArgumentException("Resource key must be namespace:path: " + value);
        }
        return new ResourceKey(value.substring(0, separator), value.substring(separator + 1));
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }
}
