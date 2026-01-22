package bakhaow.economy.commands.hytale;

import bakhaow.economy.EconomyPlugin;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import java.awt.Color;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

public class BalanceHytaleCommand extends AbstractPlayerCommand {

    protected final OptionalArg<String> targetArg =
        this.withOptionalArg("player", "Player to check", ArgTypes.STRING);

    private final EconomyPlugin plugin;

    public BalanceHytaleCommand(@Nonnull EconomyPlugin plugin) {
        super("balance", "Check your balance", false);
        this.plugin = plugin;
    }

    @Override
    protected void execute(@Nonnull CommandContext ctx,
                           @Nonnull Store<EntityStore> store,
                           @Nonnull Ref<EntityStore> ref,
                           @Nonnull PlayerRef playerRef,
                           @Nonnull World world) {
        String playerName = resolvePlayerName(playerRef);
        String target = targetArg.get(ctx) != null ? targetArg.get(ctx) : playerName;

        double balance = plugin.getEconomyService().getBalance(target);

        plugin.getColorLogger().command(playerName, "balance " + target);

        Message msg = Message.raw(target + "'s balance: $" + String.format("%.2f", balance)).color(Color.GREEN).bold(true);
        playerRef.sendMessage(msg);
    }

    private static String resolvePlayerName(PlayerRef playerRef) {
        try {
            // try common method names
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
}

