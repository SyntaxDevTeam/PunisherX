// Shared internal models, identifiers, validation and message keys. No platform and no moderation decisions.
plugins {
    id("punisherx.kotlin-module")
}

description = "PunisherX shared internal models and helpers."

dependencies {
    // Common may use public models, but never copies them; the API owns every public model.
    api(project(":punisherx-api"))
}
