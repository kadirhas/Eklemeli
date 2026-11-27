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
}

tasks.named<JavaExec>("run") {
    standardInput = System.`in`
}

tasks.test {
    useJUnitPlatform()
}
