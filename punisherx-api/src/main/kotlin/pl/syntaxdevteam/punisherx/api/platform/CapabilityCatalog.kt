package pl.syntaxdevteam.punisherx.api.platform

import java.util.Collections
import java.util.EnumMap

/**
 * Features whose availability depends on the platform PunisherX runs on. Commands, views and integrations
 * ask the catalog instead of checking platform names or versions.
 */
public enum class PlatformCapability {
    /** Commands registered as a native Brigadier tree (typed arguments and suggestions). */
    NATIVE_BRIGADIER,

    /** Paper dialogs (Paper 1.21.7 and newer). */
    DIALOGS,

    /** Inventory-based GUI views. */
    INVENTORY_GUI,

    /** World effects such as the jail teleport (backend servers only). */
    WORLD_EFFECTS,

    /** Region-threaded scheduling (Folia); tasks must run on the thread owning the entity or region. */
    REGION_THREADING,

    /** Login decisions made asynchronously, before the player joins, without blocking the main thread. */
    ASYNC_LOGIN_CHECK,

    /** MUTE blocks public chat messages. */
    MUTE_CHAT,

    /** MUTE blocks the configured commands. */
    MUTE_COMMANDS,

    /** MUTE blocks private messages handled by the platform. */
    MUTE_PRIVATE_MESSAGES,
}

/** How far a platform supports a capability. */
public enum class CapabilitySupport {
    /** Works fully, confirmed by tests on the platform. */
    SUPPORTED,

    /** Works in part; the documentation of the platform describes the limits. */
    LIMITED,

    /** Not available. */
    UNSUPPORTED,
}

/**
 * Capabilities of the running platform, filled by the platform adapter at startup.
 *
 * A capability the adapter did not declare is [CapabilitySupport.UNSUPPORTED]: nothing is assumed to work
 * until the adapter states it.
 */
public class CapabilityCatalog private constructor(entries: Map<PlatformCapability, CapabilitySupport>) {

    private val entries: Map<PlatformCapability, CapabilitySupport> =
        Collections.unmodifiableMap(EnumMap<PlatformCapability, CapabilitySupport>(PlatformCapability::class.java).apply { putAll(entries) })

    /** Returns the support level of [capability]. */
    public fun support(capability: PlatformCapability): CapabilitySupport = entries[capability] ?: CapabilitySupport.UNSUPPORTED

    /** Returns `true` when [capability] is supported fully or in part. */
    public fun isAvailable(capability: PlatformCapability): Boolean = support(capability) != CapabilitySupport.UNSUPPORTED

    /** Capabilities the adapter declared, with their support level. */
    public fun declared(): Map<PlatformCapability, CapabilitySupport> = entries

    override fun equals(other: Any?): Boolean = other is CapabilityCatalog && other.entries == entries

    override fun hashCode(): Int = entries.hashCode()

    override fun toString(): String = "CapabilityCatalog($entries)"

    /** Collects capability declarations of an adapter; each capability may be declared once. */
    public class Builder internal constructor() {

        private val entries = EnumMap<PlatformCapability, CapabilitySupport>(PlatformCapability::class.java)

        /**
         * Declares the support level of [capability].
         *
         * @throws IllegalStateException when [capability] was already declared.
         */
        public fun declare(capability: PlatformCapability, support: CapabilitySupport): Builder {
            check(capability !in entries) { "Capability $capability is already declared as ${entries[capability]}" }
            entries[capability] = support
            return this
        }

        /** Returns the catalog with the declared capabilities. */
        public fun build(): CapabilityCatalog = CapabilityCatalog(entries)
    }

    public companion object {

        /** Returns a new builder. */
        @JvmStatic
        public fun builder(): Builder = Builder()
    }
}
