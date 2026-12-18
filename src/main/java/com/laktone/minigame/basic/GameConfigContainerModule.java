package com.laktone.minigame.basic;

import com.laktone.minigame.module.GameModule;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;

/**
 * 每局游戏配置的容器。适用于每局游戏使用相同逻辑但不同配置或地图的小游戏。
 * @param <T> 配置对象类型
 */
public class GameConfigContainerModule<T> extends GameModule {

    @Getter
    private final T config;

    public GameConfigContainerModule(@NotNull T config) {
        this.config = config;
    }

}
