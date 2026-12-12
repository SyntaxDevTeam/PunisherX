import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.util.zip.ZipFile
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import pl.syntaxdevteam.gradle.catalog.PermissionCatalogExtension

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.shadow) apply false
    alias(libs.plugins.dokka.javadoc) apply false
    alias(libs.plugins.hangar) apply false
    alias(libs.plugins.run.paper) apply false
    alias(libs.plugins.plugindeployer) apply false
    alias(libs.plugins.permission.catalog) apply false
}

group = "pl.syntaxdevteam.punisher"
version = "1.9.1-SNAPSHOT"
description = "Advanced punishment system for Minecraft servers with commands like warn, mute, jail, ban, kick and more."

val syntaxCoreVersion = libs.versions.syntaxcore.get()
val messageHandlerVersion = libs.versions.messagehandler.get()
val databaseRuntimeDependencies = listOf(libs.syntaxdb.core, libs.hikari, libs.mysql.jdbc, libs.protobuf,
    libs.postgresql.jdbc, libs.mssql.jdbc, libs.sqlite.jdbc, libs.kotlin.stdlib)
val paperModuleDir = layout.projectDirectory.dir("punisherx-paper")
val spigotModuleDir = layout.projectDirectory.dir("punisherx-spigot")

subprojects {
    tasks.withType<Test>().configureEach {
        jvmArgs("--enable-native-access=ALL-UNNAMED")
    }

    group = rootProject.group
    version = rootProject.version

    if (name in setOf("punisherx-paper", "punisherx-spigot")) {
        pluginManager.withPlugin("pl.syntaxdevteam.permission-catalog") {
            extensions.configure<PermissionCatalogExtension> {
                pluginName.set("PunisherX")
                namespace.set("punisherx")
                descriptors.from(
                    paperModuleDir.file("src/main/resources/paper-plugin.yml"),
                    spigotModuleDir.file("src/main/resources/plugin.yml"),
                )
                metadata.set(paperModuleDir.file("src/main/catalog/permission-catalog.yml"))
                sources.from(paperModuleDir.dir("src/main/kotlin"), spigotModuleDir.dir("src/main/kotlin"))
                roleBundles.set(true)
            }
        }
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
    description = "Builds all enabled PunisherX server modules"
    val enabledBuilds = listOf(
        ":punisherx-paper",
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
subprojects {
    val verifyDatabaseBundle = tasks.register("verifyDatabaseBundle") {
        group = "verification"
        description = "Checks the database runtime packaging contract for server JARs"
        doLast {
            val bundle = tasks.named<ShadowJar>("shadowJar")
            ZipFile(bundle.get().archiveFile.get().asFile).use { jar ->
                if (project.name in setOf("punisherx-paper", "punisherx-spigot")) {
                    val forbidden = listOf("pl/syntaxdevteam/core/", "pl/syntaxdevteam/syntaxdb/", "com/zaxxer/hikari/", "org/sqlite/",
                        "com/mysql/", "org/postgresql/", "com/microsoft/sqlserver/", "kotlin/", "kotlinx/coroutines/")
                    check(jar.entries().asSequence().none { entry -> forbidden.any { entry.name.startsWith(it) } }) {
                        "Downloaded libraries must not be bundled in ${project.name}"
                    }
                    val platform = project.name.removePrefix("punisherx-")
                    val manifest = requireNotNull(jar.getEntry("$platform-libraries.yml"))
                    val text = jar.getInputStream(manifest).bufferedReader().use { it.readText() }
                    check(!text.contains("\${")) { "Unexpanded runtime library versions in ${project.name}" }
                    listOf("pl.syntaxdevteam:syntaxdb-core:", "com.zaxxer:HikariCP:",
                        "com.mysql:mysql-connector-j:", "com.google.protobuf:protobuf-java:",
                        "org.postgresql:postgresql:", "com.microsoft.sqlserver:mssql-jdbc:", "org.xerial:sqlite-jdbc:")
                        .forEach { check(text.contains(it)) { "Missing runtime library $it in ${project.name}" } }
                    check(jar.entries().asSequence().none { entry ->
                        entry.name.endsWith(".class") && entry.name.contains("net/kyori/")
                    }) { "Adventure belongs to the server or its platform MessageHandler artifact" }
                    check(text.contains("pl.syntaxdevteam:messageHandler-$platform:${messageHandlerVersion}")) {
                        "Missing platform MessageHandler in ${project.name}"
                    }
                    check(text.contains("pl.syntaxdevteam:syntaxcore:${syntaxCoreVersion}")) {
                        "Missing runtime SyntaxCore in ${project.name}"
                    }
                    if (platform == "paper") {
                        check(text.lineSequence().filter { "net.kyori:" in it }
                            .all { "net.kyori:adventure-nbt:" in it }) {
                            "Paper supplies the Adventure components and serializers"
                        }
                    }
                    if (platform == "spigot") {
                        check(text.contains("org.jetbrains.kotlin:kotlin-stdlib:${libs.versions.kotlin.get()}")) {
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
    }
    pluginManager.withPlugin("com.gradleup.shadow") {
        verifyDatabaseBundle.configure { dependsOn(tasks.named("shadowJar")) }
        tasks.named("check") { dependsOn(verifyDatabaseBundle) }
    }
}
