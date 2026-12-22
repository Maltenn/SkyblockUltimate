package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.item.MenuScale;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Optional;

public final class MenuScaleRegistry implements MenuScale {
    private final ClientThread thread;
    private final ArrayList<Request> requests = new ArrayList<>();
    private long version;
    private String last;
    private boolean menus;
    private boolean tooltips;

    public MenuScaleRegistry(ClientThread thread) { this.thread = thread; }

    public Handle apply(Config config) {
        var request = new Request();
        request.set(config);
        return request;
    }

    private final class Request implements Handle {
        private Config config;
        private boolean closed;

        public void set(Config next) {
            thread.check("MenuScale.set");
            if (closed) return;
            config = Objects.requireNonNull(next);
            requests.remove(this);
            requests.add(this);
            version++;
        }

        public void close() {
            thread.check("MenuScale.close");
            closed = true;
            if (requests.remove(this)) version++;
        }
    }

    public Config current() { return requests.isEmpty() ? Config.NONE : requests.getLast().config; }
    public long version() { return version; }
    public boolean menusAvailable() { return menus; }
    public boolean tooltipsAvailable() { return tooltips; }
    public Optional<String> lastMenuType() { return Optional.ofNullable(last); }

    public void opened(String type) {
        thread.check("MenuScale.opened");
        last = type;
    }

    public void report(boolean menuHook, boolean tooltipHook) {
        thread.check("MenuScale.report");
        menus = menuHook;
        tooltips = tooltipHook;
    }

    public double menuFactor(String type, int scale, int w, int h, int panelW, int panelH) {
        Config c = current();
        Double override = type == null ? null : c.perMenu().get(type);
        double f = override == null ? c.menu() : override;
        if (f == 1) return 1;
        f = MenuScaleMath.fit(MenuScaleMath.snap(f, scale, c.wholePixels()), w, h, panelW, panelH, 4);
        return Math.abs(f - 1) < 0.001 ? 1 : f;
    }

    public double tooltipFactor(boolean container, int scale, int height, int guiH) {
        Config c = current();
        if (!container && !c.tooltipEverywhere()) return 1;
        return MenuScaleMath.tooltipFit(MenuScaleMath.snap(c.tooltip(), scale, c.wholePixels()),
                height, guiH, 4, c.fit(), c.fitMin());
    }
}
