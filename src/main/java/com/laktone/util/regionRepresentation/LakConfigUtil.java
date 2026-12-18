package com.laktone.util.regionRepresentation;

import lombok.val;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * 读取配置的小工具。
 * <p>YAML 里的嵌套映射会被加载成 {@link ConfigurationSection}。其中的数值可以用 getInt 这类标量读取方法直接取到，
 * 但 {@link ConfigurationSection#getVector(String)}、{@link ConfigurationSection#getLocation(String)} 等方法
 * 只返回以对象形式写入的值，读不出这类映射。本类直接从映射里读出数值、向量、世界与位置。
 * <p>读不到或格式不对时返回 null。
 */
public final class LakConfigUtil {

    private LakConfigUtil() {
    }

    // -----数值-----

    /**
     * 读取数值。整数与小数均可。
     *
     * @param section 数值所在的配置部分
     * @param key     数值的键
     * @return 读出的数值，缺键或不是数值时返回 null
     */
    @Nullable
    public static Double readNumber(@NotNull ConfigurationSection section, @NotNull String key) {
        Objects.requireNonNull(section, "section");
        Objects.requireNonNull(key, "key");
        val value = section.get(key);
        if (!(value instanceof Number number)) return null;
        return number.doubleValue();
    }

    // -----向量-----

    /**
     * 直接读取嵌套映射里的向量。向量须写成含 x y z 三个数值的映射。
     *
     * @param section 向量所在的配置部分
     * @return 读出的向量，读不到时返回 null
     */
    @Nullable
    public static Vector readVector(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section, "section");
        val x = readNumber(section, "x");
        if (x == null) return null;
        val y = readNumber(section, "y");
        if (y == null) return null;
        val z = readNumber(section, "z");
        if (z == null) return null;
        return new Vector(x, y, z);
    }

    /**
     * 读取子键下的向量。向量的写法同 {@link #readVector(ConfigurationSection)}。
     *
     * @param section 向量所在的配置部分
     * @param key     向量的键
     * @return 读出的向量，读不到时返回 null
     */
    @Nullable
    public static Vector readVector(@NotNull ConfigurationSection section, @NotNull String key) {
        Objects.requireNonNull(section, "section");
        Objects.requireNonNull(key, "key");
        val sub = section.getConfigurationSection(key);
        if (sub == null) return null;
        return readVector(sub);
    }

    // -----世界-----

    /**
     * 读取 world 键对应的已加载的世界。
     *
     * @param section 世界名所在的配置部分
     * @return 世界，缺 world 键或世界未加载时返回 null
     */
    @Nullable
    public static World readWorld(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section, "section");
        val name = section.getString("world");
        if (name == null) return null;
        return Bukkit.getWorld(name);
    }

    // -----位置-----

    /**
     * 直接读取嵌套映射里的位置。位置须写成含 world x y z 的映射，yaw pitch 可省略，省略时为 0。
     * world 须对应已加载的世界。
     *
     * @param section 位置所在的配置部分
     * @return 读出的位置，读不到时返回 null
     */
    @Nullable
    public static Location readLocation(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section, "section");
        val world = readWorld(section);
        if (world == null) return null;
        val vector = readVector(section);
        if (vector == null) return null;
        val yaw = readOptionalNumber(section, "yaw");
        if (yaw == null) return null;
        val pitch = readOptionalNumber(section, "pitch");
        if (pitch == null) return null;
        return new Location(world, vector.getX(), vector.getY(), vector.getZ(), yaw.floatValue(), pitch.floatValue());
    }

    /**
     * 读取子键下的位置。位置的写法同 {@link #readLocation(ConfigurationSection)}。
     *
     * @param section 位置所在的配置部分
     * @param key     位置的键
     * @return 读出的位置，读不到时返回 null
     */
    @Nullable
    public static Location readLocation(@NotNull ConfigurationSection section, @NotNull String key) {
        Objects.requireNonNull(section, "section");
        Objects.requireNonNull(key, "key");
        val sub = section.getConfigurationSection(key);
        if (sub == null) return null;
        return readLocation(sub);
    }

    /**
     * 读取可省略的数值。缺键时为 0，写了但不是数值时返回 null。
     *
     * @param section 数值所在的配置部分
     * @param key     数值的键
     * @return 读出的数值，缺键时为 0，写了但不是数值时返回 null
     */
    private static @Nullable Double readOptionalNumber(@NotNull ConfigurationSection section, @NotNull String key) {
        if (!section.contains(key)) return 0d;
        return readNumber(section, key);
    }
}
