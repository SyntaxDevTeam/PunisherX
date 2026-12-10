import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Fails when a shared module crosses the platform boundary (decision SK1-13):
 * its classes (main, test fixtures and tests) reference a platform package, or one of its classpaths
 * resolves a platform library or a project the module may not depend on.
 */
abstract class VerifyPlatformBoundary : DefaultTask() {

    /** Path of the checked module, e.g. `:punisherx-core`. */
    @get:Input
    abstract val modulePath: Property<String>

    /** Compiled classes of every source set of the module. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val classes: ConfigurableFileCollection

    @get:Input
    abstract val forbiddenPackages: ListProperty<String>

    @get:Input
    abstract val forbiddenDependencies: ListProperty<String>

    @get:Input
    abstract val allowedProjectDependencies: SetProperty<String>

    /** Components resolved on the checked classpaths, as produced by [PlatformBoundary.describeDependencies]. */
    @get:Input
    abstract val resolvedDependencies: ListProperty<String>

    @TaskAction
    fun verify() {
        val packages = forbiddenPackages.get()
        val classViolations = classes.asFileTree.matching { include("**/*.class") }.visitedClassFiles()
            .mapNotNull { (path, bytes) ->
                ClassConstantPool.forbiddenReferences(bytes, packages)
                    .takeIf { it.isNotEmpty() }
                    ?.let { "$path -> ${it.joinToString()}" }
            }
        val dependencyViolations = PlatformBoundary.dependencyViolations(
            ownPath = modulePath.get(),
            dependencies = resolvedDependencies.get(),
            allowedProjects = allowedProjectDependencies.get(),
            forbidden = forbiddenDependencies.get(),
        )
        if (classViolations.isEmpty() && dependencyViolations.isEmpty()) return

        val report = buildString {
            appendLine("${modulePath.get()} crosses the platform boundary (strategy §3, decision SK1-13).")
            if (classViolations.isNotEmpty()) {
                appendLine("Classes referencing platform packages:")
                classViolations.sorted().forEach { appendLine("  $it") }
            }
            if (dependencyViolations.isNotEmpty()) {
                appendLine("Forbidden dependencies:")
                dependencyViolations.sorted().forEach { appendLine("  $it") }
            }
            append("Platform code belongs to adapter modules; shared modules use ports instead.")
        }
        throw GradleException(report)
    }

    private fun org.gradle.api.file.FileTree.visitedClassFiles(): List<Pair<String, ByteArray>> {
        val result = mutableListOf<Pair<String, ByteArray>>()
        visit {
            if (!isDirectory) result += relativePath.pathString to file.readBytes()
        }
        return result
    }
}
