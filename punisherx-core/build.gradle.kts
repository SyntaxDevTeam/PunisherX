// The single implementation of PunisherX use cases. Platforms and storage plug in through ports.
plugins {
    id("punisherx.kotlin-module")
    // In-memory port fakes and port contract suites, reused by the tests of core, storage and adapters.
    `java-test-fixtures`
}

description = "PunisherX moderation core."

dependencies {
    api(project(":punisherx-common"))

    testFixturesApi(kotlin("test-junit5"))
}
