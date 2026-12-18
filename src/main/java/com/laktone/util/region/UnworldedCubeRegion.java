package com.laktone.util.region;

import com.laktone.util.config.LakConfigUtil;

import lombok.val;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * 表示一个长方体区域。由 {@link Vector} 原点和相对原点的 xyz 偏移确定，不区分世界。
 * <p>偏移可为负（向负方向延伸），为 0 时该轴退化为 平面 / 线段 / 点 。
 */
public final class UnworldedCubeRegion implements IUnworldedRegion {

    private final Vector origin;
    private final Vector offset;

    private UnworldedCubeRegion(Vector origin, Vector offset) {
        if (!isFinite(origin.getX(), origin.getY(), origin.getZ(), offset.getX(), offset.getY(), offset.getZ())) {
            throw new IllegalArgumentException("UnworldedCubeRegion components must all be finite!");
        }
        // Vector 是可变对象，存副本而不是直接持有调用方传入的实例
        this.origin = origin.clone();
        this.offset = offset.clone();
    }

    // -----创建-----

    /**
     * 由原点与相对原点的偏移创建。
     *
     * @param origin 原点位置
     * @param offset 相对原点的偏移，各分量可为负
     * @return 长方体区域
     * @throws NullPointerException     origin 或 offset 为 null
     * @throws IllegalArgumentException 原点或偏移任一分量为 NaN / Infinity
     */
    public static @NotNull UnworldedCubeRegion of(@NotNull Vector origin, @NotNull Vector offset) {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(offset, "offset");
        return new UnworldedCubeRegion(origin, offset);
    }

    /**
     * 由任意两对角点创建。以 a 为原点，b 相对 a 的位移为偏移。
     *
     * @param a 对角点一（原点）
     * @param b 对角点二
     * @return 长方体区域
     * @throws NullPointerException     a 或 b 为 null
     * @throws IllegalArgumentException 任一分量为 NaN / Infinity
     */
    public static @NotNull UnworldedCubeRegion ofCorners(@NotNull Vector a, @NotNull Vector b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        return new UnworldedCubeRegion(a, new Vector(b.getX() - a.getX(), b.getY() - a.getY(), b.getZ() - a.getZ()));
    }

    /**
     * 从配置部分解析。配置格式见包文档。
     *
     * @param section 区域配置部分
     * @return 解析出的长方体区域，无法解析时返回 null
     */
    public static @Nullable UnworldedCubeRegion parseFromConfigurationSection(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section, "section");
        if (!"cube".equals(section.getString("type"))) return null;
        val form = section.getString("form");
        if (form == null) return null;
        try {
            switch (form) {
                case "corners" -> {
                    val a = LakConfigUtil.readVector(section, "corner1");
                    if (a == null) return null;
                    val b = LakConfigUtil.readVector(section, "corner2");
                    if (b == null) return null;
                    return ofCorners(a, b);
                }
                case "origin_and_size" -> {
                    val origin = LakConfigUtil.readVector(section, "origin");
                    if (origin == null) return null;
                    val size = LakConfigUtil.readVector(section, "size");
                    if (size == null) return null;
                    return of(origin, size);
                }
                default -> {
                    return null;
                }
            }
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static boolean isFinite(double... values) {
        for (double value : values) {
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 原点位置。
     *
     * @return 新建副本
     */
    public @NotNull Vector getOrigin() {
        return origin.clone();
    }

    /**
     * 偏移。
     *
     * @return 新建副本
     */
    public @NotNull Vector getOffset() {
        return offset.clone();
    }

    /**
     * x 轴偏移。
     *
     * @return 偏移值
     */
    public double getOffsetX() {
        return offset.getX();
    }

    /**
     * y 轴偏移。
     *
     * @return 偏移值
     */
    public double getOffsetY() {
        return offset.getY();
    }

    /**
     * z 轴偏移。
     *
     * @return 偏移值
     */
    public double getOffsetZ() {
        return offset.getZ();
    }

    /**
     * 最小角（按轴归一）。
     *
     * @return 新建副本
     */
    public @NotNull Vector getMin() {
        return new Vector(
                origin.getX() + Math.min(0, offset.getX()),
                origin.getY() + Math.min(0, offset.getY()),
                origin.getZ() + Math.min(0, offset.getZ()));
    }

    /**
     * 最大角（按轴归一）。
     *
     * @return 新建副本
     */
    public @NotNull Vector getMax() {
        return new Vector(
                origin.getX() + Math.max(0, offset.getX()),
                origin.getY() + Math.max(0, offset.getY()),
                origin.getZ() + Math.max(0, offset.getZ()));
    }

    /**
     * 中心点。
     *
     * @return 新建副本
     */
    @Override
    public @NotNull Vector center() {
        return new Vector(
                origin.getX() + offset.getX() / 2d,
                origin.getY() + offset.getY() / 2d,
                origin.getZ() + offset.getZ() / 2d);
    }

    /**
     * 判断坐标是否在长方体内。含边界。
     *
     * @param x x 坐标
     * @param y y 坐标
     * @param z z 坐标
     * @return 在长方体内返回 true
     */
    @Override
    public boolean contains(double x, double y, double z) {
        double ox = origin.getX();
        double oy = origin.getY();
        double oz = origin.getZ();
        double dx = offset.getX();
        double dy = offset.getY();
        double dz = offset.getZ();
        return x >= ox + Math.min(0, dx) && x <= ox + Math.max(0, dx)
                && y >= oy + Math.min(0, dy) && y <= oy + Math.max(0, dy)
                && z >= oz + Math.min(0, dz) && z <= oz + Math.max(0, dz);
    }

    /**
     * 在长方体内均匀采样一个随机点。
     *
     * @return 位于本长方体区域内的新建 {@link Vector}
     */
    @Override
    public @NotNull Vector randomPoint() {
        return new Vector(
                origin.getX() + offset.getX() * Math.random(),
                origin.getY() + offset.getY() * Math.random(),
                origin.getZ() + offset.getZ() * Math.random());
    }

    /**
     * 绑定到世界。
     *
     * @param world 所属世界
     * @return 长方体区域
     * @throws NullPointerException world 为 null
     */
    @Override
    public @NotNull CubeRegion toWorldedRegion(@NotNull World world) {
        return CubeRegion.of(world, this);
    }

    /**
     * 体积。
     *
     * @return 体积，任一轴偏移为 0 时为 0
     */
    @Override
    public double volume() {
        return Math.abs(offset.getX()) * Math.abs(offset.getY()) * Math.abs(offset.getZ());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UnworldedCubeRegion other)) {
            return false;
        }
        return origin.equals(other.origin) && offset.equals(other.offset);
    }

    @Override
    public int hashCode() {
        int result = origin.hashCode();
        result = 31 * result + offset.hashCode();
        return result;
    }

    @Override
    public String toString() {
        return "UnworldedCubeRegion[origin=(" + origin.getX() + ", " + origin.getY() + ", " + origin.getZ()
                + "), offset=(" + offset.getX() + ", " + offset.getY() + ", " + offset.getZ() + ")]";
    }
}
