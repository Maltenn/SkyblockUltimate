package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.SessionCard;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AbiphonePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.ShopUpgradePatterns.Offer;
import io.github.maltenn.skyblockultimate.features.items.ShopUpgradePatterns.Status;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The account and the profile upgrade that run in the Community Shop. Only one of each can run, and a finished one blocks
 * the next until it is claimed, so its end is told once and again while it waits. An account upgrade counts for every
 * profile of the account, so it is kept beside the profiles. The time left also stands beside the open shop.
 */
@RegisterFeature(id = "items.shop_upgrades")
public final class ShopUpgrades implements Feature {
    public static final String ID = "items.shop_upgrades";
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".alert", true);
    public static final Setting<Long> REPEAT_HOURS = Setting.wholeNumber(ID + ".repeat_hours", 12, 0, 168);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    /** The account upgrade of each account: account id, then the upgrade. */
    static final Setting<String> ACCOUNTS = Setting.text(ID + ".accounts", "");
    private static final int MOST_ACCOUNTS = 8;

    /** Elizabeth calls when an upgrade is done: leave her this many seconds before saying the same. */
    static final long CALL = 60;

    private static final ValueKey<Card> CARD = ValueKey.of(ID + "_card", Card.class);

    /** {@code rough}: first seen while it ran, so {@code end} is only the latest it can be. */
    record Upgrade(String name, long end, boolean rough, long told) {
        String encode() {
            return end + "\t" + rough + "\t" + told + "\t" + name;
        }

        static Upgrade decode(String saved) {
            String[] fields = saved.split("\t", 4);
            if (fields.length != 4 || fields[3].isBlank()) return null;
            try {
                return new Upgrade(fields[3], Long.parseLong(fields[0]), Boolean.parseBoolean(fields[1]),
                        Long.parseLong(fields[2]));
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    record Line(String name, String time, boolean ready) {}

    record Card(List<Line> lines) {
        Element draw() {
            return lines.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Shop upgrades"), lines.stream()
                    .map(l -> Ui.row(l.name, l.ready ? l.time : l.time + " left", l.ready ? Tone.SUCCESS : Tone.NEUTRAL)).toList());
        }
    }

    private static final List<String> KINDS = List.of("profile", "account");

    private final Map<String, Upgrade> running = new HashMap<>();
    /** What the shop offered when it was last open: chat names the upgrade, the shop its kind and time. */
    private final Map<String, Offer> offers = new HashMap<>();
    private InstantSource clock;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private SkyblockState state;
    private ValuePublisher<Card> card;
    private ValuePublisher<Long> next, ready, free;
    private FeatureContext context;
    private SessionCard session;
    private final Map<String, ValuePublisher<String>> names = new HashMap<>();
    private final Map<String, ValuePublisher<Long>> seconds = new HashMap<>();
    private Values values;
    private Party party;
    private MenuPanels panels;
    /** When Elizabeth called last. */
    private long called;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("shop_upgrades"));
        state = context.service(SkyblockState.class);
        values = context.service(Values.class);
        party = context.service(Party.class);
        panels = context.service(MenuPanels.class);
        called = Long.MIN_VALUE;
        card = context.own(values.publish(CARD));
        next = context.own(values.publish(ValueKey.of(ID + "_next_seconds", Long.class)));
        ready = context.own(values.publish(ValueKey.of(ID + "_ready", Long.class)));
        free = context.own(values.publish(ValueKey.of("items.shop_upgrades_free", Long.class)));
        this.context = context;
        session = SessionCard.of(context);
        // Ids written out in full: the build finds the names of values for the widget editor this way.
        names.put("account", context.own(values.publish(ValueKey.of("upgrades.account", String.class))));
        names.put("profile", context.own(values.publish(ValueKey.of("upgrades.profile", String.class))));
        seconds.put("account", context.own(values.publish(ValueKey.of("upgrades.account_seconds", Long.class))));
        seconds.put("profile", context.own(values.publish(ValueKey.of("upgrades.profile_seconds", Long.class))));
        offers.clear();

        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), ShopUpgradePatterns.STARTED, m -> started(m.group("name").strip())));
        context.own(chat.on(context.featureId(), ShopUpgradePatterns.CLAIMED, m -> claimed(m.group("name").strip())));
        context.own(chat.on(context.featureId(), AbiphonePatterns.OTHER, m -> {
            if (m.group("caller").equals("Elizabeth")) called = now();
        }));
        context.own(panels.add(context.featureId(), this::panel));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored -> restore())));
        restore();
        state.menu().ifPresent(this::menu);
        context.on(MenuChanged.class, change -> change.menu().ifPresent(this::menu));
        context.scheduler().every(20, this::update);

        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Shop upgrades")
                .placement(Placement.below(Id.of("items.cookie_bits"), 4))
                .content(r -> r.get(CARD).map(Card::draw).orElse(Element.EMPTY))
                .hiddenByDefault()
                .preview(CARD, new Card(List.of(new Line("Minion Slots V", "2d 4h", false),
                        new Line("Coins Allowance II", "Ready", true))))
                .build()));
    }

    private long now() {
        return clock.instant().getEpochSecond();
    }

    private void restore() {
        running.clear();
        tracker.label("profile").map(Upgrade::decode).ifPresent(upgrade -> running.put("profile", upgrade));
        String prefix = account() + "\t";
        settings.get(ACCOUNTS).lines().filter(line -> line.startsWith(prefix)).findFirst()
                .map(line -> Upgrade.decode(line.substring(prefix.length())))
                .ifPresent(upgrade -> running.put("account", upgrade));
        // Kept with each profile before. A finished one may be claimed long ago on another profile.
        tracker.label("account").map(Upgrade::decode).filter(old -> old.end > now() && !running.containsKey("account"))
                .ifPresent(old -> put("account", old));
        tracker.removeLabel("account");
        update();
    }

    /** The Alpha network has its own upgrades. */
    private String account() {
        return (values.get(SkyblockValues.ALPHA).orElse(false) ? "alpha-" : "") + party.localId().orElse("me");
    }

    private void put(String kind, Upgrade upgrade) {
        var before = upgrade == null ? running.remove(kind) : running.put(kind, upgrade);
        if (Objects.equals(before, upgrade)) return;
        if (kind.equals("profile")) {
            if (upgrade == null) tracker.removeLabel(kind);
            else tracker.setLabel(kind, upgrade.encode());
            return;
        }
        String prefix = account() + "\t";
        List<String> lines = new ArrayList<>();
        if (upgrade != null) lines.add(prefix + upgrade.encode());
        settings.get(ACCOUNTS).lines().filter(line -> !line.isBlank() && !line.startsWith(prefix))
                .limit(MOST_ACCOUNTS - 1).forEach(lines::add);
        settings.set(ACCOUNTS, String.join("\n", lines));
    }

    /** The kinds the shop last had something to start for. */
    private List<String> open() {
        String saved = tracker.label("free").orElse("");
        return KINDS.stream().filter(List.of(saved.split(","))::contains).toList();
    }

    private void open(List<String> kinds) {
        if (kinds.isEmpty()) tracker.removeLabel("free");
        else tracker.setLabel("free", String.join(",", kinds));
    }

    private static String kind(Offer offer) {
        return offer.account() ? "account" : "profile";
    }

    private void started(String name) {
        Offer offer = offers.get(name);
        if (offer == null) open(List.of()); // one of the two runs now
        if (offer == null || offer.seconds() <= 0) return; // the shop tells the next time it is open
        put(kind(offer), new Upgrade(name, now() + offer.seconds(), false, 0));
        // Free again only once the shop offers another one.
        open(open().stream().filter(kind -> !kind.equals(kind(offer))).toList());
        update();
    }

    private void claimed(String name) {
        alerts.settled("done/" + name);
        for (String kind : KINDS) {
            Upgrade upgrade = running.get(kind);
            if (upgrade != null && upgrade.name.equals(name)) put(kind, null);
        }
        update();
    }

    private void menu(Menu menu) {
        if (!menu.type().equals("community_shop")) return;
        alerts.settled("done");
        Map<String, Offer> active = new HashMap<>();
        List<String> startable = new ArrayList<>();
        List<String> shown = new ArrayList<>();
        for (MenuItem item : menu.items()) {
            if (item.slot() >= menu.slots()) continue;
            ShopUpgradePatterns.read(item).ifPresent(offer -> {
                offers.put(offer.name(), offer);
                shown.add(kind(offer));
                if (offer.status() == Status.STARTABLE) startable.add(kind(offer));
                if (offer.active()) active.put(kind(offer), offer);
            });
        }
        for (String kind : KINDS) {
            Offer offer = active.get(kind);
            if (offer != null) put(kind, seen(running.get(kind), offer));
            else if (shown.contains(kind)) put(kind, null); // claimed by a co-op member, or on another computer
        }
        if (!shown.isEmpty()) {
            open(KINDS.stream().filter(kind -> !active.containsKey(kind) && startable.contains(kind)).toList());
        }
        update();
        panels.refresh();
    }

    private Upgrade seen(Upgrade known, Offer offer) {
        long now = now();
        boolean same = known != null && known.name.equals(offer.name());
        // The player looks at it right now, so the reminder waits for its next turn.
        if (offer.status() == Status.DONE) return new Upgrade(offer.name(), same ? Math.min(known.end, now) : now, false, now);
        if (offer.seconds() <= 0) return same && known.end > now ? known : null; // its end cannot be told
        long latest = now + offer.seconds();
        // The time in the lore may be the whole or what is left: the earlier end is right for both.
        return same && known.end > now && known.end <= latest ? known : new Upgrade(offer.name(), latest, true, 0);
    }

    private void update() {
        long now = now();
        long nearest = Long.MAX_VALUE, done = 0;
        List<Line> lines = new ArrayList<>();
        // In the Rift or a mineshaft the news waits here. In a fight it is kept for the card after it.
        boolean busy = InFight.leavingCosts(values) && !InFight.now(values);
        boolean shop = state.menu().filter(menu -> menu.type().equals("community_shop")).isPresent();
        for (String kind : KINDS) {
            Upgrade upgrade = running.get(kind);
            if (upgrade == null) {
                names.get(kind).clear();
                seconds.get(kind).clear();
                continue;
            }
            long left = upgrade.end - now;
            names.get(kind).set(upgrade.name);
            seconds.get(kind).set(Math.max(0, left));
            if (left > 0) {
                nearest = Math.min(nearest, left);
                lines.add(new Line(upgrade.name, (upgrade.rough ? "< " : "")
                        + SkyblockCalendar.countdown(Duration.ofSeconds(left)), false));
                continue;
            }
            done++;
            lines.add(new Line(upgrade.name, "Ready", true));
            long repeat = settings.get(REPEAT_HOURS) * 3_600;
            if (shop || busy || now - upgrade.end < CALL
                    || upgrade.told != 0 && (repeat == 0 || now - upgrade.told < repeat)) continue;
            put(kind, new Upgrade(upgrade.name, upgrade.end, upgrade.rough, now));
            if (upgrade.told == 0) {
                triggers.fire(Id.of(ID + "_done"), Map.of("name", upgrade.name, "kind", kind));
            }
            // Elizabeth said it herself.
            if (upgrade.told == 0 && called >= upgrade.end - CALL) continue;
            if (settings.get(ALERT)) {
                session.unlessCarried(context.scheduler(), SessionCard.SHOP_UPGRADES, () -> {
                    if (!alerts.hold("done/" + upgrade.name, upgrade.name + " is done at Elizabeth", false)) {
                        alerts.notice("minecraft:emerald", upgrade.name + " is done, claim it from Elizabeth", 4);
                    }
                });
            }
        }
        card.set(new Card(List.copyOf(lines)));
        ready.set(done);
        // The shop offered one to start, and none has run since.
        free.set(open().stream().filter(kind -> !running.containsKey(kind)).count());
        if (nearest == Long.MAX_VALUE) next.clear();
        else next.set(nearest);
    }

    /** Beside the shop: what runs, what can be claimed, and which of the two is free. */
    private Element panel(MenuContents contents) {
        var menu = contents.menu().filter(m -> m.type().equals("community_shop"));
        if (menu.isEmpty() || !settings.get(PANEL)) return Element.EMPTY;
        List<Offer> shown = menu.get().items().stream().filter(item -> item.slot() < menu.get().slots())
                .flatMap(item -> ShopUpgradePatterns.read(item).stream()).toList();
        if (shown.isEmpty()) return Element.EMPTY; // another page of the shop
        List<Element> rows = new ArrayList<>();
        for (String kind : KINDS) {
            String title = kind.equals("account") ? "Account" : "Profile";
            Upgrade upgrade = running.get(kind);
            if (upgrade != null) {
                long left = upgrade.end - now();
                rows.add(left <= 0 ? Ui.row(title, "Ready", Tone.SUCCESS) : Ui.row(title, (upgrade.rough ? "< " : "")
                        + SkyblockCalendar.countdown(Duration.ofSeconds(left)) + " left"));
            } else if (shown.stream().anyMatch(o -> kind(o).equals(kind) && o.status() == Status.STARTABLE)) {
                rows.add(Ui.row(title, "Free", Tone.ACCENT));
            }
        }
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Upgrades"), rows);
    }
}
