package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LayoutCodecTest {
    @Test
    void heldAndFutureScopesKeepFormatOne(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("hud_layout.json");
        String old = """
                {"format":1,"hud_scale":1.0,"constant_pixel_size":false,"base":{"a":{"target":"screen","at":"top_left","self":"top_left","x":8.0,"y":8.0,"scale":1.0}},"contexts":{}}""";
        Files.writeString(file, old);
        HudLayout original = LayoutCodec.load(file).orElseThrow().layout();
        var expected = new HudLayout();
        expected.put(null, Id.of("a"), WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 8, 8)));
        assertEquals(expected, original);
        LayoutCodec.save(file, original);
        assertEquals(old, Files.readString(file));
        HudLayout layout = sample();
        Id a = Id.of("a");
        layout.put(HeldLayer.GLOBAL, a, layout.base().get(a).withHidden(true));
        layout.put(HeldLayer.of(Id.of("island.garden")), a, layout.base().get(a));
        layout.put(Id.of("future.context"), a, layout.base().get(a).withLocked(true));
        LayoutCodec.save(file, layout);
        assertEquals(1, LayoutCodec.FORMAT);
        assertEquals(layout, LayoutCodec.load(file).orElseThrow().layout());
        assertEquals(layout, LayoutCodec.fromShareString(LayoutCodec.toShareString(layout)).layout());
    }

    private static HudLayout sample() {
        HudLayout layout = new HudLayout();
        layout.setHudScale(1.5f);
        layout.setConstantPixelSize(true);
        layout.put(null, Id.of("a"), WidgetLayout.of(Placement.screen(Anchor.TOP_RIGHT, -4, 4).withScale(1.25f)));
        layout.put(null, Id.of("b"), WidgetLayout.of(Placement.below(Id.of("a"), 2)).withLocked(true)
                .withStyle(new WidgetStyle(ColorRef.token("hud_background"), 3f, 2f, TextShadow.OUTLINE))
                .withShow(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS));
        layout.put(Id.of("island.garden"), Id.of("a"), WidgetLayout.of(new Placement(
                new Placement.Target.Vanilla(VanillaElement.HOTBAR), Anchor.TOP_CENTER, Anchor.BOTTOM_CENTER, 0, -2, 1))
                .withHidden(true).withStyle(new WidgetStyle(ColorRef.argb(0x80112233), null, null, null)));
        return layout;
    }

    @Test
    void roundTripsEverything() {
        HudLayout layout = sample();
        LayoutCodec.Loaded back = LayoutCodec.read(LayoutCodec.write(layout));
        assertTrue(back.problems().isEmpty());
        assertEquals(layout, back.layout());
        assertEquals(LayoutCodec.write(layout), LayoutCodec.write(back.layout()));
    }

    @Test
    void shareStringsRoundTripAndRejectJunk() {
        String share = LayoutCodec.toShareString(sample());
        assertTrue(share.startsWith(LayoutCodec.SHARE_PREFIX));
        assertEquals(sample(), LayoutCodec.fromShareString("  " + share + "\n").layout());
        assertThrows(IllegalArgumentException.class, () -> LayoutCodec.fromShareString("hello"));
        assertThrows(IllegalArgumentException.class, () -> LayoutCodec.fromShareString(LayoutCodec.SHARE_PREFIX + "!!!"));
    }

    @Test
    void aSizeThatIsNoNumberIsTheUsualOne() {
        assertEquals(1, LayoutCodec.read("{\"format\":1,\"hud_scale\":\"NaN\"}").layout().hudScale());
    }

    private static String card(String id, String target, int x, String more) {
        return "\"" + id + "\":{\"target\":\"" + target + "\",\"at\":\"top_left\",\"self\":\"top_left\",\"x\":" + x
                + ",\"y\":4,\"scale\":1.0" + more + "}";
    }

    private static void cards(String saved, String expected) {
        String base = "{\"format\":1,\"base\":{%s}}";
        var loaded = LayoutCodec.read(base.replace("%s", saved));
        assertTrue(loaded.problems().isEmpty(), loaded.problems().toString());
        assertEquals(LayoutCodec.read(base.replace("%s", expected)).layout(), loaded.layout());
        assertEquals(loaded.layout(), LayoutCodec.fromShareString(LayoutCodec.toShareString(loaded.layout())).layout());
    }

    /** Cookie and Bits and Bits left to earn are one card since 2026-12-28. */
    @Test
    void theOneBitsCardStandsWhereThePlayerHadOne() {
        String old = "items.cookie_bits", now = "everyday.bits", hidden = ",\"hidden\":true";
        cards(card(old, "screen", 7, ",\"locked\":true"), card(now, "screen", 7, ",\"locked\":true"));
        cards(card(old, "screen", 7, hidden), card(now, "screen", 7, hidden));
        cards(card(now, "screen", 9, ""), card(now, "screen", 9, ""));
        // Both: the one in sight, else the one that is left.
        cards(card(old, "screen", 7, "") + "," + card(now, "screen", 9, hidden), card(now, "screen", 7, ""));
        cards(card(old, "screen", 7, hidden) + "," + card(now, "screen", 9, ""), card(now, "screen", 9, ""));
        cards(card(old, "screen", 7, "") + "," + card(now, "screen", 9, ""), card(now, "screen", 9, ""));
        // One hung on the other, as it does by default.
        cards(card(old, "screen", 7, "") + "," + card(now, "widget:" + old, 0, ""), card(now, "screen", 7, ""));
        cards(card(old, "screen", 7, hidden) + "," + card(now, "widget:" + old, 0, ""), card(now, "screen", 7, ""));
        cards(card(now, "widget:" + old, 0, ""), card(now, "screen", 0, ",\"default\":true"));
        // What hung on the old card hangs on the new one.
        cards(card(old, "screen", 7, "") + "," + card("a", "widget:" + old, 0, ""),
                card(now, "screen", 7, "") + "," + card("a", "widget:" + now, 0, ""));
    }

    @Test
    void oneBrokenEntryDoesNotLoseTheRest() {
        String json = """
                {"format":1,"base":{
                  "good":{"target":"screen","at":"top_left","self":"top_left","x":1,"y":2},
                  "bad":{"target":"moon","at":"top_left","self":"top_left","x":1,"y":2},
                  "Bad Id":{"target":"screen","at":"top_left","self":"top_left","x":1,"y":2},
                  "add_on.widget":{"target":"widget:good","at":"bottom_left","self":"top_left","x":0,"y":0}
                }}""";
        LayoutCodec.Loaded loaded = LayoutCodec.read(json);
        assertEquals(2, loaded.problems().size());
        assertEquals(2, loaded.layout().base().size());
        assertThrows(IllegalArgumentException.class, () -> LayoutCodec.read("{\"format\":2}"));
    }

    @Test
    void savesAtomicallyAndFallsBackToTheBackup(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("hud_layout.json");
        LayoutCodec.save(file, sample());
        HudLayout second = sample();
        second.put(null, Id.of("c"), WidgetLayout.of(Placement.screen(Anchor.CENTER, 0, 0)));
        LayoutCodec.save(file, second);
        Files.writeString(file, "{ broken", StandardCharsets.UTF_8);
        assertEquals(sample(), LayoutCodec.load(file).orElseThrow().layout());
        assertTrue(LayoutCodec.load(dir.resolve("missing.json")).isEmpty());
    }

    @Test
    void oneBrokenPartDoesNotLoseTheCards() {
        String cards = "\"base\":{\"a\":{\"target\":\"screen\",\"at\":\"top_left\",\"self\":\"top_left\",\"x\":1,\"y\":2}}";
        for (String broken : List.of("\"hud_scale\":null", "\"hud_scale\":\"big\"", "\"hud_scale\":[]", "\"hud_scale\":\"NaN\"",
                "\"constant_pixel_size\":{}", "\"contexts\":[]", "\"contexts\":{\"island.garden\":7,\"Not An Id\":{}}")) {
            var loaded = LayoutCodec.read("{\"format\":1," + broken + "," + cards + "}");
            assertEquals(1, loaded.layout().base().size(), broken);
            assertEquals(1f, loaded.layout().hudScale(), broken);
            assertTrue(!loaded.problems().isEmpty(), broken);
        }
        var noBase = LayoutCodec.read("{\"hud_scale\":2,\"base\":[]}");
        assertEquals(2f, noBase.layout().hudScale());
        assertEquals(1, noBase.problems().size());
        for (String none : List.of("", "null", "[]", "7", "{\"format\":\"x\"}", "{\"format\":{}}")) {
            assertThrows(IllegalArgumentException.class, () -> LayoutCodec.read(none), none);
        }
    }

    @Test
    void impossibleSizesInAPastedStyleAreRefused() {
        for (String value : List.of("\"NaN\"", "\"Infinity\"", "1e39", "-5", "100000")) {
            for (String field : List.of("padding", "radius")) {
                var loaded = LayoutCodec.read("{\"base\":{\"a\":{\"target\":\"screen\",\"at\":\"top_left\",\"self\":\"top_left\","
                        + "\"x\":1,\"y\":2,\"style\":{\"" + field + "\":" + value + "}}}}");
                var style = loaded.layout().base().values().stream().map(WidgetLayout::style).findFirst().orElse(WidgetStyle.NONE);
                Float read = field.equals("padding") ? style.padding() : style.radius();
                assertTrue(read == null || read >= 0 && read <= WidgetStyle.MOST, field + " " + value + " became " + read);
            }
        }
    }

    @Test
    void aShareStringCannotExhaustStackOrMemory() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> LayoutCodec.fromShareString(share("", 40_000)));
        assertThrows(IllegalArgumentException.class,
                () -> LayoutCodec.fromShareString(share(" ".repeat(LayoutCodec.MAX_SHARE_BYTES + 1), 1)));
        String good = LayoutCodec.toShareString(sample());
        for (int end = LayoutCodec.SHARE_PREFIX.length(); end < good.length() - 2; end++) {
            String cut = good.substring(0, end);
            assertThrows(IllegalArgumentException.class, () -> LayoutCodec.fromShareString(cut));
        }
    }

    private static String share(String json, int members) throws Exception {
        var one = new java.io.ByteArrayOutputStream();
        try (var gzip = new java.util.zip.GZIPOutputStream(one)) {
            gzip.write(json.getBytes(StandardCharsets.UTF_8));
        }
        var all = new java.io.ByteArrayOutputStream();
        for (int i = 0; i < members; i++) all.write(one.toByteArray());
        return LayoutCodec.SHARE_PREFIX + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(all.toByteArray());
    }

    @Test
    void aCardThePlayerNeverMovedStaysThatAfterSaving() {
        HudLayout layout = new HudLayout();
        layout.put(null, Id.of("a"), WidgetLayout.byDefault(Placement.screen(Anchor.TOP_LEFT, 8, 8)).withHidden(true));
        assertEquals(layout, LayoutCodec.read(LayoutCodec.write(layout)).layout());
        assertTrue(LayoutCodec.read(LayoutCodec.write(layout)).layout().at(null, Id.of("a")).orElseThrow().atDefault());
    }
}
