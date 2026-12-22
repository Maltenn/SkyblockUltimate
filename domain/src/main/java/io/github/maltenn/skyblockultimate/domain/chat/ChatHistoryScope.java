package io.github.maltenn.skyblockultimate.domain.chat;

import java.util.Locale;
import java.util.UUID;

public record ChatHistoryScope(UUID account, String host) {
    public static ChatHistoryScope of(UUID account, String serverAddress, boolean singleplayer, boolean realms) {
        if (singleplayer || realms) return new ChatHistoryScope(account, singleplayer ? "singleplayer" : "realms");
        String host = serverAddress.strip().toLowerCase(Locale.ROOT);
        if (host.endsWith(":25565") && (host.startsWith("[") || host.indexOf(':') == host.lastIndexOf(':'))) {
            host = host.substring(0, host.length() - 6);
        }
        if (!host.equals("alpha.hypixel.net") && host.endsWith(".hypixel.net")) host = "hypixel.net";
        if (host.equals("realms") || host.equals("singleplayer")) host += ":25565";
        return new ChatHistoryScope(account, host);
    }

    /** Check the full identity as well as the shortened file name before displaying local data. */
    String key() {
        return account + "/" + host;
    }

    public String fileName() {
        String safe = host.replaceAll("[^a-z0-9._-]", "_").replaceAll("[.]{2,}", "_");
        return account.toString().substring(0, 8) + "-" + safe.substring(0, Math.min(200, safe.length())) + ".jsonl";
    }
}
