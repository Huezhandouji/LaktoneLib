package com.zeolite.arena.internal;

import com.zeolite.internal.ModuleBootstrap;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.ApiStatus;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 竞技场模块的跨代次状态与主线程执行入口。
 * <p>在途 future 与占用的世界名不随 install 代次重建。库禁用时 {@link #failInFlight()} 把未完成的 future 统一失败：
 * 平台会静默丢弃排队中的任务，它们等的那一步不会再执行。
 */
@ApiStatus.Internal
final class ArenaTasks {

    static final String DISABLED_MESSAGE = "LaktoneLib arena module is disabled";

    private static final Set<CompletableFuture<?>> IN_FLIGHT = ConcurrentHashMap.newKeySet();

    // 创建中与仍存活的竞技场世界名，孤儿清扫不删
    private static final Set<String> OCCUPIED_WORLD_NAMES = ConcurrentHashMap.newKeySet();

    private ArenaTasks() {
    }

    /** 创建一个在途 future，完成时自动移出在途集。 */
    static <T> CompletableFuture<T> inFlight() {
        final CompletableFuture<T> result = new CompletableFuture<>();
        IN_FLIGHT.add(result);
        result.whenComplete((value, error) -> IN_FLIGHT.remove(result));
        return result;
    }

    /**
     * 把一步操作交给主线程：调用线程是主线程时立即执行，否则排到下一主线程 tick。
     * <p>step 负责完成 result；库未启用、调度被拒或 step 抛异常时由这里完成，保证 result 必定完成。
     */
    static <T> void onMainThread(final Plugin plugin, final CompletableFuture<T> result,
                                 final Consumer<CompletableFuture<T>> step) {
        if (!ModuleBootstrap.isReady()) {
            result.completeExceptionally(new IllegalStateException("LaktoneLib is not enabled"));
            return;
        }
        try {
            if (Bukkit.isPrimaryThread()) {
                run(step, result);
            } else {
                plugin.getServer().getScheduler().runTask(plugin, () -> run(step, result));
            }
        } catch (final Throwable t) {
            // 就绪检查之后库被禁用：调度抛 IllegalPluginAccessException
            result.completeExceptionally(t);
        }
    }

    private static <T> void run(final Consumer<CompletableFuture<T>> step, final CompletableFuture<T> result) {
        try {
            step.accept(result);
        } catch (final Throwable t) {
            result.completeExceptionally(t);
        }
    }

    /** 关闭钩子：库禁用时把未完成的在途 future 全部失败。 */
    static void failInFlight() {
        final IllegalStateException disabled = new IllegalStateException(DISABLED_MESSAGE);
        for (final CompletableFuture<?> result : IN_FLIGHT) {
            result.completeExceptionally(disabled);
        }
    }

    /** 占住世界名：创建中与仍存活的竞技场都占用，孤儿清扫不会删它的目录。 */
    static void occupyWorldName(final String worldName) {
        OCCUPIED_WORLD_NAMES.add(worldName);
    }

    static void releaseWorldName(final String worldName) {
        OCCUPIED_WORLD_NAMES.remove(worldName);
    }

    static Set<String> getOccupiedWorldNames() {
        return OCCUPIED_WORLD_NAMES;
    }
}
