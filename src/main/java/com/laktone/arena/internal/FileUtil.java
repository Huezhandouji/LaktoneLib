package com.laktone.arena.internal;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Set;

/** 目录拷贝与删除的小工具。不依赖 Bukkit。 */
@ApiStatus.Internal
public final class FileUtil {

    private FileUtil() {
    }

    /** 把 source 的下一层内容拷贝到 target（不存在则创建），跳过 skipTopLevel 列出的顶层项。 */
    public static void copySubElements(final Path source, final Path target, final Set<String> skipTopLevel) throws IOException {
        Files.createDirectories(target);

        final Path src = source.toRealPath();
        final Path tgt = target.toRealPath();

        if (src.equals(tgt)) {
            return;
        }
        if (tgt.startsWith(src)) {
            throw new IllegalArgumentException("Target directory cannot be located inside the source directory!");
        }

        Files.walkFileTree(src, new SimpleFileVisitor<>() {

            @Override
            public @NotNull FileVisitResult preVisitDirectory(final Path dir, final BasicFileAttributes attrs) throws IOException {
                final Path rel = src.relativize(dir);
                if (rel.getNameCount() == 1 && skipTopLevel.contains(rel.toString())) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                Files.createDirectories(tgt.resolve(rel));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public @NotNull FileVisitResult visitFile(final Path file, final BasicFileAttributes attrs) throws IOException {
                final Path rel = src.relativize(file);
                if (rel.getNameCount() == 1 && skipTopLevel.contains(rel.toString())) {
                    return FileVisitResult.CONTINUE;
                }
                if (attrs.isSymbolicLink()) {
                    return FileVisitResult.CONTINUE;
                }
                Files.copy(file, tgt.resolve(rel), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** 递归删除目录；文件已被别的线程删掉（如孤儿清扫）时视为已删除。 */
    public static void deleteDirectory(final Path dir) throws IOException {
        Files.walkFileTree(dir, new SimpleFileVisitor<>() {
            @Override
            public @NotNull FileVisitResult visitFile(final Path file, final BasicFileAttributes attrs) throws IOException {
                Files.deleteIfExists(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public @NotNull FileVisitResult postVisitDirectory(final Path directory, final IOException e) throws IOException {
                if (e != null) {
                    throw e;
                }
                Files.deleteIfExists(directory);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
