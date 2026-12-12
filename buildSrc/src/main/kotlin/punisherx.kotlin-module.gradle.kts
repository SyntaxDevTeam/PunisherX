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

// Platform boundary (strategy §3, quality gate §7, decision SK1-13): no Bukkit, Paper, Spigot, Folia, Velocity,
// BungeeCord or Adventure in shared modules, and only dependencies towards more stable layers.
// Captured here: inside the task configuration `path` would be the task path.
val boundaryModulePath: String = path
val boundaryProjectRule = PlatformBoundary.allowedProjectDependencies[boundaryModulePath]
    ?: throw GradleException(
        "$boundaryModulePath applies punisherx.kotlin-module but has no rule in PlatformBoundary.allowedProjectDependencies"
    )

val verifyPlatformBoundary = tasks.register<VerifyPlatformBoundary>("verifyPlatformBoundary") {
    group = "verification"
    description = "Checks that the module references no platform classes and depends only on allowed modules"
    modulePath.set(boundaryModulePath)
    forbiddenPackages.set(PlatformBoundary.forbiddenPackages)
    forbiddenDependencies.set(PlatformBoundary.forbiddenDependencies)
    allowedProjectDependencies.set(boundaryProjectRule)
}

// Every source set counts, including test fixtures that other modules reuse and plain tests:
// shared modules must build and test without a Minecraft environment (strategy §6, Stage I).
sourceSets.configureEach {
    val sourceSet = this
    verifyPlatformBoundary.configure {
        classes.from(sourceSet.output.classesDirs)
        listOf(sourceSet.compileClasspathConfigurationName, sourceSet.runtimeClasspathConfigurationName)
            .forEach { configurationName ->
                resolvedDependencies.addAll(
                    configurations.named(configurationName)
                        .flatMap { it.incoming.resolutionResult.rootComponent }
                        .map(PlatformBoundary::describeDependencies)
                )
            }
    }
}

tasks.named("check") {
    dependsOn(verifyBytecodeLevel, verifyPlatformBoundary)
}
