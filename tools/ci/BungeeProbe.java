package syntaxlab;
import net.md_5.bungee.api.plugin.Plugin;
import java.nio.file.*;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
public final class BungeeProbe extends Plugin {
    @Override public void onEnable() {
        getProxy().getScheduler().schedule(this, () -> {
            try {
                Object target = Objects.requireNonNull(getProxy().getPluginManager().getPlugin("PunisherXBridge"));
                var field = target.getClass().getDeclaredField("databaseHealthy");
                field.setAccessible(true);
                if (!field.getBoolean(target)) throw new AssertionError("Bridge database unhealthy");
                Files.writeString(Path.of("probe-result.txt"), "PASS bridge database healthy");
            } catch (Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("probe-result.txt"), "FAIL " + error); }
                catch (Exception failure) { failure.printStackTrace(); }
            }
        }, 10, TimeUnit.SECONDS);
    }
}
