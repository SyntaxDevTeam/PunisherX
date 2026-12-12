// First Paper start-up point of PunisherX 2.0 (decision SK1-15). Assembles core, storage and the Paper adapter;
// it shares no code with the 1.x plugin in :punisherx-paper, which stays the shipped product until the migration.
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    kotlin("jvm")
    id("com.gradleup.shadow")
}

description = "PunisherX 2.0 Paper start-up point (skeleton)."

kotlin {
    jvmToolchain(21)
    compilerOptions { allWarningsAsErrors.set(true) }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://nexus.syntaxdevteam.pl/repository/maven-releases/")
    maven("https://nexus.syntaxdevteam.pl/repository/maven-snapshots/")
}

dependencies {
    implementation(project(":punisherx-api"))
    implementation(project(":punisherx-common"))
    implementation(project(":punisherx-core"))
    implementation(project(":punisherx-storage"))

    // Provided by the server or downloaded by the plugin loader (resource punisherx-libraries.txt).
    compileOnly(libs.paper.api)
    compileOnly(libs.kotlin.stdlib)
    compileOnly(libs.aether.api)
    compileOnly(libs.syntaxdb.core) {
        exclude(group = "org.slf4j", module = "slf4j-api")
    }

    testImplementation(kotlin("test"))
    testImplementation(libs.paper.api)
    testImplementation(testFixtures(project(":punisherx-core")))
}

// Versions of the downloaded libraries come from the version catalog: one place to change them.
val runtimeLibraries = listOf(libs.kotlin.stdlib, libs.syntaxdb.core, libs.hikari, libs.sqlite.jdbc)
    .map { provider -> provider.get().let { "${it.module.group}:${it.module.name}:${it.versionConstraint.requiredVersion}" } }

tasks.processResources {
    val coordinates = runtimeLibraries.joinToString("\n")
    inputs.property("coordinates", coordinates)
    filesMatching("paper-plugin.yml") { expand("version" to project.version.toString()) }
    doLast {
        destinationDir.resolve("punisherx-libraries.txt").writeText(coordinates + "\n")
    }
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }

tasks.named<ShadowJar>("shadowJar") {
    archiveBaseName.set("PunisherX-Next-Paper")
    archiveClassifier.set("")
    // Kotlin and database libraries are downloaded, never bundled (they would clash with other plugins).
    dependencies {
        exclude(dependency("org.jetbrains.kotlin:.*"))
        exclude(dependency("org.jetbrains:annotations"))
    }
}

// The shaded jar is the only artifact of this module.
tasks.jar { archiveClassifier.set("plain") }

tasks.named("assemble") { dependsOn(tasks.named("shadowJar")) }
