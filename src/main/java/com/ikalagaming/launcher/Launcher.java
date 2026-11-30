package com.ikalagaming.launcher;

import com.ikalagaming.event.EventHandler;
import com.ikalagaming.event.EventManager;
import com.ikalagaming.event.Listener;
import com.ikalagaming.event.Order;
import com.ikalagaming.launcher.events.Shutdown;
import com.ikalagaming.localization.Localization;
import com.ikalagaming.plugins.PluginManager;
import com.ikalagaming.plugins.events.AllPluginsEnabled;
import com.ikalagaming.plugins.events.PluginCommandSent;
import com.ikalagaming.scripting.ScriptManager;
import com.ikalagaming.util.SafeResourceLoader;

import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.IntSupplier;
import javax.imageio.spi.IIORegistry;

/**
 * Contains functionality for controlling the lifecycle of the framework, and the main method for
 * running from command line.
 *
 * @author Ches Burks
 */
@Slf4j
public class Launcher {

    /**
     * Handles shutting down.
     *
     * @author Ches Burks
     */
    private static class LauncherListener implements Listener {
        /**
         * Handle the shutdown event by flipping the shutdown flag. At this point any event handling
         * behavior is undefined, as anything that cares about a shutdown should have been sent the
         * event by now.
         *
         * @param event The event.
         */
        @EventHandler(order = Order.MONITOR)
        public void onShutdown(Shutdown event) {
            log.info(SafeResourceLoader.getString("SHUTTING_DOWN", Launcher.bundle));
            Launcher.shouldShutdown.set(true);
        }
    }

    private static ResourceBundle bundle;

    private static final List<LoopStage> mainThreadStages = new ArrayList<>();

    /** Guards {@link #mainThreadStages}. Stages may add or remove stages while they run. */
    private static final ReentrantLock STAGES_LOCK = new ReentrantLock();

    /** The status for a main thread stage indicating everything is fine. */
    public static final int STATUS_OK = 0;

    /** The status for a generic error. */
    public static final int STATUS_ERROR = -1;

    /** The status for when a stage wants to remove itself. */
    public static final int STATUS_REQUEST_REMOVAL = -2;

    private static final AtomicBoolean shouldShutdown = new AtomicBoolean(false);

    /** Used to exit the program. */
    private static String stopCommand;

    /**
     * Add a stage to the main thread loop. The main loop will go through and run each stage in
     * order on the main thread. This returns a status value indicating whether everything is fine.
     *
     * @param stage The method to execute each loop. Should return a status value.
     * @return The ID of the newly recorded stage. Required if you want to remove that stage again.
     */
    public static UUID addMainThreadStage(@NonNull IntSupplier stage) {
        LoopStage newStage = new LoopStage(stage);
        STAGES_LOCK.lock();
        try {
            Launcher.mainThreadStages.add(newStage);
        } finally {
            STAGES_LOCK.unlock();
        }
        log.debug(SafeResourceLoader.getString("STAGE_ADDED", Launcher.bundle), newStage.getId());
        return newStage.getId();
    }

    /** Set up the main systems. */
    public static void initialize() {
        Launcher.bundle =
                ResourceBundle.getBundle(
                        "com.ikalagaming.launcher.Launcher", Localization.getLocale());
        log.info("=====================================================");
        log.info(SafeResourceLoader.getString("STARTING_MESSAGE", Launcher.bundle));
        log.info("=====================================================");
        // ImageIO's registry keeps the call stack's access context for each reader and writer it
        // registers, and with it the class loader of any plugin on the stack, for the life of
        // the JVM. Making it here, before any plugin loads, means the first plugin to read or
        // write an image doesn't stay in memory after it unloads.
        IIORegistry.getDefaultInstance();
        // creates all the static instances
        EventManager.getInstance();
        PluginManager.getInstance();
        EventManager.getInstance().registerEventListeners(new LauncherListener());
    }

    private static boolean isFlag(final String argument) {
        return argument.startsWith("-");
    }

    /**
     * Processes the command line arguments and launches the framework.
     *
     * @param args Arguments to the program from command line.
     */
    public static void main(String[] args) {
        log.trace("Starting application");
        if (!Launcher.processArguments(args)) {
            return;
        }
        log.trace("Processed arguments");
        Launcher.initialize();
        log.trace("Initialized globals");
        Launcher.setupMainFolders();
        log.trace("Processed main folders");
        PluginManager.getInstance().setCommandLine(true);
        PluginManager.getInstance().loadAllLibraries(AppPaths.libraries().toString());
        log.trace("Loaded libraries");
        PluginManager.getInstance().loadAllPlugins(AppPaths.plugins().toString());
        new AllPluginsEnabled().fire();
        log.trace("Loaded plugins");

        Launcher.stopCommand =
                SafeResourceLoader.getString("STOP_COMMAND", Launcher.bundle, "stop");
        String stopMessage =
                SafeResourceLoader.getString(
                        "STOP_MESSAGE", Launcher.bundle, "Type '%s' to exit the program\n");
        System.out.printf(stopMessage, Launcher.stopCommand);
        Thread inputThread = new Thread(Launcher::readInput, "CmdInput");
        // A daemon, so a read waiting for a line never keeps the program from exiting
        inputThread.setDaemon(true);
        inputThread.start();

        Launcher.mainLoop();
        inputThread.interrupt();
        Launcher.shutdown();
    }

    /** Run all stages until told to stop. */
    private static void mainLoop() {
        List<UUID> toRemove = new ArrayList<>();
        while (true) {
            if (Launcher.shouldShutdown.get()) {
                break;
            }
            STAGES_LOCK.lock();
            try {
                toRemove.clear();
                // By index: an iterator per tick was most of what the loop allocated, and it ticks
                // thousands of times a second
                for (int i = 0; i < Launcher.mainThreadStages.size(); ++i) {
                    final LoopStage stage = Launcher.mainThreadStages.get(i);
                    int status = stage.execute();
                    if (status == STATUS_OK) {
                        continue;
                    }
                    if (status == STATUS_REQUEST_REMOVAL) {
                        toRemove.add(stage.getId());
                    }
                    // Removal requests are logged too, like errors
                    String message =
                            SafeResourceLoader.getString("STAGE_CODE_NOT_OK", Launcher.bundle);
                    log.warn(message, stage.getId(), status);
                }
                toRemove.forEach(Launcher::removeMainThreadStage);
            } finally {
                STAGES_LOCK.unlock();
            }
        }
        STAGES_LOCK.lock();
        try {
            Launcher.mainThreadStages.forEach(stage -> toRemove.add(stage.getId()));
            toRemove.forEach(Launcher::removeMainThreadStage);
        } finally {
            STAGES_LOCK.unlock();
        }
    }

    private static void printHelp() {
        System.out.println("Usage:");
        System.out.println("\tjava -jar Ikala-Core.jar [OPTIONS...]");
        System.out.println();

        System.out.println("Examples:");
        System.out.println("\tjava -jar Ikala-Core.jar --help");
        System.out.println("\tjava -jar Ikala-Core.jar -l fr -c CA");
        System.out.println();

        System.out.println("Options:");
        System.out.println("\t-h --help \t\t\tShows the help text");
        System.out.println(
                "\t-l, --language <language>\tSets the language to use for localization");
        System.out.println(
                "\t-c, --country <country>\t\tSets the country to use for localization (please also provide language)");
        System.out.println("\t--home <folder>\t\t\tWhere settings, saves and logs go");
        System.out.println("\t--cache <folder>\t\tWhere caches go");
        System.out.println(
                "\t--instance <folder>\t\tThe instance to run, such as the save a server hosts");
    }

    /**
     * Process all the arguments, setting things up as appropriate.
     *
     * @param args The command line arguments.
     * @return True if we should continue with the program, false if there was a problem and the
     *     program should exit.
     */
    private static boolean processArguments(final String[] args) {
        String language = null;
        String country = null;

        for (int i = 0; i < args.length; ++i) {
            final String arg = args[i];
            if (!Launcher.isFlag(arg)) {
                System.out.println("Unrecognized argument '" + arg + "'");
                Launcher.printHelp();
                return false;
            }
            if ("-h".equalsIgnoreCase(arg) || "--help".equalsIgnoreCase(arg)) {
                Launcher.printHelp();
                return false;
            }
            if ("-l".equalsIgnoreCase(arg) || "--language".equalsIgnoreCase(arg)) {
                if (i >= args.length - 1 || Launcher.isFlag(args[i + 1])) {
                    System.out.println("Please enter a language.");
                    System.out.println();
                    Launcher.printHelp();
                    return false;
                }
                language = args[i + 1];
                // skip the next argument, we consumed it
                ++i;
                continue;
            }
            if (Bootstrap.FOLDER_OPTIONS.containsKey(arg)) {
                // Normally read by the bootstrap; here only when the launcher is started directly
                if (i >= args.length - 1 || Launcher.isFlag(args[i + 1])) {
                    System.out.println("Please give a folder after " + arg);
                    Launcher.printHelp();
                    return false;
                }
                System.setProperty(Bootstrap.FOLDER_OPTIONS.get(arg), args[i + 1]);
                AppPaths.reset();
                ++i;
                continue;
            }
            if ("-c".equalsIgnoreCase(arg) || "--country".equalsIgnoreCase(arg)) {
                if (i >= args.length - 1 || Launcher.isFlag(args[i + 1])) {
                    System.out.println("Please enter a country.");
                    System.out.println();
                    Launcher.printHelp();
                    return false;
                }
                country = args[i + 1];
                // skip the next argument, we consumed it
                ++i;
                continue;
            }
            // default case
            System.out.println("Unrecognized flag '" + arg + "'.");
            Launcher.printHelp();
            return false;
        }
        if (null == language) {
            language = "en";
            country = "US";
        }

        return Launcher.setLocale(language, country);
    }

    /** Reading in input line as package management commands. */
    private static void readInput() {
        BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
        String input;
        do {
            try {
                // Waits for a line rather than polling ready(), which on some consoles and pipes
                // throws and swallows an exception every time it is asked
                input = br.readLine();
            } catch (IOException e) {
                return;
            }
            if (input == null) {
                // Standard input closed, like a launch with nothing attached: no more commands,
                // but the program keeps running until something else stops it
                return;
            }
            PluginCommandSent event;
            String[] parts = input.split("\\s+");
            if (1 == parts.length) {
                event = new PluginCommandSent(parts[0]);
            } else {
                String[] cmdArgs = new String[parts.length - 1];
                System.arraycopy(parts, 1, cmdArgs, 0, cmdArgs.length);
                event = new PluginCommandSent(parts[0], Arrays.asList(cmdArgs));
            }
            event.fire();
        } while (!Launcher.stopCommand.equalsIgnoreCase(input.trim()));
        Launcher.shouldShutdown.set(true);
    }

    /**
     * Remove a method from the main thread loop.
     *
     * @param stageID The ID of the stage to remove.
     */
    public static void removeMainThreadStage(UUID stageID) {
        STAGES_LOCK.lock();
        try {
            Launcher.mainThreadStages.removeIf(stage -> stage.getId().equals(stageID));
        } finally {
            STAGES_LOCK.unlock();
        }
        log.debug(SafeResourceLoader.getString("STAGE_REMOVED", Launcher.bundle), stageID);
    }

    /**
     * Sets the language/country. If language is null, or either language or country are not valid
     * ISO values, this will fail. Returns the status of whether it should have worked.
     *
     * @param language The language to use in ISO format ("fr", "en").
     * @param country The country, in ISO format ("CN", "US")
     * @return True if we tried to set the locale, false if input was not valid.
     */
    private static boolean setLocale(final String language, final String country) {
        if (null == language) {
            Launcher.printHelp();
            return false;
        }

        // check that the language is valid
        int index = Arrays.binarySearch(Locale.getISOLanguages(), language);
        if (index < 0) {
            System.out.println("'" + language + "' is not a valid ISO language.");
            Launcher.printHelp();
            return false;
        }

        if (null == country) {
            Locale locale = new Locale.Builder().setLanguage(language).build();
            if (Arrays.stream(Locale.getAvailableLocales()).noneMatch(locale::equals)) {
                System.out.println("'" + locale + "' is not a supported locale.");
                Launcher.printHelp();
                return false;
            }
            Localization.setLocale(locale);
            return true;
        }

        // check that the country is valid if provided
        index = Arrays.binarySearch(Locale.getISOCountries(), country);
        if (index < 0) {
            System.out.println("'" + country + "' is not a valid ISO country.");
            Launcher.printHelp();
            return false;
        }
        Locale locale = new Locale.Builder().setLanguage(language).setRegion(country).build();
        if (Arrays.stream(Locale.getAvailableLocales()).noneMatch(locale::equals)) {
            System.out.println("'" + locale + "' is not a supported locale.");
            Launcher.printHelp();
            return false;
        }
        Localization.setLocale(locale);
        return true;
    }

    /** Log where the folders are, and create the Home if it doesn't exist. */
    private static void setupMainFolders() {
        log.info(
                SafeResourceLoader.getString("FOLDERS", Launcher.bundle),
                AppPaths.appName(),
                AppPaths.install(),
                AppPaths.home(),
                AppPaths.cache());
        AppPaths.instance()
                .ifPresent(
                        instance ->
                                log.info(
                                        SafeResourceLoader.getString(
                                                "INSTANCE_FOLDER", Launcher.bundle),
                                        instance));
        File home = AppPaths.home().toFile();
        if (!home.exists() && !home.mkdirs()) {
            log.warn(
                    SafeResourceLoader.getString("ERROR_CREATE_HOME_FOLDER", Launcher.bundle),
                    home);
        }
        if (!AppPaths.plugins().toFile().isDirectory()) {
            log.warn(
                    SafeResourceLoader.getString("PLUGIN_FOLDER_MISSING", Launcher.bundle),
                    AppPaths.plugins());
        }
    }

    /** Shut down all the main systems, unloads everything. */
    private static void shutdown() {
        ScriptManager.shutdown();
        PluginManager.destroyInstance();
        EventManager.destroyInstance();
        Launcher.bundle = null;
    }

    /** Private constructor so this class is not instantiated. */
    private Launcher() {}
}
