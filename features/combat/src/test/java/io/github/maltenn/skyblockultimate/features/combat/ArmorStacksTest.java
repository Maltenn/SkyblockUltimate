package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.ArmorStacks.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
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

class ArmorStacksTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "crimson_isle", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void bar(String line) {
        game.accept(new Facts.Chat(GameText.of(line), true));
    }

    private void tab(String line) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Stats:"), GameText.of(" " + line))));
    }

    private List<Map<String, Object>> listen(String name) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("combat.stacks_" + name), events::add);
        return events;
    }

    @Test
    void alertsAndWithdrawal() {
        var full = listen("full");
        var dropping = listen("dropping");
        var lost = listen("lost");
        settings.set(FULL_ALERT, true);
        settings.set(ArmorStacks.DROPPING_ALERT, true);
        settings.set(LOST_ALERT, true);
        values.publish(SkyblockValues.ARMOR_CHESTPLATE).set(new SkyblockItem("CRIMSON_CHESTPLATE", Optional.empty(),
                "Crimson Chestplate", StackSetsTest.CRIMSON, 1, Optional.empty(), "", false, Optional.empty(),
                0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
        bar("7ᝐ");
        assertTrue(values.get(StackCard.CARD).orElseThrow().set().fromLore());
        assertTrue(StackCard.content(values).toString().contains("7/10 stacks"));
        bar("10ᝐ");
        bar("10ᝐ");
        assertEquals(List.of(Map.of("set", "Dominus", "max", 10L)), full);
        assertEquals("Dominus stacks full", values.get(Id.of("sbu.alert.line")).orElseThrow());
        now = now.plusMillis(2600);
        game.ticks(6);
        assertEquals(14L, values.get(STACKS_DECAY_TENTHS).orElseThrow());
        assertEquals(2L, values.get(STACKS_FULL_SECONDS).orElseThrow());
        assertEquals(1, dropping.size());
        assertEquals("Dominus stacks dropping", values.get(Id.of("sbu.alert.line")).orElseThrow());
        for (int i = 0; i < 4; i++) bar("159❈ Defense");
        assertEquals(List.of(Map.of("set", "Dominus", "from", 10L)), lost);
        assertEquals("Dominus stacks lost", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertEquals(List.of("sound PING"), game.alerts());
        assertEquals(0L, values.get(STACKS).orElseThrow());
        assertTrue(values.get(STACKS_DECAY_TENTHS).isEmpty());
        assertEquals(Element.EMPTY, StackCard.content(values));
    }

    @Test
    void bonusAndReset() {
        tab("Ferocity: 90");
        now = now.plusMillis(29950);
        game.ticks(600);
        assertTrue(values.get(FEROCITY_BASE).isEmpty());
        now = now.plusMillis(50);
        game.ticks(2);
        assertEquals(90, values.get(FEROCITY_BASE).orElseThrow());
        tab("Ferocity: \uE00B120");
        assertEquals(30, values.get(FEROCITY_BONUS).orElseThrow());
        assertNotEquals(Element.EMPTY, StackCard.content(values));
        tab("Ferocity: 90");
        assertEquals(Element.EMPTY, StackCard.content(values));
        bar("3⁑");
        assertEquals("Hydra Strike", values.get(STACKS_SET).orElseThrow());
        assertTrue(StackCard.content(values).toString().contains("~Hydra Strike"), "not read from the armor");
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.ticks(4);
        assertTrue(values.get(STACKS).isEmpty());
        assertTrue(values.get(FEROCITY_BASE).isEmpty());
        assertEquals(Element.EMPTY, StackCard.content(values));
    }

    @Test
    void sameCountSwapAndMutedRules() {
        var full = listen("full");
        var dropping = listen("dropping");
        settings.set(DROPPING_ALERT, false);
        bar("10ᝐ");
        bar("10⁑");
        game.ticks(2);
        assertEquals("Hydra Strike", values.get(STACKS_SET).orElseThrow());
        now = now.plusSeconds(3);
        game.ticks(4);
        assertEquals(2, full.size());
        assertEquals(1, dropping.size());
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
    }

    @Test
    void dungeonSkillsWidgetCarriesFerocity() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Skills: Catacombs 42: 12.3%"), GameText.of(" Ferocity: \uE00B75"))));
        assertEquals(75, values.get(FEROCITY).orElseThrow());
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Skills: Combat 50: MAX"), GameText.of(" Farming 60: MAX"))));
        assertEquals(75, values.get(FEROCITY).orElseThrow());
    }

    @Test
    void hintOnlyOnFirstActiveCard() {
        tab("Speed: 100");
        assertEquals(Element.EMPTY, StackCard.content(values));
        bar("5ᝐ");
        assertTrue(values.get(StackCard.CARD).orElseThrow().hint());
        bar("0ᝐ");
        bar("2ᝐ");
        assertFalse(values.get(StackCard.CARD).orElseThrow().hint());
    }
}
