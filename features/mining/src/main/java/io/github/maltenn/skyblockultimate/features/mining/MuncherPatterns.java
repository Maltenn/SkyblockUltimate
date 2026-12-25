package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.stream.Stream;

final class MuncherPatterns {
    private static final String NPC = "[NPC] Fossil Muncher: ";
    private static final String ASK = NPC + "the fossil i want ";

    /** Source: Skyblocker FossilMuncher.java and FossilMuncherTest.java; OBSERVED */
    static final TextPattern RIDDLE = TextPattern.anchored("chat.mining.muncher_riddle", NPC,
            "\\[NPC] Fossil Muncher: the +fossil +i +want +(?<riddle>[a-zA-Z ,'’-]*)[.!]?",
            Stream.concat(MuncherBook.ALL.stream().map(f -> ASK + f.riddle()), Stream.of(ASK + "is a hint"))
                    .toArray(String[]::new));

    /** Source: no reference; UNVERIFIED */
    static final TextPattern ATE = TextPattern.anchored("chat.mining.muncher_ate", NPC,
            "\\[NPC] Fossil Muncher: mmm quite tasty\\.", NPC + "mmm quite tasty.");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern REWARD = TextPattern.anchored("chat.mining.muncher_reward", "Fossil Essence!",
            "You received \\+(?<powder>[0-9]{1,3}(?:,[0-9]{3}){1,2}|[0-9]{1,9}) Glacite Powder and "
                    + "\\+(?<essence>[0-9]{1,3}(?:,[0-9]{3}){1,2}|[0-9]{1,9}) Fossil Essence!",
            "You received +25,000 Glacite Powder and +100 Fossil Essence!",
            "You received +25,000 Glacite Powder and +1,200 Fossil Essence!");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern FULL = TextPattern.anchored("chat.mining.muncher_full", NPC,
            "\\[NPC] Fossil Muncher: (?:hmmm me no hungry|come back l8r\\.)",
            NPC + "hmmm me no hungry", NPC + "come back l8r.");

    static final List<TextPattern> ALL = List.of(RIDDLE, ATE, REWARD, FULL);

    private MuncherPatterns() {}
}
