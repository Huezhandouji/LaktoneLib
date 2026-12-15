package com.laktone.basic.module;

import com.hydroarena.api.ArenaHandle;
import com.hydroarena.api.ArenaService;
import com.laktone.game.IMiniGame;
import com.laktone.game.module.GameModule;
import lombok.Getter;
import lombok.Setter;
import lombok.val;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * 对 HydroArenaAPI 的封装模块，用以在小游戏中安全创建临时世界
 * <p>竞技场世界将在本模块被卸载时全部销毁，未完成的竞技场创建将在这时被取消。
 * <p>对于一个小游戏逻辑复用在多个地图世界的情况下推荐使用这个模块，外部通过注册同id的不同地图路径让内部统一处理。
 */
public class HydroArenaBridgeModule extends GameModule {

    private Plugin plugin;

    private final ArenaService arenaService;

    private final Map<String, Path> registeredWorldPaths;
    private final List<CompletableFuture<ArenaHandle>> arenas;

    @Getter @Setter
    private Location fallbackLocation;

    public HydroArenaBridgeModule(@NotNull ArenaService arenaService) {
        this.arenaService = Objects.requireNonNull(arenaService);
        this.arenas = new ArrayList<>();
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

    public CompletableFuture<ArenaHandle> createArenaAsync(@NotNull String worldId) {
        if (!isEnabled()) throw new IllegalStateException("HydroArenaBridgeModule is disabled");
        Objects.requireNonNull(worldId);
        val future = arenaService.createArenaAsync(registeredWorldPaths.get(worldId));
        arenas.add(future);
        return future;
    }

    @Override
    public void onEnable(IMiniGame game) {
        this.plugin = game.getPlugin();
    }

    @Override
    public void onUninstall() {
        for (val future : arenas) {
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

}
