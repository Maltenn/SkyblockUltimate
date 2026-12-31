package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class VerminPatterns {
    private VerminPatterns() {}

    /** Source: SkyHanni VerminTracker.kt; OBSERVED */
    public static final TextPattern VACUUMED = TextPattern.anchored("chat.rift.vermin_vacuumed", "You vacuumed",
            "^You vacuumed an? (?<kind>Silverfish|Spider|Fly)[!.]?",
            "You vacuumed a Silverfish!", "You vacuumed a Spider!", "You vacuumed a Fly!");

    /** Source: SkyHanni VerminTracker.kt; OBSERVED */
    public static final TextPattern BIN = TextPattern.of("menu.rift.vermin_bin", "Vermin Bin", "Vermin Bin");

    /** Source: SkyHanni VerminTracker.kt; OBSERVED */
    public static final TextPattern BIN_LINE = TextPattern.of("lore.rift.vermin_bin_line",
            "\\s*Vermin Bin: +(?<count>\\d{1,10}(?:,\\d{3}){0,2}) +(?<kind>\\w+)\\s*",
            "Vermin Bin: 27 Silverfishes", "Vermin Bin: 19 Flies", "Vermin Bin: 1 Spider");

    // SkyHanni allows text before and after the count, so this does too.
    /** Source: SkyHanni ShowMotesNpcSellPrice.kt; OBSERVED */
    public static final TextPattern STACKS = TextPattern.anchored("chat.rift.grubber_stacks", "Grubber Stack",
            "(?:[^:]*? |(?:\\[NPC] )?(?:Motes |Mc)Grubber: )?You have (?<stacks>[0-5]) Grubber Stacks?(?:[!.,:;]? .*|[!.])?",
            "You have 3 Grubber Stacks", "You have 5 Grubber Stacks", "You have 1 Grubber Stack");

    /** Source: Skyblocker McGrubberUpdater.java; OBSERVED. Tasks ➜ Consumables: recording 2026-12-14; VERIFIED */
    public static final TextPattern CONSUMABLES = TextPattern.of("menu.rift.consumable_items",
            "Miscellaneous\\s*(?:->|[➜➤→»›>:–-])\\s*Consumable Items|Tasks ➜ Consumables",
            "Tasks ➜ Consumables", "Miscellaneous ➜ Consumable Items", "Miscellaneous > Consumable Items");

    /** Source: Skyblocker McGrubberUpdater.java; OBSERVED */
    public static final TextPattern PROGRESS = TextPattern.of("lore.rift.burger_progress",
            "\\s*Total Progress: +(?<percent>\\d{1,3})%\\s*",
            "Total Progress: 60%", "Total Progress: 0%", "Total Progress: 100%");

    /** Source: SkyHanni RiftApi.kt (inWestVillage, scoreboard area); OBSERVED */
    public static final TextPattern AREA = TextPattern.of("sidebar.rift.west_village",
            "\\s*(?:West Village|Infested House)\\s*", "West Village", "Infested House");
    public static final List<TextPattern> ALL = List.of(VACUUMED, BIN, BIN_LINE, STACKS, CONSUMABLES, PROGRESS, AREA);
}
