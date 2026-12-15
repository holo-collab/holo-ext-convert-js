# holo-ext-convert-js

Turns Android reader extensions into single JavaScript module files (`build: "jsc"`) that the Holo Manga app can run with
QuickJS or Apple JavaScriptCore, and writes the list file the app installs them from.

Two upstream repositories are supported: the Keiyoushi manga extensions and the Yuzono anime extensions.
Each module is a changed copy of an upstream extension (see NOTICE for what is changed and under which
licence). This repository holds the converter. The converted modules are not kept in git: they are published
as release files, and the list the app reads is kept on the `repo` branch.

## What the converter does for one extension

1. **download** the package from the upstream repository (Keiyoushi also publishes ready-made `.jar` files;
   Yuzono publishes `.apk` files only).
2. **dex2jar**: for an `.apk` without a jar, turn the Android bytecode into Java classes.
3. **prepare**: rewrite calls to a few JDK methods that TeaVM does not have (`tools/Patcher.java`), find the
   extension's entry class in its manifest, and write the type table for it.
4. **teavm**: compile the extension, the Kotlin library, OkHttp, jsoup and the stand-ins in `shim/conv`
   (small replacements for the Android and extension-API classes) to JavaScript (`holoMain`, calling global `holoHost`).
5. **check**: load the module with the app's own interpreter, offline, and ask it `version` and `sources`.
   What it reports goes into the list entry.

Every step has a time limit. A failure is put in one category: `download`, `dex2jar`, `prepare`,
`missing_stand_in` (with the class or method TeaVM could not find), `teavm_error`,
`module_load`, `module_trap` or `timeout`.

## What you need

Python 3.11 or newer (standard library only), JDK 21, Rust (for the small check runner, which
uses the app's `crates/ext-wasm` crate by path), and network access for the first setup. `./holo-convert setup`
fetches Gradle (through the wrapper), TeaVM, Kotlin, ASM and dex2jar and builds the check runner.

Settings live in `settings.json` (not committed) or in environment variables:

| Setting | Variable | Meaning |
| --- | --- | --- |
| `work` | `HOLO_WORK` | downloads, build folders, tools, logs (default `work/`) |
| `out` | `HOLO_OUT` | results (default `out/`) |
| `app_crate` | `HOLO_APP_CRATE` | the app's `crates/ext-wasm` folder |
| `jobs` | `HOLO_JOBS` | conversions at once |
| `teavm_jobs` | `HOLO_TEAVM_JOBS` | simultaneous TeaVM builds per batch (0 for automatic) |

TeaVM runs inside reusable Gradle JVMs. A batch normally allows one JVM per six available
CPUs, with at least one and at most the number of active conversions. The report lists time spent waiting for a JVM
as `seconds.teavm_wait` when the wait exceeds 0.1 seconds.

Setup compiles the shared Kotlin classes once. Gradle reuses them across different APKs
and rebuilds them when their inputs change. Existing installations populate this cache
on the next conversion. Each APK still supplies its own entry point and type table.

Conversions reuse Gradle's build cache and compiler JVM. New Gradle daemons started for
conversion have a two-minute idle timeout. The offline module check still runs on every build.
To rebuild without Gradle caches, set `HOLO_NO_CACHE=1`.

Time limits (`t_download`, `t_teavm`, ...) and `min_free_gb` can be set in `settings.json` too.

## Converting

```
./holo-convert setup                       # once
./convert-one <extension>                  # a name, a package or the end of a package; --repo yuzono for anime
./convert-all keiyoushi --only-changed     # a whole repository; safe to stop and start again
```

`convert-all` converts what is new, what changed upstream, and what was converted by an older converter
build. `--retry-failed` also retries failures. `--pkgs FILE|a,b` limits it to some packages and
`--max-minutes M` stops starting new ones after M minutes. A failure of one extension never stops the run.
It uses a lot of memory and processor time, so cap it when the machine is shared, for example with
`systemd-run --user --scope -p MemoryMax=24G nice -n 10 ./convert-all ...` and a small `jobs` setting.

Results are written to `out/<repo>/`: `index.json` (the list), the modules, `report.json` and `report.md`
(status and failure categories) and `state.json` (what was done, for resuming).

## Checking

```
./check-one <module.js>                           # version and sources, offline
./holo-convert contract <module.js> --lang en     # version, sources, filters, filtered search, settings, covers: format checked
./holo-convert contract <module.js> --lang en --live     # also real site calls (a few requests)
./holo-convert anime-check <module.js> --lang en --live  # anime: list, details, episodes, video list
./holo-convert selftest [--anime]                 # builds a fake extension and checks every stand-in and command
./holo-convert verify-index out/<repo>/index.json # reads the list with the app's own reader
python3 -I -m unittest discover -s tests/contract
```

Live checks are never run by `convert-all`. Use them sparingly: one pass per site, a few requests, and do
not work around a block or a challenge page; record the site as blocked instead.

`./holo-convert scan <extension.jar>` lists the classes a jar uses that the runtime has no stand-in for, without
building. `./holo-convert report <repo>` writes the list and reports again from the state file.

## The module format (runtime 4+)

A module is a TeaVM-generated JavaScript bundle whose `holoMain` entrypoint interacts with the host's `holoHost` bridge (HTTP requests, persistent preferences, `jsEval`, `img`, log, clock, sleep, random). The module does no
DNS, TLS or sockets itself; the app does the network calls. The app sends one command line at a time, the
module answers `OK` and a body, or `ERROR` and a text. Fields are separated by tabs; tabs, newlines and
backslashes inside a field are written `\t`, `\n`, `\\`.

Manga modules answer:

| Command | Answer |
| --- | --- |
| `version` | `3` |
| `sources` | `id lang name latest site settings` per source |
| `popular`, `latest <lang> <page>` | `hasNextPage <bool>`, then `url title thumbnail` |
| `search <lang> <page>\t<query>[\t<filters json>]` | the same, with the filter states applied |
| `filters <lang>` | one line of JSON, the filter list |
| `settings <lang>`, `setsetting <lang> <key>\t<value json>` | the extension's preference screen as JSON, and a change to it |
| `details <lang> <url>` | `key value` lines |
| `chapters <lang> <url>` | `url name number date scanlator` |
| `pages <lang> <url>` | `index url image_url` |
| `image <lang> <index>\t<url>\t<image url>`, `cover <lang> <url>` | the request to send for the picture: `url`, then `header name value` lines (cookies included) |

Anime modules (list entries have `"kind": "anime"`, and the `sources` line has `anime` as its seventh field)
answer `popular`, `latest`, `search`, `filters`, `settings`, `setsetting`, `details`, `cover` and `image` the
same way, and:

| Command | Answer |
| --- | --- |
| `episodes <lang> <url>` | `url name number date scanlator`, newest first |
| `videos <lang> <episode url>` | one JSON line: servers `{name, token, lazy, videos}` |
| `hoster <lang> <server token>` | one JSON line: the videos of a lazy server |
| `resolve <lang> <video token>` | one JSON line: one video with its address filled in |

A video is `{token, title, url, preferred, headers, subtitles, audio, detail}`. Tokens carry everything a later
command needs, because the module may be stopped between commands. Exactly one video is marked preferred:
the extension's own mark if it gives one, otherwise the one its own quality setting names, otherwise the first
one it listed. Header names are passed on as the extension wrote them (HTTP names are not case sensitive).
The exact formats are written as checkers in `holoconv/contract.py`.

## The list file

A JSON file the app reads: `format` `holo-wasm-extensions`, `version` 1, and `extensions`, each with `name`,
`pkg`, `version`, `code`, `lang`, `languages`, `nsfw` (1 when the upstream list marks it adult), `kind`
(anime only), `module` (an address, or a path relative to the list), `sha256` and `size` of the file as it is
downloaded, `icon`, `runtime`, `build` and `sources`.

## Publishing

`tools/publish.sh` builds the compressed files, the list and the release notes into a staging folder, checks
every checksum, and prints the commands it would run. It does nothing else unless `--really` is given.
`--mirror-dir DIR` writes the same files with relative addresses for copying to another host.

## What is not supported

Extensions that need things the module cannot do are reported as failures with the missing class named, or they convert and
fail when that part runs:

- Picture handling (`android.graphics` Bitmap and Canvas) is not provided; such extensions fail to convert.
- A web view and a JavaScript engine (QuickJS) have stand-ins: the extension converts and loads, and the call fails with a
  clear text ("web view is not available", "js_eval is not available") until the app offers a host call for it. The
  contract and anime checks name the missing call. The self-test uses test doubles to show what the call would carry.
- Local servers and sockets: the classes exist so that extensions which carry a small proxy server still convert, but the
  server cannot start.
- Key pair generation, dynamic class loading and some text layout classes are not provided.
- Torrent sources are not converted.
- Regular expressions use TeaVM's engine, which lacks some Unicode properties (`\p{IsHan}` and similar).
- Seasons, skip-intro times and related titles of anime extensions are not passed on.

## Same input, same output?

For the same package files and the same tool versions the module is meant to come out byte for byte the same
(TeaVM JS output is deterministic). A new package under an
old version name, or a different Gradle or JDK, can change the output. Changing anything under
`shim/` or `tools/` makes `convert-all --only-changed` convert everything again.

## Licence

The converter, the stand-ins and the tests are under the Apache License, Version 2.0 (`LICENSE`). The
modules are converted copies of extensions that are themselves under the Apache License, Version 2.0, with
the libraries named in `NOTICE` compiled in. Read `NOTICE` before redistributing modules.
