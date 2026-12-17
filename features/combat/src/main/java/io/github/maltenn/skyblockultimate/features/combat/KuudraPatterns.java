package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class KuudraPatterns {
    private KuudraPatterns() {}

    // Unverified. A full run recording will decide these keywords and tag variants.
    static final TextPattern TIER = TextPattern.of("sidebar.combat.kuudra_tier",
            ".*\\(T(?<tier>[1-5])\\).*", "Kuudra's Hollow (T5)");
    static final List<String> READY = List.of("ready", "finished", "complete", "completed");
    static final List<String> PENDING = List.of("not", "isn't", "almost", "nearly", "when", "until");
    static final List<String> END = List.of("defeated kuudra", "kuudra is dead", "kuudra has fallen");
    static final String SUPPLIES = "supplies";
    static final String LAVA = "lava";
    static final String BALLISTA = "ballista";
    static final String LAIR = "lair";

    private static final String PREFIX = "\\s*(?:\\p{S}\\s*)?";
    private static final String PLAYER = "(?:\\[[^\\]]{1,16}] )*(?<player>\\w{1,16})";
    static final TextPattern ELLE = TextPattern.anchored("chat.combat.kuudra_elle", "[NPC] Elle:",
            "\\s*\\[NPC] Elle: (?<text>.+)", "[NPC] Elle: My supplies fell into the lava!");
    static final TextPattern RECOVERED = TextPattern.anchored("chat.combat.kuudra_supply_recovered",
            "recovered one of", PREFIX + PLAYER + " recovered one of Elle's supplies! "
                    + "\\((?<count>\\d{1,2})/(?<total>[1-9]\\d?)\\)\\s*",
            "[MVP+] Alex recovered one of Elle's supplies! (3/6)");
    static final TextPattern PICKED = TextPattern.anchored("chat.combat.kuudra_supply_picked", "You ",
            PREFIX + "You (?:have )?(?:picked up|retrieved|grabbed) [^:]*?(?i:supplies|supply chest|fuel cell)[.!]?\\s*",
            "You picked up Elle's supplies!", "You grabbed a fuel cell!");
    static final TextPattern OPEN = TextPattern.of("mob.combat.kuudra_drop_open",
            "(?i)(?=.*\\bsuppl(?:y|ies)\\b).*\\bhere\\b.*", "Place a supply chest here!");
    static final TextPattern DONE = TextPattern.of("mob.combat.kuudra_drop_done",
            "(?i).*(?:[✓✔]|\\breceived\\b).*", "Supply received!", "✔");
    static final TextPattern BUILD = TextPattern.of("mob.combat.kuudra_build_spot",
            "(?i)(?=.*sneak).*punch.*", "Sneak and punch to build!");
}
