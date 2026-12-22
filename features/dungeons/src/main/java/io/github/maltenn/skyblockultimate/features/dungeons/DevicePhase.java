package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.function.Consumer;

final class DevicePhase {
    private RunClock run = new RunClock();
    private boolean ended;
    private final Runnable start, stop;

    DevicePhase(FeatureContext context, Runnable start, Runnable stop, Consumer<String> completed) {
        this.start = start;
        this.stop = stop;
        run.update(DungeonText.lines(context.service(SkyblockState.class).sidebar()));
        context.on(SidebarChanged.class, e -> {
            boolean known = run.floor() != null;
            if (run.update(DungeonText.lines(e.sidebar())) && (known || !seven())) reset(false);
        });
        context.on(ProfileChanged.class, e -> travel());
        context.on(ServerChanged.class, e -> travel());
        var values = context.service(Values.class);
        context.own(values.observe(SkyblockValues.SERVER, v -> travel()));
        context.own(values.observe(SkyblockValues.ISLAND, v -> travel()));
        var chat = context.service(ChatPatterns.class);
        var id = context.featureId();
        context.own(chat.on(id, SplitCues.ENTRY, m -> reset(false)));
        context.own(chat.on(id, SplitCues.END, m -> reset(true)));
        context.own(chat.on(id, SplitCues.TERMS.cue(), m -> reset(true)));
        context.own(chat.on(id, TickPatterns.STORM_DEFEATED, m -> arm()));
        context.own(chat.on(id, SplitCues.STORM.cue(), m -> arm()));
        context.own(chat.on(id, SimonPatterns.PROGRESS, m -> {
            if (seven()) arm();
            if ("completed a device".equals(m.group("kind"))) completed.accept(m.group("name"));
        }));
    }

    private boolean seven() { return "F7".equals(run.floor()) || "M7".equals(run.floor()); }

    private void arm() {
        if (!ended && (run.floor() == null || seven())) start.run();
    }

    private void travel() {
        run = new RunClock();
        reset(false);
    }

    private void reset(boolean end) {
        ended = end;
        stop.run();
    }
}
