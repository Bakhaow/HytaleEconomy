package bakhaow.economy.commands.hytale;

import bakhaow.economy.EconomyPlugin;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import java.awt.Color;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

public class PayHytaleCommand extends AbstractPlayerCommand {

    protected final RequiredArg<String> targetArg =
        this.withRequiredArg("player", "Player to pay", ArgTypes.STRING);

    protected final RequiredArg<Double> amountArg =
        this.withRequiredArg("amount", "Amount to pay", ArgTypes.DOUBLE);

    private final EconomyPlugin plugin;

    public PayHytaleCommand(@Nonnull EconomyPlugin plugin) {
        super("pay", "Pay money to another player", false);
        this.plugin = plugin;
    }

    @Override
    protected void execute(@Nonnull CommandContext ctx,
                           @Nonnull Store<EntityStore> store,
                           @Nonnull Ref<EntityStore> ref,
                           @Nonnull PlayerRef playerRef,
                           @Nonnull World world) {
        String playerName = resolvePlayerName(playerRef);
        String target = targetArg.get(ctx);
        double amount = amountArg.get(ctx);

        if (amount <= 0) {
            playerRef.sendMessage(Message.raw("Amount must be positive").color(Color.RED).bold(true));
            return;
        }

        // ensure target is online / exists; allow case-insensitive match to self
        PlayerRef targetRef = null;
        try {
            if (target != null && playerName.equalsIgnoreCase(target)) {
                targetRef = playerRef;
            }
        } catch (Throwable ignored) {}
        if (targetRef == null) {
            targetRef = findOnlinePlayerByName(world, target);
        }
        if (targetRef == null) {
            playerRef.sendMessage(Message.raw("Player '" + target + "' not found or not online").color(Color.RED).bold(true));
            return;
        }
        String canonicalTarget = resolvePlayerName(targetRef);

        if (canonicalTarget.equalsIgnoreCase(playerName)) {
            playerRef.sendMessage(Message.raw("You cannot pay yourself").color(Color.RED).bold(true));
            return;
        }

        double balance = plugin.getEconomyService().getBalance(playerName);
        if (balance < amount) {
            playerRef.sendMessage(Message.raw("Insufficient funds").color(Color.RED).bold(true));
            playerRef.sendMessage(Message.raw("Your balance: " + String.format("%.2f", balance)).color(Color.YELLOW));
            return;
        }

        // Try transactional transfer if supported
        plugin.getEconomyService().transferTransactionalAsync(playerName, canonicalTarget, amount)
            .thenAccept(success -> {
                if (success) {
                    plugin.getColorLogger().transaction(playerName, canonicalTarget, amount);
                    playerRef.sendMessage(Message.raw("Sent " + String.format("%.2f", amount) + " to " + canonicalTarget).color(Color.GREEN).bold(true));
                } else {
                    playerRef.sendMessage(Message.raw("Transaction failed").color(Color.RED).bold(true));
                }
            }).exceptionally(ex -> {
                playerRef.sendMessage(Message.raw("Transaction error").color(Color.RED).bold(true));
                ex.printStackTrace();
                return null;
            });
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
        } catch (Throwable t) {}
        return playerRef.toString();
    }

    private PlayerRef findOnlinePlayerByName(World world, String name) {
        if (world == null || name == null) return null;
        try {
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

