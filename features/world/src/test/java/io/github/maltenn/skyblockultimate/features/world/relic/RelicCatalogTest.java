package io.github.maltenn.skyblockultimate.features.world.relic;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RelicCatalogTest {
    private static String read(String file) throws Exception {
        try (var stream = RelicCatalog.class.getResourceAsStream("/data/world/" + file)) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void bundledWithCredit() throws Exception {
        var relics = RelicCatalog.BUNDLED;
        assertEquals(28, relics.size());
        for (int i = 0; i < 28; i++) assertEquals(i + 1, relics.get(i).index());
        // Far enough apart that eight blocks never mean two of them at one relic.
        for (var a : relics) for (var b : relics)
            if (a != b) assertTrue(a.distance(b.center()) > 11, a + " " + b);
        String text = read("spider_relics.csv");
        assertTrue(text.contains("SkyHanni-REPO") && text.contains("cf1cf3a7c344fde3a1cff20dd811f41cff38f2d9"));
        assertTrue(read("spider_relics.LICENSE.txt").contains("Copyright (c) 2022 hannibal2"));
    }

    @Test
    void oneBadRowEmptiesTheList() throws Exception {
        String good = IntStream.rangeClosed(1, 28).mapToObj(i -> i + "," + i * 20 + ",60,0,SKYHANNI_REPO,").collect(Collectors.joining("\n"));
        assertEquals(28, RelicCatalog.parse("# comment\nindex,x,y,z,source,note\n" + good).size());
        for (String bad : new String[] {"", good.substring(good.indexOf('\n') + 1), good + "\n29,1,1,1,X,",
                good.replace("\n7,140,", "\n7,x,"), good.replace("\n7,140,", "\n7,120,"), good.replace("\n7,140,", "\n8,140,"),
                good.replace("SKYHANNI_REPO,\n3,", ",\n3,")})
            assertTrue(RelicCatalog.parse(bad).isEmpty(), bad);
    }
}
