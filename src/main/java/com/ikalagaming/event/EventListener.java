package com.ikalagaming.event;

import lombok.Getter;

/** A listener that handles events. Based off lahwran's fevents. */
class EventListener extends Registration {
    /**
     * The callback to execute for this listener.
     *
     * @param executor The executor for events.
     */
    private final EventExecutor executor;

    /**
     * The order that this listener will be called relative to others.
     *
     * @param order The order relative to other listeners.
     * @return The order of this listener.
     * @see Order
     */
    @Getter private final Order order;

    /**
     * Register a listener.
     *
     * @param listener The listener to be notified of events.
     * @param executor The executor for events.
     * @param order The order relative to other listeners.
     */
    EventListener(Listener listener, EventExecutor executor, Order order) {
        super(listener);
        this.executor = executor;
        this.order = order;
    }

    /**
     * Calls the event executor.
     *
     * @param event The event to execute
     * @throws EventException If an exception occurs during execution
     */
    public void callEvent(final Event event) throws EventException {
        executor.execute(getListener(), event);
    }
}
