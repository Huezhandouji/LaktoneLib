package com.zeolite;

import com.zeolite.arena.internal.ArenaServiceProvider;
import com.zeolite.internal.ModuleBootstrap;
import org.bukkit.plugin.java.JavaPlugin;

public final class ZeoliteLibPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        // 只登记插件实例，不注册监听器、不触碰任何模块
        ModuleBootstrap.install(this);
        // 登记竞技场服务的门面，实现在首次调用时才初始化
        ArenaServiceProvider.register(this);
    }

    @Override
    public void onDisable() {
        // 只清除登记；模块监听器随插件自动注销
        ModuleBootstrap.clear();
    }

}
