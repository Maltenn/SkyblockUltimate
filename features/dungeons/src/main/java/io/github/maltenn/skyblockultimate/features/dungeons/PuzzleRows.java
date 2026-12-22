package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** One solver's last parse. A fresh but equal snapshot must still reach its run state machine. */
final class PuzzleRows {
    private TabList last;
    private Pattern row;
    private Pattern name;
    private List<String> states = List.of();

    List<String> read(TabList tab, Pattern puzzle, Pattern target) {
        if (row == puzzle && name == target && tab.equals(last)) return states;
        var match = puzzle.matcher("");
        var found = new ArrayList<String>();
        for (String line : DungeonText.lines(tab)) {
            if (match.reset(line).find() && target.matcher(match.group("name")).matches()) {
                found.add(match.group("state"));
            }
        }
        last = tab;
        row = puzzle;
        name = target;
        states = List.copyOf(found);
        return states;
    }
}
