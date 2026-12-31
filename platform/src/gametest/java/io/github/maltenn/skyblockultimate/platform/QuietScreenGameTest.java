package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.hud.CardFlow;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ActionBarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatBacking;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** The screen of a player who mines (docs/quiet-screen.md): nothing over the crosshair at any GUI scale, chat beside the hotbar. */
final class QuietScreenGameTest {
    /** The dungeon arrow stands under the crosshair on purpose, and an alert is meant to be seen. */
    private static final Set<String> AIMED = Set.of("dungeons.copilot_aim", "sbu.alert");
    private static final List<String> ISLANDS = List.of("mining_3", "crystal_hollows", "hub", "crimson_isle", "dungeon", "garden");
    private static final Id BAG = Id.of("everyday.full_inventory");
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    QuietScreenGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        int before = context.computeOnClient(c -> c.options.guiScale().get());
        String preset = context.computeOnClient(c -> mod.kernel().presets().global());
        try {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                SbuClientGameTest.resetLayout(mod);
                mod.kernel().presets().pick("everything");
            });
            for (int scale : new int[] {1, 2, 3, 4}) {
                scale(scale);
                for (String island : ISLANDS) {
                    sight(island, scale);
                }
            }
            for (int scale : new int[] {2, 3}) {
                scale(scale);
                chat(scale);
            }
            added();
        } finally {
            context.runOnClient(c -> {
                mod.hud().runtime().preview(Set.of());
                SbuClientGameTest.resetLayout(mod);
                mod.kernel().presets().pick(preset);
                c.gui.hud.getChat().clearMessages(false);
            });
            scale(before);
        }
    }

    private void go(String island) {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("quiet", "SKYBLOCK", null, island, island));
        });
        context.waitTicks(4);
    }

    /** Every card a new player can get here at once, far more than play ever brings. */
    private void sight(String island, int scale) {
        go(island);
        context.runOnClient(c -> {
            var hud = mod.hud().runtime();
            var shown = new HashSet<Id>();
            for (Id id : hud.widgets()) {
                if (!hud.defaultLayout(id).hidden()) shown.add(id);
            }
            hud.preview(shown);
        });
        context.waitTicks(12);
        String over = context.computeOnClient(c -> {
            Rect sight = CardFlow.sight(new Rect(0, 0, c.getWindow().getGuiScaledWidth(), c.getWindow().getGuiScaledHeight()));
            var out = new HashMap<Id, Rect>(mod.hud().runtime().drawnRects());
            out.entrySet().removeIf(e -> AIMED.contains(e.getKey().value()) || !e.getValue().intersects(sight));
            return out.toString();
        });
        check.accept("no card over the crosshair on " + island + " at GUI scale " + scale + " " + over, over.equals("{}"));
        if (scale == 3) context.takeScreenshot("quiet-all-" + island);
    }

    private void chat(int scale) {
        go("mining_3");
        context.runOnClient(c -> {
            // The Now line says it by default, so the card shows for whoever added it.
            mod.hud().layout().put(null, BAG, mod.hud().runtime().defaultLayout(BAG).withHidden(false));
            mod.hud().runtime().preview(Set.of(BAG));
            c.gui.hud.getChat().clearMessages(false);
        });
        for (int i = 1; i <= 3; i++) {
            world.getServer().runCommand("tellraw @a \"Example line " + i + " of a chat that is as long as its room beside the hotbar\"");
        }
        world.getServer().runCommand("title @a actionbar \"§c1,234/1,234❤     §3+18.2 Mining (40.2%)     §b300/300✎ Mana     §22,345/10k Drill Fuel     §610\u1750     §b-20 Mana (Wither Impact)\"");
        context.waitTicks(6);
        // Known for 100 ms after a frame. A busy machine can take longer for the next one, so take it as soon as it is there.
        var seen = new Rect[1];
        context.waitFor(c -> (seen[0] = ChatBacking.lines()) != null, 100);
        Rect lines = seen[0];
        String where = context.computeOnClient(c -> {
            float hotbar = c.getWindow().getGuiScaledWidth() / 2f - 91;
            int bottom = c.getWindow().getGuiScaledHeight();
            return lines.right() <= hotbar && lines.bottom() <= bottom && lines.bottom() > bottom - 25 ? "" : lines + ", hotbar from " + hotbar;
        });
        check.accept("chat stands left of the hotbar at GUI scale " + scale + " " + where, where.isEmpty());
        String covered = context.computeOnClient(c -> {
            Rect bag = mod.hud().runtime().drawnRects().get(BAG);
            return bag != null && !bag.intersects(lines) ? "" : bag + " on " + lines;
        });
        check.accept("the inventory card is there and not on the chat at GUI scale " + scale + " " + covered, covered.isEmpty());
        String bar = context.computeOnClient(c -> ActionBarStyle.lastText());
        check.accept("Skill XP, drill fuel, armor stacks and ability costs stay off the line above the hotbar (" + bar + ")",
                !bar.contains("Mining") && !bar.contains("Drill Fuel") && !bar.contains("10") && !bar.contains("-20"));
        context.takeScreenshot("quiet-chat-scale" + scale);
    }

    /** A card the player added or moved is there whatever the preset says. */
    private void added() {
        go("mining_3");
        Id card = Id.of("mining.hud");
        context.runOnClient(c -> mod.hud().runtime().preview(Set.of(card)));
        context.waitTicks(10);
        check.accept("the Mining card waits until it is added", !drawn(card));
        context.runOnClient(c -> mod.hud().layout().put(null, card, mod.hud().runtime().defaultLayout(card)
                .withPlacement(Placement.screen(Anchor.TOP_LEFT, 40, 60)).withHidden(false)));
        context.waitTicks(10);
        check.accept("a card the player added shows", drawn(card));
        context.runOnClient(c -> mod.kernel().presets().pick("balanced"));
        context.runOnClient(c -> mod.kernel().presets().pick("everything"));
        context.waitTicks(10);
        check.accept("and stays when the preset changes", drawn(card));
    }

    private boolean drawn(Id card) {
        return context.computeOnClient(c -> mod.hud().runtime().drawnRects().containsKey(card));
    }

    private void scale(int scale) {
        context.runOnClient(c -> {
            c.options.guiScale().set(scale);
            c.resizeGui();
        });
        context.waitTicks(5);
    }
}
