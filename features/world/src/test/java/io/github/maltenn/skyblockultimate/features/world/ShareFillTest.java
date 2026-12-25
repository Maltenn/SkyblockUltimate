package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ShareFillTest {
    private final Optional<Vec3> feet = Optional.of(new Vec3(12.8, 70.9, -12.5));
    private final List<Waypoint> saved = List.of(new Waypoint("gem", 80, 64, 2, 0),
            new Waypoint("gem 3", 13, 70, -13, 0), new Waypoint("gem 4", 30, 70, -20, 0));

    private ShareFill.Result fill(String input) {
        boolean here = input.contains("!here");
        return ShareFill.build(new ShareToken(here ? "!here" : "!wp").find(input).orElseThrow(),
                here ? "here" : "waypoint", feet, saved, "§aVillage\t", true);
    }

    private ShareFill.Ok ok(String input, String note) {
        var result = assertInstanceOf(ShareFill.Ok.class, fill(input));
        String body = result.line().substring(result.line().indexOf("x:"));
        assertEquals(new CoordinateParser.Found(result.x(), result.y(), result.z(), note),
                new CoordinateParser(true).parse(body).orElseThrow());
        assertTrue(result.label().length() <= 80);
        return result;
    }

    @Test
    void blockAndNotes() {
        assertEquals("x: 12, y: 70, z: -13 | Village", ok("!here", "Village").line());
        assertEquals("/pc meet x: 12, y: 70, z: -13 | gate", ok("/pc meet !here gate", "gate").line());
        var hit = new ShareToken("!here").find("!here").orElseThrow();
        assertEquals("x: 12, y: 70, z: -13", ((ShareFill.Ok)
                ShareFill.build(hit, "here", feet, saved, "Village", false)).line());
        assertInstanceOf(ShareFill.Problem.class, fill("!here " + "a".repeat(240)));
        assertInstanceOf(ShareFill.Problem.class, fill("!here §abad"));
    }

    @Test
    void lookup() {
        assertEquals(80, ok("!wp GEM", "gem").x());
        assertEquals(13, ok("!wp", "gem 3").x());
        assertEquals(30, ok("!wp gem 4", "gem 4").x());
        assertInstanceOf(ShareFill.Problem.class, fill("!wp ge"));
        assertInstanceOf(ShareFill.Problem.class, fill("!wp unknown"));
        var hit = new ShareToken("!wp").find("!wp ge").orElseThrow();
        var unique = (ShareFill.Ok) ShareFill.build(hit, "waypoint", Optional.empty(), saved.subList(0, 1), "", true);
        assertEquals("gem · Enter fills it in · current channel", unique.label());
        assertInstanceOf(ShareFill.Problem.class, ShareFill.build(hit, "waypoint", feet, List.of(), "", true));
    }

    @Test
    void channels() {
        var commands = List.of("/pc ", "/p chat ", "/party chat ", "/ac ", "/gc ", "/oc ", "/cc ", "/msg Bob ",
                "/w Bob ", "/r ", "");
        var channels = List.of("party", "party", "party", "all chat", "guild", "officer", "co-op", "private",
                "private", "private", "current channel");
        for (int i = 0; i < commands.size(); i++) {
            var result = ok(commands.get(i) + "!here", "Village");
            assertEquals(channels.get(i), result.channel());
            assertTrue(result.line().startsWith(commands.get(i)));
            boolean all = result.channel().equals("all chat");
            assertEquals(all ? Tone.WARNING : Tone.SUCCESS, result.hint(false).tone());
            assertEquals(all, result.label().endsWith("all chat (public)"));
        }
    }
}
