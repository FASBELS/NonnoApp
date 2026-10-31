package pe.nonno.backend

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assumptions.assumeTrue
import pe.nonno.backend.requests.Role
import java.sql.DriverManager
import java.util.UUID
import kotlin.test.*

class UpgradeIntegrationTest {
    @Test fun versionEightPreservesExistingRequestsMediaAndChecksums() {
        assumeTrue(System.getenv("NONNO_TEST_DB_URL")!=null,"Set NONNO_TEST_DB_URL")
        val url=requireNotNull(System.getenv("NONNO_TEST_DB_URL"))
        val user=System.getenv("NONNO_TEST_DB_USER") ?: "nonno"
        val password=System.getenv("NONNO_TEST_DB_PASSWORD") ?: System.getenv("NONNO_DB_PASSWORD")
        val schema="nonno_upgrade_test_${UUID.randomUUID().toString().replace("-","")}"
        val scoped="$url${if('?' in url) '&' else '?'}currentSchema=$schema"
        DriverManager.getConnection(url,user,password).use {it.createStatement().use {s->s.execute("CREATE SCHEMA $schema")}}
        try {
            val baseline=Flyway.configure().dataSource(url,user,password).schemas(schema).defaultSchema(schema).target("7").load()
            assertEquals(7,baseline.migrate().migrationsExecuted)
            val checksums=baseline.info().applied().associate {it.version.version to it.checksum}
            val owner=UUID.randomUUID();val id=UUID.randomUUID();val file=UUID.randomUUID()
            ensureTestAccount(scoped,user,password,owner,Role.ELDER)
            DriverManager.getConnection(scoped,user,password).use {db->
                db.prepareStatement("""INSERT INTO requests(id,owner_id,operation_id,payload_hash,category,description,latitude,longitude,status,created_at,updated_at)
                    VALUES (?,?,?,?,'compras','Datos anteriores',-12,-77,'PENDIENTE',now(),now())""").use {
                    it.setObject(1,id);it.setObject(2,owner);it.setObject(3,UUID.randomUUID());it.setString(4,"0".repeat(64));it.executeUpdate()
                }
                db.prepareStatement("""INSERT INTO private_files(id,owner_id,kind,storage_key,media_type,size_bytes,checksum_sha256)
                    VALUES (?,?,'VOICE_NOTE','legacy/note.m4a','audio/mp4',100,?)""").use {
                    it.setObject(1,file);it.setObject(2,owner);it.setString(3,"0".repeat(64));it.executeUpdate()
                }
            }
            val latest=Flyway.configure().dataSource(url,user,password).schemas(schema).defaultSchema(schema).load()
            assertEquals(1,latest.migrate().migrationsExecuted)
            assertEquals(checksums,latest.info().applied().filter {it.version.version!="8"}.associate {it.version.version to it.checksum})
            DriverManager.getConnection(scoped,user,password).use {db->
                db.prepareStatement("SELECT description,reference,location_consent FROM requests WHERE id=?").use {
                    it.setObject(1,id);it.executeQuery().use {r->assertTrue(r.next());assertEquals("Datos anteriores",r.getString(1));assertEquals("",r.getString(2));assertFalse(r.getBoolean(3))}
                }
                db.prepareStatement("SELECT storage_key,operation_id,extension FROM private_files WHERE id=?").use {
                    it.setObject(1,file);it.executeQuery().use {r->assertTrue(r.next());assertEquals("legacy/note.m4a",r.getString(1));assertNull(r.getString(2));assertNull(r.getString(3))}
                }
            }
        } finally {DriverManager.getConnection(url,user,password).use {it.createStatement().use {s->s.execute("DROP SCHEMA $schema CASCADE")}}}
    }
}
