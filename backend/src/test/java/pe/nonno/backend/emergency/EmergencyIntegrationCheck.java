package pe.nonno.backend.emergency;

import com.auth0.jwt.JWT;
import java.sql.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.regex.*;
import kotlin.jvm.functions.Function0;
import pe.nonno.backend.config.JwtSettings;
import pe.nonno.backend.emergency.*;
import pe.nonno.backend.identity.*;
import pe.nonno.backend.notifications.NotificationService;
import pe.nonno.backend.requests.*;

public final class EmergencyIntegrationCheck {
    static final String SECRET = "codex-test-1123-this-is-an-isolated-backend-key";
    private static final String URL = System.getenv("NONNO_QA_JDBC");
    private static final Function0<Connection> CONNECT = () -> {
        try {
            return DriverManager.getConnection(URL, System.getenv("NONNO_QA_USER"), System.getenv("NONNO_QA_PASSWORD"));
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    };

    static void check(boolean actual, String label) {
        if (!actual) throw new AssertionError(label);
        System.out.println("PASS " + label);
    }

    static void rejects(int status, Runnable action, String label) {
        try {
            action.run();
            throw new AssertionError("Expected rejection: " + label);
        } catch (AuthProblem problem) {
            check(problem.getStatus() == status, label);
        }
    }

    static String testPhoto() {
        try {
            var out = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(16,16,java.awt.image.BufferedImage.TYPE_INT_RGB),"jpg",out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch(java.io.IOException e) { throw new RuntimeException(e); }
    }

    static final Map<String, String> mail = new HashMap<>();

    static SessionBody register(IdentityService identities, Role role, String suffix, String phone) {
        String email = suffix + "@example.test";
        String dni = role == Role.VOLUNTEER ? (suffix.startsWith("unrelated") ? "00000002" : "00000001") : null;
        if (dni == null) identities.sendCode(email);
        else identities.sendDemoCode(dni, email.toUpperCase(Locale.ROOT));
        String name = dni == null ? suffix : identities.demoIdentity(dni).getNombre();
        return identities.register(new Registration(role.name(), name, email, phone, "FakeTestPassword1123", true, testPhoto(), mail.get(email), dni));
    }

    public static void main(String[] args) throws Exception {
        if (URL == null || !URL.matches("jdbc:postgresql://(?:127\\.0\\.0\\.1|localhost):[0-9]+/[a-z0-9_]+_qa")) {
            throw new IllegalArgumentException("Set NONNO_QA_JDBC to a disposable local PostgreSQL database ending in _qa.");
        }
        org.flywaydb.core.Flyway.configure()
            .dataSource(URL, System.getenv("NONNO_QA_USER"), System.getenv("NONNO_QA_PASSWORD"))
            .locations("classpath:db/migration")
            .load().migrate();
        String stamp = Long.toUnsignedString(System.nanoTime(), 36);
        long numericStamp = Math.floorMod(System.nanoTime(), 10_000_000L);
        String elderDni = String.format("1%07d", numericStamp);
        String volunteerDni = String.format("1%07d", (numericStamp + 1) % 10_000_000L);
        String elderPhone = String.format("9%08d", numericStamp);
        String volunteerPhone = String.format("9%08d", (numericStamp + 1) % 100_000_000L);
        String unrelatedPhone = String.format("9%08d", (numericStamp + 2) % 100_000_000L);
        String wrongPhone = String.format("9%08d", (numericStamp + 3) % 100_000_000L);
        JwtSettings settings = new JwtSettings("nonno-test", "nonno-app", SECRET);
        String first = "volunteer-" + stamp + "@example.test";
        String second = "unrelated-" + stamp + "@example.test";
        IdentityService ids = new IdentityService(CONNECT, settings, mail::put,
            Map.of("00000001", first, "00000002", second));
        rejects(403, () -> ids.sendDemoCode("00000001", second), "wrong inbox rejected before sending");
        rejects(403, () -> ids.sendDemoCode("00000003", first), "blocked DNI cannot request code");
        rejects(503, () -> new IdentityService(CONNECT, settings, mail::put, Map.of())
            .sendDemoCode("00000001", first), "missing destination fails closed");
        check(mail.isEmpty(), "no mail sent to unapproved recipients");
        String demoName = ids.demoIdentity("00000001").getNombre();
        rejects(403, () -> ids.register(new Registration("VOLUNTEER", demoName, second, "",
            "FakeTestPassword1123", true, testPhoto(), "123456", "00000001")), "wrong email rejected at registration");
        String probe = "probe-" + stamp + "@example.test";
        IdentityService probeIds = new IdentityService(CONNECT, settings, mail::put, Map.of("00000001", probe));
        probeIds.sendCode(probe);
        rejects(422, () -> probeIds.register(new Registration("VOLUNTEER", demoName, probe, "",
            "FakeTestPassword1123", true, testPhoto(), mail.get(probe), "00000001")), "ordinary code cannot verify a DNI");
        String other = "other-" + stamp + "@example.test";
        new IdentityService(CONNECT, settings, mail::put, Map.of("00000002", other)).sendDemoCode("00000002", other);
        IdentityService reassigned = new IdentityService(CONNECT, settings, mail::put, Map.of("00000001", other));
        rejects(422, () -> reassigned.register(new Registration("VOLUNTEER", demoName, other, "",
            "FakeTestPassword1123", true, testPhoto(), mail.get(other), "00000001")), "code cannot move between DNIs");
        rejects(404, () -> ids.demoIdentity("00000007"), "unknown demo DNI");
        rejects(400, () -> ids.demoIdentity("12345678"), "only demo numbers accepted");
        check(ids.demoIdentity("00000004").getPoliciales(), "police flag");
        check(ids.demoIdentity("00000005").getJudiciales(), "judicial flag");
        for (String dni : List.of("00000003", "00000004", "00000005", "00000001")) {
            String name = dni.equals("00000001") ? "Incorrect name" : ids.demoIdentity(dni).getNombre();
            rejects(403, () -> ids.register(new Registration("VOLUNTEER", name, "demo@example.test", "",
                "FakeTestPassword1123", true, null, "", dni)), "blocked record or mismatched name " + dni);
        }
        String address = "code-" + stamp + "@example.test";
        ids.sendCode(address.toUpperCase(Locale.ROOT));
        String codeSent = mail.get(address);
        check(codeSent.matches("[0-9]{6}"), "email receives a six digit code");
        rejects(429, () -> ids.sendCode(address), "email resend throttled");
        Registration verified = new Registration("ELDER","Email test",address,"","FakeTestPassword1123",true,testPhoto(),codeSent);
        rejects(422, () -> ids.register(new Registration("ELDER","Email test",address,"","FakeTestPassword1123",true,testPhoto())),
            "registration requires verification");
        var emailUser = ids.register(verified).getUser();
        rejects(422, () -> ids.register(verified), "email code cannot be reused");
        String changed = "changed-" + address;
        ids.sendCode(changed);
        rejects(422, () -> ids.update(emailUser.getId(),new ProfileUpdate("Email test",changed,"")),
            "new address requires verification");
        check(changed.equals(ids.update(emailUser.getId(),new ProfileUpdate("Email test",changed,mail.get(changed))).getEmail()),
            "profile accepts verified address");
        SessionBody elderSession = register(ids, Role.ELDER, "elder-" + stamp, elderPhone);
        SessionBody volunteerSession = register(ids, Role.VOLUNTEER, "volunteer-" + stamp, "");
        SessionBody unrelatedSession = register(ids, Role.VOLUNTEER, "unrelated-" + stamp, unrelatedPhone);
        check(ids.photo(elderSession.getUser().getId()).getPhotoBase64().equals(testPhoto()), "registration stores photo bytes in PostgreSQL");
        ids.updatePhoto(elderSession.getUser().getId(), new PhotoBody(testPhoto()));
        rejects(400, () -> ids.updatePhoto(elderSession.getUser().getId(),new PhotoBody("invalid")), "invalid photo rejected");
        check(ids.photo(elderSession.getUser().getId()).getPhotoBase64().equals(testPhoto()), "invalid update preserves previous photo");
        rejects(400, () -> ids.register(new Registration("ELDER","Missing photo","missing-"+stamp+"@example.test","","FakeTestPassword1123",true,null)), "new registration requires photo");
        Actor elder = new Actor(elderSession.getUser().getId(), Role.ELDER);
        Actor volunteer = new Actor(volunteerSession.getUser().getId(), Role.VOLUNTEER);
        Actor unrelated = new Actor(unrelatedSession.getUser().getId(), Role.VOLUNTEER);
        var refreshed = ids.refresh(new RefreshCredentials(elderSession.getRefreshToken()));
        check(refreshed.getUser().getId().equals(elder.getId()), "session refresh keeps the elder account");
        var volunteerRefresh = ids.refresh(new RefreshCredentials(volunteerSession.getRefreshToken()));
        check(volunteerRefresh.getRefreshExpiresAt() > volunteerRefresh.getExpiresAt(), "volunteer refresh lifetime exceeds access lifetime");
        rejects(401, () -> ids.refresh(new RefreshCredentials("x".repeat(43))), "invalid refresh token rejected");

        AtomicReference<String> lastSms = new AtomicReference<>();
        AtomicReference<String> smsTo = new AtomicReference<>();
        AtomicInteger pushes = new AtomicInteger();
        List<String> sent = new ArrayList<>();
        NotificationService notifications = new NotificationService(CONNECT, SECRET, (token, id, kind) -> {
            pushes.incrementAndGet();
            sent.add(token + "|" + id + "|" + kind);
            return 200;
        });
        EmergencyService service = new EmergencyService(CONNECT, SECRET, notifications);
        service.registerIdentity(elder, new EmergencyIdentity(elderDni, ""));
        service.registerIdentity(volunteer, new EmergencyIdentity(volunteerDni, volunteerPhone));
        check(service.roster(elder).getContacts().isEmpty(), "no trusted contact before verification");
        rejects(403, () -> service.challenge(elder, new LinkRequest(elderDni, volunteerDni, volunteerPhone)), "elder cannot request next-role link");
        rejects(400, () -> service.challenge(volunteer, new LinkRequest(elderDni, volunteerDni, wrongPhone)), "wrong account phone rejected");
        LinkChallenge challenge = service.challenge(volunteer, new LinkRequest(elderDni, volunteerDni, volunteerPhone));
        check(lastSms.get() == null, "contact request does not send SMS");
        check(service.roster(elder).getPending().getFirst().getId().equals(challenge.getId()), "elder can retrieve pending request without notification");
        check(service.roster(volunteer).getPending().getFirst().getId().equals(challenge.getId()), "volunteer can resume pending request");
        check(service.challenge(volunteer, new LinkRequest(elderDni, volunteerDni, volunteerPhone)).getId().equals(challenge.getId()), "repeat request reuses existing challenge");
        rejects(403, () -> service.reveal(volunteer, challenge.getId()), "volunteer cannot reveal code");
        rejects(400, () -> service.verify(volunteer, new LinkCode(challenge.getId(), "000000")), "code cannot be redeemed before elder reveals it");
        String code = service.reveal(elder, challenge.getId()).getCode();
        check(code.matches("[0-9]{6}"), "elder sees six-digit code");
        check(service.reveal(elder, challenge.getId()).getCode().equals(code), "reopening request preserves code");
        String incorrect = "000000".equals(code) ? "999999" : "000000";
        notifications.register(elder.getId(), "simulated-elder-device-token-123");
        check(service.dispatchContact(), "contact notification dispatched from persistent request");
        check(sent.getLast().endsWith("|CONTACT_REQUEST:" + elder.getId()), "notification targets elder account only");
        check(!sent.getLast().contains(code), "push does not contain secret code");
        check(!service.dispatchContact(), "contact notification is not duplicated");
        pushes.set(0);
        sent.clear();
        rejects(400, () -> service.verify(unrelated, new LinkCode(challenge.getId(), code)), "another volunteer cannot redeem code");
        rejects(400, () -> service.verify(volunteer, new LinkCode(challenge.getId(), incorrect)), "wrong verification code rejected");
        service.verify(volunteer, new LinkCode(challenge.getId(), code));
        rejects(400, () -> service.verify(volunteer, new LinkCode(challenge.getId(), code)), "used verification code rejected");
        check(service.roster(elder).getContacts().getFirst().getPhone().equals("+51" + volunteerPhone), "elder roster includes synced fallback phone");
        check(service.roster(volunteer).getContacts().getFirst().getPhone() == null, "volunteer roster does not expose elder phone");
        service.saveSettings(elder, new EmergencySettings("  Necesito ayuda.  ", "  Referencia de prueba  "));
        check(service.roster(elder).getSettings().getMessage().equals("Necesito ayuda."),
            "settings persist and trim whitespace");
        check(service.roster(volunteer).getSettings() == null, "volunteer roster does not expose address");
        rejects(403, () -> service.saveSettings(volunteer, new EmergencySettings("SOS", "")),
            "volunteer cannot change the elder settings");
        rejects(400, () -> service.saveSettings(elder, new EmergencySettings("A".repeat(321), "")),
            "message length limit enforced");
        service.setPrimary(elder, volunteer.getId());
        check(service.roster(elder).getPrimaryId().equals(volunteer.getId()), "primary contact persists");
        rejects(403, () -> service.setPrimary(volunteer, elder.getId()), "volunteer cannot change elder primary");

        String deviceToken = "simulated-device-token-123";
        notifications.register(volunteer.getId(), deviceToken);
        notifications.register(elder.getId(), "simulated-elder-device-token-123");
        notifications.register(unrelated.getId(), "unrelated-device-token-123");
        UUID alert = UUID.randomUUID();
        check(service.activate(elder, alert, -12.0464, -77.0428).getRecipients() == 1, "online alert targets verified volunteers");
        check(service.sentAlerts(elder).stream().anyMatch(row -> row.getId().equals(alert)), "elder can retrieve sent alerts in requests");
        rejects(403, () -> service.sentAlerts(volunteer), "volunteer cannot read elder sent alerts");
        check(service.inbox(volunteer).stream().anyMatch(row -> row.getId().equals(alert)), "linked volunteer retrieves alert without a radius or location filter");
        var inboxAlert = service.inbox(volunteer).stream().filter(row -> row.getId().equals(alert)).findFirst().orElseThrow();
        check(inboxAlert.getLatitude() == -12.0464 && inboxAlert.getLongitude() == -77.0428,
            "inbox exposes the emergency location captured when the elder sent the alert");
        check(service.inbox(unrelated).isEmpty(), "unrelated volunteer cannot read emergency details");
        rejects(403, () -> service.inbox(elder), "elder cannot read volunteer inbox");
        check(service.activate(elder, alert, null, null).getRecipients() == 1, "same alert is idempotent");
        rejects(429, () -> service.activate(elder, UUID.randomUUID(), null, null), "independent duplicate alert throttled");
        rejects(403, () -> service.activate(volunteer, UUID.randomUUID(), null, null), "volunteer cannot send elder alert");
        check(service.dispatchOne(), "persisted alert dispatched");
        check(pushes.get() == 1 && sent.getFirst().startsWith(deviceToken + "|" + alert + "|EMERGENCY:" + volunteer.getId() + ":"),
            "push addresses only linked volunteer");
        check(!service.dispatchOne(), "no duplicate push job");
        service.receive(unrelated, alert);
        check(service.status(elder, alert).getReceived() == 0, "unrelated account cannot acknowledge");
        service.receive(volunteer, alert);
        check(service.status(elder, alert).getReceived() == 1, "linked account acknowledges reception");
        check(service.status(elder, alert).getReceivedIds().equals(List.of(volunteer.getId())),
            "SMS fallback can exclude confirmed recipients");
        rejects(404, () -> service.confirmOnTheWay(unrelated, alert), "unlinked volunteer cannot confirm going to an emergency");
        service.confirmOnTheWay(volunteer, alert);
        check(service.sentAlerts(elder).stream().filter(row -> row.getId().equals(alert))
            .flatMap(row -> row.getContacts().stream()).anyMatch(SentAlertContact::getConfirmed),
            "requests list reports human confirmation separately from delivery");
        check(service.inbox(volunteer).stream().filter(row -> row.getId().equals(alert)).findFirst().orElseThrow().getConfirmed(),
            "volunteer confirmation is persisted in the alert inbox");
        check(sent.stream().anyMatch(item -> item.startsWith("simulated-elder-device-token-123|" + alert + "|EMERGENCY_CONFIRMED:" + elder.getId() + ":")),
            "confirmation push tells the elder that the trusted contact is on the way");
        int pushesAfterConfirmation = pushes.get();
        service.confirmOnTheWay(volunteer, alert);
        check(pushes.get() == pushesAfterConfirmation, "repeated confirmation does not send duplicate notifications");
        try (Connection db = CONNECT.invoke(); PreparedStatement age = db.prepareStatement(
            "UPDATE emergency_alerts SET created_at=now()-interval '60 seconds' WHERE id=?")) {
            age.setObject(1, alert);
            check(age.executeUpdate() == 1, "advance alert to one minute");
        }
        check(service.activate(elder, UUID.randomUUID(), null, null).getRecipients() == 1,
            "elder can alert again at one minute");
        check(service.inbox(volunteer).stream().anyMatch(row -> row.getId().equals(alert)),
            "the previous alert remains visible independently of the resend interval");
        service.unlink(elder, volunteer.getId());
        check(service.inbox(volunteer).isEmpty(), "unlink removes access to emergency details");
        check(service.roster(elder).getContacts().isEmpty() && service.roster(elder).getPrimaryId() == null,
            "revocation clears linked roster and primary");
        try (Connection db = CONNECT.invoke(); PreparedStatement query = db.prepareStatement(
            "SELECT attempts, code_key FROM emergency_challenges WHERE id=?")) {
            query.setObject(1, challenge.getId());
            try (ResultSet rows = query.executeQuery()) {
                check(rows.next() && rows.getInt(1) == 1 && !rows.getString(2).equals(code),
                    "failed attempts persist and code is not stored in clear text");
            }
        }
        try (Connection db = CONNECT.invoke(); PreparedStatement query = db.prepareStatement(
            "UPDATE emergency_challenges SET created_at=now()-interval '2 minutes' WHERE id=?")) {
            query.setObject(1, challenge.getId());
            query.executeUpdate();
        }
        LinkChallenge limited = service.challenge(volunteer, new LinkRequest(elderDni, volunteerDni, volunteerPhone));
        String validLimitedCode = service.reveal(elder, limited.getId()).getCode();
        rejects(404, () -> service.reveal(new Actor(unrelated.getId(), Role.ELDER), limited.getId()), "another elder cannot reveal code");
        try (Connection db = CONNECT.invoke(); PreparedStatement q = db.prepareStatement("UPDATE emergency_challenges SET sent_at=now()-interval '11 minutes' WHERE id=?")) {
            q.setObject(1, limited.getId()); q.executeUpdate();
        }
        rejects(410, () -> service.reveal(elder, limited.getId()), "expired code cannot be revealed again");
        rejects(400, () -> service.verify(volunteer, new LinkCode(limited.getId(), validLimitedCode)), "expired code cannot link accounts");
        try (Connection db = CONNECT.invoke(); PreparedStatement q = db.prepareStatement("UPDATE emergency_challenges SET sent_at=now() WHERE id=?")) {
            q.setObject(1, limited.getId()); q.executeUpdate();
        }
        String wrongLimitedCode = "000000".equals(validLimitedCode) ? "999999" : "000000";
        for (int attempt = 1; attempt <= 5; attempt++) {
            rejects(400, () -> service.verify(volunteer, new LinkCode(limited.getId(), wrongLimitedCode)),
                "invalid code rejected on attempt " + attempt);
        }
        rejects(400, () -> service.verify(volunteer, new LinkCode(limited.getId(), validLimitedCode)),
            "correct code rejected after attempt limit");
        ids.logout(JWT.decode(refreshed.getToken()).getId());
        rejects(401, () -> ids.refresh(new RefreshCredentials(elderSession.getRefreshToken())), "logout revokes refresh credential");
        var database = LocalTestDatabase.connect();
        var requestRepository = new PostgresRequestRepository(database);
        var requests = new RequestService(requestRepository);
        var pendingRequest = requests.create(elder,new RequestDraft(UUID.randomUUID(),"ALIMENTOS","Necesito ayuda con alimentos",-12.0,-77.0,"",false,null)).getRequest();
        var freshRequest = requests.create(elder,new RequestDraft(UUID.randomUUID(),"SERVICIOS","Ayuda reciente de prueba",-12.0,-77.0,"",false,null)).getRequest();
        var acceptedRequest = requests.create(elder,new RequestDraft(UUID.randomUUID(),"MEDICINAS","Ayuda aceptada de prueba",-12.0,-77.0,"",true,null)).getRequest();
        requests.accept(volunteer,acceptedRequest.getId());
        check(ids.requestPeople(elder, acceptedRequest.getId()).size()==2,"elder sees both participants after help acceptance");
        check(ids.requestPeople(volunteer, acceptedRequest.getId()).size()==2,"assigned volunteer sees the correct elder and volunteer");
        check(ids.requestPeople(elder, freshRequest.getId()).getFirst().getPhotoBase64()!=null,"request participant photo comes from PostgreSQL");
        rejects(404, () -> ids.requestPeople(unrelated,acceptedRequest.getId()),"unassigned volunteer cannot read photos of accepted help");
        try(Connection db=CONNECT.invoke(); PreparedStatement q=db.prepareStatement("UPDATE requests SET created_at=now()-interval '3 hours', updated_at=now()-interval '3 hours' WHERE id IN (?,?)")) {
            q.setObject(1,pendingRequest.getId()); q.setObject(2,acceptedRequest.getId()); q.executeUpdate();
        }
        check(requestRepository.expirePending()==1,"only old pending requests expire");
        check(requestRepository.expirePending()==0,"expiration is idempotent");
        check(requests.get(elder,pendingRequest.getId()).getStatus()==RequestStatus.CANCELADA,"expired request is cancelled");
        check(requests.get(elder,freshRequest.getId()).getStatus()==RequestStatus.PENDIENTE,"recent request remains pending");
        check(requests.get(elder,acceptedRequest.getId()).getStatus()==RequestStatus.ACEPTADA,"accepted request never expires");
        try(Connection db=CONNECT.invoke(); PreparedStatement q=db.prepareStatement("SELECT count(*) FROM notification_jobs WHERE request_id=? AND kind IN ('NEARBY_REQUEST','REQUEST_CREATED') AND status='PENDING'")) {
            q.setObject(1,pendingRequest.getId());
            try(ResultSet r=q.executeQuery()) { r.next(); check(r.getInt(1)==0,"expired request cannot send a stale invitation"); }
        }
        try(Connection db=CONNECT.invoke(); PreparedStatement q=db.prepareStatement("SELECT count(*) FROM notification_jobs WHERE request_id=? AND kind='REQUEST_EXPIRED'")) {
            q.setObject(1,pendingRequest.getId());
            try(ResultSet r=q.executeQuery()) { r.next(); check(r.getInt(1)==1,"expiration enqueues one clear notification"); }
        }
        UUID taskId = acceptedRequest.getId();
        ids.locationConsent(unrelated.getId(), true);
        var discovery = new pe.nonno.backend.volunteers.JdbcVolunteerRepository(CONNECT);
        var area = new pe.nonno.backend.volunteers.NearbyQuery(-12.0,-77.0,10.0,null,50,0);
        check(discovery.nearby(unrelated.getId(),area).stream().noneMatch(row -> row.getId().equals(taskId)),
            "accepted help hidden from nearby list");
        check(!requestRepository.release(taskId, unrelated.getId()), "other volunteers cannot release help");
        requests.release(volunteer,taskId);
        check(!requestRepository.release(taskId,volunteer.getId()), "duplicate release rejected");
        var reopened = requests.get(elder,taskId);
        check(reopened.getStatus()==RequestStatus.PENDIENTE && reopened.getVolunteerId()==null,
            "elder sees pending request without volunteer");
        check(requests.list(volunteer,50,0).stream().noneMatch(row -> row.getId().equals(taskId)),
            "released help disappears from volunteer tasks");
        check(requestRepository.expirePending()==0 && discovery.nearby(unrelated.getId(),area).stream().anyMatch(row -> row.getId().equals(taskId)),
            "reopened request has a fresh window and appears nearby");
        try(Connection db=CONNECT.invoke(); PreparedStatement q=db.prepareStatement(
                "SELECT count(*) FROM notification_jobs WHERE request_id=? AND recipient_id=? AND kind='VOLUNTEER_CANCELLED'")) {
            q.setObject(1,taskId);
            q.setObject(2,elder.getId());
            try(ResultSet r=q.executeQuery()) { r.next(); check(r.getInt(1)==1,"elder receives one cancellation notice"); }
        }
        requests.accept(unrelated,taskId);
        check(requests.get(elder,taskId).getVolunteerId().equals(unrelated.getId()),"elder sees replacement volunteer");
        requests.finish(elder,taskId);
        check(!requestRepository.release(taskId,unrelated.getId()),"completed help cannot be released");
        EmergencyService disabled = new EmergencyService(CONNECT, SECRET, new NotificationService(CONNECT, SECRET, null));
        rejects(503, () -> disabled.activate(elder, UUID.randomUUID(), null, null), "disabled push returns fallback signal");
        try (Connection db = CONNECT.invoke(); Statement q = db.createStatement()) {
            q.executeUpdate("UPDATE emergency_challenges SET created_at=now()-interval '2 minutes'");
        }
        LinkChallenge withoutPush = disabled.challenge(volunteer, new LinkRequest(elderDni, volunteerDni, volunteerPhone));
        check(disabled.roster(elder).getPending().stream().anyMatch(x -> x.getId().equals(withoutPush.getId())), "pending request works without Firebase configuration");
        disabled.reject(elder, withoutPush.getId());
        rejects(404, () -> disabled.reveal(elder, withoutPush.getId()), "rejected request cannot expose code");
        rejects(400, () -> disabled.verify(volunteer, new LinkCode(withoutPush.getId(), "000000")), "rejected request cannot link accounts");
        SessionBody phoneA = register(ids, Role.ELDER, "push-owner-" + stamp, "");
        SessionBody phoneB = ids.login(new Credentials(phoneA.getUser().getEmail(), "FakeTestPassword1123"));
        UUID sessionA = UUID.fromString(JWT.decode(phoneA.getToken()).getId());
        UUID sessionB = UUID.fromString(JWT.decode(phoneB.getToken()).getId());
        String deviceA = "session-phone-a-" + stamp;
        String deviceB = "session-phone-b-" + stamp;
        List<String> sessionDeliveries = new ArrayList<>();
        NotificationService scopedPush = new NotificationService(CONNECT, SECRET, (token,id,kind) -> { sessionDeliveries.add(token); return 200; });
        scopedPush.register(phoneA.getUser().getId(), deviceA, sessionA);
        scopedPush.register(phoneA.getUser().getId(), deviceB, sessionB);
        ids.logout(sessionA.toString());
        try (Connection db = CONNECT.invoke()) {
            scopedPush.sendContactRequest(db, phoneA.getUser().getId(), UUID.randomUUID());
        }
        check(!sessionDeliveries.contains(deviceA), "logged out phone no longer receives contact notifications");
        check(sessionDeliveries.contains(deviceB), "logout preserves notifications on another active phone");
        rejects(401, () -> scopedPush.register(phoneA.getUser().getId(), deviceA, sessionA), "revoked session cannot register device again");
        rejects(401, () -> scopedPush.register(unrelated.getId(), deviceA, sessionB), "device cannot bind another account session");
        scopedPush.register(phoneA.getUser().getId(), deviceA, sessionB);
        ids.logout(sessionA.toString());
        sessionDeliveries.clear();
        try (Connection db = CONNECT.invoke()) {
            scopedPush.sendEmergency(db, phoneA.getUser().getId(), UUID.randomUUID(), "QA elder");
        }
        check(sessionDeliveries.contains(deviceA) && sessionDeliveries.contains(deviceB), "new device session survives repeated logout of its previous session");
        scopedPush.revoke(phoneA.getUser().getId(), sessionB);
        sessionDeliveries.clear();
        try (Connection db = CONNECT.invoke()) {
            scopedPush.sendContactRequest(db, phoneA.getUser().getId(), UUID.randomUUID());
        }
        check(sessionDeliveries.isEmpty(), "revoking current session devices stops its notifications");
    }
}
