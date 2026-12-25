package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.regex.Pattern;

/** The order here is Tia's maintenance order. Keep the formatted evidence alongside plain chat. */
@Experimental
public final class RelayPatterns {
    private static final String PHONE = "§e[NPC] §dTia the Fairy§f: §b✆ §f§r§f";
    /** Source: SkyHanni Relay.kt; OBSERVED */
    public static final List<TextPattern> JOBS = List.of(
            job(1, "The first relay is on a branch of the large tree on the north-east of the fairy pond."),
            job(2, "The next relay is in the castle ruins!"),
            job(3, "The next relay is in the §bRoyal Palace §rwithin the Dwarven Mines."),
            job(4, "The next relay is on the highest spike of §dThe End§r."),
            job(5, "The next relay was placed by our consultant, Odger."),
            job(6, "Scarleton itself has one of the most robust connection to the 9f™ Network."),
            job(7, "The next relay is on top of the shack next to the shady inn right here close to the pond."),
            job(8, "The next relay is on top of a statue in the dungeon hub."),
            job(9, "The next relay is on top of the Auction House."));
    /** Source: SkyHanni TiaRelayWaypoints.kt; OBSERVED */
    public static final TextPattern FINISHED = TextPattern.anchored("chat.tia.finished", "maintenance",
            "(?:§a)?You completed the maintenance on the relay!",
            "§aYou completed the maintenance on the relay!", "You completed the maintenance on the relay!");
    /** Source: SkyHanni TiaRelayHelper.kt; OBSERVED */
    public static final TextPattern HEAR = TextPattern.of("lore.tia.hear", ".*Hear!.*", "Hear!");
    /** Source: SkyHanni TiaRelayHelper.kt; OBSERVED */
    public static final TextPattern DONE = TextPattern.of("lore.tia.done", ".*Done!.*", "Done!");

    private static TextPattern job(int number, String line) {
        String plain = line.replace("§b", "").replace("§r", "").replace("§d", "");
        String prefix = "(?:§e)?\\[NPC] (?:§d)?Tia the Fairy(?:§f)?: (?:§b)?[✆\\p{Co}]? *(?:§.)*";
        return TextPattern.anchored("chat.tia.relay_" + number, "Tia the Fairy",
                prefix + "(?:" + Pattern.quote(plain) + "|" + Pattern.quote(line) + ")",
                PHONE + line, "[NPC] Tia the Fairy: " + plain);
    }

    private RelayPatterns() {}
}
