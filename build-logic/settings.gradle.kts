// Build logic shared by the PunisherX modules. permission-catalog has no PunisherX code in it,
// so it can move to the SyntaxDevTeam Nexus as is once a second plugin uses it.
dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
