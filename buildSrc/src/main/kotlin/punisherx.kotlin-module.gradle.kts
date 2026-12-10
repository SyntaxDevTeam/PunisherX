// Shared build rules for the platform-independent PunisherX 2.0 modules (api, common, core and later storage).
// Group and version come from the root project, so every artifact carries one product version.

plugins {
    id("org.jetbrains.kotlin.jvm")
}

/** Bytecode level of the shared modules (decision P-02): artifacts built from them must run on Java 21. */
val sharedJavaRelease = 21

repositories {
    mavenCentral()
}

kotlin {
    jvmToolchain(sharedJavaRelease)
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    testImplementation(kotlin("test"))
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}

val verifyBytecodeLevel = tasks.register<VerifyBytecodeLevel>("verifyBytecodeLevel") {
    group = "verification"
    description = "Checks that main classes run on Java $sharedJavaRelease"
    classes.from(sourceSets.named("main").map { it.output.classesDirs })
    maxJavaRelease.set(sharedJavaRelease)
}

tasks.named("check") {
    dependsOn(verifyBytecodeLevel)
}
