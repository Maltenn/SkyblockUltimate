package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ShyPatterns {
    private ShyPatterns() {}

    /** Source: SkyHanni ShyCruxWarnings.kt (shyNames); OBSERVED */
    static final TextPattern CUE = TextPattern.of("mob.rift.shy_cue",
            "(?i) *(?:I['’]m ugly!?(?: *:\\()?|(?:Eek|Don['’]t look at me|Look away)!?) *",
            "I'm ugly! :(", "Eek!", "Don't look at me!", "Look away!");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern SHY = TextPattern.of("mob.rift.shy", "(?i)Shy", "Shy");

    static final List<TextPattern> ALL = List.of(CUE, SHY);
}
