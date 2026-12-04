#!/usr/bin/env python3
"""Reads the latest release of each repo in tools/github_candidates.tsv and prints, per APK asset:
the size, the digest GitHub publishes (if any), whether the downloaded file matches it, and the
signing certificate SHA-256 reported by apksigner.

Informational. The signer printed here is what the release is signed with TODAY. It is not proof
the key is the developer's: a person must compare it with the developer's own published fingerprint
before it goes into the catalog. Needs GITHUB_TOKEN (for rate limits) and apksigner on PATH or in
$ANDROID_HOME/build-tools. Run only in CI or on a throwaway machine: it downloads and inspects APKs
but never runs them.
"""
import glob, hashlib, json, os, re, shutil, subprocess, sys, tempfile, urllib.request

MAX_APKS_PER_REPO = 2
MAX_BYTES = 200 * 1024 * 1024
TSV = os.path.join(os.path.dirname(os.path.abspath(__file__)), "github_candidates.tsv")


def api(url):
    req = urllib.request.Request(url, headers={"Accept": "application/vnd.github+json", "User-Agent": "foss-suite-probe"})
    tok = os.environ.get("GITHUB_TOKEN")
    if tok:
        req.add_header("Authorization", f"Bearer {tok}")
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.load(r)


def find_apksigner():
    p = shutil.which("apksigner")
    if p:
        return p
    root = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""
    found = sorted(glob.glob(os.path.join(root, "build-tools", "*", "apksigner")))
    return found[-1] if found else None


def download(url, dest):
    req = urllib.request.Request(url, headers={"User-Agent": "foss-suite-probe"})
    h = hashlib.sha256()
    n = 0
    with urllib.request.urlopen(req, timeout=120) as r, open(dest, "wb") as f:
        while True:
            chunk = r.read(1 << 20)
            if not chunk:
                break
            n += len(chunk)
            if n > MAX_BYTES:
                raise RuntimeError("too large")
            h.update(chunk)
            f.write(chunk)
    return h.hexdigest()


def find_aapt2():
    p = shutil.which("aapt2")
    if p:
        return p
    root = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""
    found = sorted(glob.glob(os.path.join(root, "build-tools", "*", "aapt2")))
    return found[-1] if found else None


def package_name(aapt2, apk):
    if not aapt2:
        return "unknown"
    out = subprocess.run([aapt2, "dump", "packagename", apk], capture_output=True, text=True, timeout=60)
    return out.stdout.strip() or "unknown"


def signers(apksigner, apk):
    out = subprocess.run([apksigner, "verify", "--print-certs", apk], capture_output=True, text=True, timeout=120)
    certs = re.findall(r"certificate SHA-256 digest: ([0-9a-f]{64})", out.stdout)
    return sorted(set(certs)), (out.stderr.strip().splitlines() or [""])[0][:120]


def main():
    apksigner = find_apksigner()
    aapt2 = find_aapt2()
    if not apksigner:
        print("GHPROBE ERROR apksigner not found")
    rows = [l.rstrip("\n").split("\t") for l in open(TSV) if l.strip() and not l.startswith("#")]
    tmp = tempfile.mkdtemp(prefix="ghprobe-")
    for ident, repo in rows:
        try:
            rel = api(f"https://api.github.com/repos/{repo}/releases/latest")
        except Exception as e:
            print(f"GHPROBE NORELEASE {ident} {repo} {type(e).__name__} {getattr(e, 'code', '')}")
            continue
        assets = rel.get("assets", [])
        apks = [a for a in assets if a["name"].lower().endswith(".apk")]
        print(f"GHPROBE RELEASE {ident} {repo} tag={rel.get('tag_name')} published={str(rel.get('published_at'))[:10]} "
              f"prerelease={rel.get('prerelease')} assets={len(assets)} apks={len(apks)}")
        if not apks:
            print(f"GHPROBE NOAPK {ident} assets={[a['name'] for a in assets][:8]}")
            continue
        for a in apks[:MAX_APKS_PER_REPO]:
            digest = (a.get("digest") or "")
            dest = os.path.join(tmp, f"{ident}-{a['name']}")
            try:
                actual = download(a["browser_download_url"], dest)
            except Exception as e:
                print(f"GHPROBE ASSET {ident} {a['name']} size={a['size']} digest={digest or 'none'} download-failed={type(e).__name__}")
                continue
            match = "n/a" if not digest.startswith("sha256:") else ("match" if digest[7:] == actual else "MISMATCH")
            sig, err = signers(apksigner, dest) if apksigner else ([], "no apksigner")
            print(f"GHPROBE ASSET {ident} {a['name']} size={a['size']} digest={digest or 'none'} digest-check={match} package={package_name(aapt2, dest)} signers={','.join(sig) or 'none'} {err if not sig else ''}".rstrip())
            os.remove(dest)
        print(f"GHPROBE NOTE {ident} other-apks={[a['name'] for a in apks[MAX_APKS_PER_REPO:]][:6]}")
    shutil.rmtree(tmp, ignore_errors=True)


if __name__ == "__main__":
    sys.exit(main())
