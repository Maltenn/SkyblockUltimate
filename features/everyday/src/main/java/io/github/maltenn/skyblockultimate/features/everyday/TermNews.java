package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SessionCard;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Perk;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Who took office since the player last looked, once per term and profile. The login card tells it with what the perks
 * are good for ({@link Waiting}); without that card it is one line.
 */
final class TermNews {
    static final ValueKey<Standing> STANDING = ValueKey.of("mayor.term_news", Standing.class);
    private static final Id TRACKER = Id.of("everyday.mayor");
    private static final String LABEL = "term_told";
    private static final String ANY = "";
    /** The mayor is the same on every profile: the one line about a term is for the first of them. */
    private static final AcrossWarps<AtomicReference<String>> SAID = new AcrossWarps<>(() -> new AtomicReference<>(""));

    /**
     * A perk as the player would use it.
     *
     * @param ended what is gone with it, or empty when nobody would miss it
     * @param habit what the player has to do for it to matter, or empty when it matters to everybody
     */
    private record Use(String perk, String action, String ended, String habit, int weight) {}

    /** Effects: docs/game/guides/mayors.md, "Every mayor, perk by perk". */
    private static final List<Use> USES = List.of(
            new Use("SLASHED Pricing", "half-price slayer quests", "Half-price slayer quests", "slayer", 9),
            new Use("Slayer XP Buff", "+25% Slayer XP", "", "slayer", 5),
            new Use("Pathfinder", "+20 Magic Find", "", "combat", 6),
            new Use("Mining Fiesta", "Mining Fiesta", "Mining Fiesta", "mining", 9),
            new Use("Molten Forge", "Forge 25% faster", "Faster Forge", "forge", 8),
            new Use("Mining XP Buff", "+60 Mining Wisdom", "", "mining", 5),
            new Use("Prospection", "faster mining minions", "", "mining", 1),
            new Use("Mythological Ritual", "Griffin burrows", "Griffin burrows", ANY, 7),
            new Use("Pet XP Buff", "faster pet levels", "", ANY, 4),
            new Use("Frenzied Growth", "faster pet levels", "", ANY, 4),
            new Use("Sharing is Caring", "3 Exp Share pets", "", ANY, 3),
            new Use("Huntress' Intuition", "+10 Tracking", "", "hunting", 2),
            new Use("Shopping Spree", "10× daily NPC limits", "10× daily NPC limits", ANY, 6),
            new Use("Stock Exchange", "Stonks Auctions", "Stonks Auctions", ANY, 4),
            new Use("Long Term Investment", "minister stands again", "", ANY, 2),
            new Use("Volume Trading", "bigger Shen's auctions", "", ANY, 1),
            new Use("Grand Feast", "Harvest Feast all term", "Grand Feast", "farming", 9),
            new Use("Pest Eradicator", "pests 20% sooner", "", "farming", 6),
            new Use("GOATed", "more contest medals", "", "farming", 5),
            new Use("Blooming Business", "better visitors", "", "farming", 4),
            new Use("Chivalrous Carnival", "Carnival", "Carnival", ANY, 6),
            new Use("Extra Event", "one more festival", "", ANY, 3),
            new Use("Sweet Benevolence", "+30% candy and gifts", "", ANY, 3),
            new Use("A Time for Giving", "Party Chests and Gifts", "", ANY, 2),
            new Use("Fishing Festival", "Fishing Festivals", "Fishing Festivals", "fishing", 9),
            new Use("Fishing XP Buff", "+50 Fishing Wisdom", "", "fishing", 5),
            new Use("Luck of the Sea 2.0", "+15 Sea Creature Chance", "", "fishing", 6),
            new Use("Double Trouble", "more double hooks", "", "fishing", 3),
            new Use("EZPZ", "+10 dungeon score", "", "dungeons", 8),
            new Use("Marauder", "dungeon chests 20% off", "", "dungeons", 7),
            new Use("Benediction", "stronger blessings", "", "dungeons", 2),
            new Use("Quad Taxes", "4× sales tax", "4× sales tax", ANY, 10),
            new Use("Turbo Minions", "double minion output", "Double minion output", ANY, 9),
            new Use("Moar Skillz", "+50% skill XP", "+50% skill XP", ANY, 8),
            new Use("Double Mobs HP", "mobs have double health", "Double mob health", ANY, 7),
            new Use("Perkpocalypse", "new perks every 6h", "", ANY, 9),
            new Use("Jerrypocalypse", "Hidden Jerries", "", ANY, 4),
            new Use("Statspocalypse", "+10% combat stats", "", "combat", 3));

    /** What a player does can be read from these. Without any, nobody knows yet what matters. */
    static final List<String> HABITS = List.of("slayer", "combat", "mining", "farming", "fishing", "dungeons", "hunting", "forge");

    /**
     * @param word what is saved once it was told
     * @param names the mayor and the minister
     * @param perks the names of the perks in office
     * @param gone the perks that ended since the player last heard of it
     * @param fresh whether this profile has not been told
     */
    record Standing(String word, String names, List<String> perks, List<String> gone, boolean fresh) {
        /** Best first: what the player does, or the biggest while that is not known. */
        List<String> actions(Predicate<String> habit) {
            return pick(perks, habit, false);
        }

        List<String> ended(Predicate<String> habit) {
            return pick(gone, habit, true);
        }

        /** What ended is this player's thing and nothing new is. */
        boolean loss(Predicate<String> habit) {
            return actions(habit).isEmpty() || !touches(perks, habit) && touches(gone, habit);
        }

        private static boolean touches(List<String> perks, Predicate<String> habit) {
            return uses(perks).anyMatch(use -> !use.habit.equals(ANY) && habit.test(use.habit));
        }
    }

    private static Stream<Use> uses(List<String> perks) {
        // Extra Event stands with its festival in brackets.
        return perks.stream().map(name -> name.replaceFirst(" \\(.*", ""))
                .flatMap(name -> USES.stream().filter(use -> new Perk(name, "").named(use.perk)));
    }

    private static List<String> pick(List<String> perks, Predicate<String> habit, boolean ended) {
        boolean unknown = HABITS.stream().noneMatch(habit);
        return uses(perks).filter(use -> unknown || use.habit.equals(ANY) || habit.test(use.habit))
                // What this player does comes before what everybody can use.
                .sorted(Comparator.comparing((Use use) -> unknown || use.habit.equals(ANY)).thenComparing(use -> -use.weight))
                .map(use -> ended ? use.ended : use.action).filter(text -> !text.isEmpty()).toList();
    }

    private final FeatureContext context;
    private final Values values;
    private final Settings settings;
    private final Alerts alerts;
    private final Tracker tracker;
    private final SessionCard card;
    private final ValuePublisher<Standing> standing;
    private final Setting<Boolean> switchedOn;
    /** For whom, and which term, a notice is on its way. */
    private String asked = "";

    TermNews(FeatureContext context, Setting<Boolean> switchedOn) {
        this.context = context;
        this.switchedOn = switchedOn;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        card = SessionCard.of(context);
        standing = context.own(values.publish(STANDING));
    }

    /** @param office who holds office now, or null while that is not known */
    void update(Snapshot office) {
        String profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        if (office == null || profile.isEmpty() || values.get(SkyblockValues.ALPHA).orElse(false)) {
            standing.clear();
            return;
        }
        var perks = Stream.concat(office.perks().stream(), office.minister().stream().map(m -> m.perk()))
                .map(Perk::name).map(TermNews::plain).toList();
        String names = office.name() + office.minister().map(m -> " + " + m.name()).orElse("");
        String word = office.year() + "|" + plain(names) + "|" + String.join("|", perks);
        String told = tracker.label(LABEL).orElse("");
        // The first term this profile meets is no change, and neither is a correction within a term.
        if (told.isEmpty() || !settings.get(switchedOn) || year(told).equals(year(word))) {
            if (!told.equals(word)) tracker.setLabel(LABEL, word);
            told = word;
        }
        // Nobody rules twice in a row, so this is the last term's answer under a new date.
        if (!told.equals(word) && mayor(told).equals(mayor(word)) && next(told, word)) {
            standing.clear();
            return;
        }
        boolean fresh = !told.equals(word);
        List<String> gone = new ArrayList<>(fresh ? Arrays.stream(told.split("\\|")).skip(2).toList() : List.of());
        gone.removeAll(perks);
        // Jerry brings these back for six hours at a time, so they are not over.
        if (perks.contains("Perkpocalypse")) gone.removeIf(TermNews::borrowed);
        var next = new Standing(word, names, perks, List.copyOf(gone), fresh);
        if (!next.equals(values.get(STANDING).orElse(null))) standing.set(next);
        if (fresh && !asked.equals(profile + word)) {
            asked = profile + word;
            card.unlessCarried(context.scheduler(), SessionCard.MAYOR, () -> tell(profile, next));
        }
    }

    private static String plain(String text) {
        return text.replace('|', ' ');
    }

    private static String year(String word) {
        return word.substring(0, Math.max(0, word.indexOf('|')));
    }

    private static String mayor(String word) {
        String[] parts = word.split("\\|");
        return parts.length < 2 ? "" : parts[1].split(" \\+ ")[0];
    }

    private static boolean next(String told, String word) {
        try {
            return Integer.parseInt(year(told)) + 1 == Integer.parseInt(year(word));
        } catch (NumberFormatException damaged) {
            return false;
        }
    }

    /** docs/game/guides/mayors.md: Diaz and Foxy are not in his rotation, and the Grand Feast does not run. */
    private static boolean borrowed(String perk) {
        return !perk.equals("Grand Feast") && Stream.of("Aatrox", "Cole", "Diana", "Finnegan", "Marina", "Paul")
                .anyMatch(mayor -> ElectionReadings.BORROWED.get(mayor).contains(perk));
    }

    private void tell(String profile, Standing news) {
        if (values.get(SkyblockValues.PROFILE_ID).filter(profile::equals).isEmpty() || !untold(tracker, news)) return;
        say(values, alerts, tracker, news);
    }

    static void say(Values values, Alerts alerts, Tracker tracker, Standing news) {
        boolean known = SAID.of(values).get().equals(news.word);
        told(values, tracker, news);
        if (known) return;
        String words = "New mayor · " + news.names;
        if (!alerts.hold("mayor", words, false)) alerts.line(words + " · /sbu today", 4);
    }

    static Tracker tracker(FeatureContext context) {
        return context.service(Trackers.class).tracker(TRACKER);
    }

    static boolean untold(Tracker tracker, Standing news) {
        return !tracker.label(LABEL).orElse("").equals(news.word);
    }

    static void told(Values values, Tracker tracker, Standing news) {
        SAID.of(values).set(news.word);
        tracker.setLabel(LABEL, news.word);
    }

    /** Two on a row. */
    static String row(List<String> words, int from) {
        return words.stream().skip(from).limit(2).collect(Collectors.joining(", "));
    }
}
