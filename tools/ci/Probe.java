package syntaxlab;

import java.nio.file.*;
import java.util.Objects;
import java.util.function.Consumer;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Runs only on disposable CI servers; never shipped with the plugin. */
public final class Probe extends JavaPlugin {
    @Override public void onEnable() {
        Runnable check = () -> {
            try {
                String name = System.getProperty("syntaxlab.plugin");
                Plugin target = Objects.requireNonNull(getServer().getPluginManager().getPlugin(name), "Plugin missing");
                if (!target.isEnabled()) throw new AssertionError("Plugin disabled: " + name);
                if (!target.getDescription().getVersion().equals(System.getProperty("syntaxlab.version")))
                    throw new AssertionError("Loaded version differs from candidate");
                // These public getters throw if Kotlin lateinit services failed to initialize.
                String getters = switch (name) {
                    case "CleanerX" -> "getApi,getWordFilter,getMessageHandler";
                    case "PunisherX" -> "getDatabaseHandler,getPunisherXApi,getCommandManager";
                    case "GraveDiggerX" -> "getDatabaseHandler,getGraveManager,getGhostManager";
                    case "PlotsX" -> "getApi";
                    case "LoginCoreX" -> "getMessageHandler";
                    default -> throw new AssertionError("No plugin-specific probe for " + name);
                };
                for (String getter : getters.split(","))
                    Objects.requireNonNull(target.getClass().getMethod(getter).invoke(target), getter);
                if (!(target instanceof JavaPlugin javaPlugin) || javaPlugin.getConfig().getKeys(false).isEmpty())
                    throw new AssertionError("Configuration not loaded");
                Files.writeString(Path.of("probe-result.txt"), "PASS " + name + " " + getters);
            } catch (Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("probe-result.txt"), "FAIL " + error); }
                catch (Exception failure) { failure.printStackTrace(); }
            }
        };
        try {
            // Folia global scheduler; reflection keeps the same probe compatible with Spigot.
            Object scheduler = getServer().getClass().getMethod("getGlobalRegionScheduler").invoke(getServer());
            Class<?> type = Class.forName("io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler");
            type.getMethod("runDelayed", Plugin.class, Consumer.class, long.class)
                .invoke(scheduler, this, (Consumer<Object>) task -> check.run(), 100L);
        } catch (NoSuchMethodException absent) {
            getServer().getScheduler().runTaskLater(this, check, 100L);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot schedule CI probe", error);
        }
    }
}
