package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.BonusEvents.BonusEvent.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.BodyDeath;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.dungeons.BonusEvents.BonusEvent;
import io.github.maltenn.skyblockultimate.features.dungeons.BonusEvents.Source;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Local bonus notifications only. All wording and the mob name need live recordings. */
@RegisterFeature(id = "dungeons.special", islands = {"dungeon"})
public final class DungeonSpecial implements Feature {
    public static final Setting<Boolean> MIMIC_ALERT = Setting.toggle("dungeons.special.mimic_alert", true);
    public static final Setting<Boolean> PRINCE_ALERT = Setting.toggle("dungeons.special.prince_alert", true);
    public static final Setting<Boolean> BAT_ALERT = Setting.toggle("dungeons.special.bat_alert", true);
    public static final Setting<Boolean> MIMIC_CHEST = Setting.toggle("dungeons.special.mimic_chest", true);
    public static final Setting<Boolean> MIMIC_HINT = Setting.toggle("dungeons.special.mimic_hint", true);
    public static final Setting<Long> HINT_CLEARED = Setting.wholeNumber("dungeons.special.mimic_hint_cleared", 80, 0, 100);

    public static final ValueKey<String> MIMIC_STATE = ValueKey.of("dungeon.mimic", String.class);
    public static final ValueKey<Boolean> PRINCE_KILLED = ValueKey.of("dungeon.prince_killed", Boolean.class);
    public static final ValueKey<Boolean> BAT_KILLED = ValueKey.of("dungeon.bat_killed", Boolean.class);
    public static final ValueKey<Long> BONUS_POINTS = ValueKey.of("dungeon.bonus_points", Long.class);
    static final ValueKey<Boolean> MISSING = ValueKey.of("dungeon.mimic_missing", Boolean.class);

    /** Source: Skyblocker DungeonScore.java, Odin Mimic.kt; OBSERVED */
    static final TextPattern PRINCE_LINE = TextPattern.anchored("chat.dungeon.prince_killed", "Prince",
            "^A Prince falls\\. \\+1 Bonus Score$", "A Prince falls. +1 Bonus Score");
    /** Source: Skyblocker DungeonScore.java, Odin Mimic.kt; OBSERVED */
    static final TextPattern BAT_LINE = TextPattern.anchored("chat.dungeon.bat_killed", "Bat",
            "^A Bat has been slain\\. \\+1 Bonus Score$", "A Bat has been slain. +1 Bonus Score");
    /**
     * Source: no reference; UNVERIFIED. No reference mod reads a server line for the Mimic: Skyblocker and
     * Odin detect its death (baby zombie, no armour) and send "Mimic dead!" / "Mimic Killed!" to party chat.
     */
    static final TextPattern MIMIC_LINE = TextPattern.anchored("chat.dungeon.mimic_hypixel", "Mimic",
            "^Mimic Killed!$", "Mimic Killed!");
    /** Source: Skyblocker DungeonScore.java and MimicFilter.java, Odin Mimic.kt, DungeonListener.kt ("slain"); OBSERVED */
    static final TextPattern PARTY = TextPattern.anchored("chat.dungeon.party_bonus", "Party > ",
            "^Party > (?:\\[[^\\]]+\\] )?(?<player>\\w{1,16})(?: [\\p{S}ቾ])?: (?i:(?:(?<what>Mimic|Prince|Bat) (?:dead|killed|slain)!?|"
                    + "\\$SKYTILS-DUNGEON-SCORE-MIMIC\\$))$",
            "Party > [MVP+] Player1: Mimic dead!", "Party > Player2: Prince Killed!", "Party > Player3: Bat dead",
            "Party > Alex: $SKYTILS-DUNGEON-SCORE-MIMIC$", "Party > [MVP++] Player4: Mimic Killed!",
            "Party > Player5: Bat Killed!", "Party > Player5: mimic slain", "Party > Player5 ቾ: Mimic Killed!");
    /**
     * Source: no reference; UNVERIFIED. The references never read a Mimic name tag; they test the entity
     * (Skyblocker DungeonScore.isEntityMimic, Odin Mimic.kt), as {@link #mimics()} does.
     */
    static final TextPattern NAME = TextPattern.of("mob.dungeon.mimic", "^Mimic$", "Mimic");

    private static final String ZOMBIE = "minecraft:zombie";
    /** The Mimic waits in the only kind of chest with a red latch. Source: Odin Mimic.kt (trappedChestTint); OBSERVED */
    private static final String CHEST = "minecraft:trapped_chest";
    private static final int CHEST_COLOR = 0xFFF7768E;

    private final RunClock clock = new RunClock();
    private final BonusEvents events = new BonusEvents(clock);
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private SkyblockState state;
    private Mobs mobs;
    private Subscription watching;
    private Subscription bodies;
    private Subscription chests;
    private WorldShapes.Handle marks;
    private List<Vec3> marked = List.of();
    /** Small zombies without armour that were in sight: only the Mimic looks like that before the boss. */
    private final Set<Integer> small = new HashSet<>();
    private ValuePublisher<String> mimic;
    private ValuePublisher<Boolean> prince;
    private ValuePublisher<Boolean> bat;
    private ValuePublisher<Long> points;
    private ValuePublisher<Boolean> missing;
    private static final KeptRun<BonusEvents.Found> RUN = new KeptRun<>();
    private Values values;
    private InstantSource time;
    private double cleared;
    private boolean over;
    private TabList lastTab;

    @Override
    public void activate(FeatureContext context) {
        ScoreReading.READING.join(context);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        state = context.service(SkyblockState.class);
        mobs = context.service(Mobs.class);
        values = context.service(Values.class);
        time = context.service(InstantSource.class);
        RUN.open(context);
        mimic = context.own(values.publish(MIMIC_STATE));
        prince = context.own(values.publish(PRINCE_KILLED));
        bat = context.own(values.publish(BAT_KILLED));
        points = context.own(values.publish(BONUS_POINTS));
        missing = context.own(values.publish(MISSING));

        ChatPatterns chat = context.service(ChatPatterns.class);
        Id me = context.featureId();
        context.own(chat.on(me, PRINCE_LINE, m -> report(PRINCE, Source.HYPIXEL, "")));
        context.own(chat.on(me, BAT_LINE, m -> report(BAT, Source.HYPIXEL, "")));
        context.own(chat.on(me, MIMIC_LINE, m -> report(MIMIC, Source.HYPIXEL, "")));
        context.own(chat.on(me, DungeonStats.TEAM_SCORE, m -> {
            over = true;
            chests();
        }));
        context.own(chat.on(me, PARTY, m -> {
            String what = m.group("what");
            BonusEvent event = what == null ? MIMIC : BonusEvent.valueOf(what.toUpperCase(Locale.ROOT));
            report(event, Source.PARTY, m.group("player"));
        }));
        marks = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(values.observe(DungeonCard.STAGE, ignored -> chests()));
        context.own(settings.onChange(MIMIC_CHEST, ignored -> chests()));
        context.own(this::stopWatching);
        context.on(MobDied.class, death -> {
            if (watching != null && NAME.compiled().matcher(death.name()).matches()) {
                report(MIMIC, Source.SEEN, "");
            }
        });
        context.on(MobsUpdated.class, scan -> {
            mimics();
            chests();
        });
        context.on(BodyDeath.class, death -> {
            if (watching != null && small.contains(death.id()) && values.get(DungeonCard.STAGE).isEmpty()) {
                report(MIMIC, Source.SEEN, "");
            }
        });
        context.on(SidebarChanged.class, change -> sidebar(change.sidebar()));
        sidebar(state.sidebar());
        context.scheduler().every(5, this::checkProgress);
    }

    private void stopWatching() {
        if (watching != null) {
            watching.close();
            bodies.close();
            watching = null;
            small.clear();
        }
        chests();
    }

    /** Marks the chest itself, never through a wall: until the Mimic is out, the player sees no more than its red latch. */
    private void chests() {
        boolean wanted = watching != null && !over && settings.get(MIMIC_CHEST) && values.get(DungeonCard.STAGE).isEmpty()
                && (events.source(MIMIC) == null || events.source(MIMIC) == Source.INFERRED);
        if (!wanted && chests != null) {
            chests.close();
            chests = null;
        } else if (wanted && chests == null) chests = mobs.watchBlocks(Set.of(CHEST));
        var next = chests == null ? List.<Vec3>of() : mobs.blocks().stream()
                .filter(b -> b.block().equals(CHEST) && b.holder() == BlockSeen.Holder.PLACED).map(BlockSeen::position).toList();
        if (next.equals(marked)) return;
        marked = next;
        var shapes = new ArrayList<Shape>();
        for (var at : next) {
            shapes.add(new Shape.Outline(new Box(at, at.add(1, 1, 1)), CHEST_COLOR, true, false));
            shapes.add(new Shape.Label(at.add(0.5, 1.4, 0.5), "Mimic", CHEST_COLOR, false, false));
        }
        marks.set(shapes);
    }

    private void mimics() {
        if (watching == null || events.source(MIMIC) != null) return;
        for (var body : mobs.bodies()) {
            if (!body.type().equals(ZOMBIE)) continue;
            var armor = mobs.bodyArmor(body.id());
            if (body.box().max().y() - body.box().min().y() < 1.5 && !armor.isEmpty()
                    && armor.stream().allMatch(String::isEmpty)) small.add(body.id());
        }
    }

    private void sidebar(Sidebar sidebar) {
        var lines = DungeonText.lines(sidebar);
        boolean previousRun = clock.floor() != null;
        boolean fresh = events.update(lines);
        if (fresh) over = false;
        if (fresh && previousRun) {
            // The tab may still show 100% from the previous run.
            lastTab = state.tabList();
        }
        events.resume(RUN.sync(values, clock, time.millis(), events.found()));
        cleared = DungeonText.percent(lines, DungeonText.CLEARED).orElse(-1);
        if (!MIMIC.available(clock.floor())) {
            stopWatching();
        } else if (watching == null) {
            watching = mobs.need();
            bodies = mobs.watchBodies(Set.of(ZOMBIE));
        }
        publish();
    }

    private void checkProgress() {
        if (!clock.started() || watching == null || events.source(MIMIC) != null) {
            return;
        }
        TabList tab = state.tabList();
        if (tab != lastTab) {
            lastTab = tab;
            if (DungeonText.percent(DungeonText.lines(tab), DungeonText.SECRETS_PCT).orElse(0) == 100) {
                report(MIMIC, Source.INFERRED, "");
                return;
            }
        }
        long threshold = settings.get(HINT_CLEARED);
        missing.set(events.missing(cleared, threshold));
        if (events.firstHint(cleared, threshold)) {
            triggers.fire(MISSING.id(), Map.of("seconds", clock.seconds()));
            if (settings.get(MIMIC_HINT)) {
                alerts.line("Mimic not found yet", 4);
            }
        }
    }

    private void publish() {
        if (MIMIC.available(clock.floor())) {
            mimic.set(switch (events.source(MIMIC)) {
                case null -> "open";
                case INFERRED -> "guess";
                default -> "killed";
            });
        } else {
            mimic.clear();
        }
        missing.set(events.missing(cleared, settings.get(HINT_CLEARED)));
        prince.set(events.source(PRINCE) != null);
        bat.set(events.source(BAT) != null);
        points.set((long) events.points(self()));
    }

    private String self() {
        return values.get(MapMarks.ROSTER).stream().flatMap(r -> r.mates().stream()).filter(TeamBook.Mate::self)
                .map(TeamBook.Mate::name).findFirst().orElse("");
    }

    private void report(BonusEvent event, Source source, String player) {
        boolean first = events.report(event, source);
        if (event == BAT && events.source(BAT) != null) events.bat(source, player);
        publish();
        if (event == MIMIC) chests();
        if (!first) {
            return;
        }
        Id trigger = switch (event) {
            case MIMIC -> Id.of("dungeon.mimic_killed");
            case PRINCE -> PRINCE_KILLED.id();
            case BAT -> BAT_KILLED.id();
        };
        triggers.fire(trigger, Map.of("source", source.name().toLowerCase(Locale.ROOT), "player", player));
        switch (event) {
            case MIMIC -> {
                // A guess from 100% secrets is no news: the card says "Mimic likely".
                if (settings.get(MIMIC_ALERT) && source != Source.INFERRED) {
                    alerts.line(source == Source.PARTY ? "Mimic killed" : "Mimic killed: tell your party", 4);
                }
            }
            case PRINCE -> {
                if (settings.get(PRINCE_ALERT)) {
                    alerts.line("Prince killed · +1 score", 3);
                }
            }
            case BAT -> {
                if (settings.get(BAT_ALERT)) {
                    alerts.line("Bat killed · +1 score", 3);
                }
            }
        }
    }
}
