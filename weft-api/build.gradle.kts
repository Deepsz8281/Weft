plugins {
    `java-library`
    `maven-publish`
    id("dev.weft.shuttle")
}

val mc = providers.gradleProperty("minecraftVersion")
val weftRelease = providers.gradleProperty("weftVersion")
val junitBom = libs.junit.bom
val junitJupiter = libs.junit.jupiter
val junitLauncher = libs.junit.launcher
weft {
    minecraft.set(mc)
    loader.set(weftRelease)
}

subprojects {
    apply(plugin = "dev.weft.shuttle")
    extensions.configure<dev.weft.shuttle.WeftExtension> {
        minecraft.set(mc)
        loader.set(weftRelease)
        if (project.name in setOf("lifecycle", "resource-loader", "item-group", "networking", "interaction", "client", "command", "player")) {
            splitEnvironmentSourceSets()
        }
    }
    // Module outputs are assembled below. Only the combined API is a mod.
    tasks.named("validateModJson") { enabled = false }
    tasks.named("runClient") { enabled = false }
    tasks.named("runServer") { enabled = false }
    tasks.named("runDatagen") { enabled = false }
    tasks.withType<JavaCompile>().configureEach { options.compilerArgs.add("-proc:none") }
    configurations.named("testImplementation") { extendsFrom(configurations.getByName("compileOnly")) }
    dependencies {
        add("testImplementation", platform(junitBom))
        add("testImplementation", junitJupiter)
        add("testRuntimeOnly", junitLauncher)
    }
}

dependencies {
    api(project(":weft-bootstrap"))
    testImplementation(platform(junitBom))
    testImplementation(junitJupiter)
    testImplementation(libs.gson)
    testRuntimeOnly(junitLauncher)
}

val moduleSets = childProjects.values.flatMap { module ->
    module.extensions.getByType<SourceSetContainer>().filter { it.name != "test" }
}
tasks.jar {
    duplicatesStrategy = DuplicatesStrategy.FAIL
    from(moduleSets.map { it.output })
}
tasks.named<Jar>("sourcesJar") { from(moduleSets.map { it.allSource }) }
java { withJavadocJar() }
tasks.javadoc {
    source(moduleSets.map { sourceSet -> sourceSet.allJava.matching { include("dev/weft/api/**/*.java") } })
    source(project(":weft-bootstrap").fileTree("src/main/java") { include("dev/weft/api/**/*.java") })
    classpath = files(moduleSets.map { it.compileClasspath }, moduleSets.map { it.output })
    (options as StandardJavadocDocletOptions).apply {
        encoding = "UTF-8"
        charSet = "UTF-8"
        addBooleanOption("notimestamp", true)
        addBooleanOption("Xdoclint:all,-missing", true)
        addBooleanOption("Werror", true)
    }
}
tasks.named<dev.weft.shuttle.ValidateModJson>("validateModJson") {
    modOutput.from(moduleSets.map { it.output })
}
val assembledApi = tasks.jar.flatMap { it.archiveFile }
tasks.test {
    inputs.file(assembledApi).withPathSensitivity(PathSensitivity.NONE)
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOf("-Dweft.test.apiJar=${assembledApi.get().asFile}")
    })
}
tasks.named("runClient") { enabled = false }
tasks.named("runServer") { enabled = false }
tasks.named("runDatagen") { enabled = false }
