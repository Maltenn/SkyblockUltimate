package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.GuidePatterns;
import io.github.maltenn.skyblockultimate.features.world.GuideCatalog.Goal;
import io.github.maltenn.skyblockultimate.features.world.GuideCatalog.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The guides that come with the mod, and what happens to guides that do not read. */
class GuideCatalogTest {
    private static final String STEP = "{\"id\":\"a\",\"title\":\"A\",\"text\":[\"Do it\"],\"source\":\"x.md\"}";

    private static String guide(String id, String steps) {
        return "{\"id\":\"" + id + "\",\"title\":\"T\",\"summary\":\"S\",\"icon\":\"minecraft:book\",\"words\":\"w\",\"steps\":[" + steps + "]}";
    }

    private static String file(String... guides) { return "{\"format\":1,\"guides\":[" + String.join(",", guides) + "]}"; }

    /** Marc's five, docs/decisions.md 2026-12-19, and the five of issue #1490. */
    @Test
    void theTenThatWereAskedForAreThere() throws Exception {
        assertEquals(List.of("first_days", "skills_collections", "garden", "first_dungeon", "fairy_souls",
                        "first_slayer", "crimson_isle", "first_kuudra", "rift_timecharms", "first_diana"),
                GuideCatalog.bundled().stream().map(GuideCatalog.Guide::id).toList());
        try (var stream = GuideCatalog.class.getResourceAsStream("/data/world/guides.json")) {
            var wrong = new ArrayList<String>();
            GuideCatalog.parse(new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8), wrong);
            assertEquals(List.of(), wrong);
        }
    }

    @Test
    void everyPlaceIsOneTheMapKnows() {
        for (var guide : GuideCatalog.bundled()) for (var step : guide.steps()) {
            if (step.at() == null || step.at().kind() == null) continue;
            assertTrue(AreaPlaces.on(step.at().island()).stream().anyMatch(place -> place.kind() == step.at().kind()
                    && place.name().equals(step.at().name())), guide.id() + "/" + step.id() + ": " + step.at());
        }
    }

    /** rift.md, step 7: Vampire Slayer opens outside the Rift, so its Bloodbadges are out of reach before that. */
    @Test
    void theVampiricStepSaysWhatOpensItsSlayer() {
        var guide = GuideCatalog.bundled().stream().filter(g -> g.id().equals("rift_timecharms")).findFirst().orElseThrow();
        assertTrue(guide.steps().get(guide.index("vampiric")).text().getFirst().contains("Sven Packmaster III"));
    }

    /** A goal nobody can reach would hold a player up. */
    @Test
    void everyGoalIsOneTheGameShows() {
        for (var guide : GuideCatalog.bundled()) for (var step : guide.steps()) {
            var goal = step.done();
            if (goal.type() == Type.SKILL) assertTrue(GuidePatterns.TAB_SKILL.compiled()
                    .matcher(" " + goal.name() + " " + goal.amount() + ": MAX").matches(), step.id());
            if (goal.type() == Type.ISLAND)
                assertEquals(goal.name(), io.github.maltenn.skyblockultimate.api.skyblock.Islands.id(goal.name()), step.id());
            if (goal.type() == Type.PERK) assertEquals(Guides.RITUAL, goal.name(), step.id());
            if (goal.type() == Type.AREA) assertTrue(GuideBook.ZONES.contains(goal.name()), step.id());
        }
    }

    /** They read as by hand, which nobody would notice. */
    @Test
    void everyGoalInTheFileIsKnown() throws Exception {
        try (var stream = GuideCatalog.class.getResourceAsStream("/data/world/guides.json")) {
            var root = com.google.gson.JsonParser.parseString(new String(stream.readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var byId = new HashMap<String, GuideCatalog.Guide>();
            GuideCatalog.bundled().forEach(guide -> byId.put(guide.id(), guide));
            for (var guide : root.getAsJsonArray("guides")) for (var step : guide.getAsJsonObject().getAsJsonArray("steps")) {
                if (!step.getAsJsonObject().has("done")) continue;
                var read = byId.get(guide.getAsJsonObject().get("id").getAsString());
                String id = step.getAsJsonObject().get("id").getAsString();
                assertNotEquals(Goal.BY_HAND, read.steps().get(read.index(id)).done(), id);
            }
        }
    }

    /** Each fact has its source in our own notes: the file and the heading it stands under. */
    @Test
    void everyStepNamesItsSource() throws Exception {
        Map<String, List<String>> headings = new HashMap<>();
        for (var guide : GuideCatalog.bundled()) for (var step : guide.steps()) {
            String[] at = step.source().split("#", 2);
            var known = headings.get(at[0]);
            if (known == null) {
                Path file = Path.of("../../docs/game/guides", at[0]);
                assertTrue(Files.exists(file), step.id() + ": " + file);
                known = Files.readAllLines(file).stream().filter(line -> line.startsWith("#")).map(GuideCatalogTest::anchor).toList();
                headings.put(at[0], known);
            }
            assertTrue(known.contains(at[1]), "Step " + guide.id() + "/" + step.id() + " in guides.json names a heading that is gone: "
                    + step.source() + ". Known: " + known.stream().collect(Collectors.joining(", ")));
        }
    }

    private static String anchor(String heading) {
        return heading.replaceFirst("^#+ ", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 -]", "").strip().replace(' ', '-');
    }

    @Test
    void oneBadGuideDoesNotTakeTheOthersAlong() {
        var wrong = new ArrayList<String>();
        var guides = GuideCatalog.parse(file(guide("good", STEP), guide("empty", ""), guide("Bad Id", STEP), guide("good", STEP),
                guide("twice", STEP + "," + STEP), "7", guide("long", STEP.replace("Do it", "x".repeat(43))),
                guide("place", STEP.replace("\"source\"", "\"at\":{\"island\":\"hub\",\"kind\":\"planet\",\"name\":\"X\"},\"source\"")),
                guide("last", STEP)), wrong);
        assertEquals(List.of("good", "last"), guides.stream().map(GuideCatalog.Guide::id).toList());
        assertEquals(7, wrong.size(), wrong.toString());
    }

    /** Data of a later version: what we cannot check the player ticks off. */
    @Test
    void anUnknownGoalIsTickedOffByHand() {
        var guides = GuideCatalog.parse(file(guide("new", STEP.replace("\"source\"", "\"done\":{\"type\":\"pet_score\",\"amount\":5},\"source\""))),
                new ArrayList<>());
        assertEquals(Goal.BY_HAND, guides.getFirst().steps().getFirst().done());
        guides = GuideCatalog.parse(file(guide("new", STEP.replace("\"source\"", "\"done\":{\"type\":\"event\",\"name\":\"moon_landing\"},\"source\""))),
                new ArrayList<>());
        assertEquals(Goal.BY_HAND, guides.getFirst().steps().getFirst().done());
    }

    @Test
    void aSpotIsAPlaceOfItsOwn() {
        var wrong = new ArrayList<String>();
        String at = "\"at\":{\"island\":\"hub\",\"name\":\"Portal\",\"spot\":[-34,72,23]},\"source\"";
        var guides = GuideCatalog.parse(file(guide("good", STEP.replace("\"source\"", at)),
                guide("flat", STEP.replace("\"source\"", at.replace(",23]", "]")))), wrong);
        assertEquals(1, guides.size());
        assertEquals(1, wrong.size(), wrong.toString());
        var place = guides.getFirst().steps().getFirst().at();
        assertTrue(place.exact());
        assertEquals(72, place.spot().y());
    }

    @Test
    void noFileAtAllIsNoGuides() {
        for (String bad : List.of("", "[]", "{", "{\"format\":2,\"guides\":[]}", "{\"format\":1}")) {
            var wrong = new ArrayList<String>();
            assertEquals(List.of(), GuideCatalog.parse(bad, wrong), bad);
            assertEquals(1, wrong.size(), bad);
        }
    }
}
