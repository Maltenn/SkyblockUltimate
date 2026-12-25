package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.LeaveConfirm;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.reporting.DraftIconButton;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Disconnect takes a second click while a run or a slayer boss is at stake. Only screen events: the
 * button and what it does stay the game's, and on any error the first click leaves as always.
 */
public final class LeaveGuard {
    /** Whether a press goes through. The second one of a double-click is the same slip as the first. */
    static final class Presses {
        static final long DOUBLE_CLICK_MILLIS = 400;
        static final long FORGET_MILLIS = 6_000;
        /** A clock may start anywhere, below zero too, so no time stands for "never". */
        private boolean asked;
        private long first;
        /** The key of the first press is still down. Holding it repeats it many times a second. */
        private boolean held;

        boolean pass(long now) {
            if (!waiting(now)) {
                asked = true;
                first = now;
                return false;
            }
            return now - first >= DOUBLE_CLICK_MILLIS;
        }

        /** A press on the keyboard: only a new one counts, never one key held down. */
        boolean passKey(long now) {
            if (held) return false;
            boolean through = pass(now);
            held = !through;
            return through;
        }

        void released() {
            held = false;
        }

        boolean waiting(long now) {
            long since = now - first;
            return asked && since >= 0 && since < FORGET_MILLIS;
        }
    }

    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static boolean failed;

    private LeaveGuard() {}

    /** Registered after the pause menu's layout, so the button already has its look. */
    public static void register(Values values) {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!failed && screen instanceof PauseScreen pause && pause.showsPauseMenu()) watch(screen, values);
        });
    }

    private static void watch(Screen screen, Values values) {
        AbstractWidget button = Screens.getWidgets(screen).stream().filter(DraftIconButton.class::isInstance)
                .findFirst().orElse(null);
        if (button == null) return;
        var guard = new Guard(button, values);
        ScreenMouseEvents.allowMouseClick(screen).register((current, event) ->
                !event.buttonInfo().isLeftMouse() || !button.isActive() || !button.isMouseOver(event.x(), event.y()) || guard.press(false));
        ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) ->
                !event.isSelection() || current.getFocused() != button || guard.press(true));
        ScreenKeyboardEvents.beforeKeyRelease(screen).register((current, event) -> {
            if (event.isSelection()) guard.presses.released();
        });
        ScreenEvents.afterTick(screen).register(current -> guard.tick());
    }

    private static final class Guard {
        private final AbstractWidget button;
        private final Values values;
        private final Component label;
        private final String shortLabel;
        private final Presses presses = new Presses();
        private boolean asking;

        Guard(AbstractWidget button, Values values) {
            this.button = button;
            this.values = values;
            label = button.getMessage();
            shortLabel = VanillaSkin.shortLabel(button);
        }

        private static long now() {
            return System.nanoTime() / 1_000_000;
        }

        boolean press(boolean key) {
            if (failed) return true;
            try {
                var stake = values.get(LeaveConfirm.STAKE);
                if (stake.isEmpty() || (key ? presses.passKey(now()) : presses.pass(now()))) return true;
                asking = true;
                String question = "Leave the " + stake.get() + "?";
                button.setMessage(Component.literal(question));
                if (shortLabel != null) VanillaSkin.setShortLabel(button, question);
                return false;
            } catch (RuntimeException | LinkageError e) {
                failed = true;
                LOG.warn("Cannot ask before a disconnect", e);
                return true;
            }
        }

        void tick() {
            if (!asking || presses.waiting(now())) return;
            asking = false;
            button.setMessage(label);
            VanillaSkin.setShortLabel(button, shortLabel);
        }
    }
}
