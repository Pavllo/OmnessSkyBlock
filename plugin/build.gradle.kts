plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

group = "net.omnessempire"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }

val paperApi = "io.papermc.paper:paper-api:1.21.11-R0.1-20261212.192922-92"

/** Pure Java terrain generator. It sees the plugin classes (schematic format, farm layouts) but no resources. */
val generator: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output.classesDirs
    runtimeClasspath += sourceSets.main.get().output.classesDirs
}

dependencies {
    compileOnly(paperApi)
    implementation("org.xerial:sqlite-jdbc:3.55.0.0")
    implementation("com.mysql:mysql-connector-j:9.7.0")
    "generatorImplementation"("org.yaml:snakeyaml:2.2")

    testImplementation(paperApi)
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v1.21:4.116.3")
    testImplementation(platform("org.junit:junit-bom:6.0.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("net.kyori:adventure-nbt:5.2.0")
    testImplementation(generator.output)
    testImplementation("org.yaml:snakeyaml:2.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val generated = layout.buildDirectory.dir("generated/schematics")
val javaLauncher21 = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(21) }

fun JavaExec.tool(name: String) {
    group = "terrain"
    classpath = generator.runtimeClasspath
    mainClass = "net.omnessempire.skyblock.generator.$name"
    javaLauncher = javaLauncher21
    jvmArgs("-Xmx3g", "-Djava.awt.headless=true")
}

val generateSchematics by tasks.registering(JavaExec::class) {
    tool("GenerateMain")
    description = "Builds every .schem and the manifest from code."
    inputs.files("src/main/resources/farme.yml", "src/main/resources/garden.yml")
    outputs.dir(generated)
    outputs.cacheIf { true }
    args("src/main/resources", generated.get().asFile.path)
}

val verifySchematics by tasks.registering(JavaExec::class) {
    tool("VerifyMain")
    description = "Re-reads every .schem and checks states, support, water, walkability and checksums."
    inputs.dir(generated)
    val report = layout.buildDirectory.file("reports/schematics/verify.md")
    outputs.file(report)
    dependsOn(generateSchematics)
    args("src/main/resources", generated.get().asFile.path, report.get().asFile.path)
}

val renderSchematics by tasks.registering(JavaExec::class) {
    tool("RenderMain")
    description = "Renders PNG previews from the re-read .schem files."
    inputs.dir(generated)
    val out = layout.buildDirectory.dir("renders")
    outputs.dir(out)
    dependsOn(generateSchematics)
    args(generated.get().asFile.path, out.get().asFile.path)
}

sourceSets.main { resources.srcDir(files(generated).builtBy(generateSchematics)) }

tasks.processResources {
    exclude("previews/**")
    filesMatching("plugin.yml") { expand("version" to project.version) }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
    options.compilerArgs.add("-Xlint:deprecation,unchecked")
}

tasks.test {
    useJUnitPlatform()
    dependsOn(verifySchematics)
    maxHeapSize = "3g"
    maxParallelForks = 4
    systemProperty("schematics.dir", generated.get().asFile.path)
    listOf("OSB_MYSQL_HOST", "OSB_MYSQL_PORT").forEach { inputs.property(it, System.getenv(it) ?: "") }
    testLogging { events("failed", "skipped"); showStandardStreams = false }
}

tasks.shadowJar {
    archiveClassifier = ""
    relocate("com.mysql", "net.omnessempire.skyblock.lib.mysql")
    exclude("com/google/protobuf/**", "google/protobuf/**", "META-INF/maven/**")
    mergeServiceFiles()
}
tasks.jar { archiveClassifier = "thin" }
tasks.assemble { dependsOn(tasks.shadowJar) }

val assembleDistribution by tasks.registering(Sync::class) {
    group = "distribution"
    description = "Collects the final JAR, schematics, previews and renders under ../dist."
    dependsOn(verifySchematics)
    into("../dist")
    from(tasks.shadowJar)
    from(generated.map { it.dir("schematics") }) { into("schematics") }
    from(generated.map { it.dir("previews") }) { into("previews") }
    from(renderSchematics) { into("renders") }
    from(layout.buildDirectory.file("reports/schematics/verify.md")) { rename { "SCHEMATICS-VERIFY.md" } }
}
