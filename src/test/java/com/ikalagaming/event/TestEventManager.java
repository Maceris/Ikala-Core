package com.ikalagaming.event;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tests for the {@link EventManager} class.
 *
 * @author Ches Burks
 */
public class TestEventManager {
    /**
     * An event used for testing.
     *
     * @author Ches Burks
     */
    public static class TestEvent extends Event {}

    /** Tear down after the tests, destroying the event manager. */
    @AfterAll
    public static void afterClass() {
        // First, since it makes a new instance if there is none
        EventAssert.stopListeningForEverything();
        EventManager.destroyInstance();
    }

    /** Set up before the tests, creating the event manager. */
    @BeforeAll
    public static void beforeClass() {
        EventManager.getInstance();
    }

    /** Test that events get sent to event listeners. */
    @Test
    public void testEventFiring() {
        EventAssert.listenFor(TestEvent.class);
        TestEvent e = new TestEvent();
        EventManager.getInstance().fireEvent(e);
        Assertions.assertTrue(EventAssert.wasFired(TestEvent.class, 1000), "Class was not fired");
    }

    /** Tests the order that event listeners get called in, and that all get called. */
    @Test
    public void testEventOrder() {
        EventManager manager = EventManager.getInstance();
        EventOrderListener listener = new EventOrderListener();

        manager.registerEventListeners(listener);

        EventAssert.listenFor(EventOrderListener.SimpleEvent.class);

        new EventOrderListener.SimpleEvent().fire();

        Awaitility.await()
                .atMost(1000, TimeUnit.MILLISECONDS)
                .until(
                        () ->
                                EventAssert.wasFired(EventOrderListener.SimpleEvent.class)
                                        && listener.getCalled().contains(Order.MONITOR));
        EventAssert.stopListeningForEverything();
        Assertions.assertEquals(
                List.of(
                        Order.EARLIEST,
                        Order.EARLY,
                        // The handler that says so, and the one that names no order
                        Order.DEFAULT,
                        Order.DEFAULT,
                        Order.LATE,
                        Order.LATEST,
                        Order.MONITOR),
                listener.getCalled());
    }

    /**
     * Register a normal event listener, see if it handles events, then unregister and make sure it
     * stops getting events.
     */
    @Test
    public void testNormalListenerFlow() {
        EventManager manager = EventManager.getInstance();
        CustomEventListener listener = new CustomEventListener();

        final String message = "Test123 message.";

        manager.registerEventListeners(listener);
        CustomEvent event = new CustomEvent(message);
        manager.fireEvent(event);

        Awaitility.await().atMost(1000, TimeUnit.MILLISECONDS).until(listener::isEventReceived);

        Assertions.assertTrue(listener.isEventReceived());
        Assertions.assertEquals(message, listener.getRecordedData());

        listener.clear();

        manager.unregisterEventListeners(listener);

        EventAssert.listenFor(CustomEvent.class);

        manager.fireEvent(event);

        Awaitility.await()
                .atMost(1000, TimeUnit.MILLISECONDS)
                .until(() -> EventAssert.wasFired(CustomEvent.class));

        Assertions.assertFalse(listener.isEventReceived());
        EventAssert.stopListeningForEverything();
    }

    /** A listener whose handler runs until it is let go. */
    public static class SlowListener implements Listener {
        /** Reached when the handler starts. */
        private final CountDownLatch started = new CountDownLatch(1);

        /** Lets the handler finish. */
        private final CountDownLatch release = new CountDownLatch(1);

        /** Whether the handler finished. */
        private volatile boolean finished;

        /**
         * Handle the event, slowly.
         *
         * @param event The event.
         * @throws InterruptedException If interrupted.
         */
        @EventHandler
        public void onEvent(TestEvent event) throws InterruptedException {
            started.countDown();
            release.await();
            finished = true;
        }
    }

    /** A listener called after the slow one, which counts its events. */
    public static class LateListener implements Listener {
        /** How many events it got. */
        private final AtomicInteger calls = new AtomicInteger();

        /**
         * Count the event.
         *
         * @param event The event.
         */
        @EventHandler(order = Order.LATE)
        public void onEvent(TestEvent event) {
            calls.incrementAndGet();
        }
    }

    /**
     * Unregistering a listener waits for its running handler, so a plugin's classes aren't closed
     * under it, and an event on its way no longer reaches a listener unregistered since.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testUnregisteringWhileHandling() throws InterruptedException {
        final EventManager manager = new EventManager();
        final SlowListener slow = new SlowListener();
        final LateListener late = new LateListener();
        try {
            manager.registerEventListeners(slow);
            manager.registerEventListeners(late);
            manager.fireEvent(new TestEvent());
            Assertions.assertTrue(slow.started.await(5, TimeUnit.SECONDS));

            manager.unregisterEventListeners(late);
            final CompletableFuture<Boolean> unregistered =
                    CompletableFuture.supplyAsync(
                            () -> {
                                manager.unregisterEventListeners(slow);
                                return slow.finished;
                            });
            Assertions.assertThrows(
                    TimeoutException.class, () -> unregistered.get(100, TimeUnit.MILLISECONDS));
            slow.release.countDown();
            Assertions.assertTrue(unregistered.get(5, TimeUnit.SECONDS));
        } catch (ExecutionException | TimeoutException e) {
            Assertions.fail(e);
        } finally {
            // However it went, or shutting down waits for the handler
            slow.release.countDown();
            manager.shutdown();
        }
        Assertions.assertEquals(0, late.calls.get());
    }

    /** A listener that unregisters itself. */
    public static class LeavingListener implements Listener {
        /** The manager to leave. */
        private final EventManager manager;

        /** Whether it could leave without waiting, once it has left. */
        private final CompletableFuture<Boolean> left = new CompletableFuture<>();

        /**
         * Make a listener.
         *
         * @param manager The manager to leave.
         */
        LeavingListener(EventManager manager) {
            this.manager = manager;
        }

        /**
         * Unregister while handling.
         *
         * @param event The event.
         */
        @EventHandler
        public void onEvent(TestEvent event) {
            manager.unregisterEventListeners(this);
            // With no time to wait, this is false if the thread would have waited for itself
            left.complete(((EventDispatcher) Thread.currentThread()).awaitHandler(this, 0));
        }
    }

    /**
     * A handler that unregisters its own listener doesn't wait for itself.
     *
     * @throws Exception If it never finishes.
     */
    @Test
    void testUnregisteringFromItsOwnHandler() throws Exception {
        final EventManager manager = new EventManager();
        try {
            final LeavingListener listener = new LeavingListener(manager);
            manager.registerEventListeners(listener);
            manager.fireEvent(new TestEvent());
            Assertions.assertTrue(listener.left.get(30, TimeUnit.SECONDS));
        } finally {
            manager.shutdown();
        }
    }
}
