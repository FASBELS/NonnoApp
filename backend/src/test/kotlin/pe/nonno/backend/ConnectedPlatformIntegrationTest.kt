package pe.nonno.backend

import com.example.nonno.files.*
import com.fasterxml.jackson.databind.ObjectMapper
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.bodyAsText
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.CloseReason
import kotlinx.coroutines.withTimeout
import io.ktor.server.application.install
import io.ktor.http.*
import io.ktor.server.testing.testApplication
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import org.junit.jupiter.api.Assumptions.assumeTrue
import pe.nonno.backend.requests.PostgresRequestRepository
import pe.nonno.backend.requests.RequestService
import java.nio.ByteBuffer
import java.nio.file.Files
import java.sql.DriverManager
import java.util.UUID
import kotlin.test.*

class ConnectedPlatformIntegrationTest {
    private val json=ObjectMapper()
    @Test fun identityFilesOfflineContractOutboxAndRevocation() {
        assumeTrue(System.getenv("NONNO_TEST_DB_URL")!=null,"Set NONNO_TEST_DB_URL")
        val url=requireNotNull(System.getenv("NONNO_TEST_DB_URL"))
        val user=System.getenv("NONNO_TEST_DB_USER") ?: "nonno"
        val password=System.getenv("NONNO_TEST_DB_PASSWORD") ?: System.getenv("NONNO_DB_PASSWORD")
        val schema="nonno_connected_test_${UUID.randomUUID().toString().replace("-","")}"
        val scoped="$url${if('?' in url) '&' else '?'}currentSchema=$schema"
        fun connect()=DriverManager.getConnection(scoped,user,password)
        DriverManager.getConnection(url,user,password).use {it.createStatement().use {s->s.execute("CREATE SCHEMA $schema")}}
        val root=Files.createTempDirectory("nonno-connected-files")
        try {
            Flyway.configure().dataSource(url,user,password).schemas(schema).defaultSchema(schema).load().migrate()
            val identity=IdentityService(::connect,JwtSettings("connected-test","nonno","connected-test-secret-at-least-32-characters"))
            val files=PostgresFileRepository(::connect)
            val fileService=PrivateFileService(files,PrivateFileStorage(root),files::allowedReader)
            val service=RequestService(PostgresRequestRepository(Database.connect(scoped,driver="org.postgresql.Driver",user=user,password=password.orEmpty())))
            testApplication {
                application {module(AppComponents({true},service,JwtSettings("connected-test","nonno","connected-test-secret-at-least-32-characters"),
                    VolunteerService(JdbcVolunteerRepository(::connect)),identityService=identity,fileService=fileService,incidentReportService=IncidentReportService(::connect)))}
                suspend fun register(email:String,role:String):Pair<String,String> {
                    val response=client.post("/v1/auth/register") {contentType(ContentType.Application.Json)
                        setBody("""{"email":"$email","password":"SafePass123!","role":"$role","fullName":"Prueba $role","dataConsentAccepted":true}""")}
                    assertEquals(HttpStatusCode.Created,response.status,response.bodyAsText())
                    val data=json.readTree(response.bodyAsText());return data["token"].asText() to data["user"]["id"].asText()
                }
                val (elder,owner)=register("elder@example.test","ELDER")
                val (volunteer,_)=register("volunteer@example.test","VOLUNTEER")
                val (stranger,_)=register("other@example.test","ELDER")
                assertEquals(HttpStatusCode.Unauthorized,client.post("/v1/auth/login") {
                    contentType(ContentType.Application.Json);setBody("""{"email":"elder@example.test","password":"incorrect"}""")}.status)
                assertEquals(HttpStatusCode.OK,client.post("/v1/auth/login") {
                    contentType(ContentType.Application.Json);setBody("""{"email":"elder@example.test","password":"SafePass123!"}""")}.status)
                assertEquals(HttpStatusCode.OK,client.get("/v1/me"){bearerAuth(elder)}.status)
                assertEquals(HttpStatusCode.Forbidden,client.get("/v1/volunteer/nearby?latitude=-12&longitude=-77"){bearerAuth(volunteer)}.status)
                assertEquals(HttpStatusCode.NoContent,client.put("/v1/me/location-consent") {
                    bearerAuth(volunteer);contentType(ContentType.Application.Json);setBody("""{"accepted":true}""")}.status)
                val bytes=mp4()
                suspend fun upload(token:String,operation:String):io.ktor.client.statement.HttpResponse = client.post("/v1/files/AUDIO") {
                    bearerAuth(token);header("Idempotency-Key",operation)
                    setBody(MultiPartFormDataContent(formData {append("file",bytes,Headers.build {
                        append(HttpHeaders.ContentDisposition,"filename=\"nota.m4a\"");append(HttpHeaders.ContentType,"audio/mp4")})}))
                }
                val uploaded=upload(elder,"audio-op")
                assertEquals(HttpStatusCode.Created,uploaded.status,uploaded.bodyAsText())
                val audio=json.readTree(uploaded.bodyAsText())["id"].asText()
                assertEquals(audio,json.readTree(upload(elder,"audio-op").bodyAsText())["id"].asText())
                assertEquals(HttpStatusCode.NotFound,client.get("/v1/files/$audio"){bearerAuth(stranger)}.status)
                val operation=UUID.randomUUID()
                val draft="""{"operationId":"$operation","categoria":"ALIMENTOS","descripcion":"","referencia":"Puerta azul","consentimiento":true,"latitud":-12.0464,"longitud":-77.0428,"audioId":"$audio"}"""
                suspend fun create(token:String,body:String)=client.post("/v1/solicitudes") {
                    bearerAuth(token);contentType(ContentType.Application.Json);setBody(body)}
                assertEquals(HttpStatusCode.BadRequest,create(stranger,draft).status)
                val created=create(elder,draft)
                assertEquals(HttpStatusCode.Created,created.status,created.bodyAsText())
                val request=json.readTree(created.bodyAsText());val id=request["id"].asText()
                assertEquals(owner,request["propietarioId"].asText());assertEquals("ALIMENTOS",request["categoria"].asText())
                assertEquals("Puerta azul",request["referencia"].asText());assertEquals(audio,request["audioId"].asText())
                assertEquals(HttpStatusCode.OK,create(elder,draft).status)
                assertEquals(HttpStatusCode.Conflict,create(elder,draft.replace("Puerta azul","Otra puerta")).status)
                val recovered=client.get("/v1/solicitudes/por-operacion/$operation"){bearerAuth(elder)}
                assertEquals(id,json.readTree(recovered.bodyAsText())["id"].asText())
                assertEquals(HttpStatusCode.NotFound,client.get("/v1/solicitudes/por-operacion/$operation"){bearerAuth(stranger)}.status)
                assertEquals(HttpStatusCode.NotFound,client.get("/v1/files/$audio"){bearerAuth(volunteer)}.status)
                val nearby=client.get("/v1/volunteer/nearby?latitude=-12.0464&longitude=-77.0428"){bearerAuth(volunteer)}
                assertEquals(HttpStatusCode.OK,nearby.status)
                val discovered=json.readTree(nearby.bodyAsText())["items"]
                assertEquals(1,discovered.size());assertEquals(id,discovered[0]["id"].asText())
                assertFalse(discovered[0].has("description"));assertFalse(discovered[0].has("location"))
                suspend fun report(token: String?, request: String = id, reason: String = "OTHER", description: String = "Prueba de incidente") =
                    client.post("/v1/incident-reports") {
                        if (token != null) bearerAuth(token)
                        contentType(ContentType.Application.Json)
                        setBody(json.writeValueAsString(mapOf("requestId" to request, "reason" to reason, "description" to description)))
                    }
                assertEquals(HttpStatusCode.Unauthorized, report(null).status)
                assertEquals(HttpStatusCode.Forbidden, report(stranger).status)
                assertEquals(HttpStatusCode.Forbidden, report(volunteer).status)
                assertEquals(HttpStatusCode.BadRequest, report(elder, request="invalid").status)
                assertEquals(HttpStatusCode.BadRequest, report(elder, reason="INVALID").status)
                assertEquals(HttpStatusCode.BadRequest, report(elder, description="   ").status)
                assertEquals(HttpStatusCode.BadRequest, report(elder, description="x".repeat(2001)).status)
                assertEquals(HttpStatusCode.Forbidden, report(elder, request=UUID.randomUUID().toString()).status)
                val elderReport = report(elder, description="  Prueba del propietario  ")
                assertEquals(HttpStatusCode.Created, elderReport.status, elderReport.bodyAsText())
                assertEquals("OPEN", json.readTree(elderReport.bodyAsText())["status"].asText())
                assertEquals(HttpStatusCode.OK,client.put("/v1/requests/$id/accept"){bearerAuth(volunteer)}.status)
                val volunteerReport = report(volunteer, reason="SAFETY")
                assertEquals(HttpStatusCode.Created, volunteerReport.status, volunteerReport.bodyAsText())
                connect().use { db -> db.prepareStatement("SELECT reporter_id, request_id, description, status FROM incident_reports WHERE id=?").use { statement ->
                    statement.setObject(1, UUID.fromString(json.readTree(elderReport.bodyAsText())["id"].asText()))
                    statement.executeQuery().use { result ->
                        assertTrue(result.next())
                        assertEquals(owner, result.getString("reporter_id"))
                        assertEquals(id, result.getString("request_id"))
                        assertEquals("Prueba del propietario", result.getString("description"))
                        assertEquals("OPEN", result.getString("status"))
                    }
                } }
                connect().use { db -> db.createStatement().use { statement ->
                    statement.executeQuery("SELECT count(*) FROM incident_reports").use { result ->
                        result.next(); assertEquals(2, result.getInt(1))
                    }
                } }

                assertEquals(HttpStatusCode.OK,client.get("/v1/files/$audio"){bearerAuth(volunteer)}.status)
                assertEquals(HttpStatusCode.NotFound,client.get("/v1/files/$audio"){bearerAuth(stranger)}.status)
                assertEquals(HttpStatusCode.OK,client.patch("/v1/solicitudes/$id/estado") {
                    bearerAuth(elder);contentType(ContentType.Application.Json);setBody("""{"estado":"FINALIZADA"}""")}.status)
                assertEquals(HttpStatusCode.Created,client.post("/v1/requests/$id/rating") {
                    bearerAuth(elder);contentType(ContentType.Application.Json);setBody("""{"score":5}""")}.status)
                assertEquals(HttpStatusCode.NoContent,client.put("/v1/volunteer/location") {
                    bearerAuth(volunteer);contentType(ContentType.Application.Json)
                    setBody("""{"latitude":-12.0464,"longitude":-77.0428,"radiusKm":10}""")}.status)
                val nextDraft=draft.replace(operation.toString(),UUID.randomUUID().toString()).replace("\"audioId\":\"$audio\"","\"audioId\":null").replace("\"descripcion\":\"\"","\"descripcion\":\"Nueva ayuda\"")
                assertEquals(HttpStatusCode.Created,create(elder,nextDraft).status)
                val notices=NotificationService(::connect,"test-key").list(com.auth0.jwt.JWT.decode(volunteer).subject.let(UUID::fromString))
                assertTrue(notices.any {it["kind"]=="NEARBY_REQUEST"})
                val ws=createClient {install(WebSockets)}
                ws.webSocket("/v1/requests/events?after=4",request={bearerAuth(elder)}) {
                    assertEquals(HttpStatusCode.NoContent,client.post("/v1/auth/logout"){bearerAuth(elder)}.status)
                    assertEquals(CloseReason.Codes.VIOLATED_POLICY.code,withTimeout(5_000){closeReason.await()}?.code)
                }
                assertEquals(HttpStatusCode.Unauthorized,client.get("/v1/me"){bearerAuth(elder)}.status)
                connect().use {db->db.createStatement().use {s->
                    s.executeQuery("SELECT count(*) FROM requests").use {r->r.next();assertEquals(2,r.getInt(1))}
                    s.executeQuery("SELECT count(*) FROM request_events").use {r->r.next();assertEquals(4,r.getInt(1))}
                    s.executeQuery("SELECT count(*) FROM notification_jobs").use {r->r.next();assertEquals(7,r.getInt(1))}
                }}
                var delivered=0
                val notifications=NotificationService(::connect,"separate-test-encryption-key",PushSender {token,_,_->
                    assertEquals("test-device-token-at-least-twenty-characters",token);delivered++;200})
                notifications.register(UUID.fromString(owner),"test-device-token-at-least-twenty-characters")
                notifications.register(UUID.fromString(owner),"test-device-token-at-least-twenty-characters")
                assertTrue(notifications.dispatchOne());assertEquals(1,delivered)
                connect().use {db->db.createStatement().use {s->
                    s.executeQuery("SELECT count(*) FROM notification_devices").use {r->r.next();assertEquals(1,r.getInt(1))}
                    s.executeQuery("SELECT token_ciphertext FROM notification_devices").use {r->r.next();assertFalse(String(r.getBytes(1)).contains("test-device-token"))}
                    s.executeQuery("SELECT count(*) FROM notification_attempts WHERE outcome='SENT'").use {r->r.next();assertEquals(1,r.getInt(1))}
                }}
            }
        } finally {
            DriverManager.getConnection(url,user,password).use {it.createStatement().use {s->s.execute("DROP SCHEMA $schema CASCADE")}}
            Files.walk(root).use {paths->paths.sorted(Comparator.reverseOrder()).forEach {Files.deleteIfExists(it)}}
        }
    }
    @Test fun passwordSaltAndVerification() {
        val one=Passwords.hash("SafePass123!");val two=Passwords.hash("SafePass123!")
        assertNotEquals(one,two);assertTrue(Passwords.verify("SafePass123!",one));assertFalse(Passwords.verify("wrong",one))
    }
    private fun mp4():ByteArray {
        fun box(type:String,data:ByteArray)=ByteBuffer.allocate(data.size+8).putInt(data.size+8).put(type.toByteArray()).put(data).array()
        val mvhd=ByteBuffer.allocate(20).putInt(0).putInt(0).putInt(0).putInt(1000).putInt(5000).array()
        val handler=ByteBuffer.allocate(12).putInt(0).putInt(0).put("soun".toByteArray()).array()
        return box("ftyp","isom0000".toByteArray())+box("moov",box("mvhd",mvhd)+box("trak",box("mdia",box("hdlr",handler))))+box("mdat",byteArrayOf(1,2))
    }
}
