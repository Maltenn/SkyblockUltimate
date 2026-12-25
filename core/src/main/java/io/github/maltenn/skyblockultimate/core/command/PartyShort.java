package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.regex.Pattern;

/**
 * The only short commands that may kick, hand over the party or disband it, which every other alias is
 * refused. They come from one feature, stand in no setting or shared text, and carry exactly the player
 * who was typed. The one name nobody types is the previous leader of {@code /rpt}.
 */
final class PartyShort {
    private static final Id OWNER = Id.of("everyday.party_commands");
    private static final Pattern PLAYER = Pattern.compile("\\w{1,16}");

    private PartyShort() {}

    static boolean allows(Id owner, String name, String rest, String answer) {
        if (!owner.equals(OWNER)) return false;
        String typed = rest.strip();
        return switch (name) {
            case "pk" -> PLAYER.matcher(typed).matches() && answer.equals("party kick " + typed);
            case "pt" -> PLAYER.matcher(typed).matches() && answer.equals("party transfer " + typed);
            case "rpt" -> typed.isEmpty() && answer.startsWith("party transfer ")
                    && PLAYER.matcher(answer.substring("party transfer ".length())).matches();
            case "pd" -> typed.isEmpty() && answer.equals("party disband");
            default -> false;
        };
    }
}
