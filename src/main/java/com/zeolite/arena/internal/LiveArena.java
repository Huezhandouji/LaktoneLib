package com.zeolite.arena.internal;

import com.zeolite.arena.ArenaHandle;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** {@link ArenaHandle} 的实现，持有创建它的管理器。 */
@ApiStatus.Internal
public final class LiveArena implements ArenaHandle {

    private final ArenaManager manager;
    private final UUID id;
    private final World world;

    LiveArena(final ArenaManager manager, final UUID id, final World world) {
        this.manager = manager;
        this.id = id;
        this.world = world;
    }

    @Override
    public World getWorld() {
        return world;
    }

    @Override
    public boolean isValid() {
        return manager.isLive(id);
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public CompletableFuture<Void> destroyArenaAsync(@Nullable final Location fallbackLocation) {
        return manager.destroyArena(this, fallbackLocation);
    }
}
