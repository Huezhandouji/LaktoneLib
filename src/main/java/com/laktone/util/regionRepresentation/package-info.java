/**
 * 区域表示。
 * <p>{@link com.laktone.util.regionRepresentation.IRegion} 是所有区域的顶层父接口，其下分为有所属世界的
 * {@link com.laktone.util.regionRepresentation.IWorldedRegion} 与不区分世界的
 * {@link com.laktone.util.regionRepresentation.IUnworldedRegion}。
 * <p>区域可从配置部分解析，各形状需符合以下格式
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
 *
 * xxx_sphere_region:
 *   type: "sphere"
 *   world: "world"
 *   center:
 *     x: double
 *     y: double
 *     z: double
 *   # 允许 0（退化为点），不允许为 负 / NaN / Infinity
 *   radius: double
 * </pre>
 * world 字段在有世界解析时必填且对应世界须已加载，在无世界解析时被忽略。各数值写成整数或小数均可。
 */
package com.laktone.util.regionRepresentation;
