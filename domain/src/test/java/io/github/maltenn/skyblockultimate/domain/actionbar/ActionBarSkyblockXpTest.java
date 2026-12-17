package io.github.maltenn.skyblockultimate.domain.actionbar;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockXpGained;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class ActionBarSkyblockXpTest {
    @Test
    void examplesMatch() {
        var pattern = ActionBarState.SKYBLOCK_XP;
        for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
    }

    @Test
    void separateFromSkillsAndResetOnGapOrLeave() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        ActionBarState.register(catalog);
        var bus = new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); });
        var xp = new ArrayList<SkyblockXpGained>();
        var skills = new ArrayList<SkillXpGained>();
        bus.subscribe(Id.of("test"), SkyblockXpGained.class, EventPriority.NORMAL, xp::add);
        bus.subscribe(Id.of("test"), SkillXpGained.class, EventPriority.NORMAL, skills::add);
        var bar = new ActionBarState(catalog, new PublishedValues(new ValueRegistry(thread)), bus);
        String text = "500/600\uE010    +5 SkyBlock XP ( Fairy Souls ) (45/100)    200/300\uE003";
        bar.accept(text);
        bar.accept(text);
        var gain = new SkyblockXpGained(5, "Fairy Souls", OptionalLong.of(45), OptionalLong.of(100));
        assertEquals(List.of(gain), xp);
        assertTrue(skills.isEmpty());
        bar.accept("+3 Mining (45.2%)");
        assertEquals(1, skills.size());
        bar.accept("+10 Combat (123/1.5M)");
        assertEquals(1_499_877d, skills.getLast().remaining().orElseThrow());
        bar.accept("+5 Foraging (0/2k)");
        assertEquals(2_000d, skills.getLast().needed().orElseThrow());
        bar.accept("+5 Mining (1,234/1.2b)");
        assertEquals(1_200_000_000d, skills.getLast().needed().orElseThrow());
        bar.accept(text);
        bar.leaveSkyblock();
        bar.accept(text);
        assertEquals(List.of(gain, gain, gain), xp);
        bar.accept("+1,200 SkyBlock XP (Pet Score)");
        assertEquals(new SkyblockXpGained(1200, "Pet Score", OptionalLong.empty(), OptionalLong.empty()), xp.getLast());
        bar.accept("+2 SkyBlock XP (47/100)");
        assertEquals("", xp.getLast().reason());
        assertEquals(47, xp.getLast().progress().orElseThrow());
    }
}
