package bakhaow.economy.commands.hytale;

import bakhaow.economy.EconomyPlugin;
import bakhaow.vault.api.TransactionalStorage;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.awt.Color;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.CompletionException;

public class MigrateStorageCommand extends AbstractPlayerCommand {

    private final EconomyPlugin plugin;

    public MigrateStorageCommand(@Nonnull EconomyPlugin plugin) {
        super("eco-migrate", "Migrate storage schema (key -> item_key)", false);
        this.plugin = plugin;
    }

    @Override
    protected void execute(@Nonnull CommandContext ctx,
                           @Nonnull Store<EntityStore> store,
                           @Nonnull Ref<EntityStore> ref,
                           @Nonnull PlayerRef playerRef,
                           @Nonnull World world) {
        // basic op check
        try {
            java.lang.reflect.Method m = playerRef.getClass().getMethod("isOp");
            Object r = m.invoke(playerRef);
            if (r instanceof Boolean && !(Boolean) r) {
                playerRef.sendMessage(Message.raw("You must be OP to run this").color(Color.RED));
                return;
            }
        } catch (Throwable ignored) {
            // continue - best effort
        }

        var storage = plugin.getEconomyService() != null ? plugin.getEconomyService() : null;
        // get underlying storage from Vault API
        var vault = bakhaow.vault.api.VaultAPI.getInstance();
        if (vault == null) {
            playerRef.sendMessage(Message.raw("Vault API not available").color(Color.RED));
            return;
        }
        var sp = vault.getStorage("economy");
        if (!(sp instanceof TransactionalStorage)) {
            playerRef.sendMessage(Message.raw("Storage does not support transactional migration").color(Color.RED));
            return;
        }

        TransactionalStorage ts = (TransactionalStorage) sp;
        // try to read optional "confirm" arg from ctx (best-effort)
        String confirm = null;
        try {
            java.lang.reflect.Method getArg = ctx.getClass().getMethod("getArg", String.class);
            Object res = getArg.invoke(ctx, "confirm");
            if (res != null) confirm = res.toString();
        } catch (Throwable ignored) {}

        if (confirm != null && "confirm".equalsIgnoreCase(confirm)) {
            playerRef.sendMessage(Message.raw("Starting storage migration...").color(Color.YELLOW));
            ts.executeTransaction(conn -> {
                try {
                    // check if column KEY exists
                    PreparedStatement chk = conn.prepareStatement(
                        "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME='STORAGE' AND COLUMN_NAME='KEY'");
                    try (ResultSet rs = chk.executeQuery()) {
                        if (rs.next() && rs.getInt(1) == 0) {
                            // nothing to do
                            return "no-op";
                        }
                    }

                    // perform migration
                    try (PreparedStatement st1 = conn.prepareStatement(
                            "CREATE TABLE IF NOT EXISTS storage_new (collection VARCHAR(255), item_key VARCHAR(255), data CLOB, PRIMARY KEY (collection, item_key))")) {
                        st1.executeUpdate();
                    }
                    try (PreparedStatement st2 = conn.prepareStatement(
                            "INSERT INTO storage_new (collection, item_key, data) SELECT collection, \"KEY\", data FROM storage")) {
                        st2.executeUpdate();
                    }
                    try (PreparedStatement st3 = conn.prepareStatement("DROP TABLE IF EXISTS storage")) {
                        st3.executeUpdate();
                    }
                    try (PreparedStatement st4 = conn.prepareStatement("ALTER TABLE storage_new RENAME TO storage")) {
                        st4.executeUpdate();
                    }
                    return "migrated";
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }).thenAccept(res -> {
                if ("no-op".equals(res)) {
                    playerRef.sendMessage(Message.raw("No migration needed").color(Color.GREEN));
                } else {
                    playerRef.sendMessage(Message.raw("Migration completed").color(Color.GREEN));
                }
            }).exceptionally(ex -> {
                playerRef.sendMessage(Message.raw("Migration failed: " + ex.getMessage()).color(Color.RED));
                return null;
            });
            return;
        }

        // Dry-run: count rows to migrate
        playerRef.sendMessage(Message.raw("Dry-run: calculating rows to migrate...").color(Color.YELLOW));
        ts.executeTransaction(conn -> {
            try {
                PreparedStatement chk = conn.prepareStatement(
                    "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME='STORAGE' AND COLUMN_NAME='KEY'");
                try (ResultSet rs = chk.executeQuery()) {
                    if (rs.next() && rs.getInt(1) == 0) {
                        return "no-op";
                    }
                }
                try (PreparedStatement count = conn.prepareStatement("SELECT COUNT(*) FROM storage");
                     ResultSet cr = count.executeQuery()) {
                    if (cr.next()) {
                        long total = cr.getLong(1);
                        return "count:" + total;
                    }
                    return "count:0";
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }).thenAccept(res -> {
            if ("no-op".equals(res)) {
                playerRef.sendMessage(Message.raw("No migration needed").color(Color.GREEN));
            } else if (res != null && res.toString().startsWith("count:")) {
                String[] parts = res.toString().split(":",2);
                long n = 0;
                try { n = Long.parseLong(parts[1]); } catch (Throwable ignored) {}
                playerRef.sendMessage(Message.raw("Dry-run: would migrate " + n + " rows. Run '/eco-migrate confirm' to execute.").color(Color.YELLOW));
            } else {
                playerRef.sendMessage(Message.raw("Dry-run unknown result: " + res).color(Color.RED));
            }
        }).exceptionally(ex -> {
            playerRef.sendMessage(Message.raw("Dry-run failed: " + ex.getMessage()).color(Color.RED));
            return null;
        });
    }
}

