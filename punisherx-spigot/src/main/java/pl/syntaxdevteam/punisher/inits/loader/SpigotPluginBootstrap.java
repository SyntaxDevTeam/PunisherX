package pl.syntaxdevteam.punisher.inits.loader;

import org.bukkit.plugin.java.JavaPlugin;

public abstract class SpigotPluginBootstrap extends JavaPlugin {
    protected SpigotPluginBootstrap() {
        // Bukkit has attached the plugin classloader. The Kotlin constructor has yet to run.
        new LibraryLoader(this).loadRuntimeLibraries();
    }
}
