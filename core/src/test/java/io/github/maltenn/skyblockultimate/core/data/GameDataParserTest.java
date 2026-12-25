package io.github.maltenn.skyblockultimate.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GameDataParserTest {
    private static final ModVersion V010 = ModVersion.parse("0.1.0-SNAPSHOT");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    private static JsonElement json(String text) {
        return JsonParser.parseString(text.replace('\'', '"'));
    }

    private static Map<String, JsonElement> base() {
        Map<String, JsonElement> files = new HashMap<>();
        files.put("datasets/islands/v1/islands.json", json(
                "{'schema':1,'islands':[{'id':'hub','name':'Hub','modes':['hub'],'confirmed':false}]}"));
        files.put("datasets/patterns/v1/overrides.json", json("{'schema':1,'overrides':[]}"));
        files.put("datasets/killswitch/v1/killswitch.json", json("{'schema':1,'entries':[]}"));
        files.put("datasets/notices/v1/notices.json", json("{'schema':1,'notices':[]}"));
        return files;
    }

    private static GameData parse(Map<String, JsonElement> files, GameData previous) {
        return GameDataParser.parse(files, 5, GameData.Origin.DOWNLOAD, previous);
    }

    @Test
    void theBundledDataFromTheDataRepositoryParsesCleanly() throws IOException {
        GameData data = BundledData.load();
        assertEquals(GameData.Origin.BUNDLED, data.origin());
        assertEquals(Map.of(), data.problems());
        assertEquals("hub", data.islandByMode("hub").orElseThrow().id().value());
        assertEquals("garden", data.islandByMode("garden").orElseThrow().id().value());
        assertTrue(data.islands().size() > 20);
        for (var island : data.islands()) {
            for (String mode : island.modes()) {
                assertEquals(island.id().value(), io.github.maltenn.skyblockultimate.api.skyblock.Islands.id(mode));
            }
        }
    }

    private static GameData ways(String entries, GameData previous) {
        var files = base();
        files.put("datasets/ways/v1/hub.json", json("{'schema':1,'ways':[" + entries + "]}"));
        return parse(files, previous);
    }

    @Test
    void wayCorrectionsAreOptionalAndForSomeVersions() {
        assertEquals(List.of(), parse(base(), GameData.EMPTY).ways());
        var data = ways("{'id':'hub.bridge','island':'hub','close':[{'from':[1,60,-4],'to':[3,64,-4]}],"
                + "'add':[{'points':[[1,70,2],[9,70,2]]},{'kind':'leap','points':[[1,70,2],[900,70,2]]}]},"
                + "{'id':'hub.old','island':'hub','modVersions':{'until':'0.0.9'},'close':[{'from':[0,0,0],'to':[1,1,1]}]}", GameData.EMPTY);
        assertEquals(Map.of(), data.problems());
        assertEquals(2, data.ways().size());
        assertEquals(new WayFix.Box(1, 60, -4, 3, 64, -4), data.ways().getFirst().closed().getFirst());
        assertEquals(WayFix.Kind.LEAP, data.ways().getFirst().added().get(1).kind());
        assertEquals(List.of(data.ways().getFirst()), data.directivesFor(V010, TODAY).ways());

        for (String bad : List.of("{'id':'a','island':'hub'}",
                "{'id':'a','island':'../hub','close':[{'from':[0,0,0],'to':[1,1,1]}]}",
                "{'id':'a','island':'hub','close':[{'from':[5,0,0],'to':[1,1,1]}]}",
                "{'id':'a','island':'hub','close':[{'from':[0,0],'to':[1,1,1]}]}",
                "{'id':'a','island':'hub','close':[{'from':[0,0.5,0],'to':[1,1,1]}]}",
                "{'id':'a','island':'hub','close':[{'from':[0,0,0],'to':[1,1,99999999]}]}",
                "{'id':'a','island':'hub','add':[{'points':[[1,70,2]]}]}",
                "{'id':'a','island':'hub','add':[{'points':[[1,70,2],[90,70,2]]}]}",
                "{'id':'a','island':'hub','add':[{'kind':'fly','points':[[1,70,2],[9,70,2]]}]}")) {
            var refused = ways(bad, data);
            assertTrue(refused.problems().containsKey("ways"), bad);
            assertEquals(data.ways(), refused.ways());
        }
    }

    @Test
    void menuLayoutsAreOptionalAndReadWhenPresent() {
        GameData without = parse(base(), GameData.EMPTY);
        assertEquals(List.of(), without.menus());
        assertEquals(Map.of(), without.problems());

        Map<String, JsonElement> files = base();
        files.put("datasets/menus/v1/menus.json", json("{'schema':1,'menus':[{'type':'skyblock_menu',"
                + "'layout':'buttons','filler':[0,1,2,53]},{'type':'ender_chest','layout':'storage'}]}"));
        GameData data = parse(files, GameData.EMPTY);
        assertEquals(Map.of(), data.problems());
        assertEquals(2, data.menus().size());
        assertEquals(io.github.maltenn.skyblockultimate.core.item.MenuLayout.Kind.BUTTONS, data.menus().get(0).kind());
        assertEquals(java.util.Set.of(0, 1, 2, 53), data.menus().get(0).filler());
        assertTrue(data.menus().get(1).filler().isEmpty());

        files.put("datasets/menus/v1/menus.json", json("{'schema':1,'menus':[{'type':'skyblock_menu',"
                + "'layout':'buttons','filler':[54]}]}"));
        GameData bad = parse(files, data);
        assertTrue(bad.problems().containsKey("menus"));
        assertEquals(data.menus(), bad.menus());
    }

    @Test
    void aBadDataSetKeepsThePreviousCopyAndTheOthersStillLoad() {
        GameData previous = parse(base(), GameData.EMPTY);
        Map<String, JsonElement> files = base();
        files.put("datasets/islands/v1/islands.json", json("{'schema':1,'islands':[{'id':'Bad Id','name':'x'}]}"));
        files.put("datasets/killswitch/v1/killswitch.json", json("{'schema':1,'entries':[{'id':'k1','kind':'feature',"
                + "'target':'garden.*','reason':'Broken by a Hypixel update','issued':'2026-12-14'}]}"));
        GameData data = parse(files, previous);
        assertEquals(previous.islands(), data.islands());
        assertTrue(data.problems().containsKey("islands"));
        assertEquals(1, data.killSwitch().size());
    }

    @Test
    void aSchemaVersionThisModDoesNotReadKeepsThePreviousCopy() {
        GameData previous = parse(base(), GameData.EMPTY);
        Map<String, JsonElement> files = base();
        files.remove("datasets/islands/v1/islands.json");
        files.put("datasets/islands/v2/islands.json", json("{'schema':2,'whatever':[]}"));
        GameData data = parse(files, previous);
        assertEquals(previous.islands(), data.islands());
        assertTrue(data.problems().get("islands").contains("no version this mod reads"));
    }

    @Test
    void theNewestReadableVersionWinsWhenSeveralAreKeptInParallel() {
        Map<String, JsonElement> files = base();
        files.put("datasets/islands/v9/islands.json", json("{'schema':9,'future':true}"));
        GameData data = parse(files, GameData.EMPTY);
        assertEquals(1, data.islands().size());
        assertEquals(Map.of(), data.problems());
    }

    @Test
    void colourCodesInPlayerTextAreRefused() {
        Map<String, JsonElement> files = base();
        files.put("datasets/notices/v1/notices.json", json("{'schema':1,'notices':[{'id':'n','severity':'info',"
                + "'title':'Hi','text':'§cClick here'}]}"));
        GameData data = parse(files, GameData.EMPTY);
        assertTrue(data.notices().isEmpty());
        assertTrue(data.problems().containsKey("notices"));
    }

    @Test
    void overrideGroupsMustMatchTheExpression() {
        Map<String, JsonElement> files = base();
        files.put("datasets/patterns/v1/overrides.json", json("{'schema':1,'overrides':[{'key':'a.b',"
                + "'regex':'Got (?<n>\\\\d+)','groups':['amount'],'examples':['Got 5'],'reason':'test'}]}"));
        GameData data = parse(files, GameData.EMPTY);
        assertTrue(data.patternOverrides().isEmpty());
        assertTrue(data.problems().get("patterns").contains("groups"));
    }

    @Test
    void directivesFollowVersionRangesPrefixesAndExpiry() {
        Map<String, JsonElement> files = base();
        files.put("datasets/killswitch/v1/killswitch.json", json("{'schema':1,'entries':["
                + "{'id':'k1','kind':'feature','target':'garden.*','reason':'Rule change','issued':'2026-12-14'},"
                + "{'id':'k2','kind':'feature','target':'mining.tracker','reason':'Old bug',"
                + "'modVersions':{'until':'0.1.0'},'issued':'2026-12-14'},"
                + "{'id':'k3','kind':'pattern','target':'chat.visitor','reason':'Wrong match','issued':'2026-12-14'}]}"));
        files.put("datasets/patterns/v1/overrides.json", json("{'schema':1,'overrides':["
                + "{'key':'chat.coins','regex':'Coins: (?<n>\\\\d+)','groups':['n'],'examples':['Coins: 5'],"
                + "'modVersions':{'since':'0.2.0'},'reason':'new wording'}]}"));
        files.put("datasets/notices/v1/notices.json", json("{'schema':1,'notices':["
                + "{'id':'old','severity':'info','title':'Old','text':'Gone','expires':'2026-12-13'},"
                + "{'id':'now','severity':'warning','title':'Update','text':'Please update','expires':'2026-12-14'}]}"));
        RemoteDirectives d = parse(files, GameData.EMPTY).directivesFor(V010, TODAY);

        assertTrue(d.isFeatureKilled(Id.of("garden.visitor_timer")));
        assertFalse(d.isFeatureKilled(Id.of("gardening.other")));
        assertFalse(d.isFeatureKilled(Id.of("mining.tracker")));
        assertTrue(d.isPatternKilled(Id.of("chat.visitor")));
        assertEquals(Map.of(), d.patternOverrides());
        assertEquals(List.of("now"), d.notices().stream().map(n -> n.id().value()).toList());
        assertEquals(1, parse(files, GameData.EMPTY).directivesFor(ModVersion.parse("0.2.0"), TODAY)
                .patternOverrides().size());
    }

    /** One entry that breaks a rule of its data set: the set stays as it was, and nobody throws. */
    private static void refused(String dataset, String field, String... entries) {
        GameData previous = parse(base(), GameData.EMPTY);
        for (String entry : entries) {
            Map<String, JsonElement> files = base();
            files.keySet().removeIf(name -> name.startsWith("datasets/" + dataset + "/"));
            files.put("datasets/" + dataset + "/v1/a.json", json("{'schema':1,'" + field + "':[" + entry + "]}"));
            GameData data = parse(files, previous);
            assertEquals(java.util.Set.of(dataset), data.problems().keySet(), entry);
            assertEquals(previous.islands(), data.islands(), entry);
            assertEquals(List.of(), data.patternOverrides(), entry);
            assertEquals(List.of(), data.killSwitch(), entry);
            assertEquals(List.of(), data.notices(), entry);
            assertEquals(List.of(), data.releases(), entry);
            assertEquals(List.of(), data.menus(), entry);
        }
    }

    @Test
    void entriesThatBreakARuleAreRefused() {
        refused("islands", "islands", "5", "null",
                "{'id':'a','name':'A','modes':[],'confirmed':true}",
                "{'id':'a','name':'A','confirmed':true}",
                "{'id':'a','name':'A','modes':['Bad Mode'],'confirmed':true}",
                "{'id':'a','name':'A','modes':['" + "m".repeat(65) + "'],'confirmed':true}",
                "{'id':'a','name':'A','modes':['m']}",
                "{'id':'a','name':'A','modes':['m'],'confirmed':true},{'id':'b','name':'B','modes':['m'],'confirmed':true}",
                "{'id':'a','name':'A','modes':['m'],'confirmed':true},{'id':'a','name':'B','modes':['n'],'confirmed':true}");
        String override = "{'key':'a.b','groups':[],'reason':'r','regex':";
        refused("patterns", "overrides", override + "'','examples':['x']}", override + "'(','examples':['(']}",
                override + "'" + "x".repeat(1001) + "','examples':['x']}", override + "'x','examples':[]}",
                override + "'x'}", override + "5,'examples':['5']}");
        String kill = ",'reason':'r','issued':'2026-12-14'}";
        refused("killswitch", "entries", "{'id':'k','kind':'feature','target':'Bad Target'" + kill,
                "{'id':'k','kind':'feature','target':'" + "a".repeat(129) + "'" + kill,
                "{'id':'k','kind':'something','target':'a'" + kill,
                "{'id':'k','kind':'feature','target':'a','reason':'r','issued':'14.12.2026'}",
                "{'id':'k','kind':'feature','target':'a','modVersions':{'until':'soon'}" + kill);
        refused("notices", "notices", "{'id':'n','severity':'info','title':'" + "t".repeat(81) + "','text':'x'}",
                "{'id':'n','severity':'loud','title':'t','text':'x'}", "{'id':'n','severity':'info','title':'','text':'x'}",
                "{'id':'n','severity':'info','title':'t','text':'x','expires':5}");
        refused("menus", "menus", "{'type':'Bad Type','layout':'buttons'}", "{'type':'a','layout':'round'}",
                "{'type':'a','layout':'buttons','filler':[" + "0,".repeat(54) + "0]}",
                "{'type':'a','layout':'buttons','filler':[-1]}", "{'type':'a','layout':'buttons','filler':5}");
        String release = "{'version':'1.0.0','channel':'alpha','date':'2026-12-14','minecraft':";
        refused("releases", "releases", release + "[]}", release + "[" + "'26.4',".repeat(20) + "'26.4']}",
                release + "[26.4]}", release + "['latest']}", "{'version':'1.0.0','channel':'alpha','date':'2026-12-14'}",
                release + "['26.4'],'summary':'See example.com'}", release + "['26.4'],'summary':'" + "s".repeat(121) + "'}",
                release + "['26.4'],'important':'yes'}", release + "['26.4']}," + release + "['26.4']}");
    }

    @Test
    void aFileThatIsNoDataSetCostsNothingAndADamagedOneOnlyItsOwn() {
        GameData previous = parse(base(), GameData.EMPTY);
        for (String bad : List.of("[]", "5", "null", "{}", "{'schema':2,'entries':[]}", "{'schema':1}",
                "{'schema':'x','entries':[]}", "{'schema':1,'entries':{}}")) {
            Map<String, JsonElement> files = base();
            files.put("datasets/README.md", json("5"));
            files.put("datasets/killswitch/v1/killswitch.json", json(bad));
            GameData data = parse(files, previous);
            assertEquals(java.util.Set.of("killswitch"), data.problems().keySet(), bad);
            assertEquals(1, data.islands().size());
        }
    }
}
