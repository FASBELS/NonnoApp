package pe.nonno.backend.emergency
object LocalTestDatabase {
    @JvmStatic fun connect() = org.jetbrains.exposed.sql.Database.connect(
        url = System.getenv("NONNO_QA_JDBC"),
        driver = "org.postgresql.Driver",
        user = System.getenv("NONNO_QA_USER"),
        password = System.getenv("NONNO_QA_PASSWORD"),
    )
}
