package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PunchPatterns {
    private PunchPatterns() {}

    /** Source: SkyHanni PunchcardHighlight.kt (rift.punchcard.new); OBSERVED */
    static final TextPattern PUNCH = TextPattern.anchored("chat.rift.punchcard", "PUNCHCARD!",
            "^PUNCHCARD! You punched (?:\\[[^\\]]+] )?(?<name>\\w{1,16}) and both regained "
                    + "\\+(?<amount>\\d{1,9})(?:ф|\\x{e020}|s)? Rift Time!$",
            "PUNCHCARD! You punched [MVP+] ThorQOM and both regained +25 Rift Time!",
            "PUNCHCARD! You punched Metafighter and both regained +25 Rift Time!",
            "PUNCHCARD! You punched [VIP] RickyLafleur22 and both regained +25 Rift Time!",
            "PUNCHCARD! You punched [MVP++] Metafighter and both regained +25ф Rift Time!",
            "PUNCHCARD! You punched Metafighter and both regained +25\uE020 Rift Time!",
            "PUNCHCARD! You punched [MVP+] ThorQOM and both regained +25\uE020 Rift Time!",
            "PUNCHCARD! You punched [VIP] RickyLafleur22 and both regained +25\uE020 Rift Time!");

    /** Source: SkyHanni PunchcardHighlight.kt (rift.punchcard.repeat); OBSERVED */
    static final TextPattern REPEAT = TextPattern.anchored("chat.rift.punchcard_repeat", "AWKWARD!",
            "^AWKWARD! This player has already been punched by you\\.\\.\\. somehow!$",
            "AWKWARD! This player has already been punched by you... somehow!");

    /** Source: SkyHanni PunchcardHighlight.kt (rift.punchcard.limit); OBSERVED */
    static final TextPattern LIMIT = TextPattern.anchored("chat.rift.punchcard_limit", "UH OH!",
            "^UH OH! You reached the limit of (?<max>\\d{1,9}) players you can punch in one session!$",
            "UH OH! You reached the limit of 20 players you can punch in one session!");

    static final List<TextPattern> ALL = List.of(PUNCH, REPEAT, LIMIT);
}
