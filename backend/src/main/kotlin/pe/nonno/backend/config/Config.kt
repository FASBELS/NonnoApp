package pe.nonno.backend.config

data class ServerConfig(
    val host: String,
    val port: Int,
    val databaseUrl: String,
    val databaseUser: String,
    val databasePassword: String,
    val migrationLocation: String,
    val jwt: JwtSettings,
) {
    companion object {
        fun fromEnvironment(env: Map<String, String> = System.getenv()): ServerConfig {
            val password =
                env["NONNO_DB_PASSWORD"]?.takeIf { it.isNotBlank() }
                    ?: error("NONNO_DB_PASSWORD is required")
            val jwtSecret =
                env["NONNO_JWT_SECRET"]?.takeIf { it.length >= 32 }
                    ?: error("NONNO_JWT_SECRET must have at least 32 characters")
            return ServerConfig(
                host = env["NONNO_HOST"] ?: "127.0.0.1",
                port = (env["NONNO_PORT"] ?: "8080").toInt(),
                databaseUrl = env["NONNO_DB_URL"] ?: "jdbc:postgresql://127.0.0.1:5432/nonno",
                databaseUser = env["NONNO_DB_USER"] ?: "nonno",
                databasePassword = password,
                migrationLocation = env["NONNO_MIGRATION_LOCATION"] ?: "classpath:db/migration",
                jwt =
                    JwtSettings(
                        issuer = env["NONNO_JWT_ISSUER"] ?: "nonno-local",
                        audience = env["NONNO_JWT_AUDIENCE"] ?: "nonno-app",
                        secret = jwtSecret,
                    ),
            )
        }
    }
}

data class JwtSettings(val issuer: String, val audience: String, val secret: String)
