import org.gradle.api.publish.maven.tasks.PublishToMavenRepository
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.gradle.api.file.DuplicatesStrategy

plugins {
    kotlin("jvm")
    id("com.gradleup.shadow")
    `maven-publish`
    id("org.jetbrains.dokka-javadoc")
    id("io.papermc.hangar-publish-plugin")
    id("xyz.jpenilla.run-paper")
    id("pl.syntaxdevteam.plugindeployer")
}

description = "Advanced punishment system for Spigot servers with commands like warn, mute, jail, ban, kick and more."

repositories {
    // Opt-in for testing a locally published SyntaxCore before uploading its snapshot.
    if (providers.gradleProperty("punisherx.syntaxcore.local").orNull == "true") {
        mavenLocal {
            content { includeModule("pl.syntaxdevteam", "syntaxcore") }
        }
    }
    // Opt-in for testing a locally published MessageHandler before uploading its snapshot.
    if (providers.gradleProperty("punisherx.messagehandler.local").orNull == "true") {
        mavenLocal {
            content {
                includeModule("pl.syntaxdevteam", "messageHandler-paper")
                includeModule("pl.syntaxdevteam", "messageHandler-spigot")
            }
        }
    }
    // SyntaxDevTeam
    maven("https://nexus.syntaxdevteam.pl/repository/maven-snapshots/") {
        content {
            includeGroup("pl.syntaxdevteam")
        }
    }

    maven("https://nexus.syntaxdevteam.pl/repository/maven-releases/") {
        content {
            includeGroup("pl.syntaxdevteam")
        }
    }
    // Standard dependencies
    mavenCentral()
    maven("https://nexus.scarsz.me/content/groups/public/") {
        content { includeGroup("com.discordsrv") }
    }
    // AlessioDP
    maven("https://repo.alessiodp.com/releases/") {
        name = "alessioReleases"
    }

    // Spigot API
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/") {
        name = "spigotSnapshots"

        content {
            includeGroup("org.spigotmc")
        }
    }

    // Sonatype
    maven("https://oss.sonatype.org/content/groups/public/") {
        name = "sonatype"
    }

    // PlaceholderAPI
    maven("https://repo.extendedclip.com/releases/") {
        name = "placeholderApi"

        content {
            includeGroup("me.clip")
        }
    }

    // VaultUnlocked
    maven("https://repo.codemc.org/repository/maven-public/") {
        name = "codeMc"

        content {
            includeGroup("net.milkbowl.vault")
        }
    }

    // Legacy VaultAPI
    maven("https://jitpack.io") {
        name = "jitpack"

        content {
            includeGroup("com.github.milkbowl")
        }
    }

    // EssentialsX
    maven("https://repo.essentialsx.net/releases/") {
        name = "essentialsX"

        content {
            includeGroup("net.essentialsx")
        }
    }

    // FastStats — tylko to repo może obsługiwać FastStats
    exclusiveContent {
        forRepository {
            maven {
                name = "faststatsReleases"
                url = uri("https://repo.faststats.dev/releases")
            }
        }

        filter {
            includeGroup("dev.faststats.metrics")
        }
    }
}

val mockitoAgent = configurations.create("mockitoAgent")

// DiscordSRV publishes a full plugin JAR. Its bundled libraries/resources
// must not enter PunisherX's shared unit-test runtime classpath.
val discordSrvTestApi = configurations.create("discordSrvTestApi") {
    isCanBeConsumed = false
    isTransitive = false
}

val discordSrvTestApiJar = tasks.register<Jar>("discordSrvTestApiJar") {
    archiveBaseName.set("discordsrv-test-api")
    archiveVersion.set(libs.versions.discordsrv.get())
    destinationDirectory.set(layout.buildDirectory.dir("test-libs"))
    inputs.files(discordSrvTestApi)
    from({ discordSrvTestApi.files.map { zipTree(it) } }) {
        include(
            "github/scarsz/discordsrv/api/Subscribe.class",
            "github/scarsz/discordsrv/api/ListenerPriority.class",
            "github/scarsz/discordsrv/api/events/Event.class",
            "github/scarsz/discordsrv/api/events/GameEvent.class",
            "github/scarsz/discordsrv/api/events/GameChatMessagePreProcessEvent.class",
            // The event exposes DiscordSRV-owned Adventure types in its API.
            "github/scarsz/discordsrv/dependencies/kyori/**"
        )
    }
}

dependencies {
    compileOnly(libs.spigot.api)
    implementation(libs.libby.bukkit)

    compileOnly(libs.syntaxdb.core) {
        exclude(group = "org.slf4j", module = "slf4j-api")
    }
    compileOnly(libs.messagehandler.spigot)
    compileOnly(libs.syntaxcore)

    compileOnly(libs.aether.api)
    compileOnly(libs.snakeyaml)
    compileOnly(libs.gson)
    compileOnly(libs.geoip)
    compileOnly(libs.ant)
    compileOnly(libs.boosted.yaml)
    compileOnly(libs.triumph.gui) { isTransitive = false }

    compileOnly(libs.caffeine)
    compileOnly(libs.adventure.nbt)
    compileOnly(libs.adventure.platform.api) { isTransitive = false }
    compileOnly(libs.adventure.platform.bukkit) { isTransitive = false }
    compileOnly(libs.adventure.platform.facet) { isTransitive = false }
    compileOnly(libs.adventure.bungee) { isTransitive = false }
    compileOnly(libs.adventure.json)
    compileOnly(libs.adventure.gson)
    compileOnly(libs.kyori.option)

    compileOnly(libs.luckperms.api)
    compileOnly(libs.placeholderapi)
    compileOnly(libs.miniplaceholders.kotlin)
    compileOnly(libs.vault.api)
    compileOnly(libs.vault.unlocked.api)
    compileOnly(libs.essentialsx.spawn) {
        isTransitive = false
    }
    compileOnly(libs.dscbridge.api)
    compileOnly(libs.discordsrv) { isTransitive = false }
    testCompileOnly(libs.discordsrv) { isTransitive = false }
    add(discordSrvTestApi.name, libs.discordsrv)
    testRuntimeOnly(files(discordSrvTestApiJar))
    compileOnly(libs.faststats.bukkit)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.syntaxdb)
    testImplementation(libs.spigot.api)
    testImplementation(libs.adventure.gson) { exclude(group = "net.kyori", module = "adventure-api") }
    testImplementation(libs.messagehandler.spigot)
    testImplementation(libs.syntaxcore) { isTransitive = false }
    testImplementation(libs.caffeine)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.inline)
    testImplementation(libs.mockito.kotlin)
    mockitoAgent(libs.byte.buddy.agent) { isTransitive = false }
}

extensions.configure<KotlinJvmProjectExtension> {
    jvmToolchain(21)
}

val runtimeLibraryVersions = mapOf(
    "kotlinVersion" to libs.versions.kotlin.get(),
    "syntaxcoreVersion" to libs.versions.syntaxcore.get(),
    "syntaxdbVersion" to libs.versions.syntaxdb.get(),
    "hikariVersion" to libs.versions.hikari.get(),
    "mysqlVersion" to libs.versions.mysql.get(),
    "postgresqlVersion" to libs.versions.postgresql.get(),
    "mssqlVersion" to libs.versions.mssql.get(),
    "sqliteVersion" to libs.versions.sqlite.get(),
    "protobufVersion" to libs.versions.protobuf.get(),
    "aetherVersion" to libs.versions.aether.get(),
    "snakeyamlVersion" to libs.versions.snakeyaml.get(),
    "gsonVersion" to libs.versions.gson.get(),
    "caffeineVersion" to libs.versions.caffeine.get(),
    "adventureVersion" to libs.versions.adventure.core.get(),
    "adventurePlatformVersion" to libs.versions.adventure.platform.get(),
    "optionVersion" to libs.versions.kyori.option.get(),
    "triumphGuiVersion" to libs.versions.triumph.gui.get(),
    "geoipVersion" to libs.versions.geoip.get(),
    "antVersion" to libs.versions.ant.get(),
    "faststatsVersion" to libs.versions.faststats.get(),
    "messagehandlerVersion" to libs.versions.messagehandler.get(),
)

tasks.processResources {
    // Default roles.yml (catalog templates), written next to the catalog by the Paper module.
    from(project(":punisherx-paper").tasks.named("generatePermissionCatalog", pl.syntaxdevteam.gradle.catalog.GeneratePermissionCatalog::class.java).flatMap { it.resources })
    val props = mapOf(
        "version" to version,
        "description" to project.description
    )
    inputs.properties(props + runtimeLibraryVersions)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand(props)
    }
    filesMatching("spigot-libraries.yml") {
        expand(runtimeLibraryVersions)
    }
}

tasks.test {
    useJUnitPlatform()
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    jvmArgs("-javaagent:${mockitoAgent.singleFile}")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.named<ShadowJar>("shadowJar") {
    archiveBaseName.set("PunisherX-Spigot")
    archiveClassifier.set("")
    archiveVersion.set(project.version.toString())

    duplicatesStrategy = DuplicatesStrategy.EXCLUDE

    // Libby supplies Kotlin before the Kotlin entry point initializes.
    dependencies {
        exclude(dependency("org.jetbrains.kotlin:kotlin-stdlib"))
        exclude(dependency("org.jetbrains.kotlin:kotlin-stdlib-jdk7"))
        exclude(dependency("org.jetbrains.kotlin:kotlin-stdlib-jdk8"))
    }

    mergeServiceFiles()

    filesMatching("META-INF/services/**") {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }

    filesMatching("META-INF/*.kotlin_module") {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }

    relocate(
        "net.byteflux.libby",
        "pl.syntaxdevteam.punisher.libs.libby"
    )


}
publishing {
    publications {
        create<MavenPublication>("punisherx") {
            artifact(tasks.named("shadowJar").get()) {
                classifier = null
            }
            pom {
                name.set("punisherx")
                description.set(project.description)
                url.set("https://github.com/SyntaxDevTeam/PunisherX")
                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://opensource.org/licenses/MIT")
                    }
                }
                developers {
                    developer {
                        id.set("WieszczY85")
                        name.set("WieszczY")
                    }
                }
            }
        }
    }
    repositories {
        maven {
            name = "Nexus"
            val releasesRepoUrl = uri("https://nexus.syntaxdevteam.pl/repository/maven-releases/")
            val snapshotsRepoUrl = uri("https://nexus.syntaxdevteam.pl/repository/maven-snapshots/")
            url = if (version.toString().endsWith("SNAPSHOT")) snapshotsRepoUrl else releasesRepoUrl
            credentials {
                username = findProperty("nexusUser")
                    ?.toString()
                    ?.takeIf { it.isNotBlank() }
                    ?: System.getenv("NEXUS_USER")
                        ?.takeIf { it.isNotBlank() }

                password = findProperty("nexusPassword")
                    ?.toString()
                    ?.takeIf { it.isNotBlank() }
                    ?: System.getenv("NEXUS_PASSWORD")
                        ?.takeIf { it.isNotBlank() }
            }
        }
    }
}

tasks.withType<PublishToMavenRepository>().configureEach {
    if (repository.name == "Nexus") {
        doFirst {
            val nexusCredentials = repository.credentials
            if (nexusCredentials.username.isNullOrBlank() || nexusCredentials.password.isNullOrBlank()) {
                throw GradleException(
                    "Brak danych do publikacji w Nexus: ustaw 'nexusUser' i 'nexusPassword' " +
                        "w gradle.properties lub zmienne srodowiskowe NEXUS_USER i NEXUS_PASSWORD"
                )
            }
        }
    }
}

plugindeployer {
    paper { dir = "/home/debian/server/Paper/26.2/plugins" } //ostatnia wersja dla Paper
    folia { dir = "/home/debian/server/Folia/26.2/plugins" } //ostatnia wersja dla Folia
    spigot { dir = "/home/debian/server/Spigot/26.2/plugins" } //ostatnia wersja dla Spigot
}
