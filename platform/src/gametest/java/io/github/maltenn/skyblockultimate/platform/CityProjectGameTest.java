package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Items;

record CityProjectGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                           SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var profile = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE));
        var uuid = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE_ID));
        var list = Setting.text("items.shopping_list.items", "");
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", null));
            chat("You are playing on profile: Orange");
            chat("Profile ID: 00000000-0000-0000-0000-000000000814");
        });
        var previous = context.computeOnClient(c -> mod.kernel().settings().get(list));
        try {
            context.runOnClient(c -> mod.kernel().settings().set(list, ""));
            var sack = new SimpleContainer(27);
            sack.setItem(11, SbuClientGameTest.skyblockItem(Items.COAL, "COAL", "Coal", "Stored: 2/20.1k"));
            SbuClientGameTest.open(context, world, sack, 3, "Mining Sack");
            var project = new SimpleContainer(27);
            project.setItem(4, SbuClientGameTest.skyblockItem(Items.PAPER, "PROJECT", "Town", "City Project"));
            project.setItem(11, SbuClientGameTest.skyblockItem(Items.COAL, "COMPONENT", "Contribute this component!",
                    "Costs", "Coal x128", "", "Click to contribute!"));
            SbuClientGameTest.open(context, world, project, 3, "Town improvements");
            context.runOnClient(c -> mod.kernel().events().post(new InventorySnapshot(Map.of())));
            var pos = SbuClientGameTest.slotCentre(context, 11, false);
            context.getInput().setCursorPos(pos[0], pos[1]);
            context.waitTicks(8);
            check.accept("City Project leaves tooltip clear", context.computeOnClient(c -> {
                var tip = TooltipStyle.lastShown(Pace.recent(200));
                var card = mod.menuExtras().panelBounds().orElseThrow();
                return tip != null && !card.intersects(new Rect(tip[0], tip[1], tip[2], tip[3]));
            }));
            context.getInput().setCursorPos(1, 1);
            context.waitTicks(5);
            var at = context.computeOnClient(c -> {
                var card = mod.menuExtras().panelBounds().orElseThrow();
                double scale = c.getWindow().getGuiScale();
                for (int y = 0; y < card.height(); y++) {
                    var part = mod.services().menuPanels().partAt(card.width() / 2, y);
                    if (part.flatMap(p -> p.local()).isPresent()) {
                        return new double[] {(card.x() + card.width() / 2) * scale, (card.y() + y + 3) * scale};
                    }
                }
                throw new AssertionError("Missing City Project list action");
            });
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(5);
            check.accept("City Project adds only a local target", context.computeOnClient(c ->
                    mod.kernel().settings().get(list).equals("COAL:128")
                            && c.player.containerMenu.getSlot(11).getItem().is(Items.COAL)
                            && c.player.containerMenu.getCarried().isEmpty()));
        } finally {
            context.runOnClient(c -> {
                c.player.closeContainer();
                mod.kernel().settings().set(list, previous);
                mod.session().accept(location);
                profile.ifPresent(name -> chat("You are playing on profile: " + name));
                uuid.ifPresent(id -> chat("Profile ID: " + id));
            });
            context.waitTicks(5);
        }
    }

    private void chat(String line) {
        mod.session().accept(new Facts.Chat(GameText.of(line), false));
    }
}
