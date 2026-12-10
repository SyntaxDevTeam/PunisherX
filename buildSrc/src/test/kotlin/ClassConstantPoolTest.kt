import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ClassConstantPoolTest {

    @Test
    fun `reads utf8 entries across every constant kind including two-slot constants`() {
        val entries = ClassConstantPool.utf8Entries(syntheticClass())

        assertEquals(
            listOf(
                "pl/example/Sample",
                "Lorg/bukkit/entity/Player;",
                "com.velocitypowered.api.proxy.ProxyServer",
                "java/lang/Object",
                "after every other kind",
            ),
            entries,
        )
    }

    @Test
    fun `finds platform types and dotted names in string literals`() {
        val found = ClassConstantPool.forbiddenReferences(syntheticClass(), PlatformBoundary.forbiddenPackages)

        assertEquals(setOf("com/velocitypowered/", "org/bukkit/"), found)
    }

    @Test
    fun `finds nothing in a class without platform references`() {
        val found = ClassConstantPool.forbiddenReferences(
            syntheticClass(platformFree = true),
            PlatformBoundary.forbiddenPackages,
        )

        assertTrue(found.isEmpty())
    }

    @Test
    fun `parses real JDK classes that use every modern constant kind`() {
        listOf("java/lang/String.class", "java/lang/invoke/MethodHandles.class", "java/util/stream/Collectors.class")
            .forEach { resource ->
                val bytes = ClassLoader.getSystemResourceAsStream(resource)!!.use { it.readBytes() }

                val entries = ClassConstantPool.utf8Entries(bytes)

                assertContains(entries, "java/lang/Object", "constant pool of $resource")
                assertTrue(ClassConstantPool.forbiddenReferences(bytes, PlatformBoundary.forbiddenPackages).isEmpty())
            }
    }

    @Test
    fun `parses classes compiled by Kotlin`() {
        val bytes = ClassConstantPool::class.java.getResourceAsStream("/ClassConstantPool.class")!!.use { it.readBytes() }

        assertContains(ClassConstantPool.utf8Entries(bytes), "java/io/DataInputStream")
    }

    @Test
    fun `rejects files that are not class files`() {
        assertFailsWith<IllegalArgumentException> { ClassConstantPool.utf8Entries(byteArrayOf(1, 2, 3, 4, 0, 0, 0, 0)) }
    }

    @Test
    fun `rejects unknown constant kinds instead of skipping them`() {
        val bytes = classFile(poolCount = 2) { writeByte(2) }

        assertFailsWith<IllegalArgumentException> { ClassConstantPool.utf8Entries(bytes) }
    }

    /** A class file whose constant pool mixes every kind of entry with platform references. */
    private fun syntheticClass(platformFree: Boolean = false): ByteArray = classFile(poolCount = 15) {
        utf8("pl/example/Sample") // #1
        writeByte(7); writeShort(1) // #2 Class
        writeByte(5); writeLong(42) // #3-#4 Long
        utf8(if (platformFree) "Ljava/util/UUID;" else "Lorg/bukkit/entity/Player;") // #5
        writeByte(8); writeShort(7) // #6 String
        utf8(if (platformFree) "java.util.UUID" else "com.velocitypowered.api.proxy.ProxyServer") // #7
        writeByte(6); writeDouble(1.5) // #8-#9 Double
        utf8("java/lang/Object") // #10
        writeByte(15); writeByte(6); writeShort(2) // #11 MethodHandle
        writeByte(18); writeShort(0); writeShort(2) // #12 InvokeDynamic
        writeByte(3); writeInt(7) // #13 Integer
        utf8("after every other kind") // #14
    }

    private fun classFile(poolCount: Int, pool: DataOutputStream.() -> Unit): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(0xCAFEBABE.toInt())
            out.writeShort(0)
            out.writeShort(65)
            out.writeShort(poolCount)
            out.pool()
        }
        return bytes.toByteArray()
    }

    private fun DataOutputStream.utf8(value: String) {
        writeByte(1)
        writeUTF(value)
    }
}
