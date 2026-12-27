package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Keys;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Kind;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Who invited you and how long it lasts. Accepting takes the player's key, a click in chat or a typed command. */
@RegisterFeature(id = "everyday.party_invite")
public final class PartyInviteCard implements Feature, CommandAliases.Provider {
    private static final String ID = "everyday.party_invite";
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    /** Off by default, as in SkyHanni PartyOnBoop.kt (idea only): a boop is often just a hello. */
    public static final Setting<Boolean> BOOP = Setting.toggle(ID + ".boop", false);

    private static final ValueKey<String> PARTY = ValueKey.of("party.members", String.class);
    static final ValueKey<String> FROM = ValueKey.of("party_invite.from", String.class);
    static final ValueKey<String> NAMES = ValueKey.of("party_invite.names", String.class);
    static final ValueKey<Long> SECONDS_LEFT = ValueKey.of("party_invite.seconds_left", Long.class);

    record Row(String player, long seconds, boolean again) {}
    /** @param boop the one row is somebody to invite, not an invite */
    record View(List<Row> rows, boolean boop) {}
    static final ValueKey<View> VIEW = ValueKey.of(ID + ".view", View.class);

    private static final Kept<PartyInvites> KEPT = new Kept<>(PartyInvites::new);
    private InstantSource clock;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private CommandOffers.Handle key, inviteKey;
    private ValuePublisher<String> from, names;
    private ValuePublisher<Long> left;
    private ValuePublisher<View> view;
    private View last;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        KEPT.open(context);
        from = context.own(values.publish(FROM));
        names = context.own(values.publish(NAMES));
        left = context.own(values.publish(SECONDS_LEFT));
        view = context.own(values.publish(VIEW));
        key = context.own(context.service(CommandOffers.class).open(context.featureId(), Kind.ACCEPT_INVITE, () -> {
            invites().newest(clock.millis()).ifPresent(invite -> invites().gone(invite.player()));
            show();
        }));
        inviteKey = context.own(context.service(CommandOffers.class).open(context.featureId(), Kind.INVITE, () -> {
            invites().answered();
            show();
        }));
        context.own(settings.onChange(BOOP, ignored -> show()));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), PartyInvitePatterns.INVITED, this::invited));
        context.own(chat.on(context.featureId(), PartyInvitePatterns.EXPIRED, match -> {
            invites().gone(match.group("player"));
            show();
        }));
        context.own(chat.on(context.featureId(), PartyInvitePatterns.DISBANDED,
                match -> invites().disbanded(match.group("player"), clock.millis())));
        context.own(chat.on(context.featureId(), PartyInvitePatterns.BOOPED, match -> {
            invites().booped(match.group("player"), clock.millis());
            triggers.fire(Id.of("party_invite.booped"), Map.of("player", match.group("player")));
            show();
        }));
        // You can only be in one party, so joining any of them settles the rest.
        context.own(chat.on(context.featureId(), PartyPatterns.YOU_JOINED, match -> {
            invites().clear();
            show();
        }));
        context.own(context.service(CommandAliases.class).add(context.featureId(), this));
        context.own(context.service(Hud.class).add(widget()));
        context.scheduler().every(10, () -> {
            if (last != null) show();
        });
        show();
    }

    private PartyInvites invites() {
        return KEPT.of(values);
    }

    private void invited(TextMatch match) {
        String player = match.group("player");
        long lasts = match.group("seconds") == null ? PartyInvites.LASTS_MILLIS : match.number("seconds") * 1000;
        var invite = invites().invited(player, lasts, clock.millis());
        show();
        triggers.fire(Id.of("party_invite.received"), Map.of("player", player, "again", invite.again()));
        alerts.attention();
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void show() {
        long now = clock.millis();
        var open = invites().open(now);
        View next = open.isEmpty() ? null : new View(open.stream()
                .map(invite -> new Row(invite.player(), invite.secondsLeft(now), invite.again())).toList(), false);
        // Whoever is in your party already needs no invite.
        String party = " " + values.get(PARTY).orElse("").replace(",", " ") + " ";
        var boop = settings.get(BOOP) ? invites().boop(now).filter(b -> !party.contains(" " + b.player() + " ")).orElse(null)
                : null;
        if (boop != null) next = new View(List.of(new Row(boop.player(), boop.secondsLeft(now), false)), true);
        if (next == null ? last == null : next.equals(last)) return;
        last = next;
        // Only what the card shows can be sent, so a press always means the name on it.
        if (boop == null) inviteKey.clear();
        if (next == null || boop != null) {
            key.clear();
            from.clear();
            names.clear();
            left.clear();
            if (next == null) {
                view.clear();
            } else {
                inviteKey.offer(boop.player(), 0, boop.until());
                view.set(next);
            }
            return;
        }
        var newest = open.getFirst();
        key.offer(newest.player(), 0, newest.until());
        from.set(newest.player());
        names.set(open.stream().map(PartyInvites.Invite::player).collect(Collectors.joining(", ")));
        left.set(newest.secondsLeft(now));
        view.set(next);
    }

    /** {@code /p accept} without a name means the newest invite, once there was time to see whose it is. */
    @Override
    public Optional<String> replace(String name, String rest) {
        if (!name.equals("p") && !name.equals("party") || !rest.strip().equalsIgnoreCase("accept")) return Optional.empty();
        long now = clock.millis();
        var invite = invites().newest(now).orElse(null);
        if (invite == null) return Optional.empty();
        if (now - invite.at() < PartyInvites.READ_MILLIS) {
            alerts.urgent(invite.player() + " just invited you, type it again to join", 3);
            return Optional.empty();
        }
        return Optional.of("party accept " + invite.player());
    }

    static HudWidget widget() {
        return HudWidget.builder(ID).name("Party invite").rows(2)
                // A question in chat runs out sooner, so the invite waits behind it.
                .placement(Placement.screen(Anchor.TOP_CENTER, 0, 24)).takesTurns("everyday.chat_confirm", -10)
                .happening(reader -> reader.get(VIEW).isPresent()).content(PartyInviteCard::content)
                .preview(VIEW, new View(List.of(new Row("Steve", 48, false)), false))
                .preview(CommandOffers.KEYS, new Keys("J", "")).build();
    }

    static Element content(ValueReader reader) {
        View view = reader.get(VIEW).orElse(null);
        if (view == null) return Element.EMPTY;
        String key = reader.get(CommandOffers.KEYS).map(Keys::accept).orElse("");
        boolean again = view.rows().getFirst().again();
        String title = view.boop() ? "Boop" : again ? "Same party again" : "Party invite";
        var rows = new ArrayList<Element>();
        for (Row row : view.rows()) {
            rows.add(Ui.row(row.player(), row.seconds() + "s left", row.seconds() <= 10 ? Tone.WARNING : Tone.NEUTRAL));
        }
        return Ui.card(key.isEmpty() ? Ui.header(title) : Ui.header(title, Ui.chip(key + (view.boop() ? " · Invite" : " · Join"), Tone.ACCENT)), rows);
    }
}
