import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import com.gtnewhorizons.retrofuturagradle.mcp.InjectTagsTask
import com.gtnewhorizons.retrofuturagradle.mcp.JSTTransformerTask
import com.gtnewhorizons.retrofuturagradle.mcp.ReobfuscatedJar
import groovy.json.JsonOutput
import me.modmuss50.mpp.ModPublishExtension
import org.gradle.api.attributes.java.TargetJvmVersion
import me.modmuss50.mpp.ReleaseType
import org.jetbrains.gradle.ext.Gradle
import org.jetbrains.gradle.ext.runConfigurations
import org.jetbrains.gradle.ext.settings
import xyz.wagyourtail.jvmdg.gradle.JVMDowngraderExtension
import xyz.wagyourtail.jvmdg.gradle.task.DowngradeJar
import xyz.wagyourtail.jvmdg.gradle.task.ShadeJar
import xyz.wagyourtail.jvmdg.gradle.task.files.DowngradeFiles

plugins {
    id("com.cleanroommc.versioning") version "3.4.0"
    `java-library`
    `maven-publish`
    id("com.gtnewhorizons.retrofuturagradle") version "2.0.6"
    id("com.cleanroommc.tokenenvoy") version "3.0.0"
    id("com.gradleup.shadow") version "9.6.1" apply false
    id("org.jetbrains.gradle.plugin.idea-ext") version "1.4.1"
    id("me.modmuss50.mod-publish-plugin") version "2.2.1" apply false
    id("xyz.wagyourtail.jvmdowngrader") version "2.0.1" apply false
}

fun propertyString(name: String): String = providers.gradleProperty(name).get()
fun propertyFlag(name: String): Boolean = propertyString(name).toBoolean()

val modId = propertyString("mod_id")
val modName = propertyString("mod_name")
val modLicense = propertyString("mod_license").trim()
val modPackage = propertyString("root_package")
val modVersion = version.toString()
val mixinEnabled = propertyFlag("enable_mixin")
val mixinRefmap = propertyString("mixin_refmap")
val shadowEnabled = propertyFlag("enable_shadow")
val testingEnabled = propertyFlag("enable_junit_testing")
val modernSyntax = propertyFlag("enable_modern_java_syntax")
val modernJavaVersion = providers.gradleProperty("modern_java_version").orElse("25").get().trim().toInt()
val configuredTransformers = providers.gradleProperty("access_transformers").orElse("").get()
    .split(Regex("\\s+")).filter(String::isNotBlank)
val atEnabled = providers.gradleProperty("use_access_transformer").map(String::toBoolean)
    .orElse(configuredTransformers.isNotEmpty()).get()
val accessTransformerNames = if (atEnabled) configuredTransformers.ifEmpty { listOf("${modId}_at.cfg") } else emptyList()
val configuredCoremod = providers.gradleProperty("coremod_plugin_class").orElse("").get()
val coremodEnabled = providers.gradleProperty("enable_coremod").map(String::toBoolean)
    .orElse(configuredCoremod.isNotBlank()).get()
val coremodClass = if (coremodEnabled) configuredCoremod.ifBlank { "$modPackage.core.LoadingPlugin" } else ""

group = modPackage
base.archivesName.set(modId)
require(modId.matches(Regex("[a-z][a-z0-9_-]*"))) {
    "mod_id must start with a lowercase letter and contain only lowercase letters, numbers, underscores or hyphens."
}
if (mixinEnabled) require(mixinRefmap.isNotBlank()) { "Set mixin_refmap when enable_mixin=true." }
if (modernSyntax) require(modernJavaVersion >= 9) { "modern_java_version must be 9 or newer." }

if (shadowEnabled) apply(plugin = "com.gradleup.shadow")
// JvmDowngrader turns the modern bytecode back into Java 8 and shades the Java API stubs it uses.
if (modernSyntax) apply(plugin = "xyz.wagyourtail.jvmdowngrader")
// The plugin and its Java API jar must be the same version.
val jvmdgVersion = if (modernSyntax) the<JVMDowngraderExtension>().version else ""

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(8))
        // Azul covers the most platforms for Java 8 toolchains, including macOS arm64.
        vendor.set(JvmVendorSpec.AZUL)
    }
    if (propertyFlag("generate_sources_jar")) withSourcesJar()
    if (propertyFlag("generate_javadocs_jar")) withJavadocJar()
}

minecraft {
    mcVersion.set("1.12.2")
    mcpMappingChannel.set(propertyString("mapping_channel"))
    mcpMappingVersion.set(propertyString("mapping_version"))
    useDependencyAccessTransformers.set(propertyFlag("use_dependency_at_files"))
}

// Mod constants come from TokenEnvoy, so RFG's generated Tags class is unused.
tasks.named<InjectTagsTask>("injectTags") { enabled = false }

val mixinAgent = configurations.create("mixinAgent") {
    isCanBeConsumed = false
    isCanBeResolved = true
}
if (shadowEnabled) {
    val shade = configurations.create("shade")
    configurations.implementation { extendsFrom(shade) }
}
// Like GTNHGradle: dependencies for the dev and test runs that stay out of the published POM and Gradle metadata.
// runtimeOnlyNonPublishable is runtime only. devOnlyNonPublishable is also on the compile classpath (compileOnly).
val runtimeOnlyNonPublishable = configurations.create("runtimeOnlyNonPublishable") {
    description = "Runtime only dependencies that are not published alongside the jar"
    isCanBeConsumed = false
    isCanBeResolved = false
}
val devOnlyNonPublishable = configurations.create("devOnlyNonPublishable") {
    description = "Runtime and compile time dependencies that are not published alongside the jar"
    isCanBeConsumed = false
    isCanBeResolved = false
}
configurations.compileOnly { extendsFrom(devOnlyNonPublishable) }
runtimeOnlyNonPublishable.extendsFrom(devOnlyNonPublishable)
configurations.runtimeClasspath { extendsFrom(runtimeOnlyNonPublishable) }
configurations.testRuntimeClasspath { extendsFrom(runtimeOnlyNonPublishable) }
// RFG fills the obfuscated mods folder (runObfClient/runObfServer) from this configuration.
configurations.named("obfuscatedRuntimeClasspath") { extendsFrom(runtimeOnlyNonPublishable) }
// Java API stubs for the Java 8 test classpath. The Mod jars shade only the stubs they use.
val jvmdgApi = if (modernSyntax && testingEnabled) configurations.create("jvmdgApi") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
} else null

repositories {
    maven("https://maven.cleanroommc.com") { name = "CleanroomMC Maven" }
    mavenCentral()
}

// The MixinBooter jar already contains CleanMix and MixinExtras, and Minecraft provides its other POM dependencies.
// Keep them off the run classpaths and out of the obfuscated mods folder. The annotation processor still needs them.
fun ModuleDependency.excludeMixinBooterLibraries() {
    exclude(group = "com.cleanroommc", module = "cleanmix")
    exclude(group = "com.cleanroommc", module = "mixinextras-common")
    exclude(group = "io.github.llamalad7", module = "mixinextras-common") // MixinBooter 11.11 and older
    exclude(group = "com.google.guava")
    exclude(group = "com.google.code.gson")
    exclude(group = "org.ow2.asm")
}

dependencies {
    // Dev-only helpers from the CleanroomMC template. Both pull in MixinBooter. Mods that depend on this one don't need them.
    runtimeOnlyNonPublishable("com.cleanroommc:strip-latest-forge-requirements:1.0") { excludeMixinBooterLibraries() }
    runtimeOnlyNonPublishable("com.cleanroommc:osxnarratorblocker:1.0") { excludeMixinBooterLibraries() }

    if (jvmdgApi != null) jvmdgApi("xyz.wagyourtail.jvmdowngrader:jvmdowngrader-java-api:$jvmdgVersion:downgraded-8")
    if (modernSyntax) {
        // Allows jdk.unsupported classes such as sun.misc.Unsafe (JDK-8206937).
        "patchedMinecraft"("me.eigenraven.java8unsupported:java-8-unsupported-shim:1.0.0")
    }
    if (propertyFlag("enable_jetbrains_annotations")) {
        compileOnly("org.jetbrains:annotations:26.1.0")
    }
    if (propertyFlag("use_asset_mover")) {
        implementation("com.cleanroommc:assetmover:${propertyString("asset_mover_version")}")
    }
    if (mixinEnabled) {
        val mixin = "zone.rong:mixinbooter:${propertyString("mixin_booter_version")}"
        // Lets RFG generate the refmap and the reobfuscation mappings for Mixin.
        modUtils.enableMixins(mixin, mixinRefmap)
        implementation(mixin) { isTransitive = false }
        annotationProcessor(mixin)
        mixinAgent(mixin) { isTransitive = false }
    }
    if (testingEnabled) {
        // JUnit 6 needs Java 17. Keep 5.x for the Java 8 test runtime.
        testImplementation("org.junit.jupiter:junit-jupiter:5.14.5")
        testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    }
}

sourceSets.main {
    val packagePath = modPackage.replace('.', '/')
    val enabledTransformers = accessTransformerNames
    if (!mixinEnabled) java.exclude("$packagePath/mixin/**")
    if (coremodClass.isBlank()) java.exclude("$packagePath/core/**")
    resources.exclude {
        it.path.startsWith("META-INF/") && it.name.endsWith("_at.cfg") &&
            it.path.removePrefix("META-INF/") !in enabledTransformers
    }
    if (!mixinEnabled) resources.exclude("*.mixin.json")
}
if (!testingEnabled) sourceSets.test { java.setSrcDirs(emptyList<String>()) }

if (accessTransformerNames.isNotEmpty()) {
    val atFiles = accessTransformerNames.map { file("src/main/resources/META-INF/$it") }
    atFiles.forEach { require(it.isFile) { "Access transformer $it does not exist." } }
    // Apply the ATs to the decompiled Minecraft and Forge sources.
    tasks.named<JSTTransformerTask>("applyJST") { accessTransformerFiles.from(atFiles) }
}

tokenEnvoy {
    sourceSet("main") {
        set("MOD_ID", modId)
        set("MOD_NAME", modName)
        set("MOD_VERSION", modVersion)
        set("MOD_UPDATE_JSON", propertyString("mod_update_json"))
        set("MOD_PACKAGE", modPackage)
        set("CLIENT_PROXY", "$modPackage.proxy.ClientProxy")
        set("SERVER_PROXY", "$modPackage.proxy.CommonProxy")
        set("MIXIN_REFMAP", mixinRefmap)
        set("MOD_ID_JSON", JsonOutput.toJson(modId))
        set("MOD_NAME_JSON", JsonOutput.toJson(modName))
        set("MOD_VERSION_JSON", JsonOutput.toJson(modVersion))
        set("MOD_DESCRIPTION_JSON", JsonOutput.toJson(propertyString("mod_description")))
        set("MOD_AUTHORS_JSON", JsonOutput.toJson(propertyString("mod_authors").split(',').map(String::trim).filter(String::isNotBlank)))
        set("MOD_CREDITS_JSON", JsonOutput.toJson(propertyString("mod_credits")))
        set("MOD_URL_JSON", JsonOutput.toJson(propertyString("mod_url")))
        set("MOD_UPDATE_JSON_JSON", JsonOutput.toJson(propertyString("mod_update_json")))
        set("MOD_LOGO_JSON", JsonOutput.toJson(propertyString("mod_logo_path")))
        set("MOD_ISSUE_TRACKER_JSON", JsonOutput.toJson(propertyString("mod_issue_tracker")))
        set("MOD_LICENSE_JSON", JsonOutput.toJson(modLicense))
        set("PACK_DESCRIPTION_JSON", JsonOutput.toJson("$modName Resources"))
        classes { include("**/*.class") }
        resources { include("mcmod.info", "pack.mcmeta", "*.mixin.json") }
    }
}

tasks.processResources {
    filteringCharset = "UTF-8"
    rename("modid.mixin.json", "$modId.mixin.json")
}
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
if (modernSyntax) {
    val modernCompiler = javaToolchains.compilerFor { languageVersion.set(JavaLanguageVersion.of(modernJavaVersion)) }
    tasks.withType<JavaCompile>().configureEach {
        // RFG's own Minecraft source sets stay on Java 8. JvmDowngrader downgrades the Mod's classes afterwards.
        if (name == "compileJava" || name == "compileTestJava") {
            javaCompiler.set(modernCompiler)
            options.release.set(modernJavaVersion)
        }
    }
    tasks.withType<Javadoc>().configureEach {
        javadocTool.set(javaToolchains.javadocToolFor { languageVersion.set(JavaLanguageVersion.of(modernJavaVersion)) })
        (options as StandardJavadocDocletOptions).addStringOption("-release", modernJavaVersion.toString())
    }
}
tasks.withType<Jar>().configureEach {
    // JvmDowngrader's jar tasks copy an input jar that already has the notice.
    if (this !is DowngradeJar && this !is ShadeJar) from("LICENSE") { into("META-INF") }
}
tasks.test {
    enabled = testingEnabled
    useJUnitPlatform()
    testLogging.showStandardStreams = propertyFlag("show_testing_output")
}

tasks.jar {
    duplicatesStrategy = DuplicatesStrategy.FAIL
    manifest {
        if (mixinEnabled) attributes("MixinConfigs" to "$modId.mixin.json")
        if (accessTransformerNames.isNotEmpty()) attributes("FMLAT" to accessTransformerNames.joinToString(" "))
        if (coremodClass.isNotBlank()) {
            attributes("FMLCorePlugin" to coremodClass)
            if (propertyFlag("coremod_includes_mod")) {
                attributes("FMLCorePluginContainsFMLMod" to "true", "ForceLoadAsMod" to "true")
            }
        }
    }
}
val reobfJar = tasks.named<ReobfuscatedJar>("reobfJar")
if (shadowEnabled) {
    // Dev jar with shaded libraries. reobfJar turns it into the distributable jar.
    val shadowJar = tasks.named<ShadowJar>("shadowJar") {
        configurations = listOf(project.configurations.getByName("shade"))
        archiveClassifier.set("uberdev")
    }
    reobfJar { inputJar.set(shadowJar.flatMap { it.archiveFile }) }
}
if (modernSyntax) {
    // jar (or shadowJar) -> downgradeJar -> shadeDowngradedApi (the -dev jar) -> reobfJar (the distributable jar).
    // The intermediate jars still contain modern bytecode, so they stay out of build/libs.
    val jvmdgDir = layout.buildDirectory.dir("jvmdg")
    val modernJar = if (shadowEnabled) {
        tasks.named<ShadowJar>("shadowJar") { destinationDirectory.set(jvmdgDir) }.flatMap { it.archiveFile }
    } else {
        tasks.jar.flatMap { it.archiveFile }
    }
    tasks.jar {
        archiveClassifier.set("predowngrade")
        destinationDirectory.set(jvmdgDir)
    }
    val downgradeJar = tasks.named<DowngradeJar>("downgradeJar") {
        inputFile.set(modernJar)
        archiveClassifier.set("downgraded")
        destinationDirectory.set(jvmdgDir)
    }
    val shadeDowngradedApi = tasks.named<ShadeJar>("shadeDowngradedApi") {
        inputFile.set(downgradeJar.flatMap { it.archiveFile })
        archiveClassifier.set("dev")
        // Keep the stubs inside the Mod's package so that they can't clash with other Mods.
        shadePath.set(modPackage.replace('.', '/') + "/jvmdg/")
    }
    reobfJar {
        inputJar.set(shadeDowngradedApi.flatMap { it.archiveFile })
        // RFG takes the output folder from the jar task by default.
        destinationDirectory.set(base.libsDirectory)
    }
    // Publish the downgraded dev jar, not the modern one, and let Java 8 consumers resolve it.
    listOf("apiElements", "runtimeElements").forEach {
        configurations.named(it) {
            outgoing.artifacts.clear()
            outgoing.artifact(shadeDowngradedApi)
            attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 8)
        }
    }

    // Tests run on Java 8, so they use downgraded copies of the compiled classes (runs.gradle.kts handles dev runs).
    // DowngradeFiles writes each input directory to <temporaryDir>/<name>, but only declares the outputs
    // of inputs that already exist when it is configured. Declare them here for clean builds.
    if (testingEnabled) {
        fun registerDowngradeClasses(name: String, sourceSet: SourceSet) = tasks.register<DowngradeFiles>(name) {
            val classesDirs = sourceSet.output.classesDirs
            inputCollection = classesDirs
            classpath = sourceSet.compileClasspath
            dependsOn(sourceSet.classesTaskName)
            outputs.dirs(classesDirs.files.map { temporaryDir.resolve(it.name) })
        }
        val mainSourceSet = sourceSets.main.get()
        val testSourceSet = sourceSets.test.get()
        val downgradeMainClasses = registerDowngradeClasses("downgradeMainClasses", mainSourceSet)
        val downgradeTestClasses = registerDowngradeClasses("downgradeTestClasses", testSourceSet)
        tasks.test {
            val modernClasses = mainSourceSet.output.classesDirs + testSourceSet.output.classesDirs
            val originalClasspath = classpath
            testClassesDirs = files(downgradeTestClasses)
            classpath = files(downgradeTestClasses, downgradeMainClasses, jvmdgApi!!) + originalClasspath.minus(modernClasses)
        }
    }
}

apply(from = "gradle/scripts/dependencies.gradle.kts")
apply(from = "gradle/scripts/runs.gradle.kts")

idea {
    module {
        inheritOutputDirs = true
        isDownloadSources = true
    }
    project {
        settings {
            runConfigurations {
                create("0. Setup Decomp Workspace", Gradle::class.java) { taskNames = listOf("setupDecompWorkspace") }
                create("1. Build", Gradle::class.java) { taskNames = listOf("build") }
                create("2. Run Client", Gradle::class.java) { taskNames = listOf("runClient") }
                create("3. Run Server", Gradle::class.java) { taskNames = listOf("runServer") }
                create("4. Run Obfuscated Client", Gradle::class.java) { taskNames = listOf("runObfClient") }
                create("5. Run Obfuscated Server", Gradle::class.java) { taskNames = listOf("runObfServer") }
            }
        }
    }
}

val modDescription = propertyString("mod_description")
val modUrl = propertyString("mod_url")
// Like ForgeDevEnv: the repository name defaults to mod_name, without whitespace.
// It names the publish task (publishMavenJavaPublicationTo<Name>Repository) and the <Name>Username/Password properties.
val mavenName = propertyString("maven_name").ifBlank { modName }.replace(Regex("\\s"), "")
val mavenUrl = propertyString("maven_url")
val curseforgeProjectId = propertyString("curseforge_project_id")
val modrinthProjectId = propertyString("modrinth_project_id")
val remotePublishing = propertyFlag("publish_to_maven")
val localPublishing = propertyFlag("publish_to_local_maven")
val clientSide = propertyFlag("client_side")
val serverSide = propertyFlag("server_side")
require(clientSide || serverSide) { "At least one of client_side and server_side must be true." }

if (remotePublishing || localPublishing) {
    configure<PublishingExtension> {
        publications {
            create<MavenPublication>("mavenJava") {
                from(components["java"])
                groupId = modPackage
                artifactId = modId
                pom {
                    name.set(modName)
                    description.set(modDescription)
                    if (modUrl.isNotBlank()) url.set(modUrl)
                    if (modLicense.isNotBlank()) licenses {
                        license {
                            name.set(modLicense)
                            // SPDX list page; LicenseRef-* ids have none.
                            if (modLicense.matches(Regex("[A-Za-z0-9.+-]+")) && !modLicense.startsWith("LicenseRef-")) {
                                url.set("https://spdx.org/licenses/$modLicense.html")
                            }
                            distribution.set("repo")
                        }
                    }
                }
            }
        }
        if (remotePublishing && !localPublishing) {
            require(mavenUrl.isNotBlank()) { "Set maven_url before enabling publish_to_maven." }
            repositories {
                maven {
                    name = mavenName
                    url = uri(mavenUrl)
                    credentials {
                        // ForgeDevEnv's MAVEN_USER and MAVEN_PASS work too. Unset Actions secrets arrive as "".
                        fun firstSet(vararg names: String) = names.map { providers.environmentVariable(it) }
                            .reduce { first, next -> first.filter(String::isNotBlank).orElse(next) }
                            .filter(String::isNotBlank)
                        username = firstSet("MAVEN_USERNAME", "MAVEN_USER")
                            .orElse(providers.gradleProperty("${mavenName}Username")).orNull
                        password = firstSet("MAVEN_PASSWORD", "MAVEN_PASS")
                            .orElse(providers.gradleProperty("${mavenName}Password")).orNull
                    }
                }
            }
        }
    }
}

val requiredMods = listOfNotNull(
    if (mixinEnabled) "mixin-booter" to "mixinbooter" else null,
    if (propertyFlag("use_asset_mover")) "assetmover" to "assetmover" else null,
)
apply(plugin = "me.modmuss50.mod-publish-plugin")
configure<ModPublishExtension> {
    // publish.yml passes the jar attached to the GitHub Release, so publishMods doesn't rebuild it.
    // Choose at configuration time: orElse() would drop the task dependency on reobfJar.
    val publishJar = providers.gradleProperty("publish_jar").orNull
    if (publishJar != null) file.set(layout.projectDirectory.file(publishJar))
    else file.set(reobfJar.flatMap { it.archiveFile })
    version.set(modVersion)
    displayName.set("$modName $modVersion")
    type.set(versioning.stage.map { stage ->
        when (stage.name) {
            "ALPHA" -> ReleaseType.ALPHA
            "BETA", "RC" -> ReleaseType.BETA
            else -> ReleaseType.STABLE
        }
    })
    modLoaders.add("forge")
    maxRetries.set(5)
    val notes = providers.environmentVariable("CHANGELOG_FILE").orElse("RELEASE_NOTES.md")
    changelog.set(providers.fileContents(layout.projectDirectory.file(notes)).asText.orElse(""))
    if (curseforgeProjectId.isNotBlank()) {
        curseforge {
            projectId.set(curseforgeProjectId)
            accessToken.set(providers.environmentVariable("CURSEFORGE_TOKEN"))
            minecraftVersions.add("1.12.2")
            javaVersions.add(JavaVersion.VERSION_1_8)
            client.set(clientSide)
            server.set(serverSide)
            requiredMods.forEach { requires(it.first) }
        }
    }
    if (modrinthProjectId.isNotBlank()) {
        modrinth {
            projectId.set(modrinthProjectId)
            accessToken.set(providers.environmentVariable("MODRINTH_TOKEN"))
            minecraftVersions.add("1.12.2")
            requiredMods.forEach { requires(it.second) }
        }
    }
}
apply(from = "gradle/scripts/verification.gradle.kts")
apply(from = "gradle/scripts/extra.gradle.kts")

val releaseType = versioning.stage.map { stage ->
    stage.name.lowercase().let { if (it == "rc") "beta" else it }
}
tasks.register("printReleaseType") {
    inputs.property("releaseType", releaseType)
    doLast { println(inputs.properties.getValue("releaseType")) }
}
val publishMaven = remotePublishing && !localPublishing
val publishCurseforge = curseforgeProjectId.isNotBlank()
val publishModrinth = modrinthProjectId.isNotBlank()
val distributionJarName = reobfJar.flatMap { it.archiveFileName }
tasks.register("printReleaseInfo") {
    inputs.property("info", releaseType.zip(distributionJarName) { type, jar ->
        JsonOutput.toJson(mapOf(
            "version" to modVersion, "type" to type, "jar" to jar, "maven" to publishMaven,
            "curseforge" to publishCurseforge, "modrinth" to publishModrinth
        ))
    })
    doLast { println(inputs.properties.getValue("info")) }
}
