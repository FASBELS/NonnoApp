package pe.nonno.backend

import pe.nonno.backend.requests.Role
import java.sql.DriverManager
import java.util.UUID

internal fun ensureTestAccount(
    url: String,
    databaseUser: String,
    databasePassword: String,
    id: UUID,
    role: Role
) {
    DriverManager.getConnection(url, databaseUser, databasePassword).use { connection ->
        connection.autoCommit = false
        try {
            connection.prepareStatement(
                "INSERT INTO users (id, role, status, display_name) " +
                    "VALUES (?, ?, 'MIGRATED', 'Cuenta de prueba') ON CONFLICT (id) DO NOTHING"
            ).use { statement ->
                statement.setObject(1, id)
                statement.setString(2, role.name)
                statement.executeUpdate()
            }
            val profile = if (role == Role.ELDER) "elder_profiles" else "volunteer_profiles"
            connection.prepareStatement(
                "INSERT INTO $profile (user_id) VALUES (?) ON CONFLICT (user_id) DO NOTHING"
            ).use { statement ->
                statement.setObject(1, id)
                statement.executeUpdate()
            }
            connection.commit()
        } catch (error: Exception) {
            connection.rollback()
            throw error
        }
    }
}
