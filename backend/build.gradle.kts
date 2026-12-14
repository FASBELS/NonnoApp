plugins {
    kotlin("jvm")
    application
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass = "pe.nonno.backend.ApplicationKt"
}

val ktorVersion = libs.versions.ktorServer.get()
val exposedVersion = libs.versions.exposed.get()
val flywayVersion = libs.versions.flyway.get()

dependencies {
    implementation(project(":files-service"))
    implementation("org.eclipse.angus:jakarta.mail:2.0.5")
    implementation("io.ktor:ktor-server-call-id-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-call-logging-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-core-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-netty-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-auth-jwt-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:$ktorVersion")
    implementation("io.ktor:ktor-serialization-jackson-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-status-pages-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-websockets-jvm:$ktorVersion")
    implementation(
        "com.fasterxml.jackson.datatype:jackson-datatype-jsr310:${libs.versions.jackson.get()}",
    )
    implementation("org.jetbrains.exposed:exposed-core:$exposedVersion")
    implementation("org.jetbrains.exposed:exposed-jdbc:$exposedVersion")
    implementation("org.jetbrains.exposed:exposed-java-time:$exposedVersion")
    implementation("org.flywaydb:flyway-core:$flywayVersion")
    implementation("org.flywaydb:flyway-database-postgresql:$flywayVersion")
    implementation("org.postgresql:postgresql:${libs.versions.postgresJdbc.get()}")
    implementation("com.zaxxer:HikariCP:${libs.versions.hikari.get()}")
    implementation("ch.qos.logback:logback-classic:${libs.versions.logback.get()}")
}

tasks.register<JavaExec>("verifyEmergency") {
    group = "verification"
    description = "Exercises the emergency flow with PostgreSQL and simulated transports."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("pe.nonno.backend.emergency.EmergencyIntegrationCheck")
}

tasks.test {
    // Integration checks are executable via verifyEmergency, not JUnit test classes.
    failOnNoDiscoveredTests = false
}
