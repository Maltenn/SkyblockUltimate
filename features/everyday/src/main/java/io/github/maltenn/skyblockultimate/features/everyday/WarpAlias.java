package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

@RegisterFeature(id = "everyday.warp_alias")
public final class WarpAlias implements Feature, CommandAliases.Provider {
    private static final String ROOT = "everyday.warp_alias.";
    public static final Setting<Boolean> BUILT_IN = Setting.toggle(ROOT + "built_in", true);
    public static final Setting<String> CUSTOM = Setting.text(ROOT + "custom", "").main();
    public static final Setting<String> OFF = Setting.text(ROOT + "off", "");
    public static final Setting<Boolean> HINT = Setting.toggle(ROOT + "hint", true);

    // Remember first uses across scope changes without keeping a game session alive.
    private static final Map<Values, Set<String>> SEEN = java.util.Collections.synchronizedMap(new WeakHashMap<>());
    private Settings settings;
    private Values values;
    private AliasBook book;
    private ValuePublisher<Long> count;
    private String island;
    private Map<String, String> active;

    @Override public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        var seen = SEEN.computeIfAbsent(values, _ -> new HashSet<>());
        var registry = context.service(CommandAliases.class);
        var alerts = context.service(Alerts.class);
        var triggers = context.service(Triggers.class);
        count = context.own(values.publish(ValueKey.of("everyday.warp_alias_count", Long.class)));
        var last = context.own(values.publish(ValueKey.of("everyday.warp_alias_last", String.class)));
        rebuild();
        for (Setting<?> key : List.of(BUILT_IN, CUSTOM, OFF, HINT)) {
            context.own(settings.onChange(key, _ -> rebuild()));
        }
        context.own(values.observe(SkyblockValues.ISLAND, _ -> refresh()));
        context.own(registry.add(context.featureId(), this));
        context.own(registry.onUsed(context.featureId(), use -> {
            int space = use.typed().indexOf(' ');
            String word = space < 0 ? use.typed() : use.typed().substring(0, space);
            String rest = space < 0 ? "" : use.typed().substring(space);
            if (!book.lookup(word, rest, island).equals(Optional.of(use.sent()))) return;
            String name = word.toLowerCase(Locale.ROOT);
            last.set(name);
            if (seen.add(AliasBook.entry(word)) && settings.get(HINT)) {
                alerts.line("/" + name + rest + " → /" + use.sent(), 3);
            }
            triggers.fire(Id.of("everyday.warp_alias_used"), Map.of("alias", name, "command", use.sent()));
        }));
    }

    private void rebuild() {
        book = new AliasBook(settings.get(BUILT_IN), settings.get(CUSTOM), settings.get(OFF));
        refresh();
    }

    private void refresh() {
        island = values.get(SkyblockValues.ISLAND).orElse("");
        active = Map.copyOf(book.names(island));
        count.set((long) active.size());
    }

    @Override public Optional<String> replace(String name, String rest) {
        return book.lookup(name, rest, island);
    }

    @Override public Map<String, String> names() { return active; }
}
