package io.github.maltenn.skyblockultimate.core.hud.editor;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.hud.PlacementResolver;
import io.github.maltenn.skyblockultimate.core.hud.Snapper;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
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
 * the pointer small corner marks, the selection a faint ring two pixels outside with stronger accent
 * corner marks (round 6: they say "move and resize" without the old square handles), a name tag
 * (the position while dragging) and a soft accent wash and glow; only cards on the HUD now are drawn (round 5), hidden
 * and idle ones are only in the widget list (a selected one shows, a hidden one with a dashed edge); overlaps get a
 * warning tint where they meet, never a red frame; snap guides are thin accent lines.
 */
public final class HudEditorView {
    /** Distance of the selection ring outside the widget. */
    static final float RING_GAP = 2;
    static final float HANDLE = 4;
    /** Corner mark length on a hovered card and on the selection, in GUI pixels (round 6). */
    static final float CORNER_HOVER = 5;
    static final float CORNER_SELECTED = 7;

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
        float radius = theme.number(ThemeTokens.RADIUS_HUD, theme.number(ThemeTokens.RADIUS, 0));
        int accent = theme.color(ThemeTokens.ACCENT);
        DrawList preview = new DrawList();
        // The selected cards are drawn last, so the card being worked on is never under another
        // (the same order widgetAt picks in).
        List<Id> order = new java.util.ArrayList<>(editor.widgets());
        order.sort(java.util.Comparator.comparing(selection::contains));
        int glow = theme.color(ThemeTokens.GLOW);
        for (Id id : order) {
            Rect placed = rects.get(id);
            if (placed == null || !editor.onCanvas(id)) {
                continue; // hidden and idle cards live in the widget list (round 5)
            }
            WidgetLayout entry = editor.entry(id);
            Rect drawn = PlacementResolver.clamp(placed, screen);
            boolean selected = selection.contains(id);
            float r = radius * entry.placement().scale();
            if (selected && editor.dragging()) {
                // The dragged card lifts: the only shadow a HUD card ever shows (section 4.5.5).
                Surfaces.dragShadow(out, theme, drawn.x(), drawn.y(), drawn.width(), drawn.height(), r);
            } else if (selected && glow >>> 24 != 0) {
                // The selected card sits in a soft indigo glow (round 3: the selection in the purple-blue family).
                out.shadow(drawn.x(), drawn.y(), drawn.width(), drawn.height(), r, 6 * px, 0, glow);
            }
            preview.clear();
            editor.catalog().paintPreview(id, preview);
            out.pushTransform(drawn.x(), drawn.y(), entry.placement().scale());
            preview.replay(out);
            out.popTransform();
            if (selected) {
                // An accent wash over the selected card, under its ring.
                out.fillRect(drawn.x(), drawn.y(), drawn.width(), drawn.height(), r, accent & 0x00FFFFFF | 0x1A000000);
            }
            if (entry.hidden()) {
                dashed(drawn, px, theme.color(ThemeTokens.TEXT_SECONDARY), out);
            } else if (!selected && id.equals(hovered)) {
                // Hover (round 6): four small corner marks, quiet, saying "this moves and resizes".
                corners(drawn, px, CORNER_HOVER, 1, theme.color(ThemeTokens.TEXT_SECONDARY) & 0x00FFFFFF | 0xA6000000,
                        theme.color(ThemeTokens.FOCUS_GAP) & 0x00FFFFFF | 0x59000000, out);
            }
            if (selected && !editor.catalog().live(id) && !editor.dragging()) {
                pill(measurer, drawn, px, screen, theme, out);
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
        // Selection (round 6, Marc: small corner markers, not the big squares): a faint ring and
        // stronger accent corner marks; a locked card keeps only the ring, since it cannot move.
        int gap = theme.color(ThemeTokens.FOCUS_GAP);
        int ring = theme.color(ThemeTokens.ACCENT_TEXT);
        int faint = ring & 0x00FFFFFF | 0x47000000;
        for (Id id : selection) {
            Rect r = rects.get(id);
            if (r == null) {
                continue;
            }
            Rect drawn = PlacementResolver.clamp(r, screen);
            float g = RING_GAP * px;
            Rect around = new Rect(drawn.x() - g, drawn.y() - g, drawn.width() + 2 * g, drawn.height() + 2 * g);
            out.strokeRect(around.x(), around.y(), around.width(), around.height(), px, radius + g, faint);
            if (!editor.entry(id).locked()) {
                corners(around, px, CORNER_SELECTED, 2, ring, gap & 0x00FFFFFF | 0x8C000000, out);
            }
        }
        if (selection.size() == 1) {
            Id only = selection.iterator().next();
            Rect r = rects.get(only);
            if (r != null) {
                tag(editor, only, measurer, PlacementResolver.clamp(r, screen), px, screen, theme, out);
            }
        }
        // Snap guides: 1 px guide segments over a dark underlay one device pixel wider each side,
        // so they show over the sky (section 9.13).
        int guide = theme.color(ThemeTokens.GUIDE);
        int under = theme.color(ThemeTokens.FOCUS_GAP) & 0x00FFFFFF | 0x40000000;
        float device = px / Math.max(1, space.guiScale());
        for (Snapper.Guide g : editor.guides()) {
            if (g.vertical()) {
                out.fillRect(g.position() - px / 2 - device, g.from(), px + 2 * device, g.to() - g.from(), 0, under);
                out.fillRect(g.position() - px / 2, g.from(), px, g.to() - g.from(), 0, guide);
            } else {
                out.fillRect(g.from(), g.position() - px / 2 - device, g.to() - g.from(), px + 2 * device, 0, under);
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

    /**
     * The selected card's name in a small tag above it (below it at the top of the screen): Body
     * text in {@code text} on {@code surface_raised}, so an untitled card (the default) still says
     * what it is.
     */
    private static void tag(HudEditor editor, Id only, TextMeasurer measurer, Rect drawn, float px, Rect screen, Theme theme,
                            DrawList out) {
        // While dragging, the tag shows where the card is (round 6: the strip no longer does).
        String name = editor.dragging()
                ? Math.round(drawn.x()) + ", " + Math.round(drawn.y())
                : editor.catalog().name(only);
        float pad = 4 * px;
        float h = 13 * px;
        float w = width(measurer, name, TextStyle.BODY) * px + 2 * pad;
        float y = drawn.y() - RING_GAP * px - h - 3 * px;
        if (y < 0) {
            return; // at the top edge the selection bar sits below; no room for a tag above
        }
        float x = Math.max(0, Math.min(drawn.x() - RING_GAP * px, screen.width() - w));
        // Never over another card (round 3: the tag hid the clock above the skill card).
        Rect at = new Rect(x, y, w, h);
        for (Map.Entry<Id, Rect> e : editor.rects().entrySet()) {
            if (!e.getKey().equals(only) && editor.onCanvas(e.getKey())
                    && PlacementResolver.clamp(e.getValue(), screen).intersects(at)) {
                return;
            }
        }
        Surfaces.fill(out, theme, Surfaces.Kind.RAISED, x, y, w, h, theme.number(ThemeTokens.RADIUS_SMALL, 0) * px,
                theme.color(ThemeTokens.SURFACE_RAISED) | 0xFF000000);
        out.text(name, x + pad, y + 2 * px, TextStyle.BODY.withSize(TextStyle.BODY.size() * px),
                theme.color(ThemeTokens.TEXT), TextShadow.NONE);
    }

    /**
     * The "Preview" pill 3 px under a card that shows preview values (section 9.13): 10 tall,
     * padding 4, surface at 88 %, a 1 px white 4 % edge, Caption text in text_secondary (round 3: never muted). Never shadowed
     * text over the world.
     */
    private static void pill(TextMeasurer measurer, Rect drawn, float px, Rect screen, Theme theme, DrawList out) {
        String label = "Preview";
        TextStyle caption = TextStyle.CAPTION;
        float h = 10 * px;
        float w = width(measurer, label, caption) * px + 8 * px;
        float y = drawn.bottom() + 3 * px;
        if (y + h > screen.height()) {
            return;
        }
        float x = drawn.x();
        float r = theme.number(ThemeTokens.RADIUS_SMALL, 0) * px;
        int surface = theme.color(ThemeTokens.SURFACE) & 0x00FFFFFF | 0xE0000000;
        out.fillRect(x, y, w, h, r, surface);
        out.strokeRect(x, y, w, h, px, r, 0x0AFFFFFF);
        out.text(label, x + 4 * px, y + 1 * px, caption.withSize(caption.size() * px),
                theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
    }

    private static float width(TextMeasurer measurer, String text, TextStyle style) {
        return measurer != null ? measurer.width(text, style) : text.length() * 6;
    }

    /**
     * Four L-shaped corner marks just outside a rectangle, {@code length} GUI pixels along each edge
     * and {@code thickness} thick, over a dark underlay one pixel wider so they read over the sky.
     */
    private static void corners(Rect r, float px, float length, float thickness, int argb, int under, DrawList out) {
        float l = length * px;
        float t = thickness * px;
        float x0 = r.x() - t;
        float y0 = r.y() - t;
        float x1 = r.right();
        float y1 = r.bottom();
        float[][] marks = {
            {x0, y0, l, t}, {x0, y0, t, l},
            {x1 + t - l, y0, l, t}, {x1, y0, t, l},
            {x0, y1, l, t}, {x0, y1 + t - l, t, l},
            {x1 + t - l, y1, l, t}, {x1, y1 + t - l, t, l},
        };
        if (under >>> 24 != 0) {
            for (float[] m : marks) {
                out.fillRect(m[0] - px, m[1] - px, m[2] + 2 * px, m[3] + 2 * px, 0, under);
            }
        }
        for (float[] m : marks) {
            out.fillRect(m[0], m[1], m[2], m[3], 0, argb);
        }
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
