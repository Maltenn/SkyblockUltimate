package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.features.mining.SkyMallBuff.Kind;
import java.util.Locale;

/** Switching off a perk hides the reading but preserves its identity for duplicate detection. */
record SkyMallDay(Kind kind, String text, long day, boolean off, boolean locked) {
    static final SkyMallDay EMPTY = new SkyMallDay(Kind.UNKNOWN, "", -1, false, false);

    String state(long today) {
        if (locked) return "locked";
        if (off) return "off";
        if (day < 0 || day > today) return "unknown";
        return day == today ? "active" : "stale";
    }

    String save() {
        return day + "|" + kind.key() + "|" + text.replace("%", "%25").replace("|", "%7C")
                + "|" + off + "|" + locked;
    }

    static SkyMallDay restore(String saved) {
        if (saved == null) return EMPTY;
        String[] fields = saved.split("\\|", -1);
        if (fields.length != 5) return EMPTY;
        try {
            long day = Long.parseLong(fields[0]);
            Kind kind = Kind.valueOf(fields[1].toUpperCase(Locale.ROOT));
            String text = fields[2].replace("%7C", "|").replace("%25", "%");
            var result = new SkyMallDay(kind, text, day,
                    Boolean.parseBoolean(fields[3]), Boolean.parseBoolean(fields[4]));
            if (day < -1 || (day == -1 && (kind != Kind.UNKNOWN || !text.isEmpty()))
                    || (day >= 0 && text.isBlank()) || (result.off && result.locked)) return EMPTY;
            return result.save().equals(saved) ? result : EMPTY;
        } catch (IllegalArgumentException damaged) {
            return EMPTY;
        }
    }
}
