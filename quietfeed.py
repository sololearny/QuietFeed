"""QuietFeed • local, version-locked Android build."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import subprocess
import sys
import tempfile
import urllib.request
from zipfile import ZipFile, BadZipFile

ROOT = Path(__file__).resolve().parent
LOCK = json.loads((ROOT / "tools.json").read_text())
YT = "com.google.android.youtube"
VERSION = "21.51.370"
CODE = "1561325216"
# Google Digital Asset Links, https://www.youtube.com/.well-known/assetlinks.json
GOOGLE = {
    "3d7a1223019aa39d9ea0e3436ab7c0896bfb4fb679f4de5fe7c23f326c8f994a",
    "5aad2bee6db95d17e05a08d7d1e64c10a1511879154483916b6ae6c7fd9cb0c6",
}
MICROG = {"0b6c9515afb195fac59601696ba0a7907a0b217ccf720b43148427ccf64343e7"}
PATCHES = ["MicroG support", "Hide Shorts components", "Hide layout components",
           "Navigation bar", "Open Shorts in regular player", "Disable Shorts resuming on startup"]
LIMIT = 512 * 1024**2
NAME = re.compile(r"(?:base|split_config\.[a-zA-Z0-9_-]+)\.apk")


def require(ok, message):
    if not ok:
        raise ValueError(message)


def sha(path):
    digest = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024**2), b""):
            digest.update(chunk)
    return digest.hexdigest()


def run(*args, cwd=None):
    cmd = [str(x) for x in args]
    proc = subprocess.run(cmd, cwd=cwd, stdin=subprocess.DEVNULL,
                          capture_output=True, text=True, errors="replace")
    if proc.returncode:
        raise ValueError(f"{Path(cmd[0]).name} failed. " + (proc.stdout + proc.stderr)[-900:])
    return proc.stdout


def check_tool(path):
    require(path.is_file() and sha(path) == LOCK[path.name]["sha256"],
            f"Missing or modified {path.name}. Check tools.json and run fetch.")


def fetch(folder):
    folder.mkdir(parents=True, exist_ok=True)
    for name, spec in LOCK.items():
        dest = folder / name
        if not dest.exists():
            print("Downloading", spec["url"], flush=True)
            with tempfile.TemporaryDirectory(dir=folder) as temp:
                part = Path(temp) / name
                with urllib.request.urlopen(spec["url"], timeout=90) as stream, part.open("xb") as f:
                    require(stream.url.startswith("https://"), "Insecure redirect")
                    shutil.copyfileobj(stream, f)
                check_tool(part)
                part.replace(dest)
        check_tool(dest)
        print("Verified", name)


def unpack(file, folder):
    with ZipFile(file) as z:
        entries = z.infolist()
        names = {e.filename for e in entries}
        require(2 <= len(entries) <= 64 and len(names) == len(entries)
                and "base.apk" in names and "split_config.arm64_v8a.apk" in names
                and all(NAME.fullmatch(n) for n in names), "Expected a flat arm64 split APK export.")
        require(sum(e.file_size for e in entries) <= LIMIT
                and all(0 < e.file_size and not e.flag_bits & 1 for e in entries), "Invalid size or encrypted ZIP")
        for entry in entries:
            with z.open(entry) as src, (folder / entry.filename).open("xb") as dest:
                shutil.copyfileobj(src, dest)


def pull(folder):
    paths = run("adb", "shell", "pm", "path", YT).splitlines()
    require(2 <= len(paths) <= 64, "Connect one authorized arm64 device with split YouTube installed.")
    for line in paths:
        path = line.removeprefix("package:")
        name = Path(path).name
        require(line.startswith("package:/") and NAME.fullmatch(name) and not (folder / name).exists(),
                "Unexpected split path")
        run("adb", "pull", path, folder / name)


def signature(file, allowed=None):
    info = run("apksigner", "verify", "--verbose", "--print-certs", file)
    certs = set(re.findall(r"^Signer (?:#\d+|\([^)]+\)) certificate SHA-256 digest: ([0-9a-f]{64})$", info, re.M))
    require(certs and "Number of signers: 1" in info.splitlines()
            and re.search(r"^Verified using v[23](\.1)? scheme .*: true$", info, re.M)
            and (allowed is None or certs <= allowed), f"Invalid or unexpected signer on {file.name}")
    return sorted(certs)


def meta(file):
    header = next((s for s in run("aapt2", "dump", "badging", file).splitlines()
                   if s.startswith("package:")), "")
    return dict(re.findall(r"(\w+)='([^']*)'", header))


def check_input(folder):
    base = folder / "base.apk"
    native = folder / "split_config.arm64_v8a.apk"
    require(base.is_file() and native.is_file(), "Missing base or arm64 split")
    require(sum(f.stat().st_size for f in folder.iterdir()) <= LIMIT, "Export too large")
    lineage = signature(base, GOOGLE)
    for f in sorted(folder.iterdir()):
        if f != base:
            require(signature(f, GOOGLE) == lineage, "Mismatched signers")
        m = meta(f)
        require(m.get("name") == YT and m.get("versionCode") == CODE, f"Only YouTube {VERSION} is supported")
        if f == base:
            require(m.get("versionName") == VERSION and not m.get("split"), "Invalid base version")
        else:
            require(m.get("split") == f.stem.removeprefix("split_"), "Incorrect split name")
    return native


def inspect_manifest(path):
    return run("aapt2", "dump", "xmltree", path, "--file", "AndroidManifest.xml")


def permissions(path):
    return set(re.findall(r"uses-permission[^:]*: name='(android\.permission\.[^']+)'",
                          run("aapt2", "dump", "permissions", path)))


def check_result(merged, signed, native):
    require(meta(signed).get("name") == "app.morphe.android.youtube", "Unexpected output package")
    xml = inspect_manifest(signed)
    require("app.morphe.android.gms" in xml and "isSplitRequired" not in xml
            and "requiredSplitTypes" not in xml and "android.permission.REQUEST_DELETE_PACKAGES" not in xml,
            "Unexpected manifest")
    require(not permissions(signed) - permissions(merged), "New Android permissions")
    def authorities(doc):
        return set(re.findall(r'android:authorities\(.*?\)="([^"]+)"', doc))
    require(not authorities(xml) & authorities(inspect_manifest(merged)), "Provider collision")
    with ZipFile(signed) as out, ZipFile(native) as source:
        require(out.testzip() is None, "ZIP verification failed")
        libs = {n for n in source.namelist() if n.startswith("lib/") and n.endswith(".so")}
        require(libs and libs == {n for n in out.namelist() if n.startswith("lib/") and n.endswith(".so")},
                "Native library set changed")
        for n in libs:
            require(source.read(n) == out.read(n), "Native code changed")
    run("zipalign", "-c", "-p", "4", signed)
    return len(libs)


def sign(work, keys):
    keys.mkdir(parents=True, mode=0o700, exist_ok=True)
    key, pw = keys / "signing.p12", keys / "signing.pass"
    if not key.exists() and not pw.exists():
        with pw.open("x") as f:
            f.write(secrets.token_hex(32) + "\n")
        run("keytool", "-genkeypair", "-alias", "local", "-keystore", key, "-storepass:file", pw,
            "-keyalg", "RSA", "-keysize", "3072", "-validity", "3650", "-dname", "CN=QuietFeed Local")
    require(key.is_file() and pw.is_file(), "Incomplete signing key. Restore your private backup.")
    dest = work / "02-QuietFeed.apk"
    run("apksigner", "sign", "--ks", key, "--ks-pass", "file:" + str(pw),
        "--out", dest, work / "ready.apk")
    return dest


def build(args):
    for name in ["java", "javac", "keytool", "apksigner", "aapt2", "zipalign"] + (["adb"] if args.adb else []):
        require(shutil.which(name), f"{name} missing from PATH. Check the setup guide.")
    require(int(run("java", "--version").split()[1].split(".")[0]) >= 21, "Use JDK 21 or newer.")
    require(not args.out.exists(), "Output directory already exists. Choose another --out.")
    require(sys.flags.optimize == 0, "Run without Python optimization to keep structural checks enabled")
    args.out.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=args.out.parent) as tmp:
        work = Path(tmp).resolve()
        src = work / "input"
        src.mkdir()
        print("[1/5] Checking original APKs", flush=True)
        if args.adb:
            pull(src)
        else:
            unpack(args.archive, src)
        native = check_input(src)
        for name in LOCK:
            shutil.copyfile(args.tools / name, work / name)
            check_tool(work / name)
        mg = work / "micro802.apk"
        signature(mg, MICROG)
        require(meta(mg).get("name") == "app.morphe.android.gms", "Wrong MicroG package")
        print("[2/5] Merging verified splits", flush=True)
        merged = work / "phone-merged.apk"
        run("java", "-jar", "editor.jar", "m", "-i", src, "-o", merged, cwd=work)
        print("[3/5] Applying six Morphe patches", flush=True)
        enabled = [arg for patch in PATCHES for arg in ("-e", patch)]
        run("java", "-XX:ActiveProcessorCount=4", "-Xmx3600m", "-jar", "morcli.jar",
            "patch", "--exclusive", "--unsigned", "-p", "dev7.mpp", *enabled,
            "-o", "phone-unsigned.apk", "-r", "result.json", merged, cwd=work)
        result = json.loads((work / "result.json").read_text())
        require(result["success"] and not result["failedPatches"]
                and set(result["appliedPatches"]) == set(PATCHES), "Patch report mismatch")
        print("[4/5] Setting feed defaults and removing the uninstall request", flush=True)
        run("javac", "-proc:none", "-cp", "morcli.jar", "-d", ".", ROOT / "src/Preferences.java", cwd=work)
        with ZipFile(work / "phone-unsigned.apk") as z:
            for i, name in [(12, "video.dex"), (13, "shared.dex")]:
                (work / name).write_bytes(z.read(f"classes{i}.dex"))
                run("java", "-cp", "." + os.pathsep + "morcli.jar", "Preferences", name,
                    f"classes{i}.dex", cwd=work)
        run(sys.executable, "-I", "-c", "import runpy,sys;sys.path.insert(0,sys.argv[1]);runpy.run_module('package')",
            ROOT / "src", cwd=work)
        print("[5/5] Signing and checking the output", flush=True)
        signed = sign(work, args.keys)
        cert = signature(signed)
        count = check_result(merged, signed, native)
        release = work / "output"
        release.mkdir()
        files = [mg.rename(release / "01-MicroG.apk"), signed.rename(release / signed.name)]
        report = dict(version=VERSION, patches=PATCHES, libraries=count, signer=cert,
                      sha256={f.name: sha(f) for f in files}, microg="upstream 8.0.2")
        (release / "report.json").write_text(json.dumps(report, indent=2) + "\n")
        release.rename(args.out)
        print("Built", args.out)


def main():
    os.umask(0o077)
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tools", type=Path, default=ROOT / "tools")
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("fetch", help="Download and verify the four pinned tools")
    task = sub.add_parser("build", help="Build from your own arm64 YouTube installation")
    choice = task.add_mutually_exclusive_group(required=True)
    choice.add_argument("--archive", type=Path)
    choice.add_argument("--adb", action="store_true")
    task.add_argument("--keys", type=Path, default=Path.home() / ".quietfeed")
    task.add_argument("--out", type=Path, default=ROOT / "out")
    args = parser.parse_args()
    if args.command == "fetch":
        fetch(args.tools)
    else:
        build(args)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, OSError, BadZipFile, RuntimeError) as exc:
        sys.exit(f"QuietFeed stopped. {exc}")
