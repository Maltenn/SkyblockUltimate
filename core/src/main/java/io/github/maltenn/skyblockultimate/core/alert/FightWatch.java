package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.CityProjectPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.GuidePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.function.Supplier;

/** Publishes {@link InFight#WHAT}. It works when something changes and never polls. */
public final class FightWatch {
    private final Values values;
    private final Supplier<SkyblockState> sky;
    private final ValuePublisher<String> what;
    private boolean boss;
    /** The run on this server is finished. The next one, on another server, counts again. */
    private String endedOn;

    public FightWatch(Values values, Triggers triggers, Supplier<SkyblockState> sky) {
        this.values = values;
        this.sky = sky;
        what = values.publish(InFight.WHAT);
        values.observe(SkyblockValues.ISLAND, ignored -> update());
        values.observe(SkyblockValues.SERVER, ignored -> update());
        triggers.listen(Id.of("dungeon.run_finished"), ignored -> ended());
        triggers.listen(Id.of("kuudra.run_done"), ignored -> ended());
    }

    /** The end of a run, read here: the features that also tell it can be switched off. */
    public void chat(String line) {
        if (endedOn != null) return;
        var end = InFight.dungeon(values) ? InFight.TEAM_SCORE : InFight.kuudra(values) ? GuidePatterns.KUUDRA_DOWN : null;
        if (end != null && sky.get().compiled(end).matcher(line).matches()) ended();
    }

    public void sidebar(Sidebar sidebar) {
        var fight = sky.get().compiled(CityProjectPatterns.FIGHT);
        boolean now = false;
        for (String line : sidebar.lines()) {
            if (fight.matcher(line.strip()).matches()) {
                now = true;
                break;
            }
        }
        if (now == boss) return;
        boss = now;
        update();
    }

    private String server() {
        return values.get(SkyblockValues.SERVER).orElse("");
    }

    private void ended() {
        endedOn = server();
        update();
    }

    private void update() {
        boolean dungeon = InFight.dungeon(values);
        boolean kuudra = InFight.kuudra(values);
        boolean run = dungeon || kuudra;
        if (!run || !server().equals(endedOn)) endedOn = null;
        String next = run && endedOn != null ? null : dungeon ? InFight.DUNGEON : kuudra ? InFight.KUUDRA
                : boss && values.get(SkyblockValues.ISLAND).isPresent() ? InFight.SLAYER : null;
        if (next == null) what.clear();
        else what.set(next);
    }
}
