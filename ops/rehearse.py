"""Offline rehearsal only. Never reads a working database or deploys anything."""
import argparse
import hashlib
import json
import os
import shutil
import subprocess
import tempfile
import time
import uuid
from contextlib import contextmanager
from http.client import HTTPConnection, HTTPException
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PORT = 18102
DB = Path("data/demo.mv.db")


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def copy_checked(source, destination, expected):
    destination.parent.mkdir(parents=True, exist_ok=True)
    with source.open("rb") as src, destination.open("xb") as dst:
        shutil.copyfileobj(src, dst)
    if digest(destination) != expected:
        raise ValueError("Artifact verification failed")


def probe(route, port=PORT):
    start = time.monotonic()
    conn = HTTPConnection("127.0.0.1", port, timeout=2)
    ok = False
    trace = None
    try:
        conn.request("GET", "/actuator/health/" + route)
        response = conn.getresponse()
        trace = str(uuid.UUID(response.getheader("X-Request-ID") or ""))
        ok = response.status == 200 and json.loads(response.read(4096)) == {"status": "UP"}
    except (OSError, HTTPException, ValueError):
        pass
    finally:
        conn.close()
    return dict(route=route, up=ok, requestId=trace,
                elapsedMs=round(1000 * (time.monotonic() - start)))


def monitor(port=PORT):
    checks = [probe(name, port) for name in ("liveness", "readiness")]
    return dict(alert=not all(row["up"] for row in checks), checks=checks)


@contextmanager
def server(jar, folder):
    # No inherited Spring, mail, integration or database configuration.
    env = {k: os.environ[k] for k in ("PATH", "HOME", "JAVA_HOME", "TMPDIR") if k in os.environ}
    java = Path(env["JAVA_HOME"]) / "bin/java" if "JAVA_HOME" in env else "java"
    folder.mkdir(exist_ok=True)
    with (folder / "startup.log").open("xb") as log:
        process = subprocess.Popen([java, "-jar", jar, "--spring.profiles.active=demo",
                                    "--server.address=127.0.0.1", f"--server.port={PORT}"],
                                   cwd=folder, env=env, stdout=log, stderr=subprocess.STDOUT)
        try:
            deadline = time.monotonic() + 60
            while time.monotonic() < deadline:
                if process.poll() is not None:
                    raise RuntimeError("Disposable demo failed to start")
                if (b"Started PeopleCore in" in (folder / "startup.log").read_bytes()
                        and not monitor()["alert"]):
                    yield
                    break
                time.sleep(0.5)
            else:
                raise TimeoutError("Demo did not become ready")
        finally:
            process.terminate()
            try:
                process.wait(timeout=25)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()
                raise
            if process.returncode not in (0, 143, -15):
                raise RuntimeError("Demo shutdown failed")


def check(stage, marker):
    subprocess.run(["node", "restore-check.mjs", stage, marker], cwd=ROOT / "web",
                   check=True, timeout=45)
    sample = monitor()
    if sample["alert"]:
        raise RuntimeError("Health check failed")
    return sample


def rehearse(args, tmp):
    prior, candidate = tmp / "prior.jar", tmp / "candidate.jar"
    copy_checked(args.previous, prior, args.previous_sha)
    copy_checked(args.candidate, candidate, args.candidate_sha)
    if args.previous_sha == args.candidate_sha:
        raise ValueError("Rollback requires a distinct previous artifact")
    marker = "Drill " + uuid.uuid4().hex[:12]
    source = tmp / "source"
    with server(prior, source):
        initial = check("seed", marker)
        checkpoint = time.monotonic()
    backup = tmp / "snapshot"
    checksum = digest(source / DB)
    copy_checked(source / DB, backup, checksum)
    trial = tmp / "trial"
    copy_checked(backup, trial / DB, checksum)
    with server(candidate, trial):
        upgraded = check("verify", marker)
    # Simulate a stopped candidate. No writes are accepted during the cutover.
    start = time.monotonic()
    outage = monitor()
    if not outage["alert"] or any(row["up"] for row in outage["checks"]):
        raise RuntimeError("Outage was not detected")
    restored = tmp / "restored"
    copy_checked(backup, restored / DB, checksum)
    with server(prior, restored):
        rollback = check("verify", marker)
        recovery = time.monotonic() - start
    return dict(scope="synthetic-loopback-only", productionApproved=False,
                candidateSha256=args.candidate_sha, previousSha256=args.previous_sha,
                backupVerified=True, checkpointAgeSeconds=round(start - checkpoint, 2),
                recoverySeconds=round(recovery, 2), seed=initial, candidate=upgraded,
                outage=outage, rollback=rollback)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    for key in ("candidate", "previous"):
        parser.add_argument("--" + key, type=Path, required=True)
        parser.add_argument("--" + key + "-sha", required=True)
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as directory:
        print(json.dumps(rehearse(args, Path(directory)), indent=2))
