pluginManagement {
    repositories {
        mavenCentral()
        maven("https://maven.neoforged.net/releases/")
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.kikugie.dev/releases")
        maven("https://maven.kikugie.dev/snapshots")
    }
}
plugins {
    id("dev.kikugie.stonecutter") version "0.9.8"
    id("dev.kikugie.loom-back-compat") version "0.4.3"
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
stonecutter.properties(file("stonecutter.properties.yaml"))
val loomVersion = stonecutter.properties.get<String>("loomx.loom_version")
pluginManagement.plugins.id("net.fabricmc.fabric-loom-remap").version(loomVersion)
stonecutter {
    create(rootProject) {
        version("1.20.1-fabric", "1.20.1").buildscript("build.fabric.gradle.kts")
        version("1.21.1-fabric", "1.21.1").buildscript("build.fabric.gradle.kts")
        version("1.21.1-neoforge", "1.21.1").buildscript("build.neoforge.gradle.kts")
        vcsVersion = "1.20.1-fabric"
    }
}
rootProject.name = "SculkProtect"
