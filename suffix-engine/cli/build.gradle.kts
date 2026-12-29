plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

dependencies {
    implementation(project(":engine"))
    implementation(libs.kotlinx.serialization.json) // RecordingReader reads the lines of a recording
    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":engine")))
}

application {
    mainClass.set("suffixchain.cli.MainKt")
    applicationDefaultJvmArgs = listOf("-Xmx3g")
}

tasks.test {
    useJUnitPlatform()
    // ShippedTablesTest and HeldBackTest read the tables of this folder where it is set
    inputs.property("nextTables", System.getenv("NEXT_TABLES") ?: "")
}
