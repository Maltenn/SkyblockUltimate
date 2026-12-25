package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.garden.GreenhousePlan.Spot;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.Deflater;
import org.junit.jupiter.api.Test;

class GreenhouseCodeTest {
    /** 0 Wheat Seeds, h Ashwreath, j Dustgrain, 12 Noctilume. */
    static String grid(Map<Integer, String> cells) {
        var out = new StringBuilder(".".repeat(100));
        cells.forEach((cell, letter) -> out.replace(cell, cell + 1, letter));
        return out.toString();
    }

    static String code(String text) {
        var deflater = new Deflater(9, true);
        deflater.setInput(text.getBytes(StandardCharsets.UTF_8));
        deflater.finish();
        var out = new byte[65536];
        int length = deflater.deflate(out);
        deflater.end();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(out, length));
    }

    /** LZ-string in its simplest valid form: every letter as a new one. */
    static String mutations(String json) {
        var bits = new ArrayList<Integer>();
        int width = 2, room = 0;
        var known = new HashMap<String, Integer>();
        int size = 3;
        String last = null;
        for (char c : json.toCharArray()) {
            String letter = String.valueOf(c);
            Integer seen = known.get(letter);
            if (seen != null) {
                write(bits, seen, width);
            } else {
                write(bits, 0, width);
                write(bits, c, 8);
                known.put(letter, size++);
            }
            if (last == null) {
                width = 3;
                room = 4;
            } else {
                if (seen == null && --room == 0) room = 1 << width++;
                size++;
                if (--room == 0) room = 1 << width++;
            }
            last = letter;
        }
        write(bits, 2, width);
        while (bits.size() % 6 != 0) bits.add(0);
        String safe = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+-$";
        var out = new StringBuilder();
        for (int i = 0; i < bits.size(); i += 6) {
            int six = 0;
            for (int b = 0; b < 6; b++) six = six << 1 | bits.get(i + b);
            out.append(safe.charAt(six));
        }
        return out.toString();
    }

    private static void write(List<Integer> bits, int value, int width) {
        for (int i = 0; i < width; i++) bits.add(value >> i & 1);
    }

    private static Spot at(GreenhousePlan plan, int x, int z) {
        return plan.spots().stream().filter(s -> s.covers(x, z)).findFirst().orElseThrow();
    }

    private static void refused(String pasted) {
        var wrong = assertThrows(IllegalArgumentException.class, () -> GreenhouseCode.read(pasted), pasted);
        assertTrue(wrong.getMessage().length() < 90);
        assertFalse(pasted.length() > 12 && wrong.getMessage().contains(pasted), "a stranger's text is not repeated");
    }

    @Test
    void readsSkyShards() {
        String code = code("0,h,12|j|" + grid(Map.of(0, "a", 3, "b", 21, "c", 99, "A")));
        for (String pasted : List.of(code, "  " + code + "\n", "https://greenhouse.skyshards.com/?layout=" + code + "&x=1",
                "https://greenhouse.skyshards.com/share/" + code,
                "https://greenhouse.skyshards.com/#layout=" + code, "layout=" + code)) {
            var plan = GreenhouseCode.read(pasted);
            assertEquals(4, plan.spots().size());
            assertEquals("Wheat Seeds", at(plan, 0, 0).crop().name());
            assertEquals("Ashwreath", at(plan, 3, 0).crop().name(), "columns run east");
            var big = at(plan, 2, 3);
            assertEquals("Noctilume", big.crop().name());
            assertEquals(List.of(1, 2, 2), List.of(big.x(), big.z(), big.size()), "its letter is the north-west block");
            assertTrue(at(plan, 9, 9).grows());
            assertEquals("Dustgrain", at(plan, 9, 9).crop().name());
        }
        var wide = GreenhouseCode.read(code("0,1|j|" + "ab" + "..".repeat(98) + "AA"));
        assertEquals("Potato", at(wide, 0, 0).crop().name(), "two letters a cell");
        assertTrue(at(wide, 9, 9).grows());
    }

    @Test
    void readsSkyMutations() {
        var big = new StringBuilder("[[0,0,\"Wheat Seeds\",1],[4,7,\"Zombud\",0]");
        for (int x = 7; x < 9; x++) for (int z = 1; z < 3; z++) big.append(",[").append(x).append(',').append(z).append(",\"Glasscorn\",1]");
        var plan = GreenhouseCode.read("https://skymutations.eu/greenhouse?layout=" + mutations(big + ",[0,9,\"Godseed\",1]]"));
        assertEquals("Wheat Seeds", at(plan, 9, 0).crop().name(), "x counts from the east");
        assertTrue(at(plan, 5, 7).grows());
        var glasscorn = at(plan, 2, 2);
        assertEquals(List.of(1, 1, 2), List.of(glasscorn.x(), glasscorn.z(), glasscorn.size()), "four blocks are one crop");
        assertEquals(1, at(plan, 9, 9).size(), "part of a crop stays what it says");
        assertEquals(4, plan.spots().size());
    }

    /** A full greenhouse with a Godseed place in it, packed as the site does (the same packer gives the site's own links). */
    private static final String FULL = "NrAMBoIIgdQCwKYEMAuACAyghATAzlOAIwC64Yx4UAwkgMYoCuBxZFATFQGIIBOAtggB2KAPaFS5CAGZuAS14IJbCABYq8ZOiy4W"
            + "kigFYqtBs2VTwANm59BI8awsB2eYvMUAHBsSpM2fO4QAJzG9Ex6bESQrkqOwFFRsD7a-hHkUZw0YWZxUbJQPALCYu5R6gUKsfpRR"
            + "klafrqlVqGmafHgLgW2xQ7V4F4VbrngIXW+OgFxnNCFdiVTlINVbJyZmuOp7pz5JuFb4OWzPfu1XJX71mMpjQuduzn6nANH9vujZ"
            + "0P6stD3bbKJL3mX3AmQ+y3IsnyAHFRPh-IRQGxZOUYXDcAikeBaqi8PDIJjLmD3LJOutrpNgQNfsSRjYiq84upoGSGhS2OpEtTGS"
            + "C6XNeuzwNDYbj0fjyOoUcK8YjxViqDjpQLCd0Gfp1J0idyBiyJm11KMufojDNznEjIkdZszTysq13EYhWicBjyEZJU6XcAjNipaK"
            + "ZV7mra9taNSqgWwjM9TUbaVdWW1rDMw-zyNYAdG2NY1sl4+5rDtsgmDrzjnFrKcM6nA5abvprHdC3n+iXVZnY5r9C4fo24i4Acn3"
            + "C5QZXgC58jW2eQXOVDWwXKcB73Ax25x1vPVdYPm0GHqv3ov9F5mTnN3EvJye4ebYCU8AvPkV+QvOUJ20vLVZ0-lwe2F4NSOvG1E8"
            + "rSvA1LzYEITU+CDFlfdwQkyT9gBCB8f3IEJDhHEJajguIQkuJCQlDelw3Q7dH2Q2NcNIEggA";

    @Test
    void readsAFullSkyMutationsLink() {
        var plan = GreenhouseCode.read("https://skymutations.eu/?layout=" + FULL.replace("+", "%2B").replace("$", "%24"));
        assertEquals(92, plan.spots().size());
        assertEquals(plan, GreenhouseCode.read(FULL), "without a link both formats are tried");
        var godseed = plan.spots().stream().filter(Spot::grows).toList();
        assertEquals(1, godseed.size());
        assertEquals(List.of(4, 3, 3), List.of(godseed.getFirst().x(), godseed.getFirst().z(), godseed.getFirst().size()));
        assertEquals("Wheat Seeds", at(plan, 9, 0).crop().name());
        assertEquals("Cactus", at(plan, 9, 1).crop().name());
        assertEquals("Fire", at(plan, 8, 0).crop().name());
    }

    @Test
    void refusesWhatIsNotAWholeLayout() {
        String good = code("0|j|" + grid(Map.of(0, "a", 99, "A")));
        for (String bad : List.of("", " ", "not base64!!", "hello", "AAAAAAAAAAAA", good.substring(0, good.length() / 2),
                "https://example.com/", "a".repeat(9000), "§cHello there my friend",
                code("0|j|" + ".".repeat(99)), code("0|" + grid(Map.of(0, "a"))), code("zz||" + grid(Map.of(0, "a"))),
                code("0||" + grid(Map.of(0, "b"))), code("0||" + ".".repeat(100)), code("0||aB" + "..".repeat(99)),
                code("12||" + grid(Map.of(9, "a"))), code("12,0||" + grid(Map.of(0, "a", 1, "b"))),
                code("0||" + "a".repeat(60000)),
                mutations("[]"), mutations("[[1,1,\"Nonsense\",1]]"), mutations("[[10,1,\"Fire\",1]]"),
                mutations("[[1,1,\"Fire\",1],[1,1,\"Cactus\",1]]"), mutations("[[1,1,\"Fire\",1] [2,1,\"Fire\",1]]"),
                mutations("[".repeat(5000)))) {
            refused(bad);
        }
    }

    @Test
    void savesTurnsAndSurvivesDamage() {
        var plan = GreenhouseCode.read(code("0,h,12|j|" + grid(Map.of(0, "a", 3, "b", 21, "c", 99, "A"))));
        assertEquals(Optional.of(plan), GreenhousePlan.load(plan.save()));
        assertEquals(plan, plan.left().right());
        assertEquals(plan, plan.right().right().right().right());
        assertEquals(plan, plan.mirror().mirror());
        assertEquals("Wheat Seeds", at(plan.right(), 9, 0).crop().name(), "north-west goes to north-east");
        assertEquals("Wheat Seeds", at(plan.left(), 0, 9).crop().name());
        var big = at(plan.right(), 7, 1);
        assertEquals(List.of(6, 1, 2), List.of(big.x(), big.z(), big.size()));
        for (String damaged : List.of("", "x", "0010", "001zz", "0010100101", "9921m", "00001", plan.save() + "1")) {
            assertEquals(Optional.empty(), GreenhousePlan.load(damaged), damaged);
        }
    }

    @Test
    void knowsCropsByNameItemAndSkin() {
        assertEquals(60, GreenhouseCrop.ALL.size());
        for (int i = 0; i <= 56; i++) assertTrue(GreenhouseCrop.shards(i).isPresent(), "" + i);
        var none = Optional.<String>empty();
        for (var crop : GreenhouseCrop.ALL) {
            assertEquals(Optional.of(crop), GreenhouseCrop.stand(Optional.of(crop.stand()), none, ""), crop.name());
            if (!crop.block()) assertEquals(Optional.of(crop), GreenhouseCrop.stand(none, none, crop.look()));
        }
        assertEquals("Lonelily", GreenhouseCrop.stand(Optional.of("Lonelilly"), none, "").orElseThrow().name());
        assertEquals("Snoozling", GreenhouseCrop.stand(Optional.of("snoozlingFlower"), none, "").orElseThrow().name());
        assertEquals(none, GreenhouseCrop.stand(Optional.of("PlantboyRoots"), none, "").map(GreenhouseCrop::name));
        assertEquals("Cropie", GreenhouseCrop.stand(none, Optional.of("CROPIE"), "").orElseThrow().name());
        assertEquals("Carrot", GreenhouseCrop.block("minecraft:carrots").orElseThrow().name());
        assertEquals(Optional.empty(), GreenhouseCrop.block("minecraft:air"));
    }
}
