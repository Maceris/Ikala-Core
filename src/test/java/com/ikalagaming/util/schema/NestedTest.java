package com.ikalagaming.util.schema;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

/** Tests for taking apart nested values. */
class NestedTest {
    /** Objects give their fields, and anything else none. */
    @Test
    void testFields() {
        assertEquals(Map.of("a", 1), Nested.fields(Map.of("a", 1)));
        assertEquals(Map.of(), Nested.fields(null));
        assertEquals(Map.of(), Nested.fields("text"));
        assertEquals(Map.of("a", "b"), Nested.textFields(Map.of("a", "b")));
        assertEquals(Map.of(), Nested.textFields(null));
    }

    /** One value counts as a list of one. */
    @Test
    void testOneOrMore() {
        assertEquals(List.of(1, 2), Nested.oneOrMore(List.of(1, 2)));
        assertEquals(List.of(1), Nested.oneOrMore(1));
        assertEquals(List.of(), Nested.oneOrMore(null));
        assertEquals(List.of("1", "b"), Nested.oneOrMoreTexts(List.of(1, "b")));
        assertEquals(List.of("a"), Nested.oneOrMoreTexts("a"));
    }
}
