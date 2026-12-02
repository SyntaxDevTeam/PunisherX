package syntaxlab;
import com.google.inject.Inject;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import java.nio.file.*;
import java.time.Duration;
import java.util.Objects;

public final class VelocityProbe {
    private final ProxyServer server;
    @Inject public VelocityProbe(ProxyServer server) { this.server = server; }
    @Subscribe public void initialize(ProxyInitializeEvent event) {
        server.getScheduler().buildTask(this, () -> {
            try {
                Object target = server.getPluginManager().getPlugin(System.getProperty("syntaxlab.id"))
                    .orElseThrow().getInstance().orElseThrow();
                if (System.getProperty("syntaxlab.plugin").equals("LoginCoreX")) {
                    Objects.requireNonNull(target.getClass().getMethod("getApi").invoke(target), "Gateway API");
                } else {
                    var field = target.getClass().getDeclaredField("bridgeDatabase");
                    field.setAccessible(true);
                    Objects.requireNonNull(field.get(target), "Bridge database");
                }
                Files.writeString(Path.of("probe-result.txt"), "PASS proxy runtime initialized");
            } catch (Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("probe-result.txt"), "FAIL " + error); }
                catch (Exception failure) { failure.printStackTrace(); }
            }
        }).delay(Duration.ofSeconds(10)).schedule();
    }
}
