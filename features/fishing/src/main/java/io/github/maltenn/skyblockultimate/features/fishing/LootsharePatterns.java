package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified fishing party and assistance messages. */
public final class LootsharePatterns {
    private LootsharePatterns() {}

    private static final String PLAYER = "(?:\\[[^\\]]{1,20}] )?(?<player>\\w{1,16})";
    public static final TextPattern SHARE = TextPattern.anchored("chat.fishing.loot_share", "LOOT SHARE",
            "^LOOT SHARE!? You received loot for assisting " + PLAYER + "!$",
            "LOOT SHARE You received loot for assisting Finch!",
            "LOOT SHARE! You received loot for assisting [MVP+] River_7!");
    public static final TextPattern CALL = TextPattern.anchored("chat.fishing.lootshare_call", "Party > ",
            "^Party > " + PLAYER + ": (?i:loot[ -]*share|ls)[!?]*(?: +\\S+){0,5}$",
            "Party > [MVP+] Finch: Lootshare!", "Party > River_7: LS", "Party > Finch: loot share here?");
    public static final List<TextPattern> ALL = List.of(SHARE, CALL);
}
