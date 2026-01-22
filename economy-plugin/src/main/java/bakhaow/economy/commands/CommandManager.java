package bakhaow.economy.commands;

import bakhaow.economy.EconomyPlugin;
import bakhaow.economy.commands.economy.BalanceCommand;
import bakhaow.economy.commands.economy.PayCommand;
import bakhaow.economy.util.ColorLogger;

import java.util.HashMap;
import java.util.Map;

public class CommandManager {

    private final EconomyPlugin plugin;
    private final ColorLogger logger;
    private final Map<String, BaseCommand> commands;

    public CommandManager(EconomyPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getColorLogger();
        this.commands = new HashMap<>();
        registerCommands();
    }

    private void registerCommands() {
        register(new BalanceCommand(plugin));
        register(new PayCommand(plugin));
        logger.success("Registered " + commands.size() + " commands");
    }

    private void register(BaseCommand command) {
        commands.put(command.getName().toLowerCase(), command);
        for (String alias : command.getAliases()) {
            if (alias == null || alias.isEmpty()) continue;
            commands.put(alias.toLowerCase(), command);
        }
        logger.debug("Registered command: /" + command.getName() +
                " (" + String.join(", ", command.getAliases()) + ")");
    }

    public boolean executeCommand(Object sender, String label, String[] args) {
        BaseCommand command = commands.get(label.toLowerCase());
        if (command == null) {
            return false;
        }
        CommandContext ctx = new CommandContext(sender, label, args);
        try {
            return command.execute(ctx);
        } catch (Exception e) {
            logger.error("Error executing command /" + label + ": " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    public Map<String, BaseCommand> getCommands() {
        return commands;
    }
}

