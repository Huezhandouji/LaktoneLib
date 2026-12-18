package com.laktone.arena;

import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

/**
 * 临时竞技场世界服务，经 {@code Bukkit.getServicesManager().load(ArenaService.class)} 获取。
 * <p>返回的 future 必定完成：成功、调用方取消，或以异常失败，不会悬挂。
 * 失败时模板或文件问题是 {@link IOException}，世界加载失败与库被禁用是 {@link IllegalStateException}。
 */
public interface ArenaService {

    /**
     * 异步创建竞技场：把模板世界目录拷贝成一个新世界并加载。
     * <p>任何线程都可调用。创建过程中可取消返回的 future，提交后取消无效。
     * 成功时在主线程完成，回调里可直接使用世界。
     *
     * @param worldFileDir 模板世界目录，须含 level.dat
     * @return 新建的竞技场
     */
    CompletableFuture<ArenaHandle> createArenaAsync(@NotNull Path worldFileDir);

    /**
     * 判断一个世界是否为竞技场世界。只能在主线程调用。
     *
     * @param world 世界
     * @return 是竞技场世界返回 true
     */
    boolean isArenaWorld(@NotNull World world);
}
