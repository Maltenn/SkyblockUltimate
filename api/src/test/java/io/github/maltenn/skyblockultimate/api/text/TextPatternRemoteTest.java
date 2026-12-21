package io.github.maltenn.skyblockultimate.api.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TextPatternRemoteTest {
    @AfterEach
    void undo() {
        TextPattern.applyRemote(Map.of(), key -> false);
    }

    private static boolean matches(TextPattern pattern, String text) {
        return pattern.compiled().matcher(text).matches();
    }

    @Test
    void withoutRemoteDataTheDeclaredExpressionIsUsed() {
        TextPattern pattern = TextPattern.of("test.remote.plain", "Purse: (?<coins>\\d+)", "Purse: 5");
        assertSame(pattern.compiled(), pattern.compiled());
        assertEquals("Purse: (?<coins>\\d+)", pattern.compiled().pattern());
    }

    @Test
    void anOverrideReachesCallersOfCompiled() {
        TextPattern pattern = TextPattern.of("test.remote.fixed", "Purse: (?<coins>\\d+)", "Purse: 5");
        Map<Id, String> rejected = TextPattern.applyRemote(Map.of(pattern.key(),
                new PatternOverride("(?:Purse|Wallet): (?<coins>\\d+)", List.of("Wallet: 7"))), key -> false);
        assertTrue(rejected.isEmpty());
        var match = pattern.compiled().matcher("Wallet: 7");
        assertTrue(match.matches());
        assertEquals("7", match.group("coins"));

        TextPattern.applyRemote(Map.of(), key -> false);
        assertFalse(matches(pattern, "Wallet: 7"));
        assertTrue(matches(pattern, "Purse: 5"));
    }

    @Test
    void aRejectedOverrideLeavesTheBuiltInInForce() {
        TextPattern pattern = TextPattern.of("test.remote.rejected", "Purse: (?<coins>\\d+)", "Purse: 5");
        Map<Id, String> rejected = TextPattern.applyRemote(Map.of(pattern.key(),
                PatternOverride.of("Wallet: (?<amount>\\d+)")), key -> false);
        assertTrue(rejected.containsKey(pattern.key()));
        assertTrue(matches(pattern, "Purse: 5"));
    }

    @Test
    void theKillSwitchMakesAPatternMatchNothing() {
        TextPattern pattern = TextPattern.of("test.remote.killed", "Purse: \\d+", "Purse: 5");
        TextPattern.applyRemote(Map.of(), pattern.key()::equals);
        assertFalse(matches(pattern, "Purse: 5"));
        TextPattern.applyRemote(Map.of(), key -> false);
        assertTrue(matches(pattern, "Purse: 5"));
    }

    @Test
    void patternsDeclaredLaterPickUpTheirCorrection() {
        Id key = Id.of("test.remote.later");
        TextPattern.applyRemote(Map.of(key, PatternOverride.of("Bits: (?<n>\\d+)!?")), Id.of("test.remote.later_off")::equals);
        TextPattern later = TextPattern.of("test.remote.later", "Bits: (?<n>\\d+)", "Bits: 3");
        TextPattern off = TextPattern.of("test.remote.later_off", "Gone", "Gone");
        assertTrue(matches(later, "Bits: 3!"));
        assertFalse(matches(off, "Gone"));
    }

    @Test
    void theCatalogueCopyOfAnOverrideStaysConsistent() {
        TextPattern declared = TextPattern.of("test.remote.copy", "Purse: (?<coins>\\d+)", "Purse: 5");
        PatternOverride override = new PatternOverride("Wallet: (?<coins>\\d+)", List.of("Wallet: 7"));
        TextPattern.applyRemote(Map.of(declared.key(), override), key -> false);
        TextPattern copy = declared.withOverride(override);
        assertTrue(matches(copy, "Wallet: 7"));
        assertFalse(matches(copy, "Purse: 5"));
    }

    @Test
    void anUnrelatedPatternReusingTheKeyKeepsItsOwnExpression() {
        TextPattern declared = TextPattern.of("test.remote.shared", "Purse: (?<coins>\\d+)", "Purse: 5");
        TextPattern other = TextPattern.of("test.remote.shared", "Bank: (?<bank>\\d+)", "Bank: 9");
        TextPattern.applyRemote(Map.of(declared.key(),
                new PatternOverride("Wallet: (?<coins>\\d+)", List.of("Wallet: 7"))), key -> false);
        assertTrue(matches(declared, "Wallet: 7"));
        assertTrue(matches(other, "Bank: 9"));
    }

    @Test
    void theDeclaredGroupsStillGuardOverrides() {
        TextPattern pattern = TextPattern.of("test.remote.groups", "Purse: (?<coins>\\d+)", "Purse: 5");
        // withOverride must compare against the declared groups, not against a live replacement.
        TextPattern.applyRemote(Map.of(pattern.key(),
                new PatternOverride("Wallet: (?<coins>\\d+)", List.of("Wallet: 7"))), key -> false);
        assertTrue(TextPattern.applyRemote(Map.of(pattern.key(),
                new PatternOverride("Wallet: (?<amount>\\d+)", List.of("Wallet: 7"))), key -> false)
                .containsKey(pattern.key()));
        assertTrue(matches(pattern, "Purse: 5"));
    }
}
