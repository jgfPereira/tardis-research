"""Verify the bundled archives and measure delivery directly from message events."""
import argparse
import csv
from hashlib import sha256
from io import TextIOWrapper
from pathlib import Path
import re
import shutil
import zipfile

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "evaluation/data/trace-170"
OUTPUT = ROOT / "runs/trace-170"


def verify():
    hashes = (DATA / "SHA256SUMS").read_text(encoding="ascii").splitlines()
    expected = {name: digest for digest, name in map(str.split, hashes)}
    for kind in ("message", "state", "error"):
        path = DATA / f"{kind}.zip"
        if sha256(path.read_bytes()).hexdigest() != expected[path.name]:
            raise SystemExit(f"Checksum mismatch for {path.name}")
        with zipfile.ZipFile(path) as archive:
            names = archive.namelist()
            if len(names) != 170 or len(set(names)) != 170 or any(
                not re.fullmatch(rf"{kind}_metrics_[0-9._]+\.csv", name) for name in names
            ):
                raise SystemExit(f"Invalid file list in {path.name}")
    print("Verified 3 archives, 170 files each.")


def summarize():
    # A bit per receiver prevents duplicate counts without retaining every event.
    bits, masks, origins, sent = {}, {}, {}, set()
    with zipfile.ZipFile(DATA / "message.zip") as archive:
        for name in archive.namelist():
            with archive.open(name) as raw, TextIOWrapper(raw, encoding="utf-8", newline="") as stream:
                rows = csv.reader(stream)
                if next(rows) != ["localhost", "direction", "msgId", "origin", "timestamp", "hopCount"]:
                    raise ValueError(f"Unexpected columns in {name}")
                for host, direction, mid, origin, _, _ in rows:
                    bit = bits.setdefault(host, 1 << len(bits))
                    if origins.setdefault(mid, origin) != origin:
                        raise ValueError(f"Conflicting origins for {mid}")
                    if direction == "SENT":
                        sent.add(mid)
                    elif direction == "RECEIVED" and host != origin:
                        masks[mid] = masks.get(mid, 0) | bit
    if len(bits) != 170 or sent != set(origins) or not set(origins.values()) <= bits.keys():
        raise ValueError("Incomplete host or sender records")
    counts = [masks.get(mid, 0).bit_count() for mid in sent]
    ratio = sum(counts) / (len(sent) * (len(bits) - 1))
    print(f"{len(bits)} nodes | {len(sent):,} messages | {sum(counts):,} distinct remote deliveries")
    print(f"Mean delivery ratio: {ratio:.2%} | No remote receivers: {counts.count(0):,}")


def extract():
    if OUTPUT.exists():
        raise SystemExit(f"Refusing to overwrite {OUTPUT}. Move the existing folder first.")
    OUTPUT.mkdir(parents=True)
    for kind in ("message", "state", "error"):
        with zipfile.ZipFile(DATA / f"{kind}.zip") as archive:
            for name in archive.namelist():
                with archive.open(name) as source, (OUTPUT / name).open("xb") as dest:
                    shutil.copyfileobj(source, dest)
    print(f"Extracted 510 CSVs to {OUTPUT}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--extract", action="store_true", help="also export CSVs to runs/trace-170")
    args = parser.parse_args()
    verify()
    summarize()
    if args.extract:
        extract()
