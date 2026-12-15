"""The repositories the converter reads: their public indexes and how to read an entry."""
import json
from dataclasses import dataclass, field

from .util import StepFailed


@dataclass
class Repo:
    key: str
    kind: str                 # "manga" or "anime"
    index_url: str
    has_jar: bool             # publishes ready-made .jar files next to the .apk


REPOS = {
    # Keiyoushi (manga). Index and files are on the "repo" branch / releases of keiyoushi/extensions.
    "keiyoushi": Repo("keiyoushi", "manga",
                      "https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.json", True),
    # Yuzono (anime). Only .apk files; their address is inside the index entries.
    "yuzono": Repo("yuzono", "anime",
                   "https://raw.githubusercontent.com/yuzono/anime-repo/repo/index.json", False),
    # Yuzono Cursed Manga (redirects to mojuru/cursed-manga-repo; E-Hentai, Hitomi, NHentai, etc.).
    "cursed": Repo("cursed", "manga",
                   "https://raw.githubusercontent.com/mojuru/cursed-manga-repo/repo/index.json", True),
}


@dataclass
class Ext:
    repo: str
    name: str
    pkg: str
    version: str
    code: int
    langs: list
    nsfw: int
    icon: str
    apk_url: str
    jar_url: str
    sources: list = field(default_factory=list)   # as the repository index lists them
    content_warning: str = ""

    @property
    def lang(self):
        return "all" if len(set(self.langs)) != 1 else self.langs[0]

    @property
    def key(self):
        return f"{self.pkg}-{self.version}"


def parse_index(data, repo):
    exts = []
    for e in data["extensionList"]["extensions"]:
        res = e.get("resources", {})
        srcs = e.get("sources", [])
        cw = e.get("contentWarning", "")
        exts.append(Ext(
            repo=repo.key, name=e["name"], pkg=e["packageName"], version=str(e["versionName"]),
            code=int(e.get("versionCode", 0)), langs=[s["language"] for s in srcs] or ["all"],
            # Only the repository's NSFW mark counts as adult (the app's own index reader does the same).
            nsfw=1 if cw == "CONTENT_WARNING_NSFW" else 0,
            icon=res.get("iconUrl", ""), apk_url=res.get("apkUrl", ""), jar_url=res.get("jarUrl", ""),
            sources=srcs, content_warning=cw))
    return exts


def fetch_index(repo, cache_file, timeout=120, refresh=True):
    """Downloads the repository's index (kept in [cache_file]); the extensions it lists."""
    from .util import download
    if refresh or not cache_file.exists():
        download(repo.index_url, cache_file, timeout)
    try:
        return parse_index(json.loads(cache_file.read_text()), repo)
    except Exception as ex:
        raise StepFailed("download", f"the index of {repo.key} is not readable: {ex}")
