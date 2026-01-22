package bakhaow.economy.commands.hytale;

import bakhaow.economy.EconomyPlugin;
import bakhaow.economy.service.EconomyService;
import bakhaow.economy.model.Account;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.awt.Color;
import java.util.List;
import java.util.stream.Collectors;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;

public class BaltopHytaleCommand extends AbstractPlayerCommand {

    private final EconomyPlugin plugin;
    protected final OptionalArg<String> pageArg =
        this.withOptionalArg("page", "Page number", ArgTypes.STRING);

    public BaltopHytaleCommand(@Nonnull EconomyPlugin plugin) {
        super("baltop", "Top balances", false);
        this.plugin = plugin;
    }

    @Override
    protected void execute(@Nonnull CommandContext ctx,
                           @Nonnull Store<EntityStore> store,
                           @Nonnull Ref<EntityStore> ref,
                           @Nonnull PlayerRef playerRef,
                           @Nonnull World world) {
        EconomyService svc = plugin.getEconomyService();
        String pageStr = pageArg.get(ctx);
        final int pageRequested = (pageStr == null) ? 1 : Math.max(1, Integer.parseInt(pageStr));
        final int pageSize = plugin.getBaltopPageSize();

        svc.loadAllAccountsAsync().thenAccept(list -> {
            List<Account> sortedAll = list.stream()
                    .sorted((a, b) -> Double.compare(b.getBalance(), a.getBalance()))
                    .collect(Collectors.toList());

            int total = sortedAll.size();
            int totalPages = Math.max(1, (int) Math.ceil((double) total / pageSize));
            int page = Math.min(pageRequested, totalPages);
            int from = (page - 1) * pageSize;
            int to = Math.min(from + pageSize, total);
            List<Account> pageList = sortedAll.subList(Math.min(from, total), Math.min(to, total));

            playerRef.sendMessage(Message.raw("=== Top " + pageSize + " Richest (Page " + page + "/" + totalPages + ") ===").color(plugin.getBaltopHighlightColor()).bold(true));
            String viewerName = plugin.resolvePlayerName(playerRef);
            for (int i = 0; i < pageList.size(); i++) {
                Account a = pageList.get(i);
                int rank = from + i + 1;
                if (a.getOwner().equalsIgnoreCase(viewerName)) {
                    playerRef.sendMessage(Message.raw(rank + ". " + a.getOwner() + " - $" + String.format("%.2f", a.getBalance())).color(plugin.getBaltopHighlightColor()));
                } else {
                    playerRef.sendMessage(Message.raw(rank + ". " + a.getOwner() + " - $" + String.format("%.2f", a.getBalance())));
                }
            }
            // if viewer not on this page, show their rank and page
            int viewerRank = -1;
            for (int i = 0; i < sortedAll.size(); i++) {
                if (sortedAll.get(i).getOwner().equalsIgnoreCase(viewerName)) { viewerRank = i + 1; break; }
            }
            if (viewerRank != -1) {
                int viewerPage = Math.max(1, (int) Math.ceil((double) viewerRank / pageSize));
                if (viewerPage != page) {
                    playerRef.sendMessage(Message.raw("Your rank: #" + viewerRank + " (Page " + viewerPage + ")").color(plugin.getBaltopHighlightColor()).bold(true));
                }
            }
        }).exceptionally(ex -> {
            playerRef.sendMessage(Message.raw("Failed to load balances").color(Color.RED).bold(true));
            return null;
        });
    }
}

