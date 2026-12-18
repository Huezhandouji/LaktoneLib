package com.laktone.probe;

import com.laktone.arena.ArenaHandle;
import com.laktone.arena.ArenaService;
import com.laktone.minigame.IMiniGame;
import com.laktone.minigame.MiniGame;
import com.laktone.minigame.basic.ArenaBridgeModule;
import com.laktone.minigame.stage.IStageTask;
import com.laktone.minigame.stage.StageTaskRunner;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * 竞技场模块的探针。设置环境变量 PROBE_SCENARIO 后随服务器启动自动跑一遍场景，跑完关服，结果看日志里的 [probe] 行。
 * <p>场景：{@code all} = S1 到 S6；{@code s5} = 只跑 S5（拷贝进行中禁用库）。不设置时不做任何事。
 */
public final class LakArenaProbe extends JavaPlugin {

    private static final String PREFIX = "zeolite_arena_";
    private static final Path FAT_TEMPLATE = Path.of("probe-fat-template");

    private ArenaService service;

    @Override
    public void onEnable() {
        final String scenario = System.getenv("PROBE_SCENARIO");
        if (scenario == null || scenario.isBlank()) {
            log("PROBE_SCENARIO not set, nothing to do");
            return;
        }
        later(60L, () -> start(scenario));
        // 看门狗：场景卡住时 30 分钟后强制关服
        later(20L * 60 * 30, () -> {
            log("WATCHDOG timeout");
            getServer().shutdown();
        });
    }

    private void start(final String scenario) {
        service = arenaService();
        log("S1-BEGIN scenario=" + scenario + " service=" + service);
        // S1：这 40 tick 里没人用竞技场，日志中不应出现 arena 模块的初始化行
        later(40L, () -> {
            log("S1-END arenaDirs=" + arenaDirs());
            if (scenario.equals("s5")) {
                makeFatTemplateThen(this::s5);
            } else {
                s2();
            }
        });
    }

    // 主线程首次使用：创建、查询、销毁、重复销毁
    private void s2() {
        service.createArenaAsync(Path.of("world")).whenComplete((handle, error) -> {
            log("S2 create thread=" + thread() + " error=" + error);
            if (handle == null) {
                s3();
                return;
            }
            final String worldName = handle.getWorld().getName();
            log("S2 world=" + worldName + " valid=" + handle.isValid()
                + " isArenaWorld=" + service.isArenaWorld(handle.getWorld()) + " arenaDirs=" + arenaDirs());
            handle.destroyArenaAsync(null).whenComplete((v, e) -> {
                log("S2 destroy thread=" + thread() + " error=" + e + " valid=" + handle.isValid()
                    + " stillLoaded=" + (getServer().getWorld(worldName) != null));
                handle.destroyArenaAsync(null).whenComplete((v2, e2) -> {
                    log("S2 destroy-again error=" + e2);
                    later(60L, () -> {
                        log("S2 arenaDirs-after-destroy=" + arenaDirs());
                        s3();
                    });
                });
            });
        });
    }

    // 创建后立即取消：不应产生任何副作用
    private void s3() {
        final CompletableFuture<ArenaHandle> future = service.createArenaAsync(Path.of("world"));
        final boolean cancelReturned = future.cancel(false);
        log("S3 cancel-returned=" + cancelReturned + " isCancelled=" + future.isCancelled());
        later(60L, () -> {
            log("S3 arenaDirs-after-cancel=" + arenaDirs());
            s6();
        });
    }

    // 禁用再启用：旧句柄失效，新代次的首次使用来自异步线程
    private void s4() {
        service.createArenaAsync(Path.of("world")).whenComplete((handle, error) -> {
            log("S4 created error=" + error);
            final Plugin laktone = getServer().getPluginManager().getPlugin("LaktoneLib");
            getServer().getPluginManager().disablePlugin(laktone);
            log("S4 after-disable valid=" + handle.isValid()
                + " stillLoaded=" + (getServer().getWorld(handle.getWorld().getName()) != null)
                + " service=" + arenaService());
            handle.destroyArenaAsync(null).whenComplete((v, e) -> {
                log("S4 destroy-after-disable thread=" + thread() + " error=" + e);
                getServer().getPluginManager().enablePlugin(laktone);
                service = arenaService();
                log("S4 re-enabled service=" + service);
                getServer().getScheduler().runTaskAsynchronously(this, () -> {
                    log("S4 async-call thread=" + thread());
                    service.createArenaAsync(Path.of("world")).whenComplete((h2, e2) -> {
                        log("S4 async-create thread=" + thread() + " error=" + e2);
                        if (h2 == null) {
                            finish();
                            return;
                        }
                        h2.destroyArenaAsync(null).whenComplete((v2, e3) -> {
                            log("S4 async-destroy error=" + e3);
                            later(60L, () -> {
                                log("S4 arenaDirs=" + arenaDirs() + " loadedArenaWorlds=" + loadedArenaWorlds());
                                makeFatTemplateThen(this::s5);
                            });
                        });
                    });
                });
            });
        });
    }

    // 拷贝进行中禁用库：future 应失败而不悬挂，半成品目录被就地清掉；重新启用后可正常创建
    private void s5() {
        final CompletableFuture<ArenaHandle> future = service.createArenaAsync(FAT_TEMPLATE);
        future.whenComplete((handle, error) -> log("S5 future thread=" + thread() + " error=" + error));
        log("S5 create issued");
        final Plugin laktone = getServer().getPluginManager().getPlugin("LaktoneLib");
        later(12L, () -> {
            log("S5 before-disable done=" + future.isDone() + " arenaDirs=" + arenaDirs());
            getServer().getPluginManager().disablePlugin(laktone);
        });
        later(212L, () -> {
            log("S5 after-disable arenaDirs=" + arenaDirs());
            getServer().getPluginManager().enablePlugin(laktone);
            service = arenaService();
            service.createArenaAsync(FAT_TEMPLATE).whenComplete((handle, error) -> {
                log("S5 recreate-after-enable thread=" + thread() + " error=" + error);
                if (handle == null) {
                    finish();
                    return;
                }
                handle.destroyArenaAsync(null).whenComplete((v, e) -> {
                    log("S5 destroy error=" + e);
                    later(100L, () -> {
                        log("S5 arenaDirs-final=" + arenaDirs() + " loadedArenaWorlds=" + loadedArenaWorlds());
                        finish();
                    });
                });
            });
        });
    }

    // 桥接模块：小游戏里经 ArenaBridgeModule 创建竞技场，卸载模块时世界随之销毁。
    // 须在 S4/S5 的禁用场景之前跑：插件被禁用后其 jar 句柄会被关闭，此后再首次加载库里的新类
    // 会得到 zip file closed（实测）；本场景启动 MiniGame 需要加载一批首次使用的类
    private void s6() {
        // 单阶段游戏，400 tick 后自然结束，留足场景用时
        final IStageTask stageTask = new IStageTask() {
            private int ticks;

            @Override
            public boolean tick(IMiniGame game) {
                return ++ticks >= 400;
            }
        };
        final MiniGame game = MiniGame.builder(this)
            .stages(() -> Map.of(0, new StageTaskRunner(stageTask)))
            .onInitialize(g -> g.moduleManager().installModule(new ArenaBridgeModule(service)))
            .build();
        game.launch();
        log("S6 launched state=" + game.getState());
        later(40L, () -> {
            final ArenaBridgeModule bridge = game.moduleManager().getModuleFirst(ArenaBridgeModule.class);
            log("S6 modules=" + game.moduleManager().getAllInstalledModules().stream()
                .map(module -> module.getClass().getSimpleName()).toList() + " bridgeEnabled=" + bridge.isEnabled());
            bridge.registerWorldPath("w", Path.of("world"));
            final CompletableFuture<ArenaHandle> first = bridge.getArenaAsync("w");
            first.whenComplete((handle, error) -> {
                log("S6 arena error=" + error + " valid=" + (handle != null && handle.isValid())
                    + " isArenaWorld=" + (handle != null && service.isArenaWorld(handle.getWorld())));
                if (handle == null) {
                    finish();
                    return;
                }
                // 同 id 再取应拿到同一个 future，不重复创建
                log("S6 reuse-same-future=" + (bridge.getArenaAsync("w") == first));
                final String worldName = handle.getWorld().getName();
                later(20L, () -> {
                    game.moduleManager().uninstallModule(ArenaBridgeModule.class);
                    log("S6 uninstalled");
                    later(60L, () -> {
                        log("S6 after-uninstall stillLoaded=" + (getServer().getWorld(worldName) != null)
                            + " valid=" + handle.isValid() + " arenaDirs=" + arenaDirs());
                        game.terminate();
                        later(20L, () -> {
                            log("S6 game state=" + game.getState());
                            s4();
                        });
                    });
                });
            });
        });
    }

    // 造一个大模板，让拷贝持续到禁用发生之后：level.dat + 3000 个 32KB 填充文件
    private void makeFatTemplateThen(final Runnable next) {
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            try {
                Files.createDirectories(FAT_TEMPLATE.resolve("data"));
                Files.copy(Path.of("world", "level.dat"), FAT_TEMPLATE.resolve("level.dat"), StandardCopyOption.REPLACE_EXISTING);
                final byte[] filler = new byte[32 * 1024];
                for (int i = 0; i < 3000; i++) {
                    Files.write(FAT_TEMPLATE.resolve("data").resolve("filler_" + i + ".bin"), filler);
                }
                log("fat-template ready");
            } catch (IOException e) {
                log("fat-template failed: " + e);
            }
            later(1L, next);
        });
    }

    private void finish() {
        log("DONE");
        getServer().shutdown();
    }

    private void log(final String message) {
        getLogger().info("[probe] " + message);
    }

    private static String thread() {
        return Thread.currentThread().getName();
    }

    private void later(final long ticks, final Runnable task) {
        getServer().getScheduler().runTaskLater(this, task, ticks);
    }

    private ArenaService arenaService() {
        return getServer().getServicesManager().load(ArenaService.class);
    }

    /** 世界目录下的竞技场目录名。 */
    private List<String> arenaDirs() {
        try (Stream<Path> stream = Files.list(getServer().getWorldContainer().toPath())) {
            return stream.filter(Files::isDirectory)
                .map(path -> path.getFileName().toString())
                .filter(name -> name.startsWith(PREFIX))
                .sorted()
                .toList();
        } catch (IOException e) {
            return List.of("ERR " + e);
        }
    }

    /** 已加载的竞技场世界名。 */
    private List<String> loadedArenaWorlds() {
        return getServer().getWorlds().stream()
            .map(World::getName)
            .filter(name -> name.startsWith(PREFIX))
            .toList();
    }
}
