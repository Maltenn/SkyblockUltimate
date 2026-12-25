package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.HoppityEggs.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.alert.*;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class EggExtrasTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final String NOTE = "minecraft:block.note_block.bit";
    private static final Vec3 FEET = new Vec3(0, 70, 0);
    private long now = (EggClockTest.START + 700) * 1000L;
    private ReplayHarness game;
    private int stopped;
    private final List<String> lines = new ArrayList<>();
    private final List<SoundChoice> soft = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                feature -> feature.id().value().equals("world.hoppity_eggs"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(FEET); }
        });
        game.services().setSounds(new Sounds() {
            public boolean available() { return true; }
            public boolean quietAvailable() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public void quietCurrent(SoundHeard sound) { stopped++; }
        });
        game.services().setOutput(new ClientOutput() {
            public void chat(String text) {}
            public void sound(Alerts.Sound cue) {}
            public boolean play(SoundChoice choice, double volume, Path file) {
                soft.add(choice);
                return true;
            }
        });
        game.services().alerts().log().listen(entry -> {
            if (entry.kind().equals("line")) lines.add(entry.text());
        });
        warp("mini1A");
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }
    private void warp(String server) { game.warp(server, "hub", "Apple", PROFILE); }
    private void open(String title) { game.accept(new Facts.MenuOpened(1, GameText.of(title), 54)); }
    private void close() { game.accept(new Facts.MenuClosed(1)); }
    private void note(String id, float volume, double distance, boolean relative) {
        game.kernel().events().post(new SoundHeard(id, 1.25f, volume, FEET.add(distance, 0, 0), relative, now));
    }
    private void jingle() { note(NOTE, 1, 1, false); }

    @Test void exactNotesAndInclusiveTail() {
        open("Chocolate Breakfast Egg");
        jingle();
        assertEquals(0, stopped);
        game.kernel().settings().set(JINGLE, "mute");
        note(NOTE, .99f, 1, false);
        note(NOTE, 1, 2, false);
        note(NOTE, 1, 1, true);
        note("minecraft:block.note_block.harp", 1, 1, false);
        assertEquals(0, stopped);
        jingle();
        assertEquals(1, stopped);
        close();
        now += 2000;
        jingle();
        assertEquals(2, stopped);
        now += 100;
        jingle();
        open("Chocolate Factory");
        jingle();
        assertEquals(2, stopped);
        assertTrue(soft.isEmpty());
        close();
        game.kernel().settings().set(JINGLE, "soft");
        open("Chocolate Déjeuner Egg");
        jingle();
        assertEquals(3, stopped);
        assertEquals(List.of(new SoundChoice(SoundChoice.Kind.GAME, NOTE, .2, 1.25)), soft);
        warp("mini2A");
        jingle();
        assertEquals(3, stopped);
    }

    private void use(String id) {
        game.kernel().events().post(new ItemUsed(SpadeCheckTest.item(id, ""), FEET, FEET, now));
    }
    private void use() { use("EGGLOCATOR"); }
    private void tiger() { game.kernel().events().post(PetReading.identity("Tiger", 80, false)); }
    private void rabbit() {
        game.kernel().events().post(new PetReading("Rabbit", 100, Rarity.MYTHIC, 0, 0, 0, "", true, false));
    }

    @Test void positiveOwnershipAndLivePetRequired() {
        game.kernel().settings().set(PET_LINE, true);
        tiger();
        use();
        open("Pets");
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:player_head", null, 1,
                GameText.of("[Lvl 100] Rabbit ✦"), List.of(GameText.of("MYTHIC PET"))))));
        close();
        game.kernel().events().post(PetReading.identity("", 0, true));
        use();
        game.kernel().events().post(PetReading.identity("Rabbit", 50, false));
        use();
        tiger();
        use("COMPASS");
        assertTrue(lines.isEmpty());
        use();
        assertEquals(List.of("Mythic Rabbit is not out"), lines);
    }

    private void pets(String title, String name, Rarity tier, String... lore) {
        open(title);
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:player_head", null, 1,
                GameText.of(name), Arrays.stream(lore).map(GameText::of).toList(), false,
                tier == null ? null : new MenuItem.PetIdentity(null, tier, false)))));
        close();
    }

    @Test void petReadBeforeTheLateProfileIdCounts() {
        game.kernel().settings().set(PET_LINE, true);
        rabbit();
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", null));
        tiger();
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE), false));
        use();
        assertEquals(List.of("Mythic Rabbit is not out"), lines);
    }

    @Test void rabbitReadBeforeAnotherProfilesIdBelongsToIt() {
        String other = PROFILE.replace("0001", "0002");
        game.kernel().settings().set(PET_LINE, true);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", null));
        rabbit();
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Pear"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + other), false));
        tiger();
        use();
        assertEquals(1, lines.size());
        warp("mini3A");
        tiger();
        now += 600_000;
        use();
        assertEquals(1, lines.size());
    }

    @Test void petInfoProvesTheRabbitInTheMenu() {
        game.kernel().settings().set(PET_LINE, true);
        tiger();
        pets("Pets", "[Lvl 100] Rabbit", Rarity.LEGENDARY, "Farming Pet", "Click to summon!");
        use();
        assertTrue(lines.isEmpty());
        pets("Pets", "⭐ [Lvl 100] Rabbit", Rarity.MYTHIC, "Farming Pet", "Click to summon!");
        use();
        assertEquals(1, lines.size());
    }

    @Test void anotherPageOrSearchKeepsTheRabbitItsOwnPageRemovesIt() {
        game.kernel().settings().set(PET_LINE, true);
        tiger();
        pets("Pets (1/2)", "[Lvl 100] Rabbit", Rarity.MYTHIC);
        pets("Pets (1/2)", "[Lvl 100] Bee", Rarity.MYTHIC);
        use();
        assertTrue(lines.isEmpty());
        pets("Pets (1/2)", "[Lvl 100] Rabbit", Rarity.MYTHIC);
        pets("Pets (2/2)", "[Lvl 100] Bee", Rarity.MYTHIC);
        pets("Pets: \"b\"", "[Lvl 100] Bee", Rarity.MYTHIC);
        use();
        assertEquals(1, lines.size());
    }

    @Test void oncePerServerAndTenMinutesAcrossWarps() {
        rabbit();
        tiger();
        use();
        assertTrue(lines.isEmpty());
        game.kernel().settings().set(PET_LINE, true);
        rabbit();
        use();
        assertTrue(lines.isEmpty());
        tiger();
        use();
        use();
        assertEquals(1, lines.size());
        warp("mini2A");
        tiger();
        now += 599_999;
        use();
        assertEquals(1, lines.size());
        now++;
        use();
        assertEquals(2, lines.size());
        warp("mini1A");
        now += 600_000;
        tiger();
        use();
        assertEquals(2, lines.size());
    }

    @Test void outsideHuntAndAfterServerCorrection() {
        game.kernel().settings().set(PET_LINE, true);
        rabbit();
        tiger();
        game.accept(new Facts.Chat(GameText.of(HoppityEggPatterns.OFF.examples().getFirst()), false));
        use();
        game.accept(new Facts.Chat(GameText.of(HoppityEggPatterns.BEGIN.examples().getFirst()), false));
        now += 120_000_000;
        use();
        assertTrue(lines.isEmpty());
    }
}
