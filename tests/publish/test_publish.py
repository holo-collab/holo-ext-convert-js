"""The publish tool: the default list holds only general-audience entries, the adult ones are a separate list,
and every checksum in both lists matches the staged file (packed and unpacked)."""
import gzip, hashlib, importlib.util, json, os, shlex, subprocess, sys, tempfile, unittest

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def sha(b):
    return hashlib.sha256(b).hexdigest()


def git(cwd, *args):
    return subprocess.run(["git", "-C", cwd, *args], capture_output=True, text=True, check=True)


def make_git_repos():
    tmp = tempfile.mkdtemp()
    bare = os.path.join(tmp, "origin.git")
    work = os.path.join(tmp, "work")
    subprocess.run(["git", "init", "--bare", "-b", "main", bare], capture_output=True, text=True, check=True)
    subprocess.run(["git", "clone", bare, work], capture_output=True, text=True, check=True)
    git(work, "config", "user.name", "Test")
    git(work, "config", "user.email", "test@example.invalid")
    open(os.path.join(work, "README"), "w").write("hi\n")
    git(work, "add", "README")
    git(work, "commit", "-m", "init")
    git(work, "push", "-u", "origin", "main")
    return tmp, bare, work


def make_source_dir(tmp):
    src = os.path.join(tmp, "keiyoushi")
    os.makedirs(src, exist_ok=True)
    exts = []
    for pkg, nsfw in (("a.one", 0), ("a.two", 1), ("a.three", 0)):
        body = b"function holoMain(){}\n//" + pkg.encode() * 50
        open(os.path.join(src, pkg + "-1.js"), "wb").write(body)
        exts.append({"name": pkg, "pkg": pkg, "version": "1", "lang": "en", "nsfw": nsfw, "module": pkg + "-1.js",
                     "sha256": sha(body), "size": len(body), "runtime": 4, "build": "jsc"})
    json.dump({"format": "holo-wasm-extensions", "version": 1, "extensions": exts}, open(os.path.join(src, "index.json"), "w"))
    return src


def extract_git_and_cp_commands(stdout):
    cmds = []
    in_cmds = False
    for line in stdout.splitlines():
        if line.startswith("Commands "):
            in_cmds = True
            continue
        if in_cmds and line.startswith("  "):
            parts = shlex.split(line[2:])
            if parts and parts[0] in ("git", "cp"):
                cmds.append(parts)
    return cmds


class Publish(unittest.TestCase):
    def stage(self, compress):
        tmp = tempfile.mkdtemp()
        src = os.path.join(tmp, "keiyoushi")
        os.makedirs(src)
        exts = []
        for pkg, nsfw in (("a.one", 0), ("a.two", 1), ("a.three", 0)):
            body = b"function holoMain(){}\n//" + pkg.encode() * 50
            open(os.path.join(src, pkg + "-1.js"), "wb").write(body)
            exts.append({"name": pkg, "pkg": pkg, "version": "1", "lang": "en", "nsfw": nsfw, "module": pkg + "-1.js",
                         "sha256": sha(body), "size": len(body), "runtime": 4, "build": "jsc"})
        json.dump({"format": "holo-wasm-extensions", "version": 1, "extensions": exts}, open(os.path.join(src, "index.json"), "w"))
        stage = os.path.join(tmp, "stage")
        r = subprocess.run([sys.executable, "-I", os.path.join(ROOT, "tools", "publish.py"), "--src", src, "--staging", stage,
                            "--compress", compress, "--exclude-file", os.devnull], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stderr + r.stdout)
        load = lambda fn: json.load(open(os.path.join(stage, "repo", fn)))["extensions"]
        return stage, load("index.json"), load("index-adult.json")

    def test_adult_entries_are_a_separate_list(self):
        for compress in ("gzip", "none"):
            stage, general, adult = self.stage(compress)
            self.assertEqual(sorted(e["pkg"] for e in general), ["a.one", "a.three"])
            self.assertEqual([e["pkg"] for e in adult], ["a.two"])

    def test_gzip_lists_say_what_the_checksums_cover(self):
        stage, general, adult = self.stage("gzip")
        for e in general + adult:
            packed = open(os.path.join(stage, "assets", os.path.basename(e["module"])), "rb").read()
            self.assertEqual((e["sha256"], e["size"]), (sha(packed), len(packed)), "sha256/size: the file as served")
            self.assertEqual(packed[:2], b"\x1f\x8b")
            unpacked = gzip.decompress(packed)
            self.assertEqual((e["unpacked_sha256"], e["unpacked_size"]), (sha(unpacked), len(unpacked)))
            self.assertEqual(e["encoding"], "gzip")

    def test_repo_branch_commits_on_top_of_existing_origin_repo(self):
        tmp, bare, work = make_git_repos()
        # Seed an existing origin/repo branch with a prior commit.
        wt = os.path.join(tmp, "seed-wt")
        git(work, "worktree", "add", "--detach", wt)
        git(wt, "switch", "--orphan", "repo")
        open(os.path.join(wt, "index.json"), "w").write('{"old":true}\n')
        git(wt, "add", "index.json")
        git(wt, "commit", "-m", "old list")
        old_head = git(wt, "rev-parse", "HEAD").stdout.strip()
        git(wt, "push", "origin", "HEAD:refs/heads/repo")
        git(work, "worktree", "remove", "--force", wt)
        git(work, "fetch", "origin", "repo")

        src = make_source_dir(tmp)
        stage = os.path.join(tmp, "stage")
        r = subprocess.run([sys.executable, "-I", os.path.join(ROOT, "tools", "publish.py"),
                            "--src", src, "--staging", stage, "--exclude-file", os.devnull],
                           cwd=work, capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stderr + r.stdout)
        cmds = extract_git_and_cp_commands(r.stdout)
        self.assertTrue(cmds, r.stdout)
        self.assertFalse(any("--orphan" in c for c in cmds), f"should not create orphan when origin/repo exists: {cmds}")
        for c in cmds:
            subprocess.run(c, cwd=work, check=True, capture_output=True, text=True)
        new_head = git(bare, "rev-parse", "refs/heads/repo").stdout.strip()
        self.assertNotEqual(new_head, old_head)
        parents = git(bare, "rev-list", "--parents", "-n", "1", new_head).stdout.split()
        self.assertEqual(parents, [new_head, old_head], "new commit must build on top of prior origin/repo")
        listed = json.loads(git(bare, "show", "refs/heads/repo:index.json").stdout)
        self.assertEqual(sorted(e["pkg"] for e in listed["extensions"]), ["a.one", "a.three"])
        self.assertFalse(os.path.exists(os.path.join(stage, "repo-branch")), "staging worktree should be cleaned up")

    def test_repo_branch_creates_orphan_when_origin_repo_missing(self):
        tmp, bare, work = make_git_repos()
        src = make_source_dir(tmp)
        stage = os.path.join(tmp, "stage")
        r = subprocess.run([sys.executable, "-I", os.path.join(ROOT, "tools", "publish.py"),
                            "--src", src, "--staging", stage, "--exclude-file", os.devnull],
                           cwd=work, capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stderr + r.stdout)
        cmds = extract_git_and_cp_commands(r.stdout)
        self.assertTrue(any("--orphan" in c for c in cmds), f"expected orphan creation when origin/repo missing: {cmds}")
        for c in cmds:
            subprocess.run(c, cwd=work, check=True, capture_output=True, text=True)
        new_head = git(bare, "rev-parse", "refs/heads/repo").stdout.strip()
        parents = git(bare, "rev-list", "--parents", "-n", "1", new_head).stdout.split()
        self.assertEqual(parents, [new_head], "initial repo commit should have no parents")
        self.assertFalse(os.path.exists(os.path.join(stage, "repo-branch")), "staging worktree should be cleaned up")


if __name__ == "__main__":
    unittest.main()
