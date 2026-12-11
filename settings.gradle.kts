pluginManagement {
    repositories {
        // ---- 腾讯云聚合仓库（实测：三个插件 marker 全部 200，优先命中）----
        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        // ---- 阿里云（国内常规加速）----
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        maven("https://maven.aliyun.com/repository/google")
        // ---- 华为云 ----
        maven("https://repo.huaweicloud.com/repository/gradle-plugin/")
        // ---- 官方兜底 ----
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // 禁止模块里再各自声明仓库，全部由这里统一管理
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // ---- 腾讯云聚合仓库：google + mavenCentral + gradlePluginPortal 的合并镜像 ----
        // 实测覆盖本工程全部 20 个依赖的 pom 与制品（aar/jar）、以及 3 个插件 marker。
        // 注意：旧的 /maven/ 与 gradle-plugins 两条腾讯云路径已失效（404），
        // 只有 maven-public 是有效的聚合入口。
        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        // ---- 阿里云 ----
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        maven("https://maven.aliyun.com/repository/central")
        // ---- 华为云 ----
        maven("https://repo.huaweicloud.com/repository/maven/")
        // ---- 官方兜底 ----
        google()
        mavenCentral()
    }
}

rootProject.name = "Miduo"
include(":app")
