package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.AnvilPlan.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;

class AnvilPlanTest {
    static SkyblockItem item(String type, String id, int level) {
        return ItemReader.read(Map.of("id", type, "enchantments", Map.of(id, level)),
                type.equals("SWORD") ? "Sword" : "Enchanted Book", List.of(id + level), 1).orElseThrow();
    }

    private static SkyblockItem two(String type, String id, int level, String other, int otherLevel) {
        return ItemReader.read(Map.of("id", type, "enchantments", Map.of(id, level, other, otherLevel)),
                type, List.of(id + level), 1).orElseThrow();
    }

    static SkyblockItem book(String id, int level) {
        return item("ENCHANTED_BOOK", id, level);
    }

    private void check(SkyblockItem left, SkyblockItem right, AnvilPlan.Kind kind, int level, String text) {
        var plan = AnvilPlan.plan(left, right, id -> OptionalInt.empty());
        var step = plan.steps().getFirst();
        assertEquals(kind, step.kind());
        assertEquals(level, step.result());
        assertEquals(text, AnvilPlan.text(step));
    }

    @Test
    void levelsAndCaps() {
        var four = book("sharpness", 4);
        var five = book("sharpness", 5);
        check(four, four, UPGRADE, 5, "Sharpness IV + IV → V");
        check(five, five, AT_CAP, 5, "Sharpness V at max for books");
        assertEquals(AT_CAP, AnvilPlan.plan(five, five, id -> OptionalInt.of(7)).steps().getFirst().kind());
        check(item("SWORD", "sharpness", 4), book("sharpness", 6), RAISE, 6, "Sharpness IV → VI");
        check(item("SWORD", "sharpness", 6), five, KEEP_WASTED, 6, "Sharpness VI kept · book V wasted");
        check(five, book("growth", 6), ADD, 6, "Growth VI added");
        check(book("critical", 6), book("critical", 6), AT_CAP, 6, "Critical VI at max for books");
        check(book("unknown", 5), book("unknown", 5), UNKNOWN, -1, "Unknown V + V");
        assertEquals("Smite V + V", AnvilPlan.text(new AnvilPlan.Step("smite", 5, 5, -1, UNKNOWN)));
    }

    @Test
    void topLevelsThatAreNeverCombinedAreAtTheirCap() {
        for (String id : List.of("experience", "life_steal", "syphon", "dedication", "fortune", "ultimate_flowstate")) {
            var step = AnvilPlan.plan(book(id, 3), book(id, 3), any -> OptionalInt.of(5)).steps().getFirst();
            assertEquals(AT_CAP, step.kind(), id);
            step = AnvilPlan.plan(book(id, 2), book(id, 2), any -> OptionalInt.of(5)).steps().getFirst();
            assertEquals(UPGRADE, step.kind(), id);
        }
        check(book("first_strike", 4), book("first_strike", 4), AT_CAP, 4, "First Strike IV at max for books");
        check(book("fire_aspect", 2), book("fire_aspect", 2), AT_CAP, 2, "Fire Aspect II at max for books");
        check(book("feather_falling", 5), book("feather_falling", 5), AT_CAP, 5, "Feather Falling V at max for books");
        check(book("feather_falling", 6), book("feather_falling", 6), UPGRADE, 7, "Feather Falling VI + VI → VII");
        check(book("feather_falling", 10), book("feather_falling", 10), AT_CAP, 10, "Feather Falling X at max for books");
        check(book("feast", 4), book("feast", 4), UPGRADE, 5, "Feast IV + IV → V");
    }

    @Test
    void specialKinds() {
        var wise = book("ultimate_wise", 4);
        check(wise, wise, UPGRADE, 5, "Ultimate Wise IV + IV → V");
        check(book("ultimate_wise", 5), book("ultimate_legion", 1), REPLACES_ULTIMATE, 1,
                "Ultimate Wise V replaced by Legion I");
        var sword = item("SWORD", "syphon", 4);
        check(sword, book("champion", 1), NOT_COMBINABLE, 0, "Champion can't be combined");
        check(sword, book("life_steal", 3), CONFLICT, 3, "Life Steal conflicts with Drain");
        check(item("SWORD", "PROSECUTE", 5), book("execute", 5), CONFLICT, 5, "Execute conflicts with Prosecute");
        check(book("looting_new", 4), book("looting_new", 4), UPGRADE, 5, "Looting IV + IV → V");
    }

    @Test
    void previewDiff() {
        var left = item("SWORD", "protection", 6);
        var plan = AnvilPlan.fromPreview(left, book("protection", 5), left);
        assertTrue(plan.fromPreview());
        assertEquals("Protection VI kept · book V wasted", AnvilPlan.text(plan.steps().getFirst()));
        assertTrue(AnvilPlan.fromPreview(left, book("growth", 1), left).steps().isEmpty());
        assertEquals(7, AnvilPlan.fromPreview(left, book("protection", 6), book("protection", 7))
                .steps().getFirst().result());
    }

    @Test
    void previewStillWarnsOfWhatIsLost() {
        var wise = book("ultimate_wise", 5);
        var swap = AnvilPlan.fromPreview(wise, book("ultimate_legion", 1), book("ultimate_legion", 1));
        assertEquals("Ultimate Wise V replaced by Legion I", AnvilPlan.text(swap.steps().getFirst()));
        assertTrue(swap.warning() && !swap.useful());
        var steal = AnvilPlan.fromPreview(book("life_steal", 3), book("syphon", 4), book("syphon", 4));
        assertEquals("Drain conflicts with Life Steal", AnvilPlan.text(steal.steps().getFirst()));
        assertTrue(steal.warning());
    }

    @Test
    void previewNamesWhatTheBookDidNotAdd() {
        var before = two("SWORD", "sharpness", 5, "ultimate_wise", 5);
        var after = two("SWORD", "sharpness", 6, "ultimate_wise", 5);
        var plan = AnvilPlan.fromPreview(before, two("ENCHANTED_BOOK", "sharpness", 6, "growth", 1), after);
        assertEquals(List.of("Sharpness V → VI", "Growth can't be combined"),
                plan.steps().stream().map(AnvilPlan::text).toList());
        assertTrue(plan.useful() && plan.warning());
    }
}
