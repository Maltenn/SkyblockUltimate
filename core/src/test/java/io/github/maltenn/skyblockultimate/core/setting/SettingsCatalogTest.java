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
            (key, fallback) -> key.equals("feature.dungeons.score") ? "Live score" : fallback);

    private static List<String> labels(List<SettingsCatalog.Row> rows) {
        return rows.stream().map(r -> r.kind().name().charAt(0) + " " + r.label()).toList();
    }

    @Test
    void listsModulesFeaturesAndTheirSettings() {
        assertEquals(List.of("S Dungeons", "F Live score", "O S alert", "S Garden", "F Pests", "O Alert at",
                "F Contest", "O Crops"), labels(CATALOG.rows("")));
        assertEquals(6, CATALOG.size());
        assertEquals("garden.pests.enabled", CATALOG.rows("").get(4).setting().id().value());
    }

    @Test
    void searchKeepsContext() {
        assertEquals(List.of("S Garden", "F Contest", "O Crops"), labels(CATALOG.rows("crops")));
        assertEquals(List.of("S Garden", "F Pests", "O Alert at"), labels(CATALOG.rows("PESTS")));
        assertEquals(List.of("S Dungeons", "F Live score", "O S alert"), labels(CATALOG.rows("live alert")));
        assertEquals(List.of(), labels(CATALOG.rows("nothing like this")));
    }
}
