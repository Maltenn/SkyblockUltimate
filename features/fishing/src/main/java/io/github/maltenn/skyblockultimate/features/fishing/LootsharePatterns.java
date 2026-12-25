package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class LootsharePatterns {
    private LootsharePatterns() {}

    private static final String PLAYER = "(?:\\[[^\\]]{1,20}] )?(?<player>\\w{1,16})";
    /** Source: SBO DianaState.kt, Feesh HideLootshareMessages.kt; OBSERVED. Shard shares ("LOOT SHARE! You
     * received an Alligator Shard for assisting KingOFFLies!", Feesh ShardsCaughtPublisher.kt) belong to the
     * shard tracker and are left out on purpose. */
    public static final TextPattern SHARE = TextPattern.anchored("chat.fishing.loot_share", "LOOT SHARE",
            "^LOOT SHARE!? You received (?!.* Shards? for assisting )[^:!]+ for assisting " + PLAYER + "!?$",
            "LOOT SHARE You received loot for assisting Finch!",
            "LOOT SHARE! You received loot for assisting [MVP+] River_7!",
            "LOOT SHARE You received loot for assisting Schnabbelschnutz!");
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern CALL = TextPattern.anchored("chat.fishing.lootshare_call", "Party > ",
            "^Party > " + PLAYER + "(?: [\\p{S}ቾ])?: (?i:loot[ -]*share|ls)[!?]*(?: +\\S+){0,5}$",
            "Party > [MVP+] Finch: Lootshare!", "Party > River_7: LS", "Party > Finch: loot share here?", "Party > Finch ቾ: ls");
    public static final List<TextPattern> ALL = List.of(SHARE, CALL);
}
