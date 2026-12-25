package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.TooltipScroll;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.platform.mixin.ClientTextTooltipAccessor;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.Util;
import org.joml.Vector2i;
import org.joml.Vector2ic;

/** Client-thread bridge shared by the two optional tooltip injections and screen events. */
public final class TooltipScrollHost implements TooltipScroll {
    public interface PositionerApplied {}

    private static final int FRAME = 4;
    private static final TooltipScrollHost HOST = new TooltipScrollHost();

    private final TooltipScroller scroll = new TooltipScroller();
    private final List<Handle> open = new ArrayList<>();
    private final int[] placed = new int[5];
    private AnimationClock clock;
    private KeyMapping up;
    private KeyMapping down;
    private boolean installed;
    private boolean failed;
    private int screenId;
    private int nameHash;
    private final FormattedCharSink hash = (index, style, codePoint) -> {
        nameHash = 31 * nameHash + codePoint;
        return true;
    };

    private TooltipScrollHost() {}

    public static TooltipScroll register(KeyMapping.Category category, AnimationClock clock) {
        HOST.clock = clock;
        try {
            HOST.up = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.tooltip_up",
                    InputConstants.KEY_PAGEUP, category));
            HOST.down = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.tooltip_down",
                    InputConstants.KEY_PAGEDOWN, category));
            ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> HOST.listen(screen));
            HOST.installed = PositionerApplied.class.isAssignableFrom(DefaultTooltipPositioner.class);
        } catch (RuntimeException | LinkageError error) {
            fail();
        }
        return HOST;
    }

    private void listen(Screen screen) {
        try {
            ScreenMouseEvents.allowMouseScroll(screen).register((current, x, y, h, v) -> !wheel(current, h, v));
            ScreenKeyboardEvents.allowKeyPress(screen).register(this::allowKey);
        } catch (RuntimeException | LinkageError error) {
            fail();
        }
    }

    @Override
    public boolean available() {
        return installed && !failed;
    }

    @Override
    public Subscription allow(Rules rules) {
        Handle handle = new Handle(rules);
        open.add(handle);
        scroll.rules(rules);
        return handle;
    }

    private final class Handle implements Subscription {
        private final Rules rules;

        Handle(Rules rules) {
            this.rules = rules;
        }

        @Override
        public void close() {
            if (!open.remove(this)) return;
            if (open.isEmpty()) scroll.close();
            else scroll.rules(open.getLast().rules);
        }
    }

    private long now() {
        return clock == null ? Util.getMillis() : (long) clock.now();
    }

    public static void observe(List<ClientTooltipComponent> lines) {
        try {
            if (!HOST.available()) return;
            HOST.placed[2] = 0;
            if (HOST.open.isEmpty()) return;
            Screen screen = Minecraft.getInstance().gui.screen();
            HOST.screenId = System.identityHashCode(screen);
            Object slot = screen instanceof AbstractContainerScreen<?> container
                    ? ((AbstractContainerScreenInvoker) container).sbu$hoveredSlot() : null;
            HOST.nameHash = 0;
            if (!lines.isEmpty() && lines.getFirst() instanceof ClientTextTooltipAccessor text) {
                text.sbu$text().accept(HOST.hash);
            }
            long identity = 31L * (31L * HOST.screenId + System.identityHashCode(slot)) + HOST.nameHash;
            HOST.scroll.observe(identity, HOST.now(), screen instanceof ChatScreen,
                    HOST.clock == null || HOST.clock.reducedMotion());
        } catch (RuntimeException | LinkageError error) {
            fail();
        }
    }

    /** The game creates a fresh mutable vector for every call. Reuse it when possible. */
    public static Vector2ic place(Vector2ic base, int screenW, int screenH, int width, int height) {
        if (!HOST.available()) return base;
        int[] at = HOST.scroll.place(base.x(), base.y(), width, height, screenW, screenH, FRAME, HOST.now());
        HOST.placed[0] = at[0];
        HOST.placed[1] = at[1];
        HOST.placed[2] = width;
        HOST.placed[3] = height;
        HOST.placed[4] = base.y();
        if (base.x() == at[0] && base.y() == at[1]) return base;
        if (base instanceof Vector2i point) return point.set(at[0], at[1]);
        return new Vector2i(at[0], at[1]);
    }

    private boolean active(Screen screen) {
        return available() && !open.isEmpty() && screenId == System.identityHashCode(screen);
    }

    private boolean wheel(Screen screen, double horizontal, double vertical) {
        try {
            return active(screen) && scroll.wheel(horizontal, vertical, Minecraft.getInstance().hasShiftDown(), now());
        } catch (RuntimeException | LinkageError error) {
            fail();
            return false;
        }
    }

    private boolean allowKey(Screen screen, KeyEvent key) {
        try {
            if (screen instanceof ChatScreen || screen.getFocused() instanceof EditBox || !active(screen)) return true;
            int direction = down.matches(key) ? 1 : up.matches(key) ? -1 : 0;
            if (direction == 0) return true;
            return !TooltipStyle.wheel(-4 * direction) && !scroll.page(direction, now());
        } catch (RuntimeException | LinkageError error) {
            fail();
            return true;
        }
    }

    public static void fail() {
        HOST.failed = true;
    }

    public static String status() {
        String health = HOST.failed ? "failed" : HOST.available() ? "hooks ok" : "missing";
        return health + (HOST.open.isEmpty() ? ", inactive" : ", active") + ", " + HOST.scroll.moves() + " moves, last overflow "
                + Math.max(HOST.scroll.overflowX(), HOST.scroll.overflowY()) + " px";
    }

    /** Game test snapshot of x, y, width, height and vanilla y. */
    public static int[] lastPlaced() { return HOST.placed.clone(); }
    public static double scrollY() { return HOST.scroll.scrollY(); }
}
