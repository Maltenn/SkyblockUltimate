package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The most used pets beside the Pets menu, through real clicks. The test's menu is an ordinary container, so a click
 * shows: it takes the pet onto the cursor.
 */
record FrequentPetsGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                            BiConsumer<String, Boolean> check) {
    private static final List<String> TYPES = List.of("BEE", "SCATHA", "GRIFFIN", "GOLDEN_DRAGON", "ENDER_DRAGON", "RABBIT",
            "BLACK_CAT", "TIGER", "MOLE", "ELEPHANT", "AMMONITE", "LION", "WOLF", "BABY_YETI");
    private static final int NEXT = 53;

    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            });
            open(1);
            context.takeScreenshot("sbu-pets-levels");
            equip(10, "Bee");
            for (int i = 0; i < 2; i++) equip(12, "Griffin");
            equip(13, "Golden Dragon");
            equip(14, "Ender Dragon");
            equip(15, "Rabbit");

            open(1);
            Rect card = panel();
            check.accept("The most used pets stand beside the menu", card != null);
            if (card == null) return;
            context.takeScreenshot("sbu-pets-most-used");
            press(card, "Griffin");
            check.accept("A click on a row clicks that pet once " + carried(), carried().contains("Griffin"));
            // The menu is read again while the pet is on the cursor, as a slow machine does by itself (#1662).
            context.runOnClient(c -> CaptureHooks.menuChanged());
            context.waitTicks(3);
            press(panel(), "Bee");
            check.accept("Nothing is clicked with an item on the cursor", carried().contains("Griffin"));

            // The click above lifted Griffin out of page 1, and a list that reads the menu again then forgets its place.
            open(1);
            open(2);
            press(panel(), "Griffin");
            check.accept("A pet on another page turns the page " + carried(), carried().equals("Previous Page"));
        } finally {
            context.runOnClient(c -> {
                c.player.closeContainer();
                mod.session().accept(location);
            });
            context.getInput().setCursorPos(1, 1);
            context.waitTicks(5);
            clear();
            context.waitTicks(2);
        }
    }

    private void clear() {
        world.getServer().runCommand("clear @a minecraft:arrow");
        world.getServer().runCommand("clear @a minecraft:player_head");
    }

    private void equip(int slot, String name) {
        open(1);
        double[] at = SbuClientGameTest.slotCentre(context, slot, false);
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.runOnClient(c -> mod.session().accept(new Facts.Chat(GameText.of("You summoned your " + name + "!"), false)));
        context.waitTicks(2);
    }

    private Rect panel() {
        return context.computeOnClient(c -> mod.menuExtras().panelBounds().orElse(null));
    }

    /** Finds the row by what the panel says about it, then clicks it with the mouse. */
    private void press(Rect card, String pet) {
        double scale = context.computeOnClient(c -> (double) c.getWindow().getGuiScale());
        double y = context.computeOnClient(c -> {
            for (int down = 0; down < card.height(); down++) {
                var part = mod.services().menuPanels().partAt(card.width() / 2, down);
                if (part.flatMap(p -> p.tip()).filter(tip -> tip.name().contains(pet)).isPresent()) return down + 3.0;
            }
            return -1.0;
        });
        check.accept("The list has " + pet, y > 0);
        context.getInput().setCursorPos((card.x() + card.width() / 2) * scale, (card.y() + y) * scale);
        context.waitTicks(3);
        if (carried().isEmpty()) context.takeScreenshot("sbu-pets-most-used-hover");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private void open(int page) {
        context.runOnClient(c -> c.player.closeContainer());
        context.waitTicks(3);
        clear();
        var menu = new SimpleContainer(54);
        for (int i = 0; i < TYPES.size(); i++) {
            int level = i % 3 == 0 ? 100 : 60 + i * 3;
            menu.setItem(10 + i + i / 7 * 2, pet(TYPES.get(i), level, page));
        }
        ItemStack turn = new ItemStack(Items.ARROW);
        turn.set(DataComponents.CUSTOM_NAME, Component.literal(page == 1 ? "Next Page" : "Previous Page"));
        menu.setItem(page == 1 ? NEXT : 45, turn);
        SbuClientGameTest.open(context, world, menu, 6, "(" + page + "/2) Pets");
        context.getInput().setCursorPos(1, 1);
        context.waitTicks(3);
    }

    private static ItemStack pet(String type, int level, int page) {
        var name = new StringBuilder();
        for (String word : type.split("_")) name.append(name.isEmpty() ? "" : " ").append(word.charAt(0)).append(word.substring(1).toLowerCase(java.util.Locale.ROOT));
        String uuid = UUID.nameUUIDFromBytes((type + page).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        return TooltipGameTest.head(type, TooltipGameTest.item(Items.PLAYER_HEAD, "§7[Lvl " + level + "] §6" + name,
                "{id:'PET',petInfo:'{\"type\":\"" + type + "\",\"active\":false,\"exp\":1000000.0,\"tier\":\"LEGENDARY\","
                        + "\"heldItem\":\"MINOS_RELIC\",\"candyUsed\":0,\"uuid\":\"" + uuid + "\"}'}",
                "§8Combat Pet", "", "§eLeft-click to summon!", "§eShift Left-click to toggle as favorite!",
                "§eRight-click to convert to an item!"));
    }

    private String carried() {
        return context.computeOnClient(c -> {
            var stack = c.player.containerMenu.getCarried();
            return stack.isEmpty() ? "" : stack.getHoverName().getString();
        });
    }
}
