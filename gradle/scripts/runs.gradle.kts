import com.gtnewhorizons.retrofuturagradle.MinecraftExtension
import com.gtnewhorizons.retrofuturagradle.minecraft.RunMinecraftTask

buildscript {
    // Make the project's plugin types available to this applied Kotlin script.
    dependencies {
        classpath(files(rootProject.buildscript.configurations.getByName("classpath")))
    }
}

fun spaceSeparated(name: String) = providers.gradleProperty(name).orElse("").get()
    .trim().split(Regex("\\s+")).filter(String::isNotBlank)

val mod_id = providers.gradleProperty("mod_id").get()
val root_package = providers.gradleProperty("root_package").get()
val enable_mixin = providers.gradleProperty("enable_mixin").get().toBoolean()
val enable_mixin_debug = providers.gradleProperty("enable_mixin_debug").get().toBoolean()
val enable_modern_java_syntax = providers.gradleProperty("enable_modern_java_syntax").get().toBoolean()
val configuredCoremod = providers.gradleProperty("coremod_plugin_class").orElse("").get()
val coremodEnabled = providers.gradleProperty("enable_coremod").map(String::toBoolean)
    .orElse(configuredCoremod.isNotBlank()).get()
val coremod_plugin_class = if (coremodEnabled) configuredCoremod.ifBlank { "$root_package.core.LoadingPlugin" } else ""

configure<MinecraftExtension> {
    username.set(providers.gradleProperty("minecraft_username"))
    extraTweakClasses.addAll(spaceSeparated("extra_tweak_classes"))
    extraRunJvmArguments.add("-ea:$root_package")
    if (enable_mixin_debug) {
        extraRunJvmArguments.addAll("-Dmixin.debug.export=true", "-Dmixin.checks.interfaces=true")
    }
    extraRunJvmArguments.addAll(spaceSeparated("extra_jvm_args"))
}

// Dev runs load the Mod from the project classpath, where FML and MixinBooter skip the jar manifest.
listOf("runClient", "runServer").forEach { runName ->
    tasks.named<RunMinecraftTask>(runName) {
        if (enable_mixin) extraArgs.addAll("--mixin", "$mod_id.mixin.json")
        if (coremod_plugin_class.isNotBlank()) extraJvmArgs.add("-Dfml.coreMods.load=$coremod_plugin_class")
    }
}

if (enable_modern_java_syntax) {
    // Dev runs use Java 8: replace the modern jar with the downgraded -dev jar, which has the Java API stubs.
    // Its shaded libraries are already inside, so drop the originals too.
    val modernJar = files(tasks.named("jar"))
    val shaded = configurations.findByName("shade") ?: files()
    val devJar = tasks.named("shadeDowngradedApi")
    listOf("runClient", "runServer").forEach { runName ->
        tasks.named<RunMinecraftTask>(runName) {
            classpath = files(devJar) + classpath.minus(modernJar).minus(shaded)
        }
    }
}

if (enable_mixin) {
    // Mixin hotswap: attach the Mixin agent when a run task is started in debug mode.
    val mixinAgent: FileCollection = configurations.getByName("mixinAgent")
    listOf("runClient", "runServer", "runObfClient", "runObfServer").forEach { runName ->
        tasks.named<RunMinecraftTask>(runName) {
            val agent = mixinAgent
            doFirst {
                val run = this as JavaExec
                if (run.debug) run.jvmArgs("-javaagent:${agent.singleFile.absolutePath}")
            }
        }
    }
}

// Obfuscated runs: load MixinBooter and ConfigAnyTime before other coremods.
val obfuscatedRunDir = layout.projectDirectory.dir("run/obfuscated")
val prioritizeCoremods = tasks.register("prioritizeCoremods") {
    group = "modded minecraft"
    description = "Renames early-loading coremods in the obfuscated run folder so FML loads them first."
    val runDir = obfuscatedRunDir
    doLast {
        val early = Regex("(mixinbooter|configanytime)-[0-9]+(\\.[0-9]+)+\\.jar")
        runDir.asFile.walkTopDown().filter { it.isFile && early.matches(it.name) }.forEach {
            it.renameTo(it.resolveSibling("!${it.name}"))
        }
    }
}
tasks.named("prepareObfModsFolder") { finalizedBy(prioritizeCoremods) }
