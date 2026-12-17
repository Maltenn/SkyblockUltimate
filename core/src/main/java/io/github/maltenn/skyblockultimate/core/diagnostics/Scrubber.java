package io.github.maltenn.skyblockultimate.core.diagnostics;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Final boundary before any output. Never resolves a host or looks up an account. */
public final class Scrubber {
    private static final Pattern CREDENTIAL = Pattern.compile(
            "(?i)authorization\\s*:[^\\r\\n]*|(?:token|key|secret|password)[\"']?\\s*[:=]\\s*"
            + "(?:\"[^\"]*\"|'[^']*'|[^\\s,;]+)|bearer\\s+\\S+");
    private static final Pattern IPV4 = Pattern.compile("(?<!\\d)(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d+)?");
    private static final Pattern IPV6 = Pattern.compile("\\[?((?:[\\da-fA-F]{0,4}:){2,8}[\\da-fA-F:]*(?:\\.\\d{1,3}){0,3})(?:\\](?::\\d+)?)?");
    private static final Pattern LONG = Pattern.compile("[A-Za-z0-9+/_-]{32,}={0,2}");
    private static final Pattern CONTROLS = Pattern.compile("[\\p{Cntrl}\\p{Zl}\\p{Zp}\u0060]");
    private record Rule(Pattern pattern, String replacement) {}
    private final List<Rule> rules = new ArrayList<>();

    public Scrubber(String player, String uuid, String home, String user, String address) {
        if (present(home)) {
            String path = Pattern.quote(home.replace('\\', '/')).replace("/", "\\E[/\\\\]\\Q");
            add(path + "(?:[/\\\\][^\\s]*)?", "~/...");
        }
        if (present(user)) {
            add("(?:[a-z]:)?[/\\\\][^\\s<>\"|]*?" + Pattern.quote(user)
                    + "[^\\s]*", "~/...");
        }
        if (present(address)) {
            String host = address.replaceFirst("^\\[([^]]+)\\](?::\\d+)?$", "$1");
            if (host.indexOf(':') == host.lastIndexOf(':')) host = host.replaceFirst(":\\d+$", "");
            if (present(host)) add(Pattern.quote(address) + "|" + Pattern.quote(host), "<server>");
        }
        if (present(uuid)) {
            String compact = uuid.replace("-", "");
            if (compact.length() == 32) {
                String dashed = String.join("-", compact.substring(0, 8), compact.substring(8, 12),
                        compact.substring(12, 16), compact.substring(16, 20), compact.substring(20));
                add(Pattern.quote(dashed) + "|" + Pattern.quote(compact), "<uuid>");
            } else add(Pattern.quote(uuid), "<uuid>");
        }
        if (present(player)) add("(?<!\\w)" + Pattern.quote(player) + "(?!\\w)", "<player>");
    }

    private static boolean present(String value) {
        return value != null && !value.isBlank();
    }

    private void add(String expression, String replacement) {
        rules.add(new Rule(Pattern.compile(expression, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE), replacement));
    }

    public String scrub(String line) {
        String safe = CONTROLS.matcher(line).replaceAll(" ");
        safe = CREDENTIAL.matcher(safe).replaceAll("<redacted>");
        for (Rule rule : rules) safe = rule.pattern().matcher(safe).replaceAll(rule.replacement());
        if (safe.indexOf(':') != safe.lastIndexOf(':')) {
            safe = IPV6.matcher(safe).replaceAll(match -> {
                try {
                    InetAddress.ofLiteral(match.group(1));
                    return "<server>";
                } catch (IllegalArgumentException ignored) {
                    return match.group(); // e.g. a timestamp
                }
            });
        }
        return LONG.matcher(IPV4.matcher(safe).replaceAll("<server>")).replaceAll("<redacted>");
    }
}
