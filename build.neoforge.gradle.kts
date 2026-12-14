plugins {
    id("net.neoforged.moddev")
    id("neoforge-mutex")
    id("me.modmuss50.mod-publish-plugin")
    id("maven-publish")
}

val minecraftVersion = stonecutter.current.version
val targetJavaVersion = 21
val modVersion = property("mod.version").toString()
val archiveVersionValue = "$modVersion+$minecraftVersion-neoforge"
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

neoForge {
    version = property("deps.neoforge_version").toString()
    runs { create("server") { server() } }
    mods.create(property("mod.id").toString()) { sourceSet(sourceSets.main.get()) }
}

dependencies {
    compileOnly("maven.modrinth:supplementaries:VhF1pW23")
    compileOnly("maven.modrinth:moonlight:RPo9xKin")
    listOf(
        "com.moandjiezana.toml:toml4j:0.7.2",
        "org.xerial:sqlite-jdbc:3.50.3.0",
        "com.zaxxer:HikariCP:5.1.0",
        "org.mariadb.jdbc:mariadb-java-client:3.5.3",
        "org.postgresql:postgresql:42.7.5"
    ).forEach { dependency ->
        implementation(dependency)
        jarJar(dependency)
        add("additionalRuntimeClasspath", dependency)
    }
}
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
        "loader" to property("deps.neoforge_version"),
        "minecraft" to property("mod.neoforge_mc_range"),
        "java" to "JAVA_$targetJavaVersion"
    )
tasks.processResources {
    val values = resourceProps
    inputs.properties(values)
    exclude("fabric.mod.json")
    filesMatching(listOf("META-INF/neoforge.mods.toml", "sculkprotect.mixins.json")) { expand(values) }
}
tasks.register<Copy>("buildAndCollect") {
    group = "build"
    from(tasks.named<Jar>("jar").flatMap { it.archiveFile }, tasks.named<Jar>("sourcesJar").flatMap { it.archiveFile })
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
    file = tasks.named<Jar>("jar").flatMap { it.archiveFile }
    dryRun.set(providers.gradleProperty("publish.dry_run").map(String::toBooleanStrict).orElse(missingRequiredToken))
    version = archiveVersionValue
    displayName = "SculkProtect $modVersion - NeoForge $minecraftVersion"
    changelog = providers.fileContents(rootProject.layout.projectDirectory.file("CHANGELOG.md")).asText
    type = releaseType
    modLoaders.add("neoforge")
    if (modrinthId.isNotBlank()) {
        modrinth {
            projectId = modrinthId
            accessToken.set(modrinthToken)
            minecraftVersions.add(minecraftVersion)
            environment.set(me.modmuss50.mpp.platforms.modrinth.ModrinthEnvironment.SERVER_ONLY)
            additionalFile(tasks.named<Jar>("sourcesJar").flatMap { it.archiveFile }) {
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
            additionalFile(tasks.named<Jar>("sourcesJar").flatMap { it.archiveFile }) {
                name = "Sources"
            }
        }
    }
}
