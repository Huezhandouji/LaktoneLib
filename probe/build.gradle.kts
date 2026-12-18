// ============================================================================
// 竞技场模块的探针插件：**独立 Gradle 构建**（自带 settings.gradle.kts，主工程没有 include 它），
// 不进发布 jar。
//   构建：gradlew -p probe jar
//   使用：把 probe/build/libs/ZeoliteArenaProbe-1.0.0.jar 放进 run/plugins/，
//         设环境变量 PROBE_SCENARIO=all 后 gradlew runServer；探针跑完场景自动关服，结果看日志里的 [probe] 行。
//   不设 PROBE_SCENARIO 时探针什么都不做。
// ============================================================================
plugins {
    id("java-library")
}

group = "com.zeolite.probe"
version = "1.0.0"

repositories {
    mavenLocal()
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    // 只用于编译，运行时由服务端上的 ZeoliteLib 提供
    compileOnly("com.zeolite:ZeoliteLib:1.0-SNAPSHOT")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

tasks.jar {
    archiveFileName.set("ZeoliteArenaProbe-1.0.0.jar")
}
