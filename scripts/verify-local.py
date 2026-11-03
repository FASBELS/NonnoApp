"""Live Docker API smoke test. Python stdlib only; no secrets enter trace evidence.

Creates clearly named local test accounts/requests. Credentials stay in ignored tmp/.
"""
from __future__ import annotations
import argparse
import base64
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path
import secrets
import socket
import ssl
import struct
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid

ROOT = Path(__file__).resolve().parents[1]
TRACE: list[dict] = []

def api(base, method, path, token=None, body=None, expected=(200,), content_type="application/json"):
    data = json.dumps(body).encode() if isinstance(body, (dict, list)) else body
    request_id = str(uuid.uuid4())
    headers = {"X-Request-ID": request_id}
    if token:
        headers["Authorization"] = "Bearer " + token
    if data is not None:
        headers["Content-Type"] = content_type
    request = urllib.request.Request(base.rstrip("/") + path, data=data, headers=headers, method=method)
    started = time.perf_counter()
    try:
        response = urllib.request.urlopen(request, timeout=20)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        payload = response.read()
        elapsed = round((time.perf_counter() - started) * 1000, 2)
        TRACE.append({"method": method, "path": path, "status": response.code,
                      "requestId": response.headers.get("X-Request-ID"), "elapsedMs": elapsed})
        assert response.code in expected, f"{method} {path}: expected {expected}, got {response.code}"
        assert response.headers.get("X-Request-ID") == request_id, "Trace header was not propagated"
        value = json.loads(payload) if payload and "json" in response.headers.get("Content-Type", "") else payload
        return response.code, value

class Events:
    def __init__(self, base, token, cursor=0):
        url = urllib.parse.urlsplit(base)
        self.sock = socket.create_connection((url.hostname, url.port or (443 if url.scheme == "https" else 80)), timeout=10)
        if url.scheme == "https":
            self.sock = ssl.create_default_context().wrap_socket(self.sock, server_hostname=url.hostname)
        key = base64.b64encode(os.urandom(16)).decode()
        header = (f"GET /v1/requests/events?after={cursor} HTTP/1.1\r\nHost: {url.netloc}\r\n"
                  f"Upgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: {key}\r\n"
                  f"Sec-WebSocket-Version: 13\r\nAuthorization: Bearer {token}\r\n\r\n")
        self.sock.sendall(header.encode())
        reply = b""
        while not reply.endswith(b"\r\n\r\n"):
            reply += self.read(1)
            assert len(reply) < 16384
        assert reply.startswith(b"HTTP/1.1 101"), "WebSocket upgrade failed"
        accept = base64.b64encode(hashlib.sha1((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").encode()).digest())
        assert accept in reply
        TRACE.append({"method": "WS", "path": f"/v1/requests/events?after={cursor}", "status": 101})
    def read(self, size):
        result = b""
        while len(result) < size:
            chunk = self.sock.recv(size - len(result))
            if not chunk:
                raise AssertionError("WebSocket closed unexpectedly")
            result += chunk
        return result
    def event(self):
        while True:
            first, second = self.read(2)
            length = second & 127
            if length == 126:
                length = struct.unpack("!H", self.read(2))[0]
            elif length == 127:
                length = struct.unpack("!Q", self.read(8))[0]
            assert length < 1_000_000
            mask = self.read(4) if second & 128 else None
            payload = self.read(length)
            if mask:
                payload = bytes(value ^ mask[index % 4] for index, value in enumerate(payload))
            opcode = first & 15
            if opcode == 9:
                mask = os.urandom(4)
                self.sock.sendall(bytes([0x8A, 0x80 | length]) + mask + bytes(value ^ mask[index % 4] for index, value in enumerate(payload)))
            elif opcode == 1:
                result = json.loads(payload)
                TRACE.append({"method": "EVENT", "status": result["status"], "sequence": result["sequence"], "requestId": result["requestId"]})
                return result
            elif opcode == 8:
                raise AssertionError("WebSocket closed before expected event")
    def close(self):
        self.sock.close()

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base-url", default="http://127.0.0.1:8088")
    parser.add_argument("--audio", type=Path, help="Optional real .m4a fixture (1-60 seconds)")
    parser.add_argument("--geocoding", action="store_true", help="Also exercise the configured external address provider once")
    args = parser.parse_args()
    base = args.base_url
    suffix = uuid.uuid4().hex[:10]
    accounts = []
    tokens = []
    for role in ("ELDER", "VOLUNTEER", "VOLUNTEER", "ELDER"):
        item = {"role": role, "fullName": f"Prueba local {role} {len(accounts)}", "email": f"local-{suffix}-{len(accounts)}@example.test",
                "password": secrets.token_urlsafe(18), "dataConsentAccepted": True}
        _, result = api(base, "POST", "/v1/auth/register", body=item, expected=(201,))
        accounts.append(item)
        tokens.append(result["token"])
    local = ROOT / "tmp"
    local.mkdir(exist_ok=True)
    (local / "local-test-accounts.json").write_text(json.dumps(accounts, indent=2), encoding="utf-8")
    elder, volunteer_a, volunteer_b, stranger = tokens
    api(base, "POST", "/v1/auth/login", body={"email": accounts[0]["email"], "password": "incorrect"}, expected=(401,))
    api(base, "POST", "/v1/auth/login", body={"email": accounts[0]["email"], "password": accounts[0]["password"]})
    api(base, "GET", "/v1/me", elder)
    geocoding = None
    if args.geocoding:
        status, places = api(base, "POST", "/v1/places/search", elder, {"query":"Plaza de Armas, Arequipa"}, (200,503))
        geocoding = status == 200 and bool(places.get("items"))
    api(base, "PATCH", "/v1/me", elder, {"fullName": accounts[0]["fullName"]})
    for volunteer in (volunteer_a, volunteer_b):
        api(base, "PUT", "/v1/me/location-consent", volunteer, {"accepted": True}, expected=(204,))
    draft = {"operationId": str(uuid.uuid4()), "categoria": "ALIMENTOS", "descripcion": "Prueba de integración local con Docker",
             "referencia": "Prueba local", "consentimiento": True, "latitud": -12.0464, "longitud": -77.0428}
    _, created = api(base, "POST", "/v1/solicitudes", elder, draft, (201,))
    request_id = created["id"]
    _, repeated = api(base, "POST", "/v1/solicitudes", elder, draft)
    assert repeated["id"] == request_id
    api(base, "POST", "/v1/solicitudes", elder, dict(draft, descripcion="Otra descripción"), (409,))
    _, recovered = api(base, "GET", "/v1/solicitudes/por-operacion/" + draft["operationId"], elder)
    assert recovered["id"] == request_id
    api(base, "GET", "/v1/requests/" + request_id, stranger, expected=(404,))
    _, page = api(base, "GET", "/v1/volunteer/nearby?latitude=-12.0464&longitude=-77.0428", volunteer_a)
    found = next(item for item in page["items"] if item["id"] == request_id)
    assert "description" not in found and "location" not in found
    events = Events(base, elder)
    assert events.event()["status"] == "PENDIENTE"
    with ThreadPoolExecutor(max_workers=2) as pool:
        outcomes = list(pool.map(lambda token: api(base, "PUT", f"/v1/requests/{request_id}/accept", token, expected=(200, 409)), (volunteer_a, volunteer_b)))
    assert sorted(status for status, _ in outcomes) == [200, 409]
    winner = volunteer_a if outcomes[0][0] == 200 else volunteer_b
    acceptance = events.event()
    assert acceptance["status"] == "ACEPTADA"
    api(base, "GET", f"/v1/requests/{request_id}", winner)
    api(base, "PATCH", f"/v1/solicitudes/{request_id}/estado", stranger, {"estado": "FINALIZADA"}, (404,))
    api(base, "PATCH", f"/v1/solicitudes/{request_id}/estado", elder, {"estado": "FINALIZADA"})
    assert events.event()["status"] == "FINALIZADA"
    events.close()
    resumed = Events(base, elder, acceptance["sequence"])
    assert resumed.event()["status"] == "FINALIZADA"
    resumed.close()
    api(base, "POST", f"/v1/requests/{request_id}/rating", elder, {"score": 5}, (201,))
    api(base, "POST", f"/v1/requests/{request_id}/rating", elder, {"score": 5}, (409,))
    api(base, "PUT", f"/v1/requests/{request_id}/cancel", elder, expected=(409,))
    api(base, "GET", "/v1/solicitudes/mias", elder)
    api(base, "GET", "/v1/notifications", elder)
    # Exercise a second complete create/cancel cycle, optionally with actual encoded audio.
    audio_id = None
    if args.audio:
        audio = args.audio.read_bytes()
        boundary = "nonno-" + uuid.uuid4().hex
        data = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"nota.m4a\"\r\nContent-Type: audio/mp4\r\n\r\n").encode() + audio + f"\r\n--{boundary}--\r\n".encode()
        # Upload helper includes an operation header; only metadata, never bytes, enters traces.
        url = base + "/v1/files/AUDIO"
        req = urllib.request.Request(url, data=data, headers={"Authorization": "Bearer " + elder,
            "Content-Type": "multipart/form-data; boundary=" + boundary, "Idempotency-Key": "audio-" + suffix}, method="POST")
        with urllib.request.urlopen(req, timeout=20) as response:
            assert response.code == 201
            audio_id = json.load(response)["id"]
            TRACE.append({"method": "POST", "path": "/v1/files/AUDIO", "status": response.code,"requestId":response.headers.get("X-Request-ID")})
        api(base, "GET", "/v1/files/" + audio_id, stranger, expected=(404,))
        _, downloaded = api(base, "GET", "/v1/files/" + audio_id, elder)
        assert hashlib.sha256(downloaded).digest() == hashlib.sha256(audio).digest()
    second = dict(draft, operationId=str(uuid.uuid4()), audioId=audio_id, descripcion="" if audio_id else "Prueba de cancelación")
    _, created_second = api(base, "POST", "/v1/solicitudes", elder, second, (201,))
    if audio_id:
        api(base, "GET", "/v1/files/" + audio_id, winner, expected=(404,))
        api(base, "PUT", f"/v1/requests/{created_second['id']}/accept", winner)
        _, assigned_audio = api(base, "GET", "/v1/files/" + audio_id, winner)
        assert hashlib.sha256(assigned_audio).digest() == hashlib.sha256(audio).digest()
    api(base, "PATCH", f"/v1/solicitudes/{created_second['id']}/estado", elder, {"estado": "CANCELADA"})
    api(base, "POST", "/v1/auth/logout", stranger, expected=(204,))
    api(base, "GET", "/v1/me", stranger, expected=(401,))
    samples = sorted(row["elapsedMs"] for row in TRACE if "elapsedMs" in row and row["path"] not in ("/v1/auth/register", "/v1/auth/login"))
    report = {"passed": True,"generatedAt":time.strftime("%Y-%m-%dT%H:%M:%SZ",time.gmtime()),"baseUrl":base,"audioVerified":bool(audio_id),"geocodingVerified":geocoding,"requestId":request_id,
              "latencyMs":{"samples":len(samples),"p50":samples[len(samples)//2],"p95":samples[min(len(samples)-1,int(len(samples)*.95))],"max":max(samples)},"trace":TRACE}
    destination = ROOT / "docs" / "evidencias" / "integrante-5-local.json"
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_text(json.dumps(report, indent=2, ensure_ascii=False), encoding="utf-8")
    print(json.dumps({key:value for key,value in report.items() if key != "trace"},indent=2))
    print("Local test credentials: tmp/local-test-accounts.json (ignored by Git)")

if __name__ == "__main__":
    main()
