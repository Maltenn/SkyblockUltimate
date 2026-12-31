package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PartyCatchesTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
        });
        // Finch is in this lobby and visible, River in this lobby but out of sight, Away somewhere else.
        game.services().setParty(new Party() {
            @Override public boolean available() { return true; }
            @Override public boolean refresh() { throw new AssertionError("Nothing is asked"); }
            @Override public Optional<String> localName() { return Optional.of("Me"); }
            @Override public Optional<String> uuid(String name) {
                return name.equals("Away") ? Optional.empty() : Optional.of(name);
            }
            @Override public Optional<String> name(String uuid) { return Optional.of(uuid); }
            @Override public Optional<Vec3> position(String uuid) {
                return uuid.equals("Finch") ? Optional.of(new Vec3(24, 64, 0)) : Optional.empty();
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("crimson_isle");
        game.services().triggers().listen(Id.of("fishing.party_catch"), events::add);
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class)
                .observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.kernel().settings().set(Setting.toggle("fishing.thunder_sparks.enabled", true), false);
        game.kernel().features().refresh();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void party(String text) {
        game.accept(new Facts.Chat(GameText.of("Party > " + text), false));
    }

    private void thunder() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(2, Facts.SeenEntity.MOB, null, 20, 64, 0, .6, 2.9),
                new Facts.SeenEntity(3, Facts.SeenEntity.NAME_TAG, "[Lv100] Thunder 12M/20M❤", 20, 67.4, 0, .5, 1.975))));
    }

    @Test
    void everyKnownModIsRead() {
        party("[MVP++] Finch: --> A YETI has spawned <--");
        party("[MVP+] River ✦: --> DOUBLE HOOK! Two THE LOCH EMPERORs have spawned <--");
        party("[VIP]River: DOUBLE HOOK: I caught a Thunder!");
        party("River: I caught a The Sea Emperor!");
        party("Finch: WOAH! A Water Hydra just surfaced! (Double Hook) Catch #334 after 18m 30s!");
        party("Finch: Double Hook 2x Yeti (legendary) at Jerry's Workshop | x: 0, y: 64, z: 40");
        assertEquals(List.of("title Finch caught Yeti · 24 m", "title River caught 2x The Loch Emperor",
                "title River caught 2x Thunder", "title Finch caught 2x Water Hydra · 24 m"), game.alerts());
        assertEquals(4, events.size());
        assertEquals("loch_emperor", events.get(1).get("species"));
        assertEquals(24L, events.getFirst().get("distance"));
        now = now.plusSeconds(6);
        party("Finch: Double Hook 2x Yeti (legendary) at Jerry's Workshop | x: 0, y: 64, z: 40");
        assertEquals("title Finch caught 2x Yeti · 40 m", game.alerts().getLast());
    }

    @Test
    void aVanquisherIsNewsToo() {
        party("[MVP+] River: --> A VANQUISHER has spawned <--");
        assertEquals(List.of("title River caught Vanquisher"), game.alerts());
        assertEquals("vanquisher", events.getFirst().get("species"));
    }

    @Test
    void cocoonsHaveTheirOwnSwitch() {
        party("Finch: My Yeti has been cocooned!");
        party("River: --> A THUNDER was cocooned <--");
        party("River: WOAH! A Water Hydra was cocooned!");
        assertEquals(List.of("title Finch cocooned Yeti · 24 m", "title River cocooned Thunder",
                "title River cocooned Water Hydra"), game.alerts());
        now = now.plusSeconds(20);
        game.kernel().settings().set(PartyCatches.COCOONS, false);
        party("Finch: My Yeti has been cocooned!");
        assertEquals(3, events.size());
    }

    @Test
    void nothingForYourselfOrdinaryCatchesOrOtherText() {
        party("[MVP+] Me: --> A YETI has spawned <--");
        party("Finch: --> A SQUID has spawned <--");
        party("Finch: --> A Deep Sea Orb has dropped <--");
        party("Finch: I caught a cold!");
        party("Finch: guess what, I caught a Yeti!");
        game.accept(new Facts.Chat(GameText.of("Guild > Finch: I caught a Yeti!"), false));
        island("dungeon");
        party("Finch: I caught a Yeti!");
        assertTrue(game.alerts().isEmpty());
        assertTrue(lines.isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test
    void aFriendElsewhereGetsASmallLineWithoutADistance() {
        party("Away: Thunder (legendary) at Blazing Volcano | x: 0, y: 64, z: 40");
        assertTrue(game.alerts().stream().noneMatch(a -> a.startsWith("title")));
        assertEquals(List.of("Away caught Thunder"), lines);
    }

    @Test
    void aCatchElsewhereDoesNotSilenceTheCreatureHere() {
        game.kernel().settings().set(RareHighlight.OTHERS_SOUND, false);
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class)
                .publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        party("Away: I caught a Thunder!");
        thunder();
        now = now.plusMillis(1500);
        thunder();
        assertEquals("title Thunder nearby", game.alerts().getLast());
    }

    @Test
    void oneCreatureIsToldOnceInWhicheverOrder() {
        game.kernel().settings().set(RareHighlight.OTHERS_SOUND, false);
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class)
                .publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        party("Finch: I caught a Thunder!");
        thunder();
        now = now.plusMillis(1500);
        thunder();
        assertEquals(List.of("title Finch caught Thunder · 24 m"), game.alerts());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        now = now.plusSeconds(6);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        now = now.plusSeconds(30);
        thunder();
        now = now.plusMillis(1500);
        thunder();
        assertEquals("title Thunder nearby", game.alerts().getLast());
        party("Finch: I caught a Thunder!");
        assertEquals("title Thunder nearby", game.alerts().getLast());
        assertEquals("Finch caught Thunder · 24 m", lines.getLast());
    }

    @Test
    void theSoundGoesWithTheNews() {
        game.kernel().settings().set(RareHighlight.OTHERS_SOUND, true);
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class)
                .publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        party("Finch: I caught a Thunder!");
        var told = List.copyOf(game.alerts());
        thunder();
        now = now.plusMillis(1500);
        thunder();
        assertEquals(told, game.alerts(), "no second sound for the same creature");
    }

    @Test
    void aSoundAloneStillPlaysForACreatureNobodyNamed() {
        game.kernel().settings().set(RareHighlight.OTHERS_TITLE, false);
        game.kernel().settings().set(RareHighlight.OTHERS_SOUND, true);
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class)
                .publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        thunder();
        now = now.plusMillis(1500);
        thunder();
        assertEquals(List.of("sound MOB"), game.alerts());
        party("Finch: I caught a Thunder!");
        assertTrue(game.alerts().contains("title Finch caught Thunder · 24 m"), "a sound named nobody");
    }
}
