package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.features.dungeons.CopilotRules.Rule;
import io.github.maltenn.skyblockultimate.features.dungeons.TeamBook.State;
import java.util.List;

/**
 * How a dead player can come back now. Rules and sources: docs/dungeons.md, "While you are dead".
 *
 * @param stones the player's own Revive Stones, one of which is used by itself
 * @param donor a living teammate with a Revive Stone, empty for none
 * @param company somebody else is alive, so the run goes on
 * @param fairies the Fairy room is open and has a fairy left
 */
record WayBack(int stones, String donor, boolean company, boolean fairies) {
    /** What the chat said about the run in progress. */
    record Run(int fairies, boolean over) {
        static final ValueKey<Run> KEY = ValueKey.of("dungeons.way_back_run", Run.class);
        static final Run NEW = new Run(0, false);
    }

    /** They stop coming back from Floor IV on (Minecraft Wiki, Floor III and IV). */
    private static final int FAIRIES = 4, LAST_RESPAWN = 3;
    /** Entrance, F1, F2 and their Master Mode forms (Minecraft Wiki, floor pages). */
    private static final int LAST_BY_ITSELF = 2;

    /** One line for each fairy that dies. Source: SkyHanni DungeonChatFilter.kt; OBSERVED */
    static final TextPattern FAIRY = TextPattern.anchored("chat.dungeon.fairy_killed", " the Fairy: ",
            "[\\w']{1,24} the Fairy: (?:You killed me! .+|Have a great life!)",
            "Genevieve the Fairy: You killed me! Take this Revive Stone so that my death is not in vain!",
            "Yve the Fairy: You killed me! I'll revive you so that my death is not in vain!",
            "Akia the Fairy: Have a great life!");

    static final List<Rule> RULES = List.of(
            new Rule("back_stone", 1, s -> s.started() && s.back().stones() > 0, s -> "Your Revive Stone brings you back"),
            new Rule("back_fairy", 2, s -> clearing(s) && s.back().fairies(), s -> "Fairy room: kill a fairy to come back"),
            new Rule("back_healer", 3, s -> going(s) && s.role().equals("healer"), s -> "Use Revive when it is ready"),
            new Rule("back_wait", 4, s -> clearing(s) && going(s) && number(s.floor()) <= LAST_BY_ITSELF, s -> "You come back by yourself"),
            // After Blood the boss brings everyone back for free.
            new Rule("back_ask", 5, s -> going(s) && !s.back().donor().isEmpty() && !(clearing(s) && s.bloodDone()),
                    s -> "Ask " + s.back().donor() + " for a Revive Stone"),
            new Rule("back_boss", 6, s -> clearing(s) && going(s) && !s.floor().isEmpty(), s -> "You come back when the boss starts"));

    private static boolean going(CopilotState s) {
        return s.started() && s.back().company();
    }

    private static boolean clearing(CopilotState s) {
        return s.started() && s.stage().isEmpty();
    }

    /** 0 for the Entrance, 9 while unknown. */
    private static int number(String floor) {
        return floor.equals("E") ? 0 : floor.matches("[FM][1-7]") ? floor.charAt(1) - '0' : 9;
    }

    /** Null once the run is over. */
    static WayBack read(ValueReader v, TeamBook.Mate me, List<TeamBook.Mate> team, String stage, String floor) {
        var run = v.get(Run.KEY).orElse(Run.NEW);
        if (run.over() || stage.equals("done")) return null;
        String donor = "";
        boolean company = false;
        for (var mate : team) {
            if (mate.self() || mate.state() == State.DEAD || mate.state() == State.OFFLINE) continue;
            company = true;
            if (donor.isEmpty() && mate.reviveStones().orElse(0) > 0) donor = mate.name();
        }
        boolean left = run.fairies() < FAIRIES || number(floor) <= LAST_RESPAWN;
        boolean open = left && v.get(RolePlanner.View.KEY).stream().flatMap(view -> view.grid().rooms().stream())
                .anyMatch(room -> room.kind() == MapColors.Kind.FAIRY && room.discovered());
        return new WayBack(me.reviveStones().orElse(0), donor, company, open);
    }
}
