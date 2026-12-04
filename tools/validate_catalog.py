#!/usr/bin/env python3
"""Validate the bundled catalog.

Offline (default): schema and cross-reference checks. Run in CI.
Online (--online): also confirms each F-Droid package exists and flags entries that are
still marked unverified. Run this locally, then flip "verified" to true for passing apps.
"""
import json, sys, glob, os, re, urllib.request, urllib.error

ROOT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "catalog")
errors = []

def err(msg): errors.append(msg)
def load(path):
    with open(path) as f: return json.load(f)

cats = load(os.path.join(ROOT, "categories.json"))
cat_ids = {c["id"] for c in cats}
if len(cat_ids) != len(cats): err("duplicate category ids")
for c in cats:
    if not isinstance(c.get("core", False), bool): err(f"category {c['id']}: core must be true or false")

apps = []
for path in sorted(glob.glob(os.path.join(ROOT, "apps", "*.json"))):
    expected_cat = os.path.splitext(os.path.basename(path))[0]
    for a in load(path):
        apps.append(a)
        for k in ("id", "name", "category", "license", "summary", "packageName", "source"):
            if k not in a: err(f"{a.get('id', path)}: missing '{k}'")
        if a.get("category") != expected_cat: err(f"{a.get('id')}: category '{a.get('category')}' in {expected_cat}.json")
        if a.get("category") not in cat_ids: err(f"{a.get('id')}: unknown category")
        if not re.fullmatch(r"[A-Za-z][\w]*(\.[\w]+)+", a.get("packageName", "")): err(f"{a.get('id')}: bad packageName")
        src = a.get("source", {})
        if src.get("type") not in ("fdroid", "github"): err(f"{a.get('id')}: unknown source type")
        if src.get("type") == "github" and not src.get("assetPattern"): err(f"{a.get('id')}: github source needs assetPattern")
        if src.get("type") == "github" and not a.get("signer"): err(f"{a.get('id')}: github source needs a pinned 'signer' (SHA-256 of the signing certificate)")
        for fp in a.get("signer", []):
            if not re.fullmatch(r"[0-9a-fA-F]{64}", fp): err(f"{a.get('id')}: signer '{fp}' is not a 64-digit SHA-256 hex string")

ids = [a["id"] for a in apps]
for dup in {i for i in ids if ids.count(i) > 1}: err(f"duplicate app id {dup}")
pkgs = [a["packageName"] for a in apps]
for dup in {i for i in pkgs if pkgs.count(i) > 1}: err(f"duplicate packageName {dup}")

by_id = {a["id"]: a for a in apps}
for path in sorted(glob.glob(os.path.join(ROOT, "bundles", "*.json"))):
    b = load(path)
    for app_id in b["apps"]:
        if app_id not in by_id: err(f"bundle {b['id']}: unknown app '{app_id}'")

roms = load(os.path.join(ROOT, "roms.json"))
if sum(1 for r in roms if not r["detectPackages"]) != 1: err("roms.json needs exactly one fallback profile (empty detectPackages)")
for r in roms:
    for c in r["ships"]:
        if c not in cat_ids: err(f"rom {r['id']}: unknown category '{c}'")

if "--online" in sys.argv:
    for a in apps:
        if a["source"]["type"] != "fdroid": continue
        pkg = a["source"].get("packageName") or a["packageName"]
        try:
            urllib.request.urlopen(f"https://f-droid.org/api/v1/packages/{pkg}", timeout=20)
            print(f"ok       {pkg}" + ("" if a.get("verified") else "   (set verified: true)"))
        except urllib.error.HTTPError as e:
            err(f"{a['id']}: {pkg} -> HTTP {e.code} on F-Droid")
        except Exception as e:
            err(f"{a['id']}: {pkg} -> {e}")

if errors:
    print("\n".join(f"ERROR: {e}" for e in errors)); sys.exit(1)
print(f"catalog OK: {len(cats)} categories, {len(apps)} apps")
