import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.util.zip.ZipFile
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

// The Kotlin Gradle plugin comes from buildSrc (one version for the convention plugins and the server modules).
plugins {
    alias(libs.plugins.shadow) apply false
    alias(libs.plugins.dokka.javadoc) apply false
    alias(libs.plugins.hangar) apply false
    alias(libs.plugins.run.paper) apply false
    alias(libs.plugins.plugindeployer) apply false
    alias(libs.plugins.permission.catalog) apply false
}

group = "pl.syntaxdevteam.punisher"
version = "2.0.0-DEV"
description = "Advanced punishment system for Minecraft servers with commands like warn, mute, jail, ban, kick and more."

val syntaxCoreVersion = libs.versions.syntaxcore.get()
val messageHandlerVersion = libs.versions.messagehandler.get()
val kotlinVersion = libs.versions.kotlin.get()
val databaseRuntimeDependencies = listOf(libs.syntaxdb.core, libs.hikari, libs.mysql.jdbc, libs.protobuf,
    libs.postgresql.jdbc, libs.mssql.jdbc, libs.sqlite.jdbc, libs.kotlin.stdlib)

subprojects {
    // SQLite JDBC loads its native library from the test runtime classpath.
    tasks.withType<Test>().configureEach {
        jvmArgs("--enable-native-access=ALL-UNNAMED")
    }

    group = rootProject.group
    version = rootProject.version

    if (name in setOf("punisherx-paper", "punisherx-spigot")) {
        pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
            extensions.configure<KotlinJvmProjectExtension> {
                sourceSets.named("test") {
                    kotlin.srcDir(rootProject.file("tests/server/kotlin"))
                }
            }
        }
        // Mirrors the explicit runtime manifests, without optional mapping/coroutine modules.
        val databaseRuntimeLibraries = configurations.create("databaseRuntimeLibraries")
        databaseRuntimeDependencies.forEach {
            dependencies.add(databaseRuntimeLibraries.name, it)
        }
        tasks.withType<Test>().configureEach {
            inputs.files(databaseRuntimeLibraries)
            inputs.property("mysqlTestUrl", providers.environmentVariable("PUNISHERX_TEST_MYSQL_URL").orElse(""))
            doFirst {
                systemProperty("punisherx.database.runtimeClasspath", databaseRuntimeLibraries.asPath)
            }
        }
    }
}

tasks.register("buildAll") {
    group = "build"
    description = "Builds the shared PunisherX modules and all enabled server modules"
    val enabledBuilds = listOf(
        ":punisherx-api",
        ":punisherx-common",
        ":punisherx-core",
        ":punisherx-storage",
        ":punisherx-paper",
        ":punisherx-paper-next",
        ":punisherx-spigot",
    ).filter { findProject(it) != null }
        .map { "$it:build" }
    dependsOn(enabledBuilds)
}

tasks.register("deploySpigotOnly") {
    group = "deployment"
    description = "Deploys only the Spigot module artifact"
    dependsOn(":punisherx-spigot:deployPluginToSpigot")
}

// Server plugins download their DB runtime instead of bundling it.
configure(subprojects.filter { it.name in setOf("punisherx-paper", "punisherx-spigot") }) {
    // Captured at configuration time: the task must not touch Task.project while executing (W-B1).
    val projectName = name
    val platform = name.removePrefix("punisherx-")
    val verifyDatabaseBundle = tasks.register("verifyDatabaseBundle") {
        group = "verification"
        description = "Checks the database runtime packaging contract for server JARs"
        val bundleFile = tasks.named<ShadowJar>("shadowJar").flatMap { it.archiveFile }
        doLast {
            ZipFile(bundleFile.get().asFile).use { jar ->
                val forbidden = listOf("pl/syntaxdevteam/core/", "pl/syntaxdevteam/syntaxdb/", "com/zaxxer/hikari/", "org/sqlite/",
                    "com/mysql/", "org/postgresql/", "com/microsoft/sqlserver/", "kotlin/", "kotlinx/coroutines/")
                check(jar.entries().asSequence().none { entry -> forbidden.any { entry.name.startsWith(it) } }) {
                    "Downloaded libraries must not be bundled in $projectName"
                }
                val manifest = requireNotNull(jar.getEntry("$platform-libraries.yml"))
                val text = jar.getInputStream(manifest).bufferedReader().use { it.readText() }
                check(!text.contains("\${")) { "Unexpanded runtime library versions in $projectName" }
                listOf("pl.syntaxdevteam:syntaxdb-core:", "com.zaxxer:HikariCP:",
                    "com.mysql:mysql-connector-j:", "com.google.protobuf:protobuf-java:",
                    "org.postgresql:postgresql:", "com.microsoft.sqlserver:mssql-jdbc:", "org.xerial:sqlite-jdbc:")
                    .forEach { check(text.contains(it)) { "Missing runtime library $it in $projectName" } }
                check(jar.entries().asSequence().none { entry ->
                    entry.name.endsWith(".class") && entry.name.contains("net/kyori/")
                }) { "Adventure belongs to the server or its platform MessageHandler artifact" }
                check(text.contains("pl.syntaxdevteam:messageHandler-$platform:${messageHandlerVersion}")) {
                    "Missing platform MessageHandler in $projectName"
                }
                check(text.contains("pl.syntaxdevteam:syntaxcore:${syntaxCoreVersion}")) {
                    "Missing runtime SyntaxCore in $projectName"
                }
                if (platform == "paper") {
                    check(text.lineSequence().filter { "net.kyori:" in it }
                        .all { "net.kyori:adventure-nbt:" in it }) {
                        "Paper supplies the Adventure components and serializers"
                    }
                }
                if (platform == "spigot") {
                    check(text.contains("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")) {
                        "Libby must load the Kotlin runtime on Spigot"
                    }
                    val descriptor = jar.getInputStream(jar.getEntry("plugin.yml")).bufferedReader().use { it.readText() }
                    check(!descriptor.contains("org.jetbrains.kotlin:kotlin-stdlib")) {
                        "Spigot must load Kotlin through Libby"
                    }
                }
            }
        }
    }
    pluginManager.withPlugin("com.gradleup.shadow") {
        verifyDatabaseBundle.configure { dependsOn(tasks.named("shadowJar")) }
        tasks.named("check") { dependsOn(verifyDatabaseBundle) }
    }
}
