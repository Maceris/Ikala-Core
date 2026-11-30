package com.ikalagaming.util;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * A map from long keys to objects, with open addressing and no boxing, so looking a key up or
 * changing a key that is already there makes nothing. Keys are usually several ints packed into a
 * long, whose own hash collides badly; this mixes every bit first. Removing shifts later entries
 * back, so no deleted markers build up. Null values are not allowed.
 *
 * @param <V> The value type.
 */
public final class LongObjectMap<V> {
    /** The smallest table. */
    private static final int MIN_CAPACITY = 16;

    /** The table grows once it is more than half full. */
    private static final int LOAD_SHIFT = 1;

    /** The first constant of the MurmurHash3 finalizer. */
    private static final long MIX_A = 0xff51afd7ed558ccdL;

    /** The second constant of the MurmurHash3 finalizer. */
    private static final long MIX_B = 0xc4ceb9fe1a85ec53L;

    /** The shift of the MurmurHash3 finalizer. */
    private static final int MIX_SHIFT = 33;

    /** The keys. */
    private long[] keys;

    /** The values, null where a slot is empty. */
    private Object[] values;

    /** How many keys there are. */
    private int size;

    /** Make an empty map. */
    public LongObjectMap() {
        this(MIN_CAPACITY);
    }

    /**
     * Make a map.
     *
     * @param expected About how many keys it will hold.
     */
    public LongObjectMap(int expected) {
        allocate(Integer.highestOneBit(Math.max(MIN_CAPACITY, expected << LOAD_SHIFT) - 1) << 1);
    }

    /**
     * Make room.
     *
     * @param capacity The table size, a power of two.
     */
    private void allocate(int capacity) {
        keys = new long[capacity];
        values = new Object[capacity];
    }

    /**
     * Spread a key's bits, so that keys differing in any bit land in different slots.
     *
     * @param key The key.
     * @return The mixed bits.
     */
    private static int mix(long key) {
        long h = key;
        h ^= h >>> MIX_SHIFT;
        h *= MIX_A;
        h ^= h >>> MIX_SHIFT;
        h *= MIX_B;
        h ^= h >>> MIX_SHIFT;
        return (int) h;
    }

    /**
     * Find a key's slot, or the empty slot where it would go.
     *
     * @param key The key.
     * @return The slot.
     */
    private int slot(long key) {
        final int mask = keys.length - 1;
        int i = mix(key) & mask;
        while (values[i] != null && keys[i] != key) {
            i = (i + 1) & mask;
        }
        return i;
    }

    /**
     * A key's value.
     *
     * @param key The key.
     * @return Its value, or null if it isn't there.
     */
    @SuppressWarnings("unchecked")
    public V get(long key) {
        return (V) values[slot(key)];
    }

    /**
     * Whether a key is there.
     *
     * @param key The key.
     * @return True if it is.
     */
    public boolean containsKey(long key) {
        return values[slot(key)] != null;
    }

    /**
     * Set a key's value, adding the key if it isn't there.
     *
     * @param key The key.
     * @param value Its value, not null.
     * @return The value it replaced, or null if the key was added.
     */
    @SuppressWarnings("unchecked")
    public V put(long key, V value) {
        if (value == null) {
            throw new IllegalArgumentException("Null values aren't allowed");
        }
        int i = slot(key);
        final Object old = values[i];
        if (old != null) {
            values[i] = value;
            return (V) old;
        }
        if ((size + 1) << LOAD_SHIFT > keys.length) {
            grow();
            i = slot(key);
        }
        keys[i] = key;
        values[i] = value;
        ++size;
        return null;
    }

    /**
     * Remove a key.
     *
     * @param key The key.
     * @return The value it had, or null if it wasn't there.
     */
    @SuppressWarnings("unchecked")
    public V remove(long key) {
        final int i = slot(key);
        final Object old = values[i];
        if (old == null) {
            return null;
        }
        removeAt(i);
        return (V) old;
    }

    /**
     * Remove a key only while it has a value.
     *
     * @param key The key.
     * @param value The value it must have, compared by identity.
     * @return True if it was removed.
     */
    public boolean remove(long key, V value) {
        final int i = slot(key);
        if (values[i] == null || values[i] != value) {
            return false;
        }
        removeAt(i);
        return true;
    }

    /**
     * Empty a slot, shifting back later entries of its run that it would hide.
     *
     * @param slot The slot.
     */
    private void removeAt(int slot) {
        final int mask = keys.length - 1;
        int hole = slot;
        int i = (hole + 1) & mask;
        while (values[i] != null) {
            final int home = mix(keys[i]) & mask;
            // Move the entry back if the hole lies between its home and where it is now
            final boolean move =
                    hole <= i ? (home <= hole || home > i) : (home <= hole && home > i);
            if (move) {
                keys[hole] = keys[i];
                values[hole] = values[i];
                hole = i;
            }
            i = (i + 1) & mask;
        }
        values[hole] = null;
        --size;
    }

    /**
     * How many keys there are.
     *
     * @return The count.
     */
    public int size() {
        return size;
    }

    /**
     * Whether there are no keys.
     *
     * @return True if empty.
     */
    public boolean isEmpty() {
        return size == 0;
    }

    /** Remove every key, keeping the room. */
    public void clear() {
        Arrays.fill(values, null);
        size = 0;
    }

    /**
     * Run something on each value, in no set order. The map must not change meanwhile.
     *
     * @param action What to run.
     */
    @SuppressWarnings("unchecked")
    public void forEachValue(Consumer<? super V> action) {
        final Object[] all = values;
        for (int i = 0; i < all.length; ++i) {
            if (all[i] != null) {
                action.accept((V) all[i]);
            }
        }
    }

    /** Double the table. */
    private void grow() {
        final long[] oldKeys = keys;
        final Object[] oldValues = values;
        allocate(oldKeys.length << 1);
        for (int i = 0; i < oldKeys.length; ++i) {
            if (oldValues[i] != null) {
                final int at = slot(oldKeys[i]);
                keys[at] = oldKeys[i];
                values[at] = oldValues[i];
            }
        }
    }
}
