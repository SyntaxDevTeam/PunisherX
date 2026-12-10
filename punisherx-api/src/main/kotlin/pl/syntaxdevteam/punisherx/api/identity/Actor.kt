package pl.syntaxdevteam.punisherx.api.identity

/**
 * Who performs an operation (the executor recorded in history and audit).
 *
 * The console and automatic actions are separate kinds and never pretend to be a player UUID.
 */
public sealed class Actor {

    /** A player acting from the game, identified by account; [name] is the nickname at the time of the operation. */
    public class Player(
        /** Account of the player. */
        public val id: PlayerId,
        /** Nickname shown in messages and history; not an identifier. */
        public val name: String,
    ) : Actor() {

        init {
            require(name.isNotBlank()) { "Player actor name must not be blank" }
        }

        override fun equals(other: Any?): Boolean = other is Player && other.id == id && other.name == name

        override fun hashCode(): Int = 31 * id.hashCode() + name.hashCode()

        override fun toString(): String = "Player($name, $id)"
    }

    /** The server or proxy console. */
    public object Console : Actor() {
        override fun toString(): String = "Console"
    }

    /**
     * An action PunisherX performs by itself, for example template escalation; [component] names its source
     * in history (lowercase identifier).
     */
    public class Automatic(
        /** Source of the automatic action, for example `warn-escalation`. */
        public val component: String,
    ) : Actor() {

        init {
            require(IDENTIFIER.matches(component)) { "Automatic actor component must be a lowercase identifier: '$component'" }
        }

        override fun equals(other: Any?): Boolean = other is Automatic && other.component == component

        override fun hashCode(): Int = component.hashCode()

        override fun toString(): String = "Automatic($component)"
    }

    /** Another plugin calling the PunisherX API; [pluginName] is the name it registered with the platform. */
    public class Integration(
        /** Name of the calling plugin. */
        public val pluginName: String,
    ) : Actor() {

        init {
            require(pluginName.isNotBlank()) { "Integration actor plugin name must not be blank" }
        }

        override fun equals(other: Any?): Boolean = other is Integration && other.pluginName == pluginName

        override fun hashCode(): Int = pluginName.hashCode()

        override fun toString(): String = "Integration($pluginName)"
    }

    private companion object {
        val IDENTIFIER = Regex("[a-z0-9][a-z0-9_.-]{0,63}")
    }
}
