plugins {
    kotlin("jvm") version "2.2.21"
    kotlin("plugin.serialization") version "2.2.21"
    `java-library`
    `maven-publish`
}

group = "io.stellair"
version = "0.1.0"

repositories {
    mavenCentral()
}

dependencies {
    // JSON is an implementation detail: no kotlinx.serialization types leak into the public API.
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}

kotlin {
    jvmToolchain(17)
}

java {
    withSourcesJar()
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            pom {
                name.set("stellair-read-only")
                description.set(
                    "Read-only Kotlin client for the STELLAVERSE IR (stellair) HTTP API: " +
                            "leaderboards, ghosts/replays and rival scores.",
                )
                url.set("https://ir.stellabms.xyz")
            }
        }
    }
}
