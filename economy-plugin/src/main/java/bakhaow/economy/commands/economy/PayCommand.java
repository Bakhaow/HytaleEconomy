package bakhaow.economy.commands.economy;

import bakhaow.economy.EconomyPlugin;
import bakhaow.economy.commands.BaseCommand;
import bakhaow.economy.commands.CommandContext;
import bakhaow.economy.util.ColorLogger;
import bakhaow.economy.service.EconomyService;

public class PayCommand extends BaseCommand {

    public PayCommand(EconomyPlugin plugin) {
        super(plugin);
    }

    @Override
    public String getName() {
        return "pay";
    }

    @Override
    public String getDescription() {
        return "Pay money to another player";
    }

    @Override
    public String getUsage() {
        return "/pay <player> <amount>";
    }

    @Override
    public String[] getAliases() {
        return new String[]{"send"};
    }

    @Override
    public boolean requiresPlayer() {
        return true;
    }

    @Override
    public String getPermission() {
        return "economy.pay";
    }

    @Override
    public boolean execute(CommandContext ctx) {
        if (!checkPermission(ctx)) return false;
        if (!validateArgs(ctx, 2)) return false;

        String target = ctx.getArgs()[0];
        double[] amount = new double[1];
        if (!parseDouble(ctx, ctx.getArgs()[1], amount)) return false;
        if (amount[0] <= 0) {
            sendError(ctx, "Amount must be positive");
            return false;
        }

        String sender = ctx.getPlayerName();
        EconomyService svc = plugin.getEconomyService();
        double senderBalance = svc.getBalance(sender);
        if (senderBalance < amount[0]) {
            sendError(ctx, "Insufficient funds");
            return false;
        }

        svc.transfer(sender, target, amount[0]);
        logger.transaction(sender, target, amount[0]);

        sendSuccess(ctx, "Sent " + ColorLogger.money(amount[0]) +
                " to " + ColorLogger.player(target));
        return true;
    }
}

