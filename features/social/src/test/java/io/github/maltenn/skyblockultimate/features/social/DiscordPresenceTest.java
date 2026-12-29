package io.github.maltenn.skyblockultimate.features.social;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.presence.DiscordTransport;
import io.github.maltenn.skyblockultimate.core.presence.PresenceRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongConsumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DiscordPresenceTest {
    private final FakeTransport pipe = new FakeTransport();
    private ReplayHarness game;
    private PresenceRegistry registry;
    private LongConsumer pump;
    private Settings settings;
    private Values values;
    private long now = 100;

    @BeforeEach void setup(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochSecond(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        registry = game.services().richPresence();
        pump = registry.replay(pipe);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(DiscordPresence.APP_ID, "123");
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("hub");
    }

    private void visit(String mode) {
        game.accept(new Facts.Location("mini" + now, "SKYBLOCK", null, mode, null));
    }

    private void enable(boolean enabled) {
        settings.set(Setting.toggle("social.discord.enabled", false), enabled);
        game.kernel().features().refresh();
        poll();
    }

    private void poll() {
        pump.accept(now * 1_000_000_000L);
        game.ticks(20);
    }

    @AfterEach void quiet() {
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test void optInSettingsAndGrace() {
        poll();
        assertEquals(0, registry.handles());
        assertEquals(0, pipe.opens);
        enable(true);
        assertEquals(1, registry.handles());
        assertEquals(PresenceText.build(new PresenceText.Snapshot("hub", "", "", "", ""),
                new PresenceText.Options("island", "activity", "", "", "normal", "session"), now, now),
                registry.current());
        long before = registry.revisions();
        settings.set(DiscordPresence.STATE, "level");
        settings.set(DiscordPresence.CUSTOM_STATE, "unused");
        assertEquals(before + 1, registry.revisions());
        enable(false);
        assertEquals(0, registry.handles());
        assertTrue(values.get(DiscordPresence.STATUS).isEmpty());
        assertTrue(values.get(DiscordPresence.CONNECTED).isEmpty());
        now += 14;
        poll();
        assertEquals(1, pipe.commands.size());
        now++;
        poll();
        assertFalse(pipe.commands.getLast().has("activity"));
        assertEquals(2, pipe.commands.size());
    }

    @Test void directChangeAndLobby() {
        enable(true);
        now += 20;
        visit("mining_3");
        poll();
        assertEquals("Dwarven Mines", registry.current().details());
        assertEquals(100, registry.current().startEpochSecond());
        assertEquals(1, registry.handles());
        settings.set(DiscordPresence.TIMER, "island");
        assertEquals(120, registry.current().startEpochSecond());
        now += 20;
        poll();
        int sends = pipe.commands.size();
        game.accept(new Facts.Location("lobby1", "LOBBY", null, null, null));
        poll();
        assertEquals(0, registry.handles());
        now += 6;
        visit("mining_3");
        poll();
        assertEquals(120, registry.current().startEpochSecond());
        assertEquals(100, registry.sessionStartEpochSecond());
        assertEquals(sends, pipe.commands.size());
    }

    private void account(String name) {
        game.services().setParty(new Party() {
            @Override public boolean available() { return false; }
            @Override public boolean refresh() { return false; }
            @Override public Optional<String> localName() { return Optional.of(name); }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String other) { return Optional.empty(); }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
    }

    private int buttons() {
        return registry.current().buttons().size();
    }

    @Test void profileButtonOnlyWhenAskedFor() {
        account("Farmer_12");
        enable(true);
        assertEquals(0, buttons());
        assertFalse(pipe.commands.toString().contains("Farmer_12"));
        settings.set(DiscordPresence.SKYCRYPT, true);
        now += 15;
        poll();
        var links = pipe.commands.getLast().getAsJsonObject("activity").getAsJsonArray("buttons");
        assertEquals("[{\"label\":\"Open SkyCrypt\",\"url\":\"https://sky.shiiyu.moe/stats/Farmer_12\"}]", links.toString());
        settings.set(DiscordPresence.PRIVACY, "streamer");
        assertEquals(0, buttons());
        settings.set(DiscordPresence.PRIVACY, "no_coins");
        assertEquals(1, buttons());
    }

    @Test void noButtonWhileStreaming() {
        account("Farmer_12");
        settings.set(DiscordPresence.SKYCRYPT, true);
        var streaming = Setting.toggle("everyday.streamer_mode.enabled", false);
        settings.set(streaming, true);
        enable(true);
        assertFalse(pipe.commands.toString().contains("Farmer_12"), "not even before streamer mode has started");
        settings.set(streaming, false);
        assertEquals(1, buttons());
        var value = values.publish(DisplayMasks.STREAMER);
        value.set(true);
        assertEquals(0, buttons());
        value.close();
        assertEquals(1, buttons());
        settings.set(streaming, true);
        assertEquals(0, buttons());
    }

    @Test void noButtonOnAlphaOrForAnOddName() {
        game.accept(new Facts.HypixelHello("BETA"));
        account("Farmer_12");
        settings.set(DiscordPresence.SKYCRYPT, true);
        visit("hub");
        enable(true);
        assertEquals(0, buttons());
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("hub");
        poll();
        assertEquals(1, buttons());
        account("a/../b?x");
        poll();
        assertEquals(0, buttons());
    }

    @Test void unchangedAndStatus() {
        pipe.available = false;
        enable(true);
        assertEquals("waiting", values.get(DiscordPresence.STATUS).orElseThrow());
        now += 5;
        pipe.available = true;
        poll();
        assertEquals("connected", values.get(DiscordPresence.STATUS).orElseThrow());
        assertTrue(values.get(DiscordPresence.CONNECTED).orElseThrow());
        settings.set(DiscordPresence.PRIVACY, "streamer");
        now += 15;
        poll();
        var changes = new ArrayList<String>();
        values.observe(DiscordPresence.STATUS, v -> v.ifPresent(changes::add));
        long before = registry.revisions();
        now += 20;
        visit("mining_3");
        poll();
        assertEquals(before, registry.revisions());
        assertTrue(changes.isEmpty());
        assertEquals(2, pipe.commands.size());
    }

    private static final class FakeTransport implements DiscordTransport {
        private final List<JsonObject> commands = new ArrayList<>();
        private int opens;
        private boolean available = true;
        private ByteArrayInputStream reply;

        @Override public void open() throws IOException {
            opens++;
            if (!available) throw new IOException();
        }

        @Override public void write(byte[] frame) {
            boolean hello = frame[0] == 0;
            if (!hello) commands.add(JsonParser.parseString(new String(frame, 8, frame.length - 8, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonObject("args"));
            byte[] body = (hello ? "{\"evt\":\"READY\"}" : "{}").getBytes(StandardCharsets.UTF_8);
            reply = new ByteArrayInputStream(ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN)
                    .putInt(1).putInt(body.length).put(body).array());
        }

        @Override public int read(byte[] data, int offset, int length) { return reply.read(data, offset, length); }
        @Override public void close() {}
    }
}
