dependencies {
    api(project(":workflow-runtime"))
    api(project(":compute-workflows"))
    api(project(":ocp-client"))
    implementation(libs.jackson.yaml)
    implementation(libs.slf4j.api)
}
