package com.zeolite.arena.internal;

import com.zeolite.arena.ArenaHandle;
import com.zeolite.internal.LazyModuleHost;
import com.zeolite.internal.ModuleBootstrap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 竞技场管理器：创建与销毁流程、存活名册、孤儿清扫，首次使用时才初始化。
 * <p>创建与销毁都分主线程步骤和异步步骤。每个步骤开头先看 result 是否已结束（调用方取消或库被禁用），
 * 已结束就回滚收尾，不再往下走。
 */
@ApiStatus.Internal
public final class ArenaManager {

    private static final int CLEANUP_ATTEMPTS = 5;

    private static final LazyModuleHost<ArenaManager> HOST = LazyModuleHost.of("arena", ArenaManager::create);

    private final Plugin plugin;
    private final ArenaFileManager fileManager;
    private final NamespacedKey arenaIdKey;

    // 存活的竞技场
    private final Map<UUID, LiveArena> arenas = new ConcurrentHashMap<>();

    // 库禁用后为 true：本代次已关闭，拒绝新操作
    private volatile boolean closed;

    private ArenaManager(final Plugin plugin, final Path worldsDir) {
        this.plugin = plugin;
        this.fileManager = new ArenaFileManager(worldsDir);
        this.arenaIdKey = new NamespacedKey(plugin, "arena_id");
    }

    public static ArenaManager get() {
        return HOST.get();
    }

    private static ArenaManager create() {
        final Plugin plugin = ModuleBootstrap.plugin();
        final ArenaManager manager = new ArenaManager(plugin, Bukkit.getWorldContainer().toPath());
        manager.scheduleOrphanSweep();
        ModuleBootstrap.onClose(manager::close);
        return manager;
    }

    public boolean isArenaWorld(@NotNull final World world) {
        Objects.requireNonNull(world, "world");
        return world.getPersistentDataContainer().has(arenaIdKey, PersistentDataType.STRING);
    }

    // ===== 创建 =====

    /** 创建的第一步（主线程）：模板校验与拷贝交给异步线程，拷完再回主线程加载。 */
    void beginCreate(final Path worldFileDir, final UUID id, final String worldName,
                     final CompletableFuture<ArenaHandle> result) {
        scheduleAsync(() -> copyTemplate(worldFileDir, id, worldName, result));
    }

    /** 异步步骤：校验模板并拷贝到世界目录。 */
    private void copyTemplate(final Path worldFileDir, final UUID id, final String worldName,
                              final CompletableFuture<ArenaHandle> result) {
        // 开始前已被取消或库已禁用：什么都不做
        if (result.isDone()) {
            return;
        }
        try {
            ArenaFileManager.validateTemplate(worldFileDir);
            fileManager.copyTemplate(worldFileDir, worldName);
        } catch (final Throwable t) {
            result.completeExceptionally(t);
            // 拷贝中途失败，清掉半成品
            deleteWorldWithRetries(worldName);
            return;
        }
        // 拷贝期间被取消或库已禁用：就地清理，不经调度器（库禁用后调度会抛异常）
        if (result.isDone()) {
            deleteWorldWithRetries(worldName);
            return;
        }
        try {
            scheduleSync(() -> loadStep(id, worldName, result));
        } catch (final IllegalPluginAccessException e) {
            // 库在拷贝期间被禁用，回主线程的调度被拒
            result.completeExceptionally(e);
            deleteWorldWithRetries(worldName);
        }
    }

    /** 主线程步骤：加载世界，成功则登记名册并提交；已取消、已禁用或加载失败都回滚。 */
    private void loadStep(final UUID id, final String worldName, final CompletableFuture<ArenaHandle> result) {
        // 排队期间被取消或库已禁用
        if (result.isDone()) {
            scheduleCleanup(worldName);
            return;
        }

        World world = null;
        try {
            world = plugin.getServer().createWorld(new WorldCreator(worldName));
            if (world == null) {
                throw new IllegalStateException("createWorld returned null for: " + worldName);
            }

            // 加载期间被取消时 createWorld 无法中止，做完再卸载
            if (!result.isDone()) {
                world.getPersistentDataContainer().set(arenaIdKey, PersistentDataType.STRING, id.toString());
                final LiveArena arena = new LiveArena(this, id, world);
                arenas.put(id, arena); // 先登记，句柄可见时 isValid 为 true
                if (result.complete(arena)) {
                    return; // 提交点：与取消只有一方成功
                }
                arenas.remove(id, arena);
            }
        } catch (final Throwable t) {
            result.completeExceptionally(t);
        }
        rollback(world, worldName);
    }

    /** 主线程：卸载没提交的世界并清掉目录；卸载失败时保留目录。 */
    private void rollback(@Nullable final World world, final String worldName) {
        if (world == null || plugin.getServer().unloadWorld(world, false)) {
            scheduleCleanup(worldName);
        } else {
            plugin.getLogger().severe("Failed to unload rolled-back arena world, keeping its files: " + worldName);
        }
    }

    // ===== 销毁 =====

    /** 销毁竞技场：主线程上立即执行，其他线程排到下一 tick。本代次已关闭时直接失败。 */
    public CompletableFuture<Void> destroyArena(final LiveArena arena, @Nullable final Location fallbackLocation) {
        if (closed) {
            return CompletableFuture.failedFuture(new IllegalStateException(ArenaTasks.DISABLED_MESSAGE));
        }
        final CompletableFuture<Void> result = ArenaTasks.inFlight();
        ArenaTasks.onMainThread(plugin, result,
            future -> destroyArenaOnMainThread(arena, fallbackLocation, future));
        return result;
    }

    /** 主线程步骤：移出名册、传送玩家、卸载世界。卸载失败则把竞技场放回名册，它仍然有效。 */
    private void destroyArenaOnMainThread(final LiveArena arena, @Nullable final Location fallbackLocation,
                                          final CompletableFuture<Void> result) {
        // 排队期间被取消或库已禁用
        if (result.isDone()) {
            return;
        }

        // 名册里没有：已经销毁过，重复销毁无害
        if (!arenas.remove(arena.getId(), arena)) {
            result.complete(null);
            return;
        }

        final World world = arena.getWorld();

        // fallback 为 null 时送回主世界出生点
        final Location fallback = fallbackLocation != null
            ? fallbackLocation
            : Bukkit.getWorlds().getFirst().getSpawnLocation();
        for (final Player player : world.getPlayers()) {
            player.teleport(fallback);
        }

        if (!plugin.getServer().unloadWorld(world, false)) {
            // 卸载失败：不删世界目录，把竞技场放回名册，它在这种情况下仍然有效
            arenas.put(arena.getId(), arena);
            result.completeExceptionally(new IllegalStateException("Arena destroy failed: " + arena.getId() + ". " +
                "There still exists players in the arena, despite having made attempts to teleport."));
            return;
        }

        // 世界已卸载，销毁即完成；目录留给后台删除
        final String worldName = ArenaFileManager.worldNameOf(arena.getId().toString());
        ArenaTasks.releaseWorldName(worldName);
        result.complete(null);
        scheduleCleanup(worldName);
    }

    /** 竞技场是否仍在名册中（{@link LiveArena#isValid()} 的后端）。 */
    boolean isLive(final UUID id) {
        return !closed && arenas.containsKey(id);
    }

    // ===== 生命周期 =====

    /** 关闭钩子：本代次结束，之后拒绝新操作。名册不清空，旧句柄才能如实报告失效。在途 future 由门面的钩子统一失败。 */
    private void close() {
        closed = true;
    }

    /** 清一次孤儿目录：异步执行，只删占用集之外的名字。 */
    private void scheduleOrphanSweep() {
        scheduleAsync(this::sweepOrphans);
    }

    private void sweepOrphans() {
        final List<String> orphans;
        try {
            orphans = fileManager.findOrphanNames(ArenaTasks.getOccupiedWorldNames());
        } catch (final IOException e) {
            plugin.getLogger().warning("Orphan arena file cleanup failed: " + e);
            return;
        }
        for (final String orphan : orphans) {
            try {
                fileManager.deleteWorld(orphan);
            } catch (final IOException e) {
                // 单个目录失败不影响其余
                plugin.getLogger().warning("Failed to clean up orphan arena world '" + orphan + "': " + e);
            }
        }
    }

    // ===== 调度与清理 =====

    private void scheduleSync(final Runnable task) {
        plugin.getServer().getScheduler().runTask(plugin, task);
    }

    private void scheduleAsync(final Runnable task) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, task);
    }

    /** 后台删除世界目录。库已禁用时调度不了，目录留给下一代次的孤儿清扫。 */
    private void scheduleCleanup(final String worldName) {
        try {
            scheduleAsync(() -> deleteWorldWithRetries(worldName));
        } catch (final IllegalPluginAccessException e) {
            // 库已禁用，无法调度
        }
    }

    /** 在当前线程删除世界目录，失败时退避重试几次。供异步步骤自行收尾，不经调度器。 */
    private void deleteWorldWithRetries(final String worldName) {
        for (int attempt = 1; ; attempt++) {
            try {
                fileManager.deleteWorld(worldName);
                return;
            } catch (final IOException e) {
                if (attempt >= CLEANUP_ATTEMPTS) {
                    plugin.getLogger().warning("Failed to clean up the orphan world directory '" + worldName + "' :" + e);
                    return;
                }
                try {
                    // Windows 下刚写入的目录可能被暂时占用
                    Thread.sleep(100L * attempt);
                } catch (final InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    plugin.getLogger().warning("Interrupted while cleaning up the orphan world directory '" + worldName + "'");
                    return;
                }
            }
        }
    }
}
