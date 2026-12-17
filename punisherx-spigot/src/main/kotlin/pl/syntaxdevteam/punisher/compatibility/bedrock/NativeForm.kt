package pl.syntaxdevteam.punisher.compatibility.bedrock

import java.util.UUID
import java.util.function.Consumer
import java.util.concurrent.ConcurrentHashMap

internal sealed class NativeForm(val title: String) {
    class Menu(title: String, val body: String, val buttons: List<String>, val select: (Int) -> Unit) : NativeForm(title)
    class Input(title: String, val fields: List<String>, val submit: (List<String>) -> Unit) : NativeForm(title)
    class Confirm(title: String, val body: String, val yes: String, val no: String, val accept: () -> Unit) : NativeForm(title)
}

/** A response belongs to one screen of one login. Consume it before running any action. */
internal class FormSessions {
    private val current = ConcurrentHashMap<UUID, Any>()
    fun begin(id: UUID): Any = Any().also { current[id] = it }
    fun consume(id: UUID, token: Any) = current.remove(id, token)
    fun close(id: UUID) { current.remove(id) }
}

internal fun interface FormSender {
    fun send(id: UUID, form: NativeForm, reply: (Runnable?) -> Unit): Boolean
}

/** Use the provider's own Cumulus classes, including when both plugins have separate loaders. */
internal class CumulusSender(private val api: Class<*>, accessor: String) : FormSender {
    private val instance = api.getMethod(accessor)
    private fun type(path: String) = api.classLoader.loadClass("org.geysermc.cumulus.$path")
    private val send = api.getMethod("sendForm", UUID::class.java, type("form.Form"))

    override fun send(id: UUID, form: NativeForm, reply: (Runnable?) -> Unit): Boolean {
        val kind = when (form) {
            is NativeForm.Menu -> "SimpleForm"
            is NativeForm.Input -> "CustomForm"
            is NativeForm.Confirm -> "ModalForm"
        }
        val builder = type("form.$kind").getMethod("builder").invoke(null)
        val methods = type("form.$kind\$Builder")
        val response = type("response.${kind}Response")
        fun text(method: String, value: String) {
            methods.getMethod(method, String::class.java).invoke(builder, value)
        }
        text("title", form.title)
        val decode: (Any) -> Runnable? = when (form) {
            is NativeForm.Menu -> {
                text("content", form.body)
                form.buttons.forEach { text("button", it) }
                val clicked = response.getMethod("clickedButtonId")
                fun(result: Any): Runnable? {
                    val index = clicked.invoke(result) as Int
                    return if (index in form.buttons.indices) Runnable { form.select(index) } else null
                }
            }
            is NativeForm.Input -> {
                form.fields.forEach { text("input", it) }
                val input = response.getMethod("asInput", Int::class.javaPrimitiveType)
                fun(result: Any): Runnable? {
                    val values = form.fields.indices.map { (input.invoke(result, it) as String).trim() }
                    return Runnable { form.submit(values) }
                }
            }
            is NativeForm.Confirm -> {
                text("content", form.body)
                text("button1", form.yes)
                text("button2", form.no)
                val first = response.getMethod("clickedFirst")
                fun(result: Any): Runnable? { return if (first.invoke(result) == true) Runnable { form.accept() } else null }
            }
        }
        methods.getMethod("validResultHandler", Consumer::class.java).invoke(builder, Consumer<Any> {
            reply(runCatching { decode(it) }.getOrNull())
        })
        methods.getMethod("closedOrInvalidResultHandler", Runnable::class.java).invoke(builder, Runnable { reply(null) })
        val built = methods.getMethod("build").invoke(builder)
        return send.invoke(instance.invoke(null) ?: return false, id, built) != false
    }
}
