package io.github.maltenn.skyblockultimate.features.items;

import java.util.StringTokenizer;

/** One compact, canonical label per profile. No free-form text from the menu is saved. */
final class StonksCodec {
    private StonksCodec() {}

    static String encode(StonksRound round) {
        int flags = (round.opened() ? 1 : 0) | (round.reminded() ? 2 : 0) | (round.told() ? 4 : 0);
        return "s1:" + round.early() + ":" + round.late() + ":" + round.bid() + ":" + round.position()
                + ":" + flags + ":" + round.lastBidAt();
    }

    static StonksRound decode(String label) {
        if (label == null || !label.startsWith("s1:")) return StonksRound.EMPTY;
        var parts = new StringTokenizer(label.substring(3), ":");
        if (parts.countTokens() != 6) return StonksRound.EMPTY;
        try {
            long early = Long.parseLong(parts.nextToken());
            long late = Long.parseLong(parts.nextToken());
            Long bid = number(parts.nextToken());
            Long position = number(parts.nextToken());
            int flags = Integer.parseInt(parts.nextToken());
            long at = Long.parseLong(parts.nextToken());
            if (early < 0 || late < early || late - early > 86400 || late > Long.MAX_VALUE / 2
                    || (early == 0) != (late == 0) || (early != 0 && early == late)
                    || at < 0 || bid != null && bid < 0 || position != null && position < 0) return StonksRound.EMPTY;
            var result = new StonksRound(early, late, bid, position, (flags & 1) != 0,
                    (flags & 2) != 0, (flags & 4) != 0, at);
            return encode(result).equals(label) ? result : StonksRound.EMPTY;
        } catch (NumberFormatException ignored) {
            return StonksRound.EMPTY;
        }
    }

    private static Long number(String token) {
        return "null".equals(token) ? null : Long.valueOf(token);
    }
}
