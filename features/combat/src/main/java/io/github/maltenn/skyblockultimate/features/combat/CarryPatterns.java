package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class CarryPatterns {
    private CarryPatterns() {}

    private static final String COINS =
            " (?<coins>[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,12}(?:\\.[0-9]{1,3})?)(?<unit>[kKmMbB]?) coins";

    /** Source: SkyHanni CarryTracker.kt, Feesh InventoryItemPickupPublisher.kt; OBSERVED */
    static final TextPattern TRADED = TextPattern.anchored("chat.carry.trade_completed", "Trade completed",
            "Trade completed with (?:\\[[A-Za-z0-9+ -]+] +)?(?<partner>\\w{1,16})!?",
            "Trade completed with [MVP+] Player!", "Trade completed with Player!", "Trade completed with [VIP] Player_2!");
    /** Source: SkyHanni CarryTracker.kt; OBSERVED for the 500k form, the other amounts follow the trade menu's short form. */
    static final TextPattern GAINED = TextPattern.anchored("chat.carry.coins_gained", " coins", "\\s*\\+" + COINS,
            " + 500k coins", "+ 500k coins", " + 1.5M coins", " + 250,000 coins");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern GIVEN = TextPattern.anchored("chat.carry.coins_given", " coins", "\\s*-" + COINS,
            " - 500k coins", "- 1.5M coins");
    /** Source: SkyHanni MobFilter.kt, live recording 2026-12-14 (Voidgloom Seraph II); OBSERVED */
    static final TextPattern TIER = TextPattern.of("mob.carry.slayer_tier",
            "(?:\\[Lv[0-9]+] *)?[^\\p{L}\\p{N}\\[]*(?<boss>Revenant Horror|Tarantula Broodfather|Sven Packmaster"
                    + "|Voidgloom Seraph|Inferno Demonlord|(?:Riftstalker )?Bloodfiend) (?<tier>I{1,3}|IV|V)(?: .*)?",
            "[Lv655] ☠ Voidgloom Seraph IV 94 Hits", "[Lv655] ☠ Voidgloom Seraph IV 143.2M/210M❤",
            "[Lv393] \uE078 Voidgloom Seraph II 12M/12M❤", "[Lv396] ☠ Tarantula Broodfather V 6.3M/10M❤",
            "☠ Inferno Demonlord IV 15M❤", "Bloodfiend III 312/1,800❤ ҉");
}
