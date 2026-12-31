package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Counts the player's own kills. Only the player's own rare drop line ends a streak. */
@RegisterFeature(id = "combat.zealots", islands = {"combat_3"})
public final class Zealots implements Feature {
    private HelmetDrops helmet;
    static final Id TRACKER = Id.of("zealots");
    public static final Setting<Boolean> COUNT_BRUISERS = Setting.toggle("combat.zealots.count_bruisers", true);
    public static final Setting<Boolean> SPAWN_ALERT = Setting.toggle("combat.zealots.spawn_alert", true);
    /** The Special Zealot, drawn only while nothing stands in front of it. */
    public static final Setting<Boolean> SPECIAL_BOX = Setting.toggle("combat.zealots.special_box", true);
    public static final Setting<Boolean> SPECIAL_LINE = Setting.toggle("combat.zealots.special_line", true);
    public static final Setting<Boolean> CHEST_BOX = Setting.toggle("combat.zealots.chest_box", false);
    public static final Setting<Boolean> PLAIN_BOX = Setting.toggle("combat.zealots.plain_box", false);
    public static final Setting<String> SPECIAL_COLOR = Setting.color("combat.zealots.special_color", "FFFF5555");
    public static final Setting<String> CHEST_COLOR = Setting.color("combat.zealots.chest_color", "FF55FF55").onlyIf(CHEST_BOX);
    public static final Setting<String> PLAIN_COLOR = Setting.color("combat.zealots.plain_color", "FF55FFFF").onlyIf(PLAIN_BOX);
    public static final ValueKey<Long> KILLS = ValueKey.of("zealots.kills", Long.class);
    public static final ValueKey<Long> SINCE = ValueKey.of("zealots.since_eye", Long.class);
    public static final ValueKey<Long> EYES = ValueKey.of("zealots.eyes", Long.class);
    public static final ValueKey<Double> KPH = ValueKey.of("zealots.kills_per_hour", Double.class);
    public static final ValueKey<Double> EPH = ValueKey.of("zealots.eyes_per_hour", Double.class);
    public static final ValueKey<Double> AVERAGE = ValueKey.of("zealots.kills_per_eye", Double.class);

    /** The most kills until a Special Zealot is certain. */
    public static final ValueKey<Long> LEFT = ValueKey.of("zealots.special_left", Long.class);
    /** Mean kills remaining at the plain Zealot rate, rounded to whole kills. */
    public static final ValueKey<Long> EXPECTED = ValueKey.of("zealots.special_average_left", Long.class);
    private static final double CHANCE = 1.0 / 420;

    /**
     * After 400 Zealots and Bruisers without a Special Zealot the next kill brings one
     * (docs/game/guides/dragons-and-the-end.md; the game's own count is in /pity).
     */
    static final int CERTAIN = 401;

    /** Source: Skyblocker TheEnd.java; OBSERVED */
    static final TextPattern SPAWN = TextPattern.anchored("chat.combat.special_zealot", "spawned nearby",
            "\\s*A special Zealot has spawned nearby!\\s*", "A special Zealot has spawned nearby!");
    /**
     * Source: no reference; UNVERIFIED. No reference mod reads the Summoning Eye drop line (Skyblocker
     * TheEnd.java counts an eye on the special spawn line instead); the Magic Find suffix variants
     * (with or without %, icon or stripped icon) follow SkyHanni GhostTracker.kt and RareDropMessages.kt.
     */
    static final TextPattern DROP = TextPattern.anchored("chat.combat.summoning_eye", "Summoning Eye",
            "\\s*RARE DROP! (?:Summoning Eye|\\(Summoning Eye\\))(?: \\(\\+[\\d,]+%? *(?:[✯\uE01A] *)?Magic Find\\))?\\s*",
            "RARE DROP! Summoning Eye", "RARE DROP! (Summoning Eye) (+120% ✯ Magic Find)",
            "RARE DROP! Summoning Eye (+208 ✯ Magic Find)", "RARE DROP! Summoning Eye (+183\uE01A Magic Find)", "RARE DROP! Summoning Eye (+183 Magic Find)",
            "RARE DROP! Summoning Eye (+210%  Magic Find)");
    /** Source: Skyblocker EndStatsBestiaryUpdater.java; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.combat.zealots", "The End ➜ Zealots?", "The End ➜ Zealot");
    /** Source: Skyblocker EndStatsBestiaryUpdater.java; OBSERVED */
    static final TextPattern COUNT = TextPattern.of("menu.combat.zealot_kills",
            "Kills: (?<kills>\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3})", "Kills: 12,345");
    /** Source: no reference; UNVERIFIED (no reference mod tells Bruisers apart by name; SkyHanni MobHighlight.kt uses max health) */
    static final TextPattern BRUISER = TextPattern.of("mob.combat.zealot_bruiser",
            "(?i).*\\bZealot Bruisera?\\b.*", "Zealot Bruiser", "aCorrupted Zealot Bruisera");
    /** Source: no reference; UNVERIFIED (the name is in the spawn line that Skyblocker TheEnd.java reads) */
    static final TextPattern SPECIAL = TextPattern.of("mob.combat.special_zealot",
            "(?i).*\\bSpecial Zealota?\\b.*", "Special Zealot");
    // A corrupted mob's name stands between two marks that read as the letter a (SpecialPatterns.CORRUPTED).
    /** Source: Skyblocker TheEnd.java (any name tag containing "zealot", Bruisers included); OBSERVED */
    static final TextPattern NAME = TextPattern.of("mob.combat.zealot", "(?i).*\\bZealota?\\b.*",
            "[Lv55] Zealot 13,000❤", "Special Zealot", "Zealot Bruiser", "aCorrupted Zealota");

    @Override
    public void activate(FeatureContext context) {
        Tracker tracker = context.service(Trackers.class).tracker(TRACKER);
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        ChatPatterns chat = context.service(ChatPatterns.class);
        Triggers triggers = context.service(Triggers.class);
        Alerts alerts = context.service(Alerts.class);
        var kills = context.own(values.publish(KILLS));
        var eyes = context.own(values.publish(EYES));
        var since = context.own(values.publish(SINCE));
        var left = context.own(values.publish(LEFT));
        var expected = context.own(values.publish(EXPECTED));
        var kph = context.own(values.publish(KPH));
        var eph = context.own(values.publish(EPH));
        var average = context.own(values.publish(AVERAGE));
        Runnable refresh = () -> {
            double count = tracker.total("kills");
            double drops = tracker.total("eyes");
            kills.set(Math.round(count));
            eyes.set(Math.round(drops));
            since.set(Math.round(tracker.total("since_eye")));
            // Kills we did not see only make it sooner. Past the limit a spawn line was missed.
            long more = CERTAIN - Math.round(tracker.total("since_special"));
            if (more > 0) {
                left.set(more);
                expected.set(meanKills(more));
            } else {
                left.clear();
                expected.clear();
            }
            kph.set(tracker.perHour("kills"));
            eph.set(tracker.perHour("eyes"));
            if (drops > 0) {
                average.set(count / drops);
            } else {
                average.clear();
            }
        };
        refresh.run();
        context.scheduler().every(20, refresh);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> refresh.run()));
        Mobs mobs = context.service(Mobs.class);
        context.own(mobs.need());
        context.own(mobs.watchCarried(ZealotMarks.BLOCKS));
        var marks = context.own(context.service(WorldShapes.class).add(List.of()));
        context.on(MobsUpdated.class, e -> marks.set(ZealotMarks.read(mobs, settings)));
        context.on(KillCredited.class, kill -> {
            var death = kill.death();
            if (!zealot(death)) return;
            if (death.lines().stream().noneMatch(Zealots::special) && !special(death.name())) {
                tracker.add("since_special", 1);
            }
            if (!counts(death, settings)) {
                refresh.run();
                return;
            }
            tracker.count("kills", 1);
            tracker.add("since_eye", 1);
            refresh.run();
        });
        context.own(chat.on(context.featureId(), SPAWN, match -> {
            tracker.count("specials_spawned", 1);
            tracker.replace("since_special", 0);
            refresh.run();
            triggers.fire(Id.of("zealots.special_spawned"), Map.of());
            if (settings.get(SPAWN_ALERT)) {
                alerts.toast("Special Zealot", "Nearby", 4);
                alerts.sound(Alerts.Sound.RARE);
            }
        }));
        context.own(chat.on(context.featureId(), DROP, match -> helmet.offer("Summoning Eye", settled -> {
            long count = settled.outcome().count(1);
            if (count == 0) return;
            long streak = Math.round(tracker.total("since_eye"));
            tracker.count("eyes", count);
            tracker.replace("since_eye", 0);
            refresh.run();
            triggers.fire(Id.of("zealots.eye_dropped"), Map.of("kills_since_previous", streak, "count", count));
        })));
        context.on(MenuChanged.class, e -> e.menu().ifPresent(menu -> bestiary(menu, tracker)));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.zealots").hiddenByDefault()
                .name("hud.combat.zealots")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.TOP_RIGHT, Anchor.BOTTOM_RIGHT, -8, -8, 1f))
                .content(Zealots::content).activity(KILLS, EYES)
                .preview(SINCE, 315L).preview(LEFT, 86L).preview(EXPECTED, meanKills(86))
                .preview(KILLS, 777L).preview(EYES, 3L)
                .preview(KPH, 840.0).preview(EPH, 3.2).preview(AVERAGE, 259.0).build()));
        helmet = HelmetDrops.open(context);
    }

    private static long meanKills(long remaining) {
        // Sum the chances of needing each kill up to and including the guaranteed one.
        return Math.round((1 - Math.pow(1 - CHANCE, remaining)) / CHANCE);
    }

    private static boolean zealot(MobDied death) {
        return NAME.compiled().matcher(death.name()).matches()
                || death.lines().stream().anyMatch(NAME.compiled().asMatchPredicate());
    }

    private static boolean counts(MobDied death, Settings settings) {
        return settings.get(COUNT_BRUISERS)
                || !bruiser(death.name()) && death.lines().stream().noneMatch(Zealots::bruiser);
    }

    /** Your own Zealot kills, for the End fights: they count them also with the Zealot card off. */
    static void onKill(FeatureContext context, Runnable killed) {
        var settings = context.service(Settings.class);
        context.own(context.service(Mobs.class).need());
        context.on(KillCredited.class, kill -> {
            if (zealot(kill.death()) && counts(kill.death(), settings)) killed.run();
        });
    }

    private static boolean special(String line) {
        return SPECIAL.compiled().matcher(line).matches();
    }

    private static boolean bruiser(String line) {
        return BRUISER.compiled().matcher(line).matches();
    }

    private static void bestiary(Menu menu, Tracker tracker) {
        if (!TITLE.compiled().matcher(menu.title()).matches()) {
            return;
        }
        for (MenuItem item : menu.items()) {
            // Only the summary. Other icons include separate Special Zealot kills.
            if (item.slot() == 4) {
                for (String line : item.lore()) {
                    var match = COUNT.compiled().matcher(line.strip());
                    if (match.matches()) {
                        tracker.replace("bestiary_kills", Long.parseLong(match.group("kills").replace(",", "")));
                        return;
                    }
                }
            }
        }
    }

    static Element content(ValueReader values) {
        long streak = values.get(SINCE).orElse(0L);
        long hourly = Math.round(values.get(KPH).orElse(0.0));
        double eyes = values.get(EPH).orElse(0.0);
        return Ui.card(
                Ui.keyRow("Since last eye", streak + (streak == 1 ? " kill" : " kills")),
                values.get(LEFT).flatMap(max -> values.get(EXPECTED).map(mean ->
                        Ui.row("Special Zealot", max == 1 ? "next kill" : mean + " kills avg, " + max + " max")))
                        .orElse(Element.EMPTY),
                hourly > 0 ? Ui.row("Zealots/h", Long.toString(hourly)) : Element.EMPTY,
                Ui.row("Eyes found", values.get(EYES).orElse(0L)
                        + Ui.perHour(eyes, String.format(Locale.ROOT, "%.1f", eyes))),
                values.get(AVERAGE).map(n -> Ui.row("Avg kills/eye", Long.toString(Math.round(n)))).orElse(Element.EMPTY));
    }
}
