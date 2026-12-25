package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.hud.VanillaLayout;
import io.github.maltenn.skyblockultimate.core.hud.VanillaMoves;
import io.github.maltenn.skyblockultimate.core.hud.editor.Activities;
import io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.HudEditorScreen;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaMover;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

/**
 * The game's own hotbar, moved in the HUD editor with the real mouse (issue #1452): nothing is moved until the
 * player drags a part, the part is then drawn at its new place, cards keep clear of it there, a card set against
 * it follows, and taking the choice back gives the game's own picture again.
 */
final class VanillaHudGameTest {
    private static final Id HOTBAR = VanillaMoves.id(VanillaElement.HOTBAR);
    private static final Id RIDER = Id.of("gametest.on_hotbar");
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;

    VanillaHudGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check,
                       Consumer<String> report) {
        this.context = context;
        this.mod = mod;
        this.check = check;
        this.report = report;
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var screen = context.computeOnClient(c -> c.gui.screen());
        var layout = mod.hud().layout();
        var saved = context.computeOnClient(c -> layout.copy());
        var settings = mod.kernel().settings();
        boolean hintSeen = context.computeOnClient(c -> settings.get(HudEditorScreen.HINT_SEEN));
        boolean hintOverridden = context.computeOnClient(c -> settings.isOverridden(HudEditorScreen.HINT_SEEN));
        // A card set against the hotbar, as the tool and pet cards are: it has to go where the hotbar goes.
        var rider = context.computeOnClient(c -> mod.kernel().services().get(Hud.class).add(HudWidget.builder(RIDER.value())
                .show(Show.ALWAYS).placement(new Placement(new Placement.Target.Vanilla(VanillaElement.HOTBAR),
                        Anchor.TOP_LEFT, Anchor.BOTTOM_LEFT, 0, -40, 1))
                .content(v -> Element.text("On the hotbar")).build()));
        try {
            context.runOnClient(c -> {
                settings.override(HudEditorScreen.HINT_SEEN, true);
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            });
            context.waitTicks(10);
            check.accept("the feature offers the six parts on SkyBlock", context.computeOnClient(c ->
                    mod.services().hudParts().offered().equals(VanillaMoves.PARTS)));
            Rect home = context.computeOnClient(c -> VanillaLayout.compute(c.getWindow().getGuiScaledWidth(),
                    c.getWindow().getGuiScaledHeight(), VanillaLayout.State.DEFAULT).get(VanillaElement.HOTBAR));
            long drawsBefore = context.computeOnClient(c -> VanillaMover.movedDraws());
            check.accept("with no choice made nothing is moved", untouched(home));
            Rect riderHome = context.computeOnClient(c -> mod.hud().runtime().drawnRects().get(RIDER));
            check.accept("the card on the hotbar is drawn", riderHome != null);
            context.takeScreenshot("sbu-gametest-vanilla-hud-1-default");

            context.setScreen(() -> new HudEditorScreen(mod.hud()));
            context.waitTicks(8);
            SbuClientGameTest.clearToasts(context);
            check.accept("the editor lists the six parts", context.computeOnClient(c -> editor(c) != null
                    && editor(c).editor().widgets().containsAll(VanillaMoves.PARTS.stream().map(VanillaMoves::id).toList())));
            check.accept("no part is on the canvas before it is switched on", context.computeOnClient(c ->
                    VanillaMoves.PARTS.stream().noneMatch(part -> editor(c).editor().onCanvas(VanillaMoves.id(part)))));
            // The list, its Game HUD group and the hotbar's switch, with the real mouse.
            if (!context.computeOnClient(c -> editor(c).chrome().widgetListOpen())) {
                context.getInput().pressKey(InputConstants.KEY_TAB);
                context.waitTicks(12);
            }
            double[] group = button(EditorChrome.Action.GROUP, null);
            check.accept("the list has a Game HUD group, folded", group != null
                    && context.computeOnClient(c -> editor(c).chrome().groupCollapsed(Activities.GAME)));
            click(group);
            context.takeScreenshot("sbu-gametest-vanilla-hud-2-list");
            double[] toggle = button(EditorChrome.Action.WIDGET, HOTBAR);
            check.accept("the open group has a switch for the hotbar", toggle != null);
            click(toggle);
            check.accept("the switch puts the hotbar on the canvas", context.computeOnClient(c ->
                    !editor(c).editor().entry(HOTBAR).hidden() && editor(c).editor().onCanvas(HOTBAR)));
            check.accept("switched on, it lies on the game's hotbar and nothing is moved", context.computeOnClient(c -> {
                var e = editor(c).editor();
                Rect shown = e.rects().get(HOTBAR);
                Rect want = e.space().toLayout(home);
                return shown != null && Math.abs(shown.x() - want.x()) < 0.01f && Math.abs(shown.y() - want.y()) < 0.01f
                        && mod.hud().vanilla().moves().isEmpty();
            }));
            if (context.computeOnClient(c -> editor(c).chrome().widgetListOpen())) {
                context.getInput().pressKey(InputConstants.KEY_TAB);
                context.waitTicks(12);
            }

            // Dragged up and to the left by its middle.
            double[] grip = SbuClientGameTest.editorPoint(context, HOTBAR, 0.5f, 0.5f);
            check.accept("the hotbar can be gripped on the canvas", grip != null);
            if (grip != null) {
                context.getInput().setCursorPos(grip[0], grip[1]);
                context.waitTicks(2);
                context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
                for (int step = 1; step <= 8; step++) {
                    context.getInput().setCursorPos(grip[0] - 310.0 * step / 8, grip[1] - 270.0 * step / 8);
                    context.waitTicks(1);
                }
                context.waitTicks(4);
                context.takeScreenshot("sbu-gametest-vanilla-hud-3-drag");
                context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTicks(6);
            }
            Rect moved = context.computeOnClient(c -> {
                var move = mod.hud().vanilla().moves().get(VanillaElement.HOTBAR);
                return move == null ? null : move.to();
            });
            report.accept("hotbar moved from " + home + " to " + moved);
            check.accept("the dragged hotbar has a new place, up and to the left", moved != null
                    && moved.y() < home.y() - 20 && moved.x() < home.x() - 20 && moved.width() == home.width());
            check.accept("it is placed against the screen", context.computeOnClient(c ->
                    layout.base().get(HOTBAR) != null
                            && layout.base().get(HOTBAR).placement().target() == Placement.Target.SCREEN));
            check.accept("the editor reports no overlap for it", context.computeOnClient(c ->
                    editor(c).editor().overlaps().stream().noneMatch(pair -> pair.contains(HOTBAR))));
            // Taken back and done again with the editor's own keys.
            context.runOnClient(c -> editor(c).editor().undo());
            context.waitTicks(3);
            check.accept("undo puts the hotbar back", context.computeOnClient(c -> mod.hud().vanilla().moves().isEmpty()));
            context.runOnClient(c -> editor(c).editor().redo());
            context.waitTicks(3);
            check.accept("redo moves it again", moved != null && context.computeOnClient(c -> {
                var move = mod.hud().vanilla().moves().get(VanillaElement.HOTBAR);
                return move != null && move.to().equals(moved);
            }));
            context.setScreen(() -> null);
            context.waitTicks(10);

            // In the game: drawn there, reported there, and the card on it went along.
            check.accept("the game's hotbar is drawn at the new place", context.computeOnClient(c ->
                    VanillaMover.movedDraws()) > drawsBefore);
            check.accept("the HUD takes the new place for the hotbar", moved != null && context.computeOnClient(c ->
                    moved.equals(mod.hud().vanilla().at(c.getWindow().getGuiScaledWidth(),
                            c.getWindow().getGuiScaledHeight()).get(VanillaElement.HOTBAR))));
            check.accept("cards keep clear of the new place, and no longer of the old one", moved != null
                    && context.computeOnClient(c -> {
                        List<Rect> reserved = mod.hud().vanilla().reserved();
                        return reserved.contains(moved) && reserved.stream().noneMatch(r -> r.intersects(home));
                    }));
            Rect riderMoved = context.computeOnClient(c -> mod.hud().runtime().drawnRects().get(RIDER));
            report.accept("card on the hotbar went from " + riderHome + " to " + riderMoved);
            check.accept("the card set against the hotbar followed it", riderHome != null && riderMoved != null
                    && riderMoved.y() < riderHome.y() - 5 && riderMoved.x() < riderHome.x() - 5);
            check.accept("diagnostics names the moved part", context.computeOnClient(c ->
                    VanillaMover.status(mod.hud().vanilla()).contains("HOTBAR")));
            context.takeScreenshot("sbu-gametest-vanilla-hud-4-moved");

            // Another island keeps the place; one without SkyBlock gives the game's own picture back.
            context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "garden", "Garden")));
            context.waitTicks(6);
            check.accept("the place holds after a warp", moved != null && context.computeOnClient(c -> {
                var move = mod.hud().vanilla().move(VanillaElement.HOTBAR, c.getWindow().getGuiScaledWidth(),
                        c.getWindow().getGuiScaledHeight());
                return move != null && move.to().equals(moved);
            }));
            context.runOnClient(c -> layout.replaceWith(saved));
            context.waitTicks(6);
            check.accept("with the choice taken back the picture is the game's own again", untouched(home));
            context.takeScreenshot("sbu-gametest-vanilla-hud-5-default-again");
        } finally {
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.runOnClient(c -> {
                layout.replaceWith(saved);
                c.gui.setScreen(screen);
                rider.close();
                if (hintOverridden) {
                    settings.override(HudEditorScreen.HINT_SEEN, hintSeen);
                } else {
                    settings.clearOverride(HudEditorScreen.HINT_SEEN);
                }
                mod.session().accept(previous);
            });
            context.waitTicks(5);
        }
    }

    /** Nothing moved: no move, the hotbar's place as the game has it, and the reserved zone at the bottom whole. */
    private boolean untouched(Rect home) {
        return context.computeOnClient(c -> {
            int w = c.getWindow().getGuiScaledWidth();
            int h = c.getWindow().getGuiScaledHeight();
            var rects = mod.hud().vanilla();
            return home.equals(rects.at(w, h).get(VanillaElement.HOTBAR)) && rects.moves().isEmpty()
                    && rects.move(VanillaElement.HOTBAR, w, h) == null
                    && rects.reserved().getFirst().equals(VanillaLayout.bottomZone(w, h));
        });
    }

    private static HudEditorScreen editor(Minecraft client) {
        return client.gui.screen() instanceof HudEditorScreen s ? s : null;
    }

    /** The middle of a list button in window pixels: the Game HUD header, or a row's switch. */
    private double[] button(EditorChrome.Action action, Id target) {
        return context.computeOnClient(c -> {
            double scale = c.getWindow().getGuiScale();
            return editor(c).chrome().buttons().stream()
                    .filter(b -> b.action() == action && (target == null ? Activities.GAME.equals(b.label())
                            : target.equals(b.target())))
                    .findFirst().map(b -> new double[] {b.rect().centerX() * scale, b.rect().centerY() * scale})
                    .orElse(null);
        });
    }

    private void click(double[] at) {
        if (at == null) {
            return;
        }
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
    }
}
