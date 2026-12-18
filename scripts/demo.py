"""Run a small loopback swarm from the two-module Maven build."""
import argparse
import csv
import json
from datetime import datetime, timedelta, timezone
from pathlib import Path
import shutil
import socket
import subprocess
import tempfile
import time

ROOT = Path(__file__).resolve().parents[1]
MODULE = ROOT / "satellite-comms"
JAR = MODULE / "target" / "satcomms.jar"
ADDRESS = "127.0.0.1"


def available(port):
    with socket.socket() as sock:
        try:
            sock.bind((ADDRESS, port))
            return True
        except OSError:
            return False


def configure(folder, args):
    endpoints = [f"{ADDRESS}:{port}" for port in range(args.base_port, args.base_port + args.nodes)]
    (folder / "hosts.json").write_text(json.dumps({"hosts": endpoints}, indent=2), encoding="utf-8")
    shutil.copy(MODULE / "log4j2.xml", folder)
    epoch = datetime.now(timezone.utc) + timedelta(seconds=5)
    options = {
        "total_visibility": str(args.visibility == "full").lower(),
        "synthetic_visibility": str(args.visibility == "synthetic").lower(),
        "run_time": str(args.seconds),
        "simulation_start_date": epoch.strftime("%Y-%m-%dT%H:%M:%SZ"),
        "metrics_path": "./metrics",
    }
    for name in ("config.properties", "config-orbit.properties"):
        source = (MODULE / name).read_text(encoding="utf-8").replace("../data/orekit", "../../data/orekit")
        if name == "config.properties":
            lines = [line for line in source.splitlines()
                     if line.partition("=")[0].strip() not in {*options, "start_time"}]
            source = "\n".join(lines + [f"{k}={v}" for k, v in options.items()]) + "\n"
        (folder / name).write_text(source, encoding="utf-8")


def launch(folder, args):
    children = []
    try:
        for i in range(args.nodes):
            port = args.base_port + i
            cmd = ["java", "-XX:ActiveProcessorCount=2", "-Xmx256m", "-Dlog4j.configurationFile=log4j2.xml",
                   "-jar", str(JAR),
                   f"address={ADDRESS}", f"port={port}"]
            if i:
                cmd.append(f"contact={ADDRESS}:{args.base_port}")
            with (folder / f"node-{port}.log").open("wb") as log:
                proc = subprocess.Popen(cmd, cwd=folder, stdout=log, stderr=subprocess.STDOUT)
            children.append(proc)
            if not i:
                until = time.monotonic() + 20
                while available(port):
                    if proc.poll() is not None or time.monotonic() > until:
                        raise SystemExit(f"Seed failed to bind. Check node-{port}.log")
                    time.sleep(0.15)
        deadline = time.monotonic() + args.seconds + 60
        for i, proc in enumerate(children):
            try:
                status = proc.wait(timeout=max(0, deadline - time.monotonic()))
            except subprocess.TimeoutExpired:
                raise SystemExit("Timeout. Inspect the node logs.") from None
            if status:
                raise SystemExit(f"Node exited with {status}. Check node-{args.base_port + i}.log")
    finally:
        for proc in children:
            if proc.poll() is None:
                proc.terminate()
        for proc in children:
            try:
                proc.wait(timeout=4)
            except subprocess.TimeoutExpired:
                proc.kill()
                proc.wait()


def verify(folder, args):
    sent, received = set(), set()
    for kind in ("message", "state", "error"):
        files = sorted((folder / "metrics").glob(f"{kind}_metrics_*.csv"))
        if len(files) != args.nodes:
            raise SystemExit(f"Expected {args.nodes} {kind} CSVs, found {len(files)}. Check the logs.")
        if kind == "message":
            for path in files:
                with path.open(newline="", encoding="utf-8") as file:
                    for row in csv.DictReader(file):
                        if row["direction"] == "SENT":
                            sent.add(row["msgId"])
                        elif row["direction"] == "RECEIVED" and row["localhost"] != row["origin"]:
                            received.add((row["msgId"], row["localhost"]))
    print(f"{len(sent)} messages, {len(received)} distinct remote deliveries, {args.nodes * 3} CSVs")
    if not sent or not received:
        if sent and args.visibility == "orbital":
            print("No remote deliveries in this orbital window. Try full visibility for a baseline.")
        else:
            raise SystemExit("No inter-node exchange. Inspect the logs.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--nodes", type=int, default=5, choices=range(3, 11))
    parser.add_argument("--base-port", type=int, default=12345)
    parser.add_argument("--seconds", type=int, default=15, help="active time per node (minimum 10 s)")
    parser.add_argument("--visibility", choices=("full", "synthetic", "orbital"), default="full")
    args = parser.parse_args()
    if args.seconds < 10 or not 1024 <= args.base_port <= 65536 - args.nodes:
        parser.error("Use at least 10 seconds and ports in 1024..65535.")
    if not JAR.is_file() or not shutil.which("java"):
        parser.error("Install JDK 21 and run mvn clean verify in the repository root first.")
    if not all(available(port) for port in range(args.base_port, args.base_port + args.nodes)):
        parser.error("Port unavailable. Choose a different --base-port.")
    (ROOT / "runs").mkdir(exist_ok=True)
    folder = Path(tempfile.mkdtemp(prefix=f"{args.visibility}-", dir=ROOT / "runs"))
    print(f"Starting {args.nodes} nodes in {folder}", flush=True)
    configure(folder, args)
    launch(folder, args)
    verify(folder, args)


if __name__ == "__main__":
    main()
