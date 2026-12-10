package pl.syntaxdevteam.punisherx.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import pl.syntaxdevteam.punisherx.api.identity.Actor;
import pl.syntaxdevteam.punisherx.api.identity.IpAddress;
import pl.syntaxdevteam.punisherx.api.identity.PlayerId;
import pl.syntaxdevteam.punisherx.api.identity.Realm;
import pl.syntaxdevteam.punisherx.api.operation.EffectKind;
import pl.syntaxdevteam.punisherx.api.operation.EffectReport;
import pl.syntaxdevteam.punisherx.api.operation.EffectStatus;
import pl.syntaxdevteam.punisherx.api.operation.ErrorCode;
import pl.syntaxdevteam.punisherx.api.operation.OperationError;
import pl.syntaxdevteam.punisherx.api.operation.OperationId;
import pl.syntaxdevteam.punisherx.api.operation.OperationResult;
import pl.syntaxdevteam.punisherx.api.platform.CapabilityCatalog;
import pl.syntaxdevteam.punisherx.api.platform.CapabilitySupport;
import pl.syntaxdevteam.punisherx.api.platform.PlatformCapability;
import pl.syntaxdevteam.punisherx.api.punishment.Punishment;
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentDuration;
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentId;
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentScope;
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget;
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentType;
import pl.syntaxdevteam.punisherx.api.punishment.ServerId;

/**
 * Uses the API from Java the way an integrating plugin would (decision SK1-02): static factories, no Kotlin
 * helper classes, exhaustive pattern matching over sealed hierarchies and nullability visible to Java.
 */
class JavaInteropTest {

    private static final Instant ISSUED_AT = Instant.parse("2026-12-10T12:00:00Z");
    private static final PlayerId PLAYER = PlayerId.of(Realm.ONLINE, UUID.fromString("0f6e1c52-8d2a-4c3e-9a1b-7d5e3f2a1c40"));

    @Test
    void buildsPunishmentWithStaticFactories() {
        PunishmentDuration duration = PunishmentDuration.of(Duration.ofDays(3));
        Punishment ban = new Punishment(
                PunishmentId.of(UUID.fromString("3b0c6a8e-2f4d-4e1a-8c7b-9d6e5f4a3b21")),
                PunishmentType.BAN,
                new PunishmentTarget.Player(PLAYER),
                new PunishmentScope.Server(ServerId.of("survival")),
                "griefing",
                new Actor.Player(PLAYER, "Steve"),
                ISSUED_AT,
                duration.expiresAt(ISSUED_AT));

        assertEquals(ISSUED_AT.plus(Duration.ofDays(3)), ban.getExpiresAt());
        assertTrue(ban.isInEffectAt(ISSUED_AT));
        assertFalse(ban.isPermanent());
        assertEquals(PunishmentTarget.Kind.PLAYER, PunishmentType.BAN.getTargetKind());
        assertNull(PunishmentDuration.permanent().expiresAt(ISSUED_AT));
        assertEquals(Duration.ofDays(365_000), PunishmentDuration.MAX_LENGTH);
        assertThrows(IllegalArgumentException.class, () -> PunishmentDuration.of(Duration.ZERO));
    }

    @Test
    void switchesExhaustivelyOverSealedTypes() throws UnknownHostException {
        PunishmentTarget address = new PunishmentTarget.Address(IpAddress.of(InetAddress.getByName("2001:db8::7")));

        assertEquals("player " + PLAYER, describe(new PunishmentTarget.Player(PLAYER)));
        assertEquals("address 2001:db8::7", describe(address));
        assertEquals("console", describe(Actor.Console.INSTANCE));
        assertEquals("automatic warn-escalation", describe(new Actor.Automatic("warn-escalation")));
        assertEquals("integration AntiCheat", describe(new Actor.Integration("AntiCheat")));
        assertEquals("network", describe(PunishmentScope.Network.INSTANCE));
        assertEquals("server lobby", describe(new PunishmentScope.Server(ServerId.of("lobby"))));
    }

    @Test
    void readsOperationResults() {
        OperationId operationId = OperationId.random();
        List<OperationResult<String>> results = List.of(
                new OperationResult.Committed<>(operationId, "ban", List.of(new EffectReport(EffectKind.DISCONNECT, EffectStatus.PENDING))),
                new OperationResult.Rejected<>(operationId, new OperationError(ErrorCode.STORAGE_UNAVAILABLE)),
                new OperationResult.Unknown<>(operationId));

        List<String> outcomes = results.stream().map(JavaInteropTest::describe).toList();

        assertEquals(List.of("committed ban, effects pending", "rejected STORAGE_UNAVAILABLE, retry later", "unknown, look up"), outcomes);
        assertEquals(Map.of(), new OperationError(ErrorCode.TARGET_NOT_FOUND).getDetails());
    }

    @Test
    void buildsCapabilityCatalog() {
        CapabilityCatalog catalog = CapabilityCatalog.builder()
                .declare(PlatformCapability.DIALOGS, CapabilitySupport.SUPPORTED)
                .build();

        assertTrue(catalog.isAvailable(PlatformCapability.DIALOGS));
        assertEquals(CapabilitySupport.UNSUPPORTED, catalog.support(PlatformCapability.REGION_THREADING));
    }

    @Test
    void readsProductVersion() {
        assertFalse(PunisherXVersion.getCurrent().isBlank());
    }

    private static String describe(PunishmentTarget target) {
        return switch (target) {
            case PunishmentTarget.Player player -> "player " + player.getId();
            case PunishmentTarget.Address address -> "address " + address.getAddress();
        };
    }

    private static String describe(Actor actor) {
        return switch (actor) {
            case Actor.Player player -> "player " + player.getName();
            case Actor.Console console -> "console";
            case Actor.Automatic automatic -> "automatic " + automatic.getComponent();
            case Actor.Integration integration -> "integration " + integration.getPluginName();
        };
    }

    private static String describe(PunishmentScope scope) {
        return switch (scope) {
            case PunishmentScope.Network network -> "network";
            case PunishmentScope.Server server -> "server " + server.getId();
        };
    }

    private static String describe(OperationResult<String> result) {
        return switch (result) {
            case OperationResult.Committed<String> committed ->
                    "committed " + committed.getValue() + (committed.hasIncompleteEffects() ? ", effects pending" : "");
            case OperationResult.Rejected<String> rejected ->
                    "rejected " + rejected.getError().getCode() + (rejected.getError().getCode().isRetryable() ? ", retry later" : "");
            case OperationResult.Unknown<String> unknown -> "unknown, look up";
        };
    }
}
