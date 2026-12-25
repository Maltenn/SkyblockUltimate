package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatPatterns;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.jar.JarFile;
import org.junit.jupiter.api.Test;

/** A game line that another player types or pastes into chat is that player's text, never news of your own. */
class TypedLinesTest {
    private static final List<String> TYPED = List.of("Name: %s", "[264] [MVP+] Name: %s", "Party > [MVP+] Name: %s",
            "Guild > [VIP] Name [Em]: %s", "Co-op > Name: %s", "From [MVP+] Name: %s", "[MVP+] Name: look %s lol");

    /** Read what players write, on purpose. */
    private static final Set<String> MESSAGES = Set.of(
            "chat.mining.coords_share", "chat.profile_icons.channel", "chat.profile_icons.public",
            "chat.profile_icons.private", "chat.world.public_message", "chat.world.private_message",
            "chat.world.channel_message", "chat.format.public", "chat.format.private", "chat.format.prefix",
            "chat.format.channel", "chat.filter.ads", "chat.bridge.guild_line", "chat.current_channel.dm",
            "chat.everyday.player_line", "chat.channel.public", "chat.channel.party", "chat.channel.guild",
            "chat.channel.coop", "chat.channel.private_from", "chat.fold.ads", "chat.keep.warning",
            // Another SBO player's loot share, sent as a party message.
            "chat.diana.loot_report");
    /** Never asked about a whole chat line of a player. */
    private static final Set<String> PARTS = Set.of(
            // The text after [NPC] Elle:.
            "chat.combat.kuudra_collected", "chat.combat.kuudra_end", "chat.combat.kuudra_lair",
            "chat.combat.kuudra_ready", "chat.combat.kuudra_lava",
            // After [NPC] of the puzzle room, or after PUZZLE FAIL!.
            "chat.dungeon.weirdos.clue", "chat.dungeon.tic_loss", "chat.dungeon.blaze_loss",
            // After SKYBLOCK GIFT!.
            "chat.gift.reward_book", "chat.gift.reward_stack",
            // After a player's coordinates, and inside a bridge message.
            "chat.diana.share_note", "chat.combat.vanquisher_share_note", "chat.bridge.body",
            // Action bar, and menu items.
            "chat.rift.gecko_modifier", "effects.partial",
            // PromptLine and ChatCompact refuse a player's line themselves.
            "chat.prompt.yes_no", "chat.prompt.invite", "chat.everyday.bestiary_milestone");

    @Test
    void whatAPlayerTypesIsNotTheGame() throws Exception {
        List<String> wrong = new ArrayList<>();
        for (TextPattern pattern : declared()) {
            String key = pattern.key().value();
            if (!key.startsWith("chat.") && !key.startsWith("effects.")
                    || MESSAGES.contains(key) || PARTS.contains(key)) {
                continue;
            }
            for (String example : pattern.examples()) {
                for (String form : TYPED) {
                    String line = form.replace("%s", example);
                    if (pattern.compiled().matcher(line).matches()) wrong.add(key + " | " + line);
                }
            }
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    private static List<TextPattern> declared() throws Exception {
        Set<Path> places = new LinkedHashSet<>();
        places.add(place(TextPattern.class));
        places.add(place(ChatPatterns.class));
        places.add(place(Kernel.class));
        for (var provider : ServiceLoader.load(ModuleProvider.class)) places.add(place(provider.getClass()));
        for (Path place : places) {
            for (String name : names(place)) {
                if (!name.endsWith(".class")) continue;
                try (var in = TextPattern.class.getResourceAsStream("/" + name)) {
                    // Only classes that make patterns are started.
                    if (!new String(in.readAllBytes(), StandardCharsets.ISO_8859_1).contains("api/text/TextPattern")) continue;
                }
                Class.forName(name.substring(0, name.length() - 6).replace('/', '.'));
            }
        }
        var field = TextPattern.class.getDeclaredField("DECLARED");
        field.setAccessible(true);
        List<TextPattern> all = new ArrayList<>();
        for (Object pattern : ((Map<?, ?>) field.get(null)).values()) all.add((TextPattern) pattern);
        assertTrue(all.size() > 1000, "found only " + all.size());
        return all;
    }

    private static Path place(Class<?> type) throws Exception {
        return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
    }

    private static List<String> names(Path place) throws Exception {
        if (Files.isDirectory(place)) {
            try (var files = Files.walk(place)) {
                return files.map(f -> place.relativize(f).toString().replace('\\', '/')).toList();
            }
        }
        try (var jar = new JarFile(place.toFile())) {
            return jar.stream().map(e -> e.getName()).toList();
        }
    }
}
