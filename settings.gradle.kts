pluginManagement {
    repositories {
        // [macOS 移植] 改为只用官方仓库（日本直连没问题，也少一层第三方镜像）
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}

rootProject.name = "YunX-Desktop"
include(":desktop")
