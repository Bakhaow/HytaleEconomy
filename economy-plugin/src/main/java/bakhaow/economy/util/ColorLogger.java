package bakhaow.economy.util;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * Lightweight color logger that tries to call the underlying logger's
 * methods via reflection (to remain compatible with different server loggers).
 * Falls back to System.out when reflection is not possible.
 */
public class ColorLogger {

    // ANSI color codes
    public static final String RESET = "\u001B[0m";
    public static final String BLACK = "\u001B[30m";
    public static final String RED = "\u001B[31m";
    public static final String GREEN = "\u001B[32m";
    public static final String YELLOW = "\u001B[33m";
    public static final String BLUE = "\u001B[34m";
    public static final String MAGENTA = "\u001B[35m";
    public static final String CYAN = "\u001B[36m";
    public static final String WHITE = "\u001B[37m";
    public static final String BOLD = "\u001B[1m";
    public static final String BRIGHT_GREEN = "\u001B[92m";
    public static final String BRIGHT_CYAN = "\u001B[96m";
    public static final String BRIGHT_BLUE = "\u001B[94m";

    private final Object rawLogger;
    private final String prefix;
    private static final Pattern ANSI_PATTERN = Pattern.compile("\\x1B\\[[0-9;]*[mK]");

    public ColorLogger(Object rawLogger, String pluginName) {
        this.rawLogger = rawLogger;
        this.prefix = BOLD + CYAN + "[" + pluginName + "]" + RESET + " ";
    }

    private void safeCall(String methodName, String message, Level level) {
        if (rawLogger == null) {
            System.out.println(prefix + message);
            return;
        }
        try {
            // Try common method names: info, warning, severe, fine, log(Level,String)
            Method m = null;
            try {
                m = rawLogger.getClass().getMethod(methodName, String.class);
            } catch (NoSuchMethodException ignored) {}

            if (m != null) {
                // strip ANSI when passing to underlying logger (most server loggers don't support ANSI)
                String plain = stripAnsi(message);
                // remove non-ASCII characters to avoid console encoding issues
                plain = sanitizeForConsole(plain);
                m.invoke(rawLogger, plain);
                return;
            }

            // Try log(Level, String)
            try {
                Method logm = rawLogger.getClass().getMethod("log", Level.class, String.class);
                String plain = stripAnsi(message);
                plain = sanitizeForConsole(plain);
                logm.invoke(rawLogger, level == null ? Level.INFO : level, plain);
                return;
            } catch (NoSuchMethodException ignored) {}

            // Fallback
            System.out.println(prefix + sanitizeForConsole(stripAnsi(message)));
        } catch (Exception e) {
            // Reflection failed; fallback
            System.out.println(prefix + sanitizeForConsole(stripAnsi(message)));
        }
    }

    private String stripAnsi(String s) {
        if (s == null) return null;
        return ANSI_PATTERN.matcher(s).replaceAll("");
    }

    private String sanitizeForConsole(String s) {
        if (s == null) return null;
        // keep basic ASCII printable characters and common whitespace
        return s.replaceAll("[^\\x09\\x0A\\x0D\\x20-\\x7E]", "");
    }

    public void info(String message) {
        safeCall("info", prefix + GREEN + message + RESET, Level.INFO);
    }

    public void success(String message) {
        safeCall("info", prefix + BRIGHT_GREEN + "[OK] " + message + RESET, Level.INFO);
    }

    public void warning(String message) {
        safeCall("warning", prefix + YELLOW + "[WARN] " + message + RESET, Level.WARNING);
    }

    public void error(String message) {
        safeCall("severe", prefix + RED + "[FAIL] " + message + RESET, Level.SEVERE);
    }

    public void debug(String message) {
        safeCall("info", prefix + MAGENTA + "[DEBUG] " + message + RESET, Level.FINE);
    }

    public void header(String title) {
        String line = "-".repeat(50);
        safeCall("info", BOLD + CYAN + line + RESET, Level.INFO);
        safeCall("info", BOLD + BRIGHT_CYAN + "  " + title + RESET, Level.INFO);
        safeCall("info", BOLD + CYAN + line + RESET, Level.INFO);
    }

    public void transaction(String from, String to, double amount) {
        String msg = prefix + YELLOW + from + RESET +
                " → " + GREEN + "$" + String.format("%.2f", amount) + RESET +
                " → " + YELLOW + to + RESET;
        safeCall("info", msg, Level.INFO);
    }

    public void command(String player, String cmd) {
        String msg = prefix + BRIGHT_BLUE + player + RESET +
                " executed: " + WHITE + "/" + cmd + RESET;
        safeCall("info", msg, Level.INFO);
    }

    public static String money(double amount) {
        return GREEN + "$" + String.format("%.2f", amount) + RESET;
    }

    public static String player(String name) {
        return YELLOW + name + RESET;
    }

    public static String highlight(String text) {
        return BRIGHT_CYAN + text + RESET;
    }
}

