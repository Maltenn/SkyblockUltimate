package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "fishing.ready_check")
public final class ReadyCheck implements Feature {
    private static final String PREFIX = "fishing.ready_check.";
    public static final Setting<Boolean> BAIT_SACK = Setting.toggle(PREFIX + "bait_sack", true);
    public static final Setting<Boolean> BAIT = Setting.toggle(PREFIX + "bait", false);
    public static final Setting<Boolean> ARMOR = Setting.toggle(PREFIX + "armor", false);
    public static final Setting<Long> ARMOR_PIECES = Setting.wholeNumber(PREFIX + "armor_pieces", 3, 1, 4).onlyIf(ARMOR);
    public static final Setting<String> ARMOR_EXTRA = Setting.text(PREFIX + "armor_extra", "FROZEN_BLAZE_,EMBER_").onlyIf(ARMOR);
    public static final Setting<Boolean> ROD_LIQUID = Setting.toggle(PREFIX + "rod_liquid", true);
    public static final Setting<Boolean> TROPHY = Setting.toggle(PREFIX + "trophy", true);
    public static final Setting<Boolean> HUNTER_ARMOR = Setting.toggle(PREFIX + "hunter_armor", true);
    public static final Setting<Boolean> WASTED_SPEED = Setting.toggle(PREFIX + "wasted_speed", true);
    public static final Setting<Boolean> WRONG_TOOL = Setting.toggle(PREFIX + "wrong_tool", true);
    public static final Setting<Long> TOOL_TENTHS = Setting.wholeNumber(PREFIX + "tool_tenths", 20, 5, 100).onlyIf(WRONG_TOOL);
    public static final Setting<Long> IDLE_MINUTES = Setting.wholeNumber(PREFIX + "idle_minutes", 10, 1, 120);
    public static final Setting<Boolean> CHAT = Setting.toggle(PREFIX + "chat", false);
    public static final Setting<String> SOUND = Setting.choice(PREFIX + "sound", "none",
            "warning", "ping", "bell", "none");

    public static final ValueKey<Boolean> READY = ValueKey.of("fishing.ready", Boolean.class);
    public static final ValueKey<String> ISSUES = ValueKey.of("fishing.ready_issues", String.class);
    public static final ValueKey<Boolean> SACK_ON = ValueKey.of("fishing.bait_sack_on", Boolean.class);
    public static final ValueKey<Long> PIECES = ValueKey.of("fishing.armor_pieces", Long.class);
    public static final ValueKey<String> KIND = ValueKey.of("fishing.rod_kind", String.class);

    // Islands without fishing from Feesh and docs/game, mode strings from islands.json.
    private static final Set<String> EXCLUDED = Set.of("dungeon", "dungeon_hub", "kuudra", "kuudras_hollow",
            "rift", "garden", "mineshaft", "combat_3", "safari", "dark_auction");
    private static final List<ValueKey<SkyblockItem>> SLOTS =
            List.of(ARMOR_HELMET, ARMOR_CHESTPLATE, ARMOR_LEGGINGS, ARMOR_BOOTS);

    // Optional values of other features: the pet in use, and the necklace by name with changes seen in chat.
    private static final ValueKey<String> PET = ValueKey.of("pet.name", String.class);
    private static final ValueKey<String> NECKLACE = ValueKey.of("items.equipment_necklace", String.class);

    private final BaitReadings.Storage storage = new BaitReadings.Storage();
    private Values values;
    private Settings settings;
    private SkyblockState state;
    private Triggers triggers;
    private Alerts alerts;
    private InstantSource clock;
    private ValuePublisher<Boolean> ready;
    private ValuePublisher<String> issues;
    private ValuePublisher<Boolean> sackOn;
    private ValuePublisher<Long> pieces;
    private ValuePublisher<String> kind;
    private ReadySession session;
    private BaitSackState sack;
    private TrophyBlock trophies;
    private SpeedCap speed;
    private FishingArmor.Reading armor;
    private Instant castAt;
    private Instant lastFishingCast;
    private boolean out;
    private boolean settled;
    private String tool;
    private long disabledRevision;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        state = context.service(SkyblockState.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        ready = context.own(values.publish(READY));
        issues = context.own(values.publish(ISSUES));
        sackOn = context.own(values.publish(SACK_ON));
        pieces = context.own(values.publish(PIECES));
        kind = context.own(values.publish(KIND));
        session = new ReadySession(idle());
        var tracker = context.service(Trackers.class).tracker(Id.of("fishing_ready"));
        var store = new BaitSackState.Store() {
            public Optional<String> get(String key) { return tracker.label(key); }
            public void set(String key, String value) { tracker.setLabel(key, value); }
        };
        sack = new BaitSackState(store);
        trophies = new TrophyBlock(store);
        speed = new SpeedCap(store);
        for (var trophy : List.of(FishingTracker.TROPHY, FrogPatterns.CATCH)) {
            context.own(context.service(ChatPatterns.class).on(context.featureId(), trophy,
                    match -> trophies.caught(clock.millis(), necklace())));
        }
        context.own(values.observe(EquipmentSnapshot.KEY, ignored -> necklace().ifPresent(trophies::necklace)));
        context.own(values.observe(PET, name -> name.ifPresent(pet -> speed.pet(pet, clock.millis()))));
        values.get(PET).ifPresent(pet -> speed.pet(pet, clock.millis()));
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Stats")) speed.tab(event.widget());
        });
        speed.tab(state.tabList().widget("Stats"));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), ReadyPatterns.TOGGLE, match -> {
            if (!allowed()) return;
            sack.chat("enabled".equals(match.group("state")), clock.instant());
            sackReading("chat");
        }));
        context.on(MenuChanged.class, event -> {
            if (event.menu().isPresent()) menu(event.menu().get());
        });
        context.on(ChatReceived.class, this::summary);
        for (var boundary : List.of(ISLAND, SERVER, PROFILE_ID)) {
            context.own(values.observe(boundary, ignored -> reset()));
        }
        // FishingAreas can resolve a new area from this very landing. Keep the cast in flight.
        context.own(values.observe(FishingAreas.AREA, ignored -> endSession()));
        context.own(values.observe(PROFILE, ignored -> {
            if (values.get(PROFILE_ID).isEmpty()) reset();
        }));
        for (var slot : SLOTS) context.own(values.observe(slot, ignored -> armorChanged()));
        context.own(values.observe(HELD_ITEM, ignored -> heldChanged()));
        context.own(settings.onChange(ARMOR_EXTRA, ignored -> armorChanged()));
        context.own(settings.onChange(IDLE_MINUTES, minutes -> {
            session.idle(idle());
            expire();
        }));
        // FishingWatch already tracks only our hook. Mobs would need a hold and a 48-block scan.
        context.own(values.observe(BOBBER_TENTHS, this::hook));
        context.own(values.observe(BOBBER_LIQUID, liquid -> {
            if (liquid.isEmpty()) tool = null;
            else if (out) settle(liquid.get());
        }));
        context.scheduler().every(20, this::expire);
        reset();
    }

    private boolean allowed() {
        return values.get(ISLAND).filter(id -> !EXCLUDED.contains(id)).isPresent();
    }

    private Duration idle() {
        return Duration.ofMinutes(settings.get(IDLE_MINUTES));
    }

    private void reset() {
        endSession();
        out = values.get(BOBBER_TENTHS).isPresent();
        settled = out;
        castAt = null;
        sack.state().ifPresentOrElse(sackOn::set, sackOn::clear);
        heldChanged();
        armorChanged();
    }

    private void endSession() {
        session.reset();
        lastFishingCast = null;
        tool = null;
        ready.clear();
        issues.clear();
    }

    private void expire() {
        if (castAt == null) return;
        Instant now = clock.instant();
        if (session.expired(now) || now.isAfter(castAt.plus(idle()))) {
            endSession();
            castAt = null;
        }
    }

    private Optional<String> necklace() {
        // The snapshot knows menus only. A necklace put on by hand since then shows in the name.
        return values.get(EquipmentSnapshot.KEY).map(worn -> worn.ids().get("necklace"))
                .map(id -> id.equals(TrophyBlock.NECKLACE_ID)
                        && values.get(NECKLACE).filter(name -> !name.contains(TrophyBlock.NECKLACE)).isPresent() ? "" : id);
    }

    private void gearChanged() {
        String rod = values.get(HELD_ITEM).filter(BaitReadings::rod)
                .map(item -> item.id() + ":" + item.uuid().orElse("")).orElse("");
        String worn = SLOTS.stream().map(slot -> values.get(slot).map(SkyblockItem::id).orElse(""))
                .collect(Collectors.joining(","));
        speed.gear(rod, worn, clock.millis());
    }

    private void heldChanged() {
        gearChanged();
        var held = values.get(HELD_ITEM);
        var current = RodKind.of(held, TextPattern::compiled);
        if (current != RodKind.Kind.TOOL || !held.orElseThrow().id().equals(tool)) tool = null;
        if (!allowed() || current == RodKind.Kind.NONE || current == RodKind.Kind.SKIP) kind.clear();
        else kind.set(current.name().toLowerCase(Locale.ROOT));
    }

    private void armorChanged() {
        gearChanged();
        if (!allowed()) {
            pieces.clear();
            return;
        }
        var extra = Arrays.stream(settings.get(ARMOR_EXTRA).toUpperCase(Locale.ROOT).split(","))
                .map(String::strip).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        armor = FishingArmor.count(SLOTS.stream().map(values::get).toList(), extra, TextPattern::compiled);
        pieces.set((long) armor.fishing());
    }

    private void hook(Optional<Long> tenths) {
        if (tenths.isEmpty()) {
            out = false;
            settled = false;
            tool = null;
            return;
        }
        if (!allowed()) return;
        if (!out) {
            expire();
            out = true;
            castAt = clock.instant();
            if (BaitReadings.rod(values.get(HELD_ITEM).orElse(null))) lastFishingCast = castAt;
            // On immediate contact FishingWatch can publish the liquid before the first zero.
            values.get(BOBBER_LIQUID).ifPresent(this::settle);
        }
        if (tool != null && tenths.get() >= settings.get(TOOL_TENTHS)) checkTool();
    }

    private void settle(String liquid) {
        if (settled || !allowed() || castAt == null) return;
        settled = true;
        var held = values.get(HELD_ITEM);
        var rod = RodKind.of(held, TextPattern::compiled);
        switch (rod) {
            case NONE, SKIP, DIRT -> { }
            case TOOL -> {
                tool = held.orElseThrow().id();
                if (values.get(BOBBER_TENTHS).orElse(0L) >= settings.get(TOOL_TENTHS)) checkTool();
            }
            case ROD, LAVA_ROD, WEAPON -> {
                lastFishingCast = castAt;
                String island = values.get(ISLAND).orElseThrow();
                String area = values.get(FishingAreas.AREA).orElse("");
                session.cast(castAt, island, area, values.get(SERVER).orElse(""));
                setup(rod, liquid, island, area);
            }
        }
    }

    private void checkTool() {
        String id = tool;
        tool = null;
        var held = values.get(HELD_ITEM);
        var liquid = values.get(BOBBER_LIQUID);
        if (!settings.get(WRONG_TOOL) || liquid.isEmpty() || held.isEmpty()
                || !held.get().id().equals(id) || session.toolWarned(id)) return;
        warn("Not a rod", "Not a rod", String.format(Locale.ROOT, Issue.WRONG_TOOL.label, held.get().name()), Issue.WRONG_TOOL.fix);
        triggers.fire(Id.of("fishing.wrong_tool"), Map.of("item", id, "liquid", liquid.get()));
    }

    private void setup(RodKind.Kind rod, String liquid, String island, String area) {
        var found = new ArrayList<Issue>();
        if (settings.get(BAIT_SACK) && sack.state().equals(Optional.of(false))) found.add(Issue.BAIT_SACK);
        // With fishing.bait disabled both readings are absent, so skip bait entirely.
        var left = values.get(FishingBait.LEFT);
        if (settings.get(BAIT) && (values.get(FishingBait.TYPE).filter("No Bait"::equals).isPresent()
                || left.orElse(-1L) == 0)) found.add(Issue.NO_BAIT);
        long minimum = settings.get(ARMOR_PIECES);
        if (settings.get(ARMOR) && armor.worn() > 0 && armor.fishing() + armor.unknown() < minimum) {
            found.add(Issue.ARMOR);
        }
        if (settings.get(ROD_LIQUID) && rod == RodKind.Kind.ROD && liquid.equals("lava")) {
            found.add(Issue.ROD_LIQUID);
        }
        var worn = SLOTS.stream().map(values::get).flatMap(Optional::stream).toList();
        boolean trophyWater = TrophyBlock.here(Islands.id(island), liquid);
        boolean hunting = trophyWater && trophies.hunting(worn, clock.millis());
        var blockers = settings.get(TROPHY) && hunting
                ? trophies.blockers(values.get(HELD_ITEM), necklace()) : List.<String>of();
        if (!blockers.isEmpty()) found.add(Issue.TROPHY);
        if (settings.get(HUNTER_ARMOR) && !trophyWater && TrophyBlock.treaty(worn, TextPattern::compiled)) {
            found.add(Issue.PEACE_TREATY);
        }
        ready.set(found.isEmpty());
        issues.set(ids(found));
        var fresh = found.stream().filter(issue -> switch (issue) {
            case ARMOR -> session.shouldWarn(issue, armor.fingerprint());
            case BAIT_SACK -> session.shouldWarn(issue, Long.toString(disabledRevision));
            case TROPHY -> trophies.tell(blockers, clock.millis());
            case PEACE_TREATY -> trophies.tellTreaty(clock.millis());
            default -> session.shouldWarn(issue, "");
        }).toList();
        // Wasted speed is a tip: the setup still works, so it is no issue and does not touch READY.
        var tip = settings.get(WASTED_SPEED) ? speed.over(island, clock.millis()).filter(over -> speed.tell(island, over))
                : Optional.<SpeedCap.Tip>empty();
        if (fresh.isEmpty()) {
            tip.ifPresent(over -> warn("Fishing tip", "Fishing tip", label(over), fix(over, hunting)));
            return;
        }
        String labels = fresh.stream().map(issue -> switch (issue) {
            case ARMOR -> String.format(Locale.ROOT, issue.label, armor.fishing());
            case TROPHY -> String.format(Locale.ROOT, issue.label, String.join(", ", blockers));
            case BAIT_SACK -> issue.label + (left.orElse(0L) > 0 ? " · inventory bait only" : "");
            default -> issue.label;
        }).collect(Collectors.joining(" · "));
        String fixes = fresh.stream().map(issue -> switch (issue) {
            case ARMOR -> String.format(Locale.ROOT, issue.fix, minimum);
            case TROPHY -> String.format(Locale.ROOT, issue.fix, TrophyBlock.fix(blockers));
            default -> issue.fix;
        }).collect(Collectors.joining("\n"));
        warn("Not ready", "Not ready to fish", labels + tip.map(over -> " · " + label(over)).orElse(""),
                fixes + tip.map(over -> "\n" + fix(over, hunting)).orElse(""));
        triggers.fire(Id.of("fishing.not_ready"), Map.of("issues", ids(fresh), "island", island,
                "area", area, "liquid", liquid));
    }

    private static String label(SpeedCap.Tip tip) {
        return "Fishing Speed " + tip.speed() + ", the cap here is " + tip.cap();
    }

    private static String fix(SpeedCap.Tip tip, boolean hunting) {
        return tip.over() + " does nothing here. Swap speed gear or bait for "
                + (hunting ? "Trophy Chance" : "Sea Creature Chance");
    }

    private static String ids(List<Issue> found) {
        return found.stream().map(issue -> issue.id).collect(Collectors.joining(","));
    }

    private void warn(String title, String chat, String labels, String fixes) {
        alerts.notice("minecraft:fishing_rod", title + " · " + labels, 6);
        if (settings.get(CHAT)) alerts.chat(chat + " · " + labels, fixes);
        String sound = settings.get(SOUND);
        if (!sound.equals("none")) alerts.sound(Alerts.Sound.valueOf(sound.toUpperCase(Locale.ROOT)));
    }

    private void menu(Menu menu) {
        speed.menu(menu, clock.millis());
        if (menu.items().isEmpty() || !allowed() || storage.classify(menu) != BaitReadings.Storage.Kind.SACK) return;
        var toggle = ReadyPatterns.ITEM.compiled().matcher("");
        for (var item : menu.items()) {
            if (!toggle.reset(item.name()).matches()) continue;
            BaitSackState.toggle(item.lore(), TextPattern::compiled).ifPresent(on -> {
                sack.menu(on, clock.instant());
                sackReading("menu");
            });
            return;
        }
    }

    private void summary(ChatReceived chat) {
        if (lastFishingCast == null || clock.instant().isAfter(lastFishingCast.plusSeconds(40))
                || !state.compiled(SackPatterns.SUMMARY).matcher(chat.text()).matches()) return;
        for (String part : chat.hover()) {
            for (String line : part.lines().toList()) {
                var row = state.compiled(SackPatterns.ROW).matcher(line);
                if (row.matches() && Long.parseLong(row.group("delta").replace(",", "")) < 0
                        && BaitReadings.bait(BaitReadings.id(row.group("item")))) {
                    sack.used(clock.instant());
                    sackReading("sack");
                    return;
                }
            }
        }
    }

    private void sackReading(String source) {
        if (!sack.changed()) return;
        boolean on = sack.state().orElseThrow();
        if (!on) disabledRevision++;
        sackOn.set(on);
        triggers.fire(Id.of("fishing.bait_sack_changed"), Map.of("on", on, "source", source));
    }
}
