import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.DataInputStream

/**
 * Fails when a compiled class targets a newer Java than the module promises (decision P-02).
 *
 * The toolchain already sets the target; this check catches a module that overrides it later.
 */
abstract class VerifyBytecodeLevel : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val classes: ConfigurableFileCollection

    /** Highest allowed Java feature release, e.g. 21. */
    @get:Input
    abstract val maxJavaRelease: Property<Int>

    @TaskAction
    fun verify() {
        val maxMajor = maxJavaRelease.get() + CLASS_FILE_OFFSET
        val tooNew = classes.asFileTree.matching { include("**/*.class") }.files.mapNotNull { file ->
            val major = DataInputStream(file.inputStream().buffered()).use { input ->
                check(input.readInt() == CLASS_MAGIC) { "Not a class file: $file" }
                input.readUnsignedShort() // minor version
                input.readUnsignedShort()
            }
            if (major > maxMajor) "${file.name} (Java ${major - CLASS_FILE_OFFSET})" else null
        }
        if (tooNew.isNotEmpty()) {
            throw GradleException(
                "Classes target a Java newer than ${maxJavaRelease.get()}: ${tooNew.sorted().joinToString(", ")}"
            )
        }
    }

    private companion object {
        const val CLASS_MAGIC = 0xCAFEBABE.toInt()
        const val CLASS_FILE_OFFSET = 44
    }
}
