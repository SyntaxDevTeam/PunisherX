import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlatformBoundaryTest {

    private val core = ":punisherx-core"

    private fun violationsOf(module: String, vararg dependencies: String): List<String> =
        PlatformBoundary.dependencyViolations(
            ownPath = module,
            dependencies = dependencies.toList(),
            allowedProjects = PlatformBoundary.allowedProjectDependencies.getValue(module),
            forbidden = PlatformBoundary.forbiddenDependencies,
        )

    @Test
    fun `group rules match the group and its subgroups only`() {
        assertTrue(PlatformBoundary.matchesDependencyRule("io.papermc", "anything", "io.papermc"))
        assertTrue(PlatformBoundary.matchesDependencyRule("io.papermc.paper", "paper-api", "io.papermc"))
        assertFalse(PlatformBoundary.matchesDependencyRule("io.papermcfork", "paper-api", "io.papermc"))
    }

    @Test
    fun `module rules match exactly one module`() {
        val rule = "pl.syntaxdevteam:syntaxcore"

        assertTrue(PlatformBoundary.matchesDependencyRule("pl.syntaxdevteam", "syntaxcore", rule))
        assertFalse(PlatformBoundary.matchesDependencyRule("pl.syntaxdevteam", "syntaxdb", rule))
        assertFalse(PlatformBoundary.matchesDependencyRule("pl.syntaxdevteam", "syntaxcore-proxy", rule))
    }

    @Test
    fun `platform libraries are rejected even when they arrive transitively`() {
        val violations = violationsOf(
            core,
            "module io.papermc.paper:paper-api:1.20.6-R0.1-SNAPSHOT",
            "module com.velocitypowered:velocity-api:3.4.0",
            "module net.md-5:bungeecord-chat:1.20",
            "module org.spigotmc:spigot-api:1.20.6-R0.1-SNAPSHOT",
            "module net.kyori:adventure-api:4.17.0",
            "module pl.syntaxdevteam:messageHandler-paper:1.3.0",
        )

        assertEquals(6, violations.size, violations.joinToString("\n"))
    }

    @Test
    fun `ordinary libraries and SyntaxDB are allowed`() {
        val violations = violationsOf(
            ":punisherx-storage",
            "module org.jetbrains.kotlin:kotlin-stdlib:2.4.21",
            "module org.junit.jupiter:junit-jupiter-api:5.13.0",
            "module pl.syntaxdevteam:syntaxdb-core:0.1.0-R0.1-SNAPSHOT",
            "module org.xerial:sqlite-jdbc:3.53.4.0",
        )

        assertEquals(emptyList(), violations)
    }

    @Test
    fun `layers depend only on more stable layers`() {
        assertEquals(emptyList(), violationsOf(core, "project :punisherx-api", "project :punisherx-common", "project $core"))
        assertEquals(1, violationsOf(core, "project :punisherx-storage").size)
        assertEquals(1, violationsOf(core, "project :punisherx-paper").size)
        assertEquals(1, violationsOf(":punisherx-api", "project :punisherx-common").size)
        assertEquals(1, violationsOf(":punisherx-common", "project :punisherx-core").size)
    }

    @Test
    fun `layer rules form no cycle`() {
        val rules = PlatformBoundary.allowedProjectDependencies
        fun reaches(from: String, target: String, seen: Set<String> = emptySet()): Boolean =
            rules[from].orEmpty().any { it == target || (it !in seen && reaches(it, target, seen + it)) }

        rules.keys.forEach { module -> assertFalse(reaches(module, module), "$module depends on itself") }
        assertEquals(emptySet(), rules.getValue(":punisherx-api"))
    }

    @Test
    fun `package rules use the internal form with a trailing separator`() {
        PlatformBoundary.forbiddenPackages.forEach { prefix ->
            assertTrue(prefix.endsWith("/") && !prefix.contains('.'), prefix)
        }
    }
}
