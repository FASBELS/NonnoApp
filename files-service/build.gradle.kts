plugins { alias(libs.plugins.kotlin.jvm) }

val ktor = libs.versions.ktorServer.get()
val exposed = libs.versions.exposed.get()
dependencies {
    implementation("io.ktor:ktor-server-core-jvm:$ktor")
    implementation("io.ktor:ktor-server-auth-jwt-jvm:$ktor")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:$ktor")
    implementation("io.ktor:ktor-serialization-gson-jvm:$ktor")
    implementation("org.jetbrains.exposed:exposed-core:$exposed")
    implementation("org.jetbrains.exposed:exposed-jdbc:$exposed")
    runtimeOnly("org.postgresql:postgresql:42.7.7")
    testImplementation(libs.junit)
    testImplementation("io.ktor:ktor-server-test-host-jvm:$ktor")
    testImplementation("com.h2database:h2:2.3.232")
}
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
tasks.test { useJUnit() }
