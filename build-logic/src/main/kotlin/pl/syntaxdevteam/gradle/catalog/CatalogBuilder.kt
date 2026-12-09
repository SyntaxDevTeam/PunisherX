package pl.syntaxdevteam.gradle.catalog

import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor

/**
 * Builds the permission catalog (permissions.json, schema 2) read by the role generator on
 * SyntaxDevTeam.pl (miniPORTAL docs/ROLE_GENERATOR.md, section 3.1).
 *
 * Sources, so that nothing is kept twice:
 * - the plugin descriptor (plugin.yml / paper-plugin.yml): which permissions exist, their
 *   `default` and the English description;
 * - the catalog metadata file: category, Polish description, renamed nodes (`replaces`),
 *   `since` and the ready roles (templates).
 *
 * Every problem is collected, so one build lists all of them:
 * - a declared permission without category or Polish description;
 * - metadata for a permission the descriptor does not declare (stale entry);
 * - a permission node written in the source code that is neither declared nor a known old
 *   name (catches checks for permissions the server never registers);
 * - templates naming unknown permissions or roles.
 */
class CatalogBuilder(
    private val pluginName: String,
    private val namespace: String,
    private val version: String,
) {
    data class Result(val catalog: Map<String, Any>, val errors: List<String>, val permissions: Int)

    fun build(descriptorYaml: String, metadataYaml: String, sources: Map<String, String>): Result {
        val errors = mutableListOf<String>()
        val descriptor = load(descriptorYaml, "descriptor", errors)
        val metadata = load(metadataYaml, "metadata", errors)

        val declared = linkedMapOf<String, Map<*, *>>()
        val declaredWildcards = mutableListOf<String>()
        (descriptor["permissions"] as? Map<*, *>).orEmpty().forEach { (key, value) ->
            val node = key.toString()
            if (node.endsWith(".*")) declaredWildcards += node else declared[node] = value as? Map<*, *> ?: emptyMap<Any, Any>()
        }
        if (declared.isEmpty()) errors += "The plugin descriptor declares no permissions."

        val categories = (metadata["categories"] as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }
        val categoryIds = categories.mapNotNull { it["id"]?.toString() }.toSet()
        categories.forEach { category ->
            val id = category["id"]?.toString()
            if (id == null || !CATEGORY.matches(id)) errors += "Category id '$id' must match ${CATEGORY.pattern}."
            if (names(category["name"]).isEmpty()) errors += "Category '$id' needs name.pl and name.en."
        }
        val meta = (metadata["permissions"] as? Map<*, *>).orEmpty()
            .entries.associate { (key, value) -> key.toString() to (value as? Map<*, *> ?: emptyMap<Any, Any>()) }

        val permissions = mutableListOf<Map<String, Any>>()
        val replacedBy = linkedMapOf<String, String>()
        declared.forEach { (node, entry) ->
            if (!NODE.matches(node)) {
                errors += "Permission '$node' is not a valid node (${NODE.pattern})."
                return@forEach
            }
            if (!node.startsWith("$namespace.")) errors += "Permission '$node' is outside the namespace '$namespace'."
            val info = meta[node]
            if (info == null) {
                errors += "Permission '$node' has no entry in the catalog metadata (category and pl description)."
                return@forEach
            }
            val category = info["category"]?.toString()
            if (category == null || category !in categoryIds) errors += "Permission '$node' has unknown category '$category'."
            val pl = info["pl"]?.toString()?.trim().orEmpty()
            if (pl.isEmpty()) errors += "Permission '$node' has no Polish description (pl)."
            val en = (info["en"] ?: entry["description"])?.toString()?.trim().orEmpty()
            val default = bukkitDefault(entry["default"], node, errors)
            val replaces = (info["replaces"] as? List<*>).orEmpty().map { it.toString() }
            replaces.forEach { old ->
                when {
                    old in declared -> errors += "Permission '$node' replaces '$old', which is still declared."
                    replacedBy.containsKey(old) -> errors += "Node '$old' is replaced by both '${replacedBy[old]}' and '$node'."
                    !NODE.matches(old) -> errors += "Permission '$node' replaces the invalid node '$old'."
                    else -> replacedBy[old] = node
                }
            }
            val since = info["since"]?.toString()
            permissions += linkedMapOf<String, Any>(
                "node" to node,
                "category" to (category ?: ""),
                "default" to default,
                "description" to linkedMapOf("pl" to pl, "en" to en).filterValues { it.isNotEmpty() },
            ).apply {
                if (since != null) put("since", since)
                if (replaces.isNotEmpty()) put("replaces", replaces)
            }
        }
        meta.keys.filter { it !in declared }.forEach { errors += "Catalog metadata names '$it', which the plugin descriptor does not declare." }

        // Nodes the code checks must exist on the server (declared) or be a known old name.
        val ignored = (metadata["ignoreSourceNodes"] as? List<*>).orEmpty().map { it.toString() }.toSet()
        val literal = Regex("\"(" + Regex.escape(namespace) + "\\.[a-z0-9_.-]*[a-z0-9_-])\"")
        val undeclared = sortedMapOf<String, String>()
        sources.forEach { (file, text) ->
            literal.findAll(text).map { it.groupValues[1] }.forEach { node ->
                if (node !in declared && node !in replacedBy && node !in ignored && node !in declaredWildcards.map { it.removeSuffix(".*") }) {
                    undeclared.putIfAbsent(node, file)
                }
            }
        }
        undeclared.forEach { (node, file) ->
            errors += "The code uses '$node' ($file), but the plugin descriptor does not declare it and no permission replaces it."
        }

        val nodes = permissions.map { it["node"] as String }
        val templates = (metadata["templates"] as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }
        val templateNames = templates.mapNotNull { it["name"]?.toString() }.toSet()
        val catalogTemplates = templates.map { template ->
            val name = template["name"]?.toString().orEmpty()
            if (!ROLE.matches(name)) errors += "Template name '$name' must match ${ROLE.pattern}."
            val include = (template["include"] as? List<*>).orEmpty().map { it.toString() }
            include.filter { it !in templateNames || it == name }.forEach { errors += "Template '$name' includes unknown template '$it'." }
            val entries = (template["permissions"] as? List<*>).orEmpty().map { it.toString().trim() }
            entries.forEach { entry ->
                val token = entry.removePrefix("-").trim()
                val known = when {
                    token == DEFAULTS -> true
                    !token.startsWith("$namespace.") -> true // other plugins pass through
                    token.endsWith(".*") -> nodes.any { it.startsWith(token.removeSuffix("*")) }
                    else -> token in nodes
                }
                if (!known) errors += "Template '$name' names '$entry', which is not a permission of this catalog."
            }
            linkedMapOf("name" to name, "include" to include, "permissions" to entries)
        }

        val catalog = linkedMapOf<String, Any>(
            "schema" to 2,
            "plugin" to pluginName,
            "version" to version,
            "namespace" to namespace,
            "defaultsToken" to DEFAULTS,
            "categories" to categories.map { linkedMapOf("id" to it["id"].toString(), "name" to names(it["name"])) },
            "permissions" to permissions,
            "templates" to catalogTemplates,
        )
        return Result(catalog, errors, permissions.size)
    }

    private fun load(text: String, label: String, errors: MutableList<String>): Map<*, *> = try {
        Yaml(SafeConstructor(LoaderOptions())).load<Any?>(text) as? Map<*, *> ?: emptyMap<Any, Any>().also { errors += "The $label is not a YAML map." }
    } catch (error: Exception) {
        errors += "The $label is not valid YAML: ${error.message?.lineSequence()?.first()}"
        emptyMap<Any, Any>()
    }

    private fun names(value: Any?): Map<String, String> =
        (value as? Map<*, *>).orEmpty().entries
            .filter { (key, text) -> key.toString().matches(Regex("[a-z]{2}")) && text != null }
            .associate { (key, text) -> key.toString() to text.toString() }

    /** Bukkit's PermissionDefault names (true, false, op, not op and their aliases); missing = op. */
    private fun bukkitDefault(value: Any?, node: String, errors: MutableList<String>): String {
        if (value == null) return "op"
        return when (value.toString().trim().lowercase().replace("_", " ")) {
            "true" -> "all"
            "false" -> "none"
            "op", "isop", "operator", "isoperator", "admin", "isadmin" -> "op"
            "not op", "!op", "notop", "!operator", "notoperator", "not operator", "!admin", "notadmin", "not admin" -> "not_op"
            else -> "op".also { errors += "Permission '$node' has an unknown default '$value'." }
        }
    }

    companion object {
        const val DEFAULTS = "@defaults"
        val NODE = Regex("[a-z0-9][a-z0-9._-]{0,199}")
        val CATEGORY = Regex("[a-z0-9_-]{1,64}")
        val ROLE = Regex("[a-z0-9_-]{1,32}")
    }
}

/** Minimal JSON writer for maps, lists, strings, numbers and booleans, keeping key order. */
internal object Json {
    fun write(value: Any?, indent: String = ""): String = when (value) {
        null -> "null"
        is String -> quote(value)
        is Number, is Boolean -> value.toString()
        is Map<*, *> -> if (value.isEmpty()) "{}" else value.entries.joinToString(",\n", "{\n", "\n$indent}") { (key, item) ->
            "$indent  ${quote(key.toString())}: ${write(item, "$indent  ")}"
        }
        is List<*> -> when {
            value.isEmpty() -> "[]"
            value.all { it is String || it is Number } -> value.joinToString(", ", "[", "]") { write(it) }
            else -> value.joinToString(",\n", "[\n", "\n$indent]") { "$indent  ${write(it, "$indent  ")}" }
        }
        else -> quote(value.toString())
    }

    private fun quote(text: String): String = buildString {
        append('"')
        text.forEach { c ->
            when {
                c == '"' -> append("\\\"")
                c == '\\' -> append("\\\\")
                c == '\n' -> append("\\n")
                c == '\r' -> append("\\r")
                c == '\t' -> append("\\t")
                c < ' ' -> append("\\u%04x".format(c.code))
                else -> append(c)
            }
        }
        append('"')
    }
}
