package io.github.maltenn.skyblockultimate.core.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SettingsCatalogTest {
    private static final Setting<Boolean> S_ALERT = Setting.toggle("dungeons.score.s_alert", true);
    private static final Setting<Long> ALERT_AT = Setting.wholeNumber("garden.pests.alert_at", 4, 0, 8);
    private static final Setting<String> CROPS = Setting.text("garden.contest.crops", "");

    private static FeatureDescriptor feature(String id, Setting<?>... settings) {
        return new FeatureDescriptor(Id.of(id), Scope.always(), RulesRating.SAFE, true, () -> ctx -> { },
                () -> List.of(settings));
    }

    private static final SettingsCatalog CATALOG = new SettingsCatalog(List.of(
            new ModuleDescriptor(Id.of("garden"), Set.of(), List.of(feature("garden.pests", ALERT_AT),
                    feature("garden.contest", CROPS))),
            new ModuleDescriptor(Id.of("dungeons"), Set.of(), List.of(feature("dungeons.score", S_ALERT)))),
            (key, fallback) -> switch (key) {
                case "feature.dungeons.score" -> "Live score";
                case "setting.garden.pests.alert_at.desc" -> "Warn when this many pests are out.";
                default -> fallback;
            });

    private static List<String> labels(List<SettingsCatalog.Row> rows) {
        return rows.stream().map(r -> r.kind().name().charAt(0) + " " + r.label()).toList();
    }

    @Test
    void listsModulesFeaturesAndTheirSettings() {
        // Areas follow the sidebar order (garden before dungeons), not the alphabet.
        assertEquals(List.of("S Garden", "F Pests", "O Alert at", "F Contest", "O Crops", "S Dungeons",
                "F Live score", "O S alert"), labels(CATALOG.rows("")));
        assertEquals(6, CATALOG.size());
        assertEquals("garden.pests.enabled", CATALOG.rows("").get(1).setting().id().value());
    }

    @Test
    void areasFeaturesAndDescriptions() {
        assertEquals(List.of(new SettingsCatalog.Area("garden", "Garden"), new SettingsCatalog.Area("dungeons", "Dungeons")),
                CATALOG.areas());
        assertEquals("garden", CATALOG.areaNamed(" GARDEN ").orElseThrow().module());
        assertEquals("dungeons", CATALOG.areaNamed("dungeons").orElseThrow().module());
        assertEquals(java.util.Optional.empty(), CATALOG.areaNamed("gard"));
        List<List<SettingsCatalog.Row>> garden = CATALOG.features("garden");
        assertEquals(2, garden.size());
        assertEquals(List.of("F Pests", "O Alert at"), labels(garden.get(0)));
        assertEquals("Warn when this many pests are out.", garden.get(0).get(1).description());
        assertEquals("", garden.get(1).get(1).description());
    }

    @Test
    void searchKeepsContext() {
        assertEquals(List.of("S Garden", "F Contest", "O Crops"), labels(CATALOG.rows("crops")));
        assertEquals(List.of("S Garden", "F Pests", "O Alert at"), labels(CATALOG.rows("PESTS")));
        assertEquals(List.of("S Dungeons", "F Live score", "O S alert"), labels(CATALOG.rows("live alert")));
        assertEquals(List.of(), labels(CATALOG.rows("nothing like this")));
    }

    @Test
    void npcValuation() {
        var catalog = new SettingsCatalog(List.of(new ModuleDescriptor(Id.of("items"), Set.of(),
                List.of(feature("items.value")))), (key, fallback) -> fallback);
        var row = catalog.rows("ironman").getLast();
        assertEquals("prices.valuation", row.setting().id().value());
        assertEquals("Item values", row.label());
        assertEquals("auto", row.setting().defaultValue());
    }
}
