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
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Records how the HUD editor's canvas looks right now: every widget's preview where it will be
 * drawn (clamped, as in game) and its state, snap guides, the box-select rectangle and the
 * resolution-preview frame. Output is in real GUI pixels. The editor screen records it again after
 * each input event, not every frame; the controls on top are {@link EditorChrome}.
 *
 * <p>States (docs/design-system.md, "Editor"): an idle widget has only a faint edge, the one under
 * the pointer a clear one, the selection a focus ring two pixels outside with corner handles and a
 * name tag; hidden widgets are ghosts at a third of their opacity with a dashed edge; overlaps get a
 * warning tint where they meet, never a red frame; snap guides are thin accent lines.
 */
public final class HudEditorView {
    /** Opacity of a hidden widget's ghost. */
    static final float HIDDEN_OPACITY = 0.35f;
    /** Distance of the selection ring outside the widget. */
    static final float RING_GAP = 2;
    static final float HANDLE = 5;

    private HudEditorView() {
    }

    public static void paint(HudEditor editor, Theme theme, DrawList out) {
        paint(editor, theme, out, null);
    }

    /** @param measurer the game font, so the name tag fits its text; null to estimate */
    public static void paint(HudEditor editor, Theme theme, DrawList out, TextMeasurer measurer) {
        HudSpace space = editor.space();
        Rect screen = editor.screen();
        float view = editor.viewScale() * space.factor();
        float px = 1 / view;
        out.pushTransform(editor.viewOffsetX(), editor.viewOffsetY(), view);
        if (editor.preview() != null) {
            out.fillRect(0, 0, screen.width(), screen.height(), 0, theme.color(ThemeTokens.EDITOR_SCRIM));
            out.strokeRect(-px, -px, screen.width() + 2 * px, screen.height() + 2 * px, px, 0,
                    theme.color(ThemeTokens.BORDER));
        }
        Map<Id, Rect> rects = editor.rects();
        Set<Id> selection = editor.selection();
        Id hovered = editor.hovered();
        float radius = theme.number(ThemeTokens.RADIUS, 0);
        int accent = theme.color(ThemeTokens.ACCENT);
        DrawList preview = new DrawList();
        AlphaPainter fader = new AlphaPainter();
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
            preview.replay(entry.hidden() ? fader.wrap(out, HIDDEN_OPACITY) : out);
            out.popTransform();
            boolean selected = selection.contains(id);
            if (entry.hidden()) {
                dashed(drawn, px, theme.color(ThemeTokens.TEXT_MUTED), out);
            } else if (!selected) {
                int edge = id.equals(hovered) ? theme.color(ThemeTokens.FOCUS_RING) & 0x00FFFFFF | 0x99000000
                        : 0x22FFFFFF;
                out.strokeRect(drawn.x() - px, drawn.y() - px, drawn.width() + 2 * px, drawn.height() + 2 * px, px,
                        radius + px, edge);
            }
        }
        // Overlaps: a quiet warning tint where the widget you are working on meets another. Only
        // for the selected or hovered widget, so a crowded default layout does not shout.
        int tint = theme.color(ThemeTokens.WARNING) & 0x00FFFFFF | 0x40000000;
        for (List<Id> pair : editor.overlaps()) {
            boolean focus = selection.contains(pair.get(0)) || selection.contains(pair.get(1))
                    || hovered != null && pair.contains(hovered);
            if (!focus) {
                continue;
            }
            Rect a = rects.get(pair.get(0));
            Rect b = rects.get(pair.get(1));
            if (a == null || b == null) {
                continue;
            }
            Rect meet = intersection(PlacementResolver.clamp(a, screen), PlacementResolver.clamp(b, screen));
            if (meet != null) {
                out.fillRect(meet.x(), meet.y(), meet.width(), meet.height(), 0, tint);
            }
        }
        // Selection: ring outside the widget, handles when exactly one unlocked widget is selected.
        for (Id id : selection) {
            Rect r = rects.get(id);
            if (r == null) {
                continue;
            }
            Rect drawn = PlacementResolver.clamp(r, screen);
            float g = RING_GAP * px;
            out.strokeRect(drawn.x() - g, drawn.y() - g, drawn.width() + 2 * g, drawn.height() + 2 * g, px,
                    radius + g, theme.color(ThemeTokens.FOCUS_RING));
        }
        if (selection.size() == 1) {
            Id only = selection.iterator().next();
            Rect r = rects.get(only);
            WidgetLayout entry = editor.entry(only);
            if (r != null) {
                Rect drawn = PlacementResolver.clamp(r, screen);
                if (!entry.locked() && !editor.dragging()) {
                    float h = HANDLE * px;
                    for (Anchor a : new Anchor[] {Anchor.TOP_LEFT, Anchor.TOP_RIGHT, Anchor.BOTTOM_LEFT, Anchor.BOTTOM_RIGHT}) {
                        float cx = a.xIn(drawn);
                        float cy = a.yIn(drawn);
                        out.fillRect(cx - h / 2 - px, cy - h / 2 - px, h + 2 * px, h + 2 * px, 2 * px,
                                theme.color(ThemeTokens.TEXT_ON_ACCENT));
                        out.fillRect(cx - h / 2, cy - h / 2, h, h, px, accent);
                    }
                }
                tag(editor.catalog().name(only), measurer, drawn, px, screen, theme, out,
                        entry.hidden() ? ThemeTokens.TEXT_MUTED : ThemeTokens.ACCENT);
            }
        }
        int guide = accent & 0x00FFFFFF | 0xCC000000;
        for (Snapper.Guide g : editor.guides()) {
            if (g.vertical()) {
                out.fillRect(g.position() - px / 2, g.from(), px, g.to() - g.from(), 0, guide);
            } else {
                out.fillRect(g.from(), g.position() - px / 2, g.to() - g.from(), px, 0, guide);
            }
        }
        Rect marquee = editor.marquee();
        if (marquee != null) {
            out.fillRect(marquee.x(), marquee.y(), marquee.width(), marquee.height(), radius * px,
                    accent & 0x00FFFFFF | 0x26000000);
            out.strokeRect(marquee.x(), marquee.y(), marquee.width(), marquee.height(), px, radius * px,
                    accent & 0x00FFFFFF | 0xB0000000);
        }
        out.popTransform();
    }

    /** The selected widget's name in a small tag above it (below it at the top of the screen). */
    private static void tag(String name, TextMeasurer measurer, Rect drawn, float px, Rect screen, Theme theme, DrawList out,
                            io.github.maltenn.skyblockultimate.api.ui.ColorRef color) {
        float pad = 3 * px;
        float h = 11 * px;
        float w = (measurer != null ? measurer.width(name, false) : name.length() * 6) * px + 2 * pad;
        float y = drawn.y() - RING_GAP * px - h - 2 * px;
        if (y < 0) {
            y = drawn.bottom() + RING_GAP * px + 2 * px;
        }
        float x = Math.max(0, Math.min(drawn.x() - RING_GAP * px, screen.width() - w));
        out.fillRect(x, y, w, h, theme.number(ThemeTokens.RADIUS_SMALL, 0) * px,
                theme.color(ThemeTokens.SURFACE_RAISED) | 0xFF000000);
        out.text(name, x + pad, y + 2 * px, px, theme.color(color), false, TextShadow.NONE);
    }

    /** A dashed hairline around a rectangle: 3 on, 2 off. */
    private static void dashed(Rect r, float px, int argb, DrawList out) {
        float on = 3 * px;
        float step = 5 * px;
        for (float x = r.x(); x < r.right(); x += step) {
            float w = Math.min(on, r.right() - x);
            out.fillRect(x, r.y() - px, w, px, 0, argb);
            out.fillRect(x, r.bottom(), w, px, 0, argb);
        }
        for (float y = r.y(); y < r.bottom(); y += step) {
            float h = Math.min(on, r.bottom() - y);
            out.fillRect(r.x() - px, y, px, h, 0, argb);
            out.fillRect(r.right(), y, px, h, 0, argb);
        }
    }

    private static Rect intersection(Rect a, Rect b) {
        float x = Math.max(a.x(), b.x());
        float y = Math.max(a.y(), b.y());
        float r = Math.min(a.right(), b.right());
        float bt = Math.min(a.bottom(), b.bottom());
        return r > x && bt > y ? new Rect(x, y, r - x, bt - y) : null;
    }
}
