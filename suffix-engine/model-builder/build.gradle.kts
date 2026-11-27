plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

dependencies {
    implementation(project(":engine"))
    implementation(libs.zemberek.morphology)
    testImplementation(kotlin("test"))
}

application {
    mainClass.set("suffixchain.builder.MainKt")
    applicationDefaultJvmArgs = listOf("-Xmx3g")
}

tasks.test {
    useJUnitPlatform()
    maxHeapSize = "2g"
}
