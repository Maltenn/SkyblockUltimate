package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;

/** Who ordered what. Names of other players: this text goes into the profile's tracker file on this PC and nowhere else. */
final class CarryBook {
    static final int CUSTOMERS = 20, ORDERS = 6, MOST = 999;
    static final long COINS = 1_000_000_000_000L;
    /** No price agreed. */
    static final long NONE = -1;

    static final class Order {
        final CarryType type;
        int wanted, done;
        long price;

        private Order(CarryType type, int wanted, int done, long price) {
            this.type = type;
            this.wanted = wanted;
            this.done = done;
            this.price = price;
        }

        boolean open() {
            return done < wanted;
        }

        String progress() {
            return type.name() + " " + done + "/" + wanted;
        }
    }

    static final class Customer {
        final String name;
        final List<Order> orders = new ArrayList<>();
        long paid;

        private Customer(String name) {
            this.name = name;
        }

        Order order(CarryType type) {
            return orders.stream().filter(o -> o.type.equals(type)).findFirst().orElse(null);
        }

        /** Coins still to come, unknown until every order has a price. */
        OptionalLong owed() {
            long sum = 0;
            for (var order : orders) {
                if (order.price == NONE) return OptionalLong.empty();
                sum += order.price * order.wanted;
            }
            return OptionalLong.of(Math.max(0, sum - paid));
        }

        boolean finished() {
            return orders.stream().noneMatch(Order::open) && owed().orElse(0) == 0;
        }
    }

    private final List<Customer> customers = new ArrayList<>();

    List<Customer> customers() {
        return customers;
    }

    Customer find(String name) {
        return customers.stream().filter(c -> c.name.equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    void add(String name, CarryType type, int amount, long price) {
        var customer = find(name);
        var order = customer == null ? null : customer.order(type);
        if (amount < 1 || (order == null ? 0 : order.wanted) + amount > MOST) {
            throw new IllegalArgumentException("Type an amount from 1 to " + MOST);
        }
        if (customer == null && customers.size() >= CUSTOMERS) {
            throw new IllegalArgumentException("You have " + CUSTOMERS + " customers. Take finished ones away: /sbu carry clear done");
        }
        if (order == null && customer != null && customer.orders.size() >= ORDERS) {
            throw new IllegalArgumentException("One customer can have " + ORDERS + " orders");
        }
        if (customer == null) customers.add(customer = new Customer(name));
        if (order == null) customer.orders.add(new Order(type, amount, 0, price));
        else {
            order.wanted += amount;
            if (price != NONE) order.price = price;
        }
    }

    /** One more done. Null when this customer has no unfinished order of that kind. */
    Order count(String name, CarryType type) {
        var customer = find(name);
        var order = customer == null ? null : customer.order(type);
        if (order == null || !order.open()) return null;
        order.done++;
        return order;
    }

    static void pay(Customer customer, long coins) {
        customer.paid = Math.clamp(customer.paid + coins, 0L, COINS);
    }

    long open() {
        return customers.stream().flatMap(c -> c.orders.stream()).filter(Order::open).count();
    }

    long left() {
        return customers.stream().flatMap(c -> c.orders.stream()).mapToLong(o -> o.wanted - o.done).sum();
    }

    boolean anyOpen(boolean runs) {
        return customers.stream().flatMap(c -> c.orders.stream()).anyMatch(o -> o.open() && o.type.run() == runs);
    }

    /** One line each: a customer, then their orders. */
    String encode() {
        var out = new StringBuilder("v1");
        for (var customer : customers) {
            out.append("\nc|").append(customer.name).append('|').append(customer.paid);
            for (var o : customer.orders) {
                out.append("\no|").append(o.type.id()).append('|').append(o.wanted).append('|').append(o.done)
                        .append('|').append(o.price);
            }
        }
        return out.toString();
    }

    /** What cannot be read is left out, and the rest stays. */
    static CarryBook decode(String text) {
        var book = new CarryBook();
        String[] rows = text.split("\n");
        if (!rows[0].equals("v1")) return book;
        Customer current = null;
        for (int i = 1; i < rows.length; i++) {
            String[] f = rows[i].split("\\|", -1);
            if (f[0].equals("c")) current = null;
            try {
                if (f[0].equals("c") && f.length == 3) {
                    long paid = Long.parseLong(f[2]);
                    if (!named(f[1]) || book.find(f[1]) != null || book.customers.size() >= CUSTOMERS) continue;
                    current = new Customer(f[1]);
                    current.paid = Math.clamp(paid, 0L, COINS);
                    book.customers.add(current);
                } else if (f[0].equals("o") && f.length == 5 && current != null && current.orders.size() < ORDERS) {
                    var type = CarryType.parse(f[1]);
                    int wanted = Integer.parseInt(f[2]);
                    int done = Integer.parseInt(f[3]);
                    long price = Long.parseLong(f[4]);
                    if (wanted < 1 || wanted > MOST || done < 0 || done > wanted || price < NONE || price > COINS
                            || current.order(type) != null) continue;
                    current.orders.add(new Order(type, wanted, done, price));
                }
            } catch (IllegalArgumentException damaged) {
                // This row only.
            }
        }
        book.customers.removeIf(c -> c.orders.isEmpty());
        return book;
    }

    static boolean named(String name) {
        return name.matches("[A-Za-z0-9_]{1,16}");
    }

    static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
