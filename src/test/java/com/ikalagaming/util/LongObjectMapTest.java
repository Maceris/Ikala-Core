package com.ikalagaming.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** The long to object map, checked against a HashMap. */
class LongObjectMapTest {
    /** Random puts and removes agree with a HashMap throughout. */
    @Test
    void matchesHashMap() {
        final LongObjectMap<String> map = new LongObjectMap<>();
        final Map<Long, String> expected = new HashMap<>();
        final Random random = new Random(7);
        for (int step = 0; step < 200_000; ++step) {
            // A small key range, so removes hit and runs collide
            final long key = (long) random.nextInt(4000) << 32 | random.nextInt(8);
            if (random.nextInt(3) == 0) {
                assertEquals(expected.remove(key), map.remove(key));
            } else {
                final String value = "v" + step;
                assertEquals(expected.put(key, value), map.put(key, value));
            }
            assertEquals(expected.size(), map.size());
        }
        for (Map.Entry<Long, String> entry : expected.entrySet()) {
            assertEquals(entry.getValue(), map.get(entry.getKey()));
        }
        final int[] counted = {0};
        map.forEachValue(value -> ++counted[0]);
        assertEquals(expected.size(), counted[0]);
    }

    /** Removing by value only removes the value given. */
    @Test
    void removesOnlyMatchingValue() {
        final LongObjectMap<String> map = new LongObjectMap<>();
        final String first = "first";
        map.put(5, first);
        assertFalse(map.remove(5, "other"));
        assertSame(first, map.get(5));
        assertTrue(map.remove(5, first));
        assertNull(map.get(5));
        assertTrue(map.isEmpty());
    }

    /** Null values are refused, since null means missing. */
    @Test
    void refusesNull() {
        final LongObjectMap<String> map = new LongObjectMap<>();
        assertThrows(IllegalArgumentException.class, () -> map.put(1, null));
    }

    /** Clearing keeps working afterwards. */
    @Test
    void clears() {
        final LongObjectMap<Integer> map = new LongObjectMap<>(4);
        for (int i = 0; i < 100; ++i) {
            map.put(i, i);
        }
        map.clear();
        assertEquals(0, map.size());
        assertNull(map.get(3));
        map.put(3, 3);
        assertEquals(3, map.get(3));
    }
}
