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

    static SessionBody register(IdentityService identities, Role role, String suffix, String phone) {
        return identities.register(new Registration(role.name(), suffix, suffix + "@example.test", phone, "FakeTestPassword1123", true));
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
        IdentityService ids = new IdentityService(CONNECT, new JwtSettings("nonno-test", "nonno-app", SECRET));
        SessionBody elderSession = register(ids, Role.ELDER, "elder-" + stamp, "900000101");
        SessionBody volunteerSession = register(ids, Role.VOLUNTEER, "volunteer-" + stamp, "");
        SessionBody unrelatedSession = register(ids, Role.VOLUNTEER, "unrelated-" + stamp, "900000103");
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
        service.registerIdentity(elder, new EmergencyIdentity("99000101", ""));
        service.registerIdentity(volunteer, new EmergencyIdentity("99000102", "900000102"));
        check(service.roster(elder).getContacts().isEmpty(), "no trusted contact before verification");
        rejects(403, () -> service.challenge(elder, new LinkRequest("99000101", "99000102", "900000102")), "elder cannot request next-role link");
        rejects(400, () -> service.challenge(volunteer, new LinkRequest("99000101", "99000102", "900000199")), "wrong account phone rejected");
        LinkChallenge challenge = service.challenge(volunteer, new LinkRequest("99000101", "99000102", "900000102"));
        check(lastSms.get() == null, "contact request does not send SMS");
        check(service.roster(elder).getPending().getFirst().getId().equals(challenge.getId()), "elder can retrieve pending request without notification");
        check(service.roster(volunteer).getPending().getFirst().getId().equals(challenge.getId()), "volunteer can resume pending request");
        check(service.challenge(volunteer, new LinkRequest("99000101", "99000102", "900000102")).getId().equals(challenge.getId()), "repeat request reuses existing challenge");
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
        check(service.roster(elder).getContacts().getFirst().getPhone().equals("+51900000102"), "elder roster includes synced fallback phone");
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
        notifications.register(unrelated.getId(), "unrelated-device-token-123");
        UUID alert = UUID.randomUUID();
        check(service.activate(elder, alert).getRecipients() == 1, "online alert targets verified volunteers");
        check(service.activate(elder, alert).getRecipients() == 1, "same alert is idempotent");
        rejects(429, () -> service.activate(elder, UUID.randomUUID()), "independent duplicate alert throttled");
        rejects(403, () -> service.activate(volunteer, UUID.randomUUID()), "volunteer cannot send elder alert");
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
        service.unlink(elder, volunteer.getId());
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
        LinkChallenge limited = service.challenge(volunteer, new LinkRequest("99000101", "99000102", "900000102"));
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
        EmergencyService disabled = new EmergencyService(CONNECT, SECRET, new NotificationService(CONNECT, SECRET, null));
        rejects(503, () -> disabled.activate(elder, UUID.randomUUID()), "disabled push returns fallback signal");
        try (Connection db = CONNECT.invoke(); Statement q = db.createStatement()) {
            q.executeUpdate("UPDATE emergency_challenges SET created_at=now()-interval '2 minutes'");
        }
        LinkChallenge withoutPush = disabled.challenge(volunteer, new LinkRequest("99000101", "99000102", "900000102"));
        check(disabled.roster(elder).getPending().stream().anyMatch(x -> x.getId().equals(withoutPush.getId())), "pending request works without Firebase configuration");
        disabled.reject(elder, withoutPush.getId());
        rejects(404, () -> disabled.reveal(elder, withoutPush.getId()), "rejected request cannot expose code");
        rejects(400, () -> disabled.verify(volunteer, new LinkCode(withoutPush.getId(), "000000")), "rejected request cannot link accounts");
    }
}
