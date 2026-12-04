pluginManagement {
    repositories {
        // Maven Central only: the Kotlin plugin markers live there too, and it is
        // reachable in networks where the Gradle Plugin Portal TLS handshake fails.
        mavenCentral()
    }
}

rootProject.name = "stellair-read-only"
