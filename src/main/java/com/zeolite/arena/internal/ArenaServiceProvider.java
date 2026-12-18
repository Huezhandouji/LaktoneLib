package com.zeolite.arena.internal;

import com.zeolite.arena.ArenaHandle;
import com.zeolite.arena.ArenaService;
import com.zeolite.internal.ModuleBootstrap;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * 登记进 Bukkit 服务管理器的门面：本身无状态，实现 {@link ArenaManager} 在首次调用时才初始化。
 * <p>平台要求服务在 onEnable 就登记好，供消费者在各自的 onEnable 里取用。
 */
@ApiStatus.Internal
public final class ArenaServiceProvider implements ArenaService {

    private final Plugin plugin;

    private ArenaServiceProvider(final Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * 登记 Bukkit 服务与关闭钩子，仅 {@code onEnable} 调用。
     * <p>服务由平台在 onDisable 之后自动注销，不需要手动注销。
     */
    public static void register(final Plugin plugin) {
        final ArenaServiceProvider provider = new ArenaServiceProvider(plugin);
        plugin.getServer().getServicesManager().register(ArenaService.class, provider, plugin, ServicePriority.Normal);
        // 模块尚未初始化时也可能有在途 future，所以关闭钩子挂在门面上而不是管理器上
        ModuleBootstrap.onClose(ArenaTasks::failInFlight);
    }

    @Override
    public CompletableFuture<ArenaHandle> createArenaAsync(@NotNull final Path worldFileDir) {
        Objects.requireNonNull(worldFileDir, "worldFileDir");

        final UUID id = UUID.randomUUID();
        final String worldName = ArenaFileManager.worldNameOf(id.toString());
        final CompletableFuture<ArenaHandle> result = ArenaTasks.inFlight();
        // 创建失败或被取消时释放占用；成功后占用保持到竞技场销毁
        result.whenComplete((handle, error) -> {
            if (error != null) {
                ArenaTasks.releaseWorldName(worldName);
            }
        });
        ArenaTasks.occupyWorldName(worldName);
        // 懒初始化在这一步落到主线程
        ArenaTasks.onMainThread(plugin, result,
            future -> ArenaManager.get().beginCreate(worldFileDir, id, worldName, future));
        return result;
    }

    @Override
    public boolean isArenaWorld(@NotNull final World world) {
        Objects.requireNonNull(world, "world");
        // LazyModuleHost.get() 自带主线程断言与就绪检查
        return ArenaManager.get().isArenaWorld(world);
    }
}
