package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.function.BiConsumer;

final class PartyInvitePatterns {
    private static final String RANK = "(?:\\[[^\\]]{1,20}] )?";
    private static final String LINE = "(?:-{5,}\\s*)?";

    private PartyInvitePatterns() {}

    /** One message with line breaks. Source: SkyHanni AcceptLastPartyInvite.kt, Skyblocker AcceptRepartyTest.java; OBSERVED */
    static final TextPattern INVITED = TextPattern.anchored("chat.party.invited", "has invited you to join",
            LINE + RANK + "(?<player>\\w{1,16}) has invited you to join their party!"
                    + "(?:\\s+You have (?<seconds>\\d{1,3}) seconds to accept\\.[^\\n]{0,60})?\\s*" + LINE,
            "-----------------------------\n[MVP+] 1wolvesgaming has invited you to join their party!\n"
                    + "You have 60 seconds to accept. Click here to join!\n-----------------------------",
            "[MVP+] STPREAPER has invited you to join their party!",
            "[VIP] VrxyOwnsYou_ has invited you to join their party!",
            "SkyLime1213 has invited you to join their party!");

    /** Source: SkyHanni AcceptLastPartyInvite.kt; OBSERVED */
    static final TextPattern EXPIRED = TextPattern.anchored("chat.party.invite_expired", "The party invite from",
            LINE + "The party invite from " + RANK + "(?<player>\\w{1,16}) has expired\\.\\s*" + LINE,
            "The party invite from [MVP+] OE07 has expired.",
            "The party invite from [VIP] VrxyOwnsYou_ has expired.",
            "The party invite from TMOffline96 has expired.");

    /** Source: Skyblocker AcceptRepartyTest.java; OBSERVED */
    static final TextPattern DISBANDED = TextPattern.anchored("chat.party.disbanded_by", "has disbanded the party!",
            LINE + RANK + "(?<player>\\w{1,16}) has disbanded the party!\\s*" + LINE,
            "[VIP+] KoloiYolo has disbanded the party!",
            "Alex has disbanded the party!");

    /** What {@code /boop} sends. Source: SkyHanni PartyOnBoop.kt, ChatSenderPatterns; OBSERVED */
    static final TextPattern BOOPED = TextPattern.anchored("chat.party.booped", ": Boop!",
            "From " + RANK + "(?<player>\\w{1,16}): Boop!\\s*",
            "From [MVP+] Eisengolem: Boop!", "From nea89o: Boop!");

    /** Seconds count from joining the server. Source: SkyHanni PreventEarlyCommands.kt; OBSERVED */
    static final TextPattern TOO_EARLY = TextPattern.anchored("chat.command.too_early", "You may only use this command after",
            "You may only use this command after (?<seconds>\\d{1,3})s on the server!",
            "You may only use this command after 4s on the server!");

    static void register(BiConsumer<String, TextPattern> observed) {
        observed.accept("SkyHanni AcceptLastPartyInvite.kt, Skyblocker AcceptRepartyTest.java", INVITED);
        observed.accept("SkyHanni AcceptLastPartyInvite.kt", EXPIRED);
        observed.accept("Skyblocker AcceptRepartyTest.java", DISBANDED);
        observed.accept("SkyHanni PartyOnBoop.kt, PlayerChatManager.kt", BOOPED);
        observed.accept("SkyHanni PreventEarlyCommands.kt", TOO_EARLY);
    }
}
