package com.laktone.minigame.module;

import com.laktone.minigame.IMiniGame;

/**
 * 代表一个游戏模块。游戏模块将不受阶段流转限制存在于游戏上
 */
public interface IGameModule {

    void install();

    void enable(IMiniGame game);

    void disable(IMiniGame game);

    void uninstall();

    boolean isEnabled();

}
