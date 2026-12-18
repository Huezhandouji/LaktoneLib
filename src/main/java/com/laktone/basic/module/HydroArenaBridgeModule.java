package com.laktone.basic.module;

import com.laktone.game.IMiniGame;
import com.laktone.game.module.GameModule;
import com.zeolite.arena.ArenaHandle;
import com.zeolite.arena.ArenaService;
import lombok.Getter;
import lombok.Setter;
import lombok.val;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * 对 ZeoliteLib 竞技场服务的封装模块，用以在小游戏中安全创建临时世界
 * <p>竞技场世界将在本模块被卸载时全部销毁，未完成的竞技场创建将在这时被取消。
 * <p>对于一个小游戏逻辑复用在多个地图世界的情况下推荐使用这个模块，外部通过注册同id的不同地图路径让内部统一处理。
 * <p>以同一id再次获取时，名册中已销毁（或创建已被取消）的竞技场会被重新创建。
 * <p>调用方也可以用 removeArena 主动把某个id移出名册，例如创建失败后重试。
 */
public class HydroArenaBridgeModule extends GameModule {

    private Plugin plugin;

    private final ArenaService arenaService;

    private final Map<String, Path> registeredWorldPaths;
    private final Map<String, CompletableFuture<ArenaHandle>> arenas;

    @Getter @Setter
    private Location fallbackLocation;

    public HydroArenaBridgeModule(@NotNull ArenaService arenaService) {
        this.arenaService = Objects.requireNonNull(arenaService);
        this.arenas = new HashMap<>();
        this.registeredWorldPaths = new HashMap<>();
        this.fallbackLocation = new Location(Bukkit.getWorlds().getFirst(), 0, 10, 0);
    }

    public void registerWorldPath(@NotNull String id, @NotNull Path path) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(path);
        registeredWorldPaths.put(id, path);
    }

    public void unregisterWorldPath(@NotNull String id) {
        Objects.requireNonNull(id);
        registeredWorldPaths.remove(id);
    }

    /**
     * 按id获取竞技场。名册中已有该id的future且未失效时直接返回它（创建中、已创建或已失败均如此），否则发起创建并登记到名册。
     * 竞技场已销毁或创建被取消的future视为失效。
     * id未注册过世界路径时返回null。
     */
    @Nullable
    public CompletableFuture<ArenaHandle> getArenaAsync(@NotNull String worldId) {
        if (!isEnabled()) throw new IllegalStateException("HydroArenaBridgeModule is disabled");
        Objects.requireNonNull(worldId);
        val path = registeredWorldPaths.get(worldId);
        if (path == null) return null;
        val existing = arenas.get(worldId);
        if (existing != null && !isGone(existing)) return existing;
        val future = arenaService.createArenaAsync(path);
        arenas.put(worldId, future);
        return future;
    }
    

    /**
     * 把该id的future移出名册并返回，名册中没有时返回null。移出后模块不再跟踪它：卸载时不会销毁它，之后的getArenaAsync会重新创建。
     * 创建失败后想重试时可以使用；若移出的是创建中或仍存活的竞技场，需要调用方自行取消或销毁。
     */
    @Nullable
    public CompletableFuture<ArenaHandle> removeArena(@NotNull String worldId) {
        Objects.requireNonNull(worldId);
        return arenas.remove(worldId);
    }

    @Override
    public void onEnable(IMiniGame game) {
        this.plugin = game.getPlugin();
    }

    @Override
    public void onUninstall() {
        for (val future : arenas.values()) {
            if (future.isCancelled()) {
                continue;
            }

            if (future.isDone()) {
                try {
                    future.get().destroyArenaAsync(fallbackLocation);
                } catch (Exception e) {
                    plugin.getLogger().severe(e.getMessage());
                }
            } else {
                future.cancel(true);
            }
        }
        this.plugin = null;
    }

    // 名册中已有的future是否已失效：创建被取消，或竞技场已销毁
    private static boolean isGone(CompletableFuture<ArenaHandle> future) {
        if (!future.isDone()) return false;
        if (future.isCompletedExceptionally()) return future.isCancelled();
        val handle = future.join();
        return handle == null || !handle.isValid();
    }

}
