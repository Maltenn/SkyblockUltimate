package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Edit;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MobTypesTest {
    private static final String ZOMBIE = "[Lv1] \uE084 Graveyard Zombie 100/100❤";
    private static final String JERRY = "[Lv1] \uE080\uE088\uE07B Throwpo's Green Jerry 3 Hits";
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    private void start(boolean health) {
        var combat = new GeneratedModule().modules().getFirst();
        var features = combat.features().stream().filter(f -> f.id().equals(Id.of("combat.mob_types"))
                || health && f.id().equals(Id.of("combat.health"))).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(combat.id(), combat.dependsOn(), features));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(MobTypes.TAGS, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
    }

    /** Marc, 2026-12-30: names keep Hypixel's symbols until the player asks for words. */
    @Test
    void namesKeepTheirSymbolsByDefault() {
        start(false);
        settings.reset(MobTypes.TAGS);
        assertTrue(edit(ZOMBIE).isEmpty());
        read(ZOMBIE);
        assertEquals("Undead", values.get(MobTypes.TARGET_TYPES).orElseThrow());
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private Optional<Edit> edit(String text) {
        return game.services().nameTagText().edit(new Tag(1, text, List.of(new Span(text, 1, false))));
    }

    private void read(String... lines) {
        var entities = new ArrayList<SeenEntity>();
        int x = 3;
        for (String line : lines) {
            entities.add(new SeenEntity(x, SeenEntity.MOB, null, x, 64, 0, 0.6, 2));
            entities.add(new SeenEntity(x + 100, SeenEntity.NAME_TAG, line, x, 66, 0, 0, 0));
            x += 6;
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    @Test
    void aSpeechBubbleAboveTheNameKeepsTheTypes() {
        start(false);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(3, SeenEntity.MOB, null, 3, 64, 0, 0.6, 2),
                new SeenEntity(103, SeenEntity.NAME_TAG, ZOMBIE, 3, 66, 0, 0, 0),
                new SeenEntity(104, SeenEntity.NAME_TAG, "What was that?", 3, 66.3, 0, 0, 0))));
        assertEquals("Undead", values.get(MobTypes.TARGET_TYPES).orElseThrow());
    }

    @Test
    void settingsInvalidateEditsAndRespectDungeon() {
        start(false);
        assertEquals("[Lv1] Undead Graveyard Zombie 100/100❤", edit(ZOMBIE).orElseThrow().spans().getFirst().text());
        var styled = new Tag(1, ZOMBIE, List.of(new Span(ZOMBIE, 2, true)));
        assertEquals(new Span("[Lv1] Undead Graveyard Zombie 100/100❤", 2, true),
                game.services().nameTagText().edit(styled).orElseThrow().spans().getFirst());
        settings.set(MobTypes.TAGS, false);
        assertTrue(edit(ZOMBIE).isEmpty());
        settings.set(MobTypes.TAGS, true);
        settings.set(MobTypes.NAMES, "short");
        assertTrue(edit(ZOMBIE).orElseThrow().spans().getFirst().text().contains(" Und "));
        location("dungeon");
        assertTrue(edit(ZOMBIE).isEmpty());
        read(ZOMBIE);
        assertTrue(values.get(MobTypes.TARGET_TYPES).isEmpty());
        settings.set(MobTypes.DUNGEONS, true);
        assertTrue(edit(ZOMBIE).isPresent());
    }

    private static final Edit LATER = Edit.text(List.of(new Span("later", 0, false)));

    @Test
    void firstEditWinsOnlyWhenOurTagIsEligible() {
        start(false);
        var registry = game.services().nameTagText();
        try (var later = registry.add(Id.of("test.later"), tag -> Optional.of(LATER))) {
            String livid = "﴾ \uE07B\uE073 Livid 7M❤ ﴿";
            location("dungeon");
            assertEquals(LATER, edit(livid).orElseThrow());
            settings.set(MobTypes.DUNGEONS, true);
            assertFalse(LATER.equals(edit(livid).orElseThrow()));
            assertEquals(LATER, edit("1,234,567").orElseThrow());
            later.refresh();
            try (var hiding = registry.add(Id.of("test.hiding"), tag -> Optional.of(Edit.hide()))) {
                assertTrue(edit(livid).orElseThrow().hidden(), "hiding wins over new text");
                hiding.refresh();
            }
        }
    }

    @Test
    void nearestAndDemand() {
        start(false);
        assertTrue(game.session().mobs().wanted());
        read(ZOMBIE);
        assertEquals("Undead", values.get(MobTypes.TARGET_TYPES).orElseThrow());
        assertEquals("undead", values.get(MobTypes.TARGET_TYPE_IDS).orElseThrow());
        assertEquals("Smite", values.get(MobTypes.TARGET_ENCHANT).orElseThrow());
        settings.set(MobTypes.RANGE, 2L);
        read(ZOMBIE);
        assertTrue(values.get(MobTypes.TARGET_TYPES).isEmpty());
        settings.set(MobTypes.RANGE, 8L);
        read(ZOMBIE);
        settings.set(MobTypes.VALUES, false);
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(MobTypes.TARGET_TYPES).isEmpty());
        assertTrue(values.get(MobTypes.TARGET_TYPE_IDS).isEmpty());
        assertTrue(values.get(MobTypes.TARGET_ENCHANT).isEmpty());
    }

    @Test
    void damagedTargetWinsBeyondFallbackRange() {
        start(true);
        read(ZOMBIE, "[Lv30] \uE078 Enderman 2,000/2,000❤");
        read(ZOMBIE, "[Lv30] \uE078 Enderman 1,000/2,000❤");
        assertEquals("Enderman", values.get(MobHealth.TARGET_NAME).orElseThrow());
        assertEquals("Ender", values.get(MobTypes.TARGET_TYPES).orElseThrow());
    }

    @Test
    void diagnosticsAndResets() {
        start(false);
        assertEquals(0L, values.get(MobTypes.BAD_COLORS).orElseThrow());
        settings.set(MobTypes.COLORS, "undead=00FF00, nope=12, ender=zz");
        assertEquals(2L, values.get(MobTypes.BAD_COLORS).orElseThrow());
        assertEquals(new Span("Undead", 0x00FF00, false), edit(ZOMBIE).orElseThrow().spans().get(1));
        edit(JERRY.replace('\uE088', '\uE08A'));
        assertEquals("U+E08A", values.get(MobTypes.UNKNOWN).orElseThrow());
        read(ZOMBIE.replace("\uE084", "\uE084\uE089"));
        assertEquals("U+E089, U+E08A", values.get(MobTypes.UNKNOWN).orElseThrow());
        location("combat_1");
        assertTrue(values.get(MobTypes.TARGET_TYPES).isEmpty());
        assertTrue(values.get(MobTypes.UNKNOWN).isPresent());
        read(ZOMBIE);
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        assertTrue(values.get(MobTypes.TARGET_TYPES).isEmpty());
        assertTrue(values.get(MobTypes.UNKNOWN).isEmpty());
    }

    @Test
    void cardAdvice() {
        start(false);
        for (boolean mixed : List.of(false, true)) {
            read(ZOMBIE.replace("\uE084", mixed ? "\uE084\uE078" : "\uE084\uE081"));
            assertEquals(Ui.card(Ui.header("Mob types"), List.of(
                    Ui.row("Undead", "Smite"),
                    Ui.row(mixed ? "Ender" : "Skeletal", mixed ? "Ender Slayer" : "Smite"))), MobTypes.content(values));
        }
    }
}
