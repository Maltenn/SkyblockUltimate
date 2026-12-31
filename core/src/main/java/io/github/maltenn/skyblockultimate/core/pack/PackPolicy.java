package io.github.maltenn.skyblockultimate.core.pack;

import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Which settings may go into a pack, and come out of one. The same answer both ways: a code made by hand gets no
 * further than one made here.
 *
 * <p>Out stay: everything a player wrote (names, tags, notes, commands), the online and Discord features, what
 * hides the player's own data, what guards their items, who a message goes to, and switches that do something once.
 */
public final class PackPolicy {
    /** Whole features and areas, by the start of the id. */
    private static final List<String> NEVER = List.of(
            // Talks to somebody else, or says who the player is.
            "online.", "social.",
            // The mod's own notices, such as an important update.
            "sbu.",
            "everyday.streamer_mode.", "combat.player_tags.", "combat.carry.", "dungeons.run_log.together", "chat.history.", "everyday.profile.",
            // A friend's setup never takes the guard off this player's items.
            "items.protection.", "items.protect_use.", "items.slot_lock.", "items.dungeon_salvage.", "items.quick_craft.",
            "items.sack_guard.", "items.order_guard.", "items.supercraft_loss.", "items.bulk_sell.", "items.ah_undercut.", "foraging.huntrap_guard.",
            "garden.visitor_guard.", "garden.contest_cape.", "world.hoppity_fish.hold", "foraging.beacon.stop_done",
            "everyday.chat_confirm.",
            // Goes as its own part, with the look the player had kept.
            "appearance.",
            // Follows the kind of profile, which is the player's own.
            "prices.",
            // How rich the player is and how often they are on.
            "items.minion_planner.", "items.skill_buyer.wisdom");
    /** The last word of a setting that does something once, or remembers something. */
    private static final Pattern ONCE = Pattern.compile("forget|record|measure|jump|(reset|clear)(_.*)?|.*_here|pin_start|learned|import|saved|seen");
    /** Where a message goes, whether a key sends it without asking, and what stops a wrong click. */
    private static final Pattern GUARD = Pattern.compile("(.*_)?(channel|guard)|guard_.*|share_server|share_others|key_at_once|chat_auto|confirm_warps");
    private static final Pattern COLOR = Pattern.compile("|[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8}");
    /** What the color field on the settings screen takes. */
    private static final int LONGEST_COLOR = 24;

    private PackPolicy() {
    }

    public static boolean travels(Setting<?> setting) {
        String id = setting.id().value();
        String last = id.substring(id.lastIndexOf('.') + 1);
        if (NEVER.stream().anyMatch(id::startsWith) || ONCE.matcher(last).matches() || GUARD.matcher(last).matches()) return false;
        // The player's own words stay home. A colour is the one text that says nothing about them.
        return setting.kind() != Setting.Kind.TEXT || last.contains("color") && !last.endsWith("colors")
                && setting.defaultValue() instanceof String text && COLOR.matcher(text).matches();
    }

    /** Whether this is what stops a wrong click in its feature. Turning the feature off takes that away too. */
    static boolean guards(Setting<?> setting) {
        String id = setting.id().value();
        return setting.kind() == Setting.Kind.TOGGLE && id.substring(id.lastIndexOf('.') + 1).matches("(.*_)?guard|guard_.*");
    }

    /**
     * Whether somebody else than the player may switch a whole feature off: not what guards their items, and not what
     * would take such a guard with it.
     */
    public static boolean mayTurnOff(Setting<Boolean> toggle, List<Setting<?>> options) {
        return travels(toggle) && options.stream().noneMatch(PackPolicy::guards);
    }

    /** Whether this value may be stored. A colour setting takes nothing but a colour. */
    static boolean fits(Setting<?> setting, JsonPrimitive value) {
        return switch (setting.kind()) {
            // Typed freely before colors had a setting of their own, and stored as it was.
            case COLOR -> value.isString() && value.getAsString().length() <= LONGEST_COLOR
                    && (value.getAsString().isEmpty() || ColorCode.parse(value.getAsString()).isPresent());
            case TEXT -> value.isString() && COLOR.matcher(value.getAsString()).matches();
            case TOGGLE, WHOLE_NUMBER, NUMBER, CHOICE -> true;
        };
    }
}
