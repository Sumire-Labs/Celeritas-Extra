import com.gtnewhorizons.retrofuturagradle.mcp.GenSrgMappingsTask
import com.gtnewhorizons.retrofuturagradle.minecraft.RunMinecraftTask
import com.gtnewhorizons.retrofuturagradle.modutils.ModUtils
import groovy.json.JsonSlurper
import java.util.jar.JarFile

buildscript {
    // Make the project's plugin task types available to this applied Kotlin script.
    dependencies {
        classpath(files(rootProject.buildscript.configurations.getByName("classpath")))
    }
}

// Project-specific customizations. Applied after the template scripts.
val modUtils = extensions.getByType<ModUtils>()

// Celeritas writes SRG names straight into its Mixin annotations and ships no refmap, so RFG's deobfuscation leaves
// strings such as "func_71407_l()V" behind and its Mixins find no targets in dev runs. runClient gets a copy of the
// deobfuscated jar whose remaining SRG names in class-file strings are rewritten to MCP names.
val srgName = Regex("(?:func|field)_\\d+_[A-Za-z]+_?")

fun loadSrgToMcpNames(srg: File): Map<String, String> {
    val names = HashMap<String, String>()
    srg.forEachLine { line ->
        val parts = line.split(' ')
        val (from, to) = when (parts[0]) {
            "FD:" -> parts[1] to parts[2]
            "MD:" -> parts[1] to parts[3]
            else -> return@forEachLine
        }
        names[from.substringAfterLast('/')] = to.substringAfterLast('/')
    }
    return names
}

fun remapSrgNames(text: String, names: Map<String, String>): String {
    if (!text.contains("func_") && !text.contains("field_")) return text
    return srgName.replace(text) { match ->
        val token = match.value
        names[token] ?: if (token.endsWith('_')) names[token.dropLast(1)]?.plus('_') ?: token else token
    }
}

// Only CONSTANT_Utf8 entries change, so constant pool indices and the rest of the class file stay valid.
fun remapClassStrings(bytes: ByteArray, names: Map<String, String>): ByteArray {
    val input = java.io.DataInputStream(bytes.inputStream())
    val buffer = java.io.ByteArrayOutputStream(bytes.size + 256)
    val output = java.io.DataOutputStream(buffer)
    output.writeInt(input.readInt())
    output.writeInt(input.readInt())
    val count = input.readUnsignedShort()
    output.writeShort(count)
    var index = 1
    while (index < count) {
        val tag = input.readUnsignedByte()
        output.writeByte(tag)
        when (tag) {
            1 -> output.writeUTF(remapSrgNames(input.readUTF(), names))
            3, 4, 9, 10, 11, 12, 17, 18 -> output.writeInt(input.readInt())
            5, 6 -> { output.writeLong(input.readLong()); index++ }
            7, 8, 16, 19, 20 -> output.writeShort(input.readUnsignedShort())
            15 -> { output.writeByte(input.readUnsignedByte()); output.writeShort(input.readUnsignedShort()) }
            else -> error("Unknown constant pool tag $tag")
        }
        index++
    }
    input.copyTo(output)
    output.flush()
    return buffer.toByteArray()
}

val celeritasDevJars = configurations.getByName("runtimeClasspath").filter { it.name.startsWith("celeritas-forge-") }
val celeritasDevDir = layout.buildDirectory.dir("dev-celeritas")
val remapCeleritasForDev = tasks.register("remapCeleritasForDev") {
    group = "modded minecraft"
    description = "Rewrites the SRG names left in the deobfuscated Celeritas jar's Mixin strings for dev runs."
    val jars = celeritasDevJars
    val srgToMcp = tasks.named<GenSrgMappingsTask>("generateForgeSrgMappings").flatMap { it.srgToMcp }
    val outputDir = celeritasDevDir
    inputs.files(jars).withPropertyName("celeritasJars")
    inputs.file(srgToMcp).withPropertyName("srgToMcp")
    outputs.dir(outputDir)
    doLast {
        val names = loadSrgToMcpNames(srgToMcp.get().asFile)
        val dir = outputDir.get().asFile
        dir.deleteRecursively()
        dir.mkdirs()
        jars.forEach { jar ->
            java.util.zip.ZipFile(jar).use { zip ->
                java.util.zip.ZipOutputStream(dir.resolve(jar.name).outputStream().buffered()).use { out ->
                    for (entry in zip.entries()) {
                        out.putNextEntry(java.util.zip.ZipEntry(entry.name))
                        if (!entry.isDirectory) {
                            val bytes = zip.getInputStream(entry).use { it.readBytes() }
                            out.write(if (entry.name.endsWith(".class")) remapClassStrings(bytes, names) else bytes)
                        }
                        out.closeEntry()
                    }
                }
            }
        }
    }
}
tasks.named<RunMinecraftTask>("runClient") {
    val remapped = fileTree(celeritasDevDir) { include("*.jar") }.builtBy(remapCeleritasForDev)
    classpath = classpath.filter { !it.name.startsWith("celeritas-forge-") } + remapped
}

val sources = extensions.getByType<SourceSetContainer>()
// Pintonium retains the older GUI API under the same package names as Celeritas.
// Compile its adapter separately so neither renderer's classes shadow the other API.
val pintonium = sources.create("pintonium")
configurations.named(pintonium.implementationConfigurationName) {
    extendsFrom(configurations.getByName("implementation"))
}
dependencies {
    add(pintonium.compileOnlyConfigurationName,
        modUtils.deobfuscate("curse.maven:pintonium-1549315:9051771"))
}
// RFG supplies Minecraft through main's classpath. Leave the committed Celeritas jar out of it: Pintonium uses
// the same package names for its own, older GUI API.
val mainClasspathWithoutCeleritas = sources.getByName("main").compileClasspath.filter { !it.name.startsWith("celeritas-forge-") }
pintonium.compileClasspath += sources.getByName("main").output + mainClasspathWithoutCeleritas
sources.named("main") { runtimeClasspath += pintonium.output }
tasks.named<Jar>("jar") { from(pintonium.output) }
tasks.withType<Jar>().matching { it.name == "sourcesJar" }.configureEach {
    from(pintonium.allSource)
}

val pintoniumTest = sources.create("pintoniumTest")
if (!providers.gradleProperty("enable_junit_testing").get().toBoolean()) {
    pintoniumTest.java.setSrcDirs(emptyList<String>())
}
configurations.named(pintoniumTest.implementationConfigurationName) {
    extendsFrom(configurations.getByName("testImplementation"),
        configurations.getByName(pintonium.compileOnlyConfigurationName))
}
configurations.named(pintoniumTest.runtimeOnlyConfigurationName) {
    extendsFrom(configurations.getByName("testRuntimeOnly"))
}
pintoniumTest.compileClasspath += sources.getByName("main").output + pintonium.output + mainClasspathWithoutCeleritas
pintoniumTest.runtimeClasspath += sources.getByName("main").output + pintonium.output + mainClasspathWithoutCeleritas
val testPintonium = tasks.register<Test>("testPintonium") {
    description = "Tests native integration against Pintonium's independent GUI API."
    group = "verification"
    enabled = providers.gradleProperty("enable_junit_testing").get().toBoolean()
    testClassesDirs = pintoniumTest.output.classesDirs
    classpath = pintoniumTest.runtimeClasspath
    useJUnitPlatform()
}
tasks.named("check") { dependsOn(testPintonium) }

// Tests use the renderer APIs (compileOnly in main) and LWJGL, which the template's test runtime classpath lacks.
sources.named("test") {
    compileClasspath += sources.getByName("main").compileClasspath
    runtimeClasspath += sources.getByName("main").compileClasspath
}

// Like compileJava, the Pintonium sources use modern Java. downgradeJar turns them into Java 8 with the rest of the jar.
val modernJava = providers.gradleProperty("modern_java_version").orElse("25").map(String::trim).map(String::toInt)
val toolchains = extensions.getByType<JavaToolchainService>()
tasks.withType<JavaCompile>().matching {
    it.name == pintonium.compileJavaTaskName || it.name == pintoniumTest.compileJavaTaskName
}.configureEach {
    javaCompiler.set(toolchains.compilerFor { languageVersion.set(modernJava.map(JavaLanguageVersion::of)) })
    options.release.set(modernJava)
}
testPintonium.configure {
    javaLauncher.set(toolchains.launcherFor { languageVersion.set(modernJava.map(JavaLanguageVersion::of)) })
}

// Dev-only in-game smoke test (./gradlew runClient -Psmoke). It toggles every option in a scripted world and writes
// screenshots and a report to run/celx-smoke. The harness is never part of the Mod jar.
val smoke = sources.create("smoke")
smoke.compileClasspath += sources.getByName("main").output + sources.getByName("main").compileClasspath
tasks.named<JavaCompile>(smoke.compileJavaTaskName) {
    // The main classes are modern bytecode, so use the modern compiler. The harness itself targets Java 8 directly.
    javaCompiler.set(toolchains.compilerFor { languageVersion.set(modernJava.map(JavaLanguageVersion::of)) })
    options.release.set(8)
}
// -PsmokeMods also loads real mods whose chests the chest meshing check places: Iron Chests and Lootr.
val smokeMods = configurations.create("smokeMods")
if (providers.gradleProperty("smokeMods").isPresent) {
    dependencies {
        add(smokeMods.name, modUtils.deobfuscate("curse.maven:iron-chests-228756:2747935")) // 7.0.72.847
        add(smokeMods.name, modUtils.deobfuscate("maven.modrinth:lootr:fTrJqmfv")) // 1.12.2-0.6.2
    }
}
if (providers.gradleProperty("smoke").isPresent) {
    tasks.named<RunMinecraftTask>("runClient") {
        classpath += smoke.output + smokeMods
        systemProperty("celeritasextra.smoke", "true")
        // -PsmokeOnly=chest runs only the chest meshing check, -PsmokeOnly=zoom only the zoom check,
        // -PsmokeOnly=video only the check of the vanilla video screen that Nothirium players get, and
        // -PsmokeOnly=void only the void fog check below the world. -PsmokeOnly=guiscale runs only the GUI scale
        // check, with -PscalingGuis against ScalingGUIs.
        providers.gradleProperty("smokeOnly").orNull?.let { systemProperty("celeritasextra.smoke.only", it) }
    }
}
// -PscalingGuis also loads ScalingGUIs into runClient, which overrides the vanilla GUI scale with its own.
val scalingGuis = configurations.create("scalingGuis")
if (providers.gradleProperty("scalingGuis").isPresent) {
    dependencies {
        add(scalingGuis.name, modUtils.deobfuscate("maven.modrinth:scalingguis:1.12.2-1.0.3.1"))
    }
    tasks.named<RunMinecraftTask>("runClient") { classpath += scalingGuis }
}
// -PdistantHorizons also loads Distant Horizons into runClient, to try this mod alongside it.
val distantHorizons = configurations.create("distantHorizons")
if (providers.gradleProperty("distantHorizons").isPresent) {
    dependencies {
        add(distantHorizons.name, modUtils.deobfuscate("maven.modrinth:distanthorizons:jRFf4Ok5")) // 3.4.1-1.12.2
    }
    tasks.named<RunMinecraftTask>("runClient") { classpath += distantHorizons }
}

// Checks the template's verifyModJar doesn't cover: production Mixin selectors, the separately compiled Pintonium
// adapter, Forge compatibility, and renderer or game classes that must never be bundled.
tasks.named("verifyModJar") {
    doLast {
        val id = inputs.properties.getValue("modId") as String
        val pkg = (inputs.properties.getValue("modPackage") as String).replace('.', '/')
        JarFile(inputs.files.files.single { it.isFile }).use { jar ->
            fun bytes(path: String): ByteArray {
                val entry = jar.getJarEntry(path) ?: throw GradleException("Missing jar entry: $path")
                return jar.getInputStream(entry).use { it.readBytes() }
            }
            fun json(path: String) = JsonSlurper().parse(bytes(path), "UTF-8") as Map<*, *>
            // Constant-pool text is Modified UTF-8; ASCII strings appear in the class file as is.
            if (bytes("$pkg/CeleritasExtraMod.class").toString(Charsets.ISO_8859_1).contains("required-after:cleanroom"))
                throw GradleException("The Mod must also load on Forge, so it cannot require Cleanroom.")
            val config = json("$id.mixin.json")
            if (jar.getJarEntry((config["plugin"] as String).replace('.', '/') + ".class") == null)
                throw GradleException("Missing Mixin config plugin: ${config["plugin"]}")
            val refmap = json(config["refmap"] as String)["mappings"] as Map<*, *>
            mapOf(
                "animation/MixinTextureAtlasSprite" to listOf("updateAnimation()V"),
                "render/entity/MixinForgeHooksClient" to listOf(
                    "Lnet/minecraft/client/renderer/RenderItem;renderQuads(Lnet/minecraft/client/renderer/BufferBuilder;Ljava/util/List;ILnet/minecraft/item/ItemStack;)V",
                    "Lnet/minecraft/client/renderer/Tessellator;draw()V"),
                "background_fps/MixinMinecraft" to listOf("getLimitFramerate"),
                "options_search/MixinOptionsScreen" to listOf("initGui", "drawScreen", "mouseClicked"),
                "render/entity/MixinRenderItemFrame" to listOf("renderItem(Lnet/minecraft/entity/item/EntityItemFrame;)V"),
                "profiler/MixinRenderManager" to listOf("renderEntity"),
                "render/weather/MixinEntityRendererWeather" to listOf("renderWorldPass", "renderRainSnow",
                    "Lnet/minecraft/client/renderer/culling/ICamera;setPosition(DDD)V",
                    "Lnet/minecraft/util/math/BlockPos;getY()I"),
                "profiler/MixinTileEntityRendererDispatcher" to listOf("render(Lnet/minecraft/tileentity/TileEntity;DDDFIF)V"),
                "chest_meshing/MixinTileEntityRendererDispatcher" to listOf("render(Lnet/minecraft/tileentity/TileEntity;DDDFIF)V",
                    "Lnet/minecraft/client/renderer/tileentity/TileEntitySpecialRenderer;render(Lnet/minecraft/tileentity/TileEntity;DDDFIF)V"),
                "chest_meshing/MixinModelChest" to listOf("renderAll"),
                "chest_meshing/MixinGlStateManager" to listOf("callList", "glDrawArrays", "color(FFFF)V"),
                "render/block_entity/MixinTileEntitySignRenderer" to listOf("render(Lnet/minecraft/tileentity/TileEntitySign;DDDFIF)V"),
                "particle/MixinParticleManager" to listOf("spawnEffectParticle"),
                "item_cache/MixinRenderItemVertexCache" to listOf(
                    "renderModel(Lnet/minecraft/client/renderer/block/model/IBakedModel;ILnet/minecraft/item/ItemStack;)V", "renderQuads")
            ).forEach { (mixin, selectors) ->
                val mappings = refmap["$pkg/mixin/$mixin"] as? Map<*, *>
                selectors.forEach { selector ->
                    if ((mappings?.get(selector) as? String)?.contains(";func_") != true)
                        throw GradleException("Missing production selector mapping: $mixin $selector")
                }
            }
            listOf("PintoniumGuiIntegration", "PintoniumOption", "PintoniumControl", "PintoniumActionElement").forEach {
                if (jar.getJarEntry("$pkg/compat/pintonium/$it.class") == null)
                    throw GradleException("Missing Pintonium adapter class: $it")
            }
            val bundled = Regex("(?:net/minecraft/|net/minecraftforge/|org/taumc/|org/embeddedt/|dhj/embeddedt/|com/dhj/|meldexun/|net/irisshaders/|net/coderbot/).*")
            jar.entries().asSequence().filter { it.name.endsWith(".class") }.forEach { entry ->
                if (entry.name.matches(bundled)) throw GradleException("Renderer or game class bundled: ${entry.name}")
                // Forge runs LWJGL 2, so GLFW is never available.
                if (bytes(entry.name).toString(Charsets.ISO_8859_1).contains("org/lwjgl/glfw/"))
                    throw GradleException("GLFW referenced by ${entry.name}")
            }
        }
        logger.lifecycle("Verified Celeritas Extra checks.")
    }
}
