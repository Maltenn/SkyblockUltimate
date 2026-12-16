package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Unverified server dialogue. Each step names the segment ending at its cue. */
final class SplitCues {
    static final TextPattern START = lines("start",
            "[NPC] Mort: Here, I found this map when I first entered the dungeon.",
            "[NPC] Mort: Right-click the Orb for spells, and Left-click (or Drop) to use your Ultimate!");
    static final TextPattern OPEN = TextPattern.of("chat.dungeon.blood_open",
            "^(?:The BLOOD DOOR has been opened!|\\[BOSS] The Watcher: (?:Congratulations, you made it|"
                    + "Ah, (?:you've finally arrived|we meet again)|So you made it|You've managed|"
                    + "I'm starting to get tired|Oh\\.\\. hello|Things feel a little more roomy).*)$",
            "The BLOOD DOOR has been opened!", "[BOSS] The Watcher: Ah, we meet again...");
    static final List<String> BOSSES = List.of("The Watcher", "Bonzo", "Scarf", "The Professor",
            "Thorn", "Livid", "Sadan", "Maxor");
    static final TextPattern ENTRY = lines("boss_entry",
            "[BOSS] Bonzo: Gratz for making it this far...",
            "[BOSS] Scarf: This is where the journey ends for you, Adventurers.",
            "[BOSS] The Professor: I was burdened with terrible news recently...",
            "[BOSS] Thorn: Welcome Adventurers! I am Thorn...",
            "[BOSS] Livid: Welcome, you've arrived right on time...",
            "[BOSS] Sadan: So you made it all the way here...",
            "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
    static final TextPattern END = TextPattern.anchored("chat.dungeon.run_end", "Defeated",
            "^\\s*☠\\s+Defeated .+ in \\d.+", " ☠ Defeated Necron in 6m 23s");

    private SplitCues() {}

    private static TextPattern lines(String key, String... examples) {
        String prefixes = java.util.Arrays.stream(examples)
                .map(s -> s.endsWith("...") ? s.substring(0, s.length() - 3) : s)
                .map(Pattern::quote).collect(Collectors.joining("|"));
        String capture = key.equals("boss_entry") ? "(?=\\[BOSS] (?<boss>[^:]+):)" : "";
        return TextPattern.of("chat.dungeon." + key, "^" + capture + "(?:" + prefixes + ").*", examples);
    }

    record Step(String name, TextPattern cue) {}

    private static Step phase(String key, String name, String example) {
        return new Step(name, lines("phase." + key, example));
    }

    static final Step RUSH = new Step("Blood open", OPEN);
    static final Step BLOOD = new Step("Blood clear", DungeonCallouts.BLOOD_DONE);
    static final Step PORTAL = new Step("Boss entry", ENTRY);
    static final Step BONZO = phase("bonzo", "Bonzo I", "[BOSS] Bonzo: Oh I'm dead!");
    static final Step SCARF = phase("scarf", "Scarf I",
            "[BOSS] Scarf: Did you forget? I was taught by the best! Let's dance.");
    static final Step GUARDIANS = phase("guardians", "Guardians",
            "[BOSS] The Professor: Oh? You found my Guardians' one weakness?");
    static final Step PROFESSOR = phase("professor", "Professor",
            "[BOSS] The Professor: ...I see. You have forced me to use my ultimate technique.");
    static final Step TERRACOTTAS = phase("terracottas", "Terracottas", "[BOSS] Sadan: ENOUGH!");
    static final Step GIANTS = phase("giants", "Giants",
            "[BOSS] Sadan: You did it. I understand now, you have earned my respect.");
    static final Step MAXOR = phase("maxor", "Maxor", "[BOSS] Storm: Pathetic Maxor, just like expected.");
    static final Step STORM = phase("storm", "Storm", "[BOSS] Goldor: Who dares trespass into my domain?");
    static final Step TERMS = phase("terminals", "Terminals", "The Core entrance is opening!");
    static final Step GOLDOR = phase("goldor", "Goldor",
            "[BOSS] Necron: You went further than any human before, congratulations.");
    static final Step NECRON = phase("necron", "Necron", "[BOSS] Necron: All this, for nothing...");

    static List<Step> route(String floor) {
        if (floor.equals("E")) {
            // The Watcher is the Entrance boss.
            return List.of(RUSH, new Step("Watcher", END));
        }
        var steps = new java.util.ArrayList<>(List.of(RUSH, BLOOD, PORTAL));
        steps.addAll(switch (floor) {
            case "F1", "M1" -> List.of(BONZO, new Step("Bonzo II", END));
            case "F2", "M2" -> List.of(SCARF, new Step("Scarf II", END));
            case "F3", "M3" -> List.of(GUARDIANS, PROFESSOR, new Step("Ultimate", END));
            case "F6", "M6" -> List.of(TERRACOTTAS, GIANTS, new Step("Sadan", END));
            case "F7" -> List.of(MAXOR, STORM, TERMS, GOLDOR, new Step("Necron", END));
            case "M7" -> List.of(MAXOR, STORM, TERMS, GOLDOR, NECRON, new Step("Dragons", END));
            default -> List.of(new Step(BOSSES.get(floor.charAt(1) - '0'), END));
        });
        return List.copyOf(steps);
    }
}
