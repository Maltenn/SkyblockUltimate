package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.alert.AlertHistory;
import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import io.github.maltenn.skyblockultimate.features.combat.PlayerTagList;
import io.github.maltenn.skyblockultimate.features.combat.PlayerTags;
import io.github.maltenn.skyblockultimate.features.everyday.AliasList;
import io.github.maltenn.skyblockultimate.features.everyday.MuteList;
import io.github.maltenn.skyblockultimate.features.everyday.MuteSounds;
import io.github.maltenn.skyblockultimate.features.everyday.ChatWordList;
import io.github.maltenn.skyblockultimate.features.everyday.ChatWords;
import io.github.maltenn.skyblockultimate.features.everyday.NavList;
import io.github.maltenn.skyblockultimate.features.everyday.QuickNav;
import io.github.maltenn.skyblockultimate.features.everyday.Radial;
import io.github.maltenn.skyblockultimate.features.everyday.RadialList;
import io.github.maltenn.skyblockultimate.features.everyday.ReminderList;
import io.github.maltenn.skyblockultimate.features.everyday.Reminders;
import io.github.maltenn.skyblockultimate.features.everyday.ScoreboardLines;
import io.github.maltenn.skyblockultimate.features.everyday.ScoreboardList;
import io.github.maltenn.skyblockultimate.features.everyday.TodoList;
import io.github.maltenn.skyblockultimate.features.everyday.Todos;
import io.github.maltenn.skyblockultimate.features.everyday.WarpAlias;
import io.github.maltenn.skyblockultimate.platform.chat.AliasHost;
import io.github.maltenn.skyblockultimate.platform.ui.Words;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabSectionList;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** The player's own lists that live in a setting: {@code /sbu <word> edit}, and Edit in the settings. */
final class PlayerLists {
    /** By the setting each is saved in. */
    private static final Map<String, Function<Settings, EditList>> LISTS = Map.of(
            Todos.TASKS.id().value(), TodoList::new,
            WarpAlias.CUSTOM.id().value(), settings -> new AliasList(settings, KeyShare::risk, AliasHost::declared),
            QuickNav.BUTTONS.id().value(), NavList::new,
            Reminders.LIST.id().value(), ReminderList::new,
            Radial.SLICES.id().value(), RadialList::new,
            PlayerTags.ENTRIES.id().value(), PlayerTagList::new);

    private PlayerLists() {}

    static Optional<EditList> of(String setting, Kernel kernel) {
        if (setting.equals(ScoreboardLines.LINES.id().value())) {
            // This one also shows what the scoreboard says now.
            return Optional.of(new ScoreboardList(kernel.settings(), kernel.services().get(SkyblockState.class),
                    kernel.services().get(SidebarLines.class), kernel.services().get(DisplayMasks.class),
                    kernel.services().get(io.github.maltenn.skyblockultimate.api.value.Values.class)));
        }
        if (setting.equals(VanillaStyle.TAB_SECTIONS.id().value())) {
            // And this one what the player list holds on this island.
            return Optional.of(new TabSectionList(kernel.settings(), kernel.services().get(SkyblockState.class)));
        }
        // These two play what is chosen.
        if (setting.equals(MuteSounds.RULES.id().value())) {
            return Optional.of(new MuteList(kernel.settings(), kernel.services().get(Alerts.class)::play));
        }
        if (setting.equals(ChatWords.WORDS.id().value())) {
            return Optional.of(new ChatWordList(kernel.settings(), kernel.services().get(SoundLibrary.class).files(),
                    kernel.services().get(Alerts.class)::play));
        }
        return Optional.ofNullable(LISTS.get(setting)).map(list -> list.apply(kernel.settings()));
    }

    /** What the mod said this session. */
    static EditList recent(SkyblockUltimateClient mod) {
        var catalog = new SettingsCatalog(mod.kernel().modules(), (key, fallback) -> {
            String full = "skyblockultimate." + key;
            String text = Words.of(full);
            return text.equals(full) ? fallback : text;
        });
        return new AlertHistory(mod.services().alerts().log(), catalog, mod.kernel().settings(),
                () -> mod.kernel().features().refresh(), System::currentTimeMillis);
    }

    /** Opens the editor for {@code edit}. False for any other input. */
    static boolean edit(SkyblockUltimateClient mod, Setting<?> setting, String input) {
        if (!input.strip().equalsIgnoreCase("edit")) return false;
        mod.requestList(of(setting.id().value(), mod.kernel()).orElseThrow());
        return true;
    }
}
