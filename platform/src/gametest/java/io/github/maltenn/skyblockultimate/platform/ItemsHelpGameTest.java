package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.items.AuctionSearch;
import io.github.maltenn.skyblockultimate.features.items.DamageUpgrades;
import io.github.maltenn.skyblockultimate.features.items.MinionHelper;
import io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractSignEditScreenAccessor;
import io.github.maltenn.skyblockultimate.platform.ui.RankedScreen;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;

/** Rows beside a search sign, the recipe book's search box and drops, and the minion panels. */
final class ItemsHelpGameTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    ItemsHelpGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "dynamic", "Private Island"));
                mod.kernel().features().refresh();
            });
            signs();
            book();
            minions();
            damage();
            fishing();
        } finally {
            close();
            context.runOnClient(c -> {
                mod.kernel().settings().reset(AuctionSearch.SAVED);
                mod.kernel().settings().reset(MinionHelper.MARK_OPENED);
                previous.ifPresent(mod.session()::accept);
            });
            context.waitTicks(5);
        }
    }

    private void signs() {
        context.runOnClient(c -> mod.kernel().settings().set(AuctionSearch.SAVED,
                "Aspect of the Dragons; Necron's Handle; Hyperion; Bow 5*"));
        SbuClientGameTest.open(context, world, new SimpleContainer(54), 6, "Auctions Browser");
        close();
        context.setScreen(this::sign);
        context.waitTicks(6);
        context.takeScreenshot("sbu-sign-search");
        var row = context.computeOnClient(c -> mod.signChoices().row(0));
        check.accept("saved searches stand beside the sign", row.isPresent());
        if (row.isEmpty()) return;
        point(row.get());
        context.takeScreenshot("sbu-sign-search-hover");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
        check.accept("a click fills both lines " + lines(), lines().equals(List.of("Aspect of the", "Dragons")));
        check.accept("and leaves the sign to the player",
                context.computeOnClient(c -> c.gui.screen() instanceof AbstractSignEditScreen));
        context.takeScreenshot("sbu-sign-search-filled");
        context.setScreen(() -> null);
        context.waitTicks(3);

        // A number sign gets no rows.
        SbuClientGameTest.open(context, world, new SimpleContainer(54), 6, "Auctions Browser");
        close();
        context.setScreen(() -> sign("Enter price", ""));
        context.waitTicks(6);
        check.accept("a price sign has no search rows",
                context.computeOnClient(c -> mod.signChoices().row(0)).isEmpty());
        context.setScreen(() -> null);
        context.waitTicks(3);
    }

    private SignEditScreen sign() { return sign("^^^^^^^^^^^^^^^", "Enter query"); }

    private SignEditScreen sign(String third, String fourth) {
        var client = Minecraft.getInstance();
        var sign = new SignBlockEntity(client.player.blockPosition(), Blocks.OAK_SIGN.defaultBlockState());
        sign.setLevel(client.level);
        // Two query lines, then the marks and the prompt (Skyblocker AbstractSignEditScreenMixin.java).
        List<Component> lines = List.of(Component.empty(), Component.empty(), Component.literal(third),
                Component.literal(fourth));
        sign.setText(new SignText(lines, lines, DyeColor.BLACK, false), SignTextSlot.FRONT);
        return new SignEditScreen(sign, SignTextSlot.FRONT, false);
    }

    private List<String> lines() {
        return context.computeOnClient(c -> c.gui.screen() instanceof AbstractSignEditScreenAccessor sign
                ? List.of(sign.sbu$messages()).subList(0, 2) : List.of());
    }

    private void book() {
        context.runOnClient(c -> c.getConnection().sendCommand("sbu recipe golden plate"));
        context.waitTicks(6);
        check.accept("the recipe book has a search box",
                context.computeOnClient(c -> c.gui.screen() instanceof ClientMenuScreen m && !m.searchBox().equals(Rect.EMPTY)));
        context.takeScreenshot("sbu-recipe-search");
        point(context.computeOnClient(c -> ((ClientMenuScreen) c.gui.screen()).searchBox()));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        for (int i = 0; i < 12; i++) context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        // The mob, not the shard it drops.
        type("zealot bruiser");
        context.waitTicks(4);
        context.takeScreenshot("sbu-recipe-typed");
        check.accept("typing searches in the screen " + title(), title().equals("Recipe book")
                && context.computeOnClient(c -> ((ClientMenuScreen) c.gui.screen()).getMenu().getSlot(0).getItem()
                        .getHoverName().getString().contains("Bruiser")));
        // The inventory key types while the box has focus.
        type("e");
        context.waitTicks(3);
        check.accept("E does not close a focused search",
                context.computeOnClient(c -> c.gui.screen() instanceof ClientMenuScreen));
        context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.waitTicks(3);
        // Items stand before mobs: the Zealot Bruiser Shard, then the Zealot Bruiser that drops it.
        slot(context.computeOnClient(c -> ((ClientMenuScreen) c.gui.screen()).getMenu().getSlot(0).getItem()
                .getHoverName().getString().contains("Shard") ? 1 : 0));
        context.waitTicks(4);
        check.accept("a mob shows its drops " + title(), title().equals("Mob drops"));
        context.takeScreenshot("sbu-recipe-mob");
        slot(0);
        context.waitTicks(4);
        context.takeScreenshot("sbu-recipe-sources");
        check.accept("a drop opens its item " + title(), !title().equals("Mob drops"));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(4);
        check.accept("Escape closes the book", context.computeOnClient(c -> c.gui.screen() == null));
        context.runOnClient(c -> c.getConnection().sendCommand("sbu recipe golden plate"));
        context.waitTicks(6);
        point(context.computeOnClient(c -> ((ClientMenuScreen) c.gui.screen()).cross()));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
        check.accept("the cross closes the book", context.computeOnClient(c -> c.gui.screen() == null));
    }

    /** The page for more damage with a sword in the hand and armor on: it opens, ranks and changes the fight. */
    private void damage() {
        world.getServer().runOnServer(server -> {
            var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
            inventory.setItem(inventory.getSelectedSlot(), SbuClientGameTest.skyblockItem(Items.DIAMOND_SWORD, "ASPECT_OF_THE_DRAGON", "§6Aspect of the Dragons",
                    "§7Damage: §c+225", "§7Strength: §c+100", "", "§8This item can be reforged!", "§6§lLEGENDARY SWORD"));
            String[] kinds = {"BOOTS", "LEGGINGS", "CHESTPLATE", "HELMET"};
            for (int i = 0; i < kinds.length; i++) {
                inventory.setItem(36 + i, SbuClientGameTest.skyblockItem(Items.LEATHER, "UNSTABLE_DRAGON_" + kinds[i], "§6Unstable Dragon " + kinds[i],
                        "§7Health: §a+100", "§7Defense: §a+130", "§7Crit Chance: §c+5%", "§7Crit Damage: §c+15%", "",
                        "§8This item can be reforged!", "§6§lLEGENDARY " + kinds[i]));
            }
        });
        context.waitTicks(15);
        context.runOnClient(c -> c.getConnection().sendCommand("sbu damage"));
        context.waitTicks(8);
        context.takeScreenshot("sbu-more-damage");
        check.accept("the damage page lists upgrades for the sword and the armor", context.computeOnClient(c ->
                c.gui.screen() instanceof RankedScreen page && page.page().shown().stream().anyMatch(id -> id.contains("ASPECT_OF_THE_DRAGON"))
                        && page.page().shown().stream().anyMatch(id -> id.contains("UNSTABLE_DRAGON") || id.startsWith("gear/all/"))));
        close();
        context.runOnClient(c -> c.getConnection().sendCommand("sbu damage voidgloom"));
        context.waitTicks(8);
        context.takeScreenshot("sbu-more-damage-voidgloom");
        check.accept("a fight in the command is the one on the button", context.computeOnClient(c ->
                c.gui.screen() instanceof RankedScreen page && page.page().optionButtons().stream().anyMatch(b -> b.label().equals("Voidgloom"))));
        close();
        context.runOnClient(c -> mod.kernel().settings().reset(DamageUpgrades.TARGET));
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().getInventory().clearContent());
        context.waitTicks(5);
    }

    private void fishing() {
        context.runOnClient(c -> c.getConnection().sendCommand("sbu fishing"));
        context.waitTicks(8);
        String before = context.computeOnClient(c -> {
            if (!(c.gui.screen() instanceof RankedScreen screen)) return "";
            var option = screen.page().optionButtons().getFirst();
            String label = option.label();
            option.onKey(new KeyEvent(Key.ENTER, 0));
            return label;
        });
        context.waitTicks(5);
        check.accept("the fishing page switches islands", context.computeOnClient(c ->
                !before.isEmpty() && c.gui.screen() instanceof RankedScreen screen
                        && !screen.page().optionButtons().getFirst().label().equals(before)));
        close();
    }

    private void minions() {
        context.runOnClient(c -> mod.kernel().settings().set(MinionHelper.MARK_OPENED, true));
        // A real armor stand on the server with a chest beside it, clicked by the player.
        int stand = world.getServer().computeOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.level();
            var at = player.blockPosition().offset(2, 0, 0);
            level.setBlockAndUpdate(at.north(), Blocks.CHEST.defaultBlockState());
            var made = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
            made.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            level.addFreshEntity(made);
            return made.getId();
        });
        context.waitTicks(10);
        var seen = new CopyOnWriteArrayList<EntityUsed>();
        var watch = context.computeOnClient(c -> mod.kernel().events().subscribe(
                Id.of("gametest.minion"), EntityUsed.class, EventPriority.NORMAL, seen::add));
        context.runOnClient(c -> {
            var entity = c.level.getEntity(stand);
            c.player.lookAt(EntityAnchorArgument.Anchor.EYES, entity.getEyePosition());
        });
        context.waitTicks(3);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        context.runOnClient(c -> watch.close());
        // Left standing, the chest was in the way of the drops of a later section.
        world.getServer().runOnServer(server -> {
            var level = server.getPlayerList().getPlayers().getFirst().level();
            var made = level.getEntity(stand);
            level.removeBlock(made.blockPosition().north(), false);
            made.discard();
        });
        check.accept("a right click on a minion names the chest beside it " + seen,
                !seen.isEmpty() && seen.getFirst().beside().getFirst().equals("minecraft:chest"));
        var menu = new SimpleContainer(54);
        menu.setItem(4, SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "", "Info"));
        for (int i = 0; i < 3; i++) {
            menu.setItem(21 + i, SbuClientGameTest.skyblockItem(Items.COBBLESTONE, "COBBLESTONE", "Cobblestone").copyWithCount(64));
        }
        SbuClientGameTest.open(context, world, menu, 6, "Cobblestone Minion VIII");
        context.waitTicks(5);
        context.takeScreenshot("sbu-minion");
        check.accept("one opened minion marked after the real click",
                context.computeOnClient(c -> mod.session().values().get(MinionHelper.OPENED).orElse(0L) == 1));
        close();

        var crafted = new SimpleContainer(54);
        String[] names = {"Cobblestone", "Coal", "Snow", "Wheat", "Enderman", "Slime"};
        for (int i = 0; i < names.length; i++) {
            crafted.setItem(10 + i, SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "", names[i] + " Minion",
                    "✔ Tier I", "✔ Tier II", "✔ Tier III", "✖ Tier IV"));
        }
        SbuClientGameTest.open(context, world, crafted, 6, "Crafted Minions");
        var at = SbuClientGameTest.slotCentre(context, 10, false);
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(5);
        context.takeScreenshot("sbu-crafted-minions");
        check.accept("Crafted Minions shows its panel and the hovered minion's card",
                context.computeOnClient(c -> mod.menuExtras().panelBounds().isPresent()
                        && mod.menuExtras().hoverBounds().isPresent()));
        close();
    }

    private String title() {
        return context.computeOnClient(c -> c.gui.screen() == null ? "" : c.gui.screen().getTitle().getString());
    }

    private void type(String text) {
        for (char c : text.toCharArray()) context.getInput().pressKey(c == ' ' ? InputConstants.KEY_SPACE : InputConstants.KEY_A + (c - 'a'));
    }

    private void slot(int index) {
        var at = SbuClientGameTest.slotCentre(context, index, false);
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private void point(Rect at) {
        double scale = context.computeOnClient(c -> (double) c.getWindow().getGuiScale());
        context.getInput().setCursorPos((at.x() + at.width() / 2) * scale, (at.y() + at.height() / 2) * scale);
        context.waitTicks(3);
    }

    private void close() {
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(4);
        context.setScreen(() -> null);
        context.waitTicks(3);
    }
}
