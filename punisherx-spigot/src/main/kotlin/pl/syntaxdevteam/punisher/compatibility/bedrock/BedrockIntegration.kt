package pl.syntaxdevteam.punisher.compatibility.bedrock

import org.bukkit.plugin.Plugin
import java.util.UUID

/** Client capabilities only. The server remains the sole authority for the account UUID. */
internal class BedrockIntegration(
    private val detectors: List<(UUID) -> Boolean> = emptyList(),
    private val senders: List<FormSender> = emptyList(),
    val links: LinkedAccounts = LinkedAccounts(),
) {
    val sessions = FormSessions()

    fun send(id: UUID, form: NativeForm, reply: (Runnable?) -> Unit): Boolean =
        senders.any { sender ->
            try {
                sender.send(id, form, reply)
            } catch (_: ReflectiveOperationException) {
                false
            } catch (_: LinkageError) {
                false
            } catch (_: RuntimeException) {
                false
            }
        }

    fun isBedrock(uuid: UUID): Boolean = detectors.any { detector ->
        try {
            detector(uuid)
        } catch (_: ReflectiveOperationException) {
            false
        } catch (_: LinkageError) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }

    companion object {
        fun load(plugin: Plugin, trustedIdentity: Boolean): BedrockIntegration {
            val root = "integration.bedrock"
            if (!plugin.config.getBoolean("$root.enabled", true)) return BedrockIntegration()
            val synchronize = plugin.config.getBoolean("$root.linked-accounts.synchronize-punishments", false)
            var links: LinkedAccounts? = null
            val senders = mutableListOf<FormSender>()
            val detectors = mutableListOf<(UUID) -> Boolean>()
            fun register(name: String, key: String, api: String, accessor: String, method: String) {
                if (!plugin.config.getBoolean("$root.$key.enabled", true)) return
                val provider = plugin.server.pluginManager.getPlugin(name) ?: return
                try {
                    val type = provider.javaClass.classLoader.loadClass(api)
                    val detect = bind(type, accessor, method)
                    detectors.add { uuid -> provider.isEnabled && detect(uuid) }
                    if (key == "floodgate" && synchronize && trustedIdentity) {
                        try {
                            val source = FloodgateLinks(type) { provider.isEnabled }
                            links = LinkedAccounts(source::originalId) { plugin.logger.warning(it) }
                        } catch (error: ReflectiveOperationException) {
                            plugin.logger.warning("Cannot bind Floodgate linked accounts: ${error.message}")
                        } catch (error: LinkageError) {
                            plugin.logger.warning("Incompatible Floodgate link API: ${error.message}")
                        }
                    }
                    if (plugin.config.getBoolean("$root.forms.enabled", true)) {
                        val sender = CumulusSender(type, accessor)
                        senders.add(FormSender { id, form, reply ->
                            provider.isEnabled && detect(id) && sender.send(id, form, reply)
                        })
                    }
                } catch (error: ReflectiveOperationException) {
                    plugin.logger.warning("Cannot bind $name API: ${error.message}")
                } catch (error: LinkageError) {
                    plugin.logger.warning("Incompatible $name API: ${error.message}")
                }
            }
            register("floodgate", "floodgate", "org.geysermc.floodgate.api.FloodgateApi", "getInstance", "isFloodgatePlayer")
            register("Geyser-Spigot", "geyser", "org.geysermc.geyser.api.GeyserApi", "api", "isBedrockPlayer")
            if (synchronize && links == null) {
                plugin.logger.warning("Linked punishments require local Floodgate and online or trusted-proxy identities. Synchronization is inactive.")
            }
            return BedrockIntegration(detectors, senders, links ?: LinkedAccounts())
        }

        // Resolve optional API methods once. Obtain the current instance after the provider has enabled.
        internal fun bind(type: Class<*>, accessor: String, method: String): (UUID) -> Boolean {
            val instance = type.getMethod(accessor)
            val check = type.getMethod(method, UUID::class.java)
            if (!java.lang.reflect.Modifier.isStatic(instance.modifiers) || check.returnType != java.lang.Boolean.TYPE) {
                throw NoSuchMethodException("Unexpected API signature for $method")
            }
            return { uuid -> instance.invoke(null)?.let { check.invoke(it, uuid) == true } ?: false }
        }
    }
}
