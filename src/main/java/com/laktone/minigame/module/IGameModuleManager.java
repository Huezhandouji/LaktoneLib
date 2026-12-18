package com.laktone.minigame.module;

import com.laktone.minigame.IReusable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 模块管理器接口。
 */
public interface IGameModuleManager extends IReusable {

    void installModule(@NotNull IGameModule module);

    void enableModule(@Nullable Class<? extends IGameModule> moduleClass);

    void enableAllModules();

    void disableModule(@Nullable Class<? extends IGameModule> moduleClass);

    /**
     * 禁用指定实例：按实例精确匹配（不做类型查找），该实例未安装时静默跳过。
     */
    void disableModule(@NotNull IGameModule module);

    void disableAllModules();

    /**
     * 卸载第一个该类型的模块（传入接口或父类时按类型匹配）；目标是内置模块时抛 {@link IllegalStateException}。
     */
    void uninstallModule(@NotNull Class<? extends IGameModule> moduleClass);

    /**
     * 卸载指定实例：按实例精确匹配（不做类型查找），该实例未安装时抛 {@link IllegalStateException}；
     * 目标是内置模块时同样抛 {@link IllegalStateException}。
     */
    void uninstallModule(@NotNull IGameModule module);

    /**
     * 卸载全部非内置模块。
     */
    void uninstallAllModules();

    boolean hasModule(@NotNull Class<? extends IGameModule> moduleClass);

    <T extends IGameModule> T getModuleFirst(@NotNull Class<T> moduleClass);

    <T extends IGameModule> List<T> getAllModulesByClass(@NotNull Class<T> moduleClass);

    List<IGameModule> getAllInstalledModules();

    /**
     * 重置：先禁用全部模块，再按安装顺序重新启用全部模块。
     * <p>用于游戏运行中不重启游戏地重启全部模块。
     */
    @Override
    void reset();

}
