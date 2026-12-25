package io.github.maltenn.skyblockultimate.domain.command;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Which subcommands {@code /p}, {@code /f} and {@code /g} have, and whose name belongs after each. */
final class SocialCommands {
    /** Whose name an argument takes. */
    enum Who { ANYONE, PARTY, NOT_PARTY, INVITER, FRIEND, NOT_FRIEND, REQUESTER, GUILD, NOT_GUILD, MUTABLE }

    static final Map<String, List<String>> SUBCOMMANDS = Map.of(
            "p", List.of("invite", "accept", "list", "warp", "leave", "kick", "transfer", "promote", "demote",
                    "kickoffline", "disband", "chat", "mute", "poll", "private", "settings"),
            "f", List.of("add", "accept", "deny", "remove", "list", "best", "nickname", "requests",
                    "notifications", "removeall", "help"),
            "g", List.of("list", "online", "invite", "accept", "kick", "promote", "demote", "setrank", "transfer",
                    "member", "members", "mute", "unmute", "chat", "officerchat", "onlinemode", "info", "top", "log",
                    "history", "quest", "motd", "party", "menu", "mypermissions", "permissions", "notifications",
                    "settings", "toggle", "slow", "tag", "tagcolor", "rename", "discord", "create", "leave",
                    "disband", "help"));

    private static final Map<String, Map<String, Who>> AFTER = Map.of(
            "p", Map.of("invite", Who.NOT_PARTY, "accept", Who.INVITER, "kick", Who.PARTY, "transfer", Who.PARTY,
                    "promote", Who.PARTY, "demote", Who.PARTY),
            "f", Map.of("add", Who.NOT_FRIEND, "accept", Who.REQUESTER, "deny", Who.REQUESTER, "remove", Who.FRIEND,
                    "best", Who.FRIEND, "nickname", Who.FRIEND),
            "g", Map.of("invite", Who.NOT_GUILD, "kick", Who.GUILD, "promote", Who.GUILD, "demote", Who.GUILD,
                    "setrank", Who.GUILD, "transfer", Who.GUILD, "member", Who.GUILD, "mute", Who.MUTABLE,
                    "unmute", Who.MUTABLE));

    /** Commands whose first argument is a player. */
    private static final List<String> DIRECT = List.of("msg", "visit", "pv", "invite", "trade", "duel", "boop", "boo", "ah");
    /** Our short party commands (everyday.party_commands). */
    private static final List<String> SHORT = List.of("pk", "pp", "pt");

    static final List<String> ITEMS = List.of("item", "helmet", "chestplate", "leggings", "boots", "necklace",
            "cloak", "belt", "bracelet", "gloves", "pet");

    private SocialCommands() {}

    /** Commands that suggest players, for the switch and the history. */
    static boolean players(String command) {
        return SUBCOMMANDS.containsKey(command) || DIRECT.contains(command) || SHORT.contains(command);
    }

    static boolean grouped(String command) {
        return SUBCOMMANDS.containsKey(command);
    }

    /** Whose name comes next, or null when no name does. */
    static Who who(String command, List<String> previous) {
        if (grouped(command)) {
            return previous.size() != 1 ? null
                    : AFTER.get(command).get(previous.getFirst().toLowerCase(Locale.ROOT));
        }
        if (!previous.isEmpty()) return null;
        return DIRECT.contains(command) ? Who.ANYONE : SHORT.contains(command) ? Who.PARTY : null;
    }
}
