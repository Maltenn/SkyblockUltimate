package io.github.maltenn.skyblockultimate.core.hud.editor;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.hud.PlacementResolver;
import io.github.maltenn.skyblockultimate.core.hud.Snapper;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Records how the HUD editor looks right now: every widget's preview where it will be drawn
 * (clamped, as in game), outlines, selection, corner handles, snap guides, the box-select
 * rectangle, overlap warnings and the resolution-preview frame. Output is in real GUI pixels.
 * The editor screen records it again after each input event, not every frame.
 */
public final class HudEditorView {
    private static final int GHOST = 0x60FFFFFF;
    private static final int OVERLAP = 0xC0FF5555;
    private static final int GUIDE = 0xFF55FFFF;

    private HudEditorView() {
    }

    public static void paint(HudEditor editor, Theme theme, DrawList out) {
        HudSpace space = editor.space();
        Rect screen = editor.screen();
        float view = editor.viewScale() * space.factor();
        out.pushTransform(editor.viewOffsetX(), editor.viewOffsetY(), view);
        if (editor.preview() != null) {
            out.fillRect(0, 0, screen.width(), screen.height(), 0, 0x40000000);
            out.strokeRect(-1, -1, screen.width() + 2, screen.height() + 2, 1, 0, theme.color(ThemeTokens.BORDER));
        }
        Map<Id, Rect> rects = editor.rects();
        Set<Id> selection = editor.selection();
        Set<Id> overlapping = new HashSet<>();
        for (List<Id> pair : editor.overlaps()) {
            overlapping.addAll(pair);
        }
        DrawList preview = new DrawList();
        for (Id id : editor.catalog().widgets()) {
            Rect placed = rects.get(id);
            if (placed == null) {
                continue;
            }
            WidgetLayout entry = editor.entry(id);
            Rect drawn = PlacementResolver.clamp(placed, screen);
            preview.clear();
            editor.catalog().paintPreview(id, preview);
            out.pushTransform(drawn.x(), drawn.y(), entry.placement().scale());
            out.append(preview);
            out.popTransform();
            int outline = entry.hidden() ? GHOST
                    : selection.contains(id) ? theme.color(ThemeTokens.ACCENT)
                    : overlapping.contains(id) ? OVERLAP
                    : entry.locked() ? theme.color(ThemeTokens.TEXT_MUTED) : theme.color(ThemeTokens.BORDER);
            if (entry.hidden()) {
                out.fillRect(drawn.x(), drawn.y(), drawn.width(), drawn.height(), 0, 0x80000000);
            }
            out.strokeRect(drawn.x(), drawn.y(), drawn.width(), drawn.height(), 1 / view, 0, outline);
        }
        if (selection.size() == 1) {
            Id only = selection.iterator().next();
            Rect r = rects.get(only);
            if (r != null && !editor.entry(only).locked()) {
                Rect drawn = PlacementResolver.clamp(r, screen);
                float h = HudEditor.HANDLE;
                for (Anchor a : new Anchor[] {Anchor.TOP_LEFT, Anchor.TOP_RIGHT, Anchor.BOTTOM_LEFT, Anchor.BOTTOM_RIGHT}) {
                    out.fillRect(a.xIn(drawn) - h / 2, a.yIn(drawn) - h / 2, h, h, 0, theme.color(ThemeTokens.ACCENT));
                }
                String name = editor.catalog().name(only);
                out.text(name, drawn.x(), Math.max(0, drawn.y() - 10), 1 / view, theme.color(ThemeTokens.TEXT), false,
                        TextShadow.SHADOW);
            }
        }
        for (Snapper.Guide g : editor.guides()) {
            if (g.vertical()) {
                out.fillRect(g.position(), g.from(), 1 / view, g.to() - g.from(), 0, GUIDE);
            } else {
                out.fillRect(g.from(), g.position(), g.to() - g.from(), 1 / view, 0, GUIDE);
            }
        }
        Rect marquee = editor.marquee();
        if (marquee != null) {
            out.fillRect(marquee.x(), marquee.y(), marquee.width(), marquee.height(), 0,
                    (theme.color(ThemeTokens.ACCENT) & 0x00FFFFFF) | 0x30000000);
            out.strokeRect(marquee.x(), marquee.y(), marquee.width(), marquee.height(), 1 / view, 0,
                    theme.color(ThemeTokens.ACCENT));
        }
        out.popTransform();
    }
}
