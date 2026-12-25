package io.github.maltenn.skyblockultimate.core.price;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Locale;
import java.util.Optional;

/** Keep the automatic choice across empty server transfers, even under a manual override. */
public final class ValuationPolicy {
    public static final Setting<String> SETTING = Setting.choice("prices.valuation", "auto", "auto", "market", "npc");
    private String profile = "";
    private Valuation automatic = Valuation.MARKET;
    private String setting = "auto";
    private Valuation current = Valuation.MARKET;

    public Valuation current() {
        return current;
    }

    /** As the sidebar says now. On a visit it says nothing about the player's own profile. */
    public Optional<String> update(String choice, Values values) {
        var guest = values.get(SkyblockValues.GUEST);
        return update(choice, values.get(SkyblockValues.PROFILE_ID),
                guest.orElse(false) ? Optional.empty() : values.get(SkyblockValues.PROFILE_MODE),
                guest.isPresent() && !guest.get());
    }

    /** Returns the reason for an effective change, if any. */
    public Optional<String> update(String choice, Optional<String> id, Optional<String> mode, boolean sidebarRead) {
        if (id.isPresent() && !profile.equals(id.get())) {
            profile = id.get();
            automatic = Valuation.MARKET;
        }
        if (sidebarRead || mode.isPresent()) {
            automatic = switch (mode.orElse("").toLowerCase(Locale.ROOT)) {
                case "ironman", "stranded", "bingo" -> Valuation.NPC;
                default -> Valuation.MARKET;
            };
        }
        Valuation next = switch (choice) {
            case "market" -> Valuation.MARKET;
            case "npc" -> Valuation.NPC;
            default -> automatic;
        };
        boolean manual = !setting.equals(choice);
        setting = choice;
        if (current == next) return Optional.empty();
        current = next;
        return Optional.of(manual ? "setting" : "profile");
    }
}
