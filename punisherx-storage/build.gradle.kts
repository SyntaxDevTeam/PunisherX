// Storage adapter: implements the core persistence port over SyntaxDB (decision SK1-14). No platform classes.
plugins {
    id("punisherx.kotlin-module")
}

description = "PunisherX storage adapter over SyntaxDB."

repositories {
    maven("https://nexus.syntaxdevteam.pl/repository/maven-releases/")
    maven("https://nexus.syntaxdevteam.pl/repository/maven-snapshots/")
}

dependencies {
    api(project(":punisherx-api"))
    api(project(":punisherx-core"))

    // Platform modules download SyntaxDB at runtime (Libby), so it is not bundled and not exported.
    compileOnly(libs.syntaxdb.core) {
        exclude(group = "org.slf4j", module = "slf4j-api")
    }

    testImplementation(testFixtures(project(":punisherx-core")))
    testImplementation(libs.syntaxdb)
    testImplementation(libs.sqlite.jdbc)
}
