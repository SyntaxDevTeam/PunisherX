package pl.syntaxdevteam.punisherx.paper;

import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.RemoteRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Downloads the runtime libraries listed in {@code punisherx-libraries.txt} before the plugin class loads, so
 * Kotlin and the database drivers are not bundled in the jar.
 *
 * <p>This class is written in Java on purpose: it runs before the Kotlin standard library is on the classpath, so
 * it must not use any Kotlin class.
 */
public final class PunisherXLibraryLoader implements PluginLoader {

    private static final String[][] REPOSITORIES = {
        {"central", "https://repo.maven.apache.org/maven2/"},
        {"syntaxdevteam-releases", "https://nexus.syntaxdevteam.pl/repository/maven-releases/"},
        {"syntaxdevteam-snapshots", "https://nexus.syntaxdevteam.pl/repository/maven-snapshots/"},
    };

    @Override
    public void classloader(PluginClasspathBuilder classpathBuilder) {
        MavenLibraryResolver resolver = new MavenLibraryResolver();
        for (String[] repository : REPOSITORIES) {
            resolver.addRepository(new RemoteRepository.Builder(repository[0], "default", repository[1]).build());
        }
        for (String coordinate : libraryCoordinates()) {
            resolver.addDependency(new Dependency(new DefaultArtifact(coordinate), null));
        }
        classpathBuilder.addLibrary(resolver);
    }

    /** Maven coordinates ({@code group:artifact:version}) of the libraries the plugin needs at runtime. */
    public static List<String> libraryCoordinates() {
        InputStream stream = PunisherXLibraryLoader.class.getResourceAsStream("/punisherx-libraries.txt");
        if (stream == null) {
            throw new IllegalStateException("punisherx-libraries.txt is missing from the plugin jar");
        }
        List<String> coordinates = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty()) {
                    coordinates.add(trimmed);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return coordinates;
    }
}
