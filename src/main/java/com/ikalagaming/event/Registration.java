package com.ikalagaming.event;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** A listener as it was registered, and whether it still is. */
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
abstract class Registration {
    /**
     * The class that contains event handlers.
     *
     * @return The listener to be called.
     */
    @Getter private final Listener listener;

    /**
     * Whether the listener was unregistered, so it is not called even by an event that was already
     * being dispatched.
     *
     * @return True once it is unregistered.
     */
    @Getter private volatile boolean removed;

    /** Note that the listener was unregistered. */
    void remove() {
        removed = true;
    }
}
