package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CalcSigns {
    /** Source: SkyHanni SignUtils.kt; OBSERVED */
    static final TextPattern MARKER = TextPattern.of("sign.everyday.number_marker",
            "\\^{6,}", "^^^^^^", "^^^^^^^^^^^^^^^");
    /** Source: SkyHanni SignUtils.kt; OBSERVED */
    static final TextPattern NUMBER = TextPattern.of("sign.everyday.number_prompt",
            "(?i).*\\b(?:amount|price|bid|quantity|how\\s+many|speed\\s+cap)\\b.*",
            "Enter amount", "Enter price", "Enter bid amount", "Quantity", "How many?", "speed cap!");
    /** Source: Skyblocker LocalPlayerMixin.java; OBSERVED */
    static final TextPattern SEARCH = TextPattern.of("sign.everyday.search_prompt",
            "(?i).*\\b(?:query|search|name)\\b.*", "Enter query", "enter query", "Search auctions", "Item name");

    private CalcSigns() {}

    static boolean isNumberSign(List<String> lines) {
        if (lines.size() != 4) return false;
        boolean marked = false;
        boolean numeric = false;
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (SEARCH.compiled().matcher(line).matches()) return false;
            marked |= MARKER.compiled().matcher(line).matches();
            numeric |= NUMBER.compiled().matcher(line).matches();
        }
        return marked && numeric;
    }
}
