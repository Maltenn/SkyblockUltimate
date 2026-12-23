package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

@Experimental
public final class PiggyPatterns {
    private PiggyPatterns() {}

    public static final TextPattern DAMAGE = TextPattern.anchored("chat.piggy.damage", "your piggy bank",
            "You died(?: and your piggy bank cracked|, lost (?<lost>[0-9][0-9,.]*) coins and your piggy bank broke)!",
            "You died and your piggy bank cracked!",
            "You died, lost 50,000 coins and your piggy bank broke!");
}
