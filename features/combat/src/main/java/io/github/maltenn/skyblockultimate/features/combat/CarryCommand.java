package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * What {@code /sbu carry ...} does to the book, and the answer for the player. Undo and deleting all are the feature's.
 * No answer repeats a typed name: it could be on a stream.
 */
final class CarryCommand {
    private static final Pattern AMOUNT =
            Pattern.compile("(-?)([0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,13}(?:\\.[0-9]{1,3})?)([kmb]?)");
    private static final List<String> TYPES = List.of("rev5", "tara5", "sven4", "eman4", "blaze4", "vamp5", "f7", "m7", "k5");

    private CarryCommand() {}

    /** @param shown how a customer is called on screen */
    static String run(CarryBook book, String input, Function<CarryBook.Customer, String> shown) {
        String[] words = input.strip().split("\\s+");
        return switch (words[0].toLowerCase(Locale.ROOT)) {
            case "", "list" -> list(book, shown);
            case "add" -> add(book, words, shown);
            case "done" -> done(book, words, shown);
            case "paid" -> {
                need(words, 3, 3, "paid Steve 1.2m");
                var customer = customer(book, words[1]);
                CarryBook.pay(customer, coins(words[2]));
                yield line(customer, shown);
            }
            case "price" -> {
                need(words, 4, 4, "price Steve eman4 1.2m");
                var customer = customer(book, words[1]);
                order(customer, words[2]).price = price(words[3]);
                yield line(customer, shown);
            }
            case "remove" -> remove(book, words, shown);
            case "clear" -> {
                if (words.length != 2 || !words[1].equalsIgnoreCase("done")) {
                    throw new IllegalArgumentException("Try /sbu carry clear done, or /sbu carry clear for all");
                }
                int before = book.customers().size();
                book.customers().removeIf(CarryBook.Customer::finished);
                int gone = before - book.customers().size();
                yield gone == 0 ? "Nobody is finished and paid" : "Removed " + gone + (gone == 1 ? " customer" : " customers");
            }
            default -> throw new IllegalArgumentException("Try /sbu carry add Steve eman4 5");
        };
    }

    private static String add(CarryBook book, String[] words, Function<CarryBook.Customer, String> shown) {
        need(words, 4, 5, "add Steve eman4 5 1.2m");
        var known = known(book, words[1]);
        String name = known == null ? words[1] : known.name;
        if (!CarryBook.named(name)) throw new IllegalArgumentException("That is not a player name. Try /sbu carry add Steve eman4 5");
        book.add(name, CarryType.parse(words[2]), whole(words[3]), words.length == 5 ? price(words[4]) : CarryBook.NONE);
        return line(book.find(name), shown);
    }

    private static String done(CarryBook book, String[] words, Function<CarryBook.Customer, String> shown) {
        need(words, 3, 4, "done Steve eman4");
        var customer = customer(book, words[1]);
        var order = order(customer, words[2]);
        order.done = Math.clamp(order.done + (words.length == 4 ? whole(words[3]) : 1), 0, order.wanted);
        return line(customer, shown);
    }

    private static String remove(CarryBook book, String[] words, Function<CarryBook.Customer, String> shown) {
        need(words, 2, 3, "remove Steve");
        var customer = customer(book, words[1]);
        String name = shown.apply(customer);
        if (words.length == 3) {
            var order = order(customer, words[2]);
            customer.orders.remove(order);
            name += " · " + order.type.name();
        }
        if (words.length == 2 || customer.orders.isEmpty()) book.customers().remove(customer);
        return "Removed " + name;
    }

    private static void need(String[] words, int least, int most, String example) {
        if (words.length < least || words.length > most) throw new IllegalArgumentException("Try /sbu carry " + example);
    }

    /** By name, or by the number that stands in for it while names are hidden. */
    private static CarryBook.Customer known(CarryBook book, String word) {
        if (word.matches("#[0-9]{1,2}")) {
            int at = Integer.parseInt(word.substring(1));
            return at >= 1 && at <= book.customers().size() ? book.customers().get(at - 1) : null;
        }
        return book.find(word);
    }

    private static CarryBook.Customer customer(CarryBook book, String word) {
        var customer = known(book, word);
        if (customer == null) throw new IllegalArgumentException("No such customer. See /sbu carry list");
        return customer;
    }

    private static CarryBook.Order order(CarryBook.Customer customer, String word) {
        var type = CarryType.parse(word);
        var order = customer.order(type);
        if (order == null) throw new IllegalArgumentException("No " + type.name() + " order there. See /sbu carry list");
        return order;
    }

    private static int whole(String text) {
        if (!text.matches("-?[0-9]{1,4}")) throw new IllegalArgumentException("Type a whole number, such as 5");
        return Integer.parseInt(text);
    }

    private static long price(String text) {
        long coins = coins(text);
        if (coins < 0) throw new IllegalArgumentException("A price cannot be below 0");
        return coins;
    }

    static long coins(String text) {
        var match = AMOUNT.matcher(text.toLowerCase(Locale.ROOT));
        if (!match.matches()) throw new IllegalArgumentException("Type an amount, such as 800k or 1.2m");
        long coins = coins(match.group(2), match.group(3));
        return match.group(1).isEmpty() ? coins : -coins;
    }

    static long coins(String digits, String unit) {
        double factor = switch (unit.toLowerCase(Locale.ROOT)) {
            case "k" -> 1e3;
            case "m" -> 1e6;
            case "b" -> 1e9;
            default -> 1;
        };
        return Math.min(CarryBook.COINS, Math.round(Double.parseDouble(digits.replace(",", "")) * factor));
    }

    private static String list(CarryBook book, Function<CarryBook.Customer, String> shown) {
        if (book.customers().isEmpty()) return "No carries yet. Add one: /sbu carry add Steve eman4 5";
        var lines = new StringJoiner("\n");
        for (var customer : book.customers()) lines.add(line(customer, shown));
        return lines.toString();
    }

    static String line(CarryBook.Customer customer, Function<CarryBook.Customer, String> shown) {
        var out = new StringJoiner(" · ");
        for (var order : customer.orders) out.add(order.progress());
        return shown.apply(customer) + ": " + out + money(customer);
    }

    static String money(CarryBook.Customer customer) {
        String paid = customer.paid > 0 ? " · paid " + ShortNumber.of(customer.paid) : "";
        long owed = customer.owed().orElse(0);
        return paid + (owed > 0 ? " · " + ShortNumber.of(owed) + " to pay" : "");
    }

    /** @param hidden whether names must not come on screen */
    static List<String> suggest(CarryBook book, String typed, boolean hidden) {
        var all = new ArrayList<String>();
        for (String verb : List.of("add", "done", "paid", "price", "remove")) {
            all.add(verb);
            int number = 0;
            for (var customer : book.customers()) {
                String who = verb + " " + (hidden ? "#" + ++number : customer.name);
                all.add(who);
                if (verb.equals("add")) for (String type : TYPES) all.add(who + " " + type);
                else if (!verb.equals("paid")) for (var order : customer.orders) all.add(who + " " + order.type.id());
            }
        }
        all.addAll(List.of("list", "undo", "clear done", "clear"));
        String prefix = typed.toLowerCase(Locale.ROOT);
        return all.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
