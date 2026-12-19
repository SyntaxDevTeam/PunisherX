package pl.syntaxdevteam.punisher.common

import org.bukkit.configuration.file.YamlConfiguration
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import pl.syntaxdevteam.punisher.PunisherX
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class PunishmentBarMigrationTest {
    @Test
    fun addsMissingCountdownOptionsAndPreservesOverrides() {
        val folder = createTempDirectory("punisherx-config").toFile()
        try {
            val plugin = mock<PunisherX>()
            whenever(plugin.logger).thenReturn(mock())
            whenever(plugin.dataFolder).thenReturn(folder)
            whenever(plugin.getResource("config.yml")).thenAnswer {
                javaClass.getResourceAsStream("/config.yml")
            }
            val file = folder.resolve("config.yml")
            val bar = "notifications.punishment_bar"
            for (mute in listOf(null, false)) {
                val original = YamlConfiguration().apply {
                    set("config-version", 172)
                    set("$bar.enabled", false)
                    set("$bar.period_ticks", 45)
                    set("$bar.show_mute", mute)
                }.saveToString()
                file.writeText(original)
                ConfigManager(plugin).load()

                val saved = YamlConfiguration.loadConfiguration(file)
                assertEquals(173, saved.getInt("config-version"))
                assertEquals(true, saved.get("$bar.show_jail"))
                assertEquals(mute ?: true, saved.get("$bar.show_mute"))
                assertEquals(false, saved.get("$bar.enabled"))
                assertEquals(45, saved.get("$bar.period_ticks"))
                assertEquals(original, folder.resolve("config.yml.172.bak").readText())
            }
        } finally {
            folder.deleteRecursively()
        }
    }
}
