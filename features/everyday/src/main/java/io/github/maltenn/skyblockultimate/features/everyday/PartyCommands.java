package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * {@code /pk}, {@code /pp}, {@code /pt}, {@code /pw}, {@code /pko}, {@code /pd} and {@code /rpt}. Each is one
 * typed command that leaves as one full command. CommandAliasRegistry lets only these through.
 */
@RegisterFeature(id = "everyday.party_commands")
public final class PartyCommands implements Feature, CommandAliases.Provider {
    static final ValueKey<String> PREVIOUS = ValueKey.of("party.previous_leader", String.class);
    private static final Map<String, String> SHOWN = shown();

    static final class Memory {
        private String previous = "";
    }

    private static final Kept<Memory> KEPT = new Kept<>(Memory::new);
    private Values values;
    private Alerts alerts;
    private Party party;
    private ValuePublisher<String> published;

    private static Map<String, String> shown() {
        var names = new LinkedHashMap<String, String>();
        names.put("pw", "party warp");
        names.put("pk", "party kick <player>");
        names.put("pp", "party promote <player>");
        names.put("pt", "party transfer <player>");
        names.put("rpt", "party transfer <previous leader>");
        names.put("pko", "party kickoffline");
        names.put("pd", "party disband");
        return Map.copyOf(names);
    }

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        party = context.service(Party.class);
        published = context.own(values.publish(PREVIOUS));
        KEPT.open(context);
        previous(previous());
        ChatPatterns chat = context.service(ChatPatterns.class);
        // "because X left" hands over too, but then there is nobody to give the party back to.
        context.own(chat.on(context.featureId(), PartyPatterns.TRANSFERRED, this::handedOver));
        context.own(chat.on(context.featureId(), PartyPatterns.LEADER_PROMOTED, this::handedOver));
        context.own(chat.on(context.featureId(), PartyPatterns.MEMBER_LEFT, this::gone));
        context.own(chat.on(context.featureId(), PartyPatterns.MEMBER_OFFLINE, this::gone));
        context.own(chat.on(context.featureId(), PartyPatterns.YOU_JOINED, match -> previous("")));
        context.own(chat.on(context.featureId(), ChatChannelPatterns.GONE, match -> previous("")));
        context.own(context.service(CommandAliases.class).add(context.featureId(), this));
    }

    private String previous() {
        return KEPT.of(values).previous;
    }

    private void previous(String player) {
        KEPT.of(values).previous = player;
        if (player.isEmpty()) published.clear();
        else published.set(player);
    }

    private void handedOver(TextMatch match) {
        String by = match.group("by");
        previous(by == null ? "" : by);
    }

    private void gone(TextMatch match) {
        if (match.group("player").equalsIgnoreCase(previous())) previous("");
    }

    @Override
    public Optional<String> replace(String name, String rest) {
        String player = rest.strip();
        if (player.isEmpty()) {
            return switch (name) {
                case "pw" -> Optional.of("party warp");
                case "pko" -> Optional.of("party kickoffline");
                case "pd" -> Optional.of("party disband");
                case "rpt" -> back();
                // /pt alone stays Hypixel's playtime.
                default -> Optional.empty();
            };
        }
        if (!player.matches("\\w{1,16}")) return Optional.empty();
        return switch (name) {
            case "pk" -> Optional.of("party kick " + player);
            case "pp" -> Optional.of("party promote " + player);
            case "pt" -> Optional.of("party transfer " + player);
            default -> Optional.empty();
        };
    }

    private Optional<String> back() {
        String leader = previous();
        if (leader.isEmpty() || party.localName().filter(leader::equalsIgnoreCase).isPresent()) {
            alerts.urgent("Nobody gave you this party", 3);
            return Optional.empty();
        }
        return Optional.of("party transfer " + leader);
    }

    @Override
    public Map<String, String> names() {
        return SHOWN;
    }
}
