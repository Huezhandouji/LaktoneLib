package com.laktone.minigame;

import com.laktone.minigame.stage.IGameStageManager;
import com.laktone.minigame.module.IGameModuleManager;
import org.bukkit.plugin.Plugin;

/**
 * 代表一个小游戏
 * <p>对外只暴露模块管理器、阶段管理器与 launch / terminate 等公共入口。核心生命周期
 * （init/start/tick/end）由实现类私有持有，阶段与模块等下属构件无法触达。
 */
@SuppressWarnings("unused")
public interface IMiniGame {

    /**
     * 模块管理器。仅 {@link State#RUNNING} 时非 null，PENDING / TERMINATED 时为 null。
     * <p>返回的是游戏持有的管理器实例本身。
     */
    IGameModuleManager getModuleManager();

    /**
     * 阶段管理器。仅 {@link State#RUNNING} 时非 null，PENDING / TERMINATED 时为 null。
     * <p>返回的是游戏持有的管理器实例本身。
     */
    IGameStageManager getStageManager();

    /**
     * 游戏依赖的插件实例。仅 {@link State#RUNNING} 时非 null，PENDING / TERMINATED 时为 null。
     */
    Plugin getPlugin();

    void launch();

    void terminate();

    State getState();

    public enum State {
        PENDING,
        RUNNING,
        TERMINATED
    }

}
