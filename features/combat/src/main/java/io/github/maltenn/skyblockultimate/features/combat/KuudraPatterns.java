package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;

final class KuudraPatterns {
    private KuudraPatterns() {}

    /** The tier of this run, or 0 while unknown. Kuudra health publishes it, but the player may have that off. */
    static long tier(ValueReader values) {
        var published = values.get(KuudraHealth.TIER);
        if (published.isPresent()) return published.get();
        var match = TIER.compiled().matcher(values.get(SkyblockValues.AREA).orElse(""));
        return match.matches() ? Long.parseLong(match.group("tier")) : 0;
    }

    /** Basic and Hot, which end when the fuelled Ballista fires. False while the tier is unknown. */
    static boolean fuelTier(ValueReader values) {
        long tier = tier(values);
        return tier == 1 || tier == 2;
    }

    enum Drop { OPEN, FILLED, OTHER }

    static Drop drop(String text) {
        if (DONE.compiled().matcher(text).matches()) return Drop.FILLED;
        return OPEN.compiled().matcher(text).matches() ? Drop.OPEN : Drop.OTHER;
    }

    /** Remembers {@link #drop} per tag, and reads new ones with one matcher per expression. */
    static TagMemo<Drop> drops() {
        var done = new LineMatcher(DONE);
        var open = new LineMatcher(OPEN);
        return new TagMemo<>(text -> done.matches(text) ? Drop.FILLED : open.matches(text) ? Drop.OPEN : Drop.OTHER);
    }

    /** Source: SkyHanni KuudraApi.kt (scoreboard.tier), Odin KuudraUtils.kt (tierRegex); OBSERVED */
    static final TextPattern TIER = TextPattern.of("sidebar.combat.kuudra_tier",
            ".*\\(T(?<tier>[1-5])\\).*", "Kuudra's Hollow (T5)", " ⏣ Kuudra's Hollow (T5)", " ⏣ Kuudra's Hollow (T2)");
    // The phase lines below are matched against the text after "[NPC] Elle: " (see ELLE).
    /** Source: Skyblocker Kuudra.java; OBSERVED */
    static final TextPattern SUPPLIES = TextPattern.of("chat.combat.kuudra_lava",
            "(?i)(?=.*\\bsupplies\\b).*\\blava\\b.*",
            "ARGH! All of the supplies fell into the lava! You need to retrieve them quickly!");
    /** Source: Skyblocker Kuudra.java, Odin KuudraUtils.kt (phase 3); OBSERVED */
    static final TextPattern READY = TextPattern.of("chat.combat.kuudra_ready",
            "(?i)(?!.*\\b(?:not|isn't|almost|nearly|when|until)\\b)(?=.*\\bballista\\b)"
                    + ".*\\b(?:ready|finished|completed?)\\b.*",
            "Phew! The Ballista is finally ready! It should be strong enough to tank Kuudra's blows now!");
    /** Source: Skyblocker Kuudra.java; OBSERVED */
    static final TextPattern LAIR = TextPattern.of("chat.combat.kuudra_lair", "(?i).*\\blair\\b.*",
            "What just happened!? Is this Kuudra's real lair?");
    /** Source: Odin SplitsManager.kt and Misc.kt (endRunRegex); OBSERVED */
    static final TextPattern END = TextPattern.of("chat.combat.kuudra_end",
            "(?i).*(?:defeated kuudra|kuudra is dead|kuudra has fallen"
                    + "|a hard fought battle come to an end).*",
            "Good job everyone. A hard fought battle come to an end. "
                    + "Let's get out of here before we run into any more trouble!");
    /** Source: Odin KuudraUtils.kt (phase 2); OBSERVED */
    static final TextPattern COLLECTED = TextPattern.of("chat.combat.kuudra_collected",
            "(?i).*\\bgreat work collecting my supplies\\b.*", "OMG! Great work collecting my supplies!");

    private static final String PREFIX = "\\s*(?:\\p{S}\\s*)?";
    private static final String RANK = "(?:\\[[^\\]]{1,16}] )*";
    private static final String PLAYER = RANK + "(?<player>\\w{1,16})";
    /** Source: Skyblocker Kuudra.java; OBSERVED */
    static final TextPattern ELLE = TextPattern.anchored("chat.combat.kuudra_elle", "[NPC] Elle:",
            "\\s*\\[NPC] Elle: (?<text>.+)", "[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!");
    /** Source: Skyblocker Kuudra.java, Odin KuudraUtils.kt and SplitsManager.kt; OBSERVED */
    static final TextPattern CLEARED = TextPattern.of("chat.combat.kuudra_cleared",
            "POW! SURELY THAT'S IT! I don't think he has any more in him!",
            "POW! SURELY THAT'S IT! I don't think he has any more in him!");
    /** Source: Odin SplitsManager.kt (shape only); OBSERVED */
    static final TextPattern EATEN = TextPattern.anchored("chat.combat.kuudra_eaten", "has been eaten",
            PREFIX + RANK + "(?!Elle )(?<player>\\w{1,16}) has been eaten by Kuudra!\\s*",
            "Alex has been eaten by Kuudra!", "[MVP+] Alex has been eaten by Kuudra!");
    /** Source: Odin SplitsManager.kt (shape only); OBSERVED */
    static final TextPattern POD = TextPattern.anchored("chat.combat.kuudra_pod", "destroyed one",
            PREFIX + PLAYER + " destroyed one of Kuudra's pods!\\s*",
            "Alex destroyed one of Kuudra's pods!", "[VIP] Alex destroyed one of Kuudra's pods!");
    /** Source: SkyHanni KuudraApi.kt chat.complete; OBSERVED */
    static final TextPattern DOWN = TextPattern.anchored("chat.combat.kuudra_down", "KUUDRA DOWN!",
            "\\s*KUUDRA DOWN!\\s*", "KUUDRA DOWN!", "    KUUDRA DOWN!  ");
    /** Source: Odin SupplyHelper.kt (supplyPickUpRegex); OBSERVED */
    static final TextPattern RECOVERED = TextPattern.anchored("chat.combat.kuudra_supply_recovered",
            "recovered one of", PREFIX + PLAYER + " recovered one of Elle's supplies! "
                    + "\\((?<count>\\d{1,2})/(?<total>[1-9]\\d?)\\)\\s*",
            "[MVP+] Alex recovered one of Elle's supplies! (3/6)", "Alex recovered one of Elle's supplies! (1/6)");
    /** Source: Athen KuudraAPI.kt, IQ IQConstants.java (SUPPLY_PICKUP_MESSAGE); OBSERVED */
    static final TextPattern PICKED = TextPattern.anchored("chat.combat.kuudra_supply_picked", "You retrieved some",
            PREFIX + "You retrieved some of Elle's supplies from the [Ll]ava!\\s*",
            "You retrieved some of Elle's supplies from the Lava!");
    /** Your hands are empty again. Source: Athen KuudraAPI.kt, IQ SupplyDetector.java; OBSERVED */
    static final TextPattern SLIPPED = TextPattern.anchored("chat.combat.kuudra_supply_slipped", "You moved and",
            PREFIX + "You moved and the Chest slipped out of your hands!\\s*",
            "You moved and the Chest slipped out of your hands!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern OPEN = TextPattern.of("mob.combat.kuudra_drop_open",
            "(?i)(?=.*\\bsuppl(?:y|ies)\\b).*\\bhere\\b.*", "Place a supply chest here!");
    /** Source: Odin KuudraUtils.kt (drop spot name tag); OBSERVED */
    static final TextPattern DONE = TextPattern.of("mob.combat.kuudra_drop_done",
            "(?i).*(?:[✓✔]|\\breceived\\b).*", "✓ SUPPLIES RECEIVED ✓", "Supply received!", "✔");
    /** Source: Skyblocker KuudraWaypoints.java (armor stand name contains "SNEAK + PUNCH"); OBSERVED */
    static final TextPattern BUILD = TextPattern.of("mob.combat.kuudra_build_spot",
            "(?i)(?=.*sneak).*punch.*", "SNEAK + PUNCH", "Sneak and punch to build!");
    /** Source: Athen KuudraBreakdown.kt; OBSERVED */
    static final TextPattern FUEL = TextPattern.anchored("chat.combat.kuudra_fuel_recovered", "recovered a Fuel",
            PREFIX + PLAYER + " recovered a Fuel Cell and charged the Ballista! \\((?<percent>\\d{1,3})%\\)\\s*",
            "[MVP+] Alex recovered a Fuel Cell and charged the Ballista! (40%)",
            "Alex recovered a Fuel Cell and charged the Ballista! (100%)");
    /** Source: Athen KuudraAPI.kt; OBSERVED */
    static final TextPattern CELL = TextPattern.anchored("chat.combat.kuudra_fuel_picked", "You retrieved a Ballista",
            PREFIX + "You retrieved a Ballista Fuel Cell from the Lava!\\s*",
            "You retrieved a Ballista Fuel Cell from the Lava!");
    /** What Elle says once the Ballista can fire, only known from both wikis. Source: no reference; UNVERIFIED */
    static final TextPattern FIRE = TextPattern.of("chat.combat.kuudra_fire",
            "(?i)[^:]*\\bkuudra has re-?emerged\\b.*",
            "Looks like Kuudra has re-emerged! It's time to shoot him with the Ballista!");
    /** Every death near you, your own as "You". Source: SkyHanni PlayerDeathManager.kt, live recording 2026-12-17; OBSERVED */
    static final TextPattern DEATH = TextPattern.anchored("chat.combat.kuudra_death", "☠",
            "\\s*☠ (?<player>\\w{1,16}) \\S.*\\.", " ☠ Alex was killed by Kuudra Follower.",
            " ☠ You were killed by Kuudra Follower.");
    /** Source: Athen StunHelper.kt, IQ KuudraStunTracker.java; OBSERVED */
    static final TextPattern CANNONBALL = TextPattern.anchored("chat.combat.kuudra_cannonball", "You purchased",
            "\\s*You purchased Human Cannonball!\\s*", "You purchased Human Cannonball!");
    /** Read only after the purchase line. Source: IQ, the titles 3, 2 and 1 before the shot; OBSERVED */
    static final TextPattern CANNON_COUNT = TextPattern.of("title.combat.kuudra_cannon_count", "[123]", "3", "2", "1");
}
