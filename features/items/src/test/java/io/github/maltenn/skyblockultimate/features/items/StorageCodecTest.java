package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.StorageLayout.*;

import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StorageCodecTest {
    private final PageId id = new PageId(Kind.BACKPACK, 4);

    private StoragePage page(String name) {
        return new StoragePage(id, "Jumbo Backpack (Slot #4)", 45, List.of(
                new Slot(0, "minecraft:stone", Optional.empty(), 1, ""),
                new Slot(44, "minecraft:player_head", Optional.of("GEM"), 32, name)), 1234);
    }

    @Test
    void roundTripAndClip() {
        var page = page("a|b\\p\n✪\râœª");
        assertEquals(page, StorageCodec.decode(id, StorageCodec.encode(page)).orElseThrow());
        var clipped = StorageCodec.decode(id, StorageCodec.encode(page("x".repeat(70)))).orElseThrow();
        assertEquals("x".repeat(64), clipped.slots().getLast().name());
    }

    @Test
    void keepsDetailsAndTooltips() {
        var full = new StoragePage(id, "Jumbo Backpack (Slot #4)", 45, List.of(
                new Slot(3, "minecraft:bone", Optional.of("PET"), 1, "Bee", true,
                        Optional.of(new StoragePage.Details("BEE;4", Optional.of("abc"))),
                        List.of("§6Bee", "", "§7Grants §a+5 | more\\", "§8* Soulbound *")),
                new Slot(5, "minecraft:bone", Optional.of("PET"), 1, "Cow", false, true,
                        Optional.of(new StoragePage.Details("COW;1", Optional.empty())), List.of("Cow"))), 9);
        assertEquals(full, StorageCodec.decode(id, StorageCodec.encode(full)).orElseThrow());
        assertEquals("§6Bee", full.slots().getFirst().title());
        assertEquals("PET:BEE|minecraft:bone", full.slots().getFirst().icon());
        assertEquals("glint:PET:COW|minecraft:bone", full.slots().getLast().icon());
    }

    @Test
    void keepsWhatWasPutIntoGear() {
        var slots = List.of(new Slot(3, "minecraft:bow", Optional.of("BOW"), 1, "Bow", false, Optional.of(new StoragePage.Details("BOW",
                Optional.of("abc"), "{\"stars\":5,\"more\":{\"a\":\"b|c\\\\\"}}")), List.of("Bow", "\u00a77Lore")),
                new Slot(4, "minecraft:stone", Optional.of("STONE"), 64, "Stone"));
        var full = new StoragePage(id, "Jumbo Backpack (Slot #4)", 45, slots, 9);
        String text = StorageCodec.encode(full);
        assertTrue(text.startsWith("v4"), text);
        assertEquals(full, StorageCodec.decode(id, text).orElseThrow());
        assertTrue(StorageCodec.encode(page("Gem")).startsWith("v3"));
    }

    private static final String FIRST = "v1\nJumbo Backpack (Slot #4)|45|1234\n0|minecraft:stone||1|\n"
            + "44|minecraft:player_head|GEM|32|Gem";
    private static final String SECOND = "v2\nJumbo Backpack (Slot #4)|45|1234\n0|minecraft:stone||1||0||\n"
            + "44|minecraft:player_head|GEM|32|Gem|1|GEM_KEY|abc";

    @Test
    void stillReadsWhatOlderVersionsSaved() {
        assertEquals(page("Gem"), StorageCodec.decode(id, FIRST).orElseThrow());
        var second = StorageCodec.decode(id, SECOND).orElseThrow();
        assertEquals("GEM_KEY", second.slots().getLast().priceKey().orElseThrow());
        assertTrue(second.slots().getLast().soulbound());
        assertEquals(0, second.stock().entries().getFirst().upgrades().coins());
        assertEquals(0, second.stock().entries().getFirst().upgrades().missing());
        assertEquals(List.of(), second.slots().getLast().tip());
        assertEquals("Gem", second.slots().getLast().title());
        assertEquals(second, StorageCodec.decode(id, StorageCodec.encode(second)).orElseThrow());
        assertTrue(StorageCodec.decode(id, FIRST.replace("v1", "v2")).isEmpty());
        assertTrue(StorageCodec.decode(id, SECOND.replace("v2", "v1")).isEmpty());
    }

    @Test
    void rejectsBrokenPagesAsAUnit() {
        for (String bad : List.of("", "garbage", SECOND.replace("v2", "v9"), SECOND + "\n1|stone",
                SECOND + "\n0|stone||1|Duplicate|0||", SECOND + "\n45|stone||1|Outside|0||", SECOND + "\\",
                SECOND.replace("|45|", "|46|"), SECOND.replace("|32|", "|0|"), SECOND + "\\x",
                SECOND.replace("|1|GEM_KEY", "|7|GEM_KEY"))) {
            assertTrue(StorageCodec.decode(id, bad).isEmpty(), bad);
        }
        String good = StorageCodec.encode(page("Gem"));
        for (String bad : List.of("v3\n", "v3\n!", good.substring(0, good.length() / 2), good.replace("v3", "v2"),
                "v3\nAAAA" + good.substring(3), SECOND.replace("v2", "v3"))) {
            assertTrue(StorageCodec.decode(id, bad).isEmpty(), bad);
        }
    }

    @Test
    void aFullPageStaysSmallAndAnOddTooltipIsCut() {
        var slots = new java.util.ArrayList<Slot>();
        for (int i = 0; i < 45; i++) slots.add(StorageBrowserTest.sword(i, 1 + i % 7));
        var page = new StoragePage(id, "Jumbo Backpack (Slot #4)", 45, slots, 5);
        assertEquals(page, StorageCodec.decode(id, StorageCodec.encode(page)).orElseThrow());
        assertTrue(StorageCodec.encode(page).length() < 8_000, "" + StorageCodec.encode(page).length());
        var odd = new Slot(0, "minecraft:stone", Optional.empty(), 1, "Odd", false, Optional.empty(),
                java.util.Collections.nCopies(500, "x".repeat(200)));
        assertEquals(30, odd.tip().size());
    }
}
