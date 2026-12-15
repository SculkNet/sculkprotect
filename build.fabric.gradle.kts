plugins {
    id("dev.kikugie.loom-back-compat")
    id("me.modmuss50.mod-publish-plugin")
    id("maven-publish")
}

val minecraftVersion = stonecutter.current.version
val targetJavaVersion = if (stonecutter.eval(minecraftVersion, ">=1.20.5")) 21 else 17
val modVersion = property("mod.version").toString()
val archiveVersionValue = "$modVersion+$minecraftVersion-fabric"
version = modVersion
group = property("mod.group").toString()
base.archivesName = property("mod.id").toString()
tasks.withType<AbstractArchiveTask>().configureEach { archiveVersion.set(archiveVersionValue) }

repositories {
    mavenCentral()
    maven("https://api.modrinth.com/maven") {
        content { includeGroup("maven.modrinth") }
    }
}
dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    loomx.applyMojangMappings()
    modImplementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")
    implementation("com.moandjiezana.toml:toml4j:0.7.2")
    include("com.moandjiezana.toml:toml4j:0.7.2")
    implementation("org.xerial:sqlite-jdbc:3.50.3.0")
    include("org.xerial:sqlite-jdbc:3.50.3.0")
    implementation("com.zaxxer:HikariCP:5.1.0")
    include("com.zaxxer:HikariCP:5.1.0")
    implementation("org.mariadb.jdbc:mariadb-java-client:3.5.3")
    include("org.mariadb.jdbc:mariadb-java-client:3.5.3")
    implementation("org.postgresql:postgresql:42.7.5")
    include("org.postgresql:postgresql:42.7.5")
    modImplementation("me.lucko:fabric-permissions-api:0.3.1") {
        exclude(group = "net.fabricmc.fabric-api")
    }
    include("me.lucko:fabric-permissions-api:0.3.1")
    if (stonecutter.eval(minecraftVersion, "=1.20.1")) {
        modCompileOnly("maven.modrinth:sophisticated-core-unofficial-fabric-port:1.20.1-1.2.7.15.166")
        modCompileOnly("maven.modrinth:sophisticated-storage-unofficial-fabric-port:1.20.1-1.3.5.11.142")
        modCompileOnly("maven.modrinth:supplementaries:EyaXbzzW")
        modCompileOnly("maven.modrinth:moonlight:AHGZEddk")
        modCompileOnly("maven.modrinth:betterend:7QwyTILr")
        modCompileOnly("maven.modrinth:bclib:TPC86Pyz")
    } else if (stonecutter.eval(minecraftVersion, "=1.21.1")) {
        modCompileOnly("maven.modrinth:supplementaries:W65LrELj")
        modCompileOnly("maven.modrinth:moonlight:cwmQ3Bnj")
        modCompileOnly("maven.modrinth:betterend:4qhBEg6J")
        modCompileOnly("maven.modrinth:bclib:TxWM7AW8")
        modCompileOnly("maven.modrinth:worldweaver:mPmeykPR")
    }
}
loom { fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json") }
java {
    withSourcesJar()
    toolchain { languageVersion = JavaLanguageVersion.of(targetJavaVersion) }
}
tasks.named<Jar>("jar") {
    from(rootProject.file("LICENSE.md")) { rename { "LICENSE_sculkprotect.md" } }
}
tasks.named<Jar>("sourcesJar") {
    from(rootProject.file("LICENSE.md")) { rename { "LICENSE_sculkprotect.md" } }
}
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(targetJavaVersion)
}
val resourceProps = mapOf(
        "modId" to property("mod.id"), "version" to modVersion,
        "modName" to property("mod.name"), "description" to property("mod.description"),
        "authors" to property("mod.authors"), "license" to property("mod.license"),
        "homepage" to property("mod.homepage"), "issues" to property("mod.issues"),
        "sources" to property("mod.sources"), "loader" to property("deps.fabric_loader"),
        "minecraft" to property("mod.fabric_mc_range"),
        "java" to "JAVA_$targetJavaVersion", "javaVersion" to targetJavaVersion
    )
tasks.processResources {
    val values = resourceProps
    inputs.properties(values)
    exclude("META-INF/neoforge.mods.toml")
    filesMatching(listOf("fabric.mod.json", "sculkprotect.mixins.json")) { expand(values) }
}
tasks.register<Copy>("buildAndCollect") {
    group = "build"
    from(loomx.modJar.flatMap { it.archiveFile }, loomx.modSourcesJar.flatMap { it.archiveFile })
    into(rootProject.layout.buildDirectory.dir("libs/$modVersion"))
    dependsOn("build")
}
val modrinthId = findProperty("publish.modrinth")?.toString()?.trim().orEmpty()
val curseforgeId = findProperty("publish.curseforge")?.toString()?.trim().orEmpty()
val modrinthToken = providers.gradleProperty("publish.modrinth_token")
    .orElse(providers.environmentVariable("MODRINTH_TOKEN")).filter { it.isNotBlank() }
val curseforgeToken = providers.gradleProperty("publish.curseforge_token")
    .orElse(providers.environmentVariable("CURSEFORGE_TOKEN")).filter { it.isNotBlank() }
val missingRequiredToken =
    (modrinthId.isNotBlank() && !modrinthToken.isPresent) ||
    (curseforgeId.isNotBlank() && !curseforgeToken.isPresent)
val releaseType = when (property("publish.release_type").toString().lowercase()) {
    "stable" -> me.modmuss50.mpp.ReleaseType.STABLE
    "beta" -> me.modmuss50.mpp.ReleaseType.BETA
    "alpha" -> me.modmuss50.mpp.ReleaseType.ALPHA
    else -> throw GradleException("publish.release_type must be stable, beta, or alpha")
}
publishMods {
    file = loomx.modJar.flatMap { it.archiveFile }
    dryRun.set(providers.gradleProperty("publish.dry_run").map(String::toBooleanStrict).orElse(missingRequiredToken))
    version = archiveVersionValue
    displayName = "SculkProtect $modVersion - Fabric $minecraftVersion"
    changelog = providers.fileContents(rootProject.layout.projectDirectory.file("CHANGELOG.md")).asText
    type = releaseType
    modLoaders.add("fabric")
    if (modrinthId.isNotBlank()) {
        modrinth {
            projectId = modrinthId
            accessToken.set(modrinthToken)
            minecraftVersions.add(minecraftVersion)
            environment.set(me.modmuss50.mpp.platforms.modrinth.ModrinthEnvironment.SERVER_ONLY)
            requires("fabric-api")
            additionalFile(loomx.modSourcesJar.flatMap { it.archiveFile }) {
                type = me.modmuss50.mpp.platforms.modrinth.ModrinthApi.AdditionalFileType.SOURCES_JAR
            }
        }
    }
    if (curseforgeId.isNotBlank()) {
        curseforge {
            projectId = curseforgeId
            accessToken.set(curseforgeToken)
            minecraftVersions.add(minecraftVersion)
            client = false
            server = true
            requires("fabric-api")
            additionalFile(loomx.modSourcesJar.flatMap { it.archiveFile }) {
                name = "Sources"
            }
        }
    }
}
