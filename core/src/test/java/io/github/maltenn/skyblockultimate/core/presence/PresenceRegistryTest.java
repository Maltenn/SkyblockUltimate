package io.github.maltenn.skyblockultimate.core.presence;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.presence.PresenceActivity;
import io.github.maltenn.skyblockultimate.api.presence.PresenceStatus;
import io.github.maltenn.skyblockultimate.api.presence.RichPresence;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.LongConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PresenceRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final FakeTransport pipe = new FakeTransport();
    private final List<Throwable> errors = new ArrayList<>();
    private final SettingsStore settings = new SettingsStore(thread);
    private final ValueRegistry values = new ValueRegistry(thread);
    private long now = 100;
    private final PresenceRegistry registry = new PresenceRegistry(thread, values, settings,
            () -> Instant.ofEpochSecond(now), (id, where, failure) -> errors.add(failure));
    private LongConsumer pump;

    @BeforeEach void setup() {
        thread.bindToCurrentThread();
        pump = registry.replay(pipe);
        settings.set(Setting.text("social.discord.app_id", ""), "123");
        pipe.reply(1, "{\"evt\":\"READY\"}");
    }

    private PresenceActivity lines(String first, String second) {
        return new PresenceActivity(first, second, "", "", 0, Set.of("skyblock.purse", "prices."));
    }

    private JsonObject send(long second) {
        pipe.reply(1, "{}");
        pump.accept(second * 1_000_000_000L);
        var bytes = pipe.writes.getLast();
        return JsonParser.parseString(new String(bytes, 8, bytes.length - 8, StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("args").getAsJsonObject("activity");
    }

    @Test void noAppAndThreadGuard() throws InterruptedException {
        settings.set(Setting.text("social.discord.app_id", ""), "not digits");
        var activity = lines("hi", "");
        var handle = registry.show(activity);
        pump.accept(0);
        assertEquals(PresenceStatus.NO_APP, registry.status());
        assertEquals(0, pipe.opens);
        var task = new java.util.concurrent.FutureTask<Void>(() -> {
            assertThrows(IllegalStateException.class, () -> registry.show(activity));
            assertThrows(IllegalStateException.class, () -> handle.set(activity));
            assertThrows(IllegalStateException.class, handle::close);
            return null;
        });
        Thread.startVirtualThread(task).join();
        assertDoesNotThrow(() -> { task.get(); });
    }

    @Test void privacyMissingAndLength() {
        values.publish(SkyblockValues.SERVER).set("mini1");
        values.publish(SkyblockValues.PURSE).set(123L);
        var handle = registry.show(lines("cash {skyblock.purse}", "server {skyblock.server}"));
        var hidden = send(0);
        assertFalse(hidden.has("details"));
        assertFalse(hidden.has("state"));
        handle.set(lines("{skyblock.bits} bits", " x "));
        assertEquals(1, send(15).size());
        handle.set(lines(RichPresence.literal("test {brace}"), "y".repeat(200)));
        var text = send(30);
        assertEquals("test {brace}", text.get("details").getAsString());
        assertEquals("y".repeat(127) + "\u2026", text.get("state").getAsString());
        assertThrows(IllegalArgumentException.class, () -> lines("x".repeat(Template.MAX_LENGTH + 1), ""));
        assertThrows(IllegalArgumentException.class, () -> new PresenceActivity("", "", "", "", -1, Set.of()));
    }

    @Test void privateSourcesAndPrefixes() {
        for (String key : List.of("party.members", "chat.bridge_last_name", "combat.player_tags_names", "carry.last_customer",
                "dungeon.team_lowest", "garden.plot", "prices.item", "garden.visitor_names")) {
            values.publish(io.github.maltenn.skyblockultimate.api.value.ValueKey.of(key, String.class)).set("private");
        }
        values.publish(SkyblockValues.ISLAND).set("garden");
        values.publish(SkyblockValues.AREA).set("private");
        registry.show(lines("{party.members}{chat.bridge_last_name}{combat.player_tags_names}",
                "{dungeon.team_lowest}{garden.plot}{prices.item}{carry.last_customer}"));
        assertEquals(1, send(0).size());
        registry.show(lines("{skyblock.area}", "safe"));
        var second = send(15);
        assertFalse(second.has("details"));
        assertEquals("safe", second.get("state").getAsString());
        registry.show(lines("{prices.item}", "{garden.visitor_names}"));
        assertEquals(1, send(30).size());
        assertTrue(errors.isEmpty());
    }

    @Test void buttons() {
        var button = new PresenceActivity.Button("Open", "https://example.com/a");
        registry.show(lines("safe", "").with(List.of(button)));
        assertEquals("[{\"label\":\"Open\",\"url\":\"https://example.com/a\"}]", send(0).getAsJsonArray("buttons").toString());
        registry.show(lines("safe", ""));
        assertFalse(send(15).has("buttons"));
        assertThrows(IllegalArgumentException.class, () -> new PresenceActivity.Button("x".repeat(33), "https://example.com"));
        assertThrows(IllegalArgumentException.class, () -> new PresenceActivity.Button("Open", "http://example.com"));
        assertThrows(IllegalArgumentException.class, () -> lines("", "").with(List.of(button, button, button)));
    }

    @Test void stackAndPoll() {
        var bits = values.publish(SkyblockValues.BITS);
        bits.set(1000L);
        var a = registry.show(lines("first", ""));
        var b = registry.show(lines("second", ""));
        assertEquals("second", send(0).get("details").getAsString());
        a.set(lines("{skyblock.bits}", "{oops"));
        assertEquals("1000", send(15).get("details").getAsString());
        bits.set(2000L);
        for (int i = 0; i < 20; i++) registry.tick();
        assertEquals("2000", send(30).get("details").getAsString());
        a.set(lines("first", "{oops"));
        assertEquals(1, errors.size());
        a.close();
        assertEquals("second", send(45).get("details").getAsString());
        b.close();
        assertEquals(PresenceStatus.OFF, registry.status());
    }

    @Test void session() {
        var a = registry.show(lines("first", ""));
        a.close();
        now += 599;
        var b = registry.show(lines("second", ""));
        assertEquals(100, registry.sessionStartEpochSecond());
        b.close();
        now += 600;
        registry.show(lines("third", ""));
        assertEquals(now, registry.sessionStartEpochSecond());
    }
}
