package com.laktone.util.region;

import com.laktone.util.config.LakConfigUtil;

import lombok.val;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * 表示一个在一个世界中的长方体区域。由世界与一个不区分世界的 {@link UnworldedCubeRegion} 确定。
 * <p>几何判定、采样与体积全部交给 {@link UnworldedCubeRegion}，本类只负责世界。
 */
public final class CubeRegion implements IWorldedRegion {

    private final World world;
    private final UnworldedCubeRegion shape;

    private CubeRegion(@NotNull World world, @NotNull UnworldedCubeRegion shape) {
        this.world = world;
        this.shape = shape;
    }

    // -----创建-----

    /**
     * 由世界、原点与相对原点的偏移创建。
     *
     * @param world  所属世界
     * @param origin 原点位置
     * @param offset 相对原点的偏移，各分量可为负
     * @return 长方体区域
     * @throws NullPointerException     world、origin 或 offset 为 null
     * @throws IllegalArgumentException 原点或偏移任一分量为 NaN / Infinity
     */
    public static @NotNull CubeRegion of(@NotNull World world, @NotNull Vector origin, @NotNull Vector offset) {
        Objects.requireNonNull(world, "world");
        return of(world, UnworldedCubeRegion.of(origin, offset));
    }

    /**
     * 由世界与任意两对角点创建。以 a 为原点，b 相对 a 的位移为偏移。
     *
     * @param world 所属世界
     * @param a     对角点一（原点）
     * @param b     对角点二
     * @return 长方体区域
     * @throws NullPointerException     world、a 或 b 为 null
     * @throws IllegalArgumentException 任一分量为 NaN / Infinity
     */
    public static @NotNull CubeRegion ofCorners(@NotNull World world, @NotNull Vector a, @NotNull Vector b) {
        Objects.requireNonNull(world, "world");
        return of(world, UnworldedCubeRegion.ofCorners(a, b));
    }

    /**
     * 把一个不区分世界的长方体区域绑定到世界。
     *
     * @param world 所属世界
     * @param shape 长方体区域
     * @return 长方体区域
     * @throws NullPointerException world 或 shape 为 null
     */
    public static @NotNull CubeRegion of(@NotNull World world, @NotNull UnworldedCubeRegion shape) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(shape, "shape");
        return new CubeRegion(world, shape);
    }

    /**
     * 从配置部分解析。配置格式见包文档。
     *
     * @param section 区域配置部分
     * @return 解析出的长方体区域，无法解析时返回 null
     */
    public static @Nullable CubeRegion parseFromConfigurationSection(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section, "section");
        val world = LakConfigUtil.readWorld(section);
        if (world == null) return null;
        val shape = UnworldedCubeRegion.parseFromConfigurationSection(section);
        if (shape == null) return null;
        return of(world, shape);
    }

    /**
     * 所属世界。
     *
     * @return 世界
     */
    @Override
    public @NotNull World getWorld() {
        return world;
    }

    /**
     * 原点位置。
     *
     * @return 新建副本
     */
    public @NotNull Vector getOrigin() {
        return shape.getOrigin();
    }

    /**
     * 偏移。
     *
     * @return 新建副本
     */
    public @NotNull Vector getOffset() {
        return shape.getOffset();
    }

    /**
     * x 轴偏移。
     *
     * @return 偏移值
     */
    public double getOffsetX() {
        return shape.getOffsetX();
    }

    /**
     * y 轴偏移。
     *
     * @return 偏移值
     */
    public double getOffsetY() {
        return shape.getOffsetY();
    }

    /**
     * z 轴偏移。
     *
     * @return 偏移值
     */
    public double getOffsetZ() {
        return shape.getOffsetZ();
    }

    /**
     * 最小角位置（按轴归一）。
     *
     * @return 新建副本
     */
    public @NotNull Location getMin() {
        return shape.getMin().toLocation(world);
    }

    /**
     * 最大角位置（按轴归一）。
     *
     * @return 新建副本
     */
    public @NotNull Location getMax() {
        return shape.getMax().toLocation(world);
    }

    /**
     * 中心点位置。
     *
     * @return 新建副本
     */
    @Override
    public @NotNull Location center() {
        return shape.center().toLocation(world);
    }

    /**
     * 判断位置是否在长方体内。要求与本区域同世界，含边界。
     *
     * @param location 位置
     * @return 在长方体内返回 true
     */
    @Override
    public boolean contains(@NotNull Location location) {
        Objects.requireNonNull(location, "location");
        return sameWorld(location) && shape.contains(location);
    }

    /**
     * 位置所属世界已卸载时 getWorld 会抛异常，这样的位置视为不在本区域内。
     */
    private boolean sameWorld(@NotNull Location location) {
        try {
            return world.equals(location.getWorld());
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    /**
     * 在长方体内均匀采样一个随机点。
     *
     * @return 位于本长方体区域内的新建 {@link Location}
     */
    @Override
    public @NotNull Location randomPoint() {
        return shape.randomPoint().toLocation(world);
    }

    /**
     * 体积。
     *
     * @return 体积，任一轴偏移为 0 时为 0
     */
    @Override
    public double volume() {
        return shape.volume();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CubeRegion other)) {
            return false;
        }
        return world.equals(other.world) && shape.equals(other.shape);
    }

    @Override
    public int hashCode() {
        int result = world.hashCode();
        result = 31 * result + shape.hashCode();
        return result;
    }

    @Override
    public String toString() {
        val origin = shape.getOrigin();
        return "CubeRegion[world=" + world.getName()
                + ", origin=(" + origin.getX() + ", " + origin.getY() + ", " + origin.getZ()
                + "), offset=(" + shape.getOffsetX() + ", " + shape.getOffsetY() + ", " + shape.getOffsetZ() + ")]";
    }
}
