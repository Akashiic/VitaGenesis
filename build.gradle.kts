plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

// Headless verification: ./gradlew runServer -Pvita.selftest=true (see tools/selftest.sh)
if (project.findProperty("vita.selftest") == "true") {
    tasks.withType<JavaExec>().configureEach {
        if (name.startsWith("runServer")) {
            systemProperty("vitagenesis.selftest", "true")
            systemProperty("vitagenesis.selftest.exit", "true")
            systemProperty("fml.queryResult", "confirm")
            systemProperty("vitagenesis.selftest.phase", project.findProperty("vita.phase") ?: "full")
        }
    }
}

// Headless client verification (needs a display, e.g. xvfb-run): ./gradlew runClient21 -Pvita.clienttest=true (or =structures)
if (project.hasProperty("vita.clienttest")) {
    tasks.withType<JavaExec>().configureEach {
        if (name.startsWith("runClient")) {
            systemProperty("vitagenesis.clienttest", project.property("vita.clienttest").toString())
            systemProperty("fml.queryResult", "confirm")
        }
    }
}

// Nether benchmark, a mod of its own that is never published: ./gradlew netherbenchJar (see tools/netherbench/README.md)
val netherbench: SourceSet by sourceSets.creating {
    java.setSrcDirs(listOf("tools/netherbench/src/main/java"))
    resources.setSrcDirs(emptyList<String>())
    compileClasspath += sourceSets.main.get().compileClasspath
}

// compiled as the mod is: by 17, for 8
configurations.named(netherbench.annotationProcessorConfigurationName) {
    extendsFrom(configurations.annotationProcessor.get())
}
tasks.named<JavaCompile>(netherbench.compileJavaTaskName) {
    javaCompiler.set(javaToolchains.compilerFor { languageVersion.set(JavaLanguageVersion.of(17)) })
}

val netherbenchDevJar by tasks.registering(Jar::class) {
    from(netherbench.output)
    manifest.attributes(
        "FMLCorePlugin" to "com.akashiic.netherbench.NetherBenchPlugin",
        "FMLCorePluginContainsFMLMod" to "true",
    )
    archiveFileName.set("netherbench-dev.jar")
    destinationDirectory.set(layout.buildDirectory.dir("netherbench"))
}

tasks.register<com.gtnewhorizons.retrofuturagradle.mcp.ReobfuscatedJar>("netherbenchJar") {
    val mod = tasks.named<com.gtnewhorizons.retrofuturagradle.mcp.ReobfuscatedJar>("reobfJar").get()
    dependsOn(netherbenchDevJar)
    dependsOn(mod.taskDependencies.getDependencies(mod).filter { it.name != "jar" })
    mcVersion.set(mod.mcVersion)
    srg.set(mod.srg)
    fieldCsv.set(mod.fieldCsv)
    methodCsv.set(mod.methodCsv)
    exceptorCfg.set(mod.exceptorCfg)
    recompMcJar.set(mod.recompMcJar)
    referenceClasspath.from(netherbench.compileClasspath)
    inputJar.set(netherbenchDevJar.flatMap { it.archiveFile })
    archiveFileName.set("netherbench.jar")
    destinationDirectory.set(layout.buildDirectory.dir("netherbench"))
}
