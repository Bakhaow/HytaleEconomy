package bakhaow.economy.commands.hytale;

import bakhaow.economy.EconomyPlugin;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.awt.Color;

import javax.annotation.Nonnull;        

/**
 * /eco set <player> <amount>
 */
public class EcoSetHytaleCommand extends AbstractPlayerCommand {

    // No Hytale argument bindings here — parse args manually to avoid framework-level validation

    private final EconomyPlugin plugin;

    public EcoSetHytaleCommand(@Nonnull EconomyPlugin plugin) {
        super("eco", "Economy admin commands", false);
        this.plugin = plugin;
    }

    @Override
    protected void execute(@Nonnull CommandContext ctx,
                           @Nonnull Store<EntityStore> store,
                           @Nonnull Ref<EntityStore> ref,
                           @Nonnull PlayerRef playerRef,
                           @Nonnull World world) {
        // Debug: log context class and available methods if we need to troubleshoot
        // plugin.getColorLogger().info("[DEBUG] execute() ctx=" + ctx.getClass().getName());

        String raw = getCommandString(ctx);
        if (raw == null || raw.isBlank()) {
            sendUsage(playerRef);
            return;
        }

        String[] parts = raw.trim().split("\\s+");
        if (parts.length == 0) {
            sendUsage(playerRef);
            return;
        }

        String action = parts[0].toLowerCase();

        switch (action) {
            case "reload":
                handleReload(playerRef);
                break;
            case "rebuildcache":
            case "rebuild":
                handleRebuildCache(playerRef);
                break;
            case "give":
            case "add":
                if (parts.length < 3) {
                    playerRef.sendMessage(Message.raw("Usage: /eco give <player> <amount>").color(Color.YELLOW));
                    return;
                }
                try {
                    double amt = Double.parseDouble(parts[2]);
                    handleGive(playerRef, world, parts[1], amt);
                } catch (NumberFormatException e) {
                    playerRef.sendMessage(Message.raw("Invalid amount: " + parts[2]).color(Color.RED));
                }
                break;
            case "take":
            case "remove":
                if (parts.length < 3) {
                    playerRef.sendMessage(Message.raw("Usage: /eco take <player> <amount>").color(Color.YELLOW));
                    return;
                }
                try {
                    double amt = Double.parseDouble(parts[2]);
                    handleTake(playerRef, world, parts[1], amt);
                } catch (NumberFormatException e) {
                    playerRef.sendMessage(Message.raw("Invalid amount: " + parts[2]).color(Color.RED));
                }
                break;
            case "reset":
                if (parts.length < 2) {
                    playerRef.sendMessage(Message.raw("Usage: /eco reset <player>").color(Color.YELLOW));
                    return;
                }
                handleReset(playerRef, world, parts[1]);
                break;
            case "set":
                if (parts.length < 3) {
                    playerRef.sendMessage(Message.raw("Usage: /eco set <player> <amount>").color(Color.YELLOW));
                    return;
                }
                try {
                    double amt = Double.parseDouble(parts[2]);
                    handleSet(playerRef, world, parts[1], amt);
                } catch (NumberFormatException e) {
                    playerRef.sendMessage(Message.raw("Invalid amount: " + parts[2]).color(Color.RED));
                }
                break;
            default:
                sendUsage(playerRef);
                break;
        }
    }

    /**
     * Attempt to extract the raw command input from the CommandContext using reflection.
     * Returns the argument string (without the leading "eco") or null.
     */
    private String getCommandString(CommandContext ctx) {
        try {
            // Strategy 1: getInput() / getRawInput() / getCommand()
            String[] candidates = new String[] {"getInput", "getRawInput", "getCommand", "getInputString"};
            for (String mName : candidates) {
                try {
                    java.lang.reflect.Method m = ctx.getClass().getMethod(mName);
                    Object res = m.invoke(ctx);
                    if (res instanceof String) {
                        String s = ((String) res).trim();
                        if (s.toLowerCase().startsWith("eco ")) return s.substring(4).trim();
                        return s;
                    }
                } catch (NoSuchMethodException ignored) {}
            }

            // Strategy 2: getArguments() -> String[]
            try {
                java.lang.reflect.Method m = ctx.getClass().getMethod("getArguments");
                Object res = m.invoke(ctx);
                if (res instanceof String[]) {
                    String[] arr = (String[]) res;
                    if (arr.length == 0) return "";
                    // join skipping the command name if present
                    if (arr.length > 0 && arr[0].equalsIgnoreCase("eco")) {
                        return String.join(" ", java.util.Arrays.copyOfRange(arr, 1, arr.length));
                    }
                    return String.join(" ", arr);
                }
            } catch (NoSuchMethodException ignored) {}

            // Strategy 3: inspect fields for a string containing the input
            for (java.lang.reflect.Field f : ctx.getClass().getDeclaredFields()) {
                try {
                    f.setAccessible(true);
                    Object v = f.get(ctx);
                    if (v instanceof String) {
                        String s = ((String) v).trim();
                        if (s.toLowerCase().startsWith("eco ")) return s.substring(4).trim();
                    } else if (v instanceof String[]) {
                        String[] arr = (String[]) v;
                        if (arr.length > 0 && arr[0].equalsIgnoreCase("eco")) {
                            return String.join(" ", java.util.Arrays.copyOfRange(arr, 1, arr.length));
                        }
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private void sendUsage(PlayerRef playerRef) {
        playerRef.sendMessage(Message.raw("══════════════════════════════").color(Color.YELLOW));
        playerRef.sendMessage(Message.raw("   Economy Admin Commands").color(Color.YELLOW).bold(true));
        playerRef.sendMessage(Message.raw("══════════════════════════════").color(Color.YELLOW));
        playerRef.sendMessage(Message.raw("/eco reload").color(Color.GREEN));
        playerRef.sendMessage(Message.raw("  → Reload configuration").color(Color.GRAY));
        playerRef.sendMessage(Message.raw("/eco rebuildcache").color(Color.GREEN));
        playerRef.sendMessage(Message.raw("  → Rebuild player cache").color(Color.GRAY));
        playerRef.sendMessage(Message.raw("/eco set <player> <amount>").color(Color.GREEN));
        playerRef.sendMessage(Message.raw("  → Set exact balance").color(Color.GRAY));
        playerRef.sendMessage(Message.raw("/eco give <player> <amount>").color(Color.GREEN));
        playerRef.sendMessage(Message.raw("  → Give money to player").color(Color.GRAY));
        playerRef.sendMessage(Message.raw("/eco take <player> <amount>").color(Color.GREEN));
        playerRef.sendMessage(Message.raw("  → Take money from player").color(Color.GRAY));
        playerRef.sendMessage(Message.raw("/eco reset <player>").color(Color.GREEN));
        playerRef.sendMessage(Message.raw("  → Reset to starting balance").color(Color.GRAY));
        playerRef.sendMessage(Message.raw("══════════════════════════════").color(Color.YELLOW));
    }

    // --- Handlers (extracted to avoid lambda capture issues) ---

    private void handleReload(PlayerRef sender) {
        if (!isOpOrHasPermission(sender, "economy.admin")) {
            sender.sendMessage(Message.raw("You don't have permission to run this command").color(Color.RED).bold(true));
            return;
        }
        try {
            plugin.reloadConfig();
            plugin.getEconomyService().rebuildCache().thenRun(() -> {
                sender.sendMessage(Message.raw("[OK] Configuration reloaded").color(Color.GREEN).bold(true));
                sender.sendMessage(Message.raw("[OK] Cache rebuilt").color(Color.GREEN).bold(true));
            }).exceptionally(ex -> {
                sender.sendMessage(Message.raw("[FAIL] Cache rebuild failed: " + ex.getMessage()).color(Color.RED).bold(true));
                return null;
            });
        } catch (Throwable t) {
            sender.sendMessage(Message.raw("[FAIL] Reload failed: " + t.getMessage()).color(Color.RED).bold(true));
        }
    }

    private void handleRebuildCache(PlayerRef sender) {
        if (!isOpOrHasPermission(sender, "economy.admin")) {
            sender.sendMessage(Message.raw("You don't have permission to run this command").color(Color.RED).bold(true));
            return;
        }
        plugin.getEconomyService().rebuildCacheAsync().thenRun(() -> {
            sender.sendMessage(Message.raw("Cache rebuilt").color(Color.GREEN).bold(true));
        });
    }

    private void handleGive(PlayerRef sender, World world, String target, double amount) {
        if (!isOpOrHasPermission(sender, "economy.admin.give")) {
            sender.sendMessage(Message.raw("You don't have permission to run this command").color(Color.RED).bold(true));
            return;
        }
        if (amount <= 0) {
            sender.sendMessage(Message.raw("Amount must be positive").color(Color.RED).bold(true));
            return;
        }
        PlayerRef tmp = null;
        try { if (target != null && resolvePlayerName(sender).equalsIgnoreCase(target)) tmp = sender; } catch (Throwable ignored) {}
        if (tmp == null) tmp = findOnlinePlayerByName(world, target);
        if (tmp == null) {
            sender.sendMessage(Message.raw("Player '" + target + "' not found or not online").color(Color.RED).bold(true));
            return;
        }
        final PlayerRef resolved = tmp;
        String canonical = resolvePlayerName(resolved);
        plugin.getEconomyService().getBalanceAsync(canonical).thenCompose(curr -> plugin.getEconomyService().setBalanceAsync(canonical, curr + amount))
                .thenRun(() -> {
                    sender.sendMessage(Message.raw("Gave " + canonical + " $" + String.format("%.2f", amount)).color(Color.GREEN).bold(true));
                    resolved.sendMessage(Message.raw("You received $" + String.format("%.2f", amount)).color(Color.GREEN).bold(true));
                }).exceptionally(ex -> {
                    sender.sendMessage(Message.raw("Failed to give money: " + ex.getMessage()).color(Color.RED).bold(true));
                    return null;
                });
    }

    private void handleTake(PlayerRef sender, World world, String target, double amount) {
        if (!isOpOrHasPermission(sender, "economy.admin.take")) {
            sender.sendMessage(Message.raw("You don't have permission to run this command").color(Color.RED).bold(true));
            return;
        }
        if (amount <= 0) {
            sender.sendMessage(Message.raw("Amount must be positive").color(Color.RED).bold(true));
            return;
        }
        PlayerRef tmp = null;
        try { if (target != null && resolvePlayerName(sender).equalsIgnoreCase(target)) tmp = sender; } catch (Throwable ignored) {}
        if (tmp == null) tmp = findOnlinePlayerByName(world, target);
        if (tmp == null) {
            sender.sendMessage(Message.raw("Player '" + target + "' not found or not online").color(Color.RED).bold(true));
            return;
        }
        final PlayerRef resolved = tmp;
        String canonical = resolvePlayerName(resolved);
        plugin.getEconomyService().getBalanceAsync(canonical).thenCompose(curr -> {
            double next = curr - amount;
            return plugin.getEconomyService().setBalanceAsync(canonical, next);
        }).thenRun(() -> {
            sender.sendMessage(Message.raw("Took $" + String.format("%.2f", amount) + " from " + canonical).color(Color.GREEN).bold(true));
            resolved.sendMessage(Message.raw("$" + String.format("%.2f", amount) + " was taken from your balance").color(Color.RED).bold(true));
        }).exceptionally(ex -> {
            sender.sendMessage(Message.raw("Failed to take money: " + ex.getMessage()).color(Color.RED).bold(true));
            return null;
        });
    }

    private void handleReset(PlayerRef sender, World world, String target) {
        if (!isOpOrHasPermission(sender, "economy.admin.reset")) {
            sender.sendMessage(Message.raw("You don't have permission to run this command").color(Color.RED).bold(true));
            return;
        }
        PlayerRef tmp = null;
        try { if (target != null && resolvePlayerName(sender).equalsIgnoreCase(target)) tmp = sender; } catch (Throwable ignored) {}
        if (tmp == null) tmp = findOnlinePlayerByName(world, target);
        if (tmp == null) {
            sender.sendMessage(Message.raw("Player '" + target + "' not found or not online").color(Color.RED).bold(true));
            return;
        }
        final PlayerRef resolved = tmp;
        String canonical = resolvePlayerName(resolved);
        double startVal = plugin.getStartingBalance();
        plugin.getEconomyService().setBalanceAsync(canonical, startVal).thenRun(() -> {
            sender.sendMessage(Message.raw("Reset " + canonical + "'s balance to $" + String.format("%.2f", startVal)).color(Color.GREEN).bold(true));
            resolved.sendMessage(Message.raw("Your balance was reset to $" + String.format("%.2f", startVal)).color(Color.GREEN).bold(true));
        }).exceptionally(ex -> {
            sender.sendMessage(Message.raw("Failed to reset balance: " + ex.getMessage()).color(Color.RED).bold(true));
            return null;
        });
    }

    private void handleSet(PlayerRef sender, World world, String target, double amount) {
        if (!isOpOrHasPermission(sender, "economy.admin")) {
            sender.sendMessage(Message.raw("You don't have permission to run this command").color(Color.RED).bold(true));
            return;
        }
        PlayerRef tmp = null;
        try { if (target != null && resolvePlayerName(sender).equalsIgnoreCase(target)) tmp = sender; } catch (Throwable ignored) {}
        if (tmp == null) tmp = findOnlinePlayerByName(world, target);
        if (tmp == null) {
            sender.sendMessage(Message.raw("Player '" + target + "' not found or not online").color(Color.RED).bold(true));
            return;
        }
        final PlayerRef resolved = tmp;
        String canonical = resolvePlayerName(resolved);
        plugin.getEconomyService().setBalanceAsync(canonical, amount).thenRun(() -> {
            sender.sendMessage(Message.raw("Set " + canonical + "'s balance to $" + String.format("%.2f", amount)).color(Color.GREEN).bold(true));
            resolved.sendMessage(Message.raw("Your balance was set to $" + String.format("%.2f", amount)).color(Color.GREEN).bold(true));
        }).exceptionally(ex -> {
            sender.sendMessage(Message.raw("Failed to set balance: " + ex.getMessage()).color(Color.RED).bold(true));
            return null;
        });
    }

    private boolean isOpOrHasPermission(PlayerRef playerRef, String perm) {
        try {
            // prefer PlayerRef.hasPermission if present
            try {
                java.lang.reflect.Method hasPerm = playerRef.getClass().getMethod("hasPermission", String.class);
                Object res = hasPerm.invoke(playerRef, perm);
                if (res instanceof Boolean) return (Boolean) res;
            } catch (NoSuchMethodException ignored) {}

            // check common player methods for operator flag
            String[] opMethods = {"isOp","isOperator","isServerOperator","isAdmin"};
            for (String mName : opMethods) {
                try {
                    java.lang.reflect.Method m = playerRef.getClass().getMethod(mName);
                    Object r = m.invoke(playerRef);
                    if (r instanceof Boolean && (Boolean) r)
                        return true;
                } catch (NoSuchMethodException ignored) {
                }
            }

            // fallback to PermissionSystem via reflection using UUID
            Class<?> psClass = Class.forName("com.hypixel.hytale.server.core.permission.PermissionSystem");
            java.lang.reflect.Method get = psClass.getMethod("get");
            Object ps = get.invoke(null);
            if (ps != null) {
                java.lang.reflect.Method hasPerm = ps.getClass().getMethod("hasPermission", java.util.UUID.class, String.class);
                java.lang.reflect.Method isOp = ps.getClass().getMethod("isOperator", java.util.UUID.class);
                java.util.UUID uuid = (java.util.UUID) playerRef.getClass().getMethod("getUuid").invoke(playerRef);
                Boolean op = (Boolean) isOp.invoke(ps, uuid);
                if (op != null && op) return true;
                Boolean ok = (Boolean) hasPerm.invoke(ps, uuid, perm);
                return ok != null && ok;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static String resolvePlayerName(PlayerRef playerRef) {
        try {
            String[] candidates = {"getName", "getDisplayName", "getPlayerName", "getUsername"};
            for (String mName : candidates) {
                try {
                    java.lang.reflect.Method m = playerRef.getClass().getMethod(mName);
                    Object res = m.invoke(playerRef);
                    if (res != null) return res.toString();
                } catch (NoSuchMethodException ignored) {}
            }
        } catch (Throwable t) {
            // ignore
        }
        return playerRef.toString();
    }

    private PlayerRef findOnlinePlayerByName(World world, String name) {
        if (world == null || name == null) return null;
        try {
            // try direct lookup methods
            String[] direct = {"getPlayer", "getPlayerByName", "getPlayerRef", "getPlayerRefByName", "getPlayerExact", "getPlayerByUsername"};
            for (String mName : direct) {
                try {
                    java.lang.reflect.Method m = world.getClass().getMethod(mName, String.class);
                    Object res = m.invoke(world, name);
                    if (res instanceof PlayerRef) return (PlayerRef) res;
                    if (res != null && res.getClass().getSimpleName().toLowerCase().contains("player")) {
                        return (PlayerRef) res;
                    }
                } catch (NoSuchMethodException ignored) {}
            }

            // try listing players and match case-insensitively
            String[] listMethods = {"getPlayers", "getOnlinePlayers", "getAllPlayers", "players"};
            for (String lm : listMethods) {
                try {
                    java.lang.reflect.Method m = world.getClass().getMethod(lm);
                    Object col = m.invoke(world);
                    if (col instanceof Iterable) {
                        for (Object o : (Iterable<?>) col) {
                            if (o == null) continue;
                            try {
                                String pn = resolvePlayerName((PlayerRef) o);
                                if (pn.equalsIgnoreCase(name)) return (PlayerRef) o;
                            } catch (ClassCastException ignored) {}
                        }
                    } else if (col != null && col.getClass().isArray()) {
                        Object[] arr = (Object[]) col;
                        for (Object o : arr) {
                            if (o == null) continue;
                            try {
                                String pn = resolvePlayerName((PlayerRef) o);
                                if (pn.equalsIgnoreCase(name)) return (PlayerRef) o;
                            } catch (ClassCastException ignored) {}
                        }
                    }
                } catch (NoSuchMethodException ignored) {}
            }
        } catch (Throwable ignored) {}
        return null;
    }
}

