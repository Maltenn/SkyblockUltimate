package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.GuidePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.QuestPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

class WorldPatternExamplesTest {
    @TestFactory
    Stream<DynamicTest> examplesByKey() {
        return Stream.of(
                GuidePatterns.ALL.stream(),
                QuestPatterns.ALL.stream(),
                QuestCatalog.catches().values().stream(),
                UbikPatterns.ALL.stream(),
                BarnPatterns.ALL.stream(),
                BactePatterns.ALL.stream(),
                GeckoPatterns.ALL.stream(),
                RacePatterns.ALL.stream(),
                ShinyPigPatterns.ALL.stream(),
                CoordSharePatterns.ALL.stream(),
                io.github.maltenn.skyblockultimate.api.skyblock.DancePatterns.ALL.stream(),
                MirrorPatterns.ALL.stream(),
                KloonPatterns.ALL.stream(),
                PunchPatterns.ALL.stream(),
                BurrowPatterns.ALL.stream(), ChatCoordPatterns.ALL.stream(), CruxPatterns.ALL.stream(),
                io.github.maltenn.skyblockultimate.features.world.relic.RelicPatterns.ALL.stream(),
                io.github.maltenn.skyblockultimate.api.skyblock.LobbyPatterns.ALL.stream(),
                io.github.maltenn.skyblockultimate.features.world.montezuma.MontezumaPatterns.ALL.stream(),
                EnigmaPatterns.ALL.stream(), InfoPatterns.ALL.stream(), MotesPatterns.ALL.stream(),
                RarePatterns.ALL.stream(), RiftGuidePatterns.ALL.stream(), WarpPatterns.ALL.stream(),
                VerminPatterns.ALL.stream(), DianaSharePatterns.ALL.stream(), PadPatterns.ALL.stream(),
                Stream.of(HoppityEggPatterns.COLLECTION_TITLE, HoppityEggPatterns.REQUIREMENT,
                        HoppityEggPatterns.REQUIREMENT_MET, HoppityEggPatterns.EGG_LOCATIONS),
                ShyPatterns.ALL.stream(),
                SphinxPatterns.ALL.stream(),
                DianaCrownPatterns.ALL.stream(),
                DianaRatePatterns.ALL.stream(), DianaGearPatterns.ALL.stream(),
                TimePatterns.ALL.stream(),
                Stream.of(EffigyPatterns.TIME, EffigyPatterns.RESPAWN, EffigyPatterns.STANDING, EffigyPatterns.SIDEBAR,
                        EffigyPatterns.AREA,
                        RiftTime.COLLAPSE, NucleusPatterns.SHARE, ChatCoordPatterns.FORMAT, ChatCoordPatterns.SPACE,
                        ChatCoordPatterns.EDGE, ChatCoordPatterns.INQUISITOR, ChatCoordPatterns.SBO,
                        BurrowPatterns.SPADE, RarePatterns.GRIFFIN, CruxPatterns.ITEM,
                        CruxPatterns.WORD, CruxPatterns.VOLT, RiftGuidePatterns.ZONE,
                        RiftGuidePatterns.CLOSE, RiftGuidePatterns.ROOT))
                .flatMap(stream -> stream).map(WorldPatternExamplesTest::check);
    }

    private static DynamicTest check(TextPattern pattern) {
        return DynamicTest.dynamicTest(pattern.key().toString(), () -> {
            for (String example : pattern.examples()) {
                pattern.anchor().ifPresent(anchor -> assertTrue(example.contains(anchor), example));
                assertTrue(pattern.compiled().matcher(example).matches(), example);
            }
        });
    }
}
