package bakhaow.economy.commands.hytale;

import bakhaow.economy.EconomyPlugin;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.CommandSender;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractAsyncCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import javax.annotation.Nonnull;
import java.awt.Color;
import java.util.concurrent.CompletableFuture;

/**
 * Economy admin commands.
 * Uses AbstractAsyncCommand with subcommands to avoid argument validation issues.
 */
public class EcoHytaleCommand extends AbstractAsyncCommand {
    
    private final EconomyPlugin plugin;
    
    public EcoHytaleCommand(@Nonnull EconomyPlugin plugin) {
        super("eco", "Economy admin commands");
        this.plugin = plugin;
        
        // Register subcommands
        this.addSubCommand(new EcoReloadCommand(plugin));
        this.addSubCommand(new EcoRebuildCommand(plugin));
        this.addSubCommand(new EcoSetCommand(plugin));
        this.addSubCommand(new EcoGiveCommand(plugin));
        this.addSubCommand(new EcoTakeCommand(plugin));
        this.addSubCommand(new EcoResetCommand(plugin));
    }
    
    @NonNullDecl
    @Override
    protected CompletableFuture<Void> executeAsync(CommandContext ctx) {
        // Show usage when no subcommand
        sendUsage(ctx.sender());
        return CompletableFuture.completedFuture(null);
    }
    
    private void sendUsage(CommandSender sender) {
        sender.sendMessage(Message.raw("══════════════════════════════").color(Color.YELLOW));
        sender.sendMessage(Message.raw("   Economy Admin Commands").color(Color.YELLOW).bold(true));
        sender.sendMessage(Message.raw("══════════════════════════════").color(Color.YELLOW));
        sender.sendMessage(Message.raw("/eco reload - Reload config").color(Color.GREEN));
        sender.sendMessage(Message.raw("/eco rebuildcache - Rebuild cache").color(Color.GREEN));
        sender.sendMessage(Message.raw("/eco set <player> <amount>").color(Color.GREEN));
        sender.sendMessage(Message.raw("/eco give <player> <amount>").color(Color.GREEN));
        sender.sendMessage(Message.raw("/eco take <player> <amount>").color(Color.GREEN));
        sender.sendMessage(Message.raw("/eco reset <player>").color(Color.GREEN));
        sender.sendMessage(Message.raw("══════════════════════════════").color(Color.YELLOW));
    }
    
    // ========== RELOAD SUBCOMMAND ==========
    private static class EcoReloadCommand extends AbstractAsyncCommand {
        private final EconomyPlugin plugin;
        
        public EcoReloadCommand(EconomyPlugin plugin) {
            super("reload", "Reload configuration");
            this.plugin = plugin;
        }
        
        @NonNullDecl
        @Override
        protected CompletableFuture<Void> executeAsync(CommandContext ctx) {
            if (!checkHasPermission(ctx.sender(), "economy.admin.reload")) {
                ctx.sendMessage(Message.raw("No permission").color(Color.RED).bold(true));
                return CompletableFuture.completedFuture(null);
            }
            
            try {
                plugin.reloadConfig();
                return plugin.getEconomyService().rebuildCacheAsync().thenRun(() -> {
                    ctx.sendMessage(Message.raw("[OK] Configuration reloaded").color(Color.GREEN).bold(true));
                    ctx.sendMessage(Message.raw("[OK] Cache rebuilt").color(Color.GREEN).bold(true));
                }).exceptionally(ex -> {
                    ctx.sendMessage(Message.raw("[FAIL] Cache rebuild: " + ex.getMessage()).color(Color.RED).bold(true));
                    return null;
                });
            } catch (Exception e) {
                ctx.sendMessage(Message.raw("[FAIL] Reload error: " + e.getMessage()).color(Color.RED).bold(true));
                return CompletableFuture.completedFuture(null);
            }
        }
    }
    
    // ========== REBUILD CACHE SUBCOMMAND ==========
    private static class EcoRebuildCommand extends AbstractAsyncCommand {
        private final EconomyPlugin plugin;
        
        public EcoRebuildCommand(EconomyPlugin plugin) {
            super("rebuildcache", "Rebuild player cache");
            this.addAliases("rebuild");
            this.plugin = plugin;
        }
        
        @NonNullDecl
        @Override
        protected CompletableFuture<Void> executeAsync(CommandContext ctx) {
            if (!checkHasPermission(ctx.sender(), "economy.admin")) {
                ctx.sendMessage(Message.raw("No permission").color(Color.RED).bold(true));
                return CompletableFuture.completedFuture(null);
            }
            
            return plugin.getEconomyService().rebuildCacheAsync().thenRun(() -> {
                ctx.sendMessage(Message.raw("[OK] Cache rebuilt").color(Color.GREEN).bold(true));
            });
        }
    }
    
    // ========== SET SUBCOMMAND ==========
    private static class EcoSetCommand extends AbstractAsyncCommand {
        private final EconomyPlugin plugin;
        private final RequiredArg<String> playerArg;
        private final RequiredArg<Double> amountArg;
        
        public EcoSetCommand(EconomyPlugin plugin) {
            super("set", "Set player balance");
            this.plugin = plugin;
            this.playerArg = this.withRequiredArg("player", "Target player", ArgTypes.STRING);
            this.amountArg = this.withRequiredArg("amount", "Amount to set", ArgTypes.DOUBLE);
        }
        
        @NonNullDecl
        @Override
        protected CompletableFuture<Void> executeAsync(CommandContext ctx) {
            if (!checkHasPermission(ctx.sender(), "economy.admin")) {
                ctx.sendMessage(Message.raw("No permission").color(Color.RED).bold(true));
                return CompletableFuture.completedFuture(null);
            }
            
            String targetName = playerArg.get(ctx);
            Double amount = amountArg.get(ctx);
            
            if (amount == null || amount < 0) {
                ctx.sendMessage(Message.raw("Invalid amount").color(Color.RED));
                return CompletableFuture.completedFuture(null);
            }
            
            return plugin.getEconomyService().setBalanceAsync(targetName, amount).thenRun(() -> {
                ctx.sendMessage(Message.raw("Set " + targetName + "'s balance to $" + String.format("%.2f", amount)).color(Color.GREEN).bold(true));
            }).exceptionally(ex -> {
                ctx.sendMessage(Message.raw("Failed: " + ex.getMessage()).color(Color.RED).bold(true));
                return null;
            });
        }
    }
    
    // ========== GIVE SUBCOMMAND ==========
    private static class EcoGiveCommand extends AbstractAsyncCommand {
        private final EconomyPlugin plugin;
        private final RequiredArg<String> playerArg;
        private final RequiredArg<Double> amountArg;
        
        public EcoGiveCommand(EconomyPlugin plugin) {
            super("give", "Give money to player");
            this.addAliases("add");
            this.plugin = plugin;
            this.playerArg = this.withRequiredArg("player", "Target player", ArgTypes.STRING);
            this.amountArg = this.withRequiredArg("amount", "Amount to give", ArgTypes.DOUBLE);
        }
        
        @NonNullDecl
        @Override
        protected CompletableFuture<Void> executeAsync(CommandContext ctx) {
            if (!checkHasPermission(ctx.sender(), "economy.admin.give")) {
                ctx.sendMessage(Message.raw("No permission").color(Color.RED).bold(true));
                return CompletableFuture.completedFuture(null);
            }
            
            String targetName = playerArg.get(ctx);
            Double amount = amountArg.get(ctx);
            
            if (amount == null || amount <= 0) {
                ctx.sendMessage(Message.raw("Amount must be positive").color(Color.RED));
                return CompletableFuture.completedFuture(null);
            }
            
            return plugin.getEconomyService().getBalanceAsync(targetName)
                .thenCompose(curr -> plugin.getEconomyService().setBalanceAsync(targetName, curr + amount))
                .thenRun(() -> {
                    ctx.sendMessage(Message.raw("Gave " + targetName + " $" + String.format("%.2f", amount)).color(Color.GREEN).bold(true));
                }).exceptionally(ex -> {
                    ctx.sendMessage(Message.raw("Failed: " + ex.getMessage()).color(Color.RED).bold(true));
                    return null;
                });
        }
    }
    
    // ========== TAKE SUBCOMMAND ==========
    private static class EcoTakeCommand extends AbstractAsyncCommand {
        private final EconomyPlugin plugin;
        private final RequiredArg<String> playerArg;
        private final RequiredArg<Double> amountArg;
        
        public EcoTakeCommand(EconomyPlugin plugin) {
            super("take", "Take money from player");
            this.addAliases("remove");
            this.plugin = plugin;
            this.playerArg = this.withRequiredArg("player", "Target player", ArgTypes.STRING);
            this.amountArg = this.withRequiredArg("amount", "Amount to take", ArgTypes.DOUBLE);
        }
        
        @NonNullDecl
        @Override
        protected CompletableFuture<Void> executeAsync(CommandContext ctx) {
            if (!checkHasPermission(ctx.sender(), "economy.admin.take")) {
                ctx.sendMessage(Message.raw("No permission").color(Color.RED).bold(true));
                return CompletableFuture.completedFuture(null);
            }
            
            String targetName = playerArg.get(ctx);
            Double amount = amountArg.get(ctx);
            
            if (amount == null || amount <= 0) {
                ctx.sendMessage(Message.raw("Amount must be positive").color(Color.RED));
                return CompletableFuture.completedFuture(null);
            }
            
            return plugin.getEconomyService().getBalanceAsync(targetName)
                .thenCompose(curr -> plugin.getEconomyService().setBalanceAsync(targetName, curr - amount))
                .thenRun(() -> {
                    ctx.sendMessage(Message.raw("Took $" + String.format("%.2f", amount) + " from " + targetName).color(Color.GREEN).bold(true));
                }).exceptionally(ex -> {
                    ctx.sendMessage(Message.raw("Failed: " + ex.getMessage()).color(Color.RED).bold(true));
                    return null;
                });
        }
    }
    
    // ========== RESET SUBCOMMAND ==========
    private static class EcoResetCommand extends AbstractAsyncCommand {
        private final EconomyPlugin plugin;
        private final RequiredArg<String> playerArg;
        
        public EcoResetCommand(EconomyPlugin plugin) {
            super("reset", "Reset player balance");
            this.plugin = plugin;
            this.playerArg = this.withRequiredArg("player", "Target player", ArgTypes.STRING);
        }
        
        @NonNullDecl
        @Override
        protected CompletableFuture<Void> executeAsync(CommandContext ctx) {
            if (!checkHasPermission(ctx.sender(), "economy.admin.reset")) {
                ctx.sendMessage(Message.raw("No permission").color(Color.RED).bold(true));
                return CompletableFuture.completedFuture(null);
            }
            
            String targetName = playerArg.get(ctx);
            double starting = plugin.getStartingBalance();
            
            return plugin.getEconomyService().setBalanceAsync(targetName, starting).thenRun(() -> {
                ctx.sendMessage(Message.raw("Reset " + targetName + " to $" + String.format("%.2f", starting)).color(Color.GREEN).bold(true));
            }).exceptionally(ex -> {
                ctx.sendMessage(Message.raw("Failed: " + ex.getMessage()).color(Color.RED).bold(true));
                return null;
            });
        }
    }
    
    // ========== HELPER ==========
    private static boolean checkHasPermission(CommandSender sender, String perm) {
        if (!(sender instanceof Player player)) return true; // Console has all perms
        
        try {
            java.lang.reflect.Method m = player.getClass().getMethod("hasPermission", String.class);
            Object res = m.invoke(player, perm);
            if (res instanceof Boolean) return (Boolean) res;
        } catch (Exception ignored) {}
        
        // Fallback: check OP
        try {
            String[] opMethods = {"isOp", "isOperator", "isAdmin"};
            for (String mName : opMethods) {
                try {
                    java.lang.reflect.Method m = player.getClass().getMethod(mName);
                    Object r = m.invoke(player);
                    if (r instanceof Boolean && (Boolean) r) return true;
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
        
        return false;
    }
}
