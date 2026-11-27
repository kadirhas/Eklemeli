plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

dependencies {
    implementation(project(":engine"))
    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":engine")))
}

application {
    mainClass.set("suffixchain.cli.MainKt")
    applicationDefaultJvmArgs = listOf("-Xmx3g")
}

tasks.test {
    useJUnitPlatform()
}
