package io.github.maltenn.skyblockultimate.domain.command;

import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Friends, guild members and open friend requests, as far as the game has shown them. The party and
 * its invites come from outside. Names only, and only on this PC.
 */
public final class SocialBook {
    private static final String RANK = "(?:\\[[^\\]]{1,20}] )?";
    private static final String LINE = "(?:-{5,}\\s*)?";
    /** The bucket in {@link CompletionMemory}. Friends and guild belong to the account, not to a profile. */
    private static final String ACCOUNT = "account";

    /** Source: SkyHanni FriendApi.kt (add); OBSERVED */
    private static final TextPattern ADDED = TextPattern.anchored("autocomplete.friend_added", "You are now friends with",
            LINE + "You are now friends with " + RANK + "(?<player>\\w{1,16})\\s*" + LINE,
            "You are now friends with [MVP+] Throwpo");
    /** Source: SkyHanni FriendApi.kt (remove); OBSERVED */
    private static final TextPattern REMOVED = TextPattern.anchored("autocomplete.friend_removed", "from your friends list!",
            LINE + "You removed " + RANK + "(?<player>\\w{1,16}) from your friends list!\\s*" + LINE,
            "-----------------------------\nYou removed [MVP+] Throwpo from your friends list!\n-----------------------------");
    /** The wording is Skysoft's, the lines around it are allowed for. Source: Skysoft ChatTabMessageRouter.kt; OBSERVED */
    private static final TextPattern REQUEST = TextPattern.anchored("autocomplete.friend_request", "Friend request from",
            LINE + "Friend request from " + RANK + "(?<player>\\w{1,16})!?(?:\\s[^:>]{0,80})?" + LINE,
            "Friend request from [VIP] Name");
    /** A page of /f list, never a player's chat line. Source: SkyHanni FriendApi.kt (readFriendsList); OBSERVED */
    private static final TextPattern FRIEND_PAGE = TextPattern.anchored("autocomplete.friend_page", "Friends",
            "[^:>]{0,80}\\bFriends\\b[\\s\\S]*", "-----------------------------\n Friends (Page 1 of 3)");
    /** The hover text of a name on that page. Source: SkyHanni FriendApi.kt (rawname); OBSERVED */
    private static final TextPattern FRIEND_NAME = TextPattern.anchored("autocomplete.friend_name", "Click here to view",
            "\\s*Click here to view (?<player>\\w{1,16})'s profile\\s*", "\nClick here to view Throwpo's profile");
    /** Source: SkyHanni GuildApi.kt; OBSERVED */
    private static final TextPattern GUILD_LIST = TextPattern.anchored("autocomplete.guild_list", "Guild Name:",
            "Guild Name: .{1,60}", "Guild Name: Sky Players");
    /** Source: SkyHanni GuildApi.kt; OBSERVED */
    private static final TextPattern GUILD_ROW = TextPattern.anchored("autocomplete.guild_row", "●",
            "\\s*(?:" + RANK + "\\w{1,16} ?●\\s*){1,20}", "[MVP+] Throwpo ●  Alex ●", "Bob ●");
    /** Source: SkyHanni GuildApi.kt, cleaned with cleanPlayerName; OBSERVED */
    private static final TextPattern GUILD_NAME = TextPattern.of("autocomplete.guild_name",
            "\\s*" + RANK + "(?<player>\\w{1,16})\\s*", "[MVP+] Throwpo ", "Alex");

    static void register(PatternCatalog catalog) {
        catalog.observed("SkyHanni FriendApi.kt", ADDED, REMOVED, FRIEND_PAGE, FRIEND_NAME);
        catalog.observed("Skysoft ChatTabMessageRouter.kt", REQUEST);
        catalog.observed("SkyHanni GuildApi.kt", GUILD_LIST, GUILD_ROW, GUILD_NAME);
    }

    private final Set<String> friends = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final Set<String> guild = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final List<String> requests = new ArrayList<>();
    private List<String> party = List.of(), inviters = List.of();
    private boolean listing;

    /** The party as it stands, without you, and who invited you, the newest first. */
    public void party(List<String> members, List<String> invitedBy) {
        party = members;
        inviters = invitedBy;
    }

    public void chat(ChatReceived chat, PatternCatalog patterns, CompletionMemory memory) {
        String text = chat.text();
        if (text.contains("riend")) {
            String name = player(patterns, ADDED, text);
            if (name != null) {
                friend(name, memory);
            } else if ((name = player(patterns, REMOVED, text)) != null) {
                friends.remove(name);
                memory.forget(ACCOUNT, "friends", name);
            } else if ((name = player(patterns, REQUEST, text)) != null) {
                requests.removeIf(name::equalsIgnoreCase);
                requests.addFirst(name);
                if (requests.size() > 10) requests.removeLast();
            } else if (!chat.hover().isEmpty() && patterns.compiled(FRIEND_PAGE).matcher(text).matches()) {
                for (String hover : chat.hover()) {
                    String friend = player(patterns, FRIEND_NAME, hover);
                    if (friend != null) friend(friend, memory);
                }
            }
        } else if (text.startsWith("Guild Name:")) {
            listing = patterns.compiled(GUILD_LIST).matcher(text).matches();
        } else if (listing && text.startsWith("-----")) {
            listing = false;
        } else if (listing && text.indexOf('●') >= 0 && patterns.compiled(GUILD_ROW).matcher(text).matches()) {
            for (String part : text.split("●")) {
                String name = player(patterns, GUILD_NAME, part);
                if (name != null && guild.add(name)) memory.record(ACCOUNT, "guild", name);
            }
        }
    }

    private void friend(String name, CompletionMemory memory) {
        requests.removeIf(name::equalsIgnoreCase);
        if (friends.add(name)) memory.record(ACCOUNT, "friends", name);
    }

    private static String player(PatternCatalog patterns, TextPattern pattern, String text) {
        var match = patterns.compiled(pattern).matcher(text);
        return match.matches() ? match.group("player") : null;
    }

    List<String> party() { return party; }
    List<String> inviters() { return inviters; }
    List<String> requests() { return requests; }
    Set<String> friends(CompletionMemory memory) { return all(friends, memory.names(ACCOUNT, "friends")); }
    Set<String> guild(CompletionMemory memory) { return all(guild, memory.names(ACCOUNT, "guild")); }

    private static Set<String> all(Set<String> seen, List<String> remembered) {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        names.addAll(seen);
        names.addAll(remembered);
        return names;
    }
}
