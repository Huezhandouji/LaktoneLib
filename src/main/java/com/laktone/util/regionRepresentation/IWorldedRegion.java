package com.laktone.util.regionRepresentation;

import lombok.val;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * 有所属世界的区域。
 */
public interface IWorldedRegion extends IRegion {

    /**
     * 所属世界。
     *
     * @return 世界
     */
    @NotNull
    World getWorld();

    /**
     * 中心点。
     *
     * @return 新建的 {@link Location}
     */
    @NotNull
    Location center();

    /**
     * 在区域内均匀采样一个随机点。
     *
     * @return 位于本区域内的新建 {@link Location}
     */
    @NotNull
    Location randomPoint();

    /**
     * 从配置部分解析有世界区域。world 字段必填且对应世界须已加载。
     *
     * @param section 区域配置部分
     * @return 解析出的区域，无法解析时返回 null
     */
    @Nullable
    static IWorldedRegion parseFromConfigurationSection(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section);
        val type = section.getString("type");
        if (type == null) return null;
        switch (type) {
            case "cube" -> {
                return CubeRegion.parseFromConfigurationSection(section);
            }
            case "sphere" -> {
                return SphereRegion.parseFromConfigurationSection(section);
            }
        }
        return null;
    }
}
