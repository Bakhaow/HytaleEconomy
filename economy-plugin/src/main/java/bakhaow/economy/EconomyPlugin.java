package bakhaow.economy;

import bakhaow.economy.bootstrap.EconomyBootstrap;
import bakhaow.economy.commands.CommandManager;
import bakhaow.economy.service.EconomyService;
import bakhaow.economy.util.ColorLogger;
import bakhaow.vault.api.VaultAPI;
import bakhaow.vault.api.StorageProvider;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;

import javax.annotation.Nonnull;
import java.util.Collection;
import java.util.List;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class EconomyPlugin extends JavaPlugin {

    private static final String VERSION = "1.0.0";

    private ColorLogger colorLogger;
    private CommandManager commandManager;
    private EconomyService economyService;
    private EconomyBootstrap bootstrap;
    private ScheduledExecutorService autoBalanceScheduler;
    private volatile int serverLookupAttempts = 0;
    private static final int SERVER_LOOKUP_WARN_THRESHOLD = 3;

    public EconomyPlugin(@Nonnull JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        super.setup();

        // Initialize logger
        colorLogger = new ColorLogger(getLogger(), "Economy");
        colorLogger.header("Economy Plugin v" + VERSION);

        // Bootstrap
        bootstrap = new EconomyBootstrap(colorLogger, VERSION);
        if (!bootstrap.bootstrap()) {
            colorLogger.error("Bootstrap failed, disabling plugin");
            return;
        }

        // Hook Vault API (wait briefly for Vault to register)
        VaultAPI vault = null;
        final int maxAttempts = 25; // ~5 seconds
        final long sleepMs = 200;
        for (int i = 0; i < maxAttempts; i++) {
            vault = VaultAPI.getInstance();
            if (vault != null) break;
            try { Thread.sleep(sleepMs); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); break; }
        }
        if (vault == null) {
            colorLogger.warning("Vault API not found after waiting — running in degraded mode");
        } else {
            colorLogger.info("Hooked into Vault v" + vault.getVersion());
            StorageProvider storage = vault.getStorage("economy");
            // ensure config exists (may be used later)
            try { vault.getConfig("economy"); } catch (Throwable ignored) {}
            colorLogger.info("Storage: " + storage.getType());
        }

        // Initialize services
        colorLogger.info("Starting economy services...");
        if (vault != null) {
            StorageProvider storage = vault.getStorage("economy");
            economyService = new EconomyService(storage);
        } else {
            economyService = new EconomyService();
        }
        // Auto-create balances - ScheduledExecutorService (no Hytale API dependency)
        try {
            autoBalanceScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "Economy-AutoBalance");
                t.setDaemon(true);
                return t;
            });
            autoBalanceScheduler.scheduleAtFixedRate(
                    this::checkAndCreateBalances,
                    60L, // initial delay seconds (increased to avoid early lookup races)
                    30L, // period seconds
                    TimeUnit.SECONDS
            );
            colorLogger.info("[Economy] [OK] Auto-balance scheduler started (30s interval)");
        } catch (Throwable t) {
            colorLogger.warning("[Economy] Auto-balance scheduler registration failed (API mismatch): " + t.getMessage());
        }

        // Initialize internal command manager (keeps registry for non-Hytale use)
        commandManager = new CommandManager(this);

        // Register Hytale-native commands
        colorLogger.info("Registering Hytale commands...");
        var balanceCmd = new bakhaow.economy.commands.hytale.BalanceHytaleCommand(this);
        var payCmd = new bakhaow.economy.commands.hytale.PayHytaleCommand(this);

        this.getCommandRegistry().registerCommand(balanceCmd);
        // register aliases for balance
        this.getCommandRegistry().registerCommand(new bakhaow.economy.commands.hytale.AliasHytaleCommand("bal", balanceCmd));
        this.getCommandRegistry().registerCommand(new bakhaow.economy.commands.hytale.AliasHytaleCommand("money", balanceCmd));

        this.getCommandRegistry().registerCommand(payCmd);
        // alias for pay
        this.getCommandRegistry().registerCommand(new bakhaow.economy.commands.hytale.AliasHytaleCommand("send", payCmd));

        // baltop command
        this.getCommandRegistry().registerCommand(new bakhaow.economy.commands.hytale.BaltopHytaleCommand(this));

        // admin command: eco
        this.getCommandRegistry().registerCommand(new bakhaow.economy.commands.hytale.EcoHytaleCommand(this));
        // migration command
        this.getCommandRegistry().registerCommand(new bakhaow.economy.commands.hytale.MigrateStorageCommand(this));

        colorLogger.success("Economy plugin fully enabled!");
        colorLogger.info("Currency: " + ColorLogger.highlight("Coins"));
        colorLogger.info("Commands: " + ColorLogger.highlight(String.valueOf(commandManager.getCommands().size())));
    }

    public void onDisable() {
        colorLogger.warning("Shutting down Economy plugin...");

        if (economyService != null) {
            economyService.shutdown();
        }

        // Shutdown scheduler if present
        try {
            if (autoBalanceScheduler != null && !autoBalanceScheduler.isShutdown()) {
                autoBalanceScheduler.shutdown();
                try {
                    if (!autoBalanceScheduler.awaitTermination(3, TimeUnit.SECONDS)) {
                        autoBalanceScheduler.shutdownNow();
                    }
                } catch (InterruptedException e) {
                    autoBalanceScheduler.shutdownNow();
                    Thread.currentThread().interrupt();
                }
                colorLogger.info("[Economy] [OK] Auto-balance scheduler stopped");
            }
        } catch (Throwable ignored) {}

        colorLogger.success("Economy plugin disabled cleanly!");
    }

    public ColorLogger getColorLogger() {
        return colorLogger;
    }

    public EconomyService getEconomyService() {
        return economyService;
    }

    public CommandManager getCommandManager() {
        return commandManager;
    }

    // Baltop page size config (cached)
    private int baltopPageSize = -1;
    private java.awt.Color baltopHighlightColor = null;

    public int getBaltopPageSize() {
        if (baltopPageSize > 0) return baltopPageSize;
        try (java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("config.yml")) {
            if (in == null) { baltopPageSize = 10; return baltopPageSize; }
            try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(in))) {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.startsWith("page-size:") || line.startsWith("page-size:")) {
                        String[] parts = line.split(":", 2);
                        if (parts.length == 2) {
                            try { baltopPageSize = Integer.parseInt(parts[1].trim()); return baltopPageSize; } catch (Throwable ignored) {}
                        }
                    }
                    // also check nested key 'baltop:' then following indented page-size
                    if (line.startsWith("baltop:")) {
                        // read subsequent lines
                        while ((line = r.readLine()) != null) {
                            line = line.trim();
                            if (line.startsWith("page-size:")) {
                                String[] parts = line.split(":", 2);
                                if (parts.length == 2) {
                                    try { baltopPageSize = Integer.parseInt(parts[1].trim()); return baltopPageSize; } catch (Throwable ignored) {}
                                }
                            }
                            if (line.isEmpty()) break;
                        }
                    }
                }
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
        baltopPageSize = 10;
        return baltopPageSize;
    }

    public String resolvePlayerName(Object playerRef) {
        if (playerRef == null) return "Unknown";
        try {
            String[] candidates = {"getName", "getDisplayName", "getPlayerName", "getUsername", "getUsernameDisplay"};
            for (String mName : candidates) {
                try {
                    java.lang.reflect.Method m = playerRef.getClass().getMethod(mName);
                    Object res = m.invoke(playerRef);
                    if (res != null) return res.toString();
                } catch (NoSuchMethodException ignored) {}
            }
        } catch (Throwable t) {}
        return playerRef.toString();
    }

    public java.awt.Color getBaltopHighlightColor() {
        if (baltopHighlightColor != null) return baltopHighlightColor;
        String hex = null;
        try (java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("config.yml")) {
            if (in == null) { baltopHighlightColor = new java.awt.Color(0x00FFFF); return baltopHighlightColor; }
            try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(in))) {
                String line;
                boolean inBaltop = false;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.startsWith("baltop:")) { inBaltop = true; continue; }
                    if (inBaltop) {
                        if (line.startsWith("highlight-color:")) {
                            String[] parts = line.split(":", 2);
                            if (parts.length == 2) { hex = parts[1].trim().replaceAll("\"",""); break; }
                        }
                        if (line.isEmpty()) break;
                    }
                }
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
        if (hex == null) hex = "#00FFFF";
        try {
            java.awt.Color c = java.awt.Color.decode(hex);
            baltopHighlightColor = c;
            return baltopHighlightColor;
        } catch (Throwable t) {
            baltopHighlightColor = new java.awt.Color(0x00FFFF);
            return baltopHighlightColor;
        }
    }

    public void reloadConfig() {
        baltopPageSize = -1;
        baltopHighlightColor = null;
        try { economyService.rebuildCacheAsync(); } catch (Throwable ignored) {}
    }

    public double getStartingBalance() {
        // read accounts.starting-balance from resource config.yml
        try (java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("config.yml")) {
            if (in == null) return 100.0;
            try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(in))) {
                String line;
                boolean inAccounts = false;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.startsWith("accounts:")) { inAccounts = true; continue; }
                    if (inAccounts) {
                        if (line.startsWith("starting-balance:")) {
                            String[] parts = line.split(":", 2);
                            if (parts.length == 2) {
                                try { return Double.parseDouble(parts[1].trim()); } catch (Throwable ignored) {}
                            }
                        }
                        if (line.isEmpty()) break;
                    }
                }
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
        return 100.0;
    }

    /**
     * Periodic check to ensure online players have balances.
     * Used as a fallback when Hytale event API is not available.
     */
    private void checkAndCreateBalances() {
        try {
            // Locate server object (best-effort using multiple strategies)
            Object server = locateServer();
            if (server == null) {
                serverLookupAttempts++;
                if (serverLookupAttempts >= SERVER_LOOKUP_WARN_THRESHOLD) {
                    colorLogger.warning("Auto-balance: server API not found yet; will retry (no scheduler shutdown).");
                }
                return;
            }

            // try several possible method names for online players
            String[] listMethods = {"getOnlinePlayers", "getPlayers", "getAllPlayers", "players"};
            Object playersCol = null;
            for (String m : listMethods) {
                try {
                    java.lang.reflect.Method mm = server.getClass().getMethod(m);
                    playersCol = mm.invoke(server);
                    if (playersCol != null) break;
                } catch (NoSuchMethodException ignored) {}
            }
            if (playersCol == null) return;

            Iterable<?> iterable = null;
            if (playersCol instanceof Iterable) {
                iterable = (Iterable<?>) playersCol;
            } else if (playersCol.getClass().isArray()) {
                Object[] arr = (Object[]) playersCol;
                java.util.List<Object> tmp = new java.util.ArrayList<>();
                for (Object o : arr) tmp.add(o);
                iterable = tmp;
            } else {
                // unknown type
                return;
            }

            List<CompletableFuture<Void>> futures = new ArrayList<>();
            for (Object playerObj : iterable) {
                try {
                    String playerName = resolvePlayerName(playerObj);
                    CompletableFuture<Void> f = economyService.accountExistsAsync(playerName).thenCompose(exists -> {
                        if (exists == null || !exists) {
                            double starting = getStartingBalance();
                            return economyService.setBalanceAsync(playerName, starting).thenRun(() -> {
                                colorLogger.info("[Economy] Created balance for player " + playerName + " : " + starting);
                            }).exceptionally(ex -> {
                                colorLogger.warning("[Economy] Failed to create balance for " + playerName + " : " + ex.getMessage());
                                return null;
                            });
                        }
                        return CompletableFuture.completedFuture(null);
                    }).exceptionally(ex -> {
                        colorLogger.warning("[Economy] Failed to check/create balance for " + playerName + " : " + ex.getMessage());
                        return null;
                    });
                    futures.add(f);

                } catch (Throwable e) {
                    colorLogger.warning("Failed to process player object: " + e.getMessage());
                }
            }

            // after all checks, report how many were created (approximate via completed futures)
            if (!futures.isEmpty()) {
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).thenRun(() -> {
                    colorLogger.info("[Economy] [OK] Auto-balance check completed");
                }).exceptionally(ex -> {
                    colorLogger.warning("[Economy] Auto-balance check encountered errors: " + ex.getMessage());
                    return null;
                });
            }

        } catch (Throwable t) {
            colorLogger.warning("checkAndCreateBalances failed: " + t.getMessage());
        }
    }

    /**
     * Try multiple strategies to locate the server object.
     * Returns null if not found.
     */
    private Object locateServer() {
        try {
            // 1) Try declared getServer() on this class/supertypes (non-public)
            Class<?> cls = this.getClass();
            while (cls != null) {
                try {
                    java.lang.reflect.Method m = cls.getDeclaredMethod("getServer");
                    m.setAccessible(true);
                    try {
                        Object srv = m.invoke(this);
                        if (srv != null) return srv;
                    } catch (Throwable ignored) {}
                } catch (NoSuchMethodException ignored) {}
                cls = cls.getSuperclass();
            }

            // 2) Try public getServer() method
            try {
                java.lang.reflect.Method m = this.getClass().getMethod("getServer");
                Object srv = m.invoke(this);
                if (srv != null) return srv;
            } catch (Throwable ignored) {}

            // 3) Try scanning public methods for a no-arg method that looks like a server getter
            for (java.lang.reflect.Method m : this.getClass().getMethods()) {
                String name = m.getName().toLowerCase();
                if ((name.contains("getserver") || name.contains("server")) && m.getParameterCount() == 0) {
                    try {
                        Object srv = m.invoke(this);
                        if (srv != null) return srv;
                    } catch (Throwable ignored) {}
                }
            }

            // 4) Try common server singleton classes with static getters
            String[] candidates = new String[] {
                    "com.hypixel.hytale.server.core.HytaleServer",
                    "com.hypixel.hytale.server.HytaleServer",
                    "com.hypixel.hytale.server.core.server.HytaleServer",
                    "com.hypixel.hytale.server.ServerManager",
                    "com.hypixel.hytale.server.core.server.ServerManager"
            };
            String[] getters = new String[] {"getInstance", "get", "instance", "getServer", "getServerInstance"};
            for (String cn : candidates) {
                try {
                    Class<?> c = Class.forName(cn);
                    for (String g : getters) {
                        try {
                            java.lang.reflect.Method gm = c.getMethod(g);
                            if ((gm.getModifiers() & java.lang.reflect.Modifier.STATIC) == 0) continue;
                            try {
                                Object srv = gm.invoke(null);
                                if (srv != null) return srv;
                            } catch (Throwable ignored) {}
                        } catch (NoSuchMethodException ignored) {}
                    }
                    // try static field INSTANCE
                    try {
                        java.lang.reflect.Field f = c.getField("INSTANCE");
                        if ((f.getModifiers() & java.lang.reflect.Modifier.STATIC) != 0) {
                            Object srv = f.get(null);
                            if (srv != null) return srv;
                        }
                    } catch (NoSuchFieldException ignored) {} catch (Throwable ignored) {}
                } catch (ClassNotFoundException ignored) {}
            }

        } catch (Throwable ignored) {}
        return null;
    }
}