package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.util.ArrayList;
import java.util.List;

/** The small lines above the action bar, in order. {@link ReplayHarness#alerts()} leaves them out. */
final class Lines {
    private Lines() {}

    static List<String> of(ReplayHarness game) {
        var lines = new ArrayList<String>();
        game.services().alerts().log().listen(entry -> {
            if (entry.kind().equals("line")) lines.add(entry.text());
        });
        return lines;
    }
}
