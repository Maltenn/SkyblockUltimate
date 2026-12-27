package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.platform.chat.OwnChat;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

/** Client lifetime state kept separately from a single report. */
final class DiagnosticsSession {
    private final long start = System.currentTimeMillis();
    private final Set<Id> announced = new HashSet<>();
    private final SkyblockUltimateClient mod;
    private final ArrayDeque<Component> pending = new ArrayDeque<>();
    private long skyblockStart;
    private List<Setting<?>> settings;

    DiagnosticsSession(SkyblockUltimateClient mod) {
        this.mod = mod;
        var count = mod.session().values().publish(ValueKey.of("sbu.failed_features", Long.class));
        count.set(0L);
        mod.kernel().features().onFailure(id -> {
            var health = mod.kernel().features().health();
            count.set(health.stream().filter(f -> f.state() == FeatureState.FAILED).count());
            var last = health.stream().filter(f -> f.id().equals(id)).findFirst().orElseThrow().lastError().orElseThrow();
            mod.services().triggers().fire(Id.of("sbu.feature_failed"),
                    Map.of("feature", id.value(), "during", last.during()));
            if (announced.add(id)) {
                String label = SettingsCatalog.humanize(id.value().substring(id.value().indexOf('.') + 1));
                var name = Component.translatableWithFallback("skyblockultimate.feature." + id, label);
                var text = Component.empty().append(name)
                        .append(" turned itself off after repeated errors. /sbu diagnostics")
                        .withStyle(style -> style.withClickEvent(new ClickEvent.RunCommand("/sbu diagnostics")));
                pending.add(OwnChat.line(id.value(), text));
            }
        });
    }

    /** Only the settings are kept: the rows with their names are thrown away again. */
    private static List<Setting<?>> catalog(SkyblockUltimateClient mod) {
        try {
            return new SettingsCatalog(mod.kernel().modules(), (key, fallback) -> fallback).rows("").stream()
                    .<Setting<?>>map(SettingsCatalog.Row::setting).filter(Objects::nonNull).toList();
        } catch (RuntimeException | LinkageError | AssertionError e) {
            mod.recentProblems().add("diagnostics", "settings", "unavailable: " + e.getClass().getSimpleName());
            return List.of();
        }
    }

    /**
     * Read with the first report, not while the game starts: it loads the class of every feature in one go. The
     * title screen has done most of that by then, a little per tick ({@code FeatureManager.introduce}).
     */
    List<Setting<?>> settings() {
        if (settings == null) settings = catalog(mod);
        return settings;
    }

    void tick() {
        if (!pending.isEmpty()) {
            if (Minecraft.getInstance().player != null) {
                try {
                    OwnChat.show(pending.removeFirst());
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    mod.recentProblems().add("diagnostics", "failure notice", e);
                }
            }
        }
        if (!mod.session().context().onSkyblock()) skyblockStart = 0;
        else if (skyblockStart == 0) skyblockStart = System.currentTimeMillis();
    }

    long uptime(long now) {
        return now - start;
    }

    long skyblockTime(long now) {
        return skyblockStart == 0 ? 0 : now - skyblockStart;
    }
}
