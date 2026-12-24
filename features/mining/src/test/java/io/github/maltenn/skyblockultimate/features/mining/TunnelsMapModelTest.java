package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.TunnelsMapModel.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.TunnelsFootprint.Area;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TunnelsMapModelTest {
    private final TunnelsFootprint map = new TunnelsFootprint();
    private final List<Pin> veins = new ArrayList<>(), places = new ArrayList<>(), landmarks = new ArrayList<>();
    private final List<TunnelsGround.Cell> ground = new ArrayList<>();

    private Pin pin(int x, Gem.Type type) {
        return new Pin(type == null ? "Place" : type.label(), new Vec3(6 * x, 100, 0), type);
    }

    private TunnelsMapModel model(boolean cold) {
        return build(map, new Vec3(0, 100, 0), Area.TUNNELS, "↑", "normal", 3, cold,
                new Layers(veins, places, landmarks, List.of("Onyx"), pin(1, null), ground));
    }

    @Test void prioritiesAndLevelBoundary() {
        for (int i = 0; i <= 7; i++) {
            map.mark(i, 0, Area.TUNNELS, i == 7 ? 87 : 112);
            if (i < 6) places.add(pin(i, null));
            if (i < 5) veins.add(pin(i, Gem.Type.RUBY));
            if (i < 4) veins.add(pin(i, Gem.Type.ONYX));
            if (i < 3) landmarks.add(pin(i, null));
        }
        var m = model(false);
        assertEquals(m, model(false));
        assertEquals(List.of(ThemeTokens.TEXT, Tone.WARNING.color(), LANDMARK,
                ColorRef.rgb(TunnelGems.rgb(Gem.Type.ONYX)), ColorRef.argb(0x66000000 | TunnelGems.rgb(Gem.Type.RUBY)),
                Tone.ACCENT.color(), ColorRef.argb(0x8c8fe6ff), ColorRef.argb(0x308fe6ff), ColorRef.argb(0)),
                m.local().colors().subList(336, 345));
        assertEquals(7, LANDMARKS.size());
    }

    @Test void groundOfTheModIsFaintAndUnderEverything() {
        for (int i = 2; i < 6; i++) ground.add(new TunnelsGround.Cell(i, 0, 100, 100));
        ground.add(new TunnelsGround.Cell(6, 0, 130, 130));
        map.mark(2, 0, Area.TUNNELS, 100);
        map.mark(3, 0, Area.TUNNELS, 130);
        places.add(pin(4, null));
        assertEquals(List.of(ColorRef.argb(0x8c8fe6ff), ColorRef.argb(0x308fe6ff), Tone.ACCENT.color(), GROUND, GROUND_FAR,
                UNKNOWN), model(false).local().colors().subList(338, 344));
        assertEquals(2, model(false).count(), "walked cells only");
    }

    @Test void aBundledPlaceIsFainterAndGivesWay() {
        places.add(pin(2, null));
        veins.add(pin(3, Gem.Type.RUBY));
        for (int i = 2; i < 7; i++) {
            var type = i < 5 ? Gem.Type.RUBY : Gem.Type.ONYX;
            veins.add(new Pin(type.label(), new Vec3(6 * i, 100, 0), type, true));
        }
        assertEquals(List.of(Tone.ACCENT.color(), ColorRef.argb(0x66000000 | TunnelGems.rgb(Gem.Type.RUBY)),
                ColorRef.argb(0x33000000 | TunnelGems.rgb(Gem.Type.RUBY)),
                ColorRef.argb(0x7f000000 | TunnelGems.rgb(Gem.Type.ONYX))), model(false).local().colors().subList(338, 342));
        assertEquals(30, model(false).caption().meters());
    }

    @Test void fitAndCaption() {
        map.mark(-40, -10, Area.CAMP, 120);
        map.mark(39, 37, Area.LAKE, 90);
        var m = model(false);
        assertNull(m.caption());
        assertEquals("not seen yet", m.gems().getFirst().text());
        assertEquals(2, m.fitted().scale());
        assertEquals(40, m.fitted().cols());
        assertEquals(24, m.fitted().rows());
        assertNotEquals(UNKNOWN, m.fitted().colors().getFirst());
        assertNotEquals(UNKNOWN, m.fitted().colors().getLast());
        veins.add(pin(3, Gem.Type.ONYX));
        assertEquals("Onyx", model(false).caption().name());
        assertEquals("Camp", model(true).caption().name());
    }
}
