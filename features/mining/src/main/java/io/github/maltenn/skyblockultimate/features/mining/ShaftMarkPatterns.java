package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.CorpsePatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ShaftMarkPatterns {
    /** Source: SkyHanni CorpseFinder.kt mining.glacitemineshaft.tabwidgetcorpse; OBSERVED */
    static final TextPattern STATUS = CorpsePatterns.STATUS;
    static final List<TextPattern> ALL = List.of(STATUS);

    private ShaftMarkPatterns() {}
}
