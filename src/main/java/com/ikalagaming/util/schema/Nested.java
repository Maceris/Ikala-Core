package com.ikalagaming.util.schema;

import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * Takes apart values that hold other values, as {@link Schema.Values#get(String)} returns them. The
 * schema has already checked what they hold, so one that isn't there, or isn't what was asked for,
 * counts as empty.
 */
public final class Nested {
    /**
     * What an object holds.
     *
     * @param value The value, or null.
     * @return Its fields, or none if it isn't an object.
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> fields(@Nullable Object value) {
        return value instanceof Map<?, ?> ? (Map<String, Object>) value : Map.of();
    }

    /**
     * What an object of texts holds.
     *
     * @param value The value, or null.
     * @return A copy of the texts by name, or none if it isn't an object.
     */
    @SuppressWarnings("unchecked")
    public static Map<String, String> textFields(@Nullable Object value) {
        return value instanceof Map<?, ?> ? Map.copyOf((Map<String, String>) value) : Map.of();
    }

    /**
     * What a field holds that takes either one thing or a list of them.
     *
     * @param value The value, or null.
     * @return The list, one with only the value, or an empty one for null.
     */
    public static List<?> oneOrMore(@Nullable Object value) {
        if (value instanceof List<?> several) {
            return several;
        }
        return value == null ? List.of() : List.of(value);
    }

    /**
     * What a field holds that takes either one text or a list of them.
     *
     * @param value The value, or null.
     * @return The texts, none for null.
     */
    public static List<String> oneOrMoreTexts(@Nullable Object value) {
        return oneOrMore(value).stream().map(String::valueOf).toList();
    }

    /** Private constructor so that this class is not instantiated. */
    private Nested() {
        throw new UnsupportedOperationException("This utility class should not be instantiated");
    }
}
