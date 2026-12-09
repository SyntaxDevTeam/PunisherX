plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.snakeyaml)
}

gradlePlugin {
    plugins {
        register("permissionCatalog") {
            id = "pl.syntaxdevteam.permission-catalog"
            implementationClass = "pl.syntaxdevteam.gradle.catalog.PermissionCatalogPlugin"
        }
    }
}
