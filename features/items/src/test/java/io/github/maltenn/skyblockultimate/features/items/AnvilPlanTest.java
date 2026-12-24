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
        check(book("unknown", 5), book("unknown", 5), UNKNOWN, -1, "Unknown V + V → ?");
        assertEquals("Smite V + V → ?", AnvilPlan.text(new AnvilPlan.Step("smite", 5, 5, -1, UNKNOWN)));
    }

    @Test
    void specialKinds() {
        var wise = book("ultimate_wise", 4);
        check(wise, wise, UPGRADE, 5, "Ultimate Wise IV + IV → V");
        check(book("ultimate_wise", 5), book("ultimate_legion", 1), REPLACES_ULTIMATE, 1,
                "Ultimate Wise V replaced by Legion I");
        var sword = item("SWORD", "syphon", 4);
        check(sword, book("champion", 1), NOT_COMBINABLE, 0, "Champion can't be combined");
        check(sword, book("life_steal", 3), CONFLICT, 3, "Life Steal conflicts with Syphon");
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
}
