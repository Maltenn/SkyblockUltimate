package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.time.ClockFormat;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Map;

/** An open page follows the active books across restarts. Never retain a feature or its context across warps. */
final class RunHistory implements Feature {
    private static final SharedReading<RunHistory> ACTIVE = new SharedReading<>(RunHistory::new);
    private static final AcrossWarps<Books> BOOKS = new AcrossWarps<>(Books::new);

    static final class Books {
        RunLogBook dungeon;
        Map<Integer, KuudraRecordBook> kuudra;
        long revision;
    }

    static Books join(FeatureContext context) {
        ACTIVE.join(context);
        return BOOKS.of(context.service(Values.class));
    }

    @Override public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        var books = BOOKS.of(values);
        context.own(values.observe(DisplayMasks.STREAMER, ignored -> books.revision++));
        context.own(context.service(Settings.class).onChange(ClockFormat.STYLE, ignored -> books.revision++));
        books.revision++;
    }
}
