package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.core.studio.Names.Kind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Makes a plain name out of an id. {@code combat.kuudra_build_piles_left} of the feature "Ballista build" is
 * "Piles left", and the event {@code garden.pest_bonus_ended} is "Pest bonus ends". What no rule can know has a
 * line in {@code names.tsv}.
 */
final class NameWords {
    /** The first part of an id that only says where in the mod it belongs. */
    static final Map<String, String> AREAS = Map.ofEntries(Map.entry("skyblock", "SkyBlock"), Map.entry("clock", "Clock"),
            Map.entry("event", "SkyBlock events"), Map.entry("sbu", "Mod"), Map.entry("world", "World"), Map.entry("items", "Items"),
            Map.entry("fishing", "Fishing"), Map.entry("dungeon", "Dungeons"), Map.entry("dungeons", "Dungeons"),
            Map.entry("foraging", "Foraging"), Map.entry("combat", "Combat"), Map.entry("slayer", "Slayer"),
            Map.entry("garden", "Garden"), Map.entry("mining", "Mining"), Map.entry("everyday", "Everyday"),
            Map.entry("performance", "Performance"), Map.entry("social", "Social"), Map.entry("player", "You"),
            Map.entry("hypixel", "Server"), Map.entry("share", "Sharing"), Map.entry("privacy", "Streamer mode"),
            Map.entry("mayor", "Mayor"));

    /** Words of the code, and what a player calls them. */
    private static final Map<String, String> SAID = Map.ofEntries(Map.entry("xp", "XP"), Map.entry("exp", "XP"), Map.entry("hp", "health"),
            Map.entry("npc", "NPC"), Map.entry("npcs", "NPCs"), Map.entry("dps", "DPS"), Map.entry("fps", "FPS"), Map.entry("tps", "TPS"),
            Map.entry("bps", "blocks per second"), Map.entry("rng", "RNG"), Map.entry("hotm", "HotM"), Map.entry("hotf", "HotF"),
            Map.entry("id", "ID"), Map.entry("eta", "time left"), Map.entry("ms", "milliseconds"), Map.entry("millis", "milliseconds"),
            Map.entry("mf", "Magic Find"), Map.entry("mp", "Accessory Power"), Map.entry("ah", "Auction House"), Map.entry("bin", "BIN"),
            Map.entry("pv", "profile viewer"), Map.entry("hud", "card"), Map.entry("avg", "average"), Map.entry("attr", "attribute"),
            Map.entry("temp", "temperature"), Map.entry("pb", "personal best"), Map.entry("kc", "kills"), Map.entry("bz", "Bazaar"),
            Map.entry("diana", "Diana"), Map.entry("kuudra", "Kuudra"), Map.entry("bazaar", "Bazaar"), Map.entry("skyblock", "SkyBlock"),
            Map.entry("garden", "Garden"), Map.entry("arachne", "Arachne"), Map.entry("livid", "Livid"), Map.entry("bonzo", "Bonzo"),
            Map.entry("fetchur", "Fetchur"), Map.entry("jerry", "Jerry"), Map.entry("croesus", "Croesus"), Map.entry("mythos", "Mythos"),
            Map.entry("griffin", "Griffin"), Map.entry("sphinx", "Sphinx"), Map.entry("crimson", "Crimson Isle"), Map.entry("rift", "Rift"),
            Map.entry("wither", "Wither"), Map.entry("goldor", "Goldor"), Map.entry("nessie", "Nessie"), Map.entry("bobbin", "Bobbin' Time"),
            Map.entry("legion", "Legion"), Map.entry("chumcap", "Chum Cap"), Map.entry("scatha", "Scatha"), Map.entry("scathas", "Scathas"),
            Map.entry("trevor", "Trevor"), Map.entry("volt", "Volt"), Map.entry("volts", "Volts"), Map.entry("ubik", "Ubik's Cube"),
            Map.entry("bacte", "Bacte"), Map.entry("hoppity", "Hoppity"), Map.entry("hitman", "Hitman"), Map.entry("odger", "Odger"),
            Map.entry("museum", "Museum"), Map.entry("catacombs", "Catacombs"), Map.entry("mimic", "Mimic"), Map.entry("prince", "Prince"),
            Map.entry("god", "God Potion"), Map.entry("odonata", "Odonata"), Map.entry("motes", "Motes"), Map.entry("timite", "Timite"));

    /** Says too little without the word before it, such as "Left". */
    private static final Set<String> BARE = Set.of("done", "left", "known", "ready", "total", "unlocked", "found", "nearby", "near", "open",
            "missing", "used", "seen", "visible", "marked", "alive", "dead", "hidden", "count", "solved", "failed", "max", "caught", "missed",
            "lost", "held", "here", "available", "active", "placed", "maxed", "locked", "session", "looted", "collected", "best", "last",
            "next", "nearest", "percent", "distance", "per", "hour", "kinds", "spots", "muted", "own", "owned", "type", "kind", "tier", "name",
            "cost", "gone", "waiting", "today", "checked", "broken", "cleared", "running", "sold", "met", "worn", "on", "off", "in", "at");
    private static final Set<String> SMALL = Set.of("and", "the", "in", "of", "a", "an", "to", "my", "on", "at", "for", "by", "with", "this", "next",
            "from", "your", "only");
    private static final Set<String> FRONT = Set.of("best", "last", "average", "avg", "typical", "next", "biggest", "max", "previous", "longest",
            "nearest", "new", "fastest", "shortest", "lowest", "highest", "current", "first", "expected", "likely", "cheapest");
    /** Something that comes, so its seconds are the time until then. */
    private static final Set<String> COMES = Set.of("despawn", "spawn", "respawn", "hatch", "reset", "start", "end", "expiry", "strike",
            "prestige", "full", "ready", "milestone", "slot", "slots", "summoning", "refill", "level");

    /** Facts about how the mod reads or shows something. Kept for rules, listed after everything a player looks for. */
    private static final Set<String> INNER = Set.of("card", "hud", "row", "rows", "show", "shown", "visible", "available", "host", "texture",
            "ids", "id", "icon", "masks", "details", "source", "exact", "estimate", "estimated", "guessed", "partial", "recent", "confirmed",
            "stale", "unsure", "synced", "enabled", "learned", "incomplete", "unpriced", "errors", "hook", "checked", "fresh", "armed",
            "precise", "npc", "preview", "breakdown", "panel", "outdated", "signal", "candidate", "candidates", "unread");

    private NameWords() {
    }

    static List<String> split(String id) {
        return Arrays.stream(id.split("[._]")).filter(w -> !w.isEmpty()).toList();
    }

    static boolean internal(String id, Kind kind, Set<String> all) {
        List<String> words = split(id);
        String last = words.getLast();
        // Whether a feature is at work belongs to its switch, not to the game.
        if (last.equals("active") && all.contains(id.substring(0, id.length() - 6) + "available")) return true;
        if (id.startsWith("sbu.") || id.startsWith("performance.") && kind == Kind.YESNO) return true;
        if (kind == Kind.YESNO) return words.stream().skip(1).anyMatch(w -> INNER.contains(w) && !w.equals("checked"));
        return Set.of("texture", "ids", "id", "icon", "masks", "host", "source", "stale", "errors", "breakdown", "row", "rows", "card",
                "candidates", "details").contains(last) || last.equals("unpriced");
    }

    private static String stem(String word) {
        return word.length() > 3 && word.endsWith("s") && !word.endsWith("ss") ? word.substring(0, word.length() - 1) : word;
    }

    /** The words of the id that do not only repeat its feature. */
    static List<String> own(String id, String feature, String group) {
        List<String> all = split(id);
        var words = new ArrayList<>(all);
        if (words.size() > 1 && id.indexOf('.') > 0 && AREAS.containsKey(id.substring(0, id.indexOf('.')))) words.removeFirst();
        var known = new HashSet<String>();
        for (String word : (group + " " + feature.substring(feature.lastIndexOf('.') + 1)).toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (!SMALL.contains(word)) known.add(stem(word));
        }
        int from = 0;
        while (from < words.size() - 1 && known.contains(stem(words.get(from)))) from++;
        var rest = words.subList(from, words.size());
        return List.copyOf(rest.stream().allMatch(BARE::contains) && from > 0 ? words : rest);
    }

    static String value(String id, String feature, String group, Kind kind) {
        return sentence(phrase(own(id, feature, group), kind));
    }

    /** With every word of the id, for when two of a feature would be called the same. */
    static String whole(String id, Kind kind) {
        return sentence(phrase(split(id), kind));
    }

    private static List<String> phrase(List<String> from, Kind kind) {
        if (from.isEmpty()) return from;
        var w = new ArrayList<>(from);
        String end = "";
        int session = w.lastIndexOf("session");
        if (session >= 0 && w.size() > 1) {
            w.remove(session);
            end = " this session";
        } else if (w.size() > 1 && w.getLast().equals("total") && kind != Kind.TEXT) {
            w.removeLast();
            end = " in total";
        }
        if (kind == Kind.TIME) return List.of(time(w) + end);
        if (Set.of("x", "y", "z").contains(w.getLast())) {
            String axis = w.removeLast().toUpperCase(Locale.ROOT) + " coordinate";
            return List.of(axis + (w.isEmpty() ? "" : " of " + String.join(" ", said(w))));
        }
        String unit = "";
        String last = w.getLast();
        if (kind == Kind.NUMBER) {
            unit = switch (last) {
                case "percent" -> " in %";
                case "tenths" -> " in tenths of a second";
                case "ms", "millis" -> " in milliseconds";
                case "distance" -> " in blocks";
                case "minutes", "hours", "days" -> " in " + last;
                default -> "";
            };
            if (last.equals("distance")) {
                w.removeLast();
                String to = String.join(" ", said(w));
                return List.of("Distance" + (w.isEmpty() ? "" : Set.of("nearest", "next", "target", "farthest").contains(w.getLast())
                        ? " to the " + (w.size() == 1 ? to : w.getLast() + " " + String.join(" ", said(w.subList(0, w.size() - 1))))
                        : " to " + to) + unit + end);
            }
            if (!unit.isEmpty()) {
                w.removeLast();
                if (w.isEmpty()) return List.of((last.equals("percent") ? "Progress" : "Time") + unit + end);
            }
        }
        if (kind == Kind.YESNO && w.size() > 1 && last.equals("active")) {
            w.removeLast();
            return List.of(String.join(" ", said(w)) + " is active");
        }
        if (w.size() > 1 && w.getLast().equals("count") && !FRONT.contains(w.get(w.size() - 2))) {
            w.removeLast();
            if (BARE.contains(w.getLast())) return List.of("Number " + String.join(" ", said(w)) + end);
            var said = said(w);
            String noun = said.getLast();
            said.set(said.size() - 1, noun.endsWith("s") ? noun : noun + "s");
            return List.of("Number of " + String.join(" ", said) + end);
        }
        front(w);
        return List.of(String.join(" ", said(w)) + unit + end);
    }

    private static void front(List<String> w) {
        for (int i = w.size() - 1; i > 0; i--) {
            if (FRONT.contains(w.get(i)) && !w.get(i - 1).equals("to") && (i == w.size() - 1 || Set.of("average", "avg").contains(w.get(i)))) {
                w.addFirst(w.remove(i));
                return;
            }
        }
    }

    private static String time(List<String> w) {
        String unit = w.removeLast();
        if (unit.equals("left") && !w.isEmpty()) w.removeLast();
        boolean left = unit.equals("left") || unit.equals("eta");
        if (!w.isEmpty() && w.getLast().equals("eta")) {
            w.removeLast();
            left = true;
        }
        // "time left" says it twice: "boss_time_left_seconds" is "boss time left".
        if (w.size() > 1 && w.getLast().equals("left")) {
            w.removeLast();
            left = true;
        }
        if (w.size() > 1 && Set.of("time", "countdown").contains(w.getLast())) w.removeLast();
        if (w.size() == 1 && Set.of("time", "countdown", "remaining").contains(w.getFirst())) return "Time left";
        if (!w.isEmpty() && w.getLast().equals("left")) {
            w.removeLast();
            left = true;
        }
        if (w.isEmpty()) return left ? "Time left" : "Time";
        String last = w.getLast();
        if (last.equals("ago") || last.equals("since")) {
            w.removeLast();
            return "Time since " + (w.isEmpty() ? "the last one" : String.join(" ", said(w)));
        }
        if (left) return String.join(" ", said(w)) + " time left";
        if (last.equals("next") || w.getFirst().equals("next")) {
            w.remove("next");
            return "Time to the next" + (w.isEmpty() ? " one" : " " + String.join(" ", said(w)));
        }
        if (last.equals("ready")) {
            w.removeLast();
            return "Time until " + (w.isEmpty() ? "" : String.join(" ", said(w)) + " is ") + "ready";
        }
        if (COMES.contains(last)) return "Time to " + String.join(" ", said(w));
        front(w);
        return String.join(" ", said(w)) + " time";
    }

    private static List<String> said(List<String> words) {
        return new ArrayList<>(words.stream().map(w -> SAID.getOrDefault(w, w)).toList());
    }

    /** The word an event's id ends with, and how a sentence about it goes on. */
    private static final Map<String, String> HAPPENS = Map.ofEntries(Map.entry("started", "starts"), Map.entry("start", "starts"),
            Map.entry("ended", "ends"), Map.entry("end", "ends"), Map.entry("done", "is done"), Map.entry("ready", "is ready"),
            Map.entry("killed", "is killed"), Map.entry("slain", "is killed"), Map.entry("spawned", "spawns"), Map.entry("found", "is found"),
            Map.entry("learned", "is learned"), Map.entry("changed", "changes"), Map.entry("completed", "is complete"),
            Map.entry("complete", "is complete"), Map.entry("failed", "fails"), Map.entry("expired", "runs out"),
            Map.entry("expiring", "runs out soon"), Map.entry("reached", "is reached"), Map.entry("low", "is low"), Map.entry("empty", "is empty"),
            Map.entry("full", "is full"), Map.entry("lost", "is lost"), Map.entry("seen", "is seen"), Map.entry("spotted", "is seen"),
            Map.entry("opened", "opens"), Map.entry("open", "opens"), Map.entry("closed", "closes"), Map.entry("closing", "closes soon"),
            Map.entry("sent", "is sent"), Map.entry("received", "arrives"), Map.entry("filled", "is written in chat"),
            Map.entry("stopped", "is stopped"), Map.entry("cleared", "is cleared"), Map.entry("gone", "is gone"), Map.entry("missed", "is missed"),
            Map.entry("placed", "is placed"), Map.entry("collected", "is collected"), Map.entry("claimed", "is claimed"),
            Map.entry("thrown", "is thrown"), Map.entry("caught", "is caught"), Map.entry("broken", "breaks"), Map.entry("near", "is near"),
            Map.entry("ending", "ends soon"), Map.entry("soon", "is soon"), Map.entry("died", "dies"), Map.entry("destroyed", "is destroyed"),
            Map.entry("revived", "is revived"), Map.entry("gained", "is gained"), Map.entry("entered", "is entered"), Map.entry("wrong", "is wrong"),
            Map.entry("solved", "is solved"), Map.entry("maxed", "is maxed"), Map.entry("used", "is used"), Map.entry("sold", "is sold"),
            Map.entry("bought", "is bought"), Map.entry("unlocked", "is unlocked"), Map.entry("looted", "is looted"), Map.entry("blocked", "is blocked"),
            Map.entry("warning", "is about to run out"), Map.entry("asked", "is asked for"), Map.entry("read", "is read"),
            Map.entry("resumed", "goes on"), Map.entry("paused", "is paused"), Map.entry("measured", "is measured"),
            Map.entry("accepted", "is accepted"), Map.entry("spawning", "spawns soon"), Map.entry("picked", "is picked"),
            Map.entry("upgraded", "is upgraded"), Map.entry("confirmed", "is confirmed"), Map.entry("levelled", "levels up"));

    static String event(String id, String feature, String group) {
        var words = new ArrayList<>(own(id, feature, group));
        String ends = "";
        if (words.size() > 1 && words.getLast().equals("up") && (words.get(words.size() - 2).equals("level") || words.get(words.size() - 2).equals("tier"))) {
            boolean level = words.get(words.size() - 2).equals("level");
            words.subList(words.size() - 2, words.size()).clear();
            ends = level ? " levels up" : " reaches a new tier";
        } else if (HAPPENS.containsKey(words.getLast())) {
            ends = " " + HAPPENS.get(words.removeLast());
        }
        if (words.isEmpty()) return group + ends;
        return sentence(List.of(String.join(" ", said(words)) + ends));
    }

    static String sentence(List<String> words) {
        String text = String.join(" ", words.stream().filter(w -> !w.isEmpty()).map(w -> SAID.getOrDefault(w, w)).toList());
        return text.isEmpty() ? "" : text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }
}
