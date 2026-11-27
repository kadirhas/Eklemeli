rootProject.name = "suffix-engine"

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        // Zemberek-NLP publishes its artifacts here, not on Maven Central.
        maven("https://raw.github.com/ahmetaa/maven-repo/master") {
            content { includeGroup("zemberek-nlp") }
        }
    }
}

include("engine", "model-builder", "cli")
