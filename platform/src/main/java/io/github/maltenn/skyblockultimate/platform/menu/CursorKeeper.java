package io.github.maltenn.skyblockultimate.platform.menu;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Keeps the cursor where it was when one menu gives way to the next. Hypixel turns a page (Ender
 * Chest, Storage, Bazaar, the SkyBlock menu) by closing the menu and opening a new one; closing
 * grabs the mouse and re-centres it, so "Next" moves away from under the cursor every time. This
 * remembers the spot as the menu closes and, if a menu opens again within a short window, puts the
 * cursor back. It only moves the local cursor: no click, no packet, nothing sent to the server.
 * Works in every menu, on and off SkyBlock. If the mouse hook does not apply, menus centre the
 * cursor as in vanilla.
 */
public final class CursorKeeper {
    static final Id FEATURE = Id.of("menus.keep_cursor");
    static final Setting<Long> WINDOW = Setting.wholeNumber("menus.keep_cursor.window_ms", 500, 50, 3000);
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final CursorMemory MEMORY = new CursorMemory();
    private static Settings settings;
    private static boolean active;
    /** A menu was removed and nothing has grabbed the mouse since: the grab is that menu closing. */
    private static boolean menuClosing;
    private static boolean failed;
    private static double[] lastSpot;

    private CursorKeeper() {
    }

    public static ModuleDescriptor module() {
        return new ModuleDescriptor(Id.of("menus"), Set.of(), List.of(feature()));
    }

    static FeatureDescriptor feature() {
        Feature feature = context -> {
            settings = context.service(Settings.class);
            active = true;
            context.own(() -> {
                active = false;
                settings = null;
                MEMORY.forget();
            });
        };
        return new FeatureDescriptor(FEATURE, Scope.always(), RulesRating.SAFE, true,
                () -> feature, () -> List.of(WINDOW));
    }

    /** Marks each menu's removal, so the grab that follows is known to be a menu closing. */
    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            // A screen came up without a grab in between (a direct switch): no menu is closing.
            menuClosing = false;
            if (screen instanceof AbstractContainerScreen<?>) {
                ScreenEvents.remove(screen).register(removed -> menuClosing = true);
            }
        });
    }

    /** Before the game grabs the mouse (and centres it): remember the spot if a menu just closed. */
    public static void beforeGrab(double x, double y) {
        boolean closing = menuClosing;
        menuClosing = false;
        if (!active || !closing) {
            return;
        }
        try {
            var window = Minecraft.getInstance().getWindow();
            MEMORY.leave(x, y, window.getScreenWidth(), window.getScreenHeight(), System.currentTimeMillis());
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /**
     * After the game released the mouse for a new screen: the spot to put the cursor on, in window
     * pixels, or {@code null} to leave it centred. Only a menu gets the spot back; chat or the pause
     * menu after a menu closes open centred, and the remembered spot is dropped.
     */
    public static double[] afterRelease() {
        menuClosing = false;
        lastSpot = null;
        if (!active) {
            return null;
        }
        try {
            Minecraft client = Minecraft.getInstance();
            Screen opening = client.gui.screen();
            var window = client.getWindow();
            double[] spot = MEMORY.restore(window.getScreenWidth(), window.getScreenHeight(),
                    System.currentTimeMillis(), settings == null ? WINDOW.defaultValue() : settings.get(WINDOW));
            lastSpot = opening instanceof AbstractContainerScreen<?> ? spot : null;
            return lastSpot;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return null;
        }
    }

    /** For the game test: where the last screen opening put the cursor, or {@code null} for the centre. */
    public static double[] lastSpot() {
        return lastSpot;
    }

    private static void fail(Throwable e) {
        if (!failed) {
            failed = true;
            LOG.warn("Skyblock Ultimate: keeping the cursor between menus is unavailable", e);
        }
    }
}
