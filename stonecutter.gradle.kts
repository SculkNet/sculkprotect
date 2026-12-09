plugins {
    id("dev.kikugie.stonecutter")
    id("net.neoforged.moddev") version "2.0.149" apply false
    id("net.fabricmc.fabric-loom-remap") apply false
    id("me.modmuss50.mod-publish-plugin") version "2.2.0" apply false
}
stonecutter active "1.20.1-fabric"
stonecutter {
    parameters {
        val (version, loader) = current.project.split('-', limit = 2)
        properties { tags(version, loader) }
        constants.match(loader, "fabric", "neoforge")
    }
}
