package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;

/**
 * Forge timers (roadmap area 7, feature 3) from the tab list's {@code Forges} widget, on every
 * island: each slot's item and time left, counted down here between readings, and an alert once
 * when it is ready. The slots are saved, so the timers keep running after you leave the mines or
 * restart the game, which is when they matter.
 *
 * <p>Publishes {@code mining.forge} (one line per slot, {@code Refined Diamond: 2h 5m} or
 * {@code Refined Mithril: Ready}), {@code mining.forge_ready} (slots ready) and
 * {@code mining.forge_next} (seconds until the next one); fires {@code mining.forge_ready}
 * (field {@code item}). See MiningPatterns for tab syntax.
 */
@RegisterFeature(id = "mining.forge")
public final class Forge implements Feature {
    public static final ValueKey<String> SLOTS = ValueKey.of("mining.forge", String.class);
    public static final ValueKey<Long> READY = ValueKey.of("mining.forge_ready", Long.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("mining.forge_next", Long.class);
    public static final Setting<Boolean> READY_ALERT = Setting.toggle("mining.forge.ready_alert", true);
    /** Saved slots, {@code slot|item|ready epoch second|alerted} joined by {@code ;}. Not shown in settings. */
    static final Setting<String> SAVED = Setting.text("mining.forge.saved", "");

    /** One busy slot. */
    record Slot(String item, long readyAt, boolean alerted) {
    }

    /** After a warp the tab list can be read before the profile, whose saved slots say what was announced. */
    private static final long PROFILE_WAIT = 15;
    /** Whether this game has seen a profile, so that another one can be expected after a warp. */
    private static final AcrossWarps<AtomicBoolean> IDENTIFIED = new AcrossWarps<>(AtomicBoolean::new);

    private final Map<Integer, Slot> slots = new TreeMap<>();
    /** Slots the tab list itself called ready. A time there again is the next process, however short. */
    private final Set<Integer> calledReady = new HashSet<>();
    private boolean known;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        InstantSource clock = context.service(InstantSource.class);
        ValuePublisher<String> text = context.own(values.publish(SLOTS));
        ValuePublisher<Long> ready = context.own(values.publish(READY));
        ValuePublisher<Long> next = context.own(values.publish(NEXT));
        // Every profile has its own Forge. The setting only holds slots seen before the profile is known.
        Tracker tracker = context.service(Trackers.class).tracker(Id.of("mining.forge"));
        slots.clear();
        calledReady.clear();
        slots.putAll(decode(settings.get(SAVED)));
        known = false;
        AtomicBoolean identified = IDENTIFIED.of(values);
        long quietUntil = identified.get() ? clock.instant().getEpochSecond() + PROFILE_WAIT : 0;
        Runnable save = () -> {
            if (known) tracker.setLabel("slots", encode(slots));
            else settings.set(SAVED, encode(slots));
        };
        Runnable load = () -> {
            known = true;
            identified.set(true);
            String saved = tracker.label("slots").orElseGet(() -> settings.get(SAVED));
            slots.clear();
            calledReady.clear();
            slots.putAll(decode(saved));
            settings.reset(SAVED);
            context.service(SkyblockState.class).tabList().widget("Forges")
                    .ifPresent(widget -> read(widget, clock.instant()));
            save.run();
        };
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) load.run();

        Runnable tick = () -> {
            if (slots.isEmpty()) {
                text.set("");
                ready.set(0L);
                next.clear();
                return;
            }
            long now = clock.instant().getEpochSecond();
            boolean changed = false;
            long finished = 0;
            long earliest = Long.MAX_VALUE;
            List<String> done = new ArrayList<>();
            for (Map.Entry<Integer, Slot> e : slots.entrySet()) {
                Slot slot = e.getValue();
                if (slot.readyAt() > now) {
                    earliest = Math.min(earliest, slot.readyAt());
                    continue;
                }
                finished++;
                if (!slot.alerted() && (known || now >= quietUntil)) {
                    e.setValue(new Slot(slot.item(), slot.readyAt(), true));
                    changed = true;
                    triggers.fire(Id.of("mining.forge_ready"), Map.of("item", slot.item()));
                    done.add(slot.item());
                }
            }
            if (changed) {
                save.run();
            }
            if (!done.isEmpty() && settings.get(READY_ALERT)) {
                alerts.notice("minecraft:furnace", readyText(done), 3);
                alerts.sound(Alerts.Sound.BELL);
            }
            text.set(text(now));
            ready.set(finished);
            if (finished == slots.size()) next.clear();
            else next.set(earliest - now);
        };
        MiningTab.watch(context, "Forges", widget -> {
            if (widget.isPresent() && read(widget.get(), clock.instant())) {
                save.run();
            }
            tick.run();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isPresent()) {
                load.run();
            } else {
                known = false;
                slots.clear();
                calledReady.clear();
            }
            tick.run();
        }));
        // watch publishes the initial snapshot, including an empty forge.
        context.scheduler().every(20, () -> {
            if (!slots.isEmpty()) tick.run();
        });

        context.own(context.service(Hud.class).add(HudWidget.builder("mining.forge")
                .name("hud.mining.forge")
                .placement(Placement.below(Id.of("items.cookie_bits"), 4))
                .content(Forge::content)
                .activity(READY) // a slot finishing; the countdowns tick on their own
                .hiddenByDefault() // density first: Forge ready alerts come through chat and titles
                .preview(SLOTS, "Refined Diamond: 2h 5m\nRefined Mithril: Ready\nDivan's Drill: 14h 2m")
                .preview(READY, 1L)
                .build()));
    }

    /** After hours away a whole Forge can be ready at once: one notice, because only three fit on screen. */
    static String readyText(List<String> items) {
        if (items.size() == 1) return items.getFirst() + " ready";
        List<String> names = items.stream().distinct().toList();
        return items.size() + " Forge items ready · " + String.join(", ", names.subList(0, Math.min(3, names.size())))
                + (names.size() > 3 ? " and " + (names.size() - 3) + " more" : "");
    }

    /** Reads the widget into the slots; true when anything changed. */
    boolean read(TabWidget widget, Instant now) {
        boolean changed = false;
        var empty = new LineMatcher(MiningPatterns.FREE);
        var busy = new LineMatcher(MiningPatterns.FORGE);
        for (String raw : widget.lines()) {
            String line = raw.strip();
            Matcher free = empty.match(line);
            if (free != null) {
                int slot = Integer.parseInt(free.group("slot"));
                calledReady.remove(slot);
                changed |= slots.remove(slot) != null;
                continue;
            }
            Matcher m = busy.match(line);
            if (m == null) {
                continue;
            }
            int index = Integer.parseInt(m.group("slot"));
            String item = m.group("item").strip();
            String time = m.group("time");
            long left = Character.isDigit(time.charAt(0)) ? MiningTab.seconds(time).orElse(0) : 0;
            long readyAt = now.getEpochSecond() + left;
            boolean restarted = left > 0 && calledReady.remove(index);
            if (left == 0) calledReady.add(index);
            Slot old = slots.get(index);
            if (!restarted && old != null && old.item().equals(item) && (left == 0 ? old.readyAt() <= readyAt
                    : Math.abs(old.readyAt() - readyAt) < 90)) {
                continue; // same process; keep the finer countdown and the alerted flag
            }
            slots.put(index, new Slot(item, readyAt, left == 0 && old != null && old.item().equals(item) && old.alerted()));
            changed = true;
        }
        return changed;
    }

    /** One line per slot, as published. */
    String text(long now) {
        List<String> lines = new ArrayList<>();
        slots.values().forEach(s -> lines.add(s.item() + ": "
                + (s.readyAt() <= now ? "Ready" : MiningTab.duration(s.readyAt() - now))));
        return String.join("\n", lines);
    }

    static String encode(Map<Integer, Slot> slots) {
        List<String> parts = new ArrayList<>();
        slots.forEach((i, s) -> parts.add(i + "|" + s.item().replace("|", "").replace(";", "") + "|" + s.readyAt()
                + "|" + (s.alerted() ? 1 : 0)));
        return String.join(";", parts);
    }

    static Map<Integer, Slot> decode(String saved) {
        Map<Integer, Slot> out = new TreeMap<>();
        for (String part : saved.split(";")) {
            String[] f = part.split("\\|");
            if (f.length == 4) {
                try {
                    out.put(Integer.parseInt(f[0]), new Slot(f[1], Long.parseLong(f[2]), f[3].equals("1")));
                } catch (NumberFormatException ignored) {
                    // a hand-edited or damaged entry: skip it
                }
            }
        }
        return out;
    }

    static Element content(ValueReader values) {
        String text = values.get(SLOTS).orElse("");
        if (text.isBlank()) {
            return Element.EMPTY;
        }
        // No title (the items name the rows); ready slots first, so the two shown rows are the useful ones.
        List<Element> ready = new ArrayList<>();
        List<Element> waiting = new ArrayList<>();
        for (String line : text.split("\n")) {
            int colon = line.lastIndexOf(": ");
            String item = line.substring(0, colon);
            String time = line.substring(colon + 2);
            if (time.equals("Ready")) {
                ready.add(Ui.row(item, "Ready", Tone.SUCCESS));
            } else {
                waiting.add(Ui.row(item, time + " left"));
            }
        }
        ready.addAll(waiting);
        return Ui.card(Element.EMPTY, ready);
    }
}
