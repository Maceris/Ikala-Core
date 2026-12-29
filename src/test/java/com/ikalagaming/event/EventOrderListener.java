package com.ikalagaming.event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Listens for an event at every order, and notes the orders it is called in.
 *
 * @author Ches Burks
 */
public class EventOrderListener implements Listener {

    /**
     * Does not do much.
     *
     * @author Ches Burks
     */
    public static class SimpleEvent extends Event {}

    /** The order of each handler called so far. */
    private final List<Order> called = Collections.synchronizedList(new ArrayList<>());

    /**
     * The order of each handler called so far.
     *
     * @return A copy, the first called first.
     */
    public List<Order> getCalled() {
        return List.copyOf(called);
    }

    @EventHandler(order = Order.DEFAULT)
    private void defaultOrder(SimpleEvent event) {
        called.add(Order.DEFAULT);
    }

    @EventHandler
    private void unspecifiedOrder(SimpleEvent event) {
        called.add(Order.DEFAULT);
    }

    @EventHandler(order = Order.EARLIEST)
    private void earliest(SimpleEvent event) {
        called.add(Order.EARLIEST);
    }

    @EventHandler(order = Order.EARLY)
    private void early(SimpleEvent event) {
        called.add(Order.EARLY);
    }

    @EventHandler(order = Order.LATE)
    private void late(SimpleEvent event) {
        called.add(Order.LATE);
    }

    @EventHandler(order = Order.LATEST)
    private void latest(SimpleEvent event) {
        called.add(Order.LATEST);
    }

    @EventHandler(order = Order.MONITOR)
    private void monitor(SimpleEvent event) {
        called.add(Order.MONITOR);
    }
}
