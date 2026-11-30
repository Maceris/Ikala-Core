package com.ikalagaming.util;

import java.util.Arrays;

/**
 * A map from long keys to int values, with open addressing and no boxing. Keys here are usually two
 * ints packed into a long, whose own hash (the two halves XORed) collides badly; this mixes every
 * bit first.
 *
 * <p>Values must not be negative: {@link #get} and {@link #putIfAbsent} return {@link #MISSING} for
 * a key that isn't there, which a stored -1 couldn't be told apart from. Use {@link #containsKey}
 * to ask about a key without that rule.
 */
public final class LongIntMap {

    /** What {@link #get} and {@link #putIfAbsent} return for a key that isn't there. */
    public static final int MISSING = -1;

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

    /** The values. */
    private int[] values;

    /** Whether each slot is in use. */
    private boolean[] used;

    /** How many keys there are. */
    private int size;

    /**
     * The table size in use less one. The arrays may be longer after {@link #reset}; slots past the
     * mask are left as they were and never read.
     */
    private int mask;

    /**
     * Make a map.
     *
     * @param expected About how many keys it will hold.
     */
    public LongIntMap(int expected) {
        allocate(capacityFor(expected));
    }

    /**
     * The table size for about so many keys.
     *
     * @param expected About how many keys.
     * @return A power of two.
     */
    private static int capacityFor(int expected) {
        return Integer.highestOneBit(Math.max(MIN_CAPACITY, expected << LOAD_SHIFT) - 1) << 1;
    }

    /**
     * Take every key out and size the table for about so many keys, keeping the arrays when they
     * are long enough, so a map kept for reuse costs only the part it uses.
     *
     * @param expected About how many keys it will hold.
     * @return This map.
     */
    public LongIntMap reset(int expected) {
        final int capacity = capacityFor(expected);
        if (capacity > keys.length) {
            allocate(capacity);
        } else {
            Arrays.fill(used, 0, capacity, false);
            mask = capacity - 1;
        }
        size = 0;
        return this;
    }

    /**
     * Make room.
     *
     * @param capacity The table size, a power of two.
     */
    private void allocate(int capacity) {
        keys = new long[capacity];
        values = new int[capacity];
        used = new boolean[capacity];
        mask = capacity - 1;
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
        int i = mix(key) & mask;
        while (used[i] && keys[i] != key) {
            i = (i + 1) & mask;
        }
        return i;
    }

    /**
     * A key's value.
     *
     * @param key The key.
     * @return Its value, or {@link #MISSING}.
     */
    public int get(long key) {
        final int i = slot(key);
        return used[i] ? values[i] : MISSING;
    }

    /**
     * Whether a key is there.
     *
     * @param key The key.
     * @return True if it is.
     */
    public boolean containsKey(long key) {
        return used[slot(key)];
    }

    /**
     * Add a key unless it is already there.
     *
     * @param key The key.
     * @param value Its value, if added.
     * @return The value already there, or {@link #MISSING} if the key was added.
     */
    public int putIfAbsent(long key, int value) {
        int i = slot(key);
        if (used[i]) {
            return values[i];
        }
        if ((size + 1) << LOAD_SHIFT > mask + 1) {
            grow();
            i = slot(key);
        }
        used[i] = true;
        keys[i] = key;
        values[i] = value;
        ++size;
        return MISSING;
    }

    /**
     * Set a key's value, adding the key if it isn't there.
     *
     * @param key The key.
     * @param value Its value.
     */
    public void put(long key, int value) {
        int i = slot(key);
        if (!used[i]) {
            if ((size + 1) << LOAD_SHIFT > mask + 1) {
                grow();
                i = slot(key);
            }
            used[i] = true;
            keys[i] = key;
            ++size;
        }
        values[i] = value;
    }

    /**
     * Take a key out. The keys after it in its run move back, so lookups never need markers for
     * removed keys.
     *
     * @param key The key.
     * @return Its value, or {@link #MISSING} if it wasn't there.
     */
    public int remove(long key) {
        int hole = slot(key);
        if (!used[hole]) {
            return MISSING;
        }
        final int removed = values[hole];
        used[hole] = false;
        --size;
        int next = (hole + 1) & mask;
        while (used[next]) {
            final int home = mix(keys[next]) & mask;
            // The key at next can fill the hole unless its home lies after the hole, up to next
            final boolean homeAfterHole =
                    hole <= next ? hole < home && home <= next : hole < home || home <= next;
            if (!homeAfterHole) {
                keys[hole] = keys[next];
                values[hole] = values[next];
                used[hole] = true;
                used[next] = false;
                hole = next;
            }
            next = (next + 1) & mask;
        }
        return removed;
    }

    /** Double the table. */
    private void grow() {
        final long[] oldKeys = keys;
        final int[] oldValues = values;
        final boolean[] oldUsed = used;
        final int oldCapacity = mask + 1;
        allocate(oldCapacity << 1);
        for (int i = 0; i < oldCapacity; ++i) {
            if (oldUsed[i]) {
                final int j = slot(oldKeys[i]);
                used[j] = true;
                keys[j] = oldKeys[i];
                values[j] = oldValues[i];
            }
        }
    }

    /** Take every key out, keeping the room, so the map can be filled again without allocating. */
    public void clear() {
        Arrays.fill(used, 0, mask + 1, false);
        size = 0;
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
     * Pack two ints into a key.
     *
     * @param a The high int.
     * @param b The low int.
     * @return The key.
     */
    public static long pair(int a, int b) {
        return ((long) a << Integer.SIZE) | Integer.toUnsignedLong(b);
    }
}
