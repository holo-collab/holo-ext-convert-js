#!/usr/bin/env python3
"""Builds the files for publishing converted modules: compressed copies of the modules, the list (index.json) the
app reads, release notes, and the commands that would upload them. It only prints the commands unless --really is
given. Nothing in here is run by the converter itself."""
import argparse
from concurrent.futures import ProcessPoolExecutor
import gzip
import hashlib
import json
import os
import shlex
import shutil
import subprocess
import sys
from datetime import date

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MAX_ASSETS = 900          # a release holds at most 1000 files
UPSTREAM = {
    "keiyoushi": "keiyoushi/extensions-source",
    "yuzono": "yuzono/anime-extensions",
    "cursed": "yuzono/cursed-manga-extensions",
}


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""):
            h.update(b)
    return h.hexdigest()


def squeeze(src, dst):
    """gzip without a name or time stamp, so the same module always gives the same file."""
    with open(src, "rb") as f, open(dst, "wb") as raw:
        with gzip.GzipFile(filename="", mode="wb", fileobj=raw, compresslevel=9, mtime=0) as z:
            shutil.copyfileobj(f, z)


def unsqueeze_sha(path):
    h = hashlib.sha256()
    with gzip.open(path, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""):
            h.update(b)
    return h.hexdigest()


def load_sources(folders, excluded):
    entries, problems = [], []
    for d in folders:
        idx = os.path.join(d, "index.json")
        if not os.path.isfile(idx):
            problems.append(f"{d}: no index.json")
            continue
        repo = os.path.basename(os.path.normpath(d))
        for e in json.load(open(idx))["extensions"]:
            if e["pkg"] in excluded:
                continue
            e = dict(e)
            e["_dir"], e["_repo"] = d, repo
            entries.append(e)
    return entries, problems


def origin_has_branch(branch, query_remote=False):
    """True when `origin/<branch>` already exists; checks local refs in dry-run unless `origin` is local or `query_remote` is set."""
    r = subprocess.run(["git", "rev-parse", "--verify", "--quiet", f"refs/remotes/origin/{branch}"],
                       capture_output=True, text=True)
    if r.returncode == 0 and not query_remote:
        return True
    remote = subprocess.run(["git", "config", "--get", "remote.origin.url"], capture_output=True, text=True)
    url = remote.stdout.strip()
    if not url:
        return False
    if query_remote or os.path.isdir(url):
        ls = subprocess.run(["git", "ls-remote", "--exit-code", "--heads", "origin", branch],
                            capture_output=True, text=True)
        return ls.returncode == 0
    return False


def _stage_one(task):
    e, assets, ext, compress = task
    src = os.path.join(e["_dir"], e["module"])
    if not os.path.isfile(src):
        return None, f"{e['pkg']}: module file missing: {src}"
    if sha256(src) != e["sha256"] or os.path.getsize(src) != e["size"]:
        return None, f"{e['pkg']}: the module does not match the list it came from"
    name = os.path.basename(e["module"]).removesuffix(".js") + ext
    dst = os.path.join(assets, name)
    if compress == "gzip":
        squeeze(src, dst)
        if unsqueeze_sha(dst) != e["sha256"]:
            return None, f"{e['pkg']}: unpacking the compressed file does not give the module back"
    else:
        shutil.copyfile(src, dst)
    o = {k: v for k, v in e.items() if not k.startswith("_")}
    o.update({
        "languages": sorted({s.get("lang", "") for s in e.get("sources", [])} - {""}) or [e.get("lang", "")],
        "module": name, "sha256": sha256(dst), "size": os.path.getsize(dst),
        "upstream": UPSTREAM.get(e["_repo"], e["_repo"]), "upstream_version": e["version"],
    })
    if compress == "gzip":
        o["encoding"] = "gzip"
        o["unpacked_sha256"], o["unpacked_size"] = e["sha256"], e["size"]
    return o, None


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--src", action="append", help="a converted folder with index.json (default: out/keiyoushi and out/yuzono)")
    ap.add_argument("--staging", default=os.path.join(ROOT, "work", "publish"), help="where the files are built (default work/publish)")
    ap.add_argument("--compress", choices=["gzip", "none"], default="gzip",
                    help="gzip: smaller downloads, but the app must unpack them (see PUBLISHING.md); none: the app as it is today reads them")
    ap.add_argument("--owner", default="OWNER", help="GitHub account of the repository")
    ap.add_argument("--repo-name", default="REPO", help="repository name")
    ap.add_argument("--tag", default="modules-" + date.today().strftime("%Y%m%d"), help="release tag (more releases get -2, -3 ...)")
    ap.add_argument("--base-url", help="where the module files will be downloaded from; default: the GitHub release address "
                                        "(the list then holds absolute addresses, one release per %d files)" % MAX_ASSETS)
    ap.add_argument("--mirror-dir", help="also write a tree for another host: index.json with relative addresses next to the files")
    ap.add_argument("--exclude-file", default=os.path.join(ROOT, "tools", "publish-excluded.txt"),
                    help="package names (one per line) left out, for example when their licence does not allow it")
    ap.add_argument("--dead-file", default=os.path.join(ROOT, "tools", "publish-dead.txt"),
                    help="package names (then '  # what was seen') of sources that did not answer: left out of the lists and named in dead.md")
    ap.add_argument("--really", action="store_true", help="run the upload commands (otherwise they are only printed)")
    a = ap.parse_args()

    folders = a.src or [d for d in (os.path.join(ROOT, "out", "keiyoushi"), os.path.join(ROOT, "out", "yuzono"), os.path.join(ROOT, "out", "cursed")) if os.path.isfile(os.path.join(d, "index.json"))]
    excluded = set()
    if os.path.isfile(a.exclude_file):
        excluded = {l.split("#")[0].strip() for l in open(a.exclude_file) if l.split("#")[0].strip()}
    dead = {}
    if os.path.isfile(a.dead_file):
        for l in open(a.dead_file):
            pkg, _, why = l.partition("#")
            if pkg.strip() and not l.startswith("#"):
                dead[pkg.strip()] = why.strip()
    excluded |= set(dead)
    entries, problems = load_sources(folders, excluded)
    if problems:
        print("\n".join(problems), file=sys.stderr)
        return 2
    ext = ".js.gz" if a.compress == "gzip" else ".js"
    stage = os.path.abspath(a.staging)
    assets, repo_dir = os.path.join(stage, "assets"), os.path.join(stage, "repo")
    for d in (assets, repo_dir):
        shutil.rmtree(d, ignore_errors=True)
        os.makedirs(d)

    if dead:
        with open(os.path.join(stage, "dead.md"), "w") as f:
            f.write("# Left out: sources that did not answer\n\nNot published in the lists. One pass is a hint, not proof.\n\n")
            f.write("\n".join(f"- {k}: {v}" for k, v in sorted(dead.items())) + "\n")
    out_entries, errors = [], []
    sorted_entries = sorted(entries, key=lambda x: (x["_repo"], x["pkg"]))
    tasks = [(e, assets, ext, a.compress) for e in sorted_entries]
    workers = min(os.cpu_count() or 4, 12)
    if len(tasks) > 1 and workers > 1:
        with ProcessPoolExecutor(max_workers=workers) as pool:
            results = list(pool.map(_stage_one, tasks))
    else:
        results = [_stage_one(t) for t in tasks]
    for o, err in results:
        if err:
            errors.append(err)
        else:
            out_entries.append(o)
    if errors:
        print("\n".join(errors), file=sys.stderr)
        return 3

    # which release holds which file
    chunks = [out_entries[i:i + MAX_ASSETS] for i in range(0, len(out_entries), MAX_ASSETS)] or [[]]
    tags = [a.tag if i == 0 else f"{a.tag}-{i + 1}" for i in range(len(chunks))]
    gh_base = f"https://github.com/{a.owner}/{a.repo_name}/releases/download"

    def listing(address_of, adult=False):
        # The default list holds only general-audience entries; the adult ones go to their own file.
        return {"format": "holo-wasm-extensions", "version": 1, "name": "Converted extensions (adult)" if adult else "Converted extensions",
                "extensions": [dict(e, module=address_of(e, ci)) for ci, ch in enumerate(chunks) for e in ch if bool(e.get("nsfw")) == adult]}

    def address(e, ci):
        return (a.base_url.rstrip("/") + "/" + e["module"]) if a.base_url else f"{gh_base}/{tags[ci]}/{e['module']}"

    for fn, adult in (("index.json", False), ("index-adult.json", True)):
        with open(os.path.join(repo_dir, fn), "w") as f:
            json.dump(listing(address, adult), f, indent=1, ensure_ascii=False)
    template = open(os.path.join(ROOT, "RELEASE-NOTES.template.md")).read()
    max_notes = 120_000  # GitHub release body limit is 125,000 characters.
    for ci, ch in enumerate(chunks):
        row_lines = [f"| {e['module']} | {e['name']} | {e['pkg']} | {e['upstream_version']} | {e.get('kind') or 'manga'} | {'yes' if e.get('nsfw') else 'no'} |" for e in ch]
        def render(lines):
            return template.replace("{{DATE}}", date.today().isoformat()).replace("{{ROWS}}", "\n".join(lines)).replace(
                "{{INDEX_ADDRESS}}", f"https://raw.githubusercontent.com/{a.owner}/{a.repo_name}/repo/index.json")
        notes = render(row_lines)
        if len(notes) > max_notes:
            kept = list(row_lines)
            while kept:
                omitted = len(row_lines) - len(kept)
                tail = f"| ... | ({omitted} more modules; see index.json and index-adult.json) | | | | |"
                notes = render(kept + [tail])
                if len(notes) <= max_notes:
                    break
                kept.pop()
        open(os.path.join(stage, f"release-notes-{tags[ci]}.md"), "w").write(notes)

    # checks on what was written: every listed file exists with the listed size and checksum
    both = [json.load(open(os.path.join(repo_dir, fn)))["extensions"] for fn in ("index.json", "index-adult.json")]
    if any(e.get("nsfw") for e in both[0]) or not all(e.get("nsfw") for e in both[1]) or len(both[0]) + len(both[1]) != len(out_entries):
        print("CHECK FAILED: the default list must hold only general-audience entries, the adult list only adult ones", file=sys.stderr)
        return 4
    for e in both[0] + both[1]:
        p = os.path.join(assets, os.path.basename(e["module"]))
        if not os.path.isfile(p) or sha256(p) != e["sha256"] or os.path.getsize(p) != e["size"]:
            print(f"CHECK FAILED: {e['pkg']}", file=sys.stderr)
            return 4
    print(f"staged {len(out_entries)} modules in {stage} ({a.compress}); every checksum and size in the list matches its file")

    if a.mirror_dir:
        m = os.path.abspath(a.mirror_dir)
        os.makedirs(m, exist_ok=True)
        for fn in os.listdir(assets):
            shutil.copyfile(os.path.join(assets, fn), os.path.join(m, fn))
        for fn, adult in (("index.json", False), ("index-adult.json", True)):
            with open(os.path.join(m, fn), "w") as f:
                json.dump(listing(lambda e, ci: e["module"], adult), f, indent=1, ensure_ascii=False)
        print(f"mirror tree written to {m} (the lists have relative addresses)")

    # the commands
    repo = f"{a.owner}/{a.repo_name}"
    cmds = []
    for ci, ch in enumerate(chunks):
        files = [os.path.join(assets, e["module"]) for e in ch]
        cmds.append(["gh", "release", "create", tags[ci], "--repo", repo, "--title", f"Converted extensions {tags[ci]}",
                     "--notes-file", os.path.join(stage, f"release-notes-{tags[ci]}.md")])
        for i in range(0, len(files), 40):
            cmds.append(["gh", "release", "upload", tags[ci], "--repo", repo, "--clobber"] + files[i:i + 40])
    wt = os.path.join(stage, "repo-branch")
    shutil.rmtree(wt, ignore_errors=True)
    has_repo = origin_has_branch("repo", query_remote=a.really)
    cmds += [["git", "worktree", "prune"]]
    if has_repo:
        cmds += [
            ["git", "fetch", "origin", "repo"],
            ["git", "worktree", "add", "--detach", wt, "FETCH_HEAD"],
        ]
    else:
        cmds += [
            ["git", "worktree", "add", "--detach", wt],
            ["git", "-C", wt, "switch", "--orphan", "repo"],
        ]
    cmds += [
        ["cp", os.path.join(repo_dir, "index.json"), os.path.join(wt, "index.json")],
        # The adult list is staged too; whether it is published at all is the owner's decision (leave it out of the branch to not).
        ["cp", os.path.join(repo_dir, "index-adult.json"), os.path.join(wt, "index-adult.json")],
        ["git", "-C", wt, "add", "index.json", "index-adult.json"],
        ["git", "-C", wt, "commit", "-m", "Update the list"],
        ["git", "-C", wt, "push", "origin", "HEAD:refs/heads/repo"],
        ["git", "worktree", "remove", "--force", wt],
    ]
    print("\nCommands " + ("(RUNNING them)" if a.really else "(dry run: these are only printed)") + ":")
    for c in cmds:
        short = c if len(c) < 12 else c[:8] + [f"... {len(c) - 8} more files"]
        print("  " + " ".join(shlex.quote(x) for x in short))
    if a.really:
        for c in cmds:
            subprocess.run(c, check=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
