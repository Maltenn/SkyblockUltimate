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
 * the pointer a clear one, the selection a focus ring two pixels outside with corner handles and a
 * name tag and a soft accent wash and glow; a card with nothing on the HUD right now is collapsed to its name;
 * hidden widgets are only in the widget list (a selected one shows with a dashed edge); overlaps get a
 * warning tint where they meet, never a red frame; snap guides are thin accent lines.
 */
public final class HudEditorView {
    /** Distance of the selection ring outside the widget. */
    static final float RING_GAP = 2;
    static final float HANDLE = 4;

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
        List<Id> order = new java.util.ArrayList<>(editor.catalog().widgets());
        order.sort(java.util.Comparator.comparing(selection::contains));
        int glow = theme.color(ThemeTokens.GLOW);
        Set<Id> crowded = editor.crowded();
        for (Id id : order) {
            Rect placed = rects.get(id);
            if (placed == null || !editor.onCanvas(id) || crowded.contains(id)) {
                continue; // hidden cards live in the widget list (round 3)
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
            if (editor.collapsed(id)) {
                collapsed(editor.catalog().name(id), measurer, drawn, px, id.equals(hovered), theme, out);
            } else {
                preview.clear();
                editor.catalog().paintPreview(id, preview);
                out.pushTransform(drawn.x(), drawn.y(), entry.placement().scale());
                preview.replay(out);
                out.popTransform();
            }
            if (selected) {
                // An accent wash over the selected card, under its ring.
                out.fillRect(drawn.x(), drawn.y(), drawn.width(), drawn.height(), r, accent & 0x00FFFFFF | 0x1A000000);
            }
            if (entry.hidden()) {
                dashed(drawn, px, theme.color(ThemeTokens.TEXT_SECONDARY), out);
            } else if (!selected && id.equals(hovered)) {
                // Hover: a 1 px text_secondary outline at 50 % (section 9.13).
                int edge = theme.color(ThemeTokens.TEXT_SECONDARY) & 0x00FFFFFF | 0x80000000;
                out.strokeRect(drawn.x() - px, drawn.y() - px, drawn.width() + 2 * px, drawn.height() + 2 * px, px,
                        radius + px, edge);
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
        // Selection (section 9.13): a 1 px focus_gap, then a 1 px accent_text ring (focus_ring is
        // for keyboard focus only); handles when exactly one unlocked card is selected and still.
        int gap = theme.color(ThemeTokens.FOCUS_GAP);
        int ring = theme.color(ThemeTokens.ACCENT_TEXT);
        for (Id id : selection) {
            Rect r = rects.get(id);
            if (r == null) {
                continue;
            }
            Rect drawn = PlacementResolver.clamp(r, screen);
            out.strokeRect(drawn.x() - px, drawn.y() - px, drawn.width() + 2 * px, drawn.height() + 2 * px, px,
                    radius + px, gap);
            float g = RING_GAP * px;
            out.strokeRect(drawn.x() - g, drawn.y() - g, drawn.width() + 2 * g, drawn.height() + 2 * g, px,
                    radius + g, ring);
        }
        if (selection.size() == 1) {
            Id only = selection.iterator().next();
            Rect r = rects.get(only);
            WidgetLayout entry = editor.entry(only);
            if (r != null && !editor.dragging()) {
                Rect drawn = PlacementResolver.clamp(r, screen);
                float g = (RING_GAP - 0.5f) * px;
                Rect around = new Rect(drawn.x() - g, drawn.y() - g, drawn.width() + 2 * g, drawn.height() + 2 * g);
                if (!entry.locked() && Math.min(drawn.width(), drawn.height()) * view >= 4 * HANDLE) {
                    float h = HANDLE * px;
                    for (Anchor a : new Anchor[] {Anchor.TOP_LEFT, Anchor.TOP_RIGHT, Anchor.BOTTOM_LEFT, Anchor.BOTTOM_RIGHT}) {
                        float cx = a.xIn(around);
                        float cy = a.yIn(around);
                        out.fillRect(cx - h / 2 - px, cy - h / 2 - px, h + 2 * px, h + 2 * px, 1.5f * px, ring);
                        out.fillRect(cx - h / 2, cy - h / 2, h, h, px, theme.color(ThemeTokens.KNOB_ON));
                    }
                }
                tag(editor, only, measurer, drawn, px, screen, theme, out);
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
     * A card that shows nothing on the HUD right now, folded to its name (round 3): the HUD card
     * surface, one line of Body text in text_secondary (text when hovered), never faded.
     */
    private static void collapsed(String name, TextMeasurer measurer, Rect drawn, float px, boolean hover, Theme theme,
                                  DrawList out) {
        float r = Math.min(theme.number(ThemeTokens.RADIUS_HUD, theme.number(ThemeTokens.RADIUS, 0)), drawn.height() / 2);
        Surfaces.fill(out, theme, Surfaces.Kind.HUD, drawn.x(), drawn.y(), drawn.width(), drawn.height(), r,
                theme.color(ThemeTokens.HUD_BACKGROUND));
        Surfaces.hudEdge(out, theme, drawn.x(), drawn.y(), drawn.width(), drawn.height(), r,
                theme.color(ThemeTokens.HUD_BORDER));
        float line = measurer != null ? measurer.lineHeight(TextStyle.BODY) : 9;
        float y = drawn.y() + Math.round((drawn.height() - line) / 2);
        out.text(name, drawn.x() + HudEditor.COLLAPSED_PAD_X, y, TextStyle.BODY,
                theme.color(hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
    }

    /**
     * The selected card's name in a small tag above it (below it at the top of the screen): Body
     * text in {@code text} on {@code surface_raised}, so an untitled card (the default) still says
     * what it is.
     */
    private static void tag(HudEditor editor, Id only, TextMeasurer measurer, Rect drawn, float px, Rect screen, Theme theme,
                            DrawList out) {
        String name = editor.catalog().name(only);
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
        Set<Id> crowded = editor.crowded();
        for (Map.Entry<Id, Rect> e : editor.rects().entrySet()) {
            if (!e.getKey().equals(only) && editor.onCanvas(e.getKey()) && !crowded.contains(e.getKey())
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
