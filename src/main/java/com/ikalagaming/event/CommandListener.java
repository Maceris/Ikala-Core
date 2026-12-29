package com.ikalagaming.event;

/** A listener that handles commands. */
class CommandListener extends Registration {
    /**
     * The callback to execute for this listener.
     *
     * @param executor The executor for events.
     */
    private final EventExecutor executor;

    /**
     * Register a command handler.
     *
     * @param listener The listener to be notified of commands.
     * @param executor The executor for commands.
     */
    CommandListener(Listener listener, EventExecutor executor) {
        super(listener);
        this.executor = executor;
    }

    /**
     * Calls the command handler.
     *
     * @param command The command to execute.
     * @throws EventException If an exception occurs during execution.
     */
    public void callHandler(final Command command) throws EventException {
        if (command.isCanceled()) {
            return;
        }
        executor.execute(getListener(), command);
    }
}
