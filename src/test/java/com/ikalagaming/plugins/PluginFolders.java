package com.ikalagaming.plugins;

import com.ikalagaming.launcher.PluginFolder;
import com.ikalagaming.launcher.PluginFolder.ResourceType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Cleans up what tests leave in the plugin folder. */
public final class PluginFolders {

    /**
     * Delete a plugin's folder and forget its last version, then delete the folder all plugins are
     * in if that leaves it empty.
     *
     * @param plugin The name of the plugin.
     */
    public static void delete(String plugin) {
        PluginFolder.deleteFolder(plugin);
        PluginFolder.forgetLastVersionUsed(plugin);
        Path pluginsFolder =
                PluginFolder.getResource(plugin, ResourceType.CONFIG, "")
                        .toPath()
                        .getParent()
                        .getParent();
        try {
            Files.deleteIfExists(pluginsFolder);
        } catch (IOException ignored) {
            // Not empty, so it was there before the tests
        }
    }

    /** Private constructor so this class is not instantiated. */
    private PluginFolders() {}
}
