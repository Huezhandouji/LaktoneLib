package com.laktone.minigame.module;

import com.laktone.minigame.IMiniGame;
import org.jetbrains.annotations.ApiStatus;

/**
 * 对 {@link IGameModule} 的默认实现。添加了重复调用判断逻辑 和 被默认的模块管理器 {@link ModuleManager} 调用的tick生命周期方法
 */
public abstract class GameModule implements IGameModule {

    private boolean enabled;

    @Override
    @ApiStatus.Internal
    public final void install() {
        onInstall();
    }

    @Override
    @ApiStatus.Internal
    public final void enable(IMiniGame game) {
        if (enabled) return;
        onEnable(game);
        this.enabled = true;
    }

    @ApiStatus.Internal
    public final void tick(IMiniGame game) {
        onTick(game);
    }

    @Override
    @ApiStatus.Internal
    public final void disable(IMiniGame game) {
        if (!enabled) return;
        onDisable(game);
        this.enabled = false;
    }

    @Override
    @ApiStatus.Internal
    public final void uninstall() {
        onUninstall();
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    public void onInstall() {}

    public void onEnable(IMiniGame game) {}

    public void onTick(IMiniGame game) {}

    public void onDisable(IMiniGame game) {}

    public void onUninstall() {}


}
