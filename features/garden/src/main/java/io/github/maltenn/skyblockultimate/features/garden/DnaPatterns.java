package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class DnaPatterns {
    private DnaPatterns() {}

    /** Source: SkyHanni DnaAnalyzerSolver.kt (suffix only); OBSERVED. Constructed examples. */
    static final TextPattern TITLE = TextPattern.of("menu.garden.dna_title", "(?<crop>.+) DNA",
            "Phantomleaf DNA", "Dustgrain DNA", "Stoplight Petal DNA");

    /** Source: SkyHanni DnaAnalyzerSolver.kt (prefix only); OBSERVED. Constructed examples. */
    static final TextPattern STRAND = TextPattern.of("menu.garden.dna_strand", "DNA.*", "DNA", "DNA Strand");

    static final List<TextPattern> ALL = List.of(TITLE, STRAND);
}
