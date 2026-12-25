plugins {
    id("java-library")
}

// Runs inside whatever Java the runtime pack carries: compiled for the oldest one.
tasks.named<JavaCompile>("compileJava") {
    options.release.set(8)
}

dependencies {
    compileOnly("org.slf4j:slf4j-api:2.0.13")
    testImplementation("org.slf4j:slf4j-api:2.0.13")
    testImplementation(libs.junit)
}

tasks.jar {
    archiveBaseName.set("millida-narrator")
    manifest {
        attributes(
            "Implementation-Title" to "Millida silent narrator",
            "Implementation-Version" to (project.version.toString()),
        )
    }
}
