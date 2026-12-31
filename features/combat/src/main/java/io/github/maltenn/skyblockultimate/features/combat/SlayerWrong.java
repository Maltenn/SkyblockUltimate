package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@RegisterFeature(id = "combat.slayer_wrong")
public final class SlayerWrong implements Feature {
    private static final String PREFIX = "combat.slayer_wrong.";
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Boolean> CHAT = Setting.toggle(PREFIX + "chat", true);
    public static final Setting<Boolean> ARRIVAL = Setting.toggle(PREFIX + "arrival", false).more();
    public static final Setting<Boolean> ROW = Setting.toggle(PREFIX + "row", true);
    public static final Setting<Boolean> WRONG_TARGET = Setting.toggle(PREFIX + "wrong_target", true);
    public static final Setting<Boolean> UNCOUNTED = Setting.toggle(PREFIX + "uncounted", true);
    public static final Setting<Boolean> NO_QUEST = Setting.toggle(PREFIX + "no_quest", true);
    public static final Setting<Boolean> MENU_MARKS = Setting.toggle(PREFIX + "menu_marks", true).more();
    public static final Setting<Boolean> LEARNED = Setting.toggle(PREFIX + "learned", true).more();
    public static final Setting<Long> KILLS = Setting.wholeNumber(PREFIX + "kills", 2, 1, 10);
    public static final Setting<Long> UNCOUNTED_KILLS = Setting.wholeNumber(PREFIX + "uncounted_kills", 3, 2, 20).onlyIf(UNCOUNTED);
    public static final Setting<Long> COOLDOWN = Setting.wholeNumber(PREFIX + "cooldown_seconds", 60, 10, 600);
    public static final Setting<Long> GRACE = Setting.wholeNumber(PREFIX + "grace_seconds", 5, 0, 30);

    static final ValueKey<String> STATE = ValueKey.of("slayer.wrong_state", String.class);
    static final ValueKey<String> WHERE = ValueKey.of("slayer.wrong_where", String.class);
    static final ValueKey<String> AREA_LINE = ValueKey.of("slayer.area_line", String.class);
    static final ValueKey<Boolean> AREA_OK = ValueKey.of("slayer.area_ok", Boolean.class);
    static final ValueKey<Long> STREAK = ValueKey.of("slayer.uncounted_streak", Long.class);
    static final ValueKey<Long> WRONG_KILLS = ValueKey.of("slayer.wrong_kills", Long.class);
    private static final ValueKey<Boolean> SHOW_ROW = ValueKey.of("slayer.wrong_row", Boolean.class);

    public static final Setting<Boolean> GUMMY = Setting.toggle(PREFIX + "gummy", true);
    public static final Setting<Boolean> GUMMY_HABANERO = Setting.toggle(PREFIX + "gummy_habanero", true).more().onlyIf(GUMMY);
    static final ValueKey<Long> SMOLDERING = ValueKey.of("effects.smoldering_seconds_left", Long.class);
    private static final List<ValueKey<SkyblockItem>> ARMOR = List.of(
            SkyblockValues.ARMOR_HELMET, SkyblockValues.ARMOR_CHESTPLATE,
            SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);
    private boolean localQuest;

    private static final class Kept {
        /** Said once for a Slayer until the effect ran again: a grind starts a new quest every few seconds. */
        SlayerLevels gummyFor;
        String finishedQuest;
        final Set<String> arrivals = new HashSet<>();
        long lastAlert = Long.MIN_VALUE, reminder = Long.MIN_VALUE;
    }

    private static final WarpMemory<Kept> MEMORY = new WarpMemory<>(Kept::new, WarpMemory.SESSION);
    private Kept kept;
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private InstantSource clock;
    private Triggers triggers;
    private Id owner;
    private SlotOverlays overlays;
    private Subscription marks;
    private final LineMatcher notSpawnable = new LineMatcher(WrongPatterns.NOT_SPAWNABLE);
    private final LineMatcher locked = new LineMatcher(SlayerLevelMenus.LOCK);
    private String lastTitle;
    private Pattern titlePattern;
    private boolean bossMenu;
    private ValuePublisher<String> state, where, areaLine;
    private ValuePublisher<Boolean> areaOk;
    private ValuePublisher<Long> streak, wrongKills;
    private MobLines mobs;
    private KillCheck check;
    private String island = "", boss = "", active, destination;
    private SlayerLevels quest;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        owner = context.featureId();
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        overlays = context.service(SlotOverlays.class);
        context.own(context.service(Mobs.class).need());
        var history = context.service(Trackers.class).tracker(Id.of("slayer_mobs"));
        mobs = new MobLines(key -> settings.get(LEARNED) ? history.label(key) : Optional.empty());
        check = new KillCheck(settings.get(KILLS).intValue(), settings.get(UNCOUNTED_KILLS).intValue(), settings.get(GRACE));
        state = context.own(values.publish(STATE));
        where = context.own(values.publish(WHERE));
        areaOk = context.own(values.publish(AREA_OK));
        areaLine = context.own(values.publish(AREA_LINE));
        streak = context.own(values.publish(STREAK));
        wrongKills = context.own(values.publish(WRONG_KILLS));
        var show = context.own(values.publish(SHOW_ROW));
        show.set(settings.get(ROW));
        context.own(settings.onChange(ROW, show::set));
        context.own((Subscription) this::closeMarks);
        context.own(settings.onChange(MENU_MARKS, enabled -> renewMarks()));
        renewMarks();

        kept = MEMORY.open(context, fresh -> {
            kept = fresh;
            reset();
            refresh();
        });
        context.own(values.observe(SkyblockValues.ISLAND, value -> refresh()));
        context.own(values.observe(SkyblockValues.AREA, value -> location()));
        context.own(values.observe(SkyblockValues.TAB_AREA, value -> location()));
        context.own(values.observe(SlayerTracker.BOSS, value -> refresh()));
        context.own(values.observe(SlayerTracker.PROGRESS, value -> refresh()));
        context.own(values.observe(SlayerTracker.XP_CURRENT, value -> value.ifPresent(this::progress)));
        context.own(triggers.listen(Id.of("slayer.no_quest"), fields -> kept.reminder = clock.millis()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, SlayerTracker.STARTED, match -> {
            kept.finishedQuest = null;
            if (!enabled()) return;
            check.started(clock.millis());
            active = null;
            refresh();
        }));
        context.own(chat.on(owner, SlayerTracker.SLAIN, match -> ended("slain")));
        context.own(chat.on(owner, SlayerTracker.FAILED, match -> ended("failed")));
        context.own(chat.on(owner, RewardPatterns.CANCELLED, match -> ended("cancelled")));
        var inventory = context.service(InventoryQuery.class);
        context.on(EntityAttacked.class, ignored -> gummy(inventory));
        if (values.get(SMOLDERING).orElse(0L) > 0) kept.gummyFor = null;
        context.own(values.observe(SMOLDERING, left -> {
            if (left.orElse(0L) > 0) kept.gummyFor = null;
        }));
        context.on(KillCredited.class, kill -> death(kill.death()));
        context.scheduler().every(5, this::tick);
        refresh();
    }

    private boolean enabled() {
        return !island.isEmpty() && !SlayerAreas.ignored(island);
    }

    private void reset() {
        check.reset();
        active = null;
        quest = null;
        boss = "";
    }

    private void refresh() {
        island = values.get(SkyblockValues.ISLAND).orElse("");
        if (!enabled()) reset();
        else {
            var next = values.get(SlayerTracker.BOSS).orElse("");
            var progress = values.get(SlayerTracker.PROGRESS).orElse("");
            if (!boss.equals(next) || SlayerTracker.fighting(progress)) active = null;
            boss = next;
            var tier = SlayerLevels.Tier.parse(boss);
            quest = tier == null || finished() ? null : tier.line();
            check.quest(Optional.ofNullable(quest), progress, clock.millis());
            values.get(SlayerTracker.XP_CURRENT).ifPresent(this::progress);
        }
        location();
    }

    /** The boss is dead and its lines wait in the sidebar for the claim. Counted progress is a new quest. */
    private boolean finished() {
        return !boss.isEmpty() && boss.equals(kept.finishedQuest) && values.get(SlayerTracker.XP_CURRENT).isEmpty();
    }

    private void progress(long xp) {
        if (enabled() && quest != null && check.progress(xp, clock.millis())) {
            active = null;
            publish();
        }
    }

    private void ended(String reason) {
        if (!enabled()) return;
        kept.finishedQuest = boss;
        check.ended(reason, clock.millis());
        active = null;
        refresh();
    }

    private void location() {
        String area = values.get(SkyblockValues.AREA).filter(s -> !s.isBlank())
                .or(() -> values.get(SkyblockValues.TAB_AREA)).orElse("");
        var local = SlayerAreas.here(island, area);
        localQuest = quest != null && local.contains(quest);
        if (local.isEmpty()) areaLine.clear();
        else areaLine.set(local.stream().sorted().map(line -> line.type).collect(Collectors.joining(",")));
        var verdict = quest == null ? SlayerAreas.Verdict.UNKNOWN : SlayerAreas.check(quest, island, area);
        switch (verdict) {
            case UNKNOWN, IGNORED -> areaOk.clear();
            case OK -> areaOk.set(true);
            default -> areaOk.set(false);
        }
        destination = verdict == SlayerAreas.Verdict.WRONG_AREA
                && !SlayerTracker.fighting(values.get(SlayerTracker.PROGRESS).orElse(""))
                ? SlayerAreas.where(quest) : null;
        publish();
        if (destination != null && kept.arrivals.add(boss + "|" + island)) {
            if (settings.get(ARRIVAL)) alerts.asked(boss + " · no " + shortName(quest) + " mobs here · " + destination, 4);
            triggers.fire(Id.of("slayer.wrong_area"), Map.of("quest", boss, "line", quest.type,
                    "island", island, "area", area));
        }
    }

    private void publish() {
        if (check.streak() == 0) streak.clear();
        else streak.set((long) check.streak());
        if (check.wrongKills() == 0) wrongKills.clear();
        else wrongKills.set(check.wrongKills());
        if (active == null && destination != null) {
            where.set(destination);
            state.set("wrong_area");
        } else {
            where.clear();
            if (active == null) state.clear();
            else state.set(active);
        }
    }

    private void limits() {
        check.limits(settings.get(KILLS).intValue(), settings.get(UNCOUNTED_KILLS).intValue(), settings.get(GRACE));
    }

    private void gummy(InventoryQuery inventory) {
        if (!localQuest || boss.equals(kept.finishedQuest) || quest == SlayerLevels.VAMPIRE || quest == kept.gummyFor
                || !settings.get(GUMMY) || values.get(SMOLDERING).orElse(-1L) != 0) return;
        boolean blaze = quest == SlayerLevels.BLAZE;
        if (!blaze && (!settings.get(GUMMY_HABANERO) || ARMOR.stream().noneMatch(slot ->
                values.get(slot).map(piece -> piece.enchantments().containsKey("ultimate_habanero_tactics"))
                        .orElse(false)))) return;
        var held = values.get(SkyblockValues.HELD_ITEM).orElse(null);
        // The bear itself also grants Combat Wisdom.
        if (held == null || held.id().equals("REHEATED_GUMMY_POLAR_BEAR") || held.pet().isPresent()) return;
        if (held.lore().stream().map(String::strip)
                .noneMatch(WrongPatterns.WEAPON.compiled().asMatchPredicate())) return;

        kept.gummyFor = quest;
        String hint = inventory.contains(item -> item.id().equals("REHEATED_GUMMY_POLAR_BEAR"))
                ? " · one is in your bag" : "";
        alert("No Smoldering Polarization", "No Smoldering Polarization · eat a Gummy Polar Bear" + hint, boss);
        triggers.fire(Id.of("slayer.no_smoldering"), Map.of("quest", boss, "reason", blaze ? "blaze" : "habanero"));
    }

    private void death(MobDied death) {
        if (!enabled()) return;
        String name = death.name().strip();
        if (!MobLines.eligible(name) || death.lines().stream().anyMatch(FightPatterns.SKULL.compiled().asMatchPredicate())) return;
        limits();
        check.kill(name, mobs.lines(name), clock.millis());
    }

    private void tick() {
        if (!enabled()) return;
        long now = clock.millis();
        if (now >= kept.lastAlert + 30_000) active = null;
        limits();
        boolean ready = now >= kept.lastAlert + settings.get(COOLDOWN) * 1000;
        check.settle(now, settings.get(WRONG_TARGET), settings.get(UNCOUNTED), ready && settings.get(NO_QUEST))
                .filter(w -> ready).ifPresent(w -> warn(w, now));
        publish();
    }

    private static String shortName(SlayerLevels line) {
        return line.boss.substring(0, line.boss.indexOf(' '));
    }

    private void warn(KillCheck.Warning w, long now) {
        kept.lastAlert = now;
        switch (w.kind()) {
            case WRONG_TARGET -> {
                active = "wrong_target";
                String target = shortName(w.mobLine());
                alert("Wrong slayer", shortName(quest) + " quest, but " + w.mob() + " counts for " + target,
                        w.kills() + " kills, no progress · " + target + " mobs: " + SlayerAreas.where(w.mobLine()));
                triggers.fire(Id.of("slayer.wrong_target"), Map.of("quest", boss, "mob", w.mob(),
                        "mob_line", w.mobLine().type, "kills", w.kills()));
            }
            case UNCOUNTED -> {
                active = "uncounted";
                alert("Kills not counting", w.kills() + " kills, no " + shortName(quest) + " progress",
                        "Last: " + w.mob() + " · check your quest and area");
                triggers.fire(Id.of("slayer.kills_not_counting"), Map.of("quest", boss,
                        "kills", w.kills(), "seconds", w.seconds()));
            }
            case NO_QUEST -> {
                active = "no_quest";
                String line = now < kept.reminder + 20_000 ? null : "Killing " + shortName(w.mobLine()) + " mobs without a quest";
                alert("No slayer quest", line, "Last quest " + (w.reason().equals("none") ? "ended" : w.reason())
                        + " " + SkyblockCalendar.countdown(w.seconds()) + " ago");
                triggers.fire(Id.of("slayer.need_quest"), Map.of("line", w.mobLine().type, "mob", w.mob(),
                        "reason", w.reason(), "seconds_since", w.seconds()));
            }
        }
    }

    private void alert(String title, String line, String hover) {
        if (settings.get(TITLE)) alerts.title(title, 2);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        if (line != null && settings.get(CHAT)) alerts.chat(line, hover);
    }

    private void closeMarks() {
        if (marks != null) marks.close();
        marks = null;
    }

    private void renewMarks() {
        closeMarks();
        if (settings.get(MENU_MARKS)) marks = overlays.addMenuSlots(owner, this::decorate);
    }

    private Optional<SlotDecoration> decorate(MenuItem item, Menu menu) {
        if (!enabled()) return Optional.empty();
        if (menu.type().equals("slayer") && notSpawnable.any(item.lore())) {
            return Optional.of(new SlotDecoration(Optional.of("✖"), 0xF7768E, OptionalInt.of(0x60F7768E)));
        }
        var pattern = SlayerLevelMenus.TITLE.compiled();
        if (pattern != titlePattern || !menu.title().equals(lastTitle)) {
            lastTitle = menu.title();
            titlePattern = pattern;
            bossMenu = pattern.matcher(lastTitle).matches();
        }
        if (bossMenu
                && SlayerLevels.Tier.parse(item.name()) != null && locked.any(item.lore())) {
            return Optional.of(SlotDecoration.highlight(0x60565F89));
        }
        return Optional.empty();
    }

    static void rows(List<Element> rows, ValueReader values) {
        if (values.get(SlayerTracker.BOSS).isEmpty() || !values.get(SHOW_ROW).orElse(true)) return;
        switch (values.get(STATE).orElse("")) {
            case "wrong_area" -> values.get(WHERE).ifPresent(hint -> {
                rows.add(Ui.row("Quest mobs in", hint.split(" · ", 2)[0], Tone.WARNING));
                if (values.get(HudWidget.EXPANDED).orElse(false)) rows.add(Ui.hint(hint));
            });
            case "wrong_target" -> rows.add(Ui.row("Kills", "Wrong mob", Tone.DANGER));
            case "uncounted" -> rows.add(Ui.row("Kills", "Not counting", Tone.DANGER));
        }
    }
}
