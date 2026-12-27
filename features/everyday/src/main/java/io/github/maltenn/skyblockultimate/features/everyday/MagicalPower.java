package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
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
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

@RegisterFeature(id = "everyday.magical_power")
public final class MagicalPower implements Feature {
    public static final Setting<Boolean> UNASSIGNED_ALERT = Setting.toggle("everyday.magical_power.unassigned_alert", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("everyday.magical_power.tooltip", true);
    public static final Setting<Boolean> SLOTS = Setting.toggle("everyday.magical_power.slots", false);
    /** Where the number helps to choose. */
    private static final Set<String> MARKED = Set.of("accessory_bag", "auctions_browser", "manage_auctions");
    public static final Setting<Long> STALE_DAYS = Setting.wholeNumber("everyday.magical_power.stale_days", 7, 0, 60);

    public static final ValueKey<Long> MP = ValueKey.of("accessory.magical_power", Long.class);
    public static final ValueKey<String> POWER = ValueKey.of("accessory.power", String.class);
    public static final ValueKey<Double> MULTIPLIER = ValueKey.of("accessory.power_multiplier", Double.class);
    public static final ValueKey<Long> POINTS = ValueKey.of("accessory.tuning_points", Long.class);
    public static final ValueKey<Long> UNASSIGNED = ValueKey.of("accessory.tuning_unassigned", Long.class);
    public static final ValueKey<Boolean> EXACT = ValueKey.of("accessory.tuning_exact", Boolean.class);
    public static final ValueKey<String> TUNING = ValueKey.of("accessory.tuning", String.class);
    public static final ValueKey<Boolean> STALE = ValueKey.of("accessory.tuning_stale", Boolean.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("accessory.mp_to_next_point", Long.class);
    public static final ValueKey<Double> AGE = ValueKey.of("accessory.read_age_hours", Double.class);
    private static final ValueKey<Long> DAYS = ValueKey.of("accessory.stale_days", Long.class);

    private static final AcrossWarps<Set<String>> WARNED = new AcrossWarps<>(HashSet::new);
    /** Profiles whose power was read in this game: the next reading can be compared, also after a warp. */
    private static final AcrossWarps<Set<String>> READ = new AcrossWarps<>(HashSet::new);
    private Set<String> warned;
    private Set<String> read;
    // Until the profile id arrives, keep changes (including removals) away from the previous tracker.
    private final Map<String, String> pending = new HashMap<>();
    private String profile;
    private Tracker tracker;
    /** Contacts on the Abiphone, or null while it was not opened. An Abicase gives half as much Accessory Power. */
    private Long contacts;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private Long lastMp;
    private boolean liveBaseline;
    private String lastPower;
    private Long readAt;
    private Long points;
    private Long free;
    private Map<String, Long> split = Map.of();
    private boolean stale;

    private ValuePublisher<Long> mpValue;
    private ValuePublisher<String> powerValue;
    private ValuePublisher<Double> multiplierValue;
    private ValuePublisher<Long> pointsValue;
    private ValuePublisher<Long> unassignedValue;
    private ValuePublisher<Boolean> exactValue;
    private ValuePublisher<String> tuningValue;
    private ValuePublisher<Boolean> staleValue;
    private ValuePublisher<Long> nextValue;
    private ValuePublisher<Double> ageValue;
    private ValuePublisher<Long> daysValue;

    @Override
    public void activate(FeatureContext context) {
        Id owner = context.featureId();
        tracker = context.service(Trackers.class).tracker(owner);
        values = context.service(Values.class);
        warned = WARNED.of(values);
        read = READ.of(values);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        mpValue = context.own(values.publish(MP));
        powerValue = context.own(values.publish(POWER));
        multiplierValue = context.own(values.publish(MULTIPLIER));
        pointsValue = context.own(values.publish(POINTS));
        unassignedValue = context.own(values.publish(UNASSIGNED));
        exactValue = context.own(values.publish(EXACT));
        tuningValue = context.own(values.publish(TUNING));
        staleValue = context.own(values.publish(STALE));
        nextValue = context.own(values.publish(NEXT));
        ageValue = context.own(values.publish(AGE));
        daysValue = context.own(values.publish(DAYS));
        daysValue.set(settings.get(STALE_DAYS));
        context.own(settings.onChange(STALE_DAYS, daysValue::set));
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent() && profile == null) identify(null);
        });
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        context.service(SkyblockState.class).menu().ifPresent(this::menu);
        context.scheduler().every(20, this::age);

        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, MagicalPowerPatterns.PICK, m -> select(m.group("power"))));
        context.own(chat.on(owner, MagicalPowerPatterns.SET, m -> select(m.group("power"))));
        context.own(chat.on(owner, MagicalPowerPatterns.AUTO, m -> {
            stale = true;
            save("stale", true);
            free = null;
            save("unassigned", null);
            publish();
        }));
        context.own(context.service(Tooltips.class).add(owner, this::tooltip));
        SlotOverlays overlays = context.service(SlotOverlays.class);
        context.own(overlays.add(owner, (item, menu) -> settings.get(SLOTS) && accessory(item)
                && menu.map(Menu::type).filter(MARKED::contains).isPresent()
                ? Optional.of(SlotDecoration.corner(Integer.toString(power(item)), 0xFFFFFF)) : Optional.empty()));
        context.own(settings.onChange(SLOTS, on -> overlays.refreshMarks()));
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.magical_power").hiddenByDefault()
                .name("Accessory Power").placement(Placement.below(Id.of("everyday.quiver"), 4))
                .show(Show.WHEN_ACTIVE).rows(2).activity(MP, POWER, UNASSIGNED).content(MagicalPower::content)
                .preview(MP, 1263L).preview(POWER, "Bloody").preview(MULTIPLIER, 52.3)
                .preview(TUNING, "34 Strength, 20 Crit Damage, 7 Crit Chance")
                .preview(UNASSIGNED, 0L).preview(NEXT, 7L).build()));
    }

    private void save(String key, Object value) {
        if (profile == null) pending.put(key, value == null ? null : value.toString());
        else if (value == null) tracker.removeLabel(key);
        else tracker.setLabel(key, value.toString());
    }

    private Long number(String key) {
        if (profile == null) return null;
        try {
            long value = Long.parseLong(tracker.label(key).orElse("-1"));
            return value < 0 ? null : value;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void identify(String id) {
        profile = id;
        if (id != null && pending.containsKey("mp")) read.add(id);
        liveBaseline = id != null && read.contains(id);
        if (id != null) pending.forEach(this::save);
        pending.clear();
        lastMp = number("mp");
        readAt = number("read_at");
        points = number("points");
        free = number("unassigned");
        contacts = number("contacts");
        lastPower = id == null ? null : tracker.label("power").orElse(null);
        stale = id != null && tracker.label("stale").isPresent();
        split = id == null ? Map.of() : decode(tracker.label("tuning").orElse(""));
        publish();
    }

    private static Map<String, Long> decode(String encoded) {
        Map<String, Long> result = new TreeMap<>();
        for (String pair : encoded.split(",", -1)) {
            // Never estimate free points from a partially corrupt split.
            if (!pair.matches("[a-z]+(?:_[a-z]+)*=[0-9]{1,12}")) return Map.of();
            int i = pair.indexOf('=');
            if (result.put(pair.substring(0, i), Long.valueOf(pair.substring(i + 1))) != null) return Map.of();
        }
        return result;
    }

    private void select(String power) {
        String previous = lastPower;
        lastPower = power;
        save("power", power);
        publish();
        powerChanged(previous);
    }

    private void powerChanged(String previous) {
        if (previous != null && lastPower != null && !previous.equals(lastPower)) {
            triggers.fire(Id.of("accessory.power_changed"), Map.of("previous", previous, "name", lastPower));
        }
    }

    private void menu(Menu menu) {
        Long counted = MagicalPowerPatterns.contacts(menu);
        if (counted != null && !counted.equals(contacts)) {
            contacts = counted;
            save("contacts", contacts);
        }
        var r = MagicalPowerPatterns.read(menu);
        if (r == null) return;
        Long previous = lastMp;
        boolean compare = liveBaseline;
        String oldPower = lastPower;
        boolean dungeon = values.get(SkyblockValues.ISLAND).filter("dungeon"::equals).isPresent();
        if (r.mp() != null && !dungeon) {
            liveBaseline = true;
            if (profile != null) read.add(profile);
            lastMp = r.mp();
            readAt = clock.millis();
            save("mp", lastMp);
            save("read_at", readAt);
            points = PowerMath.tuningPoints(lastMp);
            save("points", points);
            if (!lastMp.equals(previous)) free = null;
        }
        if (r.power() != null || r.locked() && !dungeon) {
            lastPower = r.power();
            save("power", lastPower);
            if (menu.type().equals("loadouts") && oldPower != null && !oldPower.equals(lastPower) && !split.isEmpty()) {
                // The loadout brought its own tuning too, which this menu does not split by stat.
                stale = true;
                save("stale", true);
                free = null;
                save("unassigned", null);
            }
        }
        if (r.points() != null && !dungeon) {
            if (!r.points().equals(points)) free = null;
            points = r.points();
            save("points", points);
        }
        if (r.split() != null) {
            split = r.split();
            stale = false;
            save("stale", null);
            save("tuning", split.entrySet().stream().map(Map.Entry::toString).collect(Collectors.joining(",")));
            free = null;
        }
        if (r.free() != null && !dungeon) free = r.free();
        if (r.split() != null || !dungeon && (r.free() != null || r.mp() != null || r.points() != null)) {
            save("unassigned", free);
        }
        publish();
        powerChanged(oldPower);
        if (compare && previous != null && !previous.equals(lastMp)) {
            triggers.fire(Id.of("accessory.magical_power_changed"),
                    Map.of("previous", previous, "current", lastMp, "delta", lastMp - previous));
            long gained = PowerMath.tuningPoints(lastMp) - PowerMath.tuningPoints(previous);
            if (gained > 0) triggers.fire(Id.of("accessory.tuning_point_gained"),
                    Map.of("points", gained, "unassigned", values.get(UNASSIGNED).orElse(-1L)));
        }
    }

    private static <T> void update(ValuePublisher<T> publisher, T value) {
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private void age() {
        if (readAt == null) ageValue.clear();
        else ageValue.set(Math.max(0, clock.millis() - readAt) / 3_600_000.0);
    }

    private void publish() {
        update(mpValue, lastMp);
        update(powerValue, lastPower);
        update(pointsValue, points);
        update(multiplierValue, lastMp == null ? null : PowerMath.multiplier(lastMp));
        update(nextValue, lastMp == null ? null : PowerMath.toNextPoint(lastMp));
        age();
        update(staleValue, stale || !split.isEmpty() ? stale : null);
        String summary = split.entrySet().stream().filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> e.getValue() + " " + display(e.getKey())).collect(Collectors.joining(", "));
        update(tuningValue, split.isEmpty() ? null : summary);
        Long remaining = free;
        if (remaining == null && lastMp != null && !split.isEmpty() && !stale) {
            long assigned = split.values().stream().mapToLong(Long::longValue).sum();
            remaining = Math.max(0, PowerMath.tuningPoints(lastMp) - assigned);
        }
        update(unassignedValue, remaining);
        update(exactValue, remaining == null ? null : free != null);
        if (remaining != null && remaining > 0 && profile != null && warned.add(profile)) {
            triggers.fire(Id.of("accessory.tuning_unassigned"), Map.of("points", remaining));
            if (settings.get(UNASSIGNED_ALERT)) {
                alerts.notice("minecraft:ender_pearl", remaining + (remaining == 1 ? " tuning point" : " tuning points") + " to spend · extra stats at Maxwell", 3);
                alerts.sound(Alerts.Sound.BELL);
            }
        }
    }

    private static String display(String key) {
        return java.util.Arrays.stream(key.split("_")).map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1))
                .collect(Collectors.joining(" "));
    }

    /** An accessory that gives power: Special and Very Special ones do not. */
    private static boolean accessory(SkyblockItem item) {
        return item.rarity().filter(rarity -> PowerMath.mpFor(rarity, false) > 0).isPresent() && (item.type().contains("ACCESSORY") || item.type().contains("HATCESSORY"));
    }

    private static int factor(SkyblockItem item) {
        return item.id().equals("HEGEMONY_ARTIFACT") ? 2 : 1;
    }

    private int power(SkyblockItem item) {
        int phone = phoneCase(item) && contacts != null ? (int) (contacts / 2) : 0;
        return phone + factor(item) * PowerMath.mpFor(item.rarity().orElseThrow(), item.recombobulated());
    }

    private static boolean phoneCase(SkyblockItem item) {
        return item.id().equals("ABICASE") || item.id().startsWith("ABICASE_");
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!settings.get(TOOLTIP) || !accessory(item)) return List.of();
        int ap = power(item);
        int gain = item.recombobulated() ? 0 : factor(item) * PowerMath.gain(item.rarity().orElseThrow());
        return List.of(new TooltipLine("+" + ap + " Accessory Power" + (gain > 0 ? " · +" + gain + " if recombobulated" : "")
                + (phoneCase(item) && contacts == null ? " · open your Abiphone to add contacts" : ""), TooltipLine.GRAY));
    }

    private static final Map<String, String> SHORT = Map.of(
            "Strength", "Str", "Crit Damage", "CD", "Crit Chance", "CC", "Intelligence", "Int",
            "Bonus Attack Speed", "AS", "Attack Speed", "AS", "Defense", "Def", "Health", "HP",
            "Walk Speed", "Spd", "Speed", "Spd");

    private static String compact(String summary) {
        return java.util.Arrays.stream(summary.split(", ")).limit(3).map(part -> {
            int i = part.indexOf(' ') + 1;
            String name = part.substring(i);
            return part.substring(0, i) + SHORT.getOrDefault(name, name);
        }).collect(Collectors.joining(" · "));
    }

    static Element content(ValueReader values) {
        Long mp = values.get(MP).orElse(null);
        if (mp == null) return Element.EMPTY;
        long days = values.get(DAYS).orElse(7L);
        boolean old = days > 0 && values.get(AGE).orElse(0.0) > days * 24;
        String number = (old ? "~" : "") + String.format(Locale.US, "%,d", mp);
        List<Element> rows = new ArrayList<>();
        long remaining = values.get(UNASSIGNED).orElse(0L);
        if (remaining > 0) {
            String prefix = values.get(EXACT).orElse(true) ? "" : "~";
            rows.add(Ui.row("Unassigned", prefix + remaining + (remaining == 1 ? " point" : " points"), Tone.WARNING));
        }
        rows.add(Ui.row("Power", values.get(POWER).orElse("None")
                + String.format(Locale.US, " · ×%.1f stats", values.get(MULTIPLIER).orElseGet(() -> PowerMath.multiplier(mp)))));
        if (values.get(STALE).orElse(false)) rows.add(Ui.hint("Open Stats Tuning to refresh"));
        else values.get(TUNING).filter(s -> !s.isEmpty()).ifPresent(s -> rows.add(Ui.row("Tuning", compact(s))));
        rows.add(old ? Ui.hint("Open Your Bags to refresh")
                : Ui.row("To next point", values.get(NEXT).orElse(PowerMath.toNextPoint(mp)) + " AP"));
        return Ui.card(Ui.header("Accessory Power", Ui.value(number)), rows);
    }
}
