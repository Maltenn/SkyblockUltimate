package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class CarryBookTest {
    private final CarryBook book = new CarryBook();

    private String run(String input) {
        return CarryCommand.run(book, input, c -> c.name);
    }

    private String refused(String input) {
        String before = book.encode();
        String message = assertThrows(IllegalArgumentException.class, () -> run(input), input).getMessage();
        assertEquals(before, book.encode(), input);
        return message;
    }

    private static String type(String name, String line) {
        return CarryType.of(new Mob(1, name, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), true,
                Optional.of("Alex"), false, List.of(line), new Vec3(0, 0, 0), Optional.empty())).map(CarryType::id).orElse("");
    }

    @Test
    void patternsMatchTheirExamples() {
        for (var pattern : List.of(CarryPatterns.TRADED, CarryPatterns.GAINED, CarryPatterns.GIVEN, CarryPatterns.TIER)) {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
            }
        }
        assertFalse(CarryPatterns.GAINED.compiled().matcher(" + 32x Clay").matches());
        assertFalse(CarryPatterns.GAINED.compiled().matcher(" - 500k coins").matches());
    }

    @Test
    void typesAreTypedInManyWays() {
        assertEquals("Voidgloom IV", CarryType.parse("EMAN4").name());
        assertEquals("eman4", CarryType.parse("voidgloom4").id());
        assertEquals("Revenant V", CarryType.parse("zombie5").name());
        assertEquals("Bloodfiend III", CarryType.parse("vamp3").name());
        assertEquals("M7", CarryType.parse("m7").name());
        assertEquals("k5", CarryType.parse("kuudra5").id());
        assertEquals("Kuudra T5", CarryType.parse("k5").name());
        for (String wrong : List.of("eman5", "blaze0", "f0", "f8", "k6", "e0", "eman", "4", "", "cat3")) {
            assertThrows(IllegalArgumentException.class, () -> CarryType.parse(wrong), wrong);
        }
    }

    @Test
    void aBossWithoutATierIsNeverGuessed() {
        assertEquals("eman4", type("Voidgloom Seraph", "[Lv655] ☠ Voidgloom Seraph IV 94 Hits"));
        assertEquals("tara4", type("Tarantula Broodfather", "☠ Tarantula Broodfather IV 2M❤"));
        assertEquals("", type("Voidgloom Seraph", "☠ Voidgloom Seraph 12M❤"));
        assertEquals("rev5", type("Atoned Horror", "☠ Atoned Horror 10M❤"));
        assertEquals("tara5", type("Conjoined Brood", "☠ Conjoined Brood 10M❤"));
        assertEquals("sven5", type("Packmaster Soul", "☠ Packmaster Soul 10M❤"));
        // Only the first stage: its death ends nothing.
        assertEquals("", type("Tarantula Broodfather", "☠ Tarantula Broodfather V 10M❤"));
    }

    @Test
    void ordersPricesAndPayments() {
        assertEquals("No carries yet. Add one: /sbu carry add Steve eman4 5", run("list"));
        assertEquals("Steve: Voidgloom IV 0/5 · 6M to pay", run("add Steve eman4 5 1.2m"));
        assertEquals("Steve: Voidgloom IV 0/8 · 9.6M to pay", run("add steve void4 3"));
        assertEquals("Steve: Voidgloom IV 0/8 · paid 1.5M · 8.1M to pay", run("paid STEVE 1,500,000"));
        // One order without a price: what is left to pay is not known.
        assertEquals("Steve: Voidgloom IV 0/8 · F7 0/2 · paid 1.5M", run("add Steve f7 2"));
        assertEquals("Steve: Voidgloom IV 0/8 · F7 0/2 · paid 1.5M · 10.1M to pay", run("price Steve f7 1m"));
        run("done Steve eman4 -3");
        assertEquals(0, book.find("Steve").order(CarryType.parse("eman4")).done);
        run("done Steve eman4 99");
        assertEquals(8, book.find("Steve").order(CarryType.parse("eman4")).done);
        assertNull(book.count("Steve", CarryType.parse("eman4")));
        run("done Steve f7 2");
        assertEquals("Nobody is finished and paid", run("clear done"));
        run("paid Steve 20m");
        assertEquals("Removed 1 customer", run("clear done"));
        assertEquals("v1", book.encode());
    }

    @Test
    void removingOneOrderOrAll() {
        run("add Steve eman4 5");
        run("add Steve k5 1");
        assertEquals("Removed Steve · Kuudra T5", run("remove Steve k5"));
        assertEquals("Removed Steve · Voidgloom IV", run("remove Steve eman4"));
        assertNull(book.find("Steve"));
        run("add Steve k5 1");
        assertEquals("Removed Steve", run("remove #1"));
    }

    @Test
    void mistakesChangeNothingAndRepeatNoName() {
        run("add Steve eman4 5");
        for (String input : List.of("add Bad-Name eman4 5", "add Alex eman4", "add Alex eman9 5", "add Alex eman4 0", "add Alex eman4 x",
                "add Alex eman4 1000", "add Steve eman4 995", "add Alex eman4 5 -1m", "add Alex eman4 5 cheap", "done Alex eman4",
                "done Steve f7", "paid Alex 1m", "price Steve f7 1m", "remove Alex", "clear all", "dance")) {
            String message = refused(input);
            assertFalse(message.contains("Alex") || message.contains("Bad-Name"), message);
        }
    }

    @Test
    void theBookHasAnEnd() {
        for (int i = 0; i < CarryBook.CUSTOMERS; i++) run("add P" + i + " f7 1");
        assertTrue(refused("add Late f7 1").contains("20 customers"));
        for (int i = 1; i < CarryBook.ORDERS; i++) run("add P0 f" + i + " 1");
        assertTrue(refused("add P0 m1 1").contains("6 orders"));
    }

    @Test
    void savedAndReadBackDamageAside() {
        run("add Steve eman4 5 1.2m");
        run("add Alex k5 2");
        run("done Alex k5");
        run("paid Steve 3m");
        assertEquals(book.encode(), CarryBook.decode(book.encode()).encode());
        for (String nothing : List.of("", "v2", "c|Steve|0", "v1\nc|Steve|0", "v1\no|eman4|5|0|-1")) {
            assertTrue(CarryBook.decode(nothing).customers().isEmpty(), nothing);
        }
        var saved = CarryBook.decode("v1\nc|Bad Name|0\no|eman4|5|0|-1\nc|Steve|x\no|eman4|5|0|-1\nc|Alex|5\no|eman9|5|0|-1\no|f7|2|3|-1"
                + "\no|f7|2|1|-1\no|f7|9|1|-1\n???");
        assertEquals("v1\nc|Alex|5\no|f7|2|1|-1", saved.encode());
    }

    @Test
    void suggestsNamesOnlyWhenTheyMayShow() {
        run("add Steve eman4 5");
        assertEquals(List.of("done Steve", "done Steve eman4"), CarryCommand.suggest(book, "done s", false));
        assertEquals(List.of("done #1", "done #1 eman4"), CarryCommand.suggest(book, "done #", true));
        assertTrue(CarryCommand.suggest(book, "", true).stream().noneMatch(s -> s.contains("Steve")));
    }
}
