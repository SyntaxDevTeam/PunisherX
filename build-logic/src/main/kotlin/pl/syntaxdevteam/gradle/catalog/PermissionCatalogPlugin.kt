package pl.syntaxdevteam.gradle.catalog

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * `pl.syntaxdevteam.permission-catalog`: writes build/catalog/permissions.json for the role
 * generator on SyntaxDevTeam.pl and fails `check` when the catalog and the plugin disagree.
 *
 * ```
 * permissionCatalog {
 *     pluginName.set("PunisherX")
 *     namespace.set("punisherx")
 *     descriptor.set(file("src/main/resources/paper-plugin.yml"))
 *     metadata.set(file("src/main/catalog/permission-catalog.yml"))
 *     sources.from("src/main/kotlin")
 * }
 * ```
 * CI publishes the file: `POST /api/v2/builds/ci/<project>/permissions` (same token as the JAR).
 */
class PermissionCatalogPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("permissionCatalog", PermissionCatalogExtension::class.java)
        extension.pluginName.convention(project.name)
        extension.version.convention(project.provider { project.version.toString() })
        extension.output.convention(project.layout.buildDirectory.file("catalog/permissions.json"))

        val generate = project.tasks.register("generatePermissionCatalog", GeneratePermissionCatalog::class.java) {
            group = "build"
            description = "Writes the permission catalog (build/catalog/permissions.json) and checks it against the plugin."
            pluginName.set(extension.pluginName)
            namespace.set(extension.namespace)
            pluginVersion.set(extension.version)
            descriptor.set(extension.descriptor)
            metadata.set(extension.metadata)
            sources.from(extension.sources)
            output.set(extension.output)
            baseDirectory.set(project.rootProject.layout.projectDirectory)
        }
        project.plugins.withId("base") { project.tasks.named("check") { dependsOn(generate) } }
    }
}

abstract class PermissionCatalogExtension {
    abstract val pluginName: Property<String>
    abstract val namespace: Property<String>
    abstract val version: Property<String>
    abstract val descriptor: RegularFileProperty
    abstract val metadata: RegularFileProperty
    abstract val sources: ConfigurableFileCollection
    abstract val output: RegularFileProperty
}

@CacheableTask
abstract class GeneratePermissionCatalog : DefaultTask() {
    @get:Input abstract val pluginName: Property<String>
    @get:Input abstract val namespace: Property<String>
    @get:Input abstract val pluginVersion: Property<String>
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE) abstract val descriptor: RegularFileProperty
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE) abstract val metadata: RegularFileProperty
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val sources: ConfigurableFileCollection
    @get:OutputFile abstract val output: RegularFileProperty
    /** Only for readable paths in messages. */
    @get:Internal abstract val baseDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val root = baseDirectory.get().asFile.toPath()
        val texts = sources.asFileTree.matching { include("**/*.kt", "**/*.java") }.files.sorted()
            .associate { root.relativize(it.toPath()).toString() to it.readText() }
        val result = CatalogBuilder(pluginName.get(), namespace.get(), pluginVersion.get())
            .build(descriptor.get().asFile.readText(), metadata.get().asFile.readText(), texts)
        if (result.errors.isNotEmpty()) {
            throw GradleException(
                "The permission catalog does not match the plugin (${result.errors.size}):\n" +
                    result.errors.joinToString("\n") { "  - $it" } +
                    "\nFix ${root.relativize(metadata.get().asFile.toPath())} or the plugin descriptor.",
            )
        }
        val file = output.get().asFile
        file.parentFile.mkdirs()
        file.writeText(Json.write(result.catalog) + "\n")
        logger.lifecycle("Permission catalog: ${result.permissions} permissions -> ${root.relativize(file.toPath())}")
    }
}
