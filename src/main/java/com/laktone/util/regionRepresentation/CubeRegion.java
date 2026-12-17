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
 * 表示一个长方体区域。由世界、{@link Vector} 原点和相对原点的 xyz 偏移确定。
 * <p>偏移可为负（向负方向延伸），为 0 时该轴退化为 平面 / 线段 / 点 。
 */
public final class CubeRegion implements IRegion {

    @Nullable
    private final World world;
    private final Vector origin;
    private final Vector offset;

    private CubeRegion(@Nullable World world, Vector origin, Vector offset) {
        if (!isFinite(origin.getX(), origin.getY(), origin.getZ(), offset.getX(), offset.getY(), offset.getZ())) {
            throw new IllegalArgumentException("CubeRegion components must all be finite!");
        }
        // Vector 是可变对象，存副本而不是直接持有调用方传入的实例
        this.world = world;
        this.origin = origin.clone();
        this.offset = offset.clone();
    }

    // -----创建-----

    /**
     * 由世界、原点与相对原点的偏移创建。
     *
     * @param world  所属世界，可为 null
     * @param origin 原点位置
     * @param offset 相对原点的偏移，各分量可为负
     * @return 长方体区域
     * @throws NullPointerException     origin 或 offset 为 null
     * @throws IllegalArgumentException 原点或偏移任一分量为 NaN / Infinity
     */
    public static @NotNull CubeRegion of(@Nullable World world, @NotNull Vector origin, @NotNull Vector offset) {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(offset, "offset");
        return new CubeRegion(world, origin, offset);
    }

    /**
     * 由世界与任意两对角点创建：以 a 为原点，b 相对 a 的位移为偏移。
     *
     * @param world 所属世界，可为 null
     * @param a     对角点一（原点）
     * @param b     对角点二
     * @return 长方体区域
     * @throws NullPointerException     a 或 b 为 null
     * @throws IllegalArgumentException 任一分量为 NaN / Infinity
     */
    public static @NotNull CubeRegion ofCorners(@Nullable World world, @NotNull Vector a, @NotNull Vector b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        return new CubeRegion(world, a, new Vector(b.getX() - a.getX(), b.getY() - a.getY(), b.getZ() - a.getZ()));
    }

    /**
     * 从配置部分解析。
     * <p>section 需要符合以下格式:
     * <pre>
     * xxx_cube_region:
     *   type: "cube"
     *   world: "world"
     *   form: "corners" | "origin_and_size"
     *   # form 为 "corners" 时
     *   corner1:
     *     x: double
     *     y: double
     *     z: double
     *   corner2:
     *     x: double
     *     y: double
     *     z: double
     *   # form 为 "origin_and_size" 时。size 为偏移，可为负
     *   origin:
     *     x: double
     *     y: double
     *     z: double
     *   size:
     *     x: double
     *     y: double
     *     z: double
     * </pre>
     * @param section 区域配置部分
     * @return 解析出的长方体区域。无法解析时（确少参数或参数不合法）返回 null
     */
    public static CubeRegion parseFromConfigurationSection(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section, "section");
        try {
            val type = section.getString("type");
            if (type == null || !type.equals("cube")) return null;

            val worldStr = section.getString("world");
            if (worldStr == null) return null;
            val world = Bukkit.getWorld(worldStr);
            if (world == null) return null;

            val form = section.getString("form");
            if (form == null) return null;
            switch (form) {
                case "corners" -> {
                    val vec1 = section.getVector("corner1");
                    if (vec1 == null) return null;
                    val vec2 = section.getVector("corner2");
                    if (vec2 == null) return null;

                    return CubeRegion.ofCorners(world, vec1, vec2);
                }
                case "origin_and_size" -> {
                    val origin = section.getVector("origin");
                    if (origin == null) return null;
                    val size = section.getVector("size");
                    if (size == null) return null;

                    return CubeRegion.of(world, origin, size);
                }
                default -> {
                    return null;
                }
            }
        } catch (RuntimeException ignored) {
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
     * 最小角位置（按轴归一）。
     *
     * @return 新建副本
     */
    public @NotNull Location getMin() {
        return new Location(world,
                origin.getX() + Math.min(0, offset.getX()),
                origin.getY() + Math.min(0, offset.getY()),
                origin.getZ() + Math.min(0, offset.getZ()));
    }

    /**
     * 最大角位置（按轴归一）。
     *
     * @return 新建副本
     */
    public @NotNull Location getMax() {
        return new Location(world,
                origin.getX() + Math.max(0, offset.getX()),
                origin.getY() + Math.max(0, offset.getY()),
                origin.getZ() + Math.max(0, offset.getZ()));
    }

    /**
     * 中心点位置。
     *
     * @return 新建副本
     */
    @Override
    public @NotNull Location getCenter() {
        return new Location(world,
                origin.getX() + offset.getX() / 2d,
                origin.getY() + offset.getY() / 2d,
                origin.getZ() + offset.getZ() / 2d);
    }

    /**
     * 判断位置是否在长方体内。要求与原点同世界，含边界。
     *
     * @param location 位置
     * @return 在长方体内返回 true
     */
    @Override
    public boolean contains(@NotNull Location location) {
        Objects.requireNonNull(location, "location");
        if (!Objects.equals(world, location.getWorld())) {
            return false;
        }
        double x = location.getX();
        double y = location.getY();
        double z = location.getZ();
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
     * @return 位于本长方体区域内的新 {@link Location}
     */
    @Override
    public @NotNull Location randomPoint() {
        return new Location(world,
                origin.getX() + offset.getX() * Math.random(),
                origin.getY() + offset.getY() * Math.random(),
                origin.getZ() + offset.getZ() * Math.random());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CubeRegion other)) {
            return false;
        }
        return Objects.equals(world, other.world)
                && origin.equals(other.origin)
                && offset.equals(other.offset);
    }

    @Override
    public int hashCode() {
        int result = Objects.hashCode(world);
        result = 31 * result + origin.hashCode();
        result = 31 * result + offset.hashCode();
        return result;
    }

    @Override
    public String toString() {
        return "CubeRegion[world=" + (world != null ? world.getName() : null)
                + ", origin=(" + origin.getX() + ", " + origin.getY() + ", " + origin.getZ()
                + "), offset=(" + offset.getX() + ", " + offset.getY() + ", " + offset.getZ() + ")]";
    }
}
