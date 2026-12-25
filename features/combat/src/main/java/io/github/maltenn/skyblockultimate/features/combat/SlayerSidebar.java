package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Optional;

/**
 * The quest the sidebar shows, for every slayer feature: {@code slayer.boss}, {@code slayer.progress} and
 * {@code slayer.xp_current}. Not part of the slayer tracker, because miniboss marks, boss helpers and slayer
 * profit need the quest also when the player has switched that card off.
 */
final class SlayerSidebar implements Feature {
    static final SharedReading<SlayerSidebar> READING = new SharedReading<>(SlayerSidebar::new);

    private ValuePublisher<String> boss;
    private ValuePublisher<String> progress;
    private ValuePublisher<Long> current;
    private Optional<String> profile;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        ChatPatterns chat = context.service(ChatPatterns.class);
        boss = context.own(values.publish(SlayerTracker.BOSS));
        progress = context.own(values.publish(SlayerTracker.PROGRESS));
        current = context.own(values.publish(SlayerTracker.XP_CURRENT));
        context.on(SidebarChanged.class, e -> read(e.sidebar()));
        for (var line : List.of(SlayerTracker.STARTED, SlayerTracker.SLAIN, SlayerTracker.FAILED)) {
            context.own(chat.on(context.featureId(), line, m -> current.clear()));
        }
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> current.clear()));
        profile = values.get(SkyblockValues.PROFILE_ID);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isEmpty()) return;
            if (profile.isPresent() && !profile.equals(id)) current.clear();
            profile = id;
        }));
        read(context.service(SkyblockState.class).sidebar());
    }

    private void read(Sidebar sidebar) {
        var quest = SlayerTracker.quest(sidebar);
        // The amount first: whoever hears of a boss looks at it to tell a new quest from a finished one.
        quest.flatMap(SlayerTracker.Quest::amount).ifPresentOrElse(n -> current.set(n.current()), current::clear);
        if (quest.isEmpty()) {
            boss.clear();
            progress.clear();
            return;
        }
        boss.set(quest.get().boss());
        progress.set(quest.get().progress());
    }
}
