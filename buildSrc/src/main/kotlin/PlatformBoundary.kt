import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult

/**
 * The platform boundary of the shared PunisherX 2.0 modules (strategy §3.1/§3.2, quality gate §7, decision SK1-13).
 *
 * API, common, core and storage must run without any Minecraft server or proxy. [VerifyPlatformBoundary] fails
 * `check` when one of them references a platform class in its bytecode or resolves a platform library or
 * a module from a higher layer. All rules live here, so a module cannot widen its own allowance.
 */
object PlatformBoundary {

    /**
     * Package prefixes (JVM internal form) that no shared module may reference.
     * The check also matches the dotted form, which catches reflective lookups such as `Class.forName`.
     */
    val forbiddenPackages: List<String> = listOf(
        // Bukkit, Spigot and the BungeeCord chat API bundled with Spigot.
        "org/bukkit/",
        "org/spigotmc/",
        "net/md_5/bungee/",
        // Paper, Folia and their forks.
        "io/papermc/",
        "com/destroystokyo/paper/",
        "dev/folia/",
        "org/purpurmc/",
        "co/aikar/",
        // Proxies.
        "com/velocitypowered/",
        // Server internals, Brigadier and Adventure: components are built by adapters only (decision 41, SK1-10).
        "net/minecraft/",
        "com/mojang/",
        "net/kyori/",
        // Platform-bound libraries and integrations; they belong to bukkit/proxy adapters (§3.1).
        "net/byteflux/libby/",
        "dev/triumphteam/",
        "me/clip/placeholderapi/",
        "github/scarsz/discordsrv/",
        "com/earth2me/essentials/",
        "net/milkbowl/vault/",
        "io/github/miniplaceholders/",
    )

    /**
     * Dependency coordinates that no shared module may resolve on any classpath, including `compileOnly`.
     * `group` matches the group and its subgroups; `group:name` matches one module.
     */
    val forbiddenDependencies: List<String> = listOf(
        "org.bukkit",
        "org.spigotmc",
        "net.md-5",
        "io.papermc",
        "com.destroystokyo.paper",
        "dev.folia",
        "org.purpurmc",
        "co.aikar",
        "com.velocitypowered",
        "com.mojang",
        "net.kyori",
        "net.byteflux",
        "dev.triumphteam",
        "me.clip",
        "com.discordsrv",
        "net.essentialsx",
        "com.github.milkbowl",
        "net.milkbowl",
        "io.github.miniplaceholders",
        "dev.faststats.metrics:bukkit",
        // SyntaxDevTeam platform libraries (SyntaxDB stays allowed for storage).
        "pl.syntaxdevteam:syntaxcore",
        "pl.syntaxdevteam:syntaxcore-proxy",
        "pl.syntaxdevteam:messageHandler-paper",
        "pl.syntaxdevteam:messageHandler-spigot",
    )

    /**
     * Project dependencies each shared module may have (strategy §3.2): API depends on nothing, common on API,
     * core on common. Storage implements core contracts; core never depends on storage.
     */
    val allowedProjectDependencies: Map<String, Set<String>> = mapOf(
        ":punisherx-api" to emptySet(),
        ":punisherx-common" to setOf(":punisherx-api"),
        ":punisherx-core" to setOf(":punisherx-api", ":punisherx-common"),
        ":punisherx-storage" to setOf(":punisherx-api", ":punisherx-common", ":punisherx-core"),
    )

    /** Prefix of an entry produced by [describeDependencies] for a project dependency. */
    const val PROJECT_PREFIX = "project "

    /** Prefix of an entry produced by [describeDependencies] for an external module. */
    const val MODULE_PREFIX = "module "

    /**
     * Lists every component reachable from [root] except [root] itself, as `project :path` or
     * `module group:name:version`. Unresolved dependencies are skipped; resolution reports them on its own.
     */
    fun describeDependencies(root: ResolvedComponentResult): List<String> {
        val seen = mutableSetOf(root.id)
        val pending = ArrayDeque(listOf(root))
        val described = sortedSetOf<String>()
        while (pending.isNotEmpty()) {
            pending.removeFirst().dependencies
                .filterIsInstance<ResolvedDependencyResult>()
                .map { it.selected }
                .filter { seen.add(it.id) }
                .forEach { component ->
                    when (val id = component.id) {
                        is ProjectComponentIdentifier -> described += PROJECT_PREFIX + id.projectPath
                        is ModuleComponentIdentifier -> described += "$MODULE_PREFIX${id.group}:${id.module}:${id.version}"
                        else -> described += "other ${id.displayName}"
                    }
                    pending += component
                }
        }
        return described.toList()
    }

    /** Whether the module `group:name` matches a [forbiddenDependencies]-style rule. */
    fun matchesDependencyRule(group: String, name: String, rule: String): Boolean {
        val separator = rule.indexOf(':')
        if (separator >= 0) {
            return rule.substring(0, separator) == group && rule.substring(separator + 1) == name
        }
        return group == rule || group.startsWith("$rule.")
    }

    /**
     * Returns the violations of the dependency rules in [dependencies] (entries from [describeDependencies]).
     * [ownPath] is the checked module itself, which a test classpath legitimately contains.
     */
    fun dependencyViolations(
        ownPath: String,
        dependencies: Collection<String>,
        allowedProjects: Set<String>,
        forbidden: List<String>,
    ): List<String> = dependencies.distinct().mapNotNull { entry ->
        when {
            entry.startsWith(PROJECT_PREFIX) -> {
                val path = entry.removePrefix(PROJECT_PREFIX)
                if (path == ownPath || path in allowedProjects) null
                else "$entry (allowed project dependencies: ${allowedProjects.sorted().ifEmpty { listOf("none") }.joinToString()})"
            }
            entry.startsWith(MODULE_PREFIX) -> {
                val coordinates = entry.removePrefix(MODULE_PREFIX).split(':')
                val group = coordinates[0]
                val name = coordinates.getOrElse(1) { "" }
                forbidden.firstOrNull { matchesDependencyRule(group, name, it) }?.let { "$entry (forbidden: $it)" }
            }
            else -> null
        }
    }
}
