package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.FightRecords.time;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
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
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.features.combat.FightClock.Fight;
import io.github.maltenn.skyblockultimate.features.combat.FightRecords.Kind;
import io.github.maltenn.skyblockultimate.features.combat.FightRecords.Outcome;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongFunction;

@RegisterFeature(id = "combat.slayer_best")
public final class SlayerBest implements Feature {
    static final Id TRACKER = Id.of("slayer_best");
    private static final String PREFIX = "combat.slayer_best.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> POPUP = Setting.toggle(PREFIX + "popup", true);
    public static final Setting<Boolean> MENU = Setting.toggle(PREFIX + "menu", true);
    public static final Setting<Boolean> ANNOUNCE = Setting.toggle(PREFIX + "announce", false);
    public static final Setting<Boolean> ANNOUNCE_FIRST = Setting.toggle(PREFIX + "announce_first", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> PACE = Setting.toggle(PREFIX + "pace", true).onlyIf(HUD);

    public static final ValueKey<Double> FIGHT_SECONDS = ValueKey.of("slayer.fight_seconds", Double.class);
    public static final ValueKey<Boolean> FIGHT_CLEAN = ValueKey.of("slayer.fight_clean", Boolean.class);
    public static final ValueKey<Double> FIGHT_BEST = ValueKey.of("slayer.fight_best_seconds", Double.class);
    public static final ValueKey<Double> FIGHT_LAST = ValueKey.of("slayer.fight_last_seconds", Double.class);
    public static final ValueKey<Double> FIGHT_DELTA = ValueKey.of("slayer.fight_last_delta", Double.class);
    public static final ValueKey<Boolean> FIGHT_RECORD = ValueKey.of("slayer.fight_record", Boolean.class);
    public static final ValueKey<Double> FIGHT_AVERAGE = ValueKey.of("slayer.fight_average_seconds", Double.class);
    public static final ValueKey<String> FIGHT_RECORDS = ValueKey.of("slayer.fight_records", String.class);
    private static final ValueKey<String> DETAILS = ValueKey.of("combat.slayer_best_details", String.class);
    private static final ValueKey<Boolean> PARTIAL = ValueKey.of("combat.slayer_best_partial", Boolean.class);
    private static final ValueKey<Boolean> RECENT = ValueKey.of("combat.slayer_best_recent", Boolean.class);
    private static final Setting<Boolean> HEADS = Setting.toggle("combat.void_heads.enabled", true);

    /** When the running quest was started, 0 when that was not seen. */
    private static final WarpMemory<AtomicLong> STARTED = new WarpMemory<>(AtomicLong::new, WarpMemory.TRANSFER_MILLIS);
    private AtomicLong quest;
    private final FightClock clock = new FightClock();
    private FightRecords book;
    private Tracker kills;
    private Tracker ledger;
    private Tracker levels;
    private Prices prices;
    private SlayerLevels shownLine;
    private Optional<SlayerTierEstimate> shownEstimate = Optional.empty();
    private Element shownTiers;
    private final TitleMatch bossMenu = new TitleMatch(SlayerLevelMenus.TITLE);
    private InstantSource source;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Values values;
    private Hud hud;
    private Subscription card;
    private Scheduler scheduler;
    private Subscription expiry;
    private Subscription hideResult;
    private ValuePublisher<Double> seconds, best, last, delta, average;
    private ValuePublisher<Boolean> clean, record, partial, recent;
    private ValuePublisher<String> summary, details;
    private Tier current;
    private String lastDetails;
    private boolean waitingForProfile;
    private boolean running;

    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(Mobs.class).need());
        SlayerKills.READING.join(context);
        MagicFind.READING.join(context);
        source = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        hud = context.service(Hud.class);
        scheduler = context.scheduler();
        book = new FightRecords(context.service(Trackers.class).tracker(TRACKER));
        kills = context.service(Trackers.class).tracker(SlayerKills.TRACKER);
        ledger = context.service(Trackers.class).tracker(SlayerTracker.TRACKER);
        levels = context.service(Trackers.class).tracker(SlayerLevel.TRACKER);
        prices = context.service(Prices.class);
        context.on(PricesUpdated.class, ignored -> shownLine = null);
        context.on(MenuChanged.class, event -> {
            if (event.opened() || event.menu().isEmpty()) shownLine = null;
        });
        values = context.service(Values.class);
        quest = STARTED.open(context, fresh -> quest = fresh);
        seconds = context.own(values.publish(FIGHT_SECONDS));
        best = context.own(values.publish(FIGHT_BEST));
        last = context.own(values.publish(FIGHT_LAST));
        delta = context.own(values.publish(FIGHT_DELTA));
        average = context.own(values.publish(FIGHT_AVERAGE));
        clean = context.own(values.publish(FIGHT_CLEAN));
        record = context.own(values.publish(FIGHT_RECORD));
        partial = context.own(values.publish(PARTIAL));
        recent = context.own(values.publish(RECENT));
        summary = context.own(values.publish(FIGHT_RECORDS));
        details = context.own(values.publish(DETAILS));
        summary.set(book.summary());
        context.own(context.service(ModCommands.class).add(context.featureId(), "bosses", new ModCommands.Command() {
            @Override
            public String run(String input) {
                return records(input);
            }

            @Override
            public List<String> suggest(String typed) {
                return book.known().stream().map(tier -> "forget " + tier).toList();
            }
        }));

        context.on(SidebarChanged.class, event -> sidebar(SlayerTracker.quest(event.sidebar())));
        context.on(MobsUpdated.class, this::sighting);
        context.on(MobDied.class, e -> {
            if (running) clock.bossDied(e.id(), source.millis());
        });
        context.own(context.service(MenuPanels.class).add(context.featureId(),
                contents -> contents.menu().isEmpty() ? Element.EMPTY : panel(contents.menu().get())));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SlayerTracker.SLAIN, m -> slain(source.millis())));
        context.own(chat.on(context.featureId(), CocoonPatterns.SLAYER, m -> clock.cocooned(source.millis())));
        context.own(chat.on(context.featureId(), SlayerTracker.FAILED, m -> {
            quest.set(0);
            cancel();
        }));
        context.own(chat.on(context.featureId(), SlayerTracker.STARTED, m -> {
            quest.set(source.millis());
            if (running) cancel();
        }));
        context.on(ProfileChanged.class, e -> profile(values.get(SkyblockValues.PROFILE_ID).isEmpty()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            profile(id.isEmpty());
            // The quest came before the id: the clock starts now, not at the next sidebar change.
            if (id.isPresent()) sidebar(SlayerTracker.quest(context.service(SkyblockState.class).sidebar()));
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> cancel()));
        scheduler.every(4, () -> {
            if (running) update(source.millis());
        });
        // A toggle does not cause a new SidebarChanged event.
        sidebar(SlayerTracker.quest(context.service(SkyblockState.class).sidebar()));
        widget();
        context.own((Subscription) () -> card.close());
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            cancel();
            widget();
        }));
        context.own(settings.onChange(HEADS, ignored -> widget()));
        context.own(settings.onChange(HUD, ignored -> widget()));
        context.own(settings.onChange(PACE, ignored -> widget()));
    }

    /** All records in one line, or one of them forgotten. */
    private String records(String input) {
        if (input.isBlank()) return book.summary().isEmpty() ? "No boss records yet." : "Fastest fights: " + book.summary();
        String[] words = input.strip().toLowerCase(Locale.ROOT).split("\\s+");
        if (words.length == 3 && words[0].equals("forget") && words[2].matches("[1-5]")) {
            for (var line : SlayerLevels.values()) {
                int number = Integer.parseInt(words[2]);
                if (!FightRecords.name(line).equals(words[1]) || number > line.maxTier()) continue;
                var tier = new Tier(line, number);
                String name = line.boss + " " + tier.roman();
                if (!book.forget(tier)) return "No record for " + name + ".";
                summary.set(book.summary());
                if (tier.equals(current)) {
                    best.clear();
                    average.clear();
                }
                return "Forgot the record for " + name + ".";
            }
        }
        throw new IllegalArgumentException("Type a boss and tier: /sbu bosses forget revenant 5");
    }

    private void sidebar(Optional<SlayerTracker.Quest> quest) {
        if (waitingForProfile) return;
        long now = source.millis();
        clock.sidebar(quest, now);
        update(now);
        if (quest.isEmpty() && current != null && expiry == null) {
            expiry = scheduler.after(101, () -> {
                expiry = null;
                update(source.millis());
            });
        } else if (quest.isPresent() && expiry != null) {
            expiry.close();
            expiry = null;
        }
    }

    private void profile(boolean waiting) {
        shownLine = null;
        waitingForProfile = waiting;
        lastDetails = null;
        cancel();
        last.clear();
        delta.clear();
        record.clear();
        partial.clear();
        recent.clear();
        details.clear();
        if (waiting) summary.clear();
        else summary.set(book.summary());
    }

    private void cancel() {
        long now = source.millis();
        clock.failed(now);
        update(now);
    }

    private void sighting(MobsUpdated event) {
        if (current == null) return;
        long now = source.millis();
        if (clock.tier(now) == null) {
            update(now);
            return;
        }
        for (var mob : event.mobs()) {
            if (mob.boss() && mob.ownedByPlayer()) {
                clock.ownBoss(mob.id(), FightPatterns.timer(mob.lines()), now);
                mob.health().ifPresent(health -> clock.health(mob.id(), health, now));
                update(now);
                return;
            }
        }
    }

    private static double seconds(double ms) {
        return Math.round(ms / 100.0) / 10.0;
    }

    private void update(long now) {
        var live = clock.running(now);
        Tier tier = clock.tier(now);
        boolean changed = !Objects.equals(current, tier);
        if (changed) {
            current = tier;
            double usual = tier == null ? 0 : book.average(tier);
            if (usual == 0) average.clear();
            else average.set(seconds(usual));
            if (tier == null) best.clear();
            else book.best(tier).ifPresentOrElse(b -> best.set(seconds(b.millis())), best::clear);
        }
        if (live.isEmpty()) {
            if (!running) return;
            running = false;
            seconds.clear();
            clean.clear();
            if (lastDetails == null) details.clear();
            else details.set(lastDetails);
            return;
        }
        Fight fight = live.get();
        boolean started = changed || !running;
        running = true;
        double elapsed = seconds(fight.millis());
        if (elapsed != values.get(FIGHT_SECONDS).orElse(-1.0)) seconds.set(elapsed);
        if (values.get(FIGHT_CLEAN).orElse(!fight.clean()) != fight.clean()) clean.set(fight.clean());
        if (started) {
            recent.clear();
            details.set(details(tier));
            triggers.fire(Id.of("slayer.fight_started"), Map.of("boss", tier.line().boss,
                    "tier", tier.number(), "clean", fight.clean()));
        }
    }

    private String details(Tier tier) {
        long count = book.fights(tier);
        return count + (count == 1 ? " fight" : " fights")
                + (book.average(tier) == 0 ? "" : " · avg " + time(Math.round(book.average(tier))));
    }

    private void slain(long now) {
        long began = quest.getAndSet(0);
        Tier slain = clock.tier(now);
        Optional<Fight> result = clock.slain(now);
        update(now);
        Optional<Long> whole = began > 0 && slain != null ? Optional.of(now - began) : Optional.empty();
        Outcome quests = whole.map(ms -> book.recordQuest(slain, ms, now)).orElse(NOTHING);
        if (result.isEmpty()) {
            // Dead before the sidebar or its body told of it: the quest still has a time.
            if (whole.isPresent()) popup(slain, result, NOTHING, whole, quests);
            return;
        }
        Fight fight = result.get();
        Tier tier = fight.tier();
        Outcome outcome = book.record(fight, now);
        boolean improved = outcome.kind() == Kind.RECORD;
        boolean complete = outcome.kind() != Kind.PARTIAL;
        double elapsed = seconds(fight.millis());
        double previous = outcome.previous().map(b -> seconds(b.millis())).orElse(0.0);
        last.set(elapsed);
        record.set(improved);
        partial.set(!complete);
        if (complete && outcome.previous().isPresent()) delta.set(seconds(outcome.gap()));
        else delta.clear();
        if (improved || outcome.kind() == Kind.FIRST) summary.set(book.summary());
        lastDetails = details(tier);
        details.set(lastDetails);
        // The HUD only wakes on changes to previously known values. The first kill and
        // identical consecutive results need the same idle window as a changed result.
        if (hideResult != null) hideResult.close();
        recent.set(true);
        hideResult = scheduler.after(HudWidget.IDLE_SECONDS * 20, recent::clear);
        popup(tier, result, outcome, whole, quests);
        announce(fight, outcome);
        triggers.fire(Id.of("slayer.fight_ended"), Map.of("boss", tier.line().boss, "tier", tier.number(),
                "seconds", elapsed, "clean", complete, "best", previous, "record", improved));
        if (improved) triggers.fire(Id.of("slayer.fight_record"), Map.of("boss", tier.line().boss,
                "tier", tier.number(), "seconds", elapsed, "previous", previous));
    }

    private static final Outcome NOTHING = new Outcome(Kind.PARTIAL, Optional.empty(), 0);

    private static String whole(long millis) {
        return SkyblockCalendar.countdown(millis / 1000);
    }

    /** One small card for the kill: the whole quest, the boss alone, and the best of both. */
    private void popup(Tier tier, Optional<Fight> fight, Outcome boss, Optional<Long> questMillis, Outcome quest) {
        String name = tier.line().shortName() + " " + tier.roman();
        boolean fastest = boss.kind() == Kind.RECORD;
        boolean best = fastest || quest.kind() == Kind.RECORD;
        var lines = new ArrayList<String>(2);
        questMillis.ifPresent(ms -> lines.add("Quest " + whole(ms) + compared(quest, SlayerBest::whole)));
        fight.ifPresent(f -> lines.add(f.clean() ? "Boss " + time(f.millis()) + compared(boss, FightRecords::time)
                : "Boss ~" + whole(f.millis()) + ", start not seen"));
        if (settings.get(POPUP)) {
            alerts.toast(tier.line().icon(), fastest ? "New best! " + name : best ? "Fastest quest! " + name : name + " slain",
                    String.join("\n", lines), best, best ? 6 : 5);
        }
        if (best && settings.get(SOUND) && (settings.get(POPUP) || fastest && settings.get(ANNOUNCE))) {
            alerts.sound(Alerts.Sound.LEVEL_UP);
        }
    }

    private static String compared(Outcome outcome, LongFunction<String> words) {
        return outcome.kind() == Kind.FIRST ? " · first time" : outcome.previous()
                .map(old -> (outcome.kind() == Kind.RECORD ? " · was " : " · best ") + words.apply(old.millis())).orElse("");
    }

    private void announce(Fight fight, Outcome outcome) {
        String name = fight.tier().line().boss + " " + fight.tier().roman() + " " + time(fight.millis());
        if (outcome.kind() == Kind.FIRST && settings.get(ANNOUNCE_FIRST)) alerts.chat(name + ", first fight");
        if (outcome.kind() == Kind.RECORD && settings.get(ANNOUNCE)) {
            var old = outcome.previous().orElseThrow();
            var date = Instant.ofEpochMilli(old.epochMillis()).atZone(ZoneId.systemDefault()).toLocalDate();
            alerts.chat(name + ", new best (−" + time(-outcome.gap()) + ")",
                    "Previous best " + time(old.millis()) + " · " + date);
        }
    }

    /** Beside Maddox's menu all bosses with their tiers, beside one boss its tiers with the best times. */
    private Element panel(Menu menu) {
        if (!settings.get(MENU)) return Element.EMPTY;
        if (menu.type().equals("slayer")) return allKills();
        var line = bossMenu.test(menu.title()) ? SlayerLevels.fromBoss(menu.title()) : null;
        if (line == null) return Element.EMPTY;
        // The boss's menu itself may be what tells the slayer level, a moment after it opens.
        var estimate = prices.valuation() == Valuation.NPC ? Optional.<SlayerTierEstimate>empty()
                : SlayerTierEstimate.of(line, levels, values);
        if (line != shownLine || !estimate.equals(shownEstimate)) {
            shownTiers = tierKills(line, estimate);
            shownLine = line;
            shownEstimate = estimate;
        }
        return shownTiers;
    }

    /** Pictures instead of names: five tiers need all the room beside a menu. */
    private Element allKills() {
        var rows = new ArrayList<Element>();
        long total = 0;
        for (var line : SlayerLevels.values()) {
            var cells = new Element[Element.Columns.MOST];
            long sum = 0;
            for (int n = 1; n <= cells.length; n++) {
                long count = n > line.maxTier() ? 0 : SlayerKills.count(kills, new Tier(line, n));
                sum += count;
                cells[n - 1] = Ui.value(n > line.maxTier() ? "" : count == 0 ? "–" : SlayerTracker.shortNumber(count));
            }
            total += sum;
            if (sum > 0) rows.add(Ui.columns(new Element.ItemIcon(line.menuIcon(), 10), List.of(cells)));
        }
        if (rows.isEmpty()) rows.add(Ui.hint("Counts from your next kill"));
        else rows.addFirst(Ui.columnNames("I", "II", "III", "IV", "V"));
        return Ui.card(total == 0 ? Ui.header("Bosses killed")
                : Ui.header("Bosses killed", Ui.value(SlayerTracker.grouped(total))), rows);
    }

    private Element tierKills(SlayerLevels line, Optional<SlayerTierEstimate> estimate) {
        var rows = new ArrayList<Element>();
        var worth = line == SlayerLevels.VAMPIRE ? null : new SlayerTierWorth(ledger, source.instant());
        for (int n = 1; n <= line.maxTier(); n++) {
            Tier tier = new Tier(line, n);
            long count = SlayerKills.count(kills, tier);
            var boss = book.best(tier);
            var whole = book.bestQuest(tier);
            if (count == 0 && boss.isEmpty() && whole.isEmpty()) continue;
            var killsCell = Ui.value(SlayerTracker.grouped(count));
            var fight = Ui.value(boss.map(b -> time(b.millis())).orElse("–"));
            var questTime = Ui.value(whole.map(b -> whole(b.millis())).orElse("–"));
            String label = "Tier " + tier.roman();
            rows.add(worth == null ? Ui.columns(label, killsCell, fight, questTime)
                    : Ui.columns(label, killsCell, fight, questTime, worth.profit(tier)));
        }
        var guess = estimate.map(each -> estimated(each, worth)).orElse(List.of());
        if (rows.isEmpty()) return guess.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Coins per boss"), guess);
        rows.addFirst(worth == null ? Ui.columnNames("Kills", "Boss", "Quest")
                : Ui.columnNames("Kills", "Boss", "Quest", "Profit"));
        rows.addAll(guess);
        boolean npc = worth != null && prices.valuation() == Valuation.NPC;
        return Ui.card(Ui.header(npc ? "Kills and best times · NPC prices" : "Kills and best times"), rows);
    }

    /** The tiers from III on that the player has too few bosses of to know: an average, and what it rests on. */
    private List<Element> estimated(SlayerTierEstimate estimate, SlayerTierWorth worth) {
        var names = new ArrayList<String>();
        var cells = new ArrayList<Element>();
        var fees = SaleFees.of(values);
        for (int n = 3; n <= estimate.line().maxTier(); n++) {
            Tier tier = new Tier(estimate.line(), n);
            if (worth.known(tier)) continue;
            estimate.profit(tier, prices, fees).ifPresent(coins -> {
                names.add(tier.roman());
                cells.add(Ui.value(SlayerProfit.signed(Math.round(coins / 1000) * 1000)));
            });
        }
        if (cells.isEmpty()) return List.of();
        String luck = estimate.magicFind().isPresent()
                ? "At " + SlayerTracker.grouped(Math.round(estimate.magicFind().getAsDouble())) + " Magic Find" : "Without Magic Find";
        return List.of(Ui.columnNames(names.toArray(String[]::new)), Ui.columns("Estimate", cells.toArray(Element[]::new)),
                Ui.hint(luck + ", rare drops in, RNG meter not"));
    }

    private void widget() {
        if (card != null) card.close();
        // Siblings with the same anchor overlap. Heads only registers on The End.
        boolean heads = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals("the_end") && settings.get(HEADS);
        card = hud.add(HudWidget.builder("combat.slayer_best").hiddenByDefault().name("Slayer fight time")
                .placement(Placement.below(Id.of(heads ? "combat.void_heads" : "combat.slayer"), 4))
                .show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(FIGHT_SECONDS).isPresent() || v.get(RECENT).orElse(false))
                .activity(FIGHT_LAST, FIGHT_RECORD).rows(2).content(this::content)
                .preview(FIGHT_SECONDS, 23.0).preview(FIGHT_CLEAN, true).preview(FIGHT_BEST, 41.2)
                .preview(DETAILS, "4 fights · avg 45.1s").preview(FIGHT_RECORDS, "Revenant IV 41.2s").build());
    }

    private Element content(ValueReader reader) {
        if (!settings.get(HUD)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        // Keep activity dependencies even while the clock is on screen.
        var result = reader.get(FIGHT_LAST);
        boolean improved = reader.get(FIGHT_RECORD).orElse(false);
        var live = reader.get(FIGHT_SECONDS);
        if (live.isPresent()) {
            double elapsed = live.get();
            var target = reader.get(FIGHT_BEST);
            Tone tone = settings.get(PACE) && elapsed > target.orElse(Double.MAX_VALUE)
                    ? Tone.WARNING : Tone.NEUTRAL;
            long whole = (long) elapsed;
            String text = SkyblockCalendar.countdown(whole);
            rows.add(Ui.row("Fight time", text + target.map(b -> " · best " + time(Math.round(b * 1000))).orElse(""), tone));
            target.ifPresent(b -> rows.add(HealthLabel.meter(b == 0 ? 1 : Math.min(1, elapsed / b), tone)));
            if (!reader.get(FIGHT_CLEAN).orElse(false)) rows.add(Ui.hint("Start of the fight not seen"));
        } else {
            if (result.isEmpty()) return Element.EMPTY;
            String text = time(Math.round(result.get() * 1000));
            if (reader.get(PARTIAL).orElse(false)) {
                rows.add(Ui.keyRow("Fight time", "~" + text));
                rows.add(Ui.hint("Start of the fight not seen"));
            } else if (improved) {
                rows.add(Ui.keyRow("Fight time", text));
                rows.add(Ui.chip("New best", Tone.SUCCESS));
            } else {
                rows.add(Ui.row("Fight time", text + reader.get(FIGHT_DELTA)
                        .map(g -> " · +" + time(Math.round(g * 1000)) + " vs best").orElse("")));
            }
        }
        if (reader.get(HudWidget.EXPANDED).orElse(false)) {
            reader.get(DETAILS).ifPresent(d -> rows.add(Ui.hint(d)));
            reader.get(FIGHT_RECORDS).filter(s -> !s.isEmpty()).ifPresent(s -> rows.add(Ui.hint(s)));
        }
        return Ui.card(Element.EMPTY, rows);
    }
}
