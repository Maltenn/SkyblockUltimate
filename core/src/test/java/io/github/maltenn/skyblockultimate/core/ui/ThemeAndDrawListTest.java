package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Optional;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ThemeAndDrawListTest {
    @Test
    void builtInThemesDefineEveryColourToken() throws IllegalAccessException {
        for (Field f : ThemeTokens.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) && f.get(null) instanceof ColorRef.Token token) {
                assertTrue(Themes.VANILLA.defines(token.token()), "vanilla lacks " + token.token());
                assertTrue(Themes.MODERN.defines(token.token()), "modern lacks " + token.token());
            }
        }
    }

    @Test
    void childThemesInheritAndOverride() {
        assertEquals(0xFFFFFFFF, Themes.VANILLA.color(ThemeTokens.TEXT));
        assertEquals(Themes.VANILLA.color(ThemeTokens.BORDER), Themes.MODERN.parent().color(ThemeTokens.BORDER));
        assertEquals(0xFF7C74FF, Themes.MODERN.color(ThemeTokens.ACCENT));
        assertEquals(0f, Themes.MODERN.number(ThemeTokens.RADIUS, -1), "blocky since round 8");
        assertEquals(0f, Themes.VANILLA.number(ThemeTokens.RADIUS, -1));
        assertEquals(Theme.MISSING, Themes.VANILLA.color(Id.of("no_such_token")));
    }

    @Test
    void themesRoundTripThroughJson() {
        Theme mine = Themes.MODERN.derive(Id.of("mine"), Map.of(Id.of("accent"), 0xFFE0AF68), Map.of("radius", 6f));
        String json = ThemeCodec.write(mine);
        Theme back = ThemeCodec.read(json, id -> id.equals(Themes.MODERN.id()) ? Themes.MODERN : null);
        assertEquals(0xFFE0AF68, back.color(ThemeTokens.ACCENT));
        assertEquals(6f, back.number("radius", 0));
        assertEquals(Themes.MODERN.color(ThemeTokens.SURFACE), back.color(ThemeTokens.SURFACE));
        assertEquals(json, ThemeCodec.write(back));
    }

    @Test
    void badThemesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ThemeCodec.read("{\"id\":\"x\",\"parent\":\"nope\"}", id -> null));
        assertThrows(IllegalArgumentException.class, () -> ThemeCodec.read("{\"id\":\"x\",\"colors\":{\"text\":\"red\"}}", id -> null));
        assertThrows(IllegalArgumentException.class, () -> ThemeCodec.read("{\"format\":99,\"id\":\"x\"}", id -> null));
        assertEquals(0xFF112233, ThemeCodec.parseColor("#112233"));
    }

    @Test
    void drawListReplaysInOrderAndIsReusable() {
        DrawList list = new DrawList();
        for (int round = 0; round < 3; round++) {
            list.clear();
            list.pushTransform(10, 20, 2);
            list.fillRect(0, 0, 5, 5, 1, 0xFF000000);
            list.fillRect(0, 0, 5, 5, 0, 0x00FFFFFF); // fully transparent: dropped
            list.text("hi", 1, 2, 1, 0xFFFFFFFF, true, TextShadow.OUTLINE);
            list.item("minecraft:stone", 3, 4, 16);
            list.pushClip(0, 0, 1, 1);
            list.strokeRect(0, 0, 2, 2, 1, 0, 0xFF00FF00);
            list.popClip();
            list.popTransform();
        }
        RecordingPainter rec = new RecordingPainter();
        list.replay(rec);
        assertEquals(List.of("transform 10,20 x2", "fill 0,0 5x5 #FF000000", "text hi 1,2 #FFFFFFFF",
                "item minecraft:stone 3,4", "clip 0,0 1x1", "stroke 0,0 2x2 #FF00FF00", "unclip", "untransform"),
                rec.calls);
        DrawList copy = new DrawList();
        copy.append(list);
        RecordingPainter rec2 = new RecordingPainter();
        copy.replay(rec2);
        assertEquals(rec.calls, rec2.calls);
    }

    @Test
    void wornSetReachesThePainterAndFallsBackToIcons() {
        var pieces = List.of(new WornPiece("HELM", Optional.empty()), WornPiece.NONE,
                new WornPiece("LEGS", Optional.empty()), new WornPiece("BOOTS", Optional.empty()));
        DrawList list = new DrawList();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var node = layout.layout(new Element.WornSet(pieces, 20, 80), Constraints.UNBOUNDED);
        assertEquals(20, node.width());
        assertEquals(80, node.height());
        layout.paint(node, 10, 0, Themes.MODERN, list);
        list.item("AFTER", 0, 0, 16);
        RecordingPainter rec = new RecordingPainter();
        list.replay(rec);
        assertEquals(List.of("item HELM 12,2", "item LEGS 12,42", "item BOOTS 12,62", "item AFTER 0,0"), rec.calls);
        assertThrows(IllegalArgumentException.class, () -> new Element.WornSet(List.of(), 1, 1));
    }

    @Test
    void cardsBesideAMenuAreSolid() {
        for (Theme theme : List.of(Themes.MODERN, Themes.LITE, Themes.VANILLA)) {
            Theme solid = Themes.solidCards(theme);
            int before = theme.color(ThemeTokens.HUD_BACKGROUND);
            assertEquals(before | 0xFF000000, solid.color(ThemeTokens.HUD_BACKGROUND));
            assertEquals(theme.color(ThemeTokens.TEXT), solid.color(ThemeTokens.TEXT));
            assertSame(solid, Themes.solidCards(solid));
        }
        Theme bare = Themes.MODERN.derive(Id.of("bare"), Map.of(Id.of("hud_background"), 0), Map.of());
        assertSame(bare, Themes.solidCards(bare));
    }
}
