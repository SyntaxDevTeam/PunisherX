pluginManagement {
    repositories {
        // Twoje repozytoria z pluginami:
        maven("https://nexus.syntaxdevteam.pl/repository/maven-releases/")
        maven("https://nexus.syntaxdevteam.pl/repository/maven-snapshots/")

        gradlePluginPortal()
        mavenCentral()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "PunisherX"

// Platform-independent 2.0 modules. Every platform module builds on them, so they are always included.
private val sharedModules = listOf(
    "punisherx-api",
    "punisherx-common",
    "punisherx-core",
    "punisherx-storage",
)

// Platform modules selectable with -Ppunisherx.build.modules=<alias,...> (default: all).
private val availableModules = linkedMapOf(
    "paper" to "punisherx-paper",
    "paper-next" to "punisherx-paper-next",
    "spigot" to "punisherx-spigot",
)

private fun normalizeModuleAlias(raw: String): String? {
    return when (raw.trim().lowercase().replace('_', '-')) {
        "paper", "punisherx-paper" -> "paper"
        "paper-next", "punisherx-paper-next" -> "paper-next"
        "spigot", "punisherx-spigot" -> "spigot"
        else -> null
    }
}

private fun resolveEnabledModules(): Set<String> {
    val configured = providers.gradleProperty("punisherx.build.modules")
        .orElse("all")
        .get()
        .trim()

    if (configured.equals("all", ignoreCase = true)) {
        return availableModules.keys
    }

    val enabled = linkedSetOf<String>()
    val unknown = linkedSetOf<String>()

    configured.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .forEach { alias ->
            val normalized = normalizeModuleAlias(alias)
            if (normalized == null) {
                unknown += alias
            } else {
                enabled += normalized
            }
        }

    require(unknown.isEmpty()) {
        "Unknown punisherx.build.modules entries: ${unknown.joinToString(", ")}. " +
            "Available modules: ${availableModules.keys.joinToString(", ")}, all"
    }
    require(enabled.isNotEmpty()) {
        "punisherx.build.modules must contain at least one module or be set to 'all'."
    }

    return enabled
}

val enabledModules = resolveEnabledModules()
logger.lifecycle("PunisherX enabled build modules: ${enabledModules.joinToString(", ")} (shared modules always included)")

sharedModules.forEach { include(it) }

enabledModules.forEach { module ->
    include(availableModules.getValue(module))
}
