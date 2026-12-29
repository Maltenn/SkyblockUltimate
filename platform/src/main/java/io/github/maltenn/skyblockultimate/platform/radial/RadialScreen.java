package io.github.maltenn.skyblockultimate.platform.radial;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.core.command.RadialLayout;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.Arrival;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.platform.menu.ClientOnlyScreen;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.MouseButtons;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import io.github.maltenn.skyblockultimate.platform.ui.Words;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A single hold. The ring is centred visually, but gestures start at the actual pointer. */
public final class RadialScreen extends Screen implements ClientOnlyScreen {
    public record Anchor(double x, double y) {}

    private static final int DEAD = 16;
    private static final float LIFT = 3;
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();
    private final HudHost hud;
    private final KeyMapping key;
    private final InputConstants.Key binding;
    private final List<MenuButton> slices;
    private final boolean[] enabled;
    private final boolean clickSelect;
    private final boolean instant;
    private final BooleanSupplier valid;
    private final Consumer<MenuButton> send;
    private final Arrival arrival = new Arrival();
    /** How far each tile stands out towards the pointer. */
    private Mover[] lifts = {};
    private RadialLayout layout;
    private Anchor anchor;
    private double lastX, lastY;
    private int pointerIndex = -1;
    private float radius;
    private int hover = -1;
    private boolean finished;
    private String[] labels;
    private float[] widths;

    public RadialScreen(HudHost hud, KeyMapping key, List<MenuButton> slices, boolean[] enabled, boolean clickSelect,
                 boolean instant, BooleanSupplier valid, Consumer<MenuButton> send) {
        super(Component.translatable("key.skyblockultimate.radial"));
        this.hud = hud;
        this.key = key;
        binding = KeyMappingHelper.getBoundKeyOf(key);
        this.slices = slices;
        this.enabled = enabled;
        this.clickSelect = clickSelect;
        this.instant = instant;
        this.valid = valid;
        this.send = send;
    }

    public Anchor anchor() { return anchor; }
    public float radius() { return radius; }
    public int hovered() { return hover; }

    @Override protected void init() {
        radius = Math.min(64, Math.min(width, height) / 2f - 15);
        layout = RadialLayout.of(slices.size(), radius, DEAD);
        anchor = null;
        hover = -1;
        labels = new String[slices.size()];
        widths = new float[slices.size()];
        lifts = new Mover[slices.size()];
        for (int i = 0; i < lifts.length; i++) lifts[i] = new Mover(hud.clock(), 0);
        for (int i = 0; i < labels.length; i++) {
            String label = slices.get(i).label();
            while (label.length() > 1 && MEASURE.width(label, TextStyle.MEDIUM) > radius * 2 - 34) {
                label = label.substring(0, label.offsetByCodePoints(label.length(), -1));
            }
            labels[i] = label;
            widths[i] = MEASURE.width(label, TextStyle.MEDIUM);
        }
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void extractBackground(GuiGraphicsExtractor graphics) {}
    @Override public void removed() { finished = true; }
    @Override public void onClose() { finish(-1); }

    private void finish(int index) {
        if (finished || minecraft.gui.screen() != this) return;
        finished = true;
        boolean selected = index >= 0 && enabled[index] && valid.getAsBoolean();
        minecraft.gui.setScreen(null);
        if (selected) send.accept(slices.get(index));
    }

    private int pick(double x, double y) {
        // 26.4 dispatches mouseMoved only for accumulated deltas. A cursor reposition
        // can change the absolute coordinates alone. A stationary mouse must leave keyboard focus alone.
        if (anchor == null || x != lastX || y != lastY) {
            if (anchor == null) anchor = new Anchor(x, y);
            lastX = x;
            lastY = y;
            pointerIndex = layout.pick((float) (x - anchor.x()), (float) (y - anchor.y()));
            hover = pointerIndex;
        }
        return pointerIndex;
    }

    private int pointer() {
        var window = minecraft.getWindow();
        return pick(minecraft.mouseHandler.getScaledXPos(window), minecraft.mouseHandler.getScaledYPos(window));
    }

    @Override public void mouseMoved(double x, double y) { pick(x, y); }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        hover = pick(event.x(), event.y());
        if (clickSelect && MouseButtons.toolkit(event) == 0 && hover >= 0) finish(hover);
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (key.matchesMouse(event)) finish(pick(event.x(), event.y()));
        return true;
    }

    @Override public boolean keyReleased(KeyEvent event) {
        if (!key.matches(event)) return false;
        finish(pointer());
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_ESCAPE -> onClose();
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> finish(hover);
            case InputConstants.KEY_LEFT, InputConstants.KEY_UP, InputConstants.KEY_A, InputConstants.KEY_W ->
                    hover = RadialLayout.step(hover, slices.size(), -1);
            case InputConstants.KEY_RIGHT, InputConstants.KEY_DOWN, InputConstants.KEY_D, InputConstants.KEY_S ->
                    hover = RadialLayout.step(hover, slices.size(), 1);
            default -> { return super.keyPressed(event); }
        }
        return true;
    }

    @Override protected void updateNarrationState(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getTitle());
        if (hover >= 0) {
            output.add(NarratedElementType.HINT, slices.get(hover).label()
                    + (enabled[hover] ? "" : ", " + Words.of("skyblockultimate.narration.disabled")));
        }
    }

    @Override public void tick() {
        if (!valid.getAsBoolean()) onClose();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (finished) return;
        try {
            if (!valid.getAsBoolean()) {
                onClose();
                return;
            }
            int index = pointer();
            if (binding.getType() == InputConstants.Type.KEYBOARD && !InputConstants.isKeyDown(binding.getValue())) {
                finish(index);
                return;
            }
            hud.advanceClocks();
            var painter = hud.painter().begin(graphics);
            try {
                draw(painter, Themes.blocky(hud.runtime().theme()));
            } finally {
                painter.end();
            }
        } catch (RuntimeException | LinkageError | AssertionError e) {
            RadialHost.LOG.warn("Closing shortcut wheel after draw failure", e);
            onClose();
        }
    }

    private void draw(Painter out, Theme theme) {
        MotionStyle style = hud.clock().style();
        float there = arrival.time(hud.clock(), Motion.PAGE_MS);
        float fade = instant ? 1 : Math.min(1, style.solid(there, Easing.EASE_OUT) * 1.3f);
        float inward = instant ? 0 : (style.way(there) - 1) * Motion.SLIDE_PART;
        if (fade <= 0) return; // a face without any strength counts as "no colour of its own" and would be solid
        float cx = width / 2f, cy = height / 2f;
        int border = Colors.scaleAlpha(theme.color(ThemeTokens.BORDER), fade);
        int surface = Colors.scaleAlpha(theme.color(ThemeTokens.SURFACE), fade);
        // Solid faces: the wheel opens over whatever card or world is there.
        int face = Colors.scaleAlpha(theme.color(ThemeTokens.SURFACE) | 0xFF000000, fade);
        out.radialLight(cx, cy, radius + 36, radius + 36, surface);
        if (hover < 0) out.strokeRect(cx - DEAD, cy - DEAD, DEAD * 2, DEAD * 2, 1, DEAD, border);
        for (int i = 0; i < slices.size(); i++) {
            boolean selected = hover == i && enabled[i];
            // The tiles open out from the middle, and the one that is meant leans out; aiming is by direction alone.
            lifts[i].to(selected ? LIFT : 0, Motion.HOVER_MS, Motion.SNAP);
            float further = instant ? 0 : inward + lifts[i].value();
            float ux = layout.centerX(i) / radius, uy = layout.centerY(i) / radius;
            boolean pixel = Surfaces.pixel(theme);
            float x = cx + layout.centerX(i) - 12 + Motion.px(ux * further, pixel);
            float y = cy + layout.centerY(i) - 12 + Motion.px(uy * further, pixel);
            int fill = selected ? Colors.scaleAlpha(theme.color(ThemeTokens.SURFACE_HOVER) | 0xFF000000, fade) : face;
            Surfaces.control(out, theme, Surfaces.Kind.RAISED, x, y, 24, 24, 1, 0, fill);
            if (selected) out.fillRect(x, y, 24, 24, 0, Colors.scaleAlpha(theme.color(Tone.ACCENT.soft()), fade));
            out.strokeRect(x, y, 24, 24, 1, 0, selected ? Colors.scaleAlpha(theme.color(Tone.ACCENT.color()), fade)
                    : hover == i ? Colors.scaleAlpha(theme.color(ThemeTokens.TEXT_MUTED), fade) : border);
            out.item(slices.get(i).icon(), x + 4, y + 4, 16);
            if (!enabled[i] || fade < 1) {
                out.fillRect(x + 1, y + 1, 22, 22, 0, Colors.scaleAlpha(theme.color(ThemeTokens.SURFACE),
                        enabled[i] ? 1 - fade : 1 - fade * .45f));
            }
        }
        if (hover >= 0) {
            float x = cx - widths[hover] / 2;
            out.fillRect(x - 4, cy - 7, widths[hover] + 8, 14, 0, face);
            int color = theme.color(enabled[hover] ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
            out.text(labels[hover], x, cy - 4, TextStyle.MEDIUM, Colors.scaleAlpha(color, fade), TextShadow.NONE);
        }
    }
}
