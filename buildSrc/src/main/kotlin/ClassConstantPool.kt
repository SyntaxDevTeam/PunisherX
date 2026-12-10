import java.io.ByteArrayInputStream
import java.io.DataInputStream

/**
 * Minimal reader of the constant pool of a JVM class file (JVMS §4.4).
 *
 * Every type, method descriptor, signature and string literal a class uses is a `CONSTANT_Utf8` entry,
 * so the UTF-8 entries are enough to find which packages a class references.
 */
object ClassConstantPool {

    private const val CLASS_MAGIC = 0xCAFEBABE.toInt()

    /** Returns all `CONSTANT_Utf8` entries of [classFile]. */
    fun utf8Entries(classFile: ByteArray): List<String> {
        val input = DataInputStream(ByteArrayInputStream(classFile))
        require(input.readInt() == CLASS_MAGIC) { "Not a class file" }
        input.readUnsignedShort() // minor version
        input.readUnsignedShort() // major version
        val count = input.readUnsignedShort()
        val entries = mutableListOf<String>()
        var index = 1
        while (index < count) {
            when (val tag = input.readUnsignedByte()) {
                1 -> entries += input.readUTF()
                // Integer, Float, Fieldref, Methodref, InterfaceMethodref, NameAndType, Dynamic, InvokeDynamic.
                3, 4, 9, 10, 11, 12, 17, 18 -> input.skipFully(4)
                // Long and Double take two pool slots.
                5, 6 -> {
                    input.skipFully(8)
                    index++
                }
                // Class, String, MethodType, Module, Package.
                7, 8, 16, 19, 20 -> input.skipFully(2)
                // MethodHandle.
                15 -> input.skipFully(3)
                else -> throw IllegalArgumentException("Unknown constant pool tag $tag at index $index")
            }
            index++
        }
        return entries
    }

    /**
     * Returns the [forbiddenPackages] (internal form, e.g. `org/bukkit/`) that [classFile] references,
     * either as a type (internal form) or as a dotted name in a string literal.
     */
    fun forbiddenReferences(classFile: ByteArray, forbiddenPackages: List<String>): Set<String> {
        val dotted = forbiddenPackages.associateWith { it.replace('/', '.') }
        return utf8Entries(classFile).flatMapTo(sortedSetOf()) { entry ->
            forbiddenPackages.filter { entry.contains(it) || entry.contains(dotted.getValue(it)) }
        }
    }

    private fun DataInputStream.skipFully(bytes: Int) {
        readNBytes(bytes).also { check(it.size == bytes) { "Truncated class file" } }
    }
}
