package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * SAFE under architecture 10.2. Only a deliberate physical click can send one logged,
 * rate-limited command. No chains, repeats, slot clicks, rule, timer or event sends.
 */
@RegisterFeature(id = "everyday.quicknav")
public final class QuickNav implements Feature, MenuButtons.Provider {
    private static final String ROOT = "everyday.quicknav.";
    public static final Setting<String> BUTTONS = Setting.text(ROOT + "buttons", "").main();
    public static final Setting<Boolean> CONFIRM = Setting.toggle(ROOT + "confirm_warps", true);
    public static final Setting<Boolean> HIDE = Setting.toggle(ROOT + "hide_current_island", true);
    public static final Setting<Boolean> MARK = Setting.toggle(ROOT + "mark_current", true);
    public static final Setting<Boolean> INVENTORY = Setting.toggle(ROOT + "inventory", true);
    public static final Setting<Long> MAX = Setting.wholeNumber(ROOT + "max_buttons", 14, 4, 16);
    public static final Setting<String> LAYOUT = Setting.choice(ROOT + "layout", "top", "top", "side");
    private final NavPatterns patterns = new NavPatterns();
    private Settings settings;
    private Values values;
    private NavBook book;
    private NavContext.Prepared prepared;
    private ValuePublisher<Long> count;
    private ValuePublisher<String> current;

    public static void registerPatterns(BiConsumer<String, TextPattern[]> observed) {
        observed.accept("Skyblocker QuickNavigationConfig.java, SkyHanni StorageApi.kt", new TextPattern[]{NavPatterns.STORAGE});
        observed.accept("SkyHanni StorageApi.kt", new TextPattern[]{NavPatterns.ENDER, NavPatterns.BACKPACK});
        observed.accept("Skyblocker NewYearCakesHelper.java, QuickNavigationConfig.java", new TextPattern[]{NavPatterns.SEARCH});
    }

    @Override public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        count = context.own(values.publish(ValueKey.of("everyday.quicknav_count", Long.class)));
        current = context.own(values.publish(ValueKey.of("everyday.quicknav_current", String.class)));
        var registry = context.service(MenuButtons.class);
        var state = context.service(SkyblockState.class);
        var triggers = context.service(Triggers.class);
        book = new NavBook(settings.get(BUTTONS));
        context.own(registry.add(context.featureId(), this));
        context.own(registry.onUsed(context.featureId(), b -> triggers.fire(Id.of("everyday.quicknav_used"),
                Map.of("id", b.id(), "command", b.command()))));
        context.own(settings.onChange(BUTTONS, text -> {
            book = new NavBook(text);
            rebuild(registry, state.menu());
        }));
        for (Setting<?> option : List.of(CONFIRM, HIDE, MARK, INVENTORY, MAX, LAYOUT)) {
            context.own(settings.onChange(option, ignored -> rebuild(registry, state.menu())));
        }
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> rebuild(registry, state.menu())));
        context.own(values.observe(SkyblockValues.GUEST, ignored -> rebuild(registry, state.menu())));
        context.on(MenuChanged.class, change -> refresh(registry, change.menu()));
        rebuild(registry, state.menu());
    }

    /** Our island id for shortcuts. Another player's island or Garden is not home: the way back must stay. */
    static String here(Values values) {
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        boolean guest = values.get(SkyblockValues.GUEST).orElse(false);
        return guest && (island.equals("private_island") || island.equals("garden")) ? "" : island;
    }

    private void rebuild(MenuButtons registry, Optional<Menu> menu) {
        prepared = null;
        refresh(registry, menu);
    }

    private void refresh(MenuButtons registry, Optional<Menu> menu) {
        registry.invalidate();
        if (menu.isPresent()) buttons(menu);
        else closed();
    }

    private List<NavButton> shown() {
        return book.buttons().stream().filter(b -> shown(settings, b)).toList();
    }

    static boolean shown(Settings settings, NavButton button) {
        return !settings.get(LAYOUT).equals("side") || !settings.get(BUTTONS).isBlank() || NavDefaults.SIDE.contains(button.id());
    }

    @Override public String layout() { return settings.get(LAYOUT); }

    @Override public void closed() {
        count.set(0L);
        current.clear();
    }

    @Override public List<MenuButton> buttons(Optional<Menu> menu) {
        if (prepared == null) {
            var context = new NavContext(settings.get(HIDE), settings.get(MARK), settings.get(CONFIRM), settings.get(MAX));
            prepared = context.prepare(shown(), here(values));
        }
        List<MenuButton> result = menu.isEmpty() && !settings.get(INVENTORY) ? List.of()
                : prepared.buttons(menu, patterns);
        // In a dungeon the other menus are terminals, devices and chests: no tab to hit by mistake there.
        if (menu.isPresent() && Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("dungeon")
                && result.stream().allMatch(b -> b.state() == State.NORMAL)) result = List.of();
        count.set((long) result.size());
        for (var button : result) {
            if (button.state() != State.NORMAL) {
                current.set(button.id());
                return result;
            }
        }
        current.clear();
        return result;
    }
}
