package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.core.hud.HeldLayer;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.everyday.HudLayerFeature;
import io.github.maltenn.skyblockultimate.features.everyday.InventoryHud;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.platform.ui.ClearItems;
import io.github.maltenn.skyblockultimate.platform.ui.HudEditorScreen;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** Drives the real mapping, scope shortcut and client command in a world. */
final class HudLayerGameTest {
    private static final Id HELD = Id.of("gametest.held");
    private static final Id NORMAL = Id.of("gametest.normal");
    private static final int K = InputConstants.KEY_K;
    private static final Setting<Boolean> INVENTORY = Setting.toggle("everyday.inventory_hud.enabled", false);
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.hud_layer.enabled", true);
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;

    HudLayerGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                     BiConsumer<String, Boolean> check, Consumer<String> report) {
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
        var key = context.computeOnClient(c -> Arrays.stream(c.options.keyMappings)
                .filter(k -> k.getName().equals("key.skyblockultimate.hud_layer")).findFirst().orElseThrow());
        var binding = context.computeOnClient(c -> KeyMappingHelper.getBoundKeyOf(key));
        // Don't change inventory settings during the HUD test.
        var lock = context.computeOnClient(c -> KeyMapping.get("key.skyblockultimate.slot_lock"));
        var lockBinding = context.computeOnClient(c -> KeyMappingHelper.getBoundKeyOf(lock));
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(restoreOverride(settings, ENABLED),
                restoreOverride(settings, HudLayerFeature.KEY), restoreOverride(settings, HudLayerFeature.MODE),
                restoreOverride(settings, INVENTORY), restoreOverride(settings, InventoryHud.MODE),
                restoreOverride(settings, HudEditorScreen.HINT_SEEN)));
        var widgets = new ArrayList<Subscription>();
        try {
            visit("hub", "Hub");
            Id hub = context.computeOnClient(c -> mod.hud().contextId());
            check.accept("Hub has an island scope", hub != null);
            context.runOnClient(c -> {
                settings.override(ENABLED, true);
                settings.override(HudLayerFeature.KEY, "hold");
                settings.override(HudLayerFeature.MODE, "add");
                settings.override(HudEditorScreen.HINT_SEEN, true);
                mod.kernel().features().refresh();
                mod.services().hudLayer().cancel();
                Hud hud = mod.kernel().services().get(Hud.class);
                widgets.add(hud.add(sample(HELD, "Held")));
                widgets.add(hud.add(sample(NORMAL, "Normal")));
                layout.put(null, HELD, at(40, 40).withHidden(true));
                layout.put(HeldLayer.GLOBAL, HELD, at(40, 40));
                layout.put(null, NORMAL, at(40, 70));
                lock.setKey(InputConstants.UNKNOWN);
                key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(K));
                KeyMapping.resetMapping();
                c.gui.setScreen(null);
            });
            context.waitTicks(5);
            check.accept("normal HUD before K", visible(NORMAL) && !visible(HELD) && !shown());
            hold();
            check.accept("K adds the fully visible held card", visible(HELD) && visible(NORMAL)
                    && presence() == 1 && shown());
            context.takeScreenshot("sbu-gametest-hud-held");
            context.getInput().releaseKey(K);
            context.waitTicks(1);
            float fading = presence();
            report.accept("Held presence one tick after release " + fading);
            context.waitTicks(5);
            if (fading > 0 && fading < 1) check.accept("held presence decreased", presence() < fading);
            check.accept("released K hides held card", !visible(HELD) && !shown());

            context.runOnClient(c -> settings.override(HudLayerFeature.MODE, "replace"));
            hold();
            check.accept("replace keeps only held card", visible(HELD) && !visible(NORMAL));
            release();
            check.accept("normal card returns", visible(NORMAL));

            context.runOnClient(c -> settings.override(HudLayerFeature.KEY, "toggle"));
            press(K);
            check.accept("toggle on", shown());
            context.setScreen(() -> new ChatScreen("", false));
            context.waitTicks(3);
            check.accept("toggle survives chat", shown());
            context.setScreen(() -> null);
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(3);
            check.accept("inventory hides layer", !shown());
            context.setScreen(() -> null);
            context.waitTicks(3);
            check.accept("closing inventory restores layer", shown());
            press(K);
            check.accept("toggle off", !shown());

            context.runOnClient(c -> {
                settings.override(HudLayerFeature.KEY, "hold");
                layout.put(HeldLayer.of(hub), HELD, at(95, 55));
            });
            hold();
            check.accept("Hub uses local held placement", positioned(95, 55));
            release();
            visit("crystal_hollows", "Crystal Hollows");
            hold();
            check.accept("Hollows uses global held placement", positioned(40, 40));
            release();
            visit("hub", "Hub");

            // The editor saves on close. Keep the temporary cards out of that file.
            context.runOnClient(c -> layout.replaceWith(saved));
            context.setScreen(() -> new HudEditorScreen(mod.hud()));
            context.waitTicks(3);
            check.accept("editor starts at base", scope() == null);
            press(InputConstants.KEY_G);
            check.accept("G selects held", HeldLayer.GLOBAL.equals(scope()));
            press(InputConstants.KEY_G);
            check.accept("G restores base", scope() == null);
            press(InputConstants.KEY_E);
            check.accept("E selects Hub", hub.equals(scope()));
            press(InputConstants.KEY_G);
            check.accept("G selects held Hub", HeldLayer.of(hub).equals(scope()));
            press(InputConstants.KEY_G);
            check.accept("G restores Hub", hub.equals(scope()));
            press(InputConstants.KEY_E);
            check.accept("E restores base", scope() == null);
            context.setScreen(() -> null);
            check.accept("scope alone preserves layout", context.computeOnClient(c -> saved.equals(layout)));
            for (boolean expected : List.of(true, false)) {
                context.runOnClient(c -> c.getConnection().sendCommand("sbu hud held"));
                context.waitTicks(3);
                check.accept("held command sets shown to " + expected, shown() == expected);
            }
            inventoryCards(settings);
        } finally {
            context.getInput().releaseKey(InputConstants.KEY_LALT);
            context.getInput().releaseKey(K);
            context.runOnClient(c -> {
                // The showcase cards the later editor steps click.
                mod.hud().runtime().preview(java.util.Set.of(Id.of("everyday.event_timers"),
                        Id.of("everyday.skill_tracker"), Id.of("garden.hud")));
                layout.replaceWith(saved);
                c.gui.setScreen(screen);
                widgets.forEach(Subscription::close);
                key.setKey(binding);
                lock.setKey(lockBinding);
                KeyMapping.resetMapping();
                mod.services().hudLayer().cancel();
                restore.forEach(Runnable::run);
                mod.kernel().features().refresh();
                mod.session().accept(previous);
            });
            context.waitTicks(5);
        }
    }

    private void inventoryCards(SettingsStore settings) {
        var bag = Id.of("everyday.inventory_hud");
        var armor = InventoryHud.ARMOR.id();
        var gear = InventoryHud.EQUIPMENT.id();
        context.runOnClient(c -> {
            settings.override(INVENTORY, true);
            settings.override(InventoryHud.MODE, "details");
            mod.kernel().features().refresh();
            mod.hud().runtime().preview(java.util.Set.of(armor, gear));
            var stack = new SkyblockItem("DIAMOND", java.util.Optional.empty(), "Diamond", List.of(), 64,
                    java.util.Optional.empty(), "", false, java.util.Optional.empty(), 0, 0, false,
                    java.util.Map.of(), java.util.Map.of(), List.of(), java.util.Optional.empty(), java.util.Map.of());
            mod.kernel().events().post(new InventorySnapshot(java.util.Map.of(9, stack, 17, stack, 35, stack)));
        });
        context.waitTicks(10);
        check.accept("inventory waits for details while both gear previews draw", !visible(bag) && visible(armor) && visible(gear));
        context.getInput().holdKey(InputConstants.KEY_LALT);
        context.waitTicks(8);
        check.accept("details shows separated inventory, armor and equipment", context.computeOnClient(c -> {
            var cards = mod.hud().runtime().drawnRects();
            return List.of(bag, armor, gear).stream().allMatch(id -> cards.containsKey(id)
                    && cards.entrySet().stream().noneMatch(e -> !id.equals(e.getKey()) && cards.get(id).intersects(e.getValue())));
        }));
        context.takeScreenshot("sbu-gametest-inventory-hud");
        context.getInput().releaseKey(InputConstants.KEY_LALT);
        context.waitTicks(8);
        check.accept("inventory folds on release", !visible(bag));
        inventoryLooks(settings, bag, armor, gear);
    }

    /** The player's real stacks, see-through, in each look and shape: on screen without a key. */
    private void inventoryLooks(SettingsStore settings, Id... cards) {
        long clear = context.computeOnClient(c -> ClearItems.drawn());
        context.runOnClient(c -> {
            var ids = List.of("DIAMOND_PICKAXE", "WHEAT", "ENDER_PEARL", "EMERALD", "GOLDEN_CARROT", "BLAZE_ROD", "BONE", "COAL");
            var slots = new java.util.HashMap<Integer, SkyblockItem>();
            for (int i = 0; i < 33; i++) {
                if (i % 7 == 5) continue;
                String id = ids.get(i % ids.size());
                slots.put(i, new SkyblockItem(id, java.util.Optional.empty(), id, List.of(), i % 8 == 0 ? 1 : 7 * i % 64 + 1,
                        java.util.Optional.empty(), "", false, java.util.Optional.empty(), 0, 0, false,
                        java.util.Map.of(), java.util.Map.of(), List.of(), java.util.Optional.empty(), java.util.Map.of()));
            }
            slots.put(9, slots.get(0));
            mod.kernel().events().post(new InventorySnapshot(slots));
            var worn = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
            worn.setDamageValue(900);
            c.player.getInventory().setItem(9, worn);
            settings.override(InventoryHud.MODE, "always");
        });
        String before = context.computeOnClient(c -> Looks.current(settings));
        try {
            for (String look : Looks.LEVELS) {
                context.runOnClient(c -> Looks.choose(settings, look));
                context.waitTicks(8);
                check.accept("inventory always on screen, " + look, visible(cards[0]));
                context.takeScreenshot("sbu-gametest-inventory-" + look);
            }
            for (int i = 0; i < 2; i++) {
                long items = i == 0 ? 100 : 30;
                context.runOnClient(c -> {
                    settings.override(InventoryHud.ITEMS, items);
                    settings.override(InventoryHud.BACKGROUND, 0L);
                    settings.override(InventoryHud.SHAPE, "tall");
                    settings.override(InventoryHud.HOTBAR, true);
                });
                context.waitTicks(8);
                context.takeScreenshot("sbu-gametest-inventory-items-" + items);
            }
            check.accept("items drawn see-through", ClearItems.available() && context.computeOnClient(c -> ClearItems.drawn()) > clear);
        } finally {
            context.runOnClient(c -> {
                c.player.getInventory().setItem(9, net.minecraft.world.item.ItemStack.EMPTY);
                for (Setting<?> setting : List.of(InventoryHud.ITEMS, InventoryHud.BACKGROUND, InventoryHud.SHAPE, InventoryHud.HOTBAR)) {
                    settings.clearOverride(setting);
                }
                Looks.choose(settings, before);
            });
        }
    }

    private static HudWidget sample(Id id, String text) {
        return HudWidget.builder(id.value()).show(Show.ALWAYS).placement(Placement.screen(Anchor.TOP_LEFT, 8, 8))
                .content(v -> Element.text(text)).build();
    }

    private static WidgetLayout at(int x, int y) {
        return WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, x, y));
    }

    private boolean positioned(int x, int y) {
        return context.computeOnClient(c -> {
            var rect = mod.hud().runtime().drawnRects().get(HELD);
            return rect != null && rect.x() == x && rect.y() == y;
        });
    }

    private Id scope() {
        return context.computeOnClient(c -> ((HudEditorScreen) c.gui.screen()).editor().scope());
    }

    private boolean shown() {
        return context.computeOnClient(c -> mod.session().values().get(HudLayerFeature.SHOWN).orElseThrow());
    }

    private boolean visible(Id id) {
        return context.computeOnClient(c -> mod.hud().runtime().drawnRects().containsKey(id));
    }

    private float presence() {
        return context.computeOnClient(c -> mod.hud().runtime().presence(HELD));
    }

    private void visit(String mode, String name) {
        context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, name)));
        context.waitTicks(3);
    }

    private void hold() {
        context.getInput().holdKey(K);
        context.waitTicks(5);
    }

    private void release() {
        context.getInput().releaseKey(K);
        context.waitTicks(5);
    }

    private void press(int key) {
        context.getInput().pressKey(key);
        context.waitTicks(3);
    }

    private static <T> Runnable restoreOverride(SettingsStore settings, Setting<T> setting) {
        T value = settings.get(setting);
        return settings.isOverridden(setting)
                ? () -> settings.override(setting, value) : () -> settings.clearOverride(setting);
    }
}
