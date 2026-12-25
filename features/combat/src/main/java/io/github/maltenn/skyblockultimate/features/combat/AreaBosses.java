package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

@RegisterFeature(id = "combat.area_bosses", islands = {"combat_1", "combat_3"})
public final class AreaBosses implements Feature {
    public static final Setting<Boolean> TITLE = Setting.toggle("combat.area_bosses.title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle("combat.area_bosses.sound", false);
    public static final Setting<Boolean> CHAT = Setting.toggle("combat.area_bosses.chat", false);
    public static final Setting<Long> REMIND = Setting.wholeNumber("combat.area_bosses.remind_seconds", 30, 0, 300);
    public static final Setting<Boolean> BROODMOTHER = Setting.toggle("combat.area_bosses.broodmother", true);
    public static final Setting<Boolean> PROTECTOR = Setting.toggle("combat.area_bosses.protector", true);
    public static final Setting<Boolean> DRAGON = Setting.toggle("combat.area_bosses.dragon", true);
    public static final Setting<Boolean> ARACHNE = Setting.toggle("combat.area_bosses.arachne", true);

    public static final ValueKey<String> BROOD_STAGE = ValueKey.of("area_boss.broodmother_stage", String.class);
    public static final ValueKey<Long> LATEST = ValueKey.of("area_boss.broodmother_seconds", Long.class);
    public static final ValueKey<Long> EARLIEST = ValueKey.of("area_boss.broodmother_earliest_seconds", Long.class);
    public static final ValueKey<String> PROTECTOR_STAGE = ValueKey.of("area_boss.protector_stage", String.class);
    public static final ValueKey<Long> EYES = ValueKey.of("area_boss.dragon_eyes", Long.class);
    public static final ValueKey<String> KIND = ValueKey.of("area_boss.dragon_kind", String.class);
    public static final ValueKey<String> DRAGON_STATE = ValueKey.of("area_boss.dragon_state", String.class);
    public static final ValueKey<Long> ARACHNE_SECONDS = ValueKey.of("area_boss.arachne_seconds", Long.class);
    public static final ValueKey<String> ARACHNE_STATE = ValueKey.of("area_boss.arachne_state", String.class);
    public static final ValueKey<String> NEXT = ValueKey.of("area_boss.next", String.class);

    /** Source: recording 2026-12-17 (Awakening, Imminent, Alive!), SkyHanni SpidersDenApi.kt; VERIFIED */
    static final TextPattern BROOD_TAB = TextPattern.of("tab.combat.broodmother",
            "(?:Broodmother: *)?(?<stage>Slain|Dormant|Soon|Awakening|Imminent|Alive)!?",
            "Broodmother: Soon", "Broodmother: Awakening", "Broodmother: Alive!");
    /**
     * Source: no reference; UNVERIFIED. The words come from the wiki (docs/game/combat-slayers.md).
     * The words seen live are in {@link ProtectorPatterns#PHASE}.
     */
    static final TextPattern PROTECTOR_TAB = TextPattern.of("tab.combat.protector",
            "(?:Protector: *)?(?:Stage:? *)?(?<stage>[1-5]|Imminent|Awakening|Summoned|Alive)(?:/5)?!?",
            "Stage: 3", "Protector: Imminent", "Summoned");
    /** Source: SkyHanni TabWidget.kt (EYES_PLACED alternatives); OBSERVED */
    static final TextPattern EGG_STATE = TextPattern.of("tab.combat.dragon_state",
            "(?<alive>Dragon spawned!)|Egg respawning!", "Dragon spawned!", "Egg respawning!");
    /** Source: recording 2026-12-17; VERIFIED */
    static final TextPattern EYES_TAB = TextPattern.of("tab.combat.dragon_eyes",
            "(?:Eyes placed: *)?(?<eyes>[0-8])(?:/8)?", "Eyes placed: 6/8");
    private static final String TYPE = "(?<kind>Strong|Wise|Old|Protector|Unstable|Young|Superior)";
    /** Source: SkyHanni TabWidget.kt (DRAGON, "Dragon: (Type)"); OBSERVED. The unbracketed and Alive forms are extra variants. */
    static final TextPattern DRAGON_TAB = TextPattern.of("tab.combat.dragon",
            "(?:Dragon: *)?(?:Alive!?|(?=\\([^()]+\\)|[^()]+$)\\(?" + TYPE
                    + "(?: Dragon)?\\)?(?: Alive!?)?)",
            "Dragon: Alive!", "Dragon: Wise Dragon", "Dragon: (Wise)");
    private static final String PLAYER = "(?:\\[[^\\]]{1,16}] )*[\\w]{1,22}";
    /** Source: SkyHanni DragonFeatures.kt; OBSERVED */
    static final TextPattern EYE = TextPattern.anchored("chat.combat.dragon_eye_placed", "placed a Summoning Eye",
            "\\s*☬ " + PLAYER + " placed a Summoning Eye! (?:Brace yourselves! (?=\\(8/8\\)))?\\((?<eyes>[1-8])/8\\)\\s*",
            "☬ You placed a Summoning Eye! (2/8)", "☬ You placed a Summoning Eye! Brace yourselves! (8/8)",
            "☬ Alex placed a Summoning Eye! (6/8)");
    /** Source: SkyHanni DragonFeatures.kt; OBSERVED */
    static final TextPattern EGG = TextPattern.anchored("chat.combat.dragon_egg", "Dragon Egg",
            "\\s*☬ The Dragon Egg has spawned!\\s*", "☬ The Dragon Egg has spawned!");
    /** Source: SkyHanni DragonFeatures.kt; OBSERVED */
    static final TextPattern SPAWN = TextPattern.anchored("chat.combat.dragon_spawned", "Dragon has spawned",
            "\\s*☬ The " + TYPE + " Dragon has spawned!\\s*", "☬ The Strong Dragon has spawned!", "☬ The Protector Dragon has spawned!",
            "☬ The Young Dragon has spawned!", "☬ The Old Dragon has spawned!");
    /** Source: SkyHanni DragonFeatures.kt; OBSERVED */
    static final TextPattern DOWN = TextPattern.anchored("chat.combat.dragon_down", "DRAGON DOWN!",
            "\\s*(?:STRONG|WISE|OLD|PROTECTOR|UNSTABLE|YOUNG|SUPERIOR) DRAGON DOWN!\\s*", "STRONG DRAGON DOWN!", "                      PROTECTOR DRAGON DOWN!", "                           OLD DRAGON DOWN!");
    private static final String SUMMONER = "\\s*(?:[☬☄☠] )?(?:\\[[^\\]]{1,16}] )*(?<player>\\w{1,22}) placed an? Arachne";
    /**
     * Source: SkyHanni ArachneChatMessageHider.kt; OBSERVED. Theirs accepts any count, but its only
     * example is 4/4: the lines for 1/4 to 3/4 are ours. Only {@link #awakens} lines summon her.
     */
    static final TextPattern CALLING = TextPattern.anchored("chat.combat.arachne_calling", "placed",
            "(?i)" + SUMMONER + "'s Calling!(?=(?:.*\\((?<count>[1-4])/4\\))?)"
                    + "(?: \\([1-4]/4\\)(?: Something is awakening!)?| Something is awakening!(?: \\([1-4]/4\\))?)\\s*",
            "☄ littlegremlins placed an Arachne's Calling! Something is awakening! (4/4)",
            "☄ littlegremlins placed an arachne's calling! something is awakening! (4/4)",
            "Alex placed an Arachne's Calling! Something is awakening!",
            "☄ littlegremlins placed an Arachne's Calling! Something is awakening! (1/4)",
            "☄ littlegremlins placed an Arachne's Calling! (3/4)");
    /** Source: recording 2026-12-17 (not committed), SkyHanni ArachneChatMessageHider.kt; VERIFIED */
    static final TextPattern CRYSTAL = TextPattern.anchored("chat.combat.arachne_crystal", "placed",
            "(?i)" + SUMMONER + " Crystal! Something is awakening!\\s*", "☄ SultanHakeem placed an Arachne Crystal! Something is awakening!",
            "☄ littlegremlins placed an arachne crystal! something is awakening!",
            "Alex placed an Arachne Crystal! Something is awakening!");
    /** Source: recording 2026-12-17 (not committed), SkyHanni ArachneChatMessageHider.kt; VERIFIED */
    static final TextPattern BOSS = TextPattern.anchored("chat.combat.arachne_spawned", "[BOSS] Arachne:",
            "\\s*\\[BOSS] Arachne:.*", "[BOSS] Arachne: Can you compete with this!",
            "[BOSS] Arachne: The Era of Spiders begins now.", "[BOSS] Arachne: Ahhhh...A Calling...",
            "[BOSS] Arachne: A befitting welcome!", "[BOSS] Arachne: With your sacrifice.");
    /** Source: recording 2026-12-17 (not committed), SkyHanni ArachneChatMessageHider.kt; VERIFIED */
    static final TextPattern DEAD = TextPattern.anchored("chat.combat.arachne_down", "ARACHNE DOWN!",
            "\\s*ARACHNE DOWN!\\s*", "ARACHNE DOWN!", "                              ARACHNE DOWN!");

    /** Four Callings summon her. The first three only count up. */
    static boolean awakens(TextMatch calling) {
        String count = calling.group("count");
        return count == null || count.equals("4");
    }

    private static final Set<String> TAB_ISLANDS = Set.of("combat_1", "combat_3");
    private static final Told TOLD = new Told(Duration.ofMinutes(5));
    private Told.News news;
    private BossClock clock = new BossClock();
    private final AreaTab areaTab = new AreaTab();
    private InstantSource time;
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private Alerts alerts;
    private OneVoice voice;
    private Scheduler scheduler;
    private final List<Consumer<Instant>> publishers = new ArrayList<>();

    @Override
    public void activate(FeatureContext context) {
        news = TOLD.open(context);
        time = context.service(InstantSource.class);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        scheduler = context.scheduler();
        publish(context, BROOD_STAGE, now -> clock.broodStage());
        var earliest = context.own(values.publish(EARLIEST));
        var latest = context.own(values.publish(LATEST));
        publishers.add(now -> {
            var window = clock.window(now);
            if (window == null) {
                earliest.clear();
                latest.clear();
            } else {
                earliest.set(window.earliest());
                latest.set(window.latest());
            }
        });
        publish(context, PROTECTOR_STAGE, now -> clock.protectorStage());
        publish(context, DRAGON_STATE, now -> clock.dragonState());
        publish(context, KIND, now -> clock.dragonState() == null ? null : clock.kind());
        publish(context, EYES, now -> clock.dragonState() == null ? null : clock.eyes());
        publish(context, ARACHNE_STATE, now -> clock.arachneState());
        publish(context, ARACHNE_SECONDS, now -> clock.arachneSeconds(now));
        publish(context, NEXT, now -> clock.next(now));
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.ISLAND)) {
            context.own(values.observe(key, ignored -> restart()));
        }
        WarpMemory.onProfile(context, () -> { }, this::restart);
        context.scheduler().every(20, () -> update(now -> clock.tick(now, settings.get(REMIND))));
        context.on(TabWidgetChanged.class, event -> event.widget().ifPresent(this::areaTab));
        context.service(SkyblockState.class).tabList().widgets().forEach(this::areaTab);
        listen(context, "combat_3", EYE, (match, now) -> clock.eyes(match.number("eyes")));
        listen(context, "combat_3", EGG, (match, now) -> clock.eyes(8));
        listen(context, "combat_3", SPAWN, (match, now) -> clock.dragonSpawn(match.group("kind"), now, false));
        listen(context, "combat_3", DOWN, (match, now) -> clock.dragonDown(now));
        listen(context, "combat_1", CALLING, (match, now) -> awakens(match) ? clock.summon(false, now) : null);
        listen(context, "combat_1", CRYSTAL, (match, now) -> clock.summon(true, now));
        // Her awakening lines belong to the summoning. The countdown still runs, she is not here yet.
        listen(context, "combat_1", BOSS, (match, now) -> {
            if (ArachnePatterns.outsideFight(match.text())
                    || ArachnePatterns.BORED.compiled().matcher(match.text()).matches()) return null;
            Long left = clock.arachneSeconds(now);
            boolean waiting = left != null && left > 0;
            return waiting && !ArachnePatterns.START.compiled().matcher(match.text()).matches()
                    ? null : clock.arachneSpawn(now);
        });
        listen(context, "combat_1", ArachnePatterns.BORED, (match, now) -> clock.arachneGone());
        listen(context, "combat_1", DEAD, (match, now) -> clock.arachneDown(now));
        hud(context);
    }

    private void restart() {
        areaTab.forget();
        clock = new BossClock();
        update(now -> null);
    }

    private <T> void publish(FeatureContext context, ValueKey<T> key, Function<Instant, T> read) {
        var publisher = context.own(values.publish(key));
        publishers.add(now -> {
            T value = read.apply(now);
            if (value == null) publisher.clear();
            else publisher.set(value);
        });
    }

    private void listen(FeatureContext context, String island, TextPattern pattern,
            BiFunction<TextMatch, Instant, BossClock.Change> change) {
        context.own(context.service(ChatPatterns.class).on(context.featureId(), pattern, match -> {
            if (island.equals(values.get(SkyblockValues.ISLAND).orElse(""))) {
                update(now -> change.apply(match, now));
            }
        }));
    }

    private void areaTab(TabWidget widget) {
        if (TAB_ISLANDS.contains(values.get(SkyblockValues.ISLAND).orElse(""))) areaTab.read(widget, this::tab);
    }

    private void tab(TabWidget widget) {
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        if (island.equals("combat_3")) {
            var state = EGG_STATE.compiled().matcher(widget.header());
            if (state.matches()) {
                update(now -> state.group("alive") != null ? clock.dragonSpawn("", now, true) : eggs(now));
                return;
            }
        }
        if (widget.name().equals("Protector") && island.equals("combat_3")) {
            var phase = ProtectorPatterns.PHASE.compiled().matcher(widget.header());
            if (phase.matches()) {
                update(now -> clock.protector(phase.group("phase"), now));
                return;
            }
        }
        TextPattern pattern = switch (widget.name()) {
            case "Broodmother" -> island.equals("combat_1") ? BROOD_TAB : null;
            case "Protector" -> island.equals("combat_3") ? PROTECTOR_TAB : null;
            case "Eyes placed" -> island.equals("combat_3") ? EYES_TAB : null;
            case "Dragon" -> island.equals("combat_3") ? DRAGON_TAB : null;
            default -> null;
        };
        if (pattern == null) return;
        var match = pattern.compiled().matcher(widget.header());
        if (!match.matches()) {
            var lines = widget.lines().iterator();
            do {
                if (!lines.hasNext()) return;
                match.reset(lines.next());
            } while (!match.matches());
        }
        update(now -> switch (widget.name()) {
            case "Broodmother" -> clock.brood(match.group("stage"), now, settings.get(REMIND));
            case "Protector" -> clock.protector(match.group("stage"), now);
            case "Eyes placed" -> clock.eyes(Long.parseLong(match.group("eyes")));
            default -> clock.dragonSpawn(match.group("kind") == null ? "" : match.group("kind"), now, true);
        });
    }

    /** An egg found on arrival is no kill. */
    private BossClock.Change eggs(Instant now) {
        boolean first = clock.dragonState() == null;
        var change = clock.dragonDown(now);
        return first ? null : change;
    }

    private void update(Function<Instant, BossClock.Change> signal) {
        Instant now = time.instant();
        var change = signal.apply(now);
        publishers.forEach(p -> p.accept(now));
        if (change == null) return;
        String boss = change.boss();
        String warning = values.get(SkyblockValues.SERVER).orElse("") + " " + boss;
        if (change.edge() != BossClock.Edge.SPAWNING) news.over(warning);
        else if (news.again(warning)) return;
        switch (change.edge()) {
            case KILLED -> {
                triggers.fire(Id.of("area_boss.killed"), Map.of("boss", boss, "seconds_alive", change.seconds()));
                return;
            }
            case SPAWNING -> triggers.fire(Id.of("area_boss.spawning"),
                    Map.of("boss", boss, "seconds", change.seconds()));
            case SPAWNED -> triggers.fire(Id.of("area_boss.spawned"), boss.equals(BossClock.DRAGON)
                    ? Map.of("boss", boss, "kind", clock.kind()) : Map.of("boss", boss));
        }
        if (!display().shows(boss)) return;
        boolean soon = change.edge() == BossClock.Edge.SPAWNING;
        // The measured window owns the warning. Keep the rule edge above.
        if (soon && boss.equals(BossClock.BROOD) && values.get(Broodmother.LATEST).isPresent()) return;
        // "Protector" alone is also the name of a dragon.
        String name = boss.equals(BossClock.PROTECTOR) ? "End Stone Protector" : boss;
        String text = name + (soon ? " soon" : " spawned");
        if (settings.get(TITLE)) alerts.title(text, soon ? 2 : 3);
        else if (soon || !boss.equals(BossClock.DRAGON) || !superiorTitle()) {
            // This comes from the tab list, up to seconds apart from the chat line. The End Stone Protector's own
            // line also says where.
            if (soon && boss.equals(BossClock.PROTECTOR)) {
                scheduler.after(20, () -> {
                    if (!voice.told(OneVoice.PROTECTOR_SOON, Duration.ofMinutes(1))) alerts.line(text, 4);
                });
            } else alerts.line(text, 4);
        }
        if (settings.get(SOUND)) alerts.sound(soon ? Alerts.Sound.WARNING : Alerts.Sound.MOB);
        if (soon && settings.get(CHAT)) {
            alerts.chat(name + (change.seconds() > 0 ? " spawns within " + duration(change.seconds()) : " spawns soon"));
        }
    }

    /** Superior Dragon runs and says this one with its own title. */
    private boolean superiorTitle() {
        return clock.kind().equals("Superior") && settings.get(SuperiorDragon.TITLE)
                && values.get(SuperiorDragon.SEEN_TOTAL).isPresent();
    }

    // The HUD caches content by the values it reads. Keep display changes independent of rule data.
    private record Display(boolean brood, boolean protector, boolean dragon, boolean arachne, long remind) {
        boolean shows(String boss) {
            return switch (boss) {
                case BossClock.BROOD -> brood;
                case BossClock.PROTECTOR -> protector;
                case BossClock.DRAGON -> dragon;
                case BossClock.ARACHNE -> arachne;
                default -> false;
            };
        }
    }
    private static final ValueKey<Display> DISPLAY = ValueKey.of("combat.area_bosses.display", Display.class);

    private Display display() {
        return new Display(settings.get(BROODMOTHER), settings.get(PROTECTOR), settings.get(DRAGON),
                settings.get(ARACHNE), settings.get(REMIND));
    }

    private void hud(FeatureContext context) {
        var options = context.own(values.publish(DISPLAY));
        options.set(display());
        for (var toggle : List.of(BROODMOTHER, PROTECTOR, DRAGON, ARACHNE)) {
            context.own(settings.onChange(toggle, ignored -> options.set(display())));
        }
        context.own(settings.onChange(REMIND, ignored -> options.set(display())));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.area_bosses").hiddenByDefault()
                .name("hud.combat.area_bosses")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.TOP_RIGHT, Anchor.BOTTOM_RIGHT, -8, -8, 1f))
                .content(AreaBosses::content).activity(BROOD_STAGE, PROTECTOR_STAGE, DRAGON_STATE, ARACHNE_STATE)
                .preview(BROOD_STAGE, "soon").preview(LATEST, 90L).preview(EARLIEST, 60L).build()));
    }

    private static String duration(long seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    static Element content(ValueReader values) {
        Display show = values.get(DISPLAY).orElse(new Display(true, true, true, true, 30));
        List<Element> rows = new ArrayList<>(2);
        if (show.brood) values.get(Broodmother.STAGE).or(() -> values.get(BROOD_STAGE)).ifPresent(stage -> {
            if (stage.equals("alive")) {
                rows.add(Ui.row("Broodmother", "Alive" + Broodmother.health(
                        values.get(Broodmother.HP), values.get(Broodmother.MAX_HP)), Tone.DANGER));
            } else {
                var measured = values.get(Broodmother.LATEST);
                long latest = measured.or(() -> values.get(LATEST)).orElse(0L);
                long earliest = values.get(measured.isPresent() ? Broodmother.EARLIEST : EARLIEST).orElse(0L);
                String window = Broodmother.range(new BroodCycle.Window(earliest, latest,
                        values.get(Broodmother.PRECISE).orElse(false)));
                rows.add(Ui.row("Broodmother", "in " + window,
                        stage.equals("imminent") || latest <= show.remind ? Tone.WARNING : Tone.NEUTRAL));
            }
        });
        if (show.arachne) values.get(ARACHNE_STATE).ifPresent(state -> rows.add(switch (state) {
            case "summoning" -> Ui.row("Arachne", "in ~" + duration(values.get(ARACHNE_SECONDS).orElse(0L)), Tone.WARNING);
            case "alive" -> Ui.row("Arachne", "Alive", Tone.DANGER);
            default -> Ui.row("Arachne", "Down", Tone.NEUTRAL);
        }));
        if (show.protector) values.get(PROTECTOR_STAGE).filter(stage -> !stage.equals("0")).ifPresent(stage -> {
            String location = values.get(EndProtector.LOCATION).map(label -> " · " + label).orElse("");
            rows.add(switch (stage) {
                case "alive" -> Ui.row("Protector", "Alive" + location, Tone.DANGER);
                case "imminent" -> Ui.row("Protector", "Imminent" + location, Tone.WARNING);
                default -> Ui.row("Protector", "Stage " + stage + "/5" + location, Tone.NEUTRAL);
            });
        });
        long eyes = values.get(EYES).orElse(0L);
        if (show.dragon && (eyes > 0 || ("combat_3".equals(values.get(SkyblockValues.ISLAND).orElse(""))
                && "Dragon's Nest".equals(values.get(SkyblockValues.AREA).orElse(""))))) {
            rows.add(switch (values.get(DRAGON_STATE).orElse("waiting")) {
                case "alive" -> Ui.row("Dragon", values.get(KIND).filter(k -> !k.isEmpty()).orElse("Alive"), Tone.DANGER);
                case "down" -> Ui.row("Dragon", "Down", Tone.NEUTRAL);
                default -> Ui.row("Dragon", eyes + "/8 eyes", eyes == 8 ? Tone.WARNING : Tone.NEUTRAL);
            });
        }
        return rows.isEmpty() ? Element.EMPTY : Ui.card("Bosses", rows.toArray(Element[]::new));
    }
}
