package com.laktone;

import com.laktone.arena.internal.ArenaServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

public final class LaktonePlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        ModuleBootstrap.install(this);
        ArenaServiceProvider.register(this);
    }

    @Override
    public void onDisable() {
        ModuleBootstrap.clear();
    }

}
