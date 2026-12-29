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
 * <p>States (docs/design-system.md, "Editor", round 8): an idle card is only the card, the one under
 * the pointer gets four thin corner marks, a selected one a single accent outline with heavier
 * corners that snaps shut around it; its name and switches are in the selection bar
 * ({@link EditorChrome}). Only cards on the HUD now are drawn, hidden and idle ones are only in the
 * widget list (a selected one shows, a hidden one with a dashed edge). Overlaps get a warning tint
 * where they meet, never a red frame. While dragging, a tag shows the position and snap guides run
 * between the edges that line up, with a small square at each end.
 */
public final class HudEditorView {
    /** How present the always-on cards are while another activity is open. */
    private static final float BACKGROUND = 0.4f;
    static final float HANDLE = 4;
    /** Corner mark length on a hovered card and on the selection, in GUI pixels. */
    static final float CORNER_HOVER = 4;
    static final float CORNER_SELECTED = 6;
    /** How far outside the card the corner marks start when it is picked. */
    private static final float GRIP_FROM = 5;

    private HudEditorView() {
    }

    public static void paint(HudEditor editor, Theme theme, DrawList out) {
        paint(editor, theme, out, null);
    }

    /** @param measurer the game font, so the position tag fits its text; null to estimate */
    public static void paint(HudEditor editor, Theme theme, DrawList out, TextMeasurer measurer) {
        paint(editor, theme, out, measurer, null);
    }

    /** @param motion the canvas motion, updated by the caller; null to draw everything in place */
    public static void paint(HudEditor editor, Theme theme, DrawList out, TextMeasurer measurer, CanvasMotion motion) {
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
        float radius = Surfaces.hudRadius(theme);
        int accent = theme.color(ThemeTokens.ACCENT);
        // Snap guides: 1 px lines with a small square at each end (round 8), over a dark underlay so
        // they show over the sky (section 9.13), and under the cards, so they never cross a value.
        int guide = theme.color(ThemeTokens.GUIDE);
        int under = theme.color(ThemeTokens.FOCUS_GAP) & 0x00FFFFFF | 0x66000000;
        for (Snapper.Guide g : editor.guides()) {
            float a = g.from();
            float b = g.to();
            float at = g.position() - px / 2;
            if (g.vertical()) {
                out.fillRect(at - px, a, 3 * px, b - a, 0, under);
                out.fillRect(at, a, px, b - a, 0, guide);
                cap(out, at, a, px, guide, under);
                cap(out, at, b - px, px, guide, under);
            } else {
                out.fillRect(a, at - px, b - a, 3 * px, 0, under);
                out.fillRect(a, at, b - a, px, 0, guide);
                cap(out, a, at, px, guide, under);
                cap(out, b - px, at, px, guide, under);
            }
        }
        DrawList preview = new DrawList();
        // The selected cards are drawn last, so the card being worked on is never under another
        // (the same order widgetAt picks in).
        List<Id> order = new java.util.ArrayList<>(editor.widgets());
        order.sort(java.util.Comparator.comparing(selection::contains));
        for (Id id : order) {
            Rect placed = rects.get(id);
            if (placed == null || !editor.onCanvas(id)) {
                if (motion != null) {
                    motion.forget(id);
                }
                continue; // hidden and idle cards live in the widget list (round 5)
            }
            WidgetLayout entry = editor.entry(id);
            boolean selected = selection.contains(id);
            Rect drawn = shown(motion, id, PlacementResolver.clamp(placed, screen), selected && editor.dragging(), theme);
            float r = radius * entry.placement().scale();
            if (selected && editor.dragging()) {
                // The dragged card lifts: the only shadow a HUD card ever shows (section 4.5.5).
                Surfaces.dragShadow(out, theme, drawn.x(), drawn.y(), drawn.width(), drawn.height(), r);
            }
            preview.clear();
            float width = placed.width() / entry.placement().scale();
            if (editor.docked(id)) {
                editor.catalog().paintDocked(editor.face(id), width, editor.onBoard(id), preview);
            } else {
                editor.catalog().paintPreview(editor.face(id), width, preview);
            }
            out.pushTransform(drawn.x(), drawn.y(), entry.placement().scale());
            preview.replay(editor.background(id) ? new io.github.maltenn.skyblockultimate.core.ui.AlphaPainter()
                    .wrap(out, BACKGROUND) : out);
            out.popTransform();
            if (editor.off(id)) {
                dashed(drawn, px, theme.color(ThemeTokens.TEXT_SECONDARY), out);
            } else if (!selected && id.equals(hovered)) {
                // Hover: four thin corner marks saying "this moves and resizes".
                corners(drawn, px, CORNER_HOVER, 1, theme.color(ThemeTokens.TEXT) & 0x00FFFFFF | 0xD9000000,
                        theme.color(ThemeTokens.FOCUS_GAP) & 0x00FFFFFF | 0x73000000, out);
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
        // Selection (round 8): one accent outline on the card's edge whose corners are heavier, over a
        // dark hairline so it reads on any card and any world. A locked card has no corners: it cannot move.
        int gap = theme.color(ThemeTokens.FOCUS_GAP) & 0x00FFFFFF;
        int ring = theme.color(ThemeTokens.ACCENT_TEXT);
        float grip = motion == null ? 1 : motion.grip();
        for (Id id : selection) {
            Rect r = rects.get(id);
            if (r == null) {
                continue;
            }
            Rect drawn = shown(motion, id, PlacementResolver.clamp(r, screen), editor.dragging(), theme);
            out.strokeRect(drawn.x() - 2 * px, drawn.y() - 2 * px, drawn.width() + 4 * px, drawn.height() + 4 * px,
                    px, 0, gap | 0x80000000);
            out.strokeRect(drawn.x() - px, drawn.y() - px, drawn.width() + 2 * px, drawn.height() + 2 * px,
                    px, 0, ring & 0x00FFFFFF | Math.round(0xC0 * grip) << 24);
            if (!editor.entry(id).locked()) {
                float g = (1 - grip) * GRIP_FROM * px;
                Rect around = new Rect(drawn.x() - g, drawn.y() - g, drawn.width() + 2 * g, drawn.height() + 2 * g);
                corners(around, px, CORNER_SELECTED, 2, ring, gap | 0x80000000, out);
            }
        }
        if (selection.size() == 1 && editor.dragging()) {
            Id only = selection.iterator().next();
            Rect r = rects.get(only);
            if (r != null) {
                position(measurer, PlacementResolver.clamp(r, screen), px, screen, theme, out);
            }
        }
        Rect marquee = editor.marquee();
        if (marquee != null) {
            out.fillRect(marquee.x(), marquee.y(), marquee.width(), marquee.height(), 0,
                    accent & 0x00FFFFFF | 0x26000000);
            out.strokeRect(marquee.x(), marquee.y(), marquee.width(), marquee.height(), px, 0,
                    accent & 0x00FFFFFF | 0xB0000000);
        }
        out.popTransform();
    }

    private static Rect shown(CanvasMotion motion, Id id, Rect place, boolean held, Theme theme) {
        return motion == null ? place : motion.card(id, place, held, theme);
    }

    /** The 3 x 3 square that ends a snap guide, around its last pixel. */
    private static void cap(DrawList out, float x, float y, float px, int guide, int under) {
        out.fillRect(x - 2 * px, y - 2 * px, 5 * px, 5 * px, 0, under);
        out.fillRect(x - px, y - px, 3 * px, 3 * px, 0, guide);
    }

    /** Where the dragged card is, in a small tag above it (below it at the top of the screen). */
    private static void position(TextMeasurer measurer, Rect drawn, float px, Rect screen, Theme theme, DrawList out) {
        String at = Math.round(drawn.x()) + ", " + Math.round(drawn.y());
        float pad = 4 * px;
        float h = 13 * px;
        float w = width(measurer, at, TextStyle.BODY) * px + 2 * pad;
        float y = drawn.y() - h - 4 * px;
        if (y < 0) {
            y = drawn.bottom() + 4 * px;
        }
        float x = Math.max(0, Math.min(drawn.x() - px, screen.width() - w));
        Surfaces.fill(out, theme, Surfaces.Kind.RAISED, x, y, w, h, theme.number(ThemeTokens.RADIUS_SMALL, 0) * px,
                theme.color(ThemeTokens.SURFACE_RAISED) | 0xFF000000);
        out.text(at, x + pad, y + 2 * px, TextStyle.BODY.withSize(TextStyle.BODY.size() * px),
                theme.color(ThemeTokens.TEXT), TextShadow.NONE);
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
