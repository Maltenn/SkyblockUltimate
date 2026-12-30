package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.core.ui.page.RankedListPage;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.ui.PageScreen;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** The six recorded pages of a real Accessory Bag, the button on their card and the page behind it. */
final class AccessoryPowerGameTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    AccessoryPowerGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                           BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", null));
            chat("You are playing on profile: Orange");
            chat("Profile ID: 00000000-0000-0000-0000-000000000815");
            var bazaar = new HashMap<String, double[]>(Map.of("COAL", new double[] {4, 3}, "ENCHANTED_RAW_FISH", new double[] {1_030, 900}));
            var bins = new HashMap<String, Double>(Map.of("SMELTING_TALISMAN", 78_500d, "AUTOSTEP_TALISMAN", 90_000d,
                    "NETHER_ARTIFACT", 46e6));
            TooltipGameTest.prices(mod, bazaar, bins);
            for (var source : PricesUpdated.Source.values()) mod.kernel().events().post(new PricesUpdated(source));
        });
        command();
        check.accept("the AP page asks for the bag first", rows() == 0);
        shot("accessory-power-empty");
        context.setScreen(() -> null);
        for (int page = 6; page >= 1; page--) {
            SbuClientGameTest.open(context, world, CritiquePanels.menu("(" + page + "/6) Accessory Bag"), 6,
                    "(" + page + "/6) Accessory Bag");
        }
        context.waitTicks(25); // past the second at which panels ask again
        shot("accessory-bag-card");
        var bag = context.computeOnClient(c -> c.gui.screen());
        double[] at = button();
        check.accept("the bag's card has the button", at != null);
        if (at == null) return;
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(4);
        // A busy runner needs longer for the click and the list: wait for the rows, not for a time.
        for (int waited = 0; waited < 100 && rows() <= 20; waited += 5) context.waitTicks(5);
        int rows = rows();
        check.accept("the button opens the page" + (rows > 20 ? "" : " (" + rows + " rows)"), rows > 20);
        shot("accessory-power");
        for (String id : pick()) {
            context.runOnClient(c -> page(c).pick(id));
            context.waitTicks(3);
            shot("accessory-power-" + id.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]+", "-"));
        }
        tab("Most AP", "most:");
        tab("To earn", "earn:");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(4);
        check.accept("Escape goes back to the bag", context.computeOnClient(c -> c.gui.screen() == bag && c.gui.screen() instanceof AbstractContainerScreen<?>));
        context.runOnClient(c -> c.player.closeContainer());
        context.waitTicks(5);
    }

    /** Goes one tab to the right with the arrow key, as a player does. */
    private void tab(String name, String prefix) {
        context.runOnClient(c -> {
            var root = page(c).uiRoot();
            root.focus(root.focusOrder().stream().filter(part -> part.label().equals("View")).findFirst().orElseThrow());
        });
        context.getInput().pressKey(InputConstants.KEY_RIGHT);
        context.waitTicks(4);
        check.accept("the arrow key opens the tab " + name, context.computeOnClient(c ->
                page(c).shown().stream().anyMatch(id -> id.startsWith(prefix))));
        shot("accessory-power-" + name.toLowerCase(java.util.Locale.ROOT).replace(' ', '-'));
    }

    private java.util.List<String> pick() {
        return context.computeOnClient(c -> page(c) == null ? java.util.List.<String>of() : page(c).shown().stream()
                .filter(id -> id.equals("SMELTING_TALISMAN") || id.equals("BAIT_ARTIFACT") || id.equals("AUTOSTEP_TALISMAN")).toList());
    }

    private void command() {
        context.runOnClient(c -> c.getConnection().sendCommand("sbu ap"));
        context.waitTicks(8);
    }

    private int rows() {
        return context.computeOnClient(c -> page(c) == null ? -1 : page(c).shown().size());
    }

    private static RankedListPage page(Minecraft client) {
        return client.gui.screen() instanceof PageScreen<?> screen && screen.page() instanceof RankedListPage list ? list : null;
    }

    /** The lowest part of the card that does something here. */
    private double[] button() {
        return context.computeOnClient(c -> {
            var card = mod.menuExtras().panelBounds().orElse(null);
            if (card == null) return null;
            double scale = c.getWindow().getGuiScale();
            for (int y = (int) card.height() - 1; y >= 0; y--) {
                if (mod.services().menuPanels().partAt(card.width() / 2, y).flatMap(part -> part.local()).isPresent()) {
                    return new double[] {(card.x() + card.width() / 2) * scale, (card.y() + y) * scale};
                }
            }
            return null;
        });
    }

    private void shot(String name) {
        SbuClientGameTest.clearToasts(context);
        context.takeScreenshot("sbu-" + name);
    }

    private void chat(String line) {
        mod.session().accept(new Facts.Chat(GameText.of(line), false));
    }
}
