package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.text.GameLanguage;
import java.util.List;

/** SkyBlock's short, fixed phrases in the language Minecraft is set to (docs/languages.md). Display only, nothing leaves the PC. */
@RegisterFeature(id = "everyday.game_language", enabledByDefault = false)
public final class GameWords implements Feature, ModCommands.Command {
    private static final String HELP = "Try /sbu language add Click to view! = your words";
    private GameLanguage language;

    @Override
    public void activate(FeatureContext context) {
        language = context.service(GameLanguage.class);
        context.own(language.activate());
        context.own(context.service(ModCommands.class).add(context.featureId(), "language", this));
    }

    @Override
    public List<String> suggest(String typed) {
        return List.of("add ", "remove ", "reload");
    }

    @Override
    public String run(String input) {
        int split = input.indexOf(' ');
        String action = split < 0 ? input : input.substring(0, split);
        String rest = split < 0 ? "" : input.substring(split + 1).strip();
        switch (action) {
            case "" -> { return status(); }
            case "reload" -> {
                language.reload();
                return status();
            }
            case "add" -> {
                int equals = rest.indexOf(" = ");
                if (equals < 1) throw new IllegalArgumentException(HELP);
                language.add(rest.substring(0, equals), rest.substring(equals + 3));
                return "Added. It counts for whole lines only.";
            }
            case "remove" -> {
                if (rest.isEmpty() || !language.remove(rest)) {
                    throw new IllegalArgumentException("Not in your file. Type the English text exactly");
                }
                return "Removed";
            }
            default -> throw new IllegalArgumentException(HELP);
        }
    }

    private String status() {
        var now = language.status();
        String known = now.bundled() > 0 ? now.bundled() + " texts in " + now.code()
                : now.code().equals("en") ? "Minecraft is set to English. German, Spanish and French are built in"
                : "Nothing built in for " + now.code() + ". Your own file works";
        return known + "\nYour own: " + now.own() + " · " + now.file();
    }
}
