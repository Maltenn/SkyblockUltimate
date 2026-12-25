package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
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

/**
 * The account and the profile upgrade that run in the Community Shop. Only one of each can run, and a finished one blocks
 * the next until it is claimed, so its end is told once and again while it waits.
 */
@RegisterFeature(id = "items.shop_upgrades")
public final class ShopUpgrades implements Feature {
    public static final String ID = "items.shop_upgrades";
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".alert", true);
    public static final Setting<Long> REPEAT_HOURS = Setting.wholeNumber(ID + ".repeat_hours", 12, 0, 168);

    /** Names of claimed account upgrades: the claim may happen on another profile than the one that waits for it. */
    static final Setting<String> CLAIMED = Setting.text(ID + ".claimed", "");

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
    private ValuePublisher<Long> next, ready;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("shop_upgrades"));
        state = context.service(SkyblockState.class);
        Values values = context.service(Values.class);
        card = context.own(values.publish(CARD));
        next = context.own(values.publish(ValueKey.of(ID + "_next_seconds", Long.class)));
        ready = context.own(values.publish(ValueKey.of(ID + "_ready", Long.class)));
        offers.clear();

        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), ShopUpgradePatterns.STARTED, m -> started(m.group("name").strip())));
        context.own(chat.on(context.featureId(), ShopUpgradePatterns.CLAIMED, m -> claimed(m.group("name").strip())));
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
        for (String kind : KINDS) {
            tracker.label(kind).map(Upgrade::decode).ifPresent(upgrade -> running.put(kind, upgrade));
        }
        Upgrade account = running.get("account");
        if (account != null && claimedNames().contains(account.name)) put("account", null);
        update();
    }

    private void put(String kind, Upgrade upgrade) {
        if (upgrade == null) {
            running.remove(kind);
            tracker.removeLabel(kind);
        } else if (!upgrade.equals(running.put(kind, upgrade))) {
            tracker.setLabel(kind, upgrade.encode());
        }
    }

    private static String kind(Offer offer) {
        return offer.account() ? "account" : "profile";
    }

    private void started(String name) {
        Offer offer = offers.get(name);
        if (offer == null || offer.seconds() <= 0) return; // the shop tells the next time it is open
        known(offer, false);
        put(kind(offer), new Upgrade(name, now() + offer.seconds(), false, 0));
        update();
    }

    /** Remembers an account upgrade as claimed, or forgets that: the shop shows it unclaimed (Alpha, another account). */
    private void known(Offer offer, boolean claimed) {
        if (!offer.account()) return;
        List<String> names = new ArrayList<>(claimedNames());
        if (claimed ? !names.contains(offer.name()) && names.add(offer.name()) : names.remove(offer.name())) {
            settings.set(CLAIMED, String.join("\t", names));
        }
    }

    private List<String> claimedNames() {
        String saved = settings.get(CLAIMED);
        return saved.isEmpty() ? List.of() : List.of(saved.split("\t"));
    }

    private void claimed(String name) {
        Offer offer = offers.get(name);
        if (offer != null) known(offer, true);
        for (String kind : KINDS) {
            Upgrade upgrade = running.get(kind);
            if (upgrade != null && upgrade.name.equals(name)) put(kind, null);
        }
        update();
    }

    private void menu(Menu menu) {
        if (!menu.type().equals("community_shop")) return;
        Map<String, Offer> active = new HashMap<>();
        List<String> shown = new ArrayList<>();
        for (MenuItem item : menu.items()) {
            if (item.slot() >= menu.slots()) continue;
            ShopUpgradePatterns.read(item).ifPresent(offer -> {
                offers.put(offer.name(), offer);
                shown.add(kind(offer));
                if (offer.status() != Status.IDLE) active.put(kind(offer), offer);
            });
        }
        for (String kind : KINDS) {
            Offer offer = active.get(kind);
            if (offer != null) {
                known(offer, false);
                put(kind, seen(running.get(kind), offer));
            }
            else if (shown.contains(kind)) put(kind, null); // claimed by a co-op member, or on another computer
        }
        update();
    }

    private Upgrade seen(Upgrade known, Offer offer) {
        long now = now();
        boolean same = known != null && known.name.equals(offer.name());
        // The player looks at it right now, so the reminder waits for its next turn.
        if (offer.status() == Status.DONE) return new Upgrade(offer.name(), same ? Math.min(known.end, now) : now, false, now);
        if (offer.seconds() <= 0) return same ? known : null;
        long latest = now + offer.seconds();
        // The time in the lore may be the whole or what is left: the earlier end is right for both.
        return same && known.end > now && known.end <= latest ? known : new Upgrade(offer.name(), latest, true, 0);
    }

    private void update() {
        long now = now();
        long nearest = Long.MAX_VALUE, done = 0;
        List<Line> lines = new ArrayList<>();
        boolean shop = state.menu().filter(menu -> menu.type().equals("community_shop")).isPresent();
        for (String kind : KINDS) {
            Upgrade upgrade = running.get(kind);
            if (upgrade == null) continue;
            long left = upgrade.end - now;
            if (left > 0) {
                nearest = Math.min(nearest, left);
                lines.add(new Line(upgrade.name, (upgrade.rough ? "< " : "")
                        + SkyblockCalendar.countdown(Duration.ofSeconds(left)), false));
                continue;
            }
            done++;
            lines.add(new Line(upgrade.name, "Ready", true));
            long repeat = settings.get(REPEAT_HOURS) * 3_600;
            if (shop || upgrade.told != 0 && (repeat == 0 || now - upgrade.told < repeat)) continue;
            put(kind, new Upgrade(upgrade.name, upgrade.end, upgrade.rough, now));
            if (upgrade.told == 0) {
                triggers.fire(Id.of(ID + "_done"), Map.of("name", upgrade.name, "kind", kind));
            }
            if (settings.get(ALERT)) {
                alerts.notice("minecraft:emerald", upgrade.name + " is done, claim it from Elizabeth", 4);
            }
        }
        card.set(new Card(List.copyOf(lines)));
        ready.set(done);
        if (nearest == Long.MAX_VALUE) next.clear();
        else next.set(nearest);
    }
}
