package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.BitSet;
import java.util.Map;

class HollowsMapModelTest {
    @Test void learnedCentreAndCorners() {
        var map = new ZoneMap();
        var zones = HollowsGrid.zones(map);
        assertEquals(HollowsZone.JUNGLE, zones.getFirst());
        assertEquals(HollowsZone.MITHRIL, zones.get(31));
        assertEquals(HollowsZone.GOBLIN, zones.get(992));
        assertEquals(HollowsZone.PRECURSOR, zones.getLast());
        assertEquals(16, zones.stream().filter(HollowsZone.NUCLEUS::equals).count(), "an estimate before the first visit");
        map.load("west|480|478;east|546|548;north|480|478;south|546|548");
        var learned = HollowsGrid.zones(map);
        assertEquals(HollowsZone.NUCLEUS, learned.get(495));
        assertEquals(HollowsZone.NUCLEUS, learned.get(528));
    }

    private HollowsMapModel frame(HollowsBook.Evidence evidence) {
        var p = new Vec3(202, 100, 202);
        var pins = HollowsMapModel.pins(Map.of(HollowsPlace.FAIRY_GROTTO,
                new HollowsBook.Spot(p, evidence, "")), p, HollowsMapModel.NORTH_UP);
        var bits = new BitSet();
        bits.set(0, 3);
        return new HollowsMapModel(HollowsGrid.zones(new ZoneMap()), bits, pins, 1, 0,
                "↑", HollowsZone.JUNGLE, false, "", 3, null, "", true, HollowsMapModel.NORTH_UP);
    }

    @Test void layersAndCertainty() {
        var model = frame(HollowsBook.Evidence.AREA_ENTRY);
        assertEquals(model, frame(HollowsBook.Evidence.AREA_ENTRY));
        assertEquals(ThemeTokens.TEXT, model.color(0));
        assertEquals(Tone.WARNING.color(), model.color(1));
        assertEquals(ColorRef.argb(0x99ff55ff), model.color(32));
        assertEquals(model.color(32), model.color(33));
        assertEquals(ColorRef.argb(0xffff55ff), frame(HollowsBook.Evidence.NPC).color(33));
        assertEquals(ColorRef.argb(0x8caa55ff), model.color(2));
        assertEquals(ColorRef.argb(0x30aa55ff), model.color(34));
    }

    @Test void northUp() {
        assertEquals("↓", HollowsMapModel.facing(0));
        assertEquals("↑", HollowsMapModel.facing(180));
        assertEquals("→", HollowsMapModel.facing(-90));
    }
}
