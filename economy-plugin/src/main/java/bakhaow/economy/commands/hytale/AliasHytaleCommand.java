package bakhaow.economy.commands.hytale;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

/**
 * Simple alias command that delegates execution to another AbstractPlayerCommand.
 */
public class AliasHytaleCommand extends AbstractPlayerCommand {

    private final AbstractPlayerCommand delegate;

    public AliasHytaleCommand(@Nonnull String name, @Nonnull AbstractPlayerCommand delegate) {
        super(name, delegate.getDescription(), false);
        this.delegate = delegate;
    }

    @Override
    protected void execute(@Nonnull CommandContext ctx,
                           @Nonnull Store<EntityStore> store,
                           @Nonnull Ref<EntityStore> ref,
                           @Nonnull PlayerRef playerRef,
                           @Nonnull World world) {
        // Forward to delegate via reflection because execute(...) is protected in AbstractPlayerCommand
        try {
            java.lang.reflect.Method m = delegate.getClass().getDeclaredMethod(
                "execute",
                CommandContext.class,
                Store.class,
                Ref.class,
                PlayerRef.class,
                World.class
            );
            m.setAccessible(true);
            m.invoke(delegate, ctx, store, ref, playerRef, world);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }
}

