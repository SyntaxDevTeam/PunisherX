plugins {
    `kotlin-dsl`
}

dependencies {
    // One Kotlin Gradle plugin for the whole build: the convention plugins and the 1.x server modules use it.
    implementation(libs.kotlin.gradle.plugin)
}
