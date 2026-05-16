dependencies {
    api(project(":compute-model"))
    api(project(":kv-api"))
    api(libs.fabric8.kubernetes.client)
    implementation(libs.slf4j.api)
}
