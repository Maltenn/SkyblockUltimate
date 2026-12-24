package io.github.maltenn.skyblockultimate.core.custom;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/**
 * The condition language of user rules and conditional widgets (docs/architecture.md section 8.1):
 * deliberately not a programming language. It has values by name, numbers, text in double quotes,
 * {@code true}/{@code false}, comparisons ({@code == != < <= > >=}, {@code contains}), {@code and},
 * {@code or}, {@code not} and brackets. No loops, no calls, no assignment; length and nesting are
 * capped, so evaluating one costs a few microseconds at most.
 *
 * <p>Example: {@code skyblock.purse > 1000000 and skyblock.area == "Hub"}. A name that has no value
 * yet is "missing": comparisons with it are false and it counts as false on its own.
 */
public final class Expression {
    public static final int MAX_LENGTH = 500;
    public static final int MAX_DEPTH = 32;

    private final String source;
    private final Node root;

    private Expression(String source, Node root) {
        this.source = source;
        this.root = root;
    }

    /**
     * Parses an expression.
     *
     * @throws IllegalArgumentException with a message a player can act on, if it is not valid
     */
    public static Expression parse(String source) {
        Objects.requireNonNull(source);
        if (source.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("condition is longer than " + MAX_LENGTH + " characters");
        }
        Parser parser = new Parser(tokenize(source));
        Node root = parser.or(0);
        if (!parser.atEnd()) {
            throw new IllegalArgumentException("unexpected '" + parser.peek().text + "' in condition");
        }
        return new Expression(source, root);
    }

    /** Evaluates to true or false; {@code lookup} gives a value by name, or null when missing. */
    public boolean test(Function<String, Object> lookup) {
        return truthy(root.eval(lookup));
    }

    /** The names of the values it reads. */
    public List<String> names() {
        return tokenize(source).stream().filter(t -> t.kind == Kind.NAME && !t.text.equalsIgnoreCase("true") && !t.text.equalsIgnoreCase("false"))
                .map(Token::text).distinct().toList();
    }

    public String source() {
        return source;
    }

    @Override
    public String toString() {
        return source;
    }

    static boolean truthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            return n.doubleValue() != 0;
        }
        return !value.toString().isEmpty();
    }

    // Tokens -----------------------------------------------------------------------------------

    private enum Kind { NUMBER, TEXT, NAME, OP, OPEN, CLOSE }

    private record Token(Kind kind, String text) {
    }

    private static List<Token> tokenize(String s) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
            } else if (c == '(') {
                out.add(new Token(Kind.OPEN, "("));
                i++;
            } else if (c == ')') {
                out.add(new Token(Kind.CLOSE, ")"));
                i++;
            } else if (c == '"') {
                StringBuilder text = new StringBuilder();
                i++;
                while (i < s.length() && s.charAt(i) != '"') {
                    if (s.charAt(i) == '\\' && i + 1 < s.length()) {
                        i++;
                    }
                    text.append(s.charAt(i++));
                }
                if (i >= s.length()) {
                    throw new IllegalArgumentException("text in the condition is missing its closing quote");
                }
                i++;
                out.add(new Token(Kind.TEXT, text.toString()));
            } else if (Character.isDigit(c) || (c == '-' && i + 1 < s.length() && Character.isDigit(s.charAt(i + 1))
                    && (out.isEmpty() || out.getLast().kind == Kind.OP || out.getLast().kind == Kind.OPEN))) {
                int start = i++;
                while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.' || s.charAt(i) == '_')) {
                    i++;
                }
                out.add(new Token(Kind.NUMBER, s.substring(start, i).replace("_", "")));
            } else if ("=!<>".indexOf(c) >= 0) {
                String op = i + 1 < s.length() && s.charAt(i + 1) == '=' ? s.substring(i, i + 2) : String.valueOf(c);
                if (op.equals("=") || op.equals("!")) {
                    throw new IllegalArgumentException("use '==' or '!=' in conditions, not '" + op + "'");
                }
                out.add(new Token(Kind.OP, op));
                i += op.length();
            } else if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_' || s.charAt(i) == '.')) {
                    i++;
                }
                String word = s.substring(start, i);
                String lower = word.toLowerCase(Locale.ROOT);
                if (lower.equals("and") || lower.equals("or") || lower.equals("not") || lower.equals("contains")) {
                    out.add(new Token(Kind.OP, lower));
                } else {
                    out.add(new Token(Kind.NAME, word));
                }
            } else {
                throw new IllegalArgumentException("unexpected character '" + c + "' in condition");
            }
        }
        return out;
    }

    // Parser -----------------------------------------------------------------------------------

    private interface Node {
        Object eval(Function<String, Object> lookup);
    }

    private static final class Parser {
        private final List<Token> tokens;
        private int at;

        Parser(List<Token> tokens) {
            this.tokens = tokens;
        }

        boolean atEnd() {
            return at >= tokens.size();
        }

        Token peek() {
            return tokens.get(at);
        }

        private boolean nextIs(Kind kind, String text) {
            return !atEnd() && peek().kind == kind && peek().text.equals(text);
        }

        private void depth(int depth) {
            if (depth > MAX_DEPTH) {
                throw new IllegalArgumentException("condition is nested too deeply");
            }
        }

        Node or(int depth) {
            depth(depth);
            Node left = and(depth + 1);
            while (nextIs(Kind.OP, "or")) {
                at++;
                Node l = left;
                Node r = and(depth + 1);
                left = lookup -> truthy(l.eval(lookup)) || truthy(r.eval(lookup));
            }
            return left;
        }

        Node and(int depth) {
            depth(depth);
            Node left = not(depth + 1);
            while (nextIs(Kind.OP, "and")) {
                at++;
                Node l = left;
                Node r = not(depth + 1);
                left = lookup -> truthy(l.eval(lookup)) && truthy(r.eval(lookup));
            }
            return left;
        }

        Node not(int depth) {
            depth(depth);
            if (nextIs(Kind.OP, "not")) {
                at++;
                Node inner = not(depth + 1);
                return lookup -> !truthy(inner.eval(lookup));
            }
            return comparison(depth + 1);
        }

        Node comparison(int depth) {
            Node left = atom(depth + 1);
            if (!atEnd() && peek().kind == Kind.OP && List.of("==", "!=", "<", "<=", ">", ">=", "contains")
                    .contains(peek().text)) {
                String op = tokens.get(at++).text;
                Node right = atom(depth + 1);
                return lookup -> compare(op, left.eval(lookup), right.eval(lookup));
            }
            return left;
        }

        Node atom(int depth) {
            depth(depth);
            if (atEnd()) {
                throw new IllegalArgumentException("condition ends too early");
            }
            Token token = tokens.get(at++);
            return switch (token.kind) {
                case NUMBER -> {
                    double value;
                    try {
                        value = Double.parseDouble(token.text);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("'" + token.text + "' is not a number");
                    }
                    yield lookup -> value;
                }
                case TEXT -> lookup -> token.text;
                case NAME -> {
                    String lower = token.text.toLowerCase(Locale.ROOT);
                    if (lower.equals("true") || lower.equals("false")) {
                        boolean value = lower.equals("true");
                        yield lookup -> value;
                    }
                    yield lookup -> lookup.apply(token.text);
                }
                case OPEN -> {
                    Node inner = or(depth + 1);
                    if (!nextIs(Kind.CLOSE, ")")) {
                        throw new IllegalArgumentException("a bracket in the condition is not closed");
                    }
                    at++;
                    yield inner;
                }
                default -> throw new IllegalArgumentException("unexpected '" + token.text + "' in condition");
            };
        }
    }

    static boolean compare(String op, Object left, Object right) {
        if (left == null || right == null) {
            return op.equals("!=") && !(left == null && right == null);
        }
        if (op.equals("contains")) {
            return left.toString().toLowerCase(Locale.ROOT).contains(right.toString().toLowerCase(Locale.ROOT));
        }
        Double l = number(left);
        Double r = number(right);
        int order;
        if (l != null && r != null) {
            order = Double.compare(l, r);
        } else if (op.equals("==") || op.equals("!=")) {
            boolean equal = left.toString().equalsIgnoreCase(right.toString());
            return op.equals("==") == equal;
        } else {
            order = left.toString().compareToIgnoreCase(right.toString());
        }
        return switch (op) {
            case "==" -> order == 0;
            case "!=" -> order != 0;
            case "<" -> order < 0;
            case "<=" -> order <= 0;
            case ">" -> order > 0;
            case ">=" -> order >= 0;
            default -> false;
        };
    }

    static Double number(Object value) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        if (value instanceof Boolean) {
            return null;
        }
        try {
            String text = value.toString().replace(",", "").strip();
            return text.isEmpty() ? null : Double.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
