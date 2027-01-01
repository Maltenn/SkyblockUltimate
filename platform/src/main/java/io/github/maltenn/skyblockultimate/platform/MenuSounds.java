package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiSound;
import io.github.maltenn.skyblockultimate.platform.menu.SkyblockMenus;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Our interface sounds (Marc, rounds 12 to 16): soft vibraphone notes and one switch click, all CC0
 * (docs/design/overhaul/mocks/snd16/SOURCES.md). Everything is local, plays on the game's UI slider,
 * and moves a little in pitch each time so a repeat never sounds like a machine.
 *
 * <p>Used on the client thread only.
 */
public final class MenuSounds {
    /** Buttons, tabs, sliders, switches and menus opening and closing. */
    public static final Setting<Boolean> MENUS = Setting.toggle("appearance.sounds.menus", true);
    /** Picking up and putting down items. */
    public static final Setting<Boolean> ITEMS = Setting.toggle("appearance.sounds.items", true);
    /** Level ups, drops, rare mobs, notices and warnings; off plays the game's own notes and bells. */
    public static final Setting<Boolean> MOMENTS = Setting.toggle("appearance.sounds.moments", true);
    /** Keys while typing in chat, search fields and signs (Marc: off by default, as an option). */
    public static final Setting<Boolean> TYPING = Setting.toggle("appearance.sounds.typing", false);
    public static final Setting<Long> VOLUME = Setting.wholeNumber("appearance.sounds.volume", 60, 0, 100);
    public static final List<Setting<?>> SETTINGS = List.of(MENUS, ITEMS, MOMENTS, TYPING, VOLUME);

    private static final Holder<SoundEvent> CLICK = event("click");
    private static final Holder<SoundEvent> SLIDE = event("slide");
    private static final Holder<SoundEvent> SWITCH_ON = event("switch_on");
    private static final Holder<SoundEvent> SWITCH_OFF = event("switch_off");
    private static final Holder<SoundEvent> OPEN = event("open");
    private static final Holder<SoundEvent> CLOSE = event("close");
    private static final Holder<SoundEvent> PICK_UP = event("pick_up");
    private static final Holder<SoundEvent> PUT_DOWN = event("put_down");
    private static final List<Holder<SoundEvent>> KEYS = List.of(event("key_1"), event("key_2"), event("key_3"), event("key_4"), event("key_5"));
    private static final Holder<SoundEvent> SPACE = event("space");
    private static final Holder<SoundEvent> DELETE = event("delete");
    private static final Holder<SoundEvent> ENTER = event("enter");
    private static final Holder<SoundEvent> NOTICE = event("notice");
    private static final Holder<SoundEvent> LEVEL_UP = event("level_up");
    private static final Holder<SoundEvent> TIMER = event("timer");
    private static final Holder<SoundEvent> RARE_DROP = event("rare_drop");
    private static final Holder<SoundEvent> HUGE_DROP = event("huge_drop");
    private static final Holder<SoundEvent> RARE_MOB = event("rare_mob");
    private static final Holder<SoundEvent> COINS = event("coins");
    private static final Holder<SoundEvent> WARNING = event("warning");
    /** Picking up a dot of a guide line (Marc, 2026-12-29), by the player's choice; "off" has none. */
    private static final Map<String, List<Holder<SoundEvent>>> DOTS =
            Map.of("light", dots("light"), "clean", dots("clean"), "wood", dots("wood"));
    /** Dots picked up faster than this would run into each other. */
    private static final long DOT_GAP_NANOS = 90_000_000L;

    /** Sliders and held keys: at most one sound in this time. */
    private static final long GAP_NANOS = 40_000_000L;
    /** Hypixel closes a menu and opens the next: only a menu that stays closed this long has closed. */
    private static final int CLOSE_TICKS = 2;

    /** SkyBlock menus whose slots hold real items. */
    private static final Set<String> ITEM_MENUS = Set.of("accessory_bag", "quiver", "wardrobe", "create_auction",
            "create_bin_auction", "craft_item", "anvil", "enchant_item", "player_trade", "salvage");

    private static Settings settings;
    private static Values values;
    private static long lastStep;
    private static int lastKey = -1;
    private static long lastDot;
    private static int lastDotClip = -1;
    private static boolean open;
    private static int closedFor;

    private MenuSounds() {
    }

    public static void install(Settings value, Values readings) {
        settings = value;
        values = readings;
        ClientTickEvents.END_CLIENT_TICK.register(MenuSounds::tick);
    }

    /**
     * Whether a slot is a button of a SkyBlock menu rather than a place for items: a filled slot of a
     * chest menu we recognise, except the menus that hold the player's own items.
     */
    public static boolean isMenuButton(AbstractContainerMenu menu, Slot slot) {
        if (values == null || !(menu instanceof ChestMenu) || slot.container instanceof Inventory || !slot.hasItem()) {
            return false;
        }
        return values.get(SkyblockValues.MENU).filter(type -> !type.equals(Menu.UNKNOWN) && !ITEM_MENUS.contains(type)).isPresent();
    }

    private static Holder<SoundEvent> event(String name) {
        return Holder.direct(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("skyblockultimate", "ui." + name)));
    }

    private static List<Holder<SoundEvent>> dots(String kind) {
        return IntStream.rangeClosed(1, 5).mapToObj(i -> event("dot_" + kind + "_" + i)).toList();
    }

    private static boolean on(Setting<Boolean> setting) {
        return settings != null && settings.get(setting);
    }

    static boolean moments() {
        return on(MOMENTS);
    }

    /** Whether our click replaces the game's button click. */
    public static boolean menus() {
        return on(MENUS);
    }

    /** One of the alert sounds in our set; its volume and pitch are the player's own choice for it. */
    static SimpleSoundInstance cue(Alerts.Sound cue, float pitch, float volume) {
        return SimpleSoundInstance.forUI(switch (cue) {
            case PING -> NOTICE;
            case LEVEL_UP -> LEVEL_UP;
            case BELL -> TIMER;
            case RARE -> RARE_DROP;
            case WARNING -> WARNING;
            case HUGE -> HUGE_DROP;
            case MOB -> RARE_MOB;
            case COINS -> COINS;
        }, pitch, volume);
    }

    /** The player picked up a dot of a guide line: one of five clips, never the same one twice in a row. */
    public static void trail() {
        var clips = settings == null ? null : DOTS.get(settings.get(Appearance.TRAIL_SOUND));
        long now = System.nanoTime();
        if (clips == null || now - lastDot < DOT_GAP_NANOS) {
            return;
        }
        lastDot = now;
        lastDotClip = other(clips.size(), lastDotClip);
        play(clips.get(lastDotClip), 0.035f);
    }

    private static void play(Holder<SoundEvent> event, float vary) {
        at(event, 1 + (ThreadLocalRandom.current().nextFloat() * 2 - 1) * vary);
    }

    private static void at(Holder<SoundEvent> event, float pitch) {
        float volume = settings.get(VOLUME) / 100f;
        if (volume <= 0) {
            return;
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }

    /** At most one of these every {@link #GAP_NANOS}. */
    private static boolean tooSoon() {
        long now = System.nanoTime();
        if (now - lastStep < GAP_NANOS) {
            return true;
        }
        lastStep = now;
        return false;
    }

    /** What the setup tour lets the player hear, by the switch each sound belongs to. */
    public enum Sample {
        CLICK("Click", MENUS), SWITCH("Switch", MENUS), PICK_UP("Pick up", ITEMS), TYPE("Type", TYPING),
        LEVEL_UP("Level up", MOMENTS), RARE_DROP("Rare drop", MOMENTS), HUGE_DROP("Huge drop", MOMENTS),
        RARE_MOB("Rare mob", MOMENTS);

        public final String label;
        private final Setting<Boolean> part;

        Sample(String label, Setting<Boolean> part) {
            this.label = label;
            this.part = part;
        }

        public boolean on() {
            return MenuSounds.on(part);
        }

        public void play() {
            if (!on()) {
                return;
            }
            switch (this) {
                case CLICK -> click();
                case SWITCH -> screen(UiSound.SWITCH_ON);
                case PICK_UP -> MenuSounds.play(MenuSounds.PICK_UP, 0.03f);
                case TYPE -> typed('a');
                case LEVEL_UP -> MenuSounds.play(MenuSounds.LEVEL_UP, 0);
                case RARE_DROP -> MenuSounds.play(MenuSounds.RARE_DROP, 0);
                case HUGE_DROP -> MenuSounds.play(MenuSounds.HUGE_DROP, 0);
                case RARE_MOB -> MenuSounds.play(MenuSounds.RARE_MOB, 0);
            }
        }
    }

    public static void click() {
        if (on(MENUS)) {
            play(CLICK, 0.025f);
        }
    }

    public static void slide() {
        if (on(MENUS) && !tooSoon()) {
            play(SLIDE, 0.03f);
        }
    }

    /** What happened in one of our own screens. */
    public static void screen(UiSound sound) {
        switch (sound) {
            case CLICK -> click();
            case SLIDE -> slide();
            case SWITCH_ON, SWITCH_OFF -> {
                if (on(MENUS)) {
                    play(sound == UiSound.SWITCH_ON ? SWITCH_ON : SWITCH_OFF, 0.01f);
                }
            }
            case KEY -> typed('a');
            case SPACE -> typed(' ');
            case DELETE -> deleted();
        }
    }

    /** A key that changed the text. The same press never plays twice in a row. */
    public static void typed(int codePoint) {
        if (!on(TYPING)) {
            return;
        }
        if (codePoint == ' ') {
            play(SPACE, 0.02f);
            return;
        }
        lastKey = other(KEYS.size(), lastKey);
        play(KEYS.get(lastKey), 0.035f);
    }

    /** One of so many clips, never the last one again. */
    private static int other(int count, int last) {
        int next = ThreadLocalRandom.current().nextInt(count - 1);
        return next >= last && last >= 0 ? next + 1 : next;
    }

    public static void deleted() {
        if (on(TYPING) && !tooSoon()) {
            play(DELETE, 0.03f);
        }
    }

    public static void entered() {
        if (on(TYPING)) {
            play(ENTER, 0.02f);
        }
    }

    /**
     * What a click on a slot did to the item in hand. {@code button} is a slot of a SkyBlock menu: the
     * item there is a button the server puts straight back, so it clicks instead.
     */
    public static void slot(ItemStack before, ItemStack after, boolean button) {
        if (SkyblockMenus.elsewhere()) {
            return;
        }
        if (button) {
            click();
        } else if (on(ITEMS)) {
            if (before.isEmpty() && !after.isEmpty()) {
                play(PICK_UP, 0.03f);
            } else if (!before.isEmpty() && !ItemStack.matches(before, after)) {
                play(PUT_DOWN, 0.03f);
            }
        }
    }

    /** Once per client tick: a menu opened from the world, or closed back to it. */
    static void tick(Minecraft client) {
        boolean now = client.level != null && counts(client.gui.screen());
        if (now) {
            closedFor = 0;
            if (!open) {
                open = true;
                if (on(MENUS)) {
                    play(OPEN, 0.01f);
                }
            }
        } else if (open && ++closedFor > CLOSE_TICKS) {
            open = false;
            if (on(MENUS) && client.level != null && client.gui.screen() == null) {
                play(CLOSE, 0.01f);
            }
        }
    }

    /** Menus, not every screen: chat, the death screen and loading screens have no opening sound. */
    private static boolean counts(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> && !SkyblockMenus.theirs(screen) || screen instanceof PauseScreen
                || screen != null && !(screen instanceof ChatScreen)
                && screen.getClass().getName().startsWith("io.github.maltenn.skyblockultimate.");
    }
}
