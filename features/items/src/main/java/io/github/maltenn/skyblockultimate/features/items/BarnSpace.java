package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Map;
import java.util.Optional;

/** Room in the Rabbit Barn. A new rabbit that finds it full is crushed, so this counts down between visits. */
final class BarnSpace {
    private static final ValueKey<Long> TOTAL = ValueKey.of("everyday.rabbits_total", Long.class);
    private static final Id LOW = Id.of("items.barn_low");
    /** Source: live recording 2026-12-14_09-51-05, every barn level holds two more. */
    private static final int STEP = 2;

    /** @param cost of the next level, 0 when there is none */
    record Barn(int rabbits, int max, long cost) {
        int free() {
            return Math.max(0, max - rabbits);
        }
    }

    private enum Told { NOTHING, LOW, FULL }

    private final Settings settings;
    private final InstantSource clock;
    private final Tracker tracker;
    private final Alerts alerts;
    private final Triggers triggers;
    private final Values values;
    private final ValuePublisher<Long> free;
    private String profile;
    private Barn barn;
    private Told told = Told.NOTHING;
    private boolean open;

    BarnSpace(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        free = context.own(values.publish(ChocolateFactory.BARN_FREE));
        settings.get(ChocolateFactory.BARN);
        settings.get(ChocolateFactory.BARN_LOW);
        var chat = context.service(ChatPatterns.class);
        // With the factory open its own count is newer than the line.
        context.own(chat.on(context.featureId(), HoppityEggPatterns.NEW, ignored -> {
            if (barn != null && !open) count(Math.min(barn.max, barn.rabbits + 1));
        }));
        context.own(chat.on(context.featureId(), HoppityEggPatterns.CRUSHED, ignored -> {
            if (barn != null) count(barn.max);
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
    }

    private void identify(String id) {
        if (id == null) {
            if (profile != null) forget();
            profile = null;
            return;
        }
        if (id.equals(profile)) return;
        if (profile != null) forget();
        profile = id;
        if (barn == null) tracker.label("barn").ifPresent(this::load);
        else save();
        publish();
    }

    private void forget() {
        barn = null;
        told = Told.NOTHING;
        open = false;
        publish();
    }

    void closed() {
        open = false;
    }

    /** What the factory itself says. The player sees it there, so it is never an alert. */
    void read(Menu menu, FactoryRead.Reading reading) {
        for (var item : menu.items()) {
            for (String line : item.lore()) {
                var match = FactoryPatterns.BARN.compiled().matcher(line.strip());
                if (!match.matches()) continue;
                long cost = reading.upgrades().stream().filter(u -> u.name().equals("Rabbit Barn") && !u.maxed())
                        .mapToLong(FactoryRead.Upgrade::cost).findFirst().orElse(0);
                parse(match.group("rabbits"), match.group("max"), cost).ifPresent(next -> {
                    open = true;
                    barn = next;
                    told = matters() ? level() : Told.NOTHING;
                    save();
                    publish();
                });
                return;
            }
        }
    }

    private static Optional<Barn> parse(String rabbits, String max, long cost) {
        try {
            var barn = new Barn(Integer.parseInt(rabbits.replace(",", "")), Integer.parseInt(max.replace(",", "")), cost);
            return barn.rabbits < 0 || barn.max <= 0 || cost < 0 ? Optional.empty() : Optional.of(barn);
        } catch (NumberFormatException damaged) {
            return Optional.empty();
        }
    }

    private void count(int rabbits) {
        barn = new Barn(rabbits, barn.max, barn.cost);
        var level = matters() ? level() : Told.NOTHING;
        if (level.compareTo(told) > 0) {
            triggers.fire(LOW, Map.of("free", (long) barn.free(), "cost", barn.cost));
            if (settings.get(ChocolateFactory.BARN)) {
                alerts.line((level == Told.FULL ? "Rabbit Barn full" : "Rabbit Barn: " + barn.free() + " free")
                        + " · +" + STEP + " for " + Format.shortNumber(barn.cost) + " · /cf", 4);
            }
        }
        told = level;
        save();
        publish();
    }

    private Told level() {
        return barn.free() == 0 ? Told.FULL
                : barn.free() <= settings.get(ChocolateFactory.BARN_LOW) ? Told.LOW : Told.NOTHING;
    }

    /** Only while new rabbits come in, a bigger barn can be bought and the collection is not yet covered. */
    private boolean matters() {
        var now = clock.instant();
        return barn.cost > 0 && hunt(now) && values.get(TOTAL).filter(total -> total > 0 && barn.max >= total).isEmpty();
    }

    private static boolean hunt(Instant now) {
        return SkyblockEvent.HOPPITYS_HUNT.current(now).isActive(now);
    }

    /** A row for the factory's own panel, null while there is room. */
    Element row() {
        if (barn == null || !settings.get(ChocolateFactory.BARN) || !matters()) return null;
        var level = level();
        if (level == Told.NOTHING) return null;
        return Ui.row("Barn " + (level == Told.FULL ? "full" : barn.free() + " free"),
                "+" + STEP + " for " + Format.shortNumber(barn.cost), level == Told.FULL ? Tone.DANGER : Tone.WARNING);
    }

    private void publish() {
        if (barn == null) free.clear();
        else free.set((long) barn.free());
    }

    private void save() {
        if (profile != null) tracker.setLabel("barn", barn.rabbits + "/" + barn.max + "/" + barn.cost + "/" + told);
    }

    private void load(String label) {
        String[] f = label.split("/");
        if (f.length != 4) return;
        try {
            var saved = Told.valueOf(f[3]);
            parse(f[0], f[1], Long.parseLong(f[2])).ifPresent(next -> {
                barn = next;
                told = saved;
            });
        } catch (IllegalArgumentException damaged) {
            // The next look into the factory reads it again.
        }
    }
}
