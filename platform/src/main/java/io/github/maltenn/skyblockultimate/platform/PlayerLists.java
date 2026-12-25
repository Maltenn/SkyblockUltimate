package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardLinesList;
import io.github.maltenn.skyblockultimate.features.combat.PlayerTagList;
import io.github.maltenn.skyblockultimate.features.combat.PlayerTags;
import io.github.maltenn.skyblockultimate.features.everyday.AliasList;
import io.github.maltenn.skyblockultimate.features.everyday.NavList;
import io.github.maltenn.skyblockultimate.features.everyday.QuickNav;
import io.github.maltenn.skyblockultimate.features.everyday.Radial;
import io.github.maltenn.skyblockultimate.features.everyday.RadialList;
import io.github.maltenn.skyblockultimate.features.everyday.TodoList;
import io.github.maltenn.skyblockultimate.features.everyday.Todos;
import io.github.maltenn.skyblockultimate.features.everyday.WarpAlias;
import io.github.maltenn.skyblockultimate.platform.chat.AliasHost;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.SidebarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** The player's own lists that live in a setting: {@code /sbu <word> edit}, and Edit in the settings. */
final class PlayerLists {
    /** By the setting each is saved in. */
    private static final Map<String, Function<Settings, EditList>> LISTS = Map.of(
            VanillaStyle.SCOREBOARD_LINES.id().value(),
            PlayerLists::board,
            VanillaStyle.SCOREBOARD_ADDED.id().value(), PlayerLists::board,
            Todos.TASKS.id().value(), TodoList::new,
            WarpAlias.CUSTOM.id().value(), settings -> new AliasList(settings, KeyShare::risk, AliasHost::declared),
            QuickNav.BUTTONS.id().value(), NavList::new,
            Radial.SLICES.id().value(), RadialList::new,
            PlayerTags.ENTRIES.id().value(), PlayerTagList::new);

    private PlayerLists() {}

    private static EditList board(Settings settings) {
        return new BoardLinesList(settings, VanillaStyle.SCOREBOARD_LINES, VanillaStyle.SCOREBOARD_ADDED, SidebarStyle::seen);
    }

    static Optional<EditList> of(String setting, Settings settings) {
        return Optional.ofNullable(LISTS.get(setting)).map(list -> list.apply(settings));
    }

    /** Opens the editor for {@code edit}. False for any other input. */
    static boolean edit(SkyblockUltimateClient mod, Setting<?> setting, String input) {
        if (!input.strip().equalsIgnoreCase("edit")) return false;
        mod.requestList(of(setting.id().value(), mod.kernel().settings()).orElseThrow());
        return true;
    }
}
