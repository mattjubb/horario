plugins {
    `java-library`
    application
    alias(libs.plugins.shadow)
}

application {
    mainClass.set("com.compute.controlplane.ControlPlaneMain")
}

dependencies {
    implementation(project(":compute-scheduler"))
    implementation(project(":compute-ui"))
    implementation(libs.jackson.databind)
    runtimeOnly(libs.slf4j.simple)
}

tasks.named<Jar>("jar") {
    enabled = false
}

tasks.shadowJar {
    archiveClassifier.set("")
    archiveFileName.set("compute-control-plane-${project.version}.jar")
}

tasks.named("build") {
    dependsOn(tasks.shadowJar)
}

tasks.distZip { enabled = false }
tasks.distTar { enabled = false }
tasks.startScripts { enabled = false }
