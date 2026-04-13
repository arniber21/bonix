plugins {
    id("java")
    id("application")
    id("org.graalvm.buildtools.native") version "0.11.1"
}

group = "ag2583.sz684.clm357.amh445"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

application {
    mainClass.set("ag2583.sz684.clm357.amh445.Main")
    applicationName = "etac"
}

graalvmNative {
    binaries {
        named("main") {
            imageName.set(application.applicationName)
            mainClass.set(application.mainClass.get())
            buildArgs.add("--no-fallback")
            buildArgs.add("-O3")
            buildArgs.add("--pgo=${layout.projectDirectory.file("default.iprof").asFile.absolutePath}")
            resources.autodetect()
            toolchainDetection.set(false)
        }
    }
}

// Configuration for JFlex and CUP tools
configurations {
    create("jflex")
    create("cup")
}

dependencies {
    // CLI library - picocli is annotation-based and very clean
    implementation("info.picocli:picocli:4.7.7")
    annotationProcessor("info.picocli:picocli-codegen:4.7.7")

    // JFlex and CUP tools (for code generation)
    "jflex"("de.jflex:jflex:1.9.1")
    "cup"("com.github.vbmacher:java-cup:11b-20160615-1")

    // CUP runtime (needed by generated parser at runtime)
    implementation("com.github.vbmacher:java-cup-runtime:11b-20160615-1")

    // GraalVM collections (Pair, etc.) — explicit dep so any JDK works
    testImplementation("org.graalvm.sdk:collections:24.1.1")

    // Testing frameworks
    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    // Fuzzing
    implementation(
        group = "com.code-intelligence",
        name = "jazzer-junit",
        version = "0.29.1"
    )

    // Property-based testing
    testImplementation("net.jqwik:jqwik:1.8.2")

    // Better assertions in tests
    testImplementation("org.assertj:assertj-core:3.24.2")

    // Mockito for unit testing
    testImplementation("org.mockito:mockito-core:5.8.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.8.0")
}

// Custom task to generate lexer with JFlex
tasks.register<JavaExec>("generateJflex") {
    group = "build"
    description = "Generate lexer from JFlex specification"

    val inputFile = file("src/main/jflex/lexer.flex")
    val outputDir = file("src/main/java/ag2583/sz684/clm357/amh445/bonix/lexer")

    inputs.file(inputFile)
    outputs.dir(outputDir)

    classpath = configurations["jflex"]
    mainClass.set("jflex.Main")
    args = listOf(
        "-d", outputDir.absolutePath,
        inputFile.absolutePath
    )

    doFirst {
        outputDir.mkdirs()
    }
}

// Custom task to generate parser with CUP
tasks.register<JavaExec>("generateCup") {
    group = "build"
    description = "Generate parser from CUP specification"

    val inputFile = file("src/main/cup/parser.cup")
    val outputDir = file("src/main/java/ag2583/sz684/clm357/amh445/bonix/parser")

    inputs.file(inputFile)
    outputs.dir(outputDir)

    classpath = configurations["cup"]
    mainClass.set("java_cup.Main")
    args = listOf(
        "-destdir", outputDir.absolutePath,
        "-parser", "Parser",
        "-symbols", "Symbols",
        "-package", "ag2583.sz684.clm357.amh445.bonix.parser",
        inputFile.absolutePath
    )

    doFirst {
        outputDir.mkdirs()
    }
}

// Add generated sources to compilation
sourceSets {
    main {
        java {
            srcDirs(
                "src/main/java",
                "build/generated/sources/jflex/java/main",
                "build/generated/sources/cup/java/main"
            )
        }
    }
}

tasks.test {
    useJUnitPlatform {
        excludeTags("docker-asm")
    }
}

tasks.register<Test>("asmDockerTest") {
    group = "verification"
    description = "Run Docker-backed Intel assembly execution tests"
    dependsOn("testClasses")
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform {
        includeTags("docker-asm")
    }
    shouldRunAfter(tasks.test)
}

tasks.register("testAll") {
    group = "verification"
    description = "Run fast unit tests and Docker-backed Intel assembly execution tests"
    dependsOn(tasks.test, "asmDockerTest")
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Aproject=${project.group}/${project.name}")
}

// Run eth test harness for pa2
tasks.register<Exec>("ethTest") {
    group = "verification"
    description = "Run eth test harness against pa2 test script"
    dependsOn("installDist")

    workingDir = projectDir
    commandLine("./eth/eth", "-compilerpath", ".", "eth/tests/pa2/ethScript")
}

// Build the Docker image from the project Dockerfile
tasks.register<Exec>("dockerBuild") {
    group = "docker"
    description = "Build the Docker test image from the project Dockerfile"
    workingDir = projectDir
    commandLine("docker", "build", "-t", "bonix-test", ".")
}

// Run eth test harness inside Docker
tasks.register<Exec>("dockerEthTest") {
    group = "docker"
    description = "Run eth test harness inside Docker container"
    dependsOn("dockerBuild")
    workingDir = projectDir
    commandLine(
        "docker", "run", "--rm",
        "-v", "${projectDir}:/home/student/bonix",
        "-w", "/home/student/bonix",
        "bonix-test",
        "bash", "-c", "./eth/eth -compilerpath . eth/tests/pa2/ethScript"
    )
}

// Run JUnit tests inside Docker
tasks.register<Exec>("dockerUnitTest") {
    group = "docker"
    description = "Run JUnit tests inside Docker container"
    dependsOn("dockerBuild")
    workingDir = projectDir
    commandLine(
        "docker", "run", "--rm",
        "-v", "${projectDir}:/home/student/bonix",
        "-w", "/home/student/bonix",
        "bonix-test",
        "bash", "-c", "gradle --no-daemon test"
    )
}

// Run all tests inside Docker
tasks.register("dockerTestAll") {
    group = "docker"
    description = "Run all tests (JUnit + eth) inside Docker container"
    dependsOn("dockerUnitTest", "dockerEthTest")
}

// Custom task to clean generated sources
tasks.register("cleanGenerated") {
    doLast {
        delete("build/generated")
    }
}

tasks.clean {
    dependsOn("cleanGenerated")
}

// Make compileJava depend on code generation tasks (when spec files exist)
tasks.named("compileJava") {
    val jflexSpec = file("src/main/jflex/lexer.flex")
    val cupSpec = file("src/main/cup/parser.cup")

    if (jflexSpec.exists()) {
        dependsOn("generateJflex")
    }
    if (cupSpec.exists()) {
        dependsOn("generateCup")
    }
}
