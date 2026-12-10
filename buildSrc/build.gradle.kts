plugins {
    `kotlin-dsl`
}

dependencies {
    // One Kotlin Gradle plugin for the whole build: the convention plugins and the 1.x server modules use it.
    implementation(libs.kotlin.gradle.plugin)

    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}

// Gradle does not run buildSrc tests on its own. They run whenever the build logic is rebuilt and a failure
// stops the whole build, so a broken boundary check cannot silently let violations through (decision SK1-13).
// A finalizer, because the test classpath itself needs the jar.
tasks.named("jar") {
    finalizedBy(tasks.test)
}
