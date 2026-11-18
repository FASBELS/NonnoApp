"""Consistent local Docker backup and isolated restore rehearsal (stdlib only)."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import time
import uuid

ROOT = Path(__file__).resolve().parents[1]

def run(*args, env=None):
    result = subprocess.run(args, cwd=ROOT, env=env, capture_output=True)
    if result.returncode:
        # Do not echo command arguments or environment credentials.
        raise RuntimeError(f"Docker operation failed ({result.returncode}): " + result.stderr.decode(errors="replace")[-1000:])
    return result.stdout.decode(errors="replace").strip()

def compose(*args):
    return run("docker", "compose", *args)

def sql(database, query):
    return compose("exec", "-T", "postgres", "psql", "-U", "nonno", "-d", database, "-At", "-c", query)

def snapshot():
    target = ROOT / "local" / "backups" / (time.strftime("%Y%m%d-%H%M%S") + "-" + uuid.uuid4().hex[:6])
    target.mkdir(parents=True)
    # Stop only this backend while taking the DB and file snapshot; PostgreSQL remains live.
    compose("stop", "backend")
    try:
        compose("exec", "-T", "postgres", "pg_dump", "-U", "nonno", "-d", "nonno", "-Fc", "-f", "/tmp/nonno-snapshot.dump")
        compose("cp", "postgres:/tmp/nonno-snapshot.dump", str(target / "database.dump"))
        compose("cp", "backend:/opt/nonno/private-files/.", str(target / "files"))
        counts = {table:int(sql("nonno", f"SELECT count(*) FROM {table}")) for table in ("users", "requests", "request_events", "private_files", "request_voice_notes", "ratings")}
        hashes = {str(file.relative_to(target / "files")):hashlib.sha256(file.read_bytes()).hexdigest()
                  for file in (target / "files").rglob("*") if file.is_file()}
        (target / "manifest.json").write_text(json.dumps({"counts":counts,"sha256":hashes},indent=2),encoding="utf-8")
    finally:
        compose("up", "-d", "--wait")
    return target

def restore_check(target):
    target = target.resolve()
    manifest = json.loads((target / "manifest.json").read_text(encoding="utf-8"))
    suffix = uuid.uuid4().hex[:12]
    database = "nonno_restore_" + suffix
    container = "nonno-restore-check-" + suffix
    environment = os.environ.copy()
    for line in (ROOT / ".env").read_text(encoding="utf-8").splitlines():
        if line and not line.startswith("#") and "=" in line:
            key, value = line.split("=", 1)
            environment[key] = value
    environment.update(NONNO_DB_URL=f"jdbc:postgresql://postgres:5432/{database}", NONNO_DB_USER="nonno", NONNO_HOST="0.0.0.0", NONNO_PORT="8080")
    compose("exec", "-T", "postgres", "createdb", "-U", "nonno", database)
    try:
        compose("cp", str(target / "database.dump"), "postgres:/tmp/nonno-restore-check.dump")
        compose("exec", "-T", "postgres", "pg_restore", "-U", "nonno", "-d", database, "--no-owner", "--no-privileges", "/tmp/nonno-restore-check.dump")
        for table, expected in manifest["counts"].items():
            assert int(sql(database, f"SELECT count(*) FROM {table}")) == expected, f"Row count mismatch: {table}"
        for relative, expected in manifest["sha256"].items():
            path = (target / "files" / relative).resolve()
            assert path.is_relative_to(target / "files")
            assert hashlib.sha256(path.read_bytes()).hexdigest() == expected, "Private media checksum mismatch"
        # Boot the same backend image against the restored DB and restored bytes, with no public port.
        run("docker", "run", "--detach", "--name", container, "--network", "nonno_default",
            "--env", "NONNO_DB_PASSWORD", "--env", "NONNO_JWT_SECRET", "--env", "NONNO_DB_URL",
            "--env", "NONNO_DB_USER", "--env", "NONNO_HOST", "--env", "NONNO_PORT",
            "--env", "NONNO_PRIVATE_FILES_DIR=/opt/nonno/private-files",
            "--mount", f"type=bind,source={target / 'files'},target=/opt/nonno/private-files,readonly",
            "nonno-backend:local", env=environment)
        healthy = False
        for _ in range(30):
            status = subprocess.run(["docker","exec",container,"curl","-fsS","http://127.0.0.1:8080/health/ready"],capture_output=True)
            if status.returncode == 0:
                healthy = True
                break
            time.sleep(1)
        assert healthy, "Restored backend did not become ready"
        report={"passed":True,"generatedAt":time.strftime("%Y-%m-%dT%H:%M:%SZ",time.gmtime()),"restoredDatabase":database,"databaseIsolated":True,"backendReady":healthy,
                "rowCounts":manifest["counts"],"verifiedMediaFiles":len(manifest["sha256"])}
        destination=ROOT/"docs"/"evidencias"/"integrante-5-restore.json"
        destination.parent.mkdir(parents=True,exist_ok=True)
        destination.write_text(json.dumps(report,indent=2),encoding="utf-8")
        print(json.dumps(report,indent=2))
    finally:
        subprocess.run(["docker","rm","--force",container],capture_output=True)
        compose("exec", "-T", "postgres", "dropdb", "-U", "nonno", "--if-exists", database)

if __name__ == "__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--restore",type=Path,help="Verify an existing backup in an isolated database")
    args=parser.parse_args()
    backup=args.restore or snapshot()
    print("Backup:",backup)
    restore_check(backup)
