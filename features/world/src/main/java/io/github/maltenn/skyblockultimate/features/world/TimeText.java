package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.time.Duration;

/** Times and counts on this area's cards, written as everywhere else: 12.3s, 40s, 2m 10s, 1h 05m. */
final class TimeText {
    private TimeText() {}

    static String duration(long millis) {
        long tenths = Math.round(millis / 100.0);
        if (tenths < 600) return tenths / 10 + "." + tenths % 10 + "s";
        long seconds = Math.round(millis / 1000.0);
        return clock(seconds);
    }

    /** The way kill reports write it in chat: 48.2s or 1m 12s. */
    static String spoken(long millis) {
        if (Math.round(millis / 100.0) < 600) return duration(millis);
        long seconds = Math.round(millis / 1000.0);
        return seconds / 60 + "m " + seconds % 60 + "s";
    }

    static String clock(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }

    /** A value stays plain while its tone says nothing special; the accent is for bars and badges. */
    static Tone plain(Tone tone) {
        return tone == Tone.ACCENT ? Tone.NEUTRAL : tone;
    }

    /** How many entries a list card leaves out, or nothing: the rows show the rest themselves. */
    static Element more(long left) {
        return left > 0 ? Ui.chip("+" + left + " more", Tone.ACCENT) : Element.EMPTY;
    }

    static String faster(long delta) { return "faster by " + duration(delta); }

    static String time(long millis, boolean full, boolean oneHit) {
        if (oneHit) return "under " + duration(Math.max(100, Math.ceilDiv(millis, 100) * 100));
        return (full ? "" : "~") + duration(millis);
    }

    static String name(RareKind kind) {
        return kind == RareKind.INQUISITOR ? "Inquisitor" : kind.word;
    }
}
