package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AbiphonePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.UpgradeShop.Kind;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Remembers the running Account and Profile Upgrade of the Community Shop and says once when one can be claimed. It
 * says so again on a later start of the game, three times at most. The time left stands beside the shop.
 */
@RegisterFeature(id = "everyday.upgrades")
public final class CommunityUpgrades implements Feature {
    private static final String ID = "everyday.upgrades";
    public static final Setting<Boolean> REMIND = Setting.toggle(ID + ".remind", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    /** Account Upgrades count for every profile, so they are not kept with one: account id, then the upgrade. */
    static final Setting<String> ACCOUNTS = Setting.text(ID + ".accounts", "");
    private static final ValueKey<String> ACCOUNT = ValueKey.of("upgrades.account", String.class);
    private static final ValueKey<String> PROFILE = ValueKey.of("upgrades.profile", String.class);
    private static final ValueKey<Long> ACCOUNT_SECONDS = ValueKey.of("upgrades.account_seconds", Long.class);
    private static final ValueKey<Long> PROFILE_SECONDS = ValueKey.of("upgrades.profile_seconds", Long.class);
    private static final int MOST_ACCOUNTS = 8;

    /** Elizabeth calls when an upgrade is done: leave her this long before saying the same. */
    private static final Duration CALL = Duration.ofSeconds(60);
    /** The player cannot leave for the shop there without losing something. */
    private static final Set<String> BUSY = Set.of("dungeon", "kuudras_hollow", "the_rift", "glacite_mineshafts");
    private static final Told TOLD = new Told(Duration.ofHours(24));

    public static void registerPatterns(BiConsumer<String, TextPattern> observed) {
        for (var pattern : List.of(UpgradePatterns.TYPE, UpgradePatterns.DURATION, UpgradePatterns.READY,
                UpgradePatterns.STARTABLE, UpgradePatterns.STARTED, UpgradePatterns.CLAIMED)) {
            observed.accept(UpgradePatterns.SOURCE, pattern);
        }
        observed.accept(UpgradePatterns.SOURCE + ", Skyblocker CommunityShopAdder.java", UpgradePatterns.RUNNING);
    }

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private Told.News news;
    private final Set<String> told = new HashSet<>();
    private final Map<Kind, ValuePublisher<String>> names = new EnumMap<>(Kind.class);
    private final Map<Kind, ValuePublisher<Long>> seconds = new EnumMap<>(Kind.class);
    private final Map<Kind, UpgradeBook> running = new EnumMap<>(Kind.class);
    private UpgradeShop shop;
    private boolean open;
    private Instant called = Instant.MIN;

    @Override public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        clock = context.service(InstantSource.class);
        news = TOLD.open(context);
        names.put(Kind.ACCOUNT, context.own(values.publish(ACCOUNT)));
        names.put(Kind.PROFILE, context.own(values.publish(PROFILE)));
        seconds.put(Kind.ACCOUNT, context.own(values.publish(ACCOUNT_SECONDS)));
        seconds.put(Kind.PROFILE, context.own(values.publish(PROFILE_SECONDS)));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), UpgradePatterns.STARTED, m -> started(m.group("upgrade"))));
        context.own(chat.on(context.featureId(), UpgradePatterns.CLAIMED, m -> claimed(m.group("upgrade"))));
        context.own(chat.on(context.featureId(), AbiphonePatterns.OTHER, m -> {
            if (m.group("caller").equals("Elizabeth")) called = clock.instant();
        }));
        context.on(MenuChanged.class, event -> menu(event.menu()));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(settings.onChange(ACCOUNTS, ignored -> load()));
        context.scheduler().every(20, this::check);
        load();
        menu(context.service(SkyblockState.class).menu());
    }

    private void load() {
        running.clear();
        if (profile()) tracker.label("profile").flatMap(UpgradeBook::load).ifPresent(u -> running.put(Kind.PROFILE, u));
        for (String line : settings.get(ACCOUNTS).split("\n")) {
            String[] parts = line.split(" ", 2);
            if (parts.length == 2 && parts[0].equals(account())) {
                UpgradeBook.load(parts[1]).ifPresent(u -> running.put(Kind.ACCOUNT, u));
            }
        }
        publish(clock.instant());
    }

    private boolean profile() {
        return values.get(SkyblockValues.PROFILE_ID).isPresent();
    }

    /** The Alpha network has its own upgrades. */
    private String account() {
        return (values.get(SkyblockValues.ALPHA).orElse(false) ? "alpha-" : "")
                + context.service(Party.class).localId().orElse("me");
    }

    private void put(Kind kind, UpgradeBook upgrade) {
        var before = upgrade == null ? running.remove(kind) : running.put(kind, upgrade);
        if (Objects.equals(before, upgrade)) return;
        if (kind == Kind.PROFILE) {
            if (!profile()) return;
            if (upgrade == null) tracker.removeLabel("profile");
            else tracker.setLabel("profile", upgrade.save());
            return;
        }
        String account = account();
        var lines = new ArrayList<String>();
        if (upgrade != null) lines.add(account + " " + upgrade.save());
        settings.get(ACCOUNTS).lines().filter(line -> !line.isBlank() && !line.startsWith(account + " "))
                .limit(MOST_ACCOUNTS - 1).forEach(lines::add);
        settings.set(ACCOUNTS, String.join("\n", lines));
    }

    private void menu(Optional<Menu> menu) {
        var read = menu.flatMap(UpgradeShop::read);
        open = read.isPresent();
        if (!open) return; // The last shop stays: the line about a start can follow its closing.
        shop = read.get();
        Instant now = clock.instant();
        var active = shop.active();
        for (Kind kind : Kind.values()) {
            var offer = active.get(kind);
            if (offer != null) {
                put(kind, UpgradeBook.seen(offer, Optional.ofNullable(running.get(kind)), now).orElse(null));
            } else if (shop.lists(kind)) {
                put(kind, null);
            }
        }
        publish(now);
    }

    private void started(String name) {
        if (shop == null) return;
        // The next look at the shop finds one whose length was not read.
        shop.named(name).filter(offer -> !offer.duration().isZero())
                .ifPresent(offer -> put(offer.kind(), UpgradeBook.started(offer, clock.instant())));
        publish(clock.instant());
    }

    private void claimed(String name) {
        for (Kind kind : Kind.values()) {
            var upgrade = running.get(kind);
            if (upgrade != null && upgrade.name().equalsIgnoreCase(name.strip())) put(kind, null);
        }
        publish(clock.instant());
    }

    private void check() {
        Instant now = clock.instant();
        publish(now);
        if (!settings.get(REMIND) || !profile()
                || BUSY.contains(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))) return;
        List<String> ready = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            var upgrade = running.get(kind);
            if (upgrade == null || upgrade.tells() >= UpgradeBook.MOST_TELLS || upgrade.due().plus(CALL).isAfter(now)) {
                continue;
            }
            String what = account() + (kind == Kind.PROFILE ? values.get(SkyblockValues.PROFILE_ID).orElse("") : "")
                    + " " + upgrade.due().getEpochSecond() + " " + upgrade.name();
            // Once per start of the game.
            if (!told.add(what) || news.again(what)) continue;
            put(kind, upgrade.told());
            // The player looks at it, or Elizabeth just called about it.
            if (open || called.isAfter(upgrade.due().minus(CALL))) continue;
            ready.add(upgrade.name());
            context.service(Triggers.class).fire(Id.of("upgrades.ready"),
                    Map.of("upgrade", upgrade.name(), "kind", kind.title));
        }
        if (ready.isEmpty()) return;
        var alerts = context.service(Alerts.class);
        alerts.line(String.join(" and ", ready) + " ready to claim · Community Shop", 6);
        alerts.sound(Alerts.Sound.BELL);
    }

    private void publish(Instant now) {
        for (Kind kind : Kind.values()) {
            var upgrade = running.get(kind);
            if (upgrade == null) {
                names.get(kind).clear();
                seconds.get(kind).clear();
            } else {
                names.get(kind).set(upgrade.name());
                seconds.get(kind).set(Math.max(0, upgrade.left(now).toSeconds()));
            }
        }
    }

    private Element panel(MenuContents contents) {
        var read = contents.menu().flatMap(UpgradeShop::read);
        if (read.isEmpty() || !settings.get(PANEL)) return Element.EMPTY;
        Instant now = clock.instant();
        List<Element> rows = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            var upgrade = running.get(kind);
            if (upgrade != null) {
                boolean ready = upgrade.ready(now);
                rows.add(Ui.row(kind.title, ready ? "Ready" : "in " + ReminderWords.length(upgrade.left(now)),
                        ready ? Tone.SUCCESS : Tone.NEUTRAL));
            } else if (read.get().startable(kind)) {
                rows.add(Ui.row(kind.title, "Free", Tone.ACCENT));
            }
        }
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Upgrades"), rows);
    }
}
