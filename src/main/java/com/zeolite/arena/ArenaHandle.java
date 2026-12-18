package com.zeolite.arena;

import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * 一个已加载的竞技场世界。
 * <p>库被禁用后句柄失效：{@link #isValid()} 为 false，销毁会失败。
 */
public interface ArenaHandle {

    /** 竞技场世界。 */
    World getWorld();

    /** 竞技场是否仍然有效：已创建、未销毁、库未被禁用。任何线程都可调用。 */
    boolean isValid();

    /** 竞技场 id。 */
    UUID getId();

    /**
     * 销毁竞技场：把场内玩家传送到 fallbackLocation，然后卸载世界。
     * <p>任何线程都可调用，非主线程调用会排到下一主线程 tick。世界卸载后 future 即完成；
     * 世界目录随后在后台删除，删除失败只记日志，留给下次孤儿清扫。
     * <p>重复销毁无害。卸载失败（传送后仍有玩家在场）时竞技场保持有效，future 以 {@link IllegalStateException} 失败。
     *
     * @param fallbackLocation 场内玩家的传送目标，null 为主世界出生点
     * @return 销毁结果
     */
    CompletableFuture<Void> destroyArenaAsync(@Nullable Location fallbackLocation);
}
