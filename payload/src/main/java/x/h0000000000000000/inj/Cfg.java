package x.h0000000000000000.inj;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Immutable view over the injected JSON config. */
final class Cfg {

    /** One step of a button action chain. */
    static final class Event {
        String type = "CLOSE";
        String value = "";
        String value2 = "";
        String key = "";
        List<Event> then = Collections.emptyList();
        List<Event> otherwise = Collections.emptyList();

        boolean is(String candidate) {
            return candidate.equalsIgnoreCase(type);
        }
    }

    static final class Btn {
        final String label;
        final String action;
        final String value;
        final boolean primary;
        final List<Event> events;
        final List<Event> longEvents;

        Btn(String label, String action, String value, boolean primary,
            List<Event> events, List<Event> longEvents) {
            this.label = label;
            this.action = action;
            this.value = value;
            this.primary = primary;
            this.events = events;
            this.longEvents = longEvents;
        }

        boolean hasChain() {
            return events != null && !events.isEmpty();
        }

        boolean hasLongChain() {
            return longEvents != null && !longEvents.isEmpty();
        }
    }

    static final class Dialog {
        String title = "";
        String message = "";
        String icon = "";
        String image = "";
        int bg = 0xFFFFFDF8;
        int fg = 0xFF2B2118;
        int accent = 0xFFD9733B;
        int cornerDp = 24;
        int elevationDp = 12;
        int textSizeSp = 16;
        boolean cancelable = true;
        boolean dontShowAgain = false;
        List<Btn> buttons = new ArrayList<Btn>();
        String when = "OPEN";
        String frequency = "EVERY";
        int everyN = 3;
        int delaySeconds = 0;
    }

    static final class Fab {
        String mode = "OVERLAY";
        String shape = "CIRCLE";
        int color = 0xFFD9733B;
        String icon = "\u2605";
        String label = "";
        int alpha = 100;
        float x = 0.86f;
        float y = 0.80f;
        String action = "DISMISS";
        String value = "";
    }

    static final class Lock {
        String mode = "SESSION";
        String title = "";
        String subtitle = "";
        String icon = "\uD83D\uDD12";
        String input = "NUMERIC";
        int bg = 0xFF221B14;
        int fg = 0xFFFFFDF8;
        int accent = 0xFFD9733B;
        String salt = "";
        String verifier = "";
        int iterations = 120000;
        int maxAttempts = 5;
        List<Integer> steps = new ArrayList<Integer>();
        boolean exitAfterAttempts = false;
        boolean biometric = false;
        String forgotQuestion = "";
        String forgotSalt = "";
        String forgotVerifier = "";
        String forgotUrl = "";
        String error = "";
        String remaining = "";

        boolean always() {
            return "ALWAYS".equalsIgnoreCase(mode);
        }
    }

    static final class Page {
        String title = "";
        String message = "";
        String image = "";
        int bg = 0xFFFBF6EC;
        int fg = 0xFF2B2118;
        int accent = 0xFFD9733B;
        List<Btn> buttons = new ArrayList<Btn>();
        boolean openOnLaunch = true;
    }

    String pkg = "";
    Dialog dialog;
    List<Dialog> extras = Collections.emptyList();
    Fab fab;
    Lock lock;
    Page page;
    boolean onOpen;
    boolean onExit;
    boolean onResume;
    boolean onBackground;
    List<String> targets = Collections.emptyList();

    /** Dialog addressed by index: 0 is the primary one, then the extra dialogs. */
    Dialog dialogAt(int index) {
        if (dialog == null) {
            return null;
        }
        if (index <= 0) {
            return dialog;
        }
        int position = index - 1;
        if (extras != null && position < extras.size()) {
            return extras.get(position);
        }
        return dialog;
    }

    /**
     * Parses the injected config, or returns null when the text is not a JSON object.
     *
     * Callers treat null as "no config" and stay silent; throwing here would turn a malformed
     * manifest value into a crash inside the host app.
     */
    static Cfg parse(String json) {
        if (json == null) {
            return null;
        }
        Map<String, Object> root;
        try {
            root = Json.parseObject(json);
        } catch (Throwable error) {
            Logs.swallow("Cfg.parse", error);
            return null;
        }
        if (root == null) {
            return null;
        }
        Cfg cfg = new Cfg();
        cfg.pkg = str(root, "pkg", "");
        cfg.onOpen = bool(root, "onOpen", false);
        cfg.onExit = bool(root, "onExit", false);
        cfg.onResume = bool(root, "onResume", false);
        cfg.onBackground = bool(root, "onBackground", false);
        cfg.targets = stringList(root.get("targets"));

        Object dlg = root.get("dlg");
        if (dlg instanceof Map) {
            cfg.dialog = dialog((Map<String, Object>) dlg);
        }
        List<Dialog> extras = new ArrayList<Dialog>();
        Object extra = root.get("xd");
        if (extra instanceof List) {
            for (Object item : (List<?>) extra) {
                if (item instanceof Map) {
                    extras.add(dialog((Map<String, Object>) item));
                }
            }
        }
        cfg.extras = extras;

        Object fab = root.get("btn");
        if (fab instanceof Map) {
            Map<String, Object> f = (Map<String, Object>) fab;
            Fab button = new Fab();
            button.mode = str(f, "md", "OVERLAY");
            button.shape = str(f, "sh", "CIRCLE");
            button.color = color(str(f, "c", "#D9733B"), 0xFFD9733B);
            button.icon = str(f, "ic", "\u2605");
            button.label = str(f, "lb", "");
            button.alpha = Math.max(10, Math.min(100, (int) num(f, "al", 100)));
            button.x = (float) dbl(f, "x", 0.86);
            button.y = (float) dbl(f, "y", 0.80);
            button.action = str(f, "a", "DISMISS");
            button.value = str(f, "v", "");
            cfg.fab = button;
        }

        Object lock = root.get("lock");
        if (lock instanceof Map) {
            Map<String, Object> l = (Map<String, Object>) lock;
            Lock spec = new Lock();
            spec.mode = str(l, "mode", "SESSION");
            spec.title = str(l, "t", "");
            spec.subtitle = str(l, "st", "");
            spec.icon = str(l, "ic", "\uD83D\uDD12");
            spec.input = str(l, "it", "NUMERIC");
            spec.bg = color(str(l, "bg", "#221B14"), 0xFF221B14);
            spec.fg = color(str(l, "fg", "#FFFDF8"), 0xFFFFFDF8);
            spec.accent = color(str(l, "ac", "#D9733B"), 0xFFD9733B);
            spec.salt = str(l, "salt", "");
            spec.verifier = str(l, "ver", "");
            spec.iterations = Math.max(1000, (int) num(l, "iter", 120000));
            spec.maxAttempts = Math.max(1, (int) num(l, "max", 5));
            Object steps = l.get("steps");
            if (steps instanceof List) {
                for (Object step : (List<?>) steps) {
                    if (step instanceof Number) {
                        spec.steps.add(Math.max(0, ((Number) step).intValue()));
                    }
                }
            }
            if (spec.steps.isEmpty()) {
                spec.steps.add(5);
                spec.steps.add(30);
                spec.steps.add(60);
            }
            spec.exitAfterAttempts = bool(l, "ex", false);
            spec.biometric = bool(l, "bio", false);
            spec.forgotQuestion = str(l, "fq", "");
            spec.forgotSalt = str(l, "fs", "");
            spec.forgotVerifier = str(l, "fv", "");
            spec.forgotUrl = str(l, "fu", "");
            spec.error = str(l, "err", "");
            spec.remaining = str(l, "rem", "");
            if (!spec.salt.isEmpty() && !spec.verifier.isEmpty()) {
                cfg.lock = spec;
            }
        }

        Object page = root.get("page");
        if (page instanceof Map) {
            Map<String, Object> p = (Map<String, Object>) page;
            Page spec = new Page();
            spec.title = str(p, "t", "");
            spec.message = str(p, "m", "");
            spec.image = str(p, "img", "");
            spec.bg = color(str(p, "bg", "#FBF6EC"), 0xFFFBF6EC);
            spec.fg = color(str(p, "fg", "#2B2118"), 0xFF2B2118);
            spec.accent = color(str(p, "ac", "#D9733B"), 0xFFD9733B);
            spec.openOnLaunch = bool(p, "on", true);
            spec.buttons = buttons(p.get("b"));
            cfg.page = spec;
        }
        return cfg;
    }

    private static Dialog dialog(Map<String, Object> d) {
        Dialog dialog = new Dialog();
        dialog.title = str(d, "t", "");
        dialog.message = str(d, "m", "");
        dialog.icon = str(d, "ic", "");
        dialog.image = str(d, "img", "");
        dialog.bg = color(str(d, "bg", "#FFFDF8"), 0xFFFFFDF8);
        dialog.fg = color(str(d, "fg", "#2B2118"), 0xFF2B2118);
        dialog.accent = color(str(d, "ac", "#D9733B"), 0xFFD9733B);
        dialog.cornerDp = (int) num(d, "cr", 24);
        dialog.elevationDp = (int) num(d, "el", 12);
        dialog.textSizeSp = (int) num(d, "fs", 16);
        dialog.cancelable = bool(d, "cc", true);
        dialog.dontShowAgain = bool(d, "dna", false);
        dialog.when = str(d, "w", "OPEN");
        dialog.frequency = str(d, "f", "EVERY");
        dialog.everyN = Math.max(1, (int) num(d, "n", 3));
        dialog.delaySeconds = Math.max(0, (int) num(d, "dl", 0));
        dialog.buttons = buttons(d.get("b"));
        return dialog;
    }

    private static List<Btn> buttons(Object raw) {
        List<Btn> out = new ArrayList<Btn>();
        if (!(raw instanceof List)) {
            return out;
        }
        for (Object item : (List<?>) raw) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<String, Object> b = (Map<String, Object>) item;
            out.add(new Btn(
                    str(b, "l", ""),
                    str(b, "a", "DISMISS"),
                    str(b, "v", ""),
                    num(b, "s", 0) == 1,
                    events(b.get("ev")),
                    events(b.get("lv"))));
        }
        return out;
    }

    static List<Event> events(Object raw) {
        List<Event> out = new ArrayList<Event>();
        if (!(raw instanceof List)) {
            return out;
        }
        for (Object item : (List<?>) raw) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<String, Object> e = (Map<String, Object>) item;
            Event event = new Event();
            event.type = str(e, "t", "CLOSE");
            event.value = str(e, "v", "");
            event.value2 = str(e, "v2", "");
            event.key = str(e, "k", "");
            event.then = events(e.get("th"));
            event.otherwise = events(e.get("el"));
            out.add(event);
        }
        return out;
    }

    private static List<String> stringList(Object value) {
        List<String> out = new ArrayList<String>();
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                if (item instanceof String) {
                    out.add((String) item);
                }
            }
        }
        return out;
    }

    private static String str(Map<String, Object> map, String key, String fallback) {
        Object value = map.get(key);
        return value instanceof String ? (String) value : fallback;
    }

    private static boolean bool(Map<String, Object> map, String key, boolean fallback) {
        Object value = map.get(key);
        return value instanceof Boolean ? ((Boolean) value).booleanValue() : fallback;
    }

    private static long num(Map<String, Object> map, String key, long fallback) {
        Object value = map.get(key);
        return value instanceof Number ? ((Number) value).longValue() : fallback;
    }

    private static double dbl(Map<String, Object> map, String key, double fallback) {
        Object value = map.get(key);
        return value instanceof Number ? ((Number) value).doubleValue() : fallback;
    }

    static int color(String raw, int fallback) {
        if (raw == null || raw.isEmpty()) {
            return fallback;
        }
        try {
            String hex = raw.trim();
            if (hex.startsWith("#")) {
                hex = hex.substring(1);
            }
            if (hex.length() == 6) {
                return 0xFF000000 | (int) Long.parseLong(hex, 16);
            }
            if (hex.length() == 8) {
                return (int) Long.parseLong(hex, 16);
            }
        } catch (Throwable ignored) {
            // Fall through to the default colour.
        }
        return fallback;
    }
}
