package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.platform.CapabilityCatalog
import java.nio.file.Path
import java.time.Instant

/**
 * A platform made of in-memory fakes: core runs on it in plain unit tests, without Minecraft (strategy §6, Skok I).
 * Tests drive the fakes directly ([clock], [sessions], [scheduler]) and read what core did from the recording ones.
 */
class TestPlatform(
    start: Instant = Instant.parse("2026-12-10T12:00:00Z"),
    capabilities: CapabilityCatalog = CapabilityCatalog.builder().build(),
    dataDirectory: Path = Path.of("build", "test-platform"),
) {
    val clock: MutableClock = MutableClock(start)
    val sessions: FakePlayerSessions = FakePlayerSessions(clock)
    val permissions: FakePermissionChecker = FakePermissionChecker()
    val effects: RecordingPlayerEffects = RecordingPlayerEffects(sessions)
    val messages: RecordingMessageDelivery = RecordingMessageDelivery(sessions)
    val scheduler: ManualTaskScheduler = ManualTaskScheduler(sessions)
    val logger: RecordingCoreLogger = RecordingCoreLogger()
    val store: InMemoryPunishmentStore = InMemoryPunishmentStore()

    /** The ports core receives. */
    val ports: PlatformPorts = PlatformPorts(
        environment = PlatformEnvironment("Test", "1", dataDirectory, capabilities),
        clock = clock,
        sessions = sessions,
        permissions = permissions,
        effects = effects,
        messages = messages,
        scheduler = scheduler,
        logger = logger,
    )
}
