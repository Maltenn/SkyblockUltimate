package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.InventoryShifted;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.skyblock.FoundCoins;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.diana_loot", islands = {"hub"})
public final class DianaLoot implements Feature {
    static final Id TRACKER = Id.of("diana_loot");
    private static final String PREFIX = "world.diana_loot.";
    private static final String OUTPUT = "world.diana_loot_";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<String> SCOPE = Setting.choice(PREFIX + "scope", "term", "session", "term", "profile");
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 6, 1, 15);
    public static final Setting<Boolean> LOOT_SHARE = Setting.toggle(PREFIX + "loot_share", true);
    public static final Setting<Boolean> BURROW_COINS = Setting.toggle(PREFIX + "burrow_coins", true);
    public static final Setting<Boolean> SCAVENGER = Setting.toggle(PREFIX + "scavenger", true).more();
    public static final Setting<Boolean> CROWN = Setting.toggle(PREFIX + "crown_coins_profit", false).more();
    public static final Setting<Long> PAUSE = Setting.wholeNumber(PREFIX + "pause_after", 2, 1, 60);
    public static final Setting<String> EXTRA = Setting.text(PREFIX + "extra_items", "");
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "drop_line", false);
    public static final Setting<Long> MIN = Setting.wholeNumber(PREFIX + "line_min", 1000000, 0, 100000000000L).onlyIf(LINE);
    public static final Setting<Long> GOAL = Setting.wholeNumber(PREFIX + "goal", 0, 0, 100000000000L);
    static final ValueKey<DianaLootCard> CARD = ValueKey.of(OUTPUT + "card", DianaLootCard.class);
    static final ValueKey<Boolean> RECENT = ValueKey.of(OUTPUT + "recent", Boolean.class);
    private static final ValueKey<Long> BALANCE = ValueKey.of("diana.crown_coins", Long.class);
    private static final ValueKey<Double> PERCENT = ValueKey.of("diana.crown_percent", Double.class);

    private final CreatureCatalog creatures = new CreatureCatalog(Set.of());
    private final Map<String, OptionalDouble> cache = new HashMap<>();
    private final Map<String, ValuePublisher<Long>> numbers = new HashMap<>();
    private ValuePublisher<DianaLootCard> card;
    private ValuePublisher<Boolean> recent;
    private ValuePublisher<String> last;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private FoundCoins found;
    private Trackers trackers;
    private Tracker tracker;
    private Triggers triggers;
    private SkyblockState state;
    private Alerts alerts;
    private Prices prices;
    private Mobs mobs;
    private Subscription demand;
    private DianaDrops drops;
    private LootWindow window;
    private HelmetDrops helmet;
    private CountedOnce counted;
    private DianaLootBook session, term, profile;
    private String prefix, self = "", lastId = "";
    private boolean sessionStarted;
    private long pendingRise, settleAt;
    private long sharedAt = -60000, deathAt = -60000, earlyRise, earlyRiseAt;
    /** Pickups just after a Diana mob died that nobody is credited with yet. */
    private final List<ItemGained> early = new ArrayList<>();
    private long checkpoint;
    private long lastCount, recentUntil, activeUntil, measured;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        found = FoundCoins.of(context);
        counted = CountedOnce.of(context);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(TRACKER);
        triggers = context.service(Triggers.class);
        state = context.service(SkyblockState.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        mobs = context.service(Mobs.class);
        context.own((Subscription) this::releaseMobs);
        drops = new DianaDrops(settings.get(EXTRA));
        card = context.own(values.publish(CARD));
        recent = context.own(values.publish(RECENT));
        last = context.own(values.publish(ValueKey.of(OUTPUT + "last_item", String.class)));
        for (String key : List.of("profit", "per_hour", "per_burrow", "burrows", "coins", "crown_coins",
                "term_profit", "profile_profit", "last_value"))
            numbers.put(key, context.own(values.publish(ValueKey.of(OUTPUT + key, Long.class))));
        context.own(context.service(Hud.class).add(HudWidget.builder("world.diana_loot").hiddenByDefault()
                .name("Diana profit").placement(Placement.below(Id.of("world.diana_crown"), 4))
                .happening(r -> r.get(RECENT).orElse(false))
                .content(r -> r.get(CARD).map(c -> c.render(r.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, DianaLootCard.preview()).preview(RECENT, true).build()));
        load();
        for (var key : List.of(SkyblockValues.PROFILE, SkyblockValues.PROFILE_ID))
            context.own(values.observe(key, ignored -> load()));
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER, DianaCreatures.RITUAL))
            context.own(values.observe(key, ignored -> baseline()));
        for (var setting : List.of(HUD, SCOPE, ROWS, CROWN, DianaMagicFind.RARE))
            context.own(settings.onChange(setting, ignored -> refresh()));
        context.own(settings.onChange(EXTRA, ignored -> drops = new DianaDrops(settings.get(EXTRA))));
        context.on(PricesUpdated.class, ignored -> { cache.clear(); refresh(); });
        context.on(MobsUpdated.class, e -> self = e.self());
        listenForRewards(context);
        context.scheduler().every(20, this::tick);
        helmet = HelmetDrops.open(context);
    }

    private void listenForRewards(FeatureContext context) {
        // Others hunt all around. Only an own kill counts as time, or explains coins and pickups.
        context.on(MobDied.class, e -> {
            if (!diana(e)) return;
            if (clock.millis() - deathAt > 1000) early.clear();
            deathAt = clock.millis();
        });
        context.on(KillCredited.class, e -> {
            if (!diana(e.death())) return;
            long now = clock.millis();
            activity(false);
            window.kill(now);
            // A bow kill is credited up to a second late, after its Scavenger coins and pickups.
            if (earlyRise > 0 && now - earlyRiseAt <= 1000 && settings.get(SCAVENGER)) coins(earlyRise, "scavenger");
            earlyRise = 0;
            if (now - deathAt <= 1000) early.forEach(this::pickup);
            early.clear();
        });
        context.own(triggers.listen(Id.of("fishing.lootshare_received"), ignored -> {
            if (!active()) return;
            window.share(clock.millis());
            sharedAt = clock.millis();
        }));
        context.own(triggers.listen(Id.of("drop.rare"), fields -> {
            if (!active() || !settings.get(DianaMagicFind.RARE)) return;
            // The dye's own line and the arriving book are both counted here already.
            if ("dye".equals(fields.get("rarity")) || Boolean.TRUE.equals(fields.get("named_by_item"))) return;
            String id = drops.resolve(prices, fields.getOrDefault("item", "").toString(),
                    fields.getOrDefault("item_id", "").toString());
            drop(id, count(fields), Boolean.TRUE.equals(fields.get("lootshare")), "chat",
                    Boolean.TRUE.equals(fields.get("doubled")));
        }));
        // With the High Class Archfiend Helmet on, a drop is told once its fate is known. This one never was ours.
        context.own(triggers.listen(Id.of("drop.deleted"), fields -> {
            if (!active() || !settings.get(DianaMagicFind.RARE)) return;
            String id = drops.resolve(prices, fields.getOrDefault("item", "").toString(), "");
            // The dye has its own line below.
            if (!id.isEmpty() && !id.equals(DianaDrops.DYE)) gambled(id, count(fields), "deleted");
        }));
        context.own(triggers.listen(Id.of("foraging.shard_gained"), fields -> {
            String id = fields.getOrDefault("id", "").toString();
            if (DianaDrops.SHARDS.contains(id))
                drop(id, count(fields), "loot_share".equals(fields.get("source")), "shard");
        }));
        listenForChat(context);
        listenForChanges(context);
    }

    private void listenForChat(FeatureContext context) {
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), BurrowPatterns.DUG, m -> {
            if (!active()) return;
            settleRise();
            activity(true);
            settleAt = clock.millis() + 1500;
            window.dig(clock.millis());
            if (trackers.paused()) return;
            for (var book : books()) book.burrows++;
            save();
        }));
        context.own(chat.on(context.featureId(), DianaLootPatterns.COINS, m -> {
            if (!active()) return;
            try {
                long amount = Math.round(Double.parseDouble(m.group("coins").replace(",", "")));
                window.coins();
                pendingRise = 0;
                long balance = values.get(BALANCE).orElse(-1L);
                // Crown publishes a percentage only after its first gain, and omits rounded zero.
                boolean diverted = balance >= 0 && values.get(PERCENT)
                        .orElse(100.0 * balance / DianaCrownWatch.MAX) < 100;
                coins(amount, diverted ? "crown" : "dug");
            } catch (NumberFormatException ignored) {
                // The reference accepts punctuation even in malformed amounts.
            }
        }));
        context.own(chat.on(context.featureId(), DianaLootPatterns.DYE, m -> {
            if (!self.equalsIgnoreCase(m.group("player"))) return;
            helmet.offer("Mythological Dye", settled -> {
                if (settled.outcome() != HelmetDrops.Outcome.DELETED)
                    drop(DianaDrops.DYE, settled.outcome().count(1), false, "chat", settled.outcome() == HelmetDrops.Outcome.DOUBLED);
                else if (active()) gambled(DianaDrops.DYE, 1, "deleted");
            });
        }));
        // When the helmet is on but was not read, the drop is counted already and its line corrects that.
        context.own(chat.on(context.featureId(), HelmetPatterns.DOUBLED, m -> gamble(m, true)));
        context.own(chat.on(context.featureId(), HelmetPatterns.DELETED, m -> gamble(m, false)));
        context.own(chat.on(context.featureId(), HelmetPatterns.DYE,
                m -> gamble(DianaDrops.DYE, 1, m.group("outcome").equals("DOUBLED"))));
        context.own(chat.on(context.featureId(), SackPatterns.SUPERCRAFTED, this::supercrafted));
        context.own(chat.on(context.featureId(), DianaLootPatterns.FISH,
                m -> drop("MYTH_THE_FISH", 1, false, "chat")));
    }

    private void listenForChanges(FeatureContext context) {
        context.on(ItemGained.class, e -> {
            if (window.pickup(clock.millis())) pickup(e);
            else if (clock.millis() - deathAt <= 1000) early.add(e);
        });
        // A craft that went to the inventory is in no sack line.
        context.on(InventoryShifted.class, e -> e.net().forEach((key, count) -> {
            if (count > 0) window.takeCrafted(DianaDrops.own(key), count, clock.millis());
        }));
        context.on(ChatReceived.class, this::sacks);
        context.on(PurseChanged.class, e -> {
            if (!active()) return;
            long rise = found.in(e);
            String kind = window.purse(clock.millis(), rise);
            // Sidebar and reward chat can arrive in either order.
            if (kind.equals("burrow") && settings.get(BURROW_COINS)) pendingRise = rise;
            if (kind.equals("scavenger") && settings.get(SCAVENGER)) coins(rise, kind);
            if (kind.isEmpty() && rise > 0 && rise <= 150000 && clock.millis() - deathAt <= 1000) {
                earlyRise = rise;
                earlyRiseAt = clock.millis();
            }
        });
    }

    private void pickup(ItemGained e) {
        String id = DianaDrops.own("ENCHANTED_BOOK".equals(e.id()) ? e.priceKey() : e.id());
        if (!drops.ids.contains(id) || !active()) return;
        long now = clock.millis();
        drop(id, e.count() - window.takeCrafted(id, e.count(), now), window.shared(now), "pickup");
    }

    private boolean diana(MobDied death) {
        return active() && creatures.bundled(creatures.resolve(death.name()));
    }

    private static long count(Map<String, Object> fields) {
        return fields.get("count") instanceof Number n ? n.longValue() : 1;
    }

    private boolean active() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("hub")
                && values.get(DianaCreatures.RITUAL).orElse(true);
    }

    /** Crafted items are no drop: the claws already counted turn into them, and the line that shows them is skipped. */
    private void supercrafted(TextMatch m) {
        if (!active()) return;
        String id = drops.resolve(prices, m.group("item").strip(), "");
        long count = m.group("amount") == null ? 1 : m.number("amount");
        if (id.isEmpty() || count <= 0) return;
        window.crafted(id, count, clock.millis());
        if (id.equals(DianaDrops.ENCHANTED)) compact(count);
    }

    private void compact(long batches) {
        prepare();
        if (trackers.paused()) return;
        for (var book : books()) book.compact(batches);
        save();
    }

    private void sacks(ChatReceived event) {
        long now = clock.millis();
        boolean loot = window.sack(now) || now - sharedAt <= 30000;
        if (event.hover().isEmpty() || !loot && !window.crafting(now) || !active()
                || !state.compiled(SackPatterns.SUMMARY).matcher(event.text()).matches()) return;
        var pattern = state.compiled(SackPatterns.ROW);
        var added = new LinkedHashMap<String, Long>();
        long removed = 0;
        for (String part : event.hover()) {
            for (String line : part.split("\\n")) {
                var row = pattern.matcher(line);
                if (!row.matches()) continue;
                String id = drops.resolve(prices, row.group("item").strip(), "");
                if (id.isEmpty()) continue;
                long amount = Long.parseLong(row.group("delta").replace(",", ""));
                if (amount > 0) added.merge(id, amount, Long::sum);
                else if (id.equals(DianaDrops.CLAW)) removed -= amount;
            }
        }
        for (var entry : added.entrySet()) {
            long crafted = window.takeCrafted(entry.getKey(), entry.getValue(), now);
            entry.setValue(entry.getValue() - crafted);
            if (entry.getKey().equals(DianaDrops.ENCHANTED)) removed -= crafted * 160;
        }
        if (!loot) return;
        long batches = Math.min(removed / 160, added.getOrDefault(DianaDrops.ENCHANTED, 0L));
        if (batches > 0) {
            compact(batches);
            added.merge(DianaDrops.ENCHANTED, -batches, Long::sum);
        }
        added.forEach((id, amount) -> drop(id, amount, window.shared(now), "sack"));
    }

    private void settleRise() {
        long amount = pendingRise;
        pendingRise = 0;
        if (amount > 0) coins(amount, "burrow");
    }

    private void coins(long amount, String kind) {
        if (amount <= 0) return;
        activity(true);
        if (!trackers.paused()) {
            for (var book : books()) book.coins(amount, kind.equals("crown"));
            if (!kind.equals("crown") || crownCounts(settings, prices)) earned(amount);
            save();
        }
        triggers.fire(Id.of(OUTPUT + "coins"), Map.of("coins", amount, "kind", kind));
        goal();
    }

    /** At the price of the moment, for the sum over all activities. The books are priced anew every time. */
    private void earned(String id, long count) {
        price(id).ifPresent(each -> earned(Math.round(each * count)));
    }

    private void earned(long coins) {
        if (coins != 0) tracker.count("value", coins);
    }

    private void drop(String id, long count, boolean shared, String source) { drop(id, count, shared, source, false); }

    /** @param doubled the helmet doubled it, which {@code count} already holds */
    private void drop(String id, long count, boolean share, String source, boolean doubled) {
        boolean shared = share && !DianaDrops.DUG_ONLY.contains(id);
        if (!active() || id.isEmpty() || count <= 0) return;
        long now = clock.millis();
        if (doubled) {
            // The halves can come one by one.
            window.chat(id, count / 2, now);
            window.chat(id, count / 2, now);
        } else if (source.equals("chat") || source.equals("shard")) window.chat(id, count, now);
        else if (window.duplicate(id, count, now)) return;
        if (shared && !settings.get(LOOT_SHARE)) return;
        if (source.equals("shard")) counted.claim(id, count);
        activity(true);
        // The player's pause holds the sums. What dropped is still told.
        if (!trackers.paused()) {
            for (var book : books()) book.add(id, count, shared);
            earned(id, count);
        }
        if (source.equals("chat") && !doubled) window.booked(id, count, shared, now);
        lastId = id;
        lastCount = count;
        save();
        String item = DianaDrops.title(id);
        var fields = new HashMap<String, Object>(Map.of("item", item, "id", id, "count", count,
                "lootshare", shared, "source", source));
        price(id).ifPresent(each -> {
            long value = Math.round(each * count);
            fields.put("value", value);
            if (settings.get(LINE) && value >= settings.get(MIN))
                alerts.asked(item + " · " + DianaCrownCard.compact(value) + (prices.valuation() == Valuation.NPC ? " NPC" : ""), 3);
        });
        triggers.fire(Id.of(OUTPUT + "drop"), fields);
        if (doubled) gambled(id, count / 2, "doubled");
        goal();
    }

    private void gamble(TextMatch m, boolean doubled) {
        gamble(drops.resolve(prices, m.group("item").strip(), ""), m.group("count") == null ? 1 : m.number("count"), doubled);
    }

    private void gamble(String id, long count, boolean doubled) {
        var drop = window.gamble(id, count, doubled, clock.millis());
        if (drop == null) return;
        for (var book : books()) {
            if (doubled) book.add(id, count, drop.shared());
            else book.remove(id, count, drop.shared());
        }
        earned(id, doubled ? count : -count);
        save();
        gambled(id, count, doubled ? "doubled" : "deleted");
        if (doubled) goal();
    }

    private void gambled(String id, long count, String result) {
        triggers.fire(Id.of(OUTPUT + "gamble"), Map.of("item", DianaDrops.title(id), "id", id, "count", count, "result", result));
    }

    private void goal() {
        long goal = settings.get(GOAL);
        if (goal == 0 || tracker.session("goal") > 0) return;
        long profit = summary(session).profit();
        if (profit >= goal) {
            tracker.add("goal", 1);
            triggers.fire(Id.of(OUTPUT + "goal"), Map.of("goal", goal, "profit", profit));
        }
    }

    private List<DianaLootBook> books() {
        return List.of(session, term, profile);
    }

    private DianaLootBook read(String key) {
        return DianaLootBook.decode(tracker.label(key).orElse(""));
    }

    private void load() {
        cache.clear();
        prefix = StreakBook.term(clock.millis());
        term = read(prefix + "loot");
        profile = read("profile");
        sessionStarted = tracker.session("events") > 0;
        session = sessionStarted ? read("session") : new DianaLootBook();
        lastId = "";
        recentUntil = 0;
        baseline();
    }

    private void releaseMobs() {
        if (demand != null) demand.close();
        demand = null;
    }

    private void baseline() {
        if (!active()) releaseMobs();
        else if (demand == null) demand = mobs.need();
        pendingRise = earlyRise = 0;
        sharedAt = deathAt = -60000;
        early.clear();
        window = new LootWindow();
        activeUntil = 0;
        refresh();
    }

    private void prepare() {
        if (sessionStarted && tracker.session("events") == 0) load();
        String next = StreakBook.term(clock.millis());
        if (!prefix.equals(next)) {
            prefix = next;
            term = read(prefix + "loot");
        }
    }

    private void activity(boolean visible) {
        prepare();
        long now = clock.millis();
        measure(now);
        measured = now;
        activeUntil = now + settings.get(PAUSE) * 60000;
        if (visible) recentUntil = now + 600000;
    }

    private boolean measure(long now) {
        long elapsed = Math.min(now, activeUntil) - measured;
        if (elapsed <= 0) return false;
        if (trackers.paused()) {
            measured += elapsed;
            return false;
        }
        for (var book : books()) book.millis += elapsed;
        measured += elapsed;
        return true;
    }

    private void tick() {
        if (!active()) return;
        long now = clock.millis();
        if (sessionStarted && tracker.session("events") == 0) {
            load();
            return;
        }
        if (pendingRise > 0 && now >= settleAt) settleRise();
        String before = prefix;
        prepare();
        if (measure(now)) {
            // Give the shared tracker store quiet time to flush between clock checkpoints.
            if (now >= activeUntil || now >= checkpoint) save();
            else refresh();
        } else if (!before.equals(prefix) || recentUntil > 0 && now >= recentUntil) refresh();
    }

    private void save() {
        if (!sessionStarted) {
            tracker.add("events", 1);
            sessionStarted = true;
        }
        checkpoint = clock.millis() + 15000;
        tracker.setLabel("session", session.encode());
        tracker.setLabel("profile", profile.encode());
        tracker.setLabel(prefix + "loot", term.encode());
        var worth = term.summary(this::price, false);
        if (worth.rows().isEmpty() || worth.rows().stream().anyMatch(row -> row.value() >= 0)) {
            tracker.setLabel(prefix + "worth", "v1," + worth.profit() + ","
                    + prices.valuation().name().toLowerCase(Locale.ROOT) + "," + worth.unknown());
        }
        refresh();
    }

    private OptionalDouble price(String id) {
        return cache.computeIfAbsent(id, key -> DianaDrops.price(key, prices::worthOf));
    }

    private DianaLootBook.Summary summary(DianaLootBook book) {
        return book.summary(this::price, crownCounts(settings, prices));
    }

    /** A crown only turns into coins at the Auction House, which a profile priced at the NPC does not have. */
    static boolean crownCounts(Settings settings, Prices prices) {
        return settings.get(CROWN) && prices.valuation() != Valuation.NPC;
    }

    private void number(String key, long value) {
        if (value > 0) numbers.get(key).set(value);
        else numbers.get(key).clear();
    }

    private void refresh() {
        if (clock.millis() >= recentUntil) recentUntil = 0;
        if (!active()) {
            numbers.values().forEach(ValuePublisher::clear);
            last.clear();
            recent.clear();
            card.clear();
            return;
        }
        var book = switch (settings.get(SCOPE)) {
            case "session" -> session;
            case "profile" -> profile;
            default -> term;
        };
        var selected = summary(book);
        long mayor = book == term ? selected.profit() : summary(term).profit();
        long total = book == profile ? selected.profit() : summary(profile).profit();
        number("profit", selected.profit());
        number("term_profit", mayor);
        number("profile_profit", total);
        number("per_hour", selected.rate());
        number("per_burrow", selected.each());
        number("burrows", book.burrows);
        number("coins", book.coins);
        number("crown_coins", book.crown);
        if (lastId.isEmpty()) {
            last.clear();
            number("last_value", 0);
        } else {
            last.set(DianaDrops.title(lastId));
            number("last_value", Math.round(price(lastId).orElse(0) * lastCount));
        }
        boolean content = book.burrows > 0 || selected.profit() > 0 || book.crown > 0 || !selected.rows().isEmpty();
        if (settings.get(HUD) && session.burrows > 0 && content) {
            var next = new DianaLootCard(selected, book.burrows, book.coins, book.crown, mayor, total,
                    settings.get(ROWS), prices.valuation() == Valuation.NPC, settings.get(DianaMagicFind.RARE));
            if (!next.equals(values.get(CARD).orElse(null))) card.set(next);
            if (recentUntil > 0) recent.set(true);
            else recent.clear();
        } else {
            card.clear();
            recent.clear();
        }
    }
}
