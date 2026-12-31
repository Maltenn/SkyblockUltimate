package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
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
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.TreePatterns;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// GameContext currently receives raw Mod API modes as well as the dataset names used by tools.
@RegisterFeature(id = "foraging.tree_progress", islands = {"galatea", "torrhus_canyon", "foraging_2", "foraging_3"})
public final class TreeProgress implements Feature {
    private static final String PREFIX = "foraging.tree_progress.";
    public static final Setting<Boolean> AXE_ONLY = Setting.toggle(PREFIX + "axe_only", true);
    public static final Setting<Boolean> ANY_TREE = Setting.toggle(PREFIX + "any_tree", false);
    public static final Setting<Boolean> COMPACT = Setting.toggle(PREFIX + "compact", false);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Boolean> ALMOST_SOUND = Setting.toggle(PREFIX + "almost_sound", false);
    public static final Setting<Long> ALMOST_PERCENT = Setting.wholeNumber(PREFIX + "almost_percent", 90, 50, 99);

    public static final ValueKey<String> TYPE = ValueKey.of("foraging.tree_type", String.class);
    public static final ValueKey<Long> PERCENT = ValueKey.of("foraging.tree_percent", Long.class);
    public static final ValueKey<Boolean> OWN = ValueKey.of("foraging.tree_own", Boolean.class);
    public static final ValueKey<Long> CUTTERS = ValueKey.of("foraging.tree_cutters", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("foraging.tree_seconds_left", Long.class);
    public static final ValueKey<Double> SPEED = ValueKey.of("foraging.tree_percent_per_second", Double.class);
    public static final ValueKey<Double> SHARE = ValueKey.of("foraging.tree_share", Double.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("foraging.trees_felled_session", Long.class);
    public static final ValueKey<Double> RATE = ValueKey.of("foraging.trees_per_hour", Double.class);
    public static final ValueKey<Long> LAST = ValueKey.of("foraging.tree_last_seconds", Long.class);

    private static final Id STARTED = Id.of("foraging.tree_started");
    private static final Id ALMOST = Id.of("foraging.tree_almost");
    private static final Id FELLED = Id.of("foraging.tree_felled");
    /** Source: SkyHanni ForagingTrackerLegacy.kt; OBSERVED */
    static final TextPattern GIFT = TextPattern.anchored("foraging.tree.gift", "TREE GIFT",
            "\\s*TREE GIFT\\s*", "TREE GIFT", "                                TREE GIFT");
    /** Source: SkyHanni ForagingTrackerLegacy.kt; OBSERVED */
    static final TextPattern HELPED = TextPattern.anchored("foraging.tree.share", "You helped cut",
            "\\s*You helped cut (?<percent>[\\d.]+)% of the (?<type>[A-Za-z0-9_ ]+) Tree\\.\\s*",
            "You helped cut 100% of the Fig Tree.", "You helped cut 15.2% of the Mangrove Tree.",
            "                 You helped cut 100% of the Fig Tree.",
            "             You helped cut 100% of the Mangrove Tree.",
            "                 You helped cut 15.2% of the Fig Tree.");
    /** Source: Skyblocker TreeFelledNotification.java; OBSERVED */
    static final TextPattern TIMBER = TextPattern.anchored("foraging.tree.timber", "TIMBER!",
            "TIMBER! You felled the entire (?<type>[A-Za-z0-9_ ]+) Tree!",
            "TIMBER! You felled the entire Fig Tree!", "TIMBER! You felled the entire Mangrove Tree!");

    private record Fell(String type, Long seconds, long at, String how) {}
    private record Card(String type, boolean done, boolean recent, boolean compact, long threshold,
                        boolean axeOnly, String best, Double contribution) {}
    private static final ValueKey<Card> CARD = ValueKey.of("foraging.tree_card", Card.class);

    private Mobs mobs;
    private SkyblockState state;
    private InstantSource clock;
    private Tracker tracker;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<String> type;
    private ValuePublisher<Long> percent, cutters, left, session, last;
    private ValuePublisher<Boolean> own;
    private ValuePublisher<Double> speed, share, rate;
    private ValuePublisher<Card> card;
    private TreeRun run;
    private TreeScan scan;
    private Fell completed;
    private boolean awaitingGift;
    private boolean pendingGift;
    private Integer lingering;
    private long shareUntil;
    private Double contribution;
    /** The published session count. */
    private long felled;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        state = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("foraging_trees"));
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        type = context.own(values.publish(TYPE));
        percent = context.own(values.publish(PERCENT));
        own = context.own(values.publish(OWN));
        cutters = context.own(values.publish(CUTTERS));
        left = context.own(values.publish(LEFT));
        speed = context.own(values.publish(SPEED));
        share = context.own(values.publish(SHARE));
        session = context.own(values.publish(SESSION));
        rate = context.own(values.publish(RATE));
        last = context.own(values.publish(LAST));
        card = context.own(values.publish(CARD));
        publishSession();
        if (tracker.session("felled") > 0) secondsLabel("last_seconds").ifPresent(last::set);

        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), GIFT, m -> gift()));
        context.own(chat.on(context.featureId(), HELPED, m -> helped(normalize(m.group("type")), m.group("percent"))));
        context.own(chat.on(context.featureId(), TIMBER, m -> timber(normalize(m.group("type")))));
        context.on(MobsUpdated.class, this::read);
        context.on(GameContextChanged.class, e -> reset());
        context.scheduler().every(5, this::expire);
        context.own(settings.onChange(COMPACT, v -> updateCard()));
        context.own(settings.onChange(ALMOST_PERCENT, v -> updateCard()));
        context.own(settings.onChange(AXE_ONLY, v -> updateCard()));
        context.own(context.service(Hud.class).add(HudWidget.builder("foraging.tree_progress").hiddenByDefault()
                .name("Tree progress").show(Show.WHEN_ACTIVE).activity(PERCENT)
                .happening(r -> r.get(CARD).isPresent()).content(TreeProgress::render)
                .preview(CARD, new Card("fig", false, true, false, 90, true, "31", null))
                .preview(TYPE, "fig").preview(PERCENT, 88L).preview(OWN, true).preview(CUTTERS, 3L)
                .preview(LEFT, 12L).preview(SPEED, 1.0).preview(SESSION, 14L).preview(RATE, 38.0)
                .preview(SHARE, 15.2).preview(LAST, 42L).build()));
        context.own(this::finishGift);
    }

    private void reset() {
        scan = null;
        finishGift();
        run = null;
        completed = null;
        lingering = null;
        awaitingGift = false;
        contribution = null;
        shareUntil = 0;
        share.clear();
        clearLive();
        card.clear();
    }

    private void clearLive() {
        type.clear();
        percent.clear();
        own.clear();
        cutters.clear();
        left.clear();
        speed.clear();
    }

    private void read(MobsUpdated event) {
        if (mobs.player().isEmpty()) {
            reset();
            return;
        }
        long now = clock.millis();
        var player = mobs.player().orElseThrow();
        var tags = mobs.nameTags();
        var progress = state.compiled(TreePatterns.PROGRESS);
        var cutterPattern = state.compiled(TreePatterns.CUTTERS);
        if (scan == null || !scan.uses(progress, cutterPattern)) scan = new TreeScan(progress, cutterPattern);
        if (lingering != null && tags.stream().noneMatch(t -> t.id() == lingering)) lingering = null;
        var seen = scan.read(tags, player, event.self(), settings.get(ANY_TREE), lingering).orElse(null);
        if (run != null && run.active() && (seen == null || seen.id() != run.last().id())) {
            // A closer tree winning or a missing cutter line does not mean the old tag vanished.
            boolean present = tags.stream().anyMatch(t -> t.id() == run.last().id()
                    && progress.matcher(t.text()).matches());
            if (present) run = null;
            else if (run.gone(player)) complete("tag", run.last().type(), run.seconds(now));
            clearLive();
            updateCard();
        }
        if (seen == null) return;
        boolean start = run == null || !run.active() || !run.last().type().equals(seen.type());
        if (start) run = new TreeRun(seen, now);
        else run.read(seen, now);
        type.set(seen.type());
        percent.set((long) seen.percent());
        own.set(seen.own());
        cutters.set((long) seen.cutters());
        run.estimate().ifPresentOrElse(estimate -> {
            speed.set(estimate.speed());
            left.set(estimate.secondsLeft());
        }, () -> {
            speed.clear();
            left.clear();
        });
        updateCard();
        if (start) triggers.fire(STARTED, Map.of("type", seen.type(), "percent", (long) seen.percent()));
        if (run.almost(settings.get(ALMOST_PERCENT))) {
            triggers.fire(ALMOST, Map.of("type", seen.type(), "percent", (long) seen.percent()));
            if (settings.get(ALMOST_SOUND)) alerts.sound(Alerts.Sound.PING);
        }
    }

    private static String normalize(String name) {
        return name.strip().toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    private void gift() {
        if (awaitingGift && (run == null || !run.active()) && clock.millis() - completed.at() <= 5000) {
            awaitingGift = false;
            return;
        }
        chatFell("gift", "unknown");
    }

    private void timber(String name) {
        if (pendingGift && completed.type().equals("unknown") && clock.millis() - completed.at() <= 2000) {
            identifyGift(name);
            return;
        }
        if ((run == null || !run.active()) && completed != null && clock.millis() - completed.at() <= 5000
                && !completed.how().equals("timber") && completed.type().equals(name)) return;
        chatFell("timber", name);
    }

    private void chatFell(String how, String name) {
        long now = clock.millis();
        Long seconds = null;
        if (run != null && (name.equals("unknown") || name.equals(run.last().type())) && run.chat(now)) {
            name = run.last().type();
            seconds = run.seconds(now);
            lingering = run.last().id();
            run = null;
            clearLive();
        }
        complete(how, name, seconds);
    }

    private void complete(String how, String name, Long seconds) {
        finishGift();
        completed = new Fell(name, seconds, clock.millis(), how);
        contribution = null;
        awaitingGift = !how.equals("gift");
        tracker.count("felled", 1);
        publishSession();
        if (seconds != null) {
            last.set(seconds);
            tracker.setLabel("last_seconds", seconds.toString());
        } else {
            last.clear();
            tracker.removeLabel("last_seconds");
        }
        // Alert immediately for a known tree. Only the gift trigger needs to wait for the share.
        pendingGift = how.equals("gift");
        if (!name.equals("unknown")) announce();
        if (!pendingGift) fireFelled();
        updateCard();
    }

    private void identifyGift(String name) {
        completed = new Fell(name, null, completed.at(), "gift");
        announce();
        updateCard();
    }

    private void helped(String name, String text) {
        long now = clock.millis();
        double amount;
        try {
            amount = Double.parseDouble(text);
        } catch (NumberFormatException ignored) {
            return;
        }
        if (!(amount >= 0 && amount <= 100)) return;
        share.set(amount);
        shareUntil = now + 10_000;
        if (completed == null || now - completed.at() > 2000) return;
        if (pendingGift && completed.type().equals("unknown")) {
            identifyGift(name);
        }
        if (completed.type().equals(name)) {
            contribution = amount;
            finishGift();
            updateCard();
        }
    }

    private void finishGift() {
        if (pendingGift) {
            pendingGift = false;
            if (completed.type().equals("unknown")) announce();
            fireFelled();
        }
    }

    private void announce() {
        String name = completed.type();
        Long seconds = completed.seconds();
        tracker.add("felled_" + name, 1);
        publishSession();
        if (seconds != null && seconds < secondsLabel("best_seconds_" + name).orElse(Long.MAX_VALUE)) {
            tracker.setLabel("best_seconds_" + name, seconds.toString());
        }
        if (settings.get(TITLE)) {
            alerts.asked("FIG_LOG|minecraft:stripped_spruce_log", display(name) + " felled" + (seconds == null ? "" : " · " + seconds + "s"), 2);
        }
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.LEVEL_UP);
    }

    private void fireFelled() {
        var fields = new HashMap<String, Object>();
        fields.put("type", completed.type());
        fields.put("how", completed.how());
        if (completed.seconds() != null) fields.put("seconds", completed.seconds());
        if (contribution != null) fields.put("share", contribution);
        triggers.fire(FELLED, Map.copyOf(fields));
    }

    private Optional<Long> secondsLabel(String key) {
        try {
            return tracker.label(key).map(Long::valueOf).filter(v -> v >= 0);
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    private void publishSession() {
        felled = (long) tracker.session("felled");
        session.set(felled);
        rate.set(tracker.perHour("felled"));
    }

    private void expire() {
        long now = clock.millis();
        if (felled > 0 && tracker.session("felled") == 0) {
            // Reset with /sbu tracker reset.
            publishSession();
            last.clear();
        }
        if (run != null && run.expired(now)) run = null;
        if (shareUntil != 0 && now >= shareUntil) {
            share.clear();
            shareUntil = 0;
        }
        if (pendingGift && now - completed.at() >= 2000) finishGift();
        if (completed != null && now - completed.at() > 5000) {
            completed = null;
            awaitingGift = false;
        }
        updateCard();
    }

    private void updateCard() {
        long now = clock.millis();
        boolean active = run != null && run.active();
        if (!active && (completed == null || now - completed.at() >= 3000)) {
            card.clear();
            return;
        }
        String name = active ? run.last().type() : completed.type();
        card.set(new Card(name, !active, !active || run.recent(now), settings.get(COMPACT),
                settings.get(ALMOST_PERCENT), settings.get(AXE_ONLY),
                tracker.label("best_seconds_" + name).orElse(null), active ? null : contribution));
    }

    private static String display(String name) {
        if (name.equals("unknown") || name.isEmpty()) return "Tree";
        return Character.toUpperCase(name.charAt(0)) + name.substring(1).replace('_', ' ') + " Tree";
    }

    static Element render(ValueReader reader) {
        Card view = reader.get(CARD).orElse(null);
        if (view == null || (view.axeOnly() && !view.recent()
                && reader.get(SkyblockValues.HELD_ITEM).filter(item -> "AXE".equals(item.type())).isEmpty())) {
            return Element.EMPTY;
        }
        var rows = new ArrayList<Element>();
        Element trailing;
        if (view.done()) {
            trailing = Ui.chip(reader.get(LAST).map(s -> "Felled in " + s + "s").orElse("Felled"), Tone.SUCCESS);
            if (!view.compact() && view.contribution() != null) {
                String bonus = reader.get(TreeGifts.BONUS).map(name -> " · " + name).orElse("");
                rows.add(Ui.row("Your share", view.contribution() + "%" + bonus));
                String hint = TreeGifts.hint(view.contribution());
                if (!hint.isEmpty() && reader.get(TreeGifts.SESSION).isPresent()) rows.add(Ui.hint(hint));
            }
        } else {
            long progress = reader.get(PERCENT).orElse(0L);
            Tone tone = !reader.get(OWN).orElse(false) ? Tone.WARNING
                    : progress >= view.threshold() ? Tone.SUCCESS : Tone.NEUTRAL;
            trailing = Ui.value(progress + "%", tone);
            rows.add(Ui.meter(progress / 100f, tone));
            if (!view.compact()) {
                reader.get(LEFT).ifPresent(s -> rows.add(Ui.row("Falls in", "~" + s + "s")));
                reader.get(SPEED).ifPresent(v -> rows.add(Ui.row("Cut speed", String.format(Locale.ROOT, "%.1f%%/s", v))));
            }
        }
        if (!view.compact()) {
            long hourly = Math.round(reader.get(RATE).orElse(0.0));
            rows.add(Ui.row("Trees cut", reader.get(SESSION).orElse(0L) + Ui.perHour(hourly, Long.toString(hourly))));
            if (view.best() != null) rows.add(Ui.row("Best time", view.best() + "s"));
            reader.get(CUTTERS).filter(n -> n > 1).ifPresent(n -> rows.add(Ui.row("Players", n.toString())));
        }
        return Ui.card(Ui.header(display(view.type()), trailing), rows);
    }
}
