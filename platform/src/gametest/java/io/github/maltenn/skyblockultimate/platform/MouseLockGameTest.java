package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.garden.MouseLock;
import java.util.Arrays;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.Items;

/** Exercise the actual mouse deltas, with an unlocked positive control before suppression. */
final class MouseLockGameTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;

    MouseLockGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                      BiConsumer<String, Boolean> check, Consumer<String> report) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
        this.report = report;
    }

    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var screen = context.computeOnClient(c -> c.gui.screen());
        Rotation initial = rotation();
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        var enabled = Setting.toggle("garden.mouse_lock.enabled", false);
        var settings = mod.kernel().settings();
        var previousEnabled = context.computeOnClient(c -> settings.isOverridden(enabled)
                ? settings.get(enabled) : null);
        var previousAxes = context.computeOnClient(c -> settings.isOverridden(MouseLock.AXES)
                ? settings.get(MouseLock.AXES) : null);
        var key = context.computeOnClient(c -> Arrays.stream(c.options.keyMappings)
                .filter(k -> k.getName().equals("key.skyblockultimate.mouse_lock")).findFirst().orElseThrow());
        var original = context.computeOnClient(c -> KeyMappingHelper.getBoundKeyOf(key));
        var letter = InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_L);
        var conflicts = context.computeOnClient(c -> Arrays.stream(c.options.keyMappings)
                .filter(k -> k != key && letter.equals(KeyMappingHelper.getBoundKeyOf(k))).toList());
        try {
            if (creative) world.getServer().runCommand("gamemode survival @a");
            context.runOnClient(c -> mod.session().accept(
                    new Facts.Location("gametest", "SKYBLOCK", null, "garden", "Garden")));
            context.waitTicks(3);
            context.runOnClient(c -> {
                settings.override(enabled, true);
                mod.kernel().features().refresh();
                settings.override(MouseLock.AXES, "both");
                conflicts.forEach(k -> k.setKey(InputConstants.UNKNOWN));
                key.setKey(letter);
                KeyMapping.resetMapping();
            });
            grab();
            if (!move("unlocked control turns both axes", true, true)) {
                report.accept("Mouse lock cannot be proven because the unlocked control failed.");
                return;
            }

            press();
            check.accept("L locks the camera", locked());
            move("locked: a mouse move leaves yaw and pitch unchanged", false, false);
            check.accept("mouse hook applied", context.computeOnClient(c ->
                    mod.session().values().get(MouseLock.AVAILABLE).orElse(false)));
            context.takeScreenshot("sbu-input-mouse-lock");

            context.runOnClient(c -> settings.override(MouseLock.AXES, "yaw"));
            context.waitTicks(1);
            move("yaw lock keeps pitch free", false, true);
            context.runOnClient(c -> settings.override(MouseLock.AXES, "pitch"));
            context.waitTicks(1);
            move("pitch lock keeps yaw free", true, false);
            context.runOnClient(c -> settings.override(MouseLock.AXES, "both"));

            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(3);
            check.accept("inventory releases mouse lock", !locked() && !requested());
            grab();
            move("free after inventory", true, true);

            press();
            context.setScreen(() -> new ChatScreen("", false));
            context.waitTicks(3);
            grab();
            check.accept("chat preserves the request", requested() && locked());
            press();
            check.accept("L switches off mouse lock", !locked() && !requested());
            move("free after unlocking", true, true);

            toolRelease();
            teleportRelease();

            press();
            check.accept("locked before leaving the Garden", locked());
            context.runOnClient(c -> mod.session().accept(
                    new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
            context.waitTicks(3);
            check.accept("leaving the Garden clears the request", !requested() && !locked());
            move("free in the Hub", true, true);
        } finally {
            context.runOnClient(c -> {
                if (previousAxes == null) settings.clearOverride(MouseLock.AXES);
                else settings.override(MouseLock.AXES, previousAxes);
                if (previousEnabled == null) settings.clearOverride(enabled);
                else settings.override(enabled, previousEnabled);
                mod.kernel().features().refresh();
                key.setKey(original);
                conflicts.forEach(k -> k.setKey(letter));
                KeyMapping.resetMapping();
                c.player.setYRot(initial.yaw);
                c.player.setXRot(initial.pitch);
                c.gui.setScreen(screen);
                mod.session().accept(location);
            });
            if (creative) world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(3);
        }
    }

    private void toolRelease() {
        int slot = context.computeOnClient(c -> c.player.getInventory().getSelectedSlot());
        var original = context.computeOnClient(c -> c.player.getMainHandItem());
        try {
            context.runOnClient(c -> c.player.getInventory().setItem(slot, SbuClientGameTest.skyblockItem(
                    Items.DIAMOND_AXE, "MELON_DICER", "Melon Dicer", "LEGENDARY AXE")));
            context.waitTicks(3);
            press();
            check.accept("locked with a farming tool", locked());
        } finally {
            context.runOnClient(c -> c.player.getInventory().setItem(slot, original));
        }
        context.waitTicks(3);
        check.accept("putting away the tool releases mouse lock", !locked() && !requested());
        move("free after tool change", true, true);
    }

    private void teleportRelease() {
        press();
        check.accept("locked before teleport", locked());
        var origin = context.computeOnClient(c -> c.player.position());
        try {
            world.getServer().runCommand("execute as @a at @s run tp @s ~ ~10 ~");
            context.waitFor(c -> c.player.getY() > origin.y + 8);
            context.waitTicks(3);
            check.accept("teleport releases mouse lock", !locked() && !requested());
            move("free after teleport", true, true);
        } finally {
            world.getServer().runCommand("tp @a " + origin.x + " " + origin.y + " " + origin.z);
            context.waitTicks(3);
        }
    }

    private void grab() {
        context.runOnClient(c -> {
            c.gui.setScreen(null);
            c.mouseHandler.grabMouse();
        });
        context.waitTicks(2);
        // 26.4 consumes the first onMove after a grab to establish the cursor anchor.
        context.getInput().moveCursor(0, 0);
        context.waitTick();
    }

    private void press() {
        context.getInput().pressKey(InputConstants.KEY_L);
        context.waitTicks(2);
    }

    private boolean locked() {
        return context.computeOnClient(c -> mod.session().values().get(MouseLock.LOCKED).orElse(false));
    }

    private boolean requested() {
        return context.computeOnClient(c -> mod.services().cameraInput().current().active());
    }

    private record Rotation(float yaw, float pitch) {}

    private Rotation rotation() {
        return context.computeOnClient(c -> new Rotation(c.player.getYRot(), c.player.getXRot()));
    }

    private boolean move(String label, boolean yaw, boolean pitch) {
        Rotation before = rotation();
        boolean ready = context.computeOnClient(c -> c.isWindowActive() && c.mouseHandler.isMouseGrabbed());
        // Avoid hitting the pitch limit over several successive unlocked moves.
        context.getInput().moveCursor(200, before.pitch > 60 ? -120 : 120);
        long frame = context.computeOnClient(c -> mod.hud().frames());
        context.waitTicks(2);
        context.waitFor(c -> mod.hud().frames() > frame);
        Rotation after = rotation();
        boolean ok = ready && (before.yaw != after.yaw) == yaw && (before.pitch != after.pitch) == pitch;
        check.accept(label + " (" + before + " to " + after + ", mouse ready=" + ready + ")", ok);
        return ok;
    }
}
