package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.dungeons.TeamBook.Change;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;

/**
 * The Team card, outlines and warnings. The team itself is read by {@link TeamReading}, also for others while this is off.
 */
@RegisterFeature(id = "dungeons.teammates", islands = {"dungeon"})
public final class Teammates implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.teammates.hud", true);
    public static final Setting<Boolean> CHIPS = Setting.toggle("dungeons.teammates.chips", true).more().onlyIf(HUD);
    public static final Setting<Boolean> LEVELS = Setting.toggle("dungeons.teammates.levels", true).more().onlyIf(HUD);
    public static final Setting<Boolean> METERS = Setting.toggle("dungeons.teammates.meters", false).onlyIf(HUD);
    public static final Setting<Boolean> SHOW_SELF = Setting.toggle("dungeons.teammates.show_self", true).more().onlyIf(HUD);
    public static final Setting<Boolean> DEATH_TIMER = Setting.toggle("dungeons.teammates.death_timer", true).onlyIf(HUD);
    public static final Setting<Boolean> DEATHS = Setting.toggle("dungeons.teammates.deaths", true).more();
    public static final Setting<Boolean> CLASS_HINT = Setting.toggle("dungeons.teammates.class_hint", true).more();
    public static final Setting<Boolean> OUTLINE = Setting.toggle("dungeons.teammates.outline", true);
    public static final Setting<Boolean> DISTANCE = Setting.toggle("dungeons.teammates.distance", true);
    public static final Setting<String> SORT = Setting.choice("dungeons.teammates.sort", "class", "class", "health", "tab").more();
    public static final Setting<String> LOW_ALERT = Setting.choice("dungeons.teammates.low_alert", "healer", "healer", "always", "off");
    public static final Setting<Long> LOW_PERCENT = Setting.wholeNumber("dungeons.teammates.low_percent", 35, 5, 90);
    public static final Setting<Long> LOW_COOLDOWN = Setting.wholeNumber("dungeons.teammates.low_cooldown", 8, 2, 60).more();
    public static final Setting<Boolean> LOW_SOUND = Setting.toggle("dungeons.teammates.low_sound", false).more()
            .onlyIfNot(LOW_ALERT, "off");
    public static final Setting<Boolean> DEATH_ALERT = Setting.toggle("dungeons.teammates.death_alert", false).more();

    static final ValueKey<Long> SIZE = ValueKey.of("dungeon.team_size", Long.class);
    static final ValueKey<Long> ALIVE = ValueKey.of("dungeon.team_alive", Long.class);
    static final ValueKey<Long> DEAD = ValueKey.of("dungeon.team_dead", Long.class);
    static final ValueKey<Long> LOW = ValueKey.of("dungeon.team_low", Long.class);
    static final ValueKey<String> LOWEST = ValueKey.of("dungeon.team_lowest", String.class);
    static final ValueKey<Long> LOWEST_PERCENT = ValueKey.of("dungeon.team_lowest_percent", Long.class);
    static final ValueKey<Long> TEAM_DEATHS = ValueKey.of("dungeon.team_deaths", Long.class);
    static final ValueKey<String> MISSING_CLASSES = ValueKey.of("dungeon.team_missing_classes", String.class);
    /** Percent off ability cooldowns as Mage. Read by the ability cooldowns of the everyday module. */
    static final ValueKey<Long> MAGE_REDUCTION = ValueKey.of("dungeon.team_mage_reduction", Long.class);
    static final ValueKey<String> MY_CLASS = ValueKey.of("dungeon.team_my_class", String.class);

    private TeamSight sight;
    private InstantSource clock;
    private Settings settings;
    private Alerts alerts;
    private Values values;
    private ValuePublisher<TeamCard> card;

    @Override
    public void activate(FeatureContext context) {
        TeamReading.READING.join(context);
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        values = context.service(Values.class);
        card = context.own(values.publish(TeamCard.KEY));
        context.own(context.service(Hud.class).add(TeamCard.widget()));
        sight = new TeamSight(context);
        for (var setting : List.of(HUD, CHIPS, LEVELS, METERS, SHOW_SELF, DEATH_TIMER, DEATHS, CLASS_HINT,
                OUTLINE, DISTANCE, SORT)) {
            context.own(settings.onChange(setting, ignored -> draw()));
        }
        context.own(values.observe(TeamReading.NEWS, next -> {
            draw();
            next.ifPresent(news -> news.changes().forEach(this::say));
        }));
        draw();
    }

    private void draw() {
        var news = values.get(TeamReading.NEWS).orElse(null);
        var team = news == null ? List.<TeamBook.Mate>of()
                : values.get(MapMarks.ROSTER).map(MapMarks.Roster::mates).orElse(List.of());
        var mates = TeamBook.sorted(team, TeamBook.Sort.valueOf(settings.get(SORT).toUpperCase(Locale.ROOT)));
        sight.look(mates);
        // Alone there is no team to look after.
        if (mates.stream().allMatch(TeamBook.Mate::self) || !settings.get(HUD)) card.clear();
        else card.set(TeamCard.snapshot(mates, news.book(), news.started(), settings, clock.millis()));
    }

    private void say(Change change) {
        var m = change.mate();
        if (change instanceof TeamBook.Low) {
            String mode = settings.get(LOW_ALERT);
            boolean healer = values.get(MY_CLASS).filter(DungeonClass.HEALER.id::equals).isPresent();
            if (!m.self() && (mode.equals("always") || mode.equals("healer") && healer)) {
                alerts.urgent(m.name() + " low · " + m.percent().orElseThrow() + "%", 2);
                if (settings.get(LOW_SOUND)) alerts.sound(Alerts.Sound.PING);
            }
        } else if (change instanceof TeamBook.Died && settings.get(DEATH_ALERT)) {
            alerts.urgent(m.name() + " died" + m.cls().map(c -> " · " + c.display).orElse(""), 2);
        }
    }
}
