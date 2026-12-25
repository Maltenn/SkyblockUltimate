package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Set;

@RegisterFeature(id = "everyday.skyblock_level_bar")
public final class SkyblockLevelBar implements Feature {
    private static final String ID = "everyday.skyblock_level_bar";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    /** Off by default: enchanting and anvils read the bar's own experience. */
    public static final Setting<Boolean> IN_XP_BAR = Setting.toggle(ID + ".in_xp_bar", false);
    public static final Setting<Boolean> SAVED = Setting.toggle(ID + ".saved", true);
    public static final Setting<Boolean> MENU = Setting.toggle(ID + ".menu", true);
    public static final Setting<Boolean> NEXT_UNLOCK = Setting.toggle(ID + ".next_unlock", true).onlyIf(HUD);
    public static final Setting<Boolean> HIDE_RIFT_DUNGEONS = Setting.toggle(ID + ".hide_rift_dungeons", true);

    static final ValueKey<Long> LEVEL = ValueKey.of("skyblock_level_bar.level", Long.class);
    static final ValueKey<Long> PROGRESS = ValueKey.of("skyblock_level_bar.progress", Long.class);
    static final ValueKey<Long> TO_NEXT = ValueKey.of("skyblock_level_bar.to_next", Long.class);
    static final ValueKey<Boolean> FRESH = ValueKey.of("skyblock_level_bar.fresh", Boolean.class);
    static final ValueKey<String> SOURCE = ValueKey.of("skyblock_level_bar.source", String.class);
    private record Panel(OptionalLong level, OptionalLong progress, boolean fresh, String unlock) {}
    private static final ValueKey<Panel> PANEL = ValueKey.of("skyblock_level_bar.panel", Panel.class);
    private static final Set<String> HIDDEN = Set.of("rift", "dungeon", "kuudra", "kuudras_hollow");
    /** Menus that spend vanilla experience: the bar shows it while one is open. */
    private static final Set<String> SPENDING = Set.of("enchant_item", "anvil");
    private static final String LABEL = "level";

    private final LevelBarState state = new LevelBarState();
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private String profile;
    private ValuePublisher<Long> level, progress, toNext;
    private ValuePublisher<Boolean> fresh;
    private ValuePublisher<String> source;
    private ValuePublisher<Panel> panel;
    private ValuePublisher<XpBar> bar;
    private Panel shown;
    private XpBar filled;
    private boolean spending;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        SkyblockState sky = context.service(SkyblockState.class);
        level = context.own(values.publish(LEVEL));
        progress = context.own(values.publish(PROGRESS));
        toNext = context.own(values.publish(TO_NEXT));
        fresh = context.own(values.publish(FRESH));
        source = context.own(values.publish(SOURCE));
        panel = context.own(values.publish(PANEL));
        bar = context.own(values.publish(XpBar.VALUE));
        shown = null;
        filled = null;
        spending = sky.menu().filter(menu -> SPENDING.contains(menu.type())).isPresent();

        for (var setting : List.of(HUD, IN_XP_BAR, NEXT_UNLOCK, HIDE_RIFT_DUNGEONS)) {
            context.own(settings.onChange(setting, ignored -> display()));
        }
        context.own(settings.onChange(MENU, enabled -> {
            if (enabled) sky.menu().ifPresent(this::menu);
        }));
        context.own(settings.onChange(SAVED, enabled -> load()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> display()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) identify(null);
        });
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        values.get(SkyblockValues.SKYBLOCK_LEVEL).ifPresent(state::onLevel);
        context.own(values.observe(SkyblockValues.SKYBLOCK_LEVEL, number -> number.ifPresent(n -> {
            state.onLevel(n);
            // TabState publishes the level before identifying a possible profile switch.
            publish(false);
        })));
        sky.tabList().widgets().forEach(this::read);
        context.on(TabWidgetChanged.class, event -> event.widget().ifPresent(this::read));
        context.on(SkyblockXpGained.class, gain -> {
            state.onGain(gain);
            publish(true);
        });
        context.on(MenuChanged.class, event -> {
            spending = event.menu().filter(menu -> SPENDING.contains(menu.type())).isPresent();
            event.menu().ifPresent(this::menu);
            display();
        });
        sky.menu().ifPresent(this::menu);
        publish(true);

        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("SkyBlock Level")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.EXPERIENCE_BAR),
                        Anchor.CENTER_RIGHT, Anchor.CENTER_LEFT, 6, 0, 1f))
                .show(Show.WHEN_ACTIVE).activity(LEVEL, PROGRESS).rows(1).content(SkyblockLevelBar::content)
                .preview(PANEL, new Panel(OptionalLong.of(302), OptionalLong.of(45), true,
                        "Level 320 prefix color in 1,755 XP")).build()));
    }

    private void identify(String id) {
        // A reading between the profile name and its ID belongs to the incoming profile.
        if (profile != null || id == null) state.clear();
        profile = id;
        load();
    }

    private void load() {
        if (!state.fresh()) {
            state.clear();
            if (profile != null && settings.get(SAVED)) tracker.label(LABEL).ifPresent(state::restore);
        } else if (profile != null && settings.get(SAVED)) {
            tracker.label(LABEL).ifPresent(state::complete);
        }
        publish(true);
    }

    private void read(TabWidget widget) {
        if (widget.name().equalsIgnoreCase("SB Level")) seed(widget.header());
        if (widget.name().equalsIgnoreCase("Profile")) {
            for (String line : widget.lines()) seed(line);
        }
    }

    private void seed(String text) {
        var match = XpPatterns.TAB_PROGRESS.compiled().matcher(text);
        if (match.matches()) {
            state.onTab(Long.parseLong(match.group("level")), Long.parseLong(match.group("progress")));
        } else {
            // The widget can carry just the level. Its profile is settled by this point.
            values.get(SkyblockValues.SKYBLOCK_LEVEL).ifPresent(state::onLevel);
        }
        publish(true);
    }

    private void menu(Menu menu) {
        if (!settings.get(MENU)) return;
        switch (menu.type()) {
            case "skyblock_menu" -> menu.item("SkyBlock Leveling").ifPresent(item -> readLore(List.of(item)));
            // Here the level is on the ranking icon and the XP on the next level's (live recording 2026-12-14).
            case "skyblock_leveling" -> readLore(menu.items());
        }
    }

    private void readLore(List<MenuItem> items) {
        long number = -1, xp = -1;
        for (MenuItem item : items) {
            for (String line : item.lore()) {
                var name = number < 0 ? LevelBarPatterns.LEVEL.compiled().matcher(line) : null;
                if (name != null && name.matches()) number = Long.parseLong(name.group("level"));
                var bar = xp < 0 ? LevelBarPatterns.XP.compiled().matcher(line) : null;
                if (bar != null && bar.matches()) xp = Long.parseLong(bar.group("xp"));
                if (number >= 0 && xp >= 0) {
                    state.onMenu(number, xp);
                    publish(true);
                    return;
                }
            }
        }
    }

    private void publish(boolean save) {
        update(level, state.level());
        update(progress, state.progress());
        update(toNext, state.toNext());
        if (state.source().equals("none")) {
            fresh.clear();
            source.clear();
        } else {
            fresh.set(state.fresh());
            source.set(state.source());
        }
        if (save && profile != null && settings.get(SAVED) && state.fresh()) {
            String label = state.label();
            if (!label.isEmpty() && !label.equals(tracker.label(LABEL).orElse(""))) tracker.setLabel(LABEL, label);
        }
        display();
    }

    private static void update(ValuePublisher<Long> publisher, OptionalLong value) {
        if (value.isPresent()) publisher.set(value.getAsLong());
        else publisher.clear();
    }

    private void display() {
        var island = values.get(SkyblockValues.ISLAND);
        boolean here = !state.source().equals("none") && island.isPresent()
                && !(settings.get(HIDE_RIFT_DUNGEONS) && HIDDEN.contains(island.get()));
        // The Rift counts its time in the experience level, whatever the setting says.
        XpBar fill = here && settings.get(IN_XP_BAR) && !spending && !island.get().equals("rift")
                && state.level().orElse(0) > 0 && state.progress().isPresent()
                ? new XpBar((int) state.level().getAsLong(), state.progress().getAsLong() / 100f) : null;
        if (!Objects.equals(fill, filled)) {
            filled = fill;
            if (fill == null) bar.clear();
            else bar.set(fill);
        }
        if (!here || !settings.get(HUD)) {
            if (shown != null) panel.clear();
            shown = null;
            return;
        }
        var next = new Panel(state.level(), state.progress(), state.fresh(),
                settings.get(NEXT_UNLOCK) ? state.nextUnlock().orElse("") : "");
        if (!next.equals(shown)) panel.set(next);
        shown = next;
    }

    static Element content(ValueReader reader) {
        var current = reader.get(PANEL);
        if (current.isEmpty()) return Element.EMPTY;
        var p = current.get();
        String title = p.level().isPresent() ? "Level " + p.level().getAsLong() : "SkyBlock XP";
        Tone tone = p.fresh() ? Tone.SUCCESS : Tone.NEUTRAL;
        var rows = new ArrayList<Element>();
        Element fraction = Element.EMPTY;
        if (p.progress().isPresent()) {
            long xp = p.progress().getAsLong();
            fraction = Ui.value(xp + "/100 XP", tone);
            rows.add(Ui.meter(xp / 100f, tone));
            rows.add(Ui.row(p.level().isPresent() ? "To level " + (p.level().getAsLong() + 1) : "To next level", (100 - xp) + " XP"));
        }
        if (!p.unlock().isEmpty()) rows.add(Ui.line(p.unlock()));
        if (!p.fresh()) rows.add(Ui.hint("From last time, not read yet"));
        return Ui.card(Ui.header(title, fraction), rows);
    }
}
