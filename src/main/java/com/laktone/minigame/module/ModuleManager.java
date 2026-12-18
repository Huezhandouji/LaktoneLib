package com.laktone.minigame.module;

import com.laktone.minigame.IMiniGame;
import lombok.val;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * LactoneLib 对 {@link IGameModuleManager} 的标准实现。
 * <p>添加了对 标准模块{@link GameModule} 的tick 和 对内置模块的安装支持和卸载保护。
 * <p>内置模块（游戏装配时登记的基础设施模块，登记入口在实现类上）对安装、启停与查询与普通模块无异，只是不能卸载。
 */
public class ModuleManager implements IGameModuleManager {

    private final IMiniGame game;

    // 以模块的类为key，同一个类只保留一个实例，顺序即安装顺序
    private final Map<Class<? extends IGameModule>, IGameModule> modules = new LinkedHashMap<>();

    // 经 installBuiltinModule 登记的模块的类：卸载受保护
    private final Set<Class<? extends IGameModule>> builtinModules = new HashSet<>();

    public ModuleManager(@NotNull IMiniGame game) {
        this.game = Objects.requireNonNull(game, "game");
    }

    @Override
    public void installModule(@NotNull IGameModule module) {
        Objects.requireNonNull(module, "module");
        if (modules.containsKey(module.getClass())) {
            throw new IllegalStateException("module already installed: " + module.getClass().getName());
        }
        module.install();
        modules.put(module.getClass(), module);
    }

    /**
     * 安装内置模块（框架标准模块、游戏基础设施）并登记。
     * <p>登记后的模块对查询可见，但卸载受保护
     * {@link #uninstallModule(Class)} / {@link #uninstallModule(IGameModule)} 受保护模块将抛出异常，
     * {@link #uninstallAllModules()} 将静默跳过受保护模块。
     * <p>在游戏的 onInitialize 里调用。
     */
    public void installBuiltinModule(@NotNull IGameModule module) {
        installModule(module);
        builtinModules.add(module.getClass());
    }

    @Override
    public void enableModule(@Nullable Class<? extends IGameModule> moduleClass) {
        for (val module : targets(moduleClass)) {
            module.enable(game);
        }
    }

    @Override
    public void enableAllModules() {
        for (val module : List.copyOf(modules.values())) {
            module.enable(game);
        }
    }

    @Override
    public void disableModule(@Nullable Class<? extends IGameModule> moduleClass) {
        for (val module : targets(moduleClass)) {
            module.disable(game);
        }
    }

    // 按实例精确匹配。该实例未安装时静默跳过。
    @Override
    public void disableModule(@NotNull IGameModule module) {
        Objects.requireNonNull(module, "module");
        if (installed(module)) module.disable(game);
    }

    @Override
    public void disableAllModules() {
        for (val module : List.copyOf(modules.values())) {
            module.disable(game);
        }
    }

    @Override
    public void uninstallModule(@NotNull Class<? extends IGameModule> moduleClass) {
        val module = getModuleFirst(moduleClass);
        if (module == null) {
            throw new IllegalStateException("module not installed: " + moduleClass.getName());
        }
        uninstall(module);
    }

    // 按实例精确匹配。
    @Override
    public void uninstallModule(@NotNull IGameModule module) {
        Objects.requireNonNull(module, "module");
        if (!installed(module)) {
            throw new IllegalStateException("module not installed: " + module.getClass().getName());
        }
        uninstall(module);
    }

    @Override
    public void uninstallAllModules() {
        for (val module : List.copyOf(modules.values())) {
            if (!isBuiltin(module)) uninstall(module);
        }
    }

    /**
     * 卸载全部模块，包括内置模块，管理器回到未安装任何模块的状态。
     * <p>供游戏初始化失败时回滚装配使用。异常将在最后统一抛出。
     */
    @ApiStatus.Internal
    public void uninstallAllModulesForcibly() {
        RuntimeException failure = null;
        for (val module : List.copyOf(modules.values())) {
            try {
                doUninstall(module);
            } catch (RuntimeException e) {
                failure = aggregateFailure(failure, e);
            }
        }
        builtinModules.clear();
        if (failure != null) throw failure;
    }

    @Override
    public boolean hasModule(@NotNull Class<? extends IGameModule> moduleClass) {
        return getModuleFirst(moduleClass) != null;
    }

    // 按类型匹配。传入接口或父类时，取安装顺序上第一个该类型的模块
    @Override
    public <T extends IGameModule> T getModuleFirst(@NotNull Class<T> moduleClass) {
        for (val module : modules.values()) {
            if (moduleClass.isInstance(module)) return moduleClass.cast(module);
        }
        return null;
    }

    // 按类型匹配。返回所有该类型的模块，顺序和安装顺序一致
    @Override
    public <T extends IGameModule> List<T> getAllModulesByClass(@NotNull Class<T> moduleClass) {
        val result = new ArrayList<T>();
        for (val module : modules.values()) {
            if (moduleClass.isInstance(module)) result.add(moduleClass.cast(module));
        }
        return Collections.unmodifiableList(result);
    }

    @Override
    public List<IGameModule> getAllInstalledModules() {
        return Collections.unmodifiableList(new ArrayList<>(modules.values()));
    }

    @ApiStatus.Internal
    public void tick() {
        // 拷贝一份，允许模块在tick里安装、卸载模块
        // tick不在IGameModule契约上（tick由实现处理），只驱动StandardGameModule
        for (val module : List.copyOf(modules.values())) {
            if (module instanceof GameModule standardModule && standardModule.isEnabled()) standardModule.tick(game);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void reset() {
        disableAllModules();
        enableAllModules();
    }

    // moduleClass为null时是全部已安装模块，否则是第一个该类型的模块（没有则为空）
    private List<IGameModule> targets(@Nullable Class<? extends IGameModule> moduleClass) {
        if (moduleClass == null) return List.copyOf(modules.values());
        val module = getModuleFirst(moduleClass);
        return module == null ? List.of() : List.of(module);
    }

    // 同一类只保留一个实例，登记的就是不是传入对象即为精确匹配
    private boolean installed(@NotNull IGameModule module) {
        return modules.get(module.getClass()) == module;
    }

    private boolean isBuiltin(@NotNull IGameModule module) {
        return builtinModules.contains(module.getClass());
    }

    // 常规卸载的出口：内置模块在此拦截，按类、按实例两条路径都绕不过
    private void uninstall(IGameModule module) {
        if (isBuiltin(module)) {
            throw new IllegalStateException("built-in module cannot be uninstalled: " + module.getClass().getName());
        }
        doUninstall(module);
    }

    private void doUninstall(IGameModule module) {
        // 已启用的模块先结束，保证不会跳过onDisable
        module.disable(game);
        modules.remove(module.getClass());
        module.uninstall();
    }

    // 收集并统一外抛异常
    private static RuntimeException aggregateFailure(RuntimeException failure, RuntimeException e) {
        if (failure == null) return e;
        failure.addSuppressed(e);
        return failure;
    }
}
