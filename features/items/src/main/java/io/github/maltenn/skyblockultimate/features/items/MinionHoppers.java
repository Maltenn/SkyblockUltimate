package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MinionChatPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MinionChatPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.BooleanSupplier;

/** Coins waiting in minion hoppers, and what each hopper earns in a day. */
final class MinionHoppers {
    private static final Id EMPTIED = Id.of("items.minion_hopper_emptied");
    private static final int SLOT = 28;
    private static final long CLICK = 5_000;
    private static final long AFTER_CLOSE = 2_000;
    private static final int OTHERS = 3;

    private final Settings settings;
    private final InstantSource clock;
    private final Tracker tracker;
    private final Triggers triggers;
    private final MenuPanels panels;
    private final ValuePublisher<Long> held;
    private final ValuePublisher<Double> perDay;
    private final Runnable changed;
    private HopperBook book = new HopperBook();
    private boolean identified;
    private EntityUsed click;
    /** The place of the minion whose menu is open or closed a moment ago, null when unknown. */
    private String place;
    private boolean open;
    private long closedAt;
    private Menu shown;
    private OptionalLong inside = OptionalLong.empty();

    MinionHoppers(FeatureContext context, BooleanSupplier home, Runnable changed) {
        this.changed = changed;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        panels = context.service(MenuPanels.class);
        var values = context.service(Values.class);
        held = context.own(values.publish(MinionHelper.HOPPER_COINS));
        perDay = context.own(values.publish(MinionHelper.HOPPER_PER_DAY));
        settings.get(MinionHelper.HOPPER);
        context.own(settings.onChange(MinionHelper.HOPPER, ignored -> panels.refresh()));
        profile(values.get(SkyblockValues.PROFILE_ID).isPresent());
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> profile(id.isPresent())));
        context.on(ProfileChanged.class, e -> {
            if (e.previous().isPresent()) profile(false);
        });
        context.on(BlockUsed.class, ignored -> click = null);
        context.on(EntityUsed.class, use -> click = use);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> leave()));
        context.on(MenuChanged.class, e -> menu(e.menu().orElse(null), e.previous().isPresent(),
                home.getAsBoolean() && !values.get(SkyblockValues.GUEST).orElse(false)));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), MinionPatterns.HOPPER_EMPTIED,
                m -> MinionPatterns.coins(m.group("coins")).ifPresent(this::emptied)));
        context.own(chat.on(context.featureId(), MinionChatPatterns.PICKED_UP, ignored -> {
            if (recent() && book.remove(place)) save();
        }));
        context.own(panels.add(context.featureId(), contents -> inside.isPresent() && settings.get(MinionHelper.HOPPER)
                && contents.menu().filter(m -> m.equals(shown)).isPresent() ? card() : Element.EMPTY));
    }

    long coins() {
        return book.coins();
    }

    private void profile(boolean known) {
        var early = identified ? new HopperBook() : book;
        identified = known;
        book = new HopperBook();
        if (known) {
            book = HopperBook.decode(tracker.label("hoppers").orElse(""));
            if (!early.all().isEmpty()) {
                book.merge(early);
                tracker.setLabel("hoppers", book.encode());
            }
        }
        publish();
    }

    private void leave() {
        click = null;
        place = null;
        shown = null;
        inside = OptionalLong.empty();
        open = false;
    }

    private void menu(Menu menu, boolean follows, boolean own) {
        long now = clock.millis();
        inside = OptionalLong.empty();
        shown = null;
        if (menu == null || !own || !menu.type().equals("minion")) {
            if (open) closedAt = now;
            open = false;
            return;
        }
        if (click != null) {
            place = now - click.atMillis() <= CLICK ? HopperBook.key(click.position()) : null;
            click = null;
        } else if (!open && !follows) {
            place = null;
        }
        open = true;
        var coins = held(menu);
        if (coins.isEmpty()) {
            // Something else lies in the slot now. A hopper whose coins we cannot read stays as last seen.
            if (place != null && menu.item(SLOT).filter(item -> !item.itemId().endsWith("hopper")).isPresent()
                    && book.remove(place)) save();
            return;
        }
        inside = coins;
        shown = menu;
        var reading = MinionMenuReading.read(menu);
        if (place != null && reading.isPresent()) {
            book.read(place, reading.get().name(), reading.get().tier(), coins.getAsLong(), now);
            save();
        }
    }

    /** Coins in the open minion's hopper, empty without one. */
    static OptionalLong held(Menu menu) {
        for (var item : menu.items()) {
            for (String line : item.lore()) {
                var match = MinionPatterns.HELD_COINS.compiled().matcher(line);
                if (match.matches()) return MinionPatterns.coins(match.group("coins"));
            }
        }
        return OptionalLong.empty();
    }

    private boolean recent() {
        return place != null && (open || clock.millis() - closedAt <= AFTER_CLOSE);
    }

    private void emptied(long coins) {
        if (!recent()) return;
        book.emptied(place, coins, clock.millis()).ifPresent(hopper -> {
            if (inside.isPresent()) inside = OptionalLong.of(0);
            save();
            triggers.fire(EMPTIED, Map.of("minion", hopper.minion(), "tier", (long) hopper.tier(), "coins", coins,
                    "per_day", hopper.perDay()));
        });
    }

    private void save() {
        if (identified) tracker.setLabel("hoppers", book.encode());
        publish();
        panels.refresh();
    }

    private void publish() {
        if (book.all().isEmpty()) {
            held.clear();
            perDay.clear();
        } else {
            held.set(book.coins());
            if (book.perDay() > 0) perDay.set(book.perDay());
            else perDay.clear();
        }
        changed.run();
    }

    private Element card() {
        var rows = new ArrayList<Element>();
        var own = place == null ? null : book.get(place).orElse(null);
        if (own != null && own.perDay() > 0) rows.add(Ui.row("Per day", "~" + Format.coins(own.perDay())));
        int count = book.all().size();
        if (count > (own == null ? 0 : 1)) {
            rows.add(Ui.row("All " + count, Format.coins(book.coins()) + "+"));
            if (book.perDay() > 0) rows.add(Ui.row("All, per day", "~" + Format.coins(book.perDay())));
            long now = clock.millis();
            book.all().stream().filter(h -> h != own && h.coins() > 0)
                    .sorted(Comparator.comparingLong(HopperBook.Hopper::coins).reversed()).limit(OTHERS)
                    .forEach(h -> rows.add(Ui.columns(h.label(), Ui.value(Format.coins(h.coins())), Ui.value(age(now - h.at())))));
        }
        return Ui.card(Ui.header("Hopper", Ui.value(Format.coins(inside.orElse(0)))), rows);
    }

    private static String age(long millis) {
        long minutes = Math.max(0, millis / 60_000);
        return minutes < 1 ? "now" : minutes < 60 ? minutes + "m ago" : minutes < 1440 ? minutes / 60 + "h ago"
                : minutes / 1440 + "d ago";
    }
}
