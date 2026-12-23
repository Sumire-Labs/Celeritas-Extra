import com.gtnewhorizons.retrofuturagradle.modutils.ModUtils

buildscript {
    // Make the project's plugin types available to this applied Kotlin script.
    dependencies {
        classpath(files(rootProject.buildscript.configurations.getByName("classpath")))
    }
}

val modUtils = extensions.getByType<ModUtils>()

// Only the adapter compiles against Actinium. Keep its ATs out of RFG's compileClasspath scan.
val actiniumApi = configurations.create("actiniumApi")
extensions.getByType<SourceSetContainer>().named("main") { compileClasspath += actiniumApi }

repositories {
    // build.gradle.kts adds CleanroomMC and Maven Central. RFG adds Forge and Mojang.
    exclusiveContent {
        forRepository { maven("https://curse.cleanroommc.com") { name = "CleanroomCurseMaven" } }
        filter { includeGroup("curse.maven") }
    }
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") { name = "Modrinth" } }
        filter { includeGroup("maven.modrinth") }
    }
    if (providers.gradleProperty("enable_maven_local").orElse("false").get().toBoolean()) mavenLocal()
}

dependencies {
    // SRG Mod (deobfuscated by RFG): add("implementation", modUtils.deobfuscate("curse.maven:had-enough-items-557549:4543375"))
    // Local SRG Mod: add("compileOnly", modUtils.deobfuscate(files("libs/other-mod.jar")))
    // MCP development jar: add("implementation", "group:artifact:version:dev")
    // Ordinary library: add("implementation", "group:artifact:version")
    // Only in runClient/runServer and tests, not published: add("runtimeOnlyNonPublishable", "group:artifact:version:dev")
    // Same, and on the compile classpath too: add("devOnlyNonPublishable", modUtils.deobfuscate("curse.maven:..."))
    // Shaded library (enable_shadow=true): add("shade", "group:artifact:version")
    // Relocation rules go in extra.gradle.kts.

    // Celeritas from libs/ (SRG-named release jar). Pintonium is added in extra.gradle.kts with its own source set.
    add("devOnlyNonPublishable", modUtils.deobfuscate(fileTree("libs") { include("*.jar") }))
    add(actiniumApi.name, modUtils.deobfuscate("curse.maven:actinium-1-12-2-optimization-1650442:10497682")) // beta-0.2.2
}
