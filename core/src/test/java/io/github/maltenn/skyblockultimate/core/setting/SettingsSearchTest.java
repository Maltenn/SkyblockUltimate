package io.github.maltenn.skyblockultimate.core.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SettingsSearchTest {
    private static final Map<String, String> TEXT = Map.of(
            "settings.same_words", "hp health; colour color",
            "feature.combat.health", "Mob health",
            "feature.combat.damage", "Damage numbers",
            "feature.combat.damage.desc", "Shortens the numbers over mobs you hit. Health stays.",
            "feature.performance.armor", "Hide armor",
            "feature.performance.armor.words", "invisible helmet skin",
            "setting_word.hud", "Show card",
            "setting.combat.health.color_low", "Low health colour");

    private static FeatureDescriptor feature(String id, Setting<?>... settings) {
        return new FeatureDescriptor(Id.of(id), Scope.always(), RulesRating.SAFE, true, () -> ctx -> { },
                () -> List.of(settings));
    }

    private static final SettingsCatalog CATALOG = new SettingsCatalog(List.of(
            new ModuleDescriptor(Id.of("combat"), Set.of(), List.of(
                    feature("combat.damage", Setting.toggle("combat.damage.hud", true)),
                    feature("combat.health", Setting.toggle("combat.health.hud", true),
                            Setting.color("combat.health.color_low", "")))),
            new ModuleDescriptor(Id.of("performance"), Set.of(), List.of(
                    feature("performance.armor", Setting.choice("performance.armor.who", "others", "others", "everyone"))))),
            TEXT::getOrDefault);

    private static String first(String query) {
        return CATALOG.rows(query).stream().filter(r -> r.kind() == SettingsCatalog.Kind.FEATURE).findFirst()
                .map(SettingsCatalog.Row::label).orElse("");
    }

    @Test
    void theNameBeatsTheDescription() {
        assertEquals("Mob health", first("health"));
        assertEquals("Mob health", first("hp"));
        assertEquals("Damage numbers", first("damage"));
    }

    @Test
    void searchWordsEndingsTyposAndQuestionsAllFind() {
        assertEquals("Hide armor", first("helmets"));
        assertEquals("Hide armor", first("invisble"));
        assertEquals("Hide armor", first("how do I turn off armor"));
        assertEquals("Hide armor", first("armor everyone"));
        assertEquals("Mob health", first("color"));
        assertEquals("", first("zeppelin"));
        assertTrue(SettingsSearch.close("scoreborad", "scoreboard"));
        assertFalse(SettingsSearch.close("pet", "pest"));
    }

    /** Other mods call everything a display, an overlay or a solver. */
    @Test
    void wordsForAnyFeatureNeverHideOne() {
        assertEquals("Mob health", first("health display"));
        assertEquals("Hide armor", first("armor overlay"));
        assertEquals("", first("overlay"));
    }

    @Test
    void askingForChangesIsNoSearchForAFeature() {
        for (String asked : List.of("changed", "Changed settings", "what have I changed", "what did i change", "modified")) {
            assertTrue(SettingsSearch.asksForChanges(asked), asked);
        }
        for (String asked : List.of("", "change color", "changed lines", "change")) {
            assertFalse(SettingsSearch.asksForChanges(asked), asked);
        }
    }

    @Test
    void aSharedWordNamesTheSameSettingEverywhere() {
        assertEquals("Show card", CATALOG.features("combat").get(0).get(1).label());
        assertEquals("Low health colour", CATALOG.features("combat").get(1).get(2).label());
    }

    @Test
    void fineTuningWaitsBehindOneRowOnlyWhenThereIsMuch() {
        Setting<?>[] few = {Setting.toggle("a.b.x", true), Setting.wholeNumber("a.b.n", 1, 0, 9)};
        assertEquals(0, split(few).more().size());
        Setting<?>[] many = {Setting.toggle("a.b.x", true), Setting.toggle("a.b.y", true).more(),
                Setting.wholeNumber("a.b.n", 1, 0, 9), Setting.wholeNumber("a.b.m", 1, 0, 9).main(),
                Setting.color("a.b.color", ""), Setting.choice("a.b.c", "p", "p", "q"), Setting.number("a.b.r", 1, 0, 9)};
        SettingsCatalog.Split split = split(many);
        assertEquals(List.of("X", "M", "C"), split.main().stream().map(SettingsCatalog.Row::label).toList());
        assertEquals(List.of("Y", "N", "Color", "R"), split.more().stream().map(SettingsCatalog.Row::label).toList());
    }

    private static SettingsCatalog.Split split(Setting<?>... settings) {
        var rows = new SettingsCatalog(List.of(new ModuleDescriptor(Id.of("a"), Set.of(),
                List.of(feature("a.b", settings)))), (key, fallback) -> fallback).features("a").getFirst();
        return SettingsCatalog.split(rows.subList(1, rows.size()));
    }
}
