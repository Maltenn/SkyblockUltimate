package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.core.hud.VanillaMoves;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Draws the game's own HUD parts where the player put them in the HUD editor (issue #1452): each of the game's
 * drawing steps for a part is wrapped, and drawn through a shifted and scaled pose while {@link VanillaHudRects}
 * has a move for it. Whatever is drawn inside the step moves along: the game's own drawing, ours in its place
 * (the health and mana bars, the action bar's backing, the scoreboard card) and other mods'.
 *
 * <p>Without a move the step is called as it is, with no pose touched: a part the player never moved is the same
 * pixels as without this class. A wrapper that cannot be put on, or a move that cannot be read, leaves the part
 * where the game draws it.
 */
public final class VanillaMover {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    /** The game's drawing steps of each part. */
    private static final Map<VanillaElement, List<Identifier>> STEPS = new EnumMap<>(Map.of(
            VanillaElement.HOTBAR, List.of(VanillaHudElements.HOTBAR),
            VanillaElement.EXPERIENCE_BAR, List.of(VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL,
                    VanillaHudElements.INFO_BAR_FOREGROUND),
            VanillaElement.HEALTH_AND_FOOD, List.of(VanillaHudElements.HEALTH_BAR, VanillaHudElements.ARMOR_BAR,
                    VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR, VanillaHudElements.MOUNT_HEALTH),
            VanillaElement.ACTION_BAR, List.of(VanillaHudElements.OVERLAY_MESSAGE),
            VanillaElement.HELD_ITEM_NAME, List.of(VanillaHudElements.HELD_ITEM_TOOLTIP),
            VanillaElement.SIDEBAR, List.of(VanillaHudElements.SCOREBOARD)));

    private static int wrapped;
    private static int refused;
    private static int failures;
    private static long movedDraws;
    private static VanillaMoves.Move drawing;
    private static VanillaHudRects places;

    private VanillaMover() {
    }

    /** Wraps every step of every part, each in its own try: one that fails leaves only its part unmovable. */
    static void register(VanillaHudRects rects) {
        places = rects;
        sizeBossBars();
        STEPS.forEach((part, steps) -> {
            for (Identifier step : steps) {
                try {
                    HudElementRegistry.replaceElement(step, vanilla -> new HudElement() {
                        @Override
                        public void update(DeltaTracker delta) {
                            vanilla.update(delta);
                        }

                        @Override
                        public void extractRenderState(GuiGraphicsExtractor graphics) {
                            draw(rects, part, vanilla, graphics);
                        }
                    });
                    wrapped++;
                } catch (RuntimeException e) {
                    refused++;
                    LOG.warn("Skyblock Ultimate: {} cannot be moved in the HUD editor; it stays where the game draws it",
                            step, e);
                }
            }
        });
    }

    /** The boss bars grow down from the top of the screen; the game has no place of theirs to move. */
    private static void sizeBossBars() {
        try {
            HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, vanilla -> new HudElement() {
                @Override
                public void update(DeltaTracker delta) {
                    vanilla.update(delta);
                }

                @Override
                public void extractRenderState(GuiGraphicsExtractor graphics) {
                    float size = Sizes.of(Sizes.BOSS_BARS);
                    if (size == 1) {
                        vanilla.extractRenderState(graphics);
                        return;
                    }
                    var pose = graphics.pose();
                    pose.pushMatrix();
                    try {
                        float middle = graphics.guiWidth() / 2f;
                        pose.translate(middle - middle * size, 0);
                        pose.scale(size, size);
                        vanilla.extractRenderState(graphics);
                    } finally {
                        pose.popMatrix();
                    }
                }
            });
        } catch (RuntimeException e) {
            LOG.warn("Skyblock Ultimate: the boss bars keep the game's size", e);
        }
    }

    private static void draw(VanillaHudRects rects, VanillaElement part, HudElement vanilla, GuiGraphicsExtractor graphics) {
        VanillaMoves.Move move;
        try {
            move = rects.move(part, graphics.guiWidth(), graphics.guiHeight());
        } catch (RuntimeException | LinkageError e) {
            move = null;
            if (failures++ < 3) {
                LOG.error("Skyblock Ultimate could not read where {} was moved to; it stays where the game draws it",
                        part, e);
            }
        }
        if (move == null) {
            vanilla.extractRenderState(graphics);
            return;
        }
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(move.to().x(), move.to().y());
            pose.scale(move.scale(), move.scale());
            pose.translate(-move.from().x(), -move.from().y());
            movedDraws++;
            drawing = move;
            vanilla.extractRenderState(graphics);
        } finally {
            drawing = null;
            pose.popMatrix(); // also after an error inside the game's drawing: nothing after it is shifted
        }
    }

    /** How the part being drawn now is moved, or null: for what is placed by the screen inside such a step. */
    public static VanillaMoves.Move drawing() {
        return drawing;
    }

    /** Whether the player moved this part away from where the game draws it. */
    public static boolean moved(VanillaElement part) {
        VanillaMoves.Move move = places == null ? null : places.moves().get(part);
        return move != null && !move.inPlace();
    }

    /** How many times its normal size a part is that stands where the game puts it; 1 for one the player moved. */
    public static float size(VanillaElement part) {
        VanillaMoves.Move move = places == null ? null : places.moves().get(part);
        return move != null && move.inPlace() ? move.scale() : 1;
    }

    /** How far the bars at the bottom reach to each side of the middle, in GUI pixels: half of the hotbar, or of a larger bar. */
    public static float halfBars() {
        return 91 * Math.max(size(VanillaElement.HOTBAR),
                Math.max(size(VanillaElement.EXPERIENCE_BAR), size(VanillaElement.HEALTH_AND_FOOD)));
    }

    /** Drawing steps drawn at a moved place so far, for the game test. */
    public static long movedDraws() {
        return movedDraws;
    }

    /** One line for {@code /sbu diagnostics}: the steps that can be moved, and the parts moved now. */
    public static String status(VanillaHudRects rects) {
        int steps = STEPS.values().stream().mapToInt(List::size).sum();
        var moved = new TreeSet<>(rects.moves().keySet());
        return wrapped + " of " + steps + " drawing steps" + (refused > 0 ? ", " + refused + " missing" : "")
                + (failures + rects.moveFailures() > 0 ? ", " + (failures + rects.moveFailures()) + " failed" : "")
                + ", moved now " + (moved.isEmpty() ? "none" : moved);
    }
}
