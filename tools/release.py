#!/usr/bin/env python3
"""Builds PokeMine for every Minecraft version and puts as few jars as possible into release/.

Neighbouring versions whose compiled classes are byte for byte the same share one jar. Also writes site/downloads.js,
which tells the website which file belongs to which version.
"""
import hashlib
import json
import pathlib
import re
import shutil
import subprocess
import sys
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
MOD = re.search(r"^mod_version=(.+)$", (ROOT / "gradle.properties").read_text(), re.M)[1].strip()
VERSIONS = {}
for line in (ROOT / "versions.properties").read_text().splitlines():
    if line and not line.startswith("#"):
        version, value = line.split("=", 1)
        VERSIONS[version] = value.rsplit(",", 1)[1]


def build(version, *options):
    subprocess.run(["./gradlew", "-q", "assemble", f"-Pmc={version}", *options], cwd=ROOT, check=True)


def jar(version, label):
    return ROOT / "build" / version / "libs" / f"pokemine-{MOD}+mc{label}.jar"


def fingerprint(path):
    """A hash of everything in a jar that does not just say which version it is for."""
    digest = hashlib.sha256()
    with zipfile.ZipFile(path) as archive:
        for name in sorted(archive.namelist()):
            if name.endswith("/") or name in ("fabric.mod.json", "META-INF/MANIFEST.MF"):
                continue
            digest.update(name.encode() + b"\0" + archive.read(name))
    return digest.hexdigest()


def main():
    groups = []
    for version, java in VERSIONS.items():
        build(version)
        key = (java, fingerprint(jar(version, version)))
        if groups and groups[-1][0] == key:
            groups[-1][1].append(version)
        else:
            groups.append((key, [version]))
        print(version, key[1][:12], flush=True)
    out = ROOT / "release"
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir()
    files = {}
    for (_, fingerprint_), versions in groups:
        first, last = versions[0], versions[-1]
        label = first if first == last else f"{first}-{last}"
        if first != last:
            build(first, f"-PmcRange=>={first} <={last}", f"-PjarLabel={label}")
            if fingerprint(jar(first, label)) != fingerprint_:
                sys.exit(f"The jar for {label} is not the one that was compared")
        shutil.copy(jar(first, label), out)
        for version in versions:
            files[version] = jar(first, label).name
        print("->", jar(first, label).name)
    order = {version: files[version] for version in reversed(files)}
    (ROOT / "site" / "downloads.js").write_text(
        "// Written by tools/release.py\n"
        f"const RELEASE = {json.dumps(MOD)};\n"
        f"const FILES = {json.dumps(order, indent=2)};\n"
        """const version = document.getElementById("version"), download = document.getElementById("download");
for (const name of Object.keys(FILES)) version.add(new Option(name, name));
function pick() {
  download.href = `https://github.com/Dalexen/PokeMine/releases/download/${RELEASE}/${encodeURIComponent(FILES[version.value])}`;
}
version.addEventListener("change", pick);
pick();
""")


main()
