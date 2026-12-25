package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;

/** Teammates who say in party chat that they are on Melody, as other mods do for them. */
final class MelodyCalls {
    /**
     * Only a message that says nothing but Melody and how far it is. Other mods let their users word it, so a wording we do
     * not know stays silent. Source: Odin MelodyMessage.kt ("Melody 33%"), devonian CompactMelodyMessages.kt (its list of
     * messages), NoammAddons MelodyAlert.kt, NoFrills MelodyMessage.java; OBSERVED
     */
    static final TextPattern CALL = TextPattern.anchored("chat.dungeon.f7.melody_call", "Party > ",
            "^Party > (?:\\[[^]]+] )?(?<player>\\w{1,16})(?: [^\\w\\s:])?: (?iu)(?:I(?:'m| am)? (?:on |have |❤ ?)?)?(?:at )?Melody"
                    + "(?: ♪)?(?: Terminal)?(?: start| is at)?!?(?: \\[?(?:(?<done>[0-4])/(?<total>[34])|(?<percent>\\d{1,3})%)]?!?)?$",
            "Party > [MVP+] Alex: Melody 33%", "Party > Sam: Melody 67%", "Party > Sam: melody terminal",
            "Party > Sam: Melody Terminal start!", "Party > [VIP] Jo: Melody terminal is at 66%",
            "Party > Jo: Melody ♪ Terminal [1/3]!", "Party > Jo: I ❤ Melody 1/3", "Party > Jo: I ❤ Melody");
    /** Nobody stands at one for longer without a word. */
    private static final long QUIET = 40_000;

    /** @param progress such as 2/3, empty until the first row is done */
    record Call(String player, String progress) {}
    private record Entry(Call call, long at) {}

    private final Map<String, Entry> calls = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    static String progress(String done, String total, String percent) {
        if (done != null) return Integer.parseInt(done) > Integer.parseInt(total) || done.equals("0") ? "" : done + "/" + total;
        if (percent == null) return "";
        // Three rows since patch 0.27.2. Mods that still count four send quarters.
        return switch (Integer.parseInt(percent)) {
            case 33, 34 -> "1/3";
            case 66, 67 -> "2/3";
            case 25 -> "1/4";
            case 50 -> "2/4";
            case 75 -> "3/4";
            default -> "";
        };
    }

    void heard(String player, String progress, long now) { calls.put(player, new Entry(new Call(player, progress), now)); }

    /** They finished a terminal, or died at it. */
    void done(String player) { calls.remove(player); }

    void clear() { calls.clear(); }

    List<Call> open(long now) {
        calls.values().removeIf(e -> now - e.at > QUIET);
        return calls.values().stream().map(Entry::call).toList();
    }
}
