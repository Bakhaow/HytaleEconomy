package bakhaow.economy.commands;

import bakhaow.economy.EconomyPlugin;
import bakhaow.economy.util.ColorLogger;

public abstract class BaseCommand {

    protected final EconomyPlugin plugin;
    protected final ColorLogger logger;

    public BaseCommand(EconomyPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getColorLogger();
    }

    public abstract String getName();
    public abstract String getDescription();
    public abstract String getUsage();
    public abstract String[] getAliases();
    public abstract boolean requiresPlayer();
    public abstract String getPermission();

    public abstract boolean execute(CommandContext context);

    protected void sendSuccess(CommandContext ctx, String message) {
        ctx.sendMessage(ColorLogger.GREEN + "✓ " + message + ColorLogger.RESET);
    }

    protected void sendError(CommandContext ctx, String message) {
        ctx.sendMessage(ColorLogger.RED + "✗ " + message + ColorLogger.RESET);
    }

    protected void sendInfo(CommandContext ctx, String message) {
        ctx.sendMessage(ColorLogger.CYAN + "ℹ " + message + ColorLogger.RESET);
    }

    protected void sendUsage(CommandContext ctx) {
        ctx.sendMessage(ColorLogger.YELLOW + "Usage: " + getUsage() + ColorLogger.RESET);
    }

    protected boolean checkPermission(CommandContext ctx) {
        String perm = getPermission();
        if (perm == null || perm.isEmpty()) return true;
        if (!ctx.hasPermission(perm)) {
            sendError(ctx, "You don't have permission: " + perm);
            return false;
        }
        return true;
    }

    protected boolean validateArgs(CommandContext ctx, int min) {
        if (ctx.getArgs().length < min) {
            sendUsage(ctx);
            return false;
        }
        return true;
    }

    protected boolean parseDouble(CommandContext ctx, String arg, double[] out) {
        try {
            out[0] = Double.parseDouble(arg);
            return true;
        } catch (NumberFormatException e) {
            sendError(ctx, "Invalid number: " + arg);
            return false;
        }
    }
}

