// The single implementation of PunisherX use cases. Platforms and storage plug in through ports.
plugins {
    id("punisherx.kotlin-module")
}

description = "PunisherX moderation core."

dependencies {
    api(project(":punisherx-common"))
}
