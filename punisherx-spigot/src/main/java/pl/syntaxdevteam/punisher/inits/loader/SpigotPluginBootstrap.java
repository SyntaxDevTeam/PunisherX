package pl.syntaxdevteam.punisher.inits.loader;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Java-only entry-point base for Spigot. Bukkit initializes the JavaPlugin
 * instance in its constructor; load libraries immediately afterwards, before
 * the Kotlin subclass initializes its properties or executes onLoad.
 *
 * Kotlin must be loaded through Libby with the other runtime libraries, not
 * through Bukkit's separate plugin.yml library class loader.
 */
public abstract class SpigotPluginBootstrap extends JavaPlugin {

    protected SpigotPluginBootstrap() {
        new LibraryLoader(this).loadRuntimeLibraries();
    }
}
