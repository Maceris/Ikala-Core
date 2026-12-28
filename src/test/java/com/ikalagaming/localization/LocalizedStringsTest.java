package com.ikalagaming.localization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;

/** Tests for reading a plugin's messages. */
class LocalizedStringsTest {
    /** Stands for a class of a plugin. */
    static class Owner {}

    /** Loads the owner itself, as a plugin's class loader does. */
    private static class PluginLoader extends URLClassLoader {
        PluginLoader(Path folder) throws IOException {
            super(
                    new URL[] {
                        folder.toUri().toURL(),
                        Owner.class.getProtectionDomain().getCodeSource().getLocation()
                    },
                    Owner.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (!name.equals(Owner.class.getName())) {
                return super.loadClass(name, resolve);
            }
            final Class<?> loaded = findLoadedClass(name);
            return loaded == null ? findClass(name) : loaded;
        }
    }

    /**
     * Read a greeting through a class loader of its own, as after loading a plugin.
     *
     * @param folder The plugin's folder.
     * @param text The greeting its bundle has.
     * @return What was read.
     */
    private static String greeting(Path folder, String text) throws Exception {
        Files.writeString(folder.resolve("plugin_messages.properties"), "GREETING=" + text);
        try (PluginLoader loader = new PluginLoader(folder)) {
            final LocalizedStrings strings =
                    new LocalizedStrings(
                            "plugin_messages", loader.loadClass(Owner.class.getName()));
            assertSame(strings.bundle(), strings.bundle());
            return strings.format("GREETING", "you");
        }
    }

    /** The owner's class loader finds the bundle, and a reloaded plugin gets its new messages. */
    @Test
    void testReadThroughOwner(@TempDir Path before, @TempDir Path after) throws Exception {
        assertEquals("Hello you", greeting(before, "Hello {}"));
        assertEquals("Good day, you", greeting(after, "Good day, {}"));
    }

    /** A message the bundle doesn't have is its key. */
    @Test
    void testMissingMessage() {
        final LocalizedStrings strings =
                new LocalizedStrings("com.ikalagaming.util.Utilities", LocalizedStrings.class);
        assertEquals("NO_SUCH_MESSAGE", strings.format("NO_SUCH_MESSAGE"));
    }
}
