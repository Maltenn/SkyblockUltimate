package io.github.maltenn.skyblockultimate.domain.command;

import io.github.maltenn.skyblockultimate.api.command.Completion;
import io.github.maltenn.skyblockultimate.api.command.CompletionQuery;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.core.data.GameData;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import io.github.maltenn.skyblockultimate.domain.command.SocialCommands.Who;

/** Static indexes survive keystrokes. Session sources are small and read on demand. */
public final class SkyblockCompletions {
    /** A candidate that fits the question itself: an open invite comes before any favourite. */
    static final double FIRST = 100;

    static String canonical(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "travel" -> "warp";
            case "bazaar" -> "bz";
            case "getfromsacks" -> "gfs";
            case "recipe" -> "viewrecipe";
            case "w", "tell", "message" -> "msg";
            case "party" -> "p";
            case "guild" -> "g";
            case "friend" -> "f";
            default -> name.toLowerCase(Locale.ROOT);
        };
    }

    public record Options(boolean fuzzy, boolean tooltips, boolean learn, boolean warps, boolean items,
                          boolean contacts, boolean players, int limit) {
        boolean accepts(String command) {
            return switch (command) {
                case "warp" -> warps;
                case "bz", "viewrecipe", "gfs", "viewstash" -> items;
                case "call" -> contacts;
                default -> !SocialCommands.players(command) || players;
            };
        }
    }

    record Candidate(Completion value, String lower, FuzzyRank.Key key, FuzzyRank.Key alternative) {
        Candidate(Completion value) {
            this(value, value.text().toLowerCase(Locale.ROOT), FuzzyRank.key(value.text()), null);
        }

        Candidate(String text, String hint, double boost, boolean dim) {
            this(new Completion(text, Optional.ofNullable(hint), boost, dim));
        }
    }

    private static final List<String> FLOORS = List.of("one", "two", "three", "four", "five", "six", "seven");
    private static final List<Candidate> INSTANCES = instances();
    private static final int DUNGEONS = 2 * FLOORS.size();

    /** Found by the id and by its short name (f7, m7, t5). Ids as Odin MainCommand.kt sends them. */
    private static List<Candidate> instances() {
        List<Candidate> rows = new ArrayList<>();
        for (String prefix : List.of("", "master_")) {
            for (int i = 0; i < FLOORS.size(); i++) {
                rows.add(instance(prefix + "catacombs_floor_" + FLOORS.get(i), (prefix.isEmpty() ? "F" : "M") + (i + 1),
                        prefix.isEmpty() ? "The Catacombs" : "Master Mode"));
            }
        }
        var tiers = List.of("normal", "hot", "burning", "fiery", "infernal");
        for (int i = 0; i < tiers.size(); i++) rows.add(instance("kuudra_" + tiers.get(i), "T" + (i + 1), "Kuudra"));
        return List.copyOf(rows);
    }

    private static Candidate instance(String id, String shortName, String place) {
        return new Candidate(new Completion(id, Optional.of(shortName + " \u00b7 " + place), 0, false), id,
                FuzzyRank.key(id), FuzzyRank.key(shortName));
    }

    private List<WarpCatalog> warps = WarpCatalog.merge(List.of());
    private record Index(List<Candidate> recipes, List<Candidate> bazaar, List<Candidate> sacks) {}
    private volatile Index index = new Index(List.of(), List.of(), List.of());
    private final DecimalFormat decimal = new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT));
    private final CompletionMemory memory;
    private CompletionLearner learner;
    private StashWaiting stash = new StashWaiting();
    private SocialBook social = new SocialBook();
    String profile = "";
    private String island = "";
    private String self = "";

    public SkyblockCompletions(CompletionMemory memory, CompletionLearner learner) {
        this.memory = memory;
        this.learner = learner;
    }

    public void context(String profileId, String islandId, String ownName, CompletionLearner session) {
        profile = profileId;
        island = islandId;
        self = ownName;
        learner = session;
    }

    public void stash(StashWaiting current) {
        stash = current;
    }

    public void social(SocialBook current) {
        social = current;
    }

    public void data(GameData data) {
        warps = WarpCatalog.merge(data.islands());
    }

    public void items(Map<String, String> names, Set<String> products,
                      Function<String, OptionalDouble> buy, Function<String, OptionalDouble> sell) {
        var recipes = names.entrySet().stream().map(entry -> {
            String id = entry.getKey();
            var key = FuzzyRank.key(id);
            var name = FuzzyRank.key(entry.getValue());
            return new Candidate(new Completion(id, Optional.of(entry.getValue()), 0, false),
                    id.toLowerCase(Locale.ROOT), key, key.text().equals(name.text()) ? null : name);
        }).toList();
        List<Candidate> market = new ArrayList<>();
        List<Candidate> fallback = new ArrayList<>();
        for (String id : products) {
            String name = names.get(id);
            if (name == null) name = title(id);
            String hint = "Buy " + price(buy.apply(id)) + " · Sell " + price(sell.apply(id));
            market.add(new Candidate(name, hint, 0, false));
            fallback.add(new Candidate(name, "Bazaar · sack contents unknown", -1, true));
        }
        index = new Index(recipes, market, fallback);
    }

    private static String title(String id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.toLowerCase(Locale.ROOT).split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    private String price(OptionalDouble amount) {
        if (amount.isEmpty()) return "?";
        double n = amount.getAsDouble();
        int unit = 0;
        while (n >= 999.95 && unit < 4) {
            n /= 1000;
            unit++;
        }
        return decimal.format(n) + (unit == 0 ? "" : "kMBT".substring(unit - 1, unit));
    }

    void sent(CommandLine line, Options options) {
        String cmd = canonical(line.command());
        if (!options.learn || !options.accepts(cmd)) return;
        var args = new ArrayList<>(line.previousArgs());
        args.add(line.prefix());
        if (SocialCommands.players(cmd)) {
            int index = SocialCommands.grouped(cmd) ? 1 : 0;
            if (args.size() <= index || SocialCommands.who(cmd, args.subList(0, index)) == null) return;
            String name = args.get(index);
            if (!name.matches("[a-zA-Z0-9_]{1,16}") || name.equalsIgnoreCase(self)) return;
            memory.record(profile, "players", name);
            learner.players.merge(name, cmd.equals("msg") ? 4 : 1, Math::max);
            memory.record(profile, cmd, name);
        } else if (List.of("warp", "bz", "call", "gfs", "viewrecipe").contains(cmd)) {
            String value = args.getFirst().strip();
            if (cmd.equals("call")) {
                value = value.toLowerCase(Locale.ROOT);
                if (!value.isEmpty()) learner.contacts.add(value);
            }
            memory.record(profile, cmd, value);
        }
    }

    List<Candidate> candidates(CompletionQuery query) {
        String cmd = query.command();
        if (query.argIndex() == 0) {
            switch (cmd) {
                case "warp": return destinations();
                case "bz": return index.bazaar;
                case "viewrecipe": return index.recipes;
                case "gfs": return learner.sacks.stream().map(s -> new Candidate(s, "Seen in sacks", 1, false)).toList();
                case "call": return Stream.concat(learner.contacts.stream(), memory.names(profile, cmd).stream())
                        .map(s -> new Candidate(s, "Abiphone", 0, false)).toList();
                case "viewstash": return stash.candidates();
                case "p", "g", "f": return subcommands(query);
                case "show", "showitem", "showoff":
                    return SocialCommands.ITEMS.stream().map(s -> new Candidate(s, null, 0, false)).toList();
                case "joininstance": return INSTANCES;
                case "joindungeon": return INSTANCES.subList(0, DUNGEONS);
                case "joinkuudra": return INSTANCES.subList(DUNGEONS, INSTANCES.size());
                default: break;
            }
        }
        if (cmd.equals("gfs") && query.argIndex() == 1) {
            return List.of("1", "64", "160", "640").stream().map(s -> new Candidate(s, "<amount>", 0, false)).toList();
        }
        if (cmd.equals("f") && query.argIndex() == 1 && query.previousArgs().getFirst().equalsIgnoreCase("list")) {
            return List.of(new Candidate("best", null, 0, false));
        }
        Who who = SocialCommands.who(cmd, query.previousArgs());
        return who == null ? List.of() : names(who);
    }

    /** {@code /p Steve} invites Steve, so names join in once a letter is there. */
    private List<Candidate> subcommands(CompletionQuery query) {
        List<Candidate> rows = new ArrayList<>();
        for (String word : SocialCommands.SUBCOMMANDS.get(query.command())) rows.add(new Candidate(word, null, FIRST, false));
        if (query.command().equals("p") && !query.prefix().isEmpty()) rows.addAll(names(Who.NOT_PARTY));
        return rows;
    }

    private List<Candidate> names(Who who) {
        Set<String> friends = social.friends(memory), guild = social.guild(memory);
        List<Candidate> names = new ArrayList<>();
        // The names this place is about, if the game has shown any.
        switch (who) {
            case PARTY -> add(names, social.party(), "Party", 3);
            case INVITER -> add(names, social.inviters(), "Invited you", FIRST);
            case REQUESTER -> add(names, social.requests(), "Asked to be friends", FIRST);
            case FRIEND -> add(names, friends, "Friend", 2);
            case GUILD, MUTABLE -> add(names, guild, "Guild", 2);
            case ANYONE, NOT_PARTY, NOT_FRIEND, NOT_GUILD -> { }
        }
        if (who == Who.MUTABLE) names.add(new Candidate("everyone", "Whole guild", 1, false));
        if (names.size() > (who == Who.MUTABLE ? 1 : 0)) return names;

        learner.players.forEach((name, rank) -> add(names, List.of(name),
                switch (rank) { case 4 -> "DM"; case 3 -> "Party"; case 2 -> "Guild"; default -> "Recent"; }, rank));
        add(names, social.party(), "Party", 3);
        add(names, friends, "Friend", 2);
        add(names, guild, "Guild", 2);
        add(names, learner.island, "Island", 1);
        add(names, memory.names(profile, "players"), "Recent", 0);
        Collection<String> already = switch (who) {
            case NOT_PARTY -> social.party();
            case NOT_FRIEND -> friends;
            case NOT_GUILD -> guild;
            default -> List.of();
        };
        if (!already.isEmpty()) names.removeIf(row -> already.stream().anyMatch(row.value().text()::equalsIgnoreCase));
        return names;
    }

    private void add(List<Candidate> rows, Collection<String> names, String hint, double boost) {
        for (String name : names) {
            if (!name.equalsIgnoreCase(self)) rows.add(new Candidate(name, hint, boost, false));
        }
    }

    List<Candidate> fallback(CompletionQuery query) {
        return query.command().equals("gfs") && query.argIndex() == 0 ? index.sacks : List.of();
    }

    private List<Candidate> destinations() {
        List<Candidate> results = new ArrayList<>();
        for (WarpCatalog warp : warps) {
            Boolean unlocked = learner.unlocked.get(warp.warp());
            for (String alias : warp.aliases()) {
                if (unlocked == null) unlocked = learner.unlocked.get(alias);
            }
            boolean open = Boolean.TRUE.equals(unlocked);
            boolean epic = warp.epic() && !open;
            String hint = warp.name();
            if (unlocked != null) hint += open ? " · Unlocked" : " · Locked";
            if (epic) hint += " · Epic scroll (MVP+)";
            if (!open && !warp.requirement().isEmpty()) hint += " · " + warp.requirement();
            // The island value is Hypixel's mode (mining_3); the catalogue uses our ids (dwarven_mines).
            int boost = warp.island().equals(Islands.id(island)) ? -10 : open ? 2 : unlocked != null || epic ? -1 : 0;
            results.add(new Candidate(warp.warp(), hint, boost, epic));
            for (String alias : warp.aliases()) results.add(new Candidate(alias, hint, boost, epic));
        }
        return results;
    }
}
