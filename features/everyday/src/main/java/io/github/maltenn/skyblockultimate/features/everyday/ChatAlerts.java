package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextLeaving;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.DyePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops.Outcome;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatDisplay;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.*;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

/**
 * Built-in chat alerts (roadmap A5): a title and a sound for rare drops and for a server about to
 * restart. Each also fires a trigger ({@code drop.rare}, {@code server.restarting}) for rules and
 * quests. Players add their own alerts as rules ({@code /sbu rule}).
 *
 * <p>The restart notice still needs a chat recording.
 */
@RegisterFeature(id = "everyday.chat_alerts")
public final class ChatAlerts implements Feature {
    /** Source: SkyHanni RareDropMessages.kt and RngDropEnum.kt, Skyblocker RareDropSpecialEffects.java and SkyBlockIcons.java, SBO Tracker.kt; OBSERVED */
    public static final TextPattern RARE_DROP = TextPattern.of(
            "chat.everyday.rare_drop",
            "(?:\\p{Co} *)?(?<kind>(?:RARE|VERY RARE|CRAZY RARE|INSANE|PRAY TO RNGESUS|PET) DROP!) +"
                    + "(?:You (?<how>dug out|dropped) (?:an? |the )?(?:(?<dcount>[1-9][\\d,]{0,11})x )?"
                    + "(?<ditem>[^!:()\\[\\]]+?)!"
                    + "|[\\[(]? *(?:(?<count>[1-9][\\d,]{0,11})x +)?[\\[(]?"
                    + "(?<item>[^:()\\[\\]]+?(?: \\([^()+:]+\\))?)[\\])]?(?: x(?<xcount>[1-9]\\d{0,5}))?"
                    + "(?: +[\\[(]\\+(?:(?<mf>\\d[\\d,]{0,17})%? *(?:[✯\\p{Co}] *)?Magic Find"
                    + "|(?<bonus>\\d[\\d,]{0,17}(?:\\.\\d+)?) *[☘\\p{Co}]?)[\\])])?)",
            "RARE DROP! Enchanted Ender Pearl (+120% ✯ Magic Find)", "CRAZY RARE DROP! Judgement Core",
            "VERY RARE DROP! Summoning Eye",
            "RARE DROP! Enchanted Book",
            "RARE DROP! Enchanted Book (+208% ✯ Magic Find)",
            "RARE DROP! Enchanted Book (+208 ✯ Magic Find)",
            "RARE DROP! Enchanted Book (+208%  Magic Find)",
            "RARE DROP! You dug out a Griffin Feather!",
            "RARE DROP! You dropped 48x Enchanted Melon Slice!",
            "RARE DROP! Mutant Nether Wart x9 (+134)",
            "RARE DROP! Wings of Harmony Vinyl (+139.5)",
            "RARE DROP! Not Just a Pest Vinyl (Cocoaleech)",
            "RARE DROP! DynaMITES Vinyl (+130)",
            "RARE DROP! Enchanted Book (+208%  Magic Find)",
            "RARE DROP! Mutant Nether Wart x9 (+134)",
            "RARE DROP! Wings of Harmony Vinyl (+139.5)",
            "RARE DROP! DynaMITES Vinyl (+130)",
            "PET DROP! Baby Yeti (+168% ✯ Magic Find)",
            "PET DROP! Baby Yeti (+168 ✯ Magic Find)",
            "PET DROP! Slug (+1300☘)",
            "PET DROP! Rat",
            "RARE DROP! Sorrow (+183 Magic Find)",
            "RARE DROP! You dug out a Mythos Fragment!",
            "PRAY TO RNGESUS DROP! Judgement Core",
            "VERY RARE DROP! (2x Foul Flesh)",
            "CRAZY RARE DROP! (Scythe Blade) (+250% ✯ Magic Find)",
            "RARE DROP! (Revenant Viscera) (+124% ✯ Magic Find)",
            "INSANE DROP! Judgement Core",
            "CRAZY RARE DROP! [Brimstone Handle] (+140% ✯ Magic Find)",
            "RARE DROP! Foul Flesh (+208%\uE01A Magic Find)",
            "\uE01A RARE DROP! Foul Flesh",
            "RARE DROP! Sorrow (+210%  Magic Find)", "RARE DROP! Sorrow (+210  Magic Find)",
            "RARE DROP! Plasma (+183 Magic Find)", "PET DROP! Slug (+78)", "PET DROP! Slug (+140)");
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern SERVER_RESTART = TextPattern.anchored(
            "chat.everyday.server_restart", "This server will restart soon",
            "\\[Important\\] This server will restart soon: (?<reason>.+)",
            "[Important] This server will restart soon: Scheduled Reboot");
    /** Which drops get a title: all rare drops, or only the rarer kinds. */
    public static final Setting<String> DROP_LEVEL = Setting.choice("everyday.chat_alerts.drops", "very_rare",
            "off", "rare", "very_rare", "crazy_rare");
    public static final Setting<Boolean> RESTART = Setting.toggle("everyday.chat_alerts.restart", true);

    private static final String PREFIX = "everyday.chat_alerts.";
    public static final Setting<Boolean> PETS = Setting.toggle(PREFIX + "pets", true);
    public static final Setting<String> ALWAYS = Setting.text(PREFIX + "always", "").main();
    public static final Setting<String> NEVER = Setting.text(PREFIX + "never", "").main();
    public static final Setting<String> TITLE_TEXT = Setting.text(PREFIX + "title_text", "{name}{doubled_text}");
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", false);
    public static final Setting<String> LINE_TEXT = Setting.text(PREFIX + "line_text",
            "{name}{count_text}{doubled_text} · #{total}{ls_text}{value_text} · {gap_text}").onlyIf(LINE);
    public static final Setting<Boolean> SHARE = Setting.toggle(PREFIX + "share", true);
    public static final Setting<String> SHARE_TOKEN = Setting.text(PREFIX + "share_token", "!drop").onlyIf(SHARE);
    public static final Setting<Long> SHARE_MINUTES = Setting.wholeNumber(PREFIX + "share_minutes", 5, 1, 60).onlyIf(SHARE);
    public static final Setting<String> SHARE_TEXT = Setting.text(PREFIX + "share_text",
            "RARE DROP! {name}{count_text}{mf_text} #{total}").onlyIf(SHARE);
    public static final Setting<Long> CARD_ROWS = Setting.wholeNumber(PREFIX + "card_rows", 5, 1, 10);

    /** The rarity of a pet and the enchantment of a book, written into Hypixel's own line. */
    public static final Setting<Boolean> FULL_NAMES = Setting.toggle(PREFIX + "full_names", true);

    /** The dropped item across the screen, as a totem that saves you. */
    public static final Setting<Boolean> ANIMATION = DropAnimation.ON;

    /** How long a book may take to arrive after its line. */
    private static final int BOOK_TICKS = 20;
    private static final long BOOK_MS = 1000;
    /** Announced by fishing.treasure. */
    private static final String TREASURE_DYE = "Treasure Dye";

    static final ValueKey<Long> DOUBLED = ValueKey.of("drop.helmet_doubled", Long.class);
    static final ValueKey<Long> DELETED = ValueKey.of("drop.helmet_deleted", Long.class);
    static final ValueKey<Double> NET = ValueKey.of("drop.helmet_net", Double.class);
    static final ValueKey<Long> SESSION = ValueKey.of("drop.session_count", Long.class);
    static final ValueKey<Double> VALUE = ValueKey.of("drop.session_value", Double.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("drop.total_count", Long.class);
    static final ValueKey<String> LAST = ValueKey.of("drop.last_item", String.class);
    static final ValueKey<Double> LAST_VALUE = ValueKey.of("drop.last_value", Double.class);

    private Tracker tracker;
    private Prices prices;
    private Settings settings;
    private Alerts alerts;
    private OneVoice voice;
    private Scheduler scheduler;
    private Triggers triggers;
    private InstantSource clock;
    private DropBook book;
    private DropShare share;
    private static final Kept<DropWords> WORDS = new Kept<>(DropWords::new);
    private DropWords words;
    private ChatDisplay display;
    private HelmetDrops helmet;
    private DropAnimation animation;
    /** Nothing can wait any longer: a warp ends the feature. */
    private boolean closing;
    private final Deque<UnnamedBook> books = new ArrayDeque<>();
    private String lastBook;
    private long lastBookAt;
    /** Two unnamed books at once: which line is which book is a guess, so chat stays plain. */
    private long crowdedUntil;
    private Long sharedAt;
    private boolean betweenProfiles;
    private ValuePublisher<Long> session, total;
    private ValuePublisher<Double> value, lastValue, net;
    private ValuePublisher<Long> doubled, deleted;
    private ValuePublisher<String> last;
    private ValuePublisher<DropCard> card;

    private record UnnamedBook(DropLine line, Outcome outcome, long at) {}

    private static final List<String> ORDER = List.of("RARE DROP!", "VERY RARE DROP!", "CRAZY RARE DROP!",
            "INSANE DROP!", "PRAY TO RNGESUS DROP!");

    @Override
    public void activate(FeatureContext context) {
        ChatPatterns chat = context.service(ChatPatterns.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        scheduler = context.scheduler();
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        for (var setting : List.of(DROP_LEVEL, RESTART, PETS, ALWAYS, NEVER, TITLE_TEXT, LINE, LINE_TEXT,
                SHARE, SHARE_TOKEN, SHARE_MINUTES, SHARE_TEXT, CARD_ROWS, FULL_NAMES)) settings.get(setting);
        tracker = context.service(Trackers.class).tracker(Id.of("everyday_drops"));
        Values values = context.service(Values.class);
        session = context.own(values.publish(SESSION));
        total = context.own(values.publish(TOTAL));
        value = context.own(values.publish(VALUE));
        last = context.own(values.publish(LAST));
        lastValue = context.own(values.publish(LAST_VALUE));
        doubled = context.own(values.publish(DOUBLED));
        deleted = context.own(values.publish(DELETED));
        net = context.own(values.publish(NET));
        card = context.own(values.publish(DropCard.VIEW));
        share = new DropShare(settings, clock, triggers);
        animation = new DropAnimation(context);
        context.own(context.service(TextInputs.class).add(context.featureId(), share));
        context.own(context.service(Hud.class).add(DropCard.widget()));
        betweenProfiles = false;
        reload();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // The tracker retains its last profile until a new ID arrives.
            if (id.isEmpty() && helmet != null) {
                helmet.settleAll();
                while (!books.isEmpty()) unnamed();
            }
            betweenProfiles = id.isEmpty();
            reload();
        }));
        context.scheduler().every(20, this::refresh);
        context.own(triggers.listen(Id.of("fishing.lootshare_received"), ignored -> sharedAt = clock.millis()));
        display = context.service(ChatDisplay.class);
        words = WORDS.open(context);
        context.own(display.add(context.featureId(),
                line -> settings.get(FULL_NAMES) ? words.decorate(line) : ChatFilter.Decision.KEEP));
        context.own(settings.onChange(FULL_NAMES, ignored -> display.invalidate()));
        for (var pattern : PetLinePatterns.ALL) {
            context.own(chat.on(context.featureId(), pattern, m -> petWord(m, "pet")));
        }
        var dyes = new DyeFinds(context);
        context.own(chat.on(context.featureId(), RARE_DROP, m -> {
            DropLine line = DropLine.of(m);
            if (line.pet()) petWord(m, m.group("item") == null ? "ditem" : "item");
            offer(context, line, clock.millis());
        }));
        context.own(chat.on(context.featureId(), DyePatterns.FOUND, m -> dye(dyes, m, false)));
        context.own(chat.on(context.featureId(), DyePatterns.SHARED, m -> dye(dyes, m, true)));
        context.on(ItemGained.class, this::gained);
        context.own(chat.on(context.featureId(), SERVER_RESTART, m -> {
            triggers.fire(io.github.maltenn.skyblockultimate.api.Id.of("server.restarting"),
                    Map.of("reason", m.group("reason")));
            if (settings.get(RESTART)) {
                alerts.notice("minecraft:nether_star", "Server restarting soon", 4);
                alerts.sound(Alerts.Sound.WARNING);
            }
        }));
        books.clear();
        lastBook = null;
        context.own((Subscription) () -> {
            while (!books.isEmpty()) unnamed();
        });
        // Last, so that it closes first: what it still holds may be a book.
        helmet = HelmetDrops.open(context);
        // After the helmet's own: what it held may be a book.
        context.on(GameContextLeaving.class, ignored -> {
            while (!books.isEmpty()) unnamed();
        });
        closing = false;
        context.own((Subscription) () -> {
            closing = true;
            dyes.close();
        });
    }

    private void petWord(TextMatch match, String group) {
        if (words.pet(match, group, clock.millis()) && settings.get(FULL_NAMES)) display.invalidate();
    }

    private void dye(DyeFinds dyes, TextMatch match, boolean shared) {
        long at = clock.millis();
        helmet.offer(match.group("dye"), settled -> dyes.found(match.group("player"),
                () -> drop(DropLine.dye(match), settled.outcome(), at, shared, false)));
    }

    /** Counted once the helmet and, for a book without a name, the book itself have had their say. */
    private void offer(FeatureContext context, DropLine line, long at) {
        helmet.offer(line.item(), settled -> {
            DropLine named = line.as(settled.item(), line.count());
            if (!DropNames.unnamedBook(named.item())) {
                if (DropNames.unnamedBook(line.item())) {
                    DropNames.bookTitle(named.item()).ifPresent(title -> bookWord(line, title, at));
                }
                drop(named, settled.outcome(), at, false, false);
                return;
            }
            var book = new UnnamedBook(named, settled.outcome(), at);
            // A slayer's line can come just after its book.
            if (books.isEmpty() && lastBook != null && at >= lastBookAt && at - lastBookAt <= BOOK_MS) {
                String key = lastBook;
                lastBook = null;
                name(book, key);
                return;
            }
            if (!books.isEmpty()) crowdedUntil = clock.millis() + 2 * BOOK_MS;
            books.addLast(book);
            if (closing) return;
            context.scheduler().after(BOOK_TICKS, () -> {
                if (books.remove(book)) drop(book.line, book.outcome, book.at, false, false);
            });
        });
    }

    private void gained(ItemGained event) {
        if (event.priceKey() == null || DropNames.titleOf(event.priceKey()).isEmpty()) return;
        if (books.isEmpty()) {
            lastBook = event.priceKey();
            lastBookAt = clock.millis();
        } else {
            name(books.removeFirst(), event.priceKey());
        }
    }

    private void name(UnnamedBook book, String priceKey) {
        String title = DropNames.titleOf(priceKey).orElseThrow();
        if (clock.millis() >= crowdedUntil) bookWord(book.line, title, book.at);
        drop(book.line.as(DropNames.BOOK + " (" + title + ")", book.line.count()), book.outcome, book.at, false, true);
    }

    private void unnamed() {
        var book = books.removeFirst();
        drop(book.line, book.outcome, book.at, false, false);
    }

    private void bookWord(DropLine line, String title, long at) {
        if (words.book(line.raw(), title, at) && settings.get(FULL_NAMES)) display.invalidate();
    }

    private void reload() {
        sharedAt = null;
        share.reset();
        book = betweenProfiles ? new DropBook() : DropBook.load(tracker.label("book").orElse(""));
        refresh();
    }

    private void refresh() {
        if (betweenProfiles) {
            session.clear();
            value.clear();
            total.clear();
            last.clear();
            lastValue.clear();
            card.clear();
            doubled.clear();
            deleted.clear();
            net.clear();
            return;
        }
        var helmetStats = new DropCard.Helmet((long) tracker.session("helmet_doubled"),
                (long) tracker.session("helmet_deleted"), tracker.session("helmet_won") - tracker.session("helmet_lost"));
        doubled.set(helmetStats.doubled());
        deleted.set(helmetStats.deleted());
        net.set(helmetStats.net());
        long drops = (long) tracker.session("drops");
        double coins = tracker.session("value");
        session.set(drops);
        value.set(coins);
        total.set((long) tracker.total("drops"));
        var recent = book.recent();
        if (recent.isEmpty()) {
            last.clear();
            lastValue.clear();
            card.clear();
            return;
        }
        last.set(recent.getFirst().item());
        recent.getFirst().value().ifPresentOrElse(lastValue::set, lastValue::clear);
        int limit = Math.min(recent.size(), settings.get(CARD_ROWS).intValue());
        card.set(new DropCard(recent.subList(0, limit), clock.millis() / 1000, drops, coins, prices.valuation() == Valuation.NPC, helmetStats));
    }

    private void drop(DropLine dropped, Outcome outcome, long now, boolean lootshared, boolean namedByItem) {
        String item = dropped.item();
        if (betweenProfiles || item.isBlank()) return;
        var id = DropNames.priceKey(dropped, prices);
        var price = id.map(prices::worthOf).orElse(OptionalDouble.empty());
        if (outcome != Outcome.KEPT) {
            tracker.add(outcome == Outcome.DOUBLED ? "helmet_doubled" : "helmet_deleted", 1);
            price.ifPresent(each -> tracker.add(outcome == Outcome.DOUBLED ? "helmet_won" : "helmet_lost",
                    each * dropped.count()));
        }
        if (outcome == Outcome.DELETED) {
            deleted(dropped, price);
            return;
        }
        DropLine line = dropped.as(item, outcome.count(dropped.count()));
        boolean shared = lootshared || sharedAt != null && now >= sharedAt && now - sharedAt <= 3000 && !line.dug();
        var seen = book.record(line, price, shared, now);
        tracker.setLabel("book", book.save());
        tracker.add("drops", 1);
        String counter = "item:" + item.toLowerCase(Locale.ROOT);
        tracker.add(counter, line.count());
        Map<String, Object> fields = new HashMap<>();
        fields.put("kind", line.kind());
        fields.put("item", item);
        fields.put("name", line.name());
        line.petRarity().ifPresent(r -> fields.put("pet_rarity", r.display()));
        fields.put("doubled", outcome == Outcome.DOUBLED);
        fields.put("named_by_item", namedByItem);
        fields.put("line", line.raw());
        fields.put("rarity", line.rarity());
        fields.put("count", line.count());
        line.magicFind().ifPresent(n -> fields.put("magic_find", n));
        line.bonus().ifPresent(n -> fields.put("bonus", n));
        id.ifPresent(key -> fields.put("item_id", key));
        price.ifPresent(each -> {
            double amount = each * line.count();
            tracker.add("value", amount);
            fields.put("price", each);
            fields.put("value", amount);
        });
        fields.put("total", seen.total());
        fields.put("ls_total", seen.lsTotal());
        fields.put("session", (long) tracker.session(counter));
        fields.put("lootshare", shared);
        fields.put("first", seen.first());
        seen.sinceMs().ifPresent(n -> fields.put("since_seconds", n / 1000));
        seen.dropsSince().ifPresent(n -> fields.put("drops_since", n));
        seen.bestMf().ifPresent(n -> fields.put("best_magic_find", n));
        seen.avgMf().ifPresent(n -> fields.put("average_magic_find", n));
        refresh();
        triggers.fire(Id.of("drop.rare"), Map.copyOf(fields));

        fields.put("count_text", line.count() > 1 ? " ×" + line.count() : "");
        fields.put("doubled_text", outcome == Outcome.DOUBLED ? " · doubled" : "");
        fields.put("mf_text", line.magicFind().isPresent() ? " +" + fields.get("magic_find") + "% MF" : "");
        fields.put("ls_text", shared ? " loot share" : "");
        fields.put("value_text", price.isPresent() ? " · " + Format.shortNumber(price.getAsDouble() * line.count()) + (prices.valuation() == Valuation.NPC ? " NPC" : " coins") : "");
        fields.put("gap_text", seen.first() ? "first on this profile"
                : "after " + DropTemplate.time(seen.sinceMs().orElseThrow() / 1000)
                        + ", " + seen.dropsSince().orElseThrow() + " drops between");
        share.remember(fields, now);
        // Its own feature already says the Treasure Dye.
        if (!announced(line) || item.equals(TREASURE_DYE)) return;
        String words = text(settings, TITLE_TEXT), news = OneVoice.drop(item);
        Runnable notice = () -> {
            alerts.notice("minecraft:nether_star", DropTemplate.fill(words, fields), 3);
            voice.tell(news);
        };
        // The Collection log may be about to show this drop. What the player asked for by name or in own words stays.
        if (listed(ALWAYS, line) || !words.equals(TITLE_TEXT.defaultValue())) notice.run();
        else voice.unlessPromised(scheduler, news, notice);
        alerts.sound(ORDER.indexOf(line.kind()) >= 3 || line.rarity().equals(DropLine.DYE) ? Alerts.Sound.HUGE : Alerts.Sound.RARE);
        animation.show(DropNames.picture(line, id));
        if (settings.get(LINE)) alerts.chat(DropTemplate.fill(text(settings, LINE_TEXT), fields), hover(seen));
    }

    /** The player never had it: no history, no price, no {@code drop.rare}. */
    private void deleted(DropLine line, OptionalDouble price) {
        refresh();
        Map<String, Object> fields = new HashMap<>(Map.of("item", line.item(), "name", line.name(),
                "count", line.count(), "kind", line.kind()));
        price.ifPresent(each -> fields.put("value", each * line.count()));
        triggers.fire(Id.of("drop.deleted"), Map.copyOf(fields));
        if (announced(line)) {
            alerts.line(line.name() + " deleted" + (price.isPresent() ? " · "
                    + Format.shortNumber(price.getAsDouble() * line.count()) : ""), 3);
        }
    }

    private boolean announced(DropLine line) {
        if (listed(NEVER, line)) return false;
        String level = settings.get(DROP_LEVEL);
        return listed(ALWAYS, line) || shouldShow(line.kind(), level) || line.pet() && settings.get(PETS)
                || line.rarity().equals(DropLine.DYE) && !level.equals("off");
    }

    private static String hover(DropBook.Seen seen) {
        var date = Instant.ofEpochMilli(seen.firstMs()).atZone(ZoneId.systemDefault()).toLocalDate();
        String gaps = seen.first() ? "—" : DropTemplate.time(seen.shortestGapMs().orElseThrow() / 1000)
                + " / " + DropTemplate.time(seen.avgGapMs().orElseThrow() / 1000);
        String mf = seen.bestMf().isEmpty() ? "—" : seen.bestMf().getAsLong() + " / "
                + Format.shortNumber(seen.avgMf().orElseThrow());
        return "Lifetime " + seen.total() + " · From loot share " + seen.lsTotal() + "\nFirst seen " + date
                + "\nGap (shortest / average) " + gaps + "\nMagic Find (best / average) " + mf
                + "\nKnown value " + Format.shortNumber(seen.coins()) + " coins";
    }

    private boolean listed(Setting<String> list, DropLine line) {
        for (String part : settings.get(list).split(",")) {
            String entry = part.strip();
            if (line.item().equalsIgnoreCase(entry) || line.name().equalsIgnoreCase(entry)) return true;
        }
        return false;
    }

    static String text(Settings settings, Setting<String> key) {
        String value = settings.get(key);
        return value.isBlank() ? key.defaultValue() : value;
    }

    static boolean shouldShow(String kind, String level) {
        int need = switch (level) {
            case "rare" -> 0;
            case "very_rare" -> 1;
            case "crazy_rare" -> 2;
            default -> Integer.MAX_VALUE;
        };
        return ORDER.indexOf(kind) >= need;
    }
}
