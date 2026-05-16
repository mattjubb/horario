plugins {
    `java-library`
    application
    alias(libs.plugins.shadow)
}

application {
    mainClass.set("com.compute.runner.RunnerMain")
}

dependencies {
    implementation(project(":compute-model"))
}

tasks.named<Jar>("jar") {
    enabled = false
}

tasks.shadowJar {
    archiveClassifier.set("")
    archiveFileName.set("compute-runner-${project.version}.jar")
}

tasks.named("build") {
    dependsOn(tasks.shadowJar)
}

tasks.distZip { enabled = false }
tasks.distTar { enabled = false }
tasks.startScripts { enabled = false }
