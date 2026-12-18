package com.zeolite.arena.internal;

import org.jetbrains.annotations.ApiStatus;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** 竞技场世界目录的文件操作：拷贝模板、删除世界、找孤儿目录。不依赖 Bukkit。 */
@ApiStatus.Internal
public final class ArenaFileManager {

    public static final String WORLD_PREFIX = "zeolite_arena_";

    private static final Pattern WORLD_NAME_PATTERN = Pattern.compile(
        WORLD_PREFIX + "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"
    );

    private static final Set<String> COPY_EXCLUSIONS = Set.of(
        "session.lock", "uid.dat", "playerdata", "stats", "advancements"
    );

    private final Path worldsDir;

    public ArenaFileManager(final Path worldsDir) {
        this.worldsDir = worldsDir;
    }

    public void copyTemplate(final Path templateDir, final String worldName) throws IOException {
        requireValidWorldName(worldName);
        final Path target = worldsDir.resolve(worldName);
        if (Files.exists(target)) {
            throw new FileAlreadyExistsException(target.toString());
        }
        Files.createDirectories(worldsDir);
        FileUtil.copySubElements(templateDir, target, COPY_EXCLUSIONS);
    }

    /** 删除世界目录；目录已不存在时无事发生。 */
    public void deleteWorld(final String worldName) throws IOException {
        requireValidWorldName(worldName);
        final Path dir = worldsDir.resolve(worldName);
        if (!Files.isDirectory(dir)) {
            return;
        }
        FileUtil.deleteDirectory(dir);
    }

    /** 世界目录下所有形如竞技场、但不在 liveWorldNames 里的目录名。 */
    public List<String> findOrphanNames(final Set<String> liveWorldNames) throws IOException {
        final List<String> orphans = new ArrayList<>();
        if (!Files.isDirectory(worldsDir)) {
            return orphans;
        }
        try (final Stream<Path> stream = Files.list(worldsDir)) {
            for (final Iterator<Path> it = stream.iterator(); it.hasNext(); ) {
                final Path path = it.next();
                final String name = path.getFileName().toString();
                if (Files.isDirectory(path) && !liveWorldNames.contains(name)
                    && WORLD_NAME_PATTERN.matcher(name).matches()) {
                    orphans.add(name);
                }
            }
        }
        return orphans;
    }

    public static String worldNameOf(final String arenaId) {
        return WORLD_PREFIX + arenaId;
    }

    public static void validateTemplate(final Path templateDir) throws IOException {
        if (!Files.isDirectory(templateDir)) {
            throw new IOException("Template is not a directory: " + templateDir);
        }
        if (!Files.isReadable(templateDir.resolve("level.dat"))) {
            throw new IOException("Template has no 'level.dat', not a world: " + templateDir);
        }
    }

    private static void requireValidWorldName(final String worldName) {
        if (!WORLD_NAME_PATTERN.matcher(worldName).matches()) {
            throw new IllegalArgumentException("Not an arena world name: " + worldName);
        }
    }
}
