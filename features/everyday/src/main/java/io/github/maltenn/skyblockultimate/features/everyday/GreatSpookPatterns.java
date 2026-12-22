package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Optional;
import java.util.OptionalDouble;

final class GreatSpookPatterns {
    private GreatSpookPatterns() {}

    /** Source: SkyHanni TheGreatSpook.kt chat.math.colorless; OBSERVED */
    static final TextPattern MATH = TextPattern.anchored("chat.great_spook.math", "QUICK MATHS!",
            "^ *QUICK MATHS! Solve: (?<math>.+?) *$",
            "QUICK MATHS! Solve: (10*2)+12*5", "QUICK MATHS! Solve: 12x11");
    /** Source: SkyHanni TheGreatSpook.kt chat.speaking.colorless; OBSERVED */
    static final TextPattern SPEAKING = TextPattern.anchored("chat.great_spook.speaking", "Public Speaking Demon:",
            "^ *\\[FEAR\\] Public Speaking Demon: (?:Speak|Say something interesting) (?<name>.+)!$",
            "[FEAR] Public Speaking Demon: Speak Steve!",
            "[FEAR] Public Speaking Demon: Say something interesting Steve!");
    /** Source: SkyHanni TheGreatSpook.kt mob.spawn.colorless; OBSERVED */
    static final TextPattern SPAWN = TextPattern.anchored("chat.great_spook.spawn", "A Primal Fear",
            "^ *FEAR\\. A Primal Fear has been summoned!$", "FEAR. A Primal Fear has been summoned!");

    /** Source: SkyHanni SkyblockStat.kt stats.tablist.no-color.fear; OBSERVED label, glyph UNVERIFIED (playtest step). */
    static final TextPattern FEAR = TextPattern.anchored("tab.great_spook.fear", "Fear:",
            "^\\s*Fear:\\s*[☠\\x{e00a}]?\\s*(?<value>[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\s.*)?$",
            " Fear: 50", "Fear: \uE00A120", "Fear: ☠7");

    static Optional<String> answer(String expression) {
        for (int i = 0; i < expression.length(); i++) {
            if ("0123456789 +-*/xX×().".indexOf(expression.charAt(i)) < 0) return Optional.empty();
        }
        if (!(Expression.evaluate(expression, OptionalDouble.empty()) instanceof Expression.Value result)) {
            return Optional.empty();
        }
        double value = result.value();
        double integer = Math.rint(value);
        return Optional.of(CalcFormat.number(Math.abs(integer - value) <= 1e-9 ? integer : value));
    }
}
