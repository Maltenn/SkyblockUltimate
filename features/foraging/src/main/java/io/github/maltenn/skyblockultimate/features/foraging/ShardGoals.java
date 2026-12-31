package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Stream;

/**
 * Shards the player works towards. The count is the Hunting Box as it was read, with everything the chat told since:
 * catches, shards sent, syphons and fusions. Without a goal nothing is shown at all.
 */
@RegisterFeature(id = "foraging.shard_goals")
public final class ShardGoals implements Feature, ModCommands.Command {
    private static final String PREFIX = "foraging.shard_goals.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 5, 1, 12);
    public static final Setting<Long> STAY = Setting.wholeNumber(PREFIX + "stay", 1, 1, 60);
    public static final Setting<Boolean> REACHED = Setting.toggle(PREFIX + "reached", true);

    static final ValueKey<Long> OPEN = ValueKey.of("foraging.goals_open", Long.class);
    static final ValueKey<Long> MISSING = ValueKey.of("foraging.goals_missing", Long.class);
    static final ValueKey<Long> COST = ValueKey.of("foraging.goals_cost", Long.class);
    /** The key over a shard, see the platform's item keys. */
    static final String KEY_ACTION = "shard_goal";
    /** By then a goal reached with this catch has had its line: {@link #soon} looks one tick after it. */
    static final int TOLD_TICKS = 2;
    private static final int SUGGESTIONS = 20;
    /** The chat and the inventory tell of one catch this close together. */
    private static final long SAME_CATCH_MILLIS = 2_000;
    private static final String HELP = "Add one: /sbu shard add Grove 10";
    private static final List<ShardLines.Source> GAINS = List.of(ShardLines.Source.HUNT, ShardLines.Source.FISHING,
            ShardLines.Source.LOOT_SHARE, ShardLines.Source.CHARM, ShardLines.Source.CAPTURE, ShardLines.Source.FLOOR,
            ShardLines.Source.BOSS);

    private final BoxReading boxes = new BoxReading(TextPattern::compiled);
    private final AttributeRead attributes = new AttributeRead(TextPattern::compiled);
    private final FusionRead fusions = new FusionRead(TextPattern::compiled);
    private final TitleMatch<Boolean> bazaar = TitleMatch.of(AttributePatterns.BAZAAR);
    private final ShardBook heard = new ShardBook();
    private final Map<String, Recent> caught = new HashMap<>(), picked = new HashMap<>();
    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();
    private Settings settings;
    private Values values;
    private Prices prices;
    private Triggers triggers;
    private Alerts alerts;
    private InstantSource clock;
    private Scheduler scheduler;
    private OneVoice voice;
    private MenuPanels panels;
    private ListEditor editor;
    private Tracker tracker, boxTracker, fusionTracker;
    private ValuePublisher<GoalCard> card;
    private ValuePublisher<Long> open, missing, cost;
    private String profile;
    private GoalBook book;
    private BoxBook box;
    private GoalPlan plan = GoalPlan.NONE;
    /** The Fusion Machine's own book, as {@link #look} read it last. */
    private FusionBook fused = new FusionBook();
    private Element view = Element.EMPTY;
    private Map<String, Long> amounts = Map.of();
    private String moved = "";
    private long movedAt;
    private boolean due, dueLive;

    @Override
    public void activate(FeatureContext context) {
        BoxKeeper.SHARED.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        voice = OneVoice.of(context);
        panels = context.service(MenuPanels.class);
        editor = context.service(ListEditor.class);
        var trackers = context.service(Trackers.class);
        tracker = trackers.tracker(context.featureId());
        boxTracker = trackers.tracker(BoxKeeper.TRACKER);
        fusionTracker = trackers.tracker(Id.of("foraging.fusion"));
        card = context.own(values.publish(GoalCard.KEY));
        open = context.own(values.publish(OPEN));
        missing = context.own(values.publish(MISSING));
        cost = context.own(values.publish(COST));
        for (Setting<?> setting : List.of(PANEL, ROWS, STAY, REACHED, Attributes.PRICE_SOURCE)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> refresh(false)));
        }

        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::load, this::reset)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::load);

        var chat = context.service(ChatPatterns.class);
        for (var source : GAINS) {
            context.own(chat.on(context.featureId(), source.pattern(),
                    match -> ShardLines.read(source, match).ifPresent(this::gained)));
        }
        // The Hunting Box and the Fusion Machine keep count of these themselves: look again once they have.
        context.own(chat.on(context.featureId(), ShardLines.SENT, match -> ShardLines.read(ShardLines.Source.SENT, match)
                .ifPresent(this::sent)));
        context.on(ItemGained.class, this::picked);
        context.own(triggers.listen(Id.of("foraging.fusion_done"), data -> {
            if (data.get("output") instanceof String name) moved(ShardIds.productId(name));
        }));
        context.own(chat.on(context.featureId(), AttributePatterns.SYPHONED, this::syphoned));
        context.own(chat.on(context.featureId(), AttributePatterns.SYPHONED_MAXED, this::syphoned));
        context.own(triggers.listen(Id.of("foraging.box_read"), read -> {
            if (profile == null) return;
            readBox();
            book.boxRead(box, read.get("page"));
            save();
            soon(false);
        }));
        context.own(values.observe(Attributes.TABLE, ignored -> soon(false)));
        // Who drops it on this island comes first.
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> soon(false)));
        context.on(PricesUpdated.class, ignored -> soon(false));
        context.on(ItemKeyPressed.class, this::pressed);
        context.scheduler().every(100, this::fade);
        context.own(panels.add(context.featureId(), this::panel, element -> Optional.ofNullable(parts.get(element))));
        context.own(context.service(Hud.class).add(GoalCard.widget()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "shard", this));
    }

    GoalPlan plan() { return plan; }

    private void reset() {
        profile = null;
        book = null;
        box = null;
        moved = "";
        heard.clear();
        caught.clear();
        picked.clear();
        nothing();
    }

    private void nothing() {
        plan = GoalPlan.NONE;
        view = Element.EMPTY;
        parts.clear();
        card.clear();
        open.clear();
        missing.clear();
        cost.clear();
        panels.refresh();
    }

    private void load(String id) {
        if (id.equals(profile)) return;
        reset();
        profile = id;
        book = GoalBook.decode(tracker::label);
        readBox();
        // What was reached before is no news.
        refresh(false);
    }

    private void readBox() { box = BoxBook.decode(boxTracker::label, box); }

    private void save() {
        book.encode().forEach((key, text) -> {
            if (!text.equals(tracker.label(key).orElse(""))) tracker.setLabel(key, text);
        });
    }

    private void gained(ShardLines.Gain gain) {
        long now = clock.millis();
        // One catch can write two lines.
        if (profile == null || !heard.add(gain, now)) return;
        String id = ShardIds.productId(gain.name());
        book.change(id, gain.count(), now);
        book.carried(id, both(caught, picked, id, gain.count(), now));
        save();
        moved(id);
    }

    private record Recent(long count, long at) {}

    /** Most catches go straight into the box. One the inventory shows as well is still to be sent there. */
    private void picked(ItemGained item) {
        if (profile == null || !item.id().equals("ATTRIBUTE_SHARD") && !item.id().startsWith("SHARD")) return;
        String id = ShardIds.productId(item.name().strip().replaceFirst("(?i) shards?$", ""));
        long both = both(picked, caught, id, item.count(), clock.millis());
        if (both == 0) return;
        book.carried(id, both);
        save();
    }

    /** How many of these the other side told of a moment ago. The rest waits for it. */
    private static long both(Map<String, Recent> mine, Map<String, Recent> other, String id, long count, long now) {
        for (var side : List.of(mine, other)) side.values().removeIf(seen -> now - seen.at > SAME_CATCH_MILLIS);
        var seen = other.get(id);
        long same = seen == null ? 0 : Math.min(count, seen.count);
        if (same > 0) other.put(id, new Recent(seen.count - same, seen.at));
        if (count > same) mine.merge(id, new Recent(count - same, now), (old, next) -> new Recent(old.count + next.count, now));
        return same;
    }

    private void sent(ShardLines.Gain gain) {
        if (profile == null) return;
        String id = ShardIds.productId(gain.name());
        book.sent(id, gain.count());
        save();
        moved(id);
    }

    private void syphoned(TextMatch match) {
        if (profile == null) return;
        var shard = ShardCatalog.byAttribute(match.group("name")).orElse(null);
        if (shard == null) return;
        book.change(shard.id(), -match.number("count"), clock.millis());
        save();
        soon(false);
    }

    private void moved(String id) {
        if (profile == null || book.goal(id).isEmpty()) return;
        moved = id;
        movedAt = clock.millis();
        soon(true);
    }

    /** One look for everything a tick brings, after the other features took it in. */
    private void soon(boolean live) {
        if (profile == null) return;
        dueLive |= live;
        if (due) return;
        due = true;
        scheduler.after(1, () -> {
            boolean news = dueLive;
            due = false;
            dueLive = false;
            if (profile == null) return;
            readBox();
            refresh(news);
        });
    }

    private void fade() {
        if (!moved.isEmpty() && clock.millis() - movedAt >= settings.get(STAY) * 60_000) {
            moved = "";
            card.clear();
        }
    }

    private OptionalDouble price(String id) {
        String source = settings.get(Attributes.PRICE_SOURCE);
        if (source.equals("none") || prices.valuation() == Valuation.NPC) return OptionalDouble.empty();
        return source.equals("buy_order") ? prices.bazaarSell(id) : prices.bazaarBuy(id);
    }

    private long stock(String id) {
        return amounts.getOrDefault(id, 0L) + book.change(id) + fused.delta(id);
    }

    private GoalPlan look() {
        amounts = box.amounts();
        fused = FusionBook.decode(fusionTracker::label);
        return GoalPlan.of(book, box, this::stock,
                values.get(Attributes.TABLE).orElse(null), this::price, clock.millis());
    }

    private void refresh(boolean live) {
        if (profile == null) return;
        if (book.goals().isEmpty()) {
            nothing();
            return;
        }
        plan = look();
        // Nothing is left to do for a maxed attribute, and the game said so itself.
        var done = plan.rows().stream().filter(GoalPlan.Row::maxed).map(row -> row.goal().id()).toList();
        if (!done.isEmpty()) {
            done.forEach(book::remove);
            save();
            refresh(live);
            return;
        }
        boolean changed = false;
        for (var row : plan.rows()) {
            if (row.enough() == row.goal().told()) continue;
            book.tell(row.goal().id(), row.enough());
            changed = true;
            if (row.enough() && live) reached(row);
        }
        if (changed) save();
        open.set(plan.open());
        missing.set(plan.missing());
        if (plan.cost() > 0) cost.set(plan.cost());
        else cost.clear();
        if (moved.isEmpty() || plan.row(moved) == null) card.clear();
        else card.set(new GoalCard(plan, moved));
        parts.clear();
        view = GoalCard.panel(plan, values.get(SkyblockValues.ISLAND).orElse(""), settings.get(ROWS),
                GoalFusion.ways(plan, fused, this::stock, this::price), parts);
        panels.refresh();
    }

    private void reached(GoalPlan.Row row) {
        String name = row.goal().name();
        if (settings.get(REACHED)) {
            alerts.asked(row.goal().max() ? "Enough " + name + " to max" : name + " goal reached", 3);
            voice.tell(OneVoice.shardGoal(row.goal().id()));
        }
        triggers.fire(Id.of("foraging.goal_reached"),
                Map.of("name", name, "id", row.goal().id(), "have", row.have(), "need", row.need()));
    }

    /** One of the menus about shards. */
    private static boolean about(String title) {
        return BoxPatterns.TITLE.compiled().matcher(title).matches() || AttributePatterns.BAZAAR.compiled().matcher(title).matches()
                || new FusionRead(TextPattern::compiled).kind(title).isPresent();
    }

    private Element panel(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (menu == null || view == Element.EMPTY || !settings.get(PANEL)) return Element.EMPTY;
        return boxes.reads(menu) || attributes.reads(menu) || fusions.kind(menu.title()).isPresent()
                || bazaar.get(menu.title()) ? view : Element.EMPTY;
    }

    /** The shard under the pointer. In other menus only an item that calls itself one. */
    public static Optional<String> shard(ItemKeyPressed press) {
        for (String line : press.lore()) {
            var source = AttributePatterns.SOURCE.compiled().matcher(line);
            if (source.matches()) return Optional.of(source.group("shard"));
        }
        var name = BoxPatterns.NAME.compiled().matcher(press.name().strip());
        if (!name.matches()) return Optional.empty();
        return ShardCatalog.byName(name.group("name")).map(ShardCatalog.Shard::name)
                .filter(ignored -> press.name().toLowerCase(Locale.ROOT).contains("shard") || press.menuTitle().filter(ShardGoals::about).isPresent());
    }

    private void pressed(ItemKeyPressed press) {
        if (!press.action().equals(KEY_ACTION)) return;
        var name = shard(press).orElse(null);
        if (name == null) return;
        try {
            String id = ShardIds.productId(name);
            if (book != null && book.goal(id).isPresent()) {
                remove(id);
                alerts.urgent(name + " is no goal any more", 2);
            } else {
                add(name, 0);
                alerts.urgent("Goal: " + name + " " + plan.row(id).count(), 2);
            }
        } catch (IllegalArgumentException refused) {
            alerts.urgent(refused.getMessage(), 2);
        }
    }

    // What the command, the key and the editor do.

    /** 0 for max. */
    static long amount(String text) {
        String plain = text.strip().replace(",", "");
        if (plain.isEmpty() || plain.equalsIgnoreCase("max")) return 0;
        if (plain.matches("[0-9]{1,6}")) {
            long count = Long.parseLong(plain);
            if (count > 0 && count <= GoalBook.MOST_SHARDS) return count;
        }
        throw new IllegalArgumentException("Type max or a number up to 100,000");
    }

    private void ready() {
        if (profile == null) throw new IllegalArgumentException("Your profile is not known yet");
    }

    /** By the shard's name or its attribute. */
    private static Optional<ShardCatalog.Shard> find(String typed) {
        return ShardCatalog.byName(typed).or(() -> ShardCatalog.byAttribute(typed));
    }

    /** The name of a shard newer than our list, when the box holds it. */
    private Optional<String> newer(String typed) {
        return box.shard(ShardIds.productId(typed.strip().replaceFirst("(?i) shard$", ""))).map(BoxShard::name);
    }

    String add(String typed, long target) {
        ready();
        String name = find(typed).map(ShardCatalog.Shard::name).or(() -> newer(typed))
                .orElseThrow(() -> new IllegalArgumentException("No shard is called " + typed.strip()));
        String id = ShardIds.productId(name);
        if (book.goal(id).isEmpty() && book.full()) {
            throw new IllegalArgumentException("You have " + GoalBook.MOST + " goals, remove one first");
        }
        var goal = new GoalBook.Goal(id, name, target, false);
        if (GoalBook.need(goal, values.get(Attributes.TABLE).orElse(null), box).orElse(-1) == 0) {
            throw new IllegalArgumentException(name + " is maxed already");
        }
        book.put(id, name, target);
        save();
        refresh(false);
        return id;
    }

    void target(String id, long target) {
        ready();
        book.goal(id).ifPresent(goal -> add(goal.name(), target));
    }

    void remove(String id) {
        ready();
        book.remove(id);
        save();
        refresh(false);
    }

    @Override
    public String run(String input) {
        ready();
        String[] words = input.strip().split("\\s+", 2);
        String rest = words.length < 2 ? "" : words[1].strip();
        switch (words[0].toLowerCase(Locale.ROOT)) {
            case "", "edit" -> {
                if (!editor.open(new GoalList(this))) throw new IllegalArgumentException("The editor cannot open here");
                return "";
            }
            case "add" -> {
                if (rest.isEmpty()) throw new IllegalArgumentException(HELP);
                int last = rest.lastIndexOf(' ');
                String end = rest.substring(last + 1);
                boolean counted = last > 0 && (end.equalsIgnoreCase("max") || end.matches("[0-9,]+"));
                String id = add(counted ? rest.substring(0, last) : rest, counted ? amount(end) : 0);
                var row = plan.row(id);
                return row.goal().name() + ": " + row.count() + (row.known() ? "" : ", open the Attribute Menu once");
            }
            case "remove" -> {
                String id = find(rest).map(ShardCatalog.Shard::id).orElse(ShardIds.productId(rest));
                var goal = book.goal(id).orElseThrow(() -> new IllegalArgumentException("That is not one of your goals"));
                remove(id);
                return goal.name() + " removed";
            }
            case "list" -> {
                if (plan.rows().isEmpty()) return "No shard goals. " + HELP;
                return String.join(", ", plan.rows().stream().map(row -> row.goal().name() + " " + row.count()).toList());
            }
            case "clear" -> {
                int count = book.goals().size();
                if (!rest.isEmpty() && !rest.equalsIgnoreCase("confirm")) {
                    throw new IllegalArgumentException("That removes every goal. For one: /sbu shard remove " + rest);
                }
                if (count > 0 && rest.isEmpty()) return "This deletes " + (count == 1 ? "your 1 goal" : "all " + count + " goals")
                        + ". To do it: /sbu shard clear confirm";
                book.clear();
                save();
                refresh(false);
                return count + (count == 1 ? " goal" : " goals") + " removed";
            }
            default -> throw new IllegalArgumentException(HELP);
        }
    }

    @Override
    public List<String> suggest(String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("remove ")) {
            return book == null ? List.of() : book.goals().stream().map(goal -> "remove " + goal.name()).toList();
        }
        if (!lower.startsWith("add ")) return List.of("add ", "remove ", "list", "clear", "edit");
        String start = lower.substring(4).stripLeading();
        return Stream.concat(names(start).filter(name -> name.toLowerCase(Locale.ROOT).startsWith(start)), names(start))
                .distinct().limit(SUGGESTIONS).map(name -> "add " + name).toList();
    }

    private static Stream<String> names(String part) {
        return ShardCatalog.all().stream().map(ShardCatalog.Shard::name)
                .filter(name -> name.toLowerCase(Locale.ROOT).contains(part));
    }
}
