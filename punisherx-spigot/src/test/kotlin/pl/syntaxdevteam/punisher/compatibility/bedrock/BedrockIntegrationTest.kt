package pl.syntaxdevteam.punisher.compatibility.bedrock

import java.util.UUID
import kotlin.test.*

class BedrockIntegrationTest {
    class Provider {
        companion object {
            val bedrock = UUID.randomUUID()
            @JvmStatic fun api() = Provider()
        }
        fun isBedrockPlayer(uuid: UUID) = uuid == bedrock
    }

    @Test fun `missing or unavailable provider does not prevent detection by another provider`() {
        assertFalse(BedrockIntegration().isBedrock(Provider.bedrock))
        val detect = BedrockIntegration.bind(Provider::class.java, "api", "isBedrockPlayer")
        val integration = BedrockIntegration(listOf({ error("provider not ready") }, detect))
        assertTrue(integration.isBedrock(Provider.bedrock))
        assertFalse(integration.isBedrock(UUID.randomUUID()))
    }
}
