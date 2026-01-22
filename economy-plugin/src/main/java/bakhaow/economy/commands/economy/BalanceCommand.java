package bakhaow.economy.commands.economy;

import bakhaow.economy.EconomyPlugin;
import bakhaow.economy.commands.BaseCommand;
import bakhaow.economy.commands.CommandContext;
import bakhaow.economy.util.ColorLogger;
import bakhaow.economy.service.EconomyService;

public class BalanceCommand extends BaseCommand {

    public BalanceCommand(EconomyPlugin plugin) {
        super(plugin);
    }

    @Override
    public String getName() {
        return "balance";
    }

    @Override
    public String getDescription() {
        return "Check your balance";
    }

    @Override
    public String getUsage() {
        return "/balance [player]";
    }

    @Override
    public String[] getAliases() {
        return new String[]{"bal", "money"};
    }

    @Override
    public boolean requiresPlayer() {
        return false;
    }

    @Override
    public String getPermission() {
        return "economy.balance";
    }

    @Override
    public boolean execute(CommandContext ctx) {
        if (!checkPermission(ctx)) return false;

        String target = ctx.getArgs().length > 0
                ? ctx.getArgs()[0]
                : ctx.getPlayerName();

        EconomyService svc = plugin.getEconomyService();
        double balance = svc.getBalance(target);

        logger.command(ctx.getPlayerName(), "balance " + target);

        sendInfo(ctx, ColorLogger.player(target) + "'s balance: " +
                ColorLogger.money(balance));
        return true;
    }
}

