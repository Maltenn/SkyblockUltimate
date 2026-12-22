package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.AtomKind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AtomScanTest {
    private static final Vec3 PLAYER = new Vec3(0, 64, 0);

    private static HeadStand head(int id, AtomKind kind, double x) {
        return new HeadStand(id, Optional.empty(), kind.hash, PLAYER.add(x, 0, 0), OptionalLong.empty());
    }

    private static List<AtomScan.Atom> scan(HeadStand... heads) {
        return AtomScan.scan(List.of(heads), id -> Optional.empty(), PLAYER, EnumSet.allOf(AtomKind.class));
    }

    @Test void selectionAndSkinChanges() {
        var heads = List.of(head(1, EXE, 0), head(2, WAI, .1), head(3, ZEE, .2));
        assertEquals(3, scan(heads.toArray(HeadStand[]::new)).size());
        for (var kind : values()) {
            var atoms = AtomScan.scan(heads, id -> Optional.empty(), PLAYER, Set.of(kind));
            assertEquals(1, atoms.size());
            assertEquals(kind, atoms.getFirst().kind());
        }
        assertEquals(EXE, scan(head(1, EXE, 0)).getFirst().kind());
        assertEquals(WAI, scan(head(1, WAI, 0)).getFirst().kind());
    }

    @Test void connectedComponentsKeepEveryBoxAndIgnoreReadOrder() {
        var a = head(1, EXE, 0);
        var b = head(3, EXE, .4);
        var c = head(2, EXE, 1.3);
        var two = scan(a, b);
        assertEquals(1, two.size());
        assertEquals(List.of(Box.around(a.position(), .5, 1.975), Box.around(b.position(), .5, 1.975)),
                two.getFirst().boxes());
        var chain = scan(a, b, c);
        assertEquals(chain, scan(c, b, a));
        assertEquals(1, chain.size());
        assertEquals(3, chain.getFirst().boxes().size());
    }

    @Test void nearest24() {
        var heads = new ArrayList<HeadStand>();
        for (int i = 0; i < 26; i++) heads.add(head(i, WAI, 50 - i * 2));
        var atoms = scan(heads.toArray(HeadStand[]::new));
        assertEquals(24, atoms.size());
        assertEquals(0, atoms.getFirst().distance());
        assertEquals(46, atoms.getLast().distance());
    }

    @Test void pairLimits() {
        var a = head(1, EXE, 0);
        for (double gap : List.of(1.0, 1.1, 12.0, 12.1)) {
            assertEquals(gap > 1 && gap <= 12, AtomScan.pair(scan(a, head(2, EXE, gap)), null) != null);
        }
        assertNull(AtomScan.pair(scan(a, head(2, WAI, 2)), null));
        assertNull(AtomScan.pair(scan(head(1, ZEE, 0), head(2, ZEE, 2)), null));
    }

    @Test void switchingNeedsAFullBlockOrLossOfTheOldPair() {
        var a = head(1, EXE, 0);
        var b = head(2, EXE, 4);
        var c = head(3, WAI, 7);
        var d = head(4, WAI, 10.1);
        var old = AtomScan.pair(scan(a, b), null);
        assertEquals(old, AtomScan.pair(scan(d, c, b, a), old));
        assertEquals(WAI, AtomScan.pair(scan(a, b, c, head(4, WAI, 10)), old).first().kind());
        assertEquals(WAI, AtomScan.pair(scan(a, c, d), old).first().kind());
    }
}
