package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import io.github.maltenn.skyblockultimate.core.custom.Expression;
import io.github.maltenn.skyblockultimate.core.custom.RuleSpec;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import java.util.List;
import java.util.Optional;

/**
 * Widgets and rules to start from. Each value, event and chat text here is one the mod already reads;
 * {@code ExamplesTest} (bench) checks them against the features and their patterns.
 */
public final class Examples {
    /** @param seen whether its text or event was seen on the live server; the page says so when not */
    public record RuleExample(Rule rule, String line, boolean seen) {
    }

    public static final List<CustomWidget> WIDGETS = List.of(
            widget("Purse and bank", null, "Purse: {skyblock.purse:short}", "Bank: {skyblock.bank}"),
            widget("Coins per hour", null, "Coins per hour: {coins.per_hour:short}", "This session: {coins.session:short}"),
            widget("Next events", null, "Dark Auction: {event.dark_auction.seconds:time}", "Jacob's Contest: {event.jacobs_contest.seconds:time}"),
            widget("Where and when", null, "{skyblock.area}", "{clock.date}, {clock.time}"),
            widget("My pet", null, "{pet.name}, level {pet.level}", "Progress: {pet.xp_percent}%"),
            widget("Skill progress", null, "{skill.last}: {skill.xp_per_hour:short} XP per hour", "This session: {skill.session_xp:short}"),
            widget("Booster Cookie", null, "Cookie: {cookie.seconds_left:time}", "Bits: {skyblock.bits:comma}"),
            widget("Garden", "skyblock.island == \"garden\"", "Pests: {garden.pests}", "Visitors: {garden.visitors}"));

    public static final List<RuleExample> RULES = List.of(
            rule("Rare drop", "Big text and a sound", false, "chat \"RARE DROP!\" do title \"{message}\" sound rare"),
            rule("Party message", "A ping when your party writes", false, "chat \"Party > \" do sound ping"),
            rule("Private message", "Small line and a ping", false,
                    "matches \"^From (?!stash: )(?:\\[[^\\]]+\\] )?(?<who>\\w+): \" do bar \"{who} wrote to you\" sound ping"),
            rule("Hide party joins", "Hides \"joined the party\"", false, "chat \" joined the party.\" do hide"),
            rule("Dark Auction soon", "Big text before it starts", false,
                    "trigger event.starting_soon if event == \"dark_auction\" do title \"Dark Auction in {seconds:time}\" sound bell"),
            rule("Contest started", "Card when Jacob's Contest starts", true,
                    "trigger event.started if event == \"jacobs_contest\" do toast \"{name} has started\""),
            rule("Auction sold", "Card with the coins", false, "trigger auction.sold do toast \"{item} for {coins:short}\" sound coins"),
            rule("Garden visitor", "Small line, once a minute at most", false,
                    "trigger garden.visitor_arrived do bar \"{name} is at your Garden\" cooldown 60"));

    private Examples() {
    }

    private static CustomWidget widget(String name, String showIf, String... lines) {
        return new CustomWidget(WidgetDraft.id(name, List.of()), List.of(lines).stream().map(Template::parse).toList(),
                Optional.ofNullable(showIf).map(Expression::parse), Optional.of(name));
    }

    private static RuleExample rule(String name, String line, boolean seen, String spec) {
        return new RuleExample(RuleSpec.parse(name, spec), line, seen);
    }

    static String sound(Alerts.Sound cue) {
        String name = cue.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
