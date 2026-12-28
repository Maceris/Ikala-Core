package com.ikalagaming.localization;

import com.ikalagaming.util.SafeResourceLoader;

import lombok.NonNull;

import java.util.ResourceBundle;
import java.util.concurrent.locks.ReentrantLock;

/**
 * The localized messages of a plugin, for code that also runs without the plugin loaded, like tools
 * and tests. The bundle is loaded when first needed, by the class loader of the class that owns it,
 * since a plugin's resources can't be seen from anywhere else. Keep one in a static field of a
 * class in the plugin, so that it goes when the plugin is unloaded.
 */
public final class LocalizedStrings {
    /** The bundle the strings are in. */
    private final String bundleName;

    /** A class of the plugin that has the bundle. */
    private final Class<?> owner;

    /** Guards {@link #bundle}. */
    private final ReentrantLock lock = new ReentrantLock();

    /** The bundle, once something needed it. */
    private ResourceBundle bundle;

    /**
     * Messages from a bundle. It isn't loaded yet.
     *
     * @param bundleName The bundle's full name, like {@code com.ikalagaming.example.strings}.
     * @param owner A class of the plugin that has the bundle.
     */
    public LocalizedStrings(@NonNull String bundleName, @NonNull Class<?> owner) {
        this.bundleName = bundleName;
        this.owner = owner;
    }

    /**
     * A message, with its {} placeholders filled in.
     *
     * @param key The message key.
     * @param args The values for the placeholders.
     * @return The message, or the key if the bundle doesn't have it.
     */
    public String format(@NonNull String key, Object... args) {
        return SafeResourceLoader.getStringFormatted(key, bundle(), args);
    }

    /**
     * The bundle to read messages from, for code that passes a bundle to {@link SafeResourceLoader}
     * itself.
     *
     * @return The bundle, in the locale that was current when it was first needed.
     */
    public ResourceBundle bundle() {
        lock.lock();
        try {
            if (bundle == null) {
                bundle =
                        ResourceBundle.getBundle(
                                bundleName, Localization.getLocale(), owner.getClassLoader());
            }
            return bundle;
        } finally {
            lock.unlock();
        }
    }
}
