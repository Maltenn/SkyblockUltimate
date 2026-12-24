package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SoulCatalogTest {
    @Test
    void bundledAndSample() {
        assertEquals(0, SoulCatalog.BUNDLED.skipped());
        assertEquals(52, SoulCatalog.BUNDLED.souls().size());
        var result = SoulCatalog.csv("# test\nZone,✔ A,,,,WIKI,\nZone,B,1,2,3,RECORDED,note\nbad\nZ,C,1,,3,WIKI,");
        assertEquals(2, result.skipped());
        assertEquals(2, result.souls().size());
        assertEquals("A", result.souls().getFirst().name());
        assertTrue(result.souls().getFirst().pos().isEmpty());
        assertEquals("1,2,3", result.souls().getLast().pos().orElseThrow().encode());
    }

    @Test
    void openDataWithCredit() throws Exception {
        assertEquals(1, SoulCatalog.csv("Zone,A,1,2,3,SKYHANNI_REPO,").souls().size());
        assertEquals(1, SoulCatalog.csv("Zone,A,1,2,3,SOMEWHERE,").skipped());
        var souls = SoulCatalog.BUNDLED.souls();
        // One name is in two zones, and the Rift Guide's page has to find its own.
        assertEquals(52, souls.stream().map(SoulCatalog.Soul::key).distinct().count());
        assertEquals(2, souls.stream().filter(s -> s.name().equals("Fleespook")).count());
        for (var soul : souls) {
            assertTrue(GuideBook.ZONES.contains(soul.zone()), soul.zone());
            assertTrue(soul.pos().isPresent(), soul.name());
        }
        try (var csv = SoulCatalog.class.getResourceAsStream("/data/world/enigma_souls.csv");
                var licence = SoulCatalog.class.getResourceAsStream("/data/world/enigma_souls.LICENSE.txt")) {
            String text = new String(csv.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(text.contains("SkyHanni-REPO") && text.contains("cf1cf3a7c344fde3a1cff20dd811f41cff38f2d9"));
            assertTrue(new String(licence.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
                    .contains("Copyright (c) 2022 hannibal2"));
        }
    }

    /** Names as SkyHanni's tests and ours have them, joined with the bundled places. */
    @Test
    void joinsMenuNames() {
        var book = SoulBook.restore(SoulCatalog.BUNDLED.souls(), "", java.util.Map.of());
        book.page("Wyld Woods", java.util.Map.of("Tough Bark", true, "Woods Flower Pot Soul", false, "fleespook", true));
        book.page("West Village", java.util.Map.of("2 Players Soul", true));
        book.page("Stillgore Château", java.util.Map.of("Castle Balloons", false));
        book.page("Village Plaza", java.util.Map.of("Lonely Ävaeìkx", true));
        assertEquals(52, book.known());
        assertEquals("2 Players Soul", book.named("West Village", "2 Players").orElseThrow().label());
        for (String[] name : new String[][] {{"Wyld Woods", "Tough Bark"}, {"Wyld Woods", "Fleespook"},
                {"West Village", "2 Players"}, {"Village Plaza", "Lonely Avaeikx"}})
            assertTrue(book.done(book.named(name[0], name[1]).orElseThrow()), name[1]);
        assertFalse(book.done(book.named("Mountaintop", "Fleespook").orElseThrow()));
        assertTrue(book.checked(book.named("Wyld Woods", "Woods Flower Pot").orElseThrow()));
        assertEquals(4, book.found());
    }

    @Test
    void importBounds() {
        var result = SoulCatalog.imports(" Z / A = -10000, -64, 2 ; B=1,319,10000\nC=1,2,3\n"
                + "D=1,320,3;E=1,-65,3;F=-10001,0,0;G=0,0,10001;H=no;=1,2,3");
        assertEquals(6, result.skipped());
        assertEquals(3, result.souls().size());
        assertEquals("Z", result.souls().getFirst().zone());
        assertEquals("", result.souls().getLast().zone());
    }
}
