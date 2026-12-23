package io.github.maltenn.skyblockultimate.domain.command;

import io.github.maltenn.skyblockultimate.api.command.Completion;
import io.github.maltenn.skyblockultimate.api.command.CompletionQuery;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.core.data.GameData;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/** Static indexes survive keystrokes. Session sources are small and read on demand. */
public final class SkyblockCompletions {
    static final List<String> SUBCOMMANDS = List.of("invite", "kick", "transfer", "promote", "demote",
            "list", "leave", "disband", "warp", "chat", "accept", "settings");
    static final List<String> PLAYERS = List.of("msg", "visit", "pv", "invite", "trade", "duel", "p", "g", "f");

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
                default -> !PLAYERS.contains(command) || players;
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

    private List<WarpCatalog> warps = WarpCatalog.merge(List.of());
    private record Index(List<Candidate> recipes, List<Candidate> bazaar, List<Candidate> sacks) {}
    private volatile Index index = new Index(List.of(), List.of(), List.of());
    private final DecimalFormat decimal = new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT));
    private final CompletionMemory memory;
    private CompletionLearner learner;
    private StashWaiting stash = new StashWaiting();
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

    static boolean playerArgument(String command, List<String> previous) {
        if (!PLAYERS.contains(command)) return false;
        return switch (command) {
            case "p", "g", "f" -> previous.size() == 1 && switch (command) {
                case "p" -> List.of("invite", "kick", "transfer", "promote", "demote", "accept")
                        .contains(previous.getFirst().toLowerCase(Locale.ROOT));
                case "g" -> previous.getFirst().equalsIgnoreCase("invite");
                default -> previous.getFirst().equalsIgnoreCase("add");
            };
            default -> previous.isEmpty();
        };
    }

    void sent(CommandLine line, Options options) {
        String cmd = canonical(line.command());
        if (!options.learn || !options.accepts(cmd)) return;
        var args = new ArrayList<>(line.previousArgs());
        args.add(line.prefix());
        if (PLAYERS.contains(cmd)) {
            int index = List.of("p", "g", "f").contains(cmd) ? 1 : 0;
            if (args.size() <= index || !playerArgument(cmd, args.subList(0, index))) return;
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
                case "p", "g": return SUBCOMMANDS.stream().map(s -> new Candidate(s, null, 0, false)).toList();
                case "f": return List.of(new Candidate("add", null, 0, false));
                default: break;
            }
        }
        if (cmd.equals("gfs") && query.argIndex() == 1) {
            return List.of("1", "64", "160", "640").stream().map(s -> new Candidate(s, "<amount>", 0, false)).toList();
        }
        if (!playerArgument(cmd, query.previousArgs())) return List.of();
        List<Candidate> names = new ArrayList<>();
        learner.players.forEach((name, rank) -> {
            if (!name.equalsIgnoreCase(self)) names.add(new Candidate(name,
                    switch (rank) { case 4 -> "DM"; case 3 -> "Party"; case 2 -> "Guild"; default -> "Recent"; },
                    rank, false));
        });
        for (String name : learner.island) {
            if (!name.equalsIgnoreCase(self)) names.add(new Candidate(name, "Island", 1, false));
        }
        for (String name : memory.names(profile, "players")) {
            if (!name.equalsIgnoreCase(self)) names.add(new Candidate(name, "Recent", 0, false));
        }
        return names;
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
