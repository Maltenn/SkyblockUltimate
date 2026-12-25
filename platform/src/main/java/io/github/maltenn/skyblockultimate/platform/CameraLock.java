package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.world.CameraInput.Lock;
import io.github.maltenn.skyblockultimate.api.world.CameraLockToggled;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.world.CameraLockRegistry;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;

/** Client thread only. The turn hook reads only the effective axes from the last tick. */
public final class CameraLock {
    public interface Applied {}

    private static final Id FEATURE = Id.of("garden.mouse_lock");
    private static CameraLockRegistry registry;
    private static SkyblockUltimateClient mod;
    private static KeyMapping key;
    private static final PressOnce ONCE = new PressOnce();
    private static Lock effective = Lock.NONE;
    private static Screen previous;
    private static boolean failed;

    private CameraLock() {}

    static void install(CameraLockRegistry input, SkyblockUltimateClient client, KeyMapping.Category category) {
        registry = input;
        mod = client;
        try {
            key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.mouse_lock",
                    InputConstants.UNKNOWN.getValue(), category));
        } catch (LinkageError | RuntimeException e) {
            key = null;
        }
    }

    static boolean hookApplied() {
        return !failed && Applied.class.isAssignableFrom(MouseHandler.class);
    }

    static boolean toggle(String source) {
        if (!mod.session().context().onSkyblock() || mod.kernel().features().state(FEATURE) != FeatureState.ACTIVE) {
            return false;
        }
        mod.kernel().events().post(new CameraLockToggled(source));
        return true;
    }

    static void tick(Minecraft client) {
        try {
            Screen screen = client.gui.screen();
            boolean pressed = false;
            while (key != null && key.consumeClick()) pressed = true;
            // The keyboard repeats a held key: without this the lock would switch on and off until it is let go.
            if (key != null && ONCE.fresh(pressed, screen != null, () -> PressOnce.down(key))) toggle("key");
            Lock lock = registry.current();
            if (screen != null && screen != previous && !(screen instanceof ChatScreen)
                    && lock.active() && lock.releaseOnMenu()) {
                registry.released("menu");
                lock = registry.current();
            }
            previous = screen;
            boolean healthy = hookApplied();
            effective = healthy && screen == null && client.player != null && mod.session().context().onSkyblock()
                    ? lock : Lock.NONE;
            registry.report(healthy, effective.active());
        } catch (LinkageError | RuntimeException e) {
            key = null;
            failed = true;
            effective = Lock.NONE;
            registry.report(false, false);
        }
    }

    public static double yaw(double delta) {
        try {
            return !failed && effective.yaw() ? delta * effective.kept() : delta;
        } catch (LinkageError | RuntimeException e) {
            failed = true;
            return delta;
        }
    }

    public static double pitch(double delta) {
        try {
            return !failed && effective.pitch() ? delta * effective.kept() : delta;
        } catch (LinkageError | RuntimeException e) {
            failed = true;
            return delta;
        }
    }
}
