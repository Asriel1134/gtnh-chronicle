# GTNH Chronicle 2.2.0 — Official GTNH build framework

This project uses the official **GTNHGradle 2.0.34** convention plugin and
**RetroFuturaGradle 2.0.6** (resolved by GTNHGradle, not a renamed/labeled
custom compilation). The optional shared Blowdryer/Spotless configuration uses the official `LOCAL` mode. The three `gtnhShared/` files are byte-for-byte the [ExampleMod 0.2.2 tag](https://github.com/GTNewHorizons/ExampleMod1.7.10/tree/0.2.2/gtnhShared), fetched from GitHub's public blob API and verified against Git blob IDs (`ed56cb789d27b9d18f63600bcc66feb599101ec3`, `183ef10bdb7998732b308594f5f23248ae855922`, `ce4fe2747d41373585a70f04a605d0659c904870`). The raw GitHub URL returned HTTP 503 in the build environment. This reproducible local copy does not replace GTNHGradle, RFG, mappings or any compile/reobfuscation task. ExampleMod MIT notice is retained.
The version and source configuration follow the actual
BetterQuesting 3.8.96-GTNH module in GTNH 2.9.3. Minecraft target is 1.7.10,
Forge 10.13.4.1614, MCP stable 12. Java 8 bytecode remains selected for use
on both classic Java 8 and modern GTNH Java runtimes.

## Build

The complete source archive contains a verified, offline React + TypeScript + shadcn/ui Base UI viewer (single HTML file at `src/main/resources/review.html`). A normal Java mod rebuild uses that exact HTML and validates its schema-v2 marker and exact release version marker (2.2.0). To regenerate the viewer from its sources, install Node.js 22.12+ and use `python build.py --rebuild-viewer`, which runs `npm ci`, the viewer build, and the official Gradle release pipeline. The final JAR embeds the self-contained `Chronicle-Studio.html` build as `review.html`; it needs no web server, browser network access, or Node.js at game runtime. The viewer reads existing schema-v2 (2.0.0 and 2.1.0) logs, but does not support v1 logs. New recordings use `gtnh-chronicle/sessions`; the JAR automatically extracts the stable `gtnh-chronicle/Chronicle-Studio.html` file.

Install Java 25 (required for the official GTNHGradle 2.0.34 plugin), and
Java 8 JDK (compile toolchain), plus Java 17 JDK for RFG’s Fernflower decompile step on a cold build. JAVA_HOME should point to Java 25. Gradle
automatically resolves a missing Java toolchain through the official
Foojay resolver where network access permits. To use an already installed
JDK8 explicitly, pass `-Porg.gradle.java.installations.paths=/path/to/jdk8,/path/to/jdk17,/path/to/jdk25`.

From the unpacked source directory:

- PowerShell: `$env:VERSION="2.2.0"; .\gradlew.bat --no-configuration-cache reobfJar`
- Bash: `VERSION=2.2.0 ./gradlew --no-configuration-cache reobfJar`

The official GitVersionModule accepts VERSION explicitly for source archives
without Git metadata. The Gradle wrapper is pinned to Gradle 9.7.1 and the
official distribution SHA-256, so a separate Gradle installation is not required.

Alternatively run `python build.py` (or `py build.py` on Windows).
This simply runs the official `reobfJar` Gradle task and verifies/copies the
resulting artifact. There is **no compiler fallback** for release builds.
Use `--offline` only after all official Gradle dependencies are available.

Install only `build/libs/GTNH-Chronicle-2.2.0.jar`, not the development
`-dev.jar` or sources archive. The normal Gradle output is the release jar;
the convenience Python wrapper also copies it to `dist/`.

## Tests

A release verifier rejects stale viewer HTML (including either 2.0.0 or 2.1.0 builds), missing network-deny CSP, missing offline entry point, non-Java-8 classfiles, mismatched version metadata, CRC errors, and accidental class/dependency bundling. The canonical Gradle resource task also rejects a stale release or missing v2 viewer. Browser checks for the new offline viewer live under `viewer/`.


`python build.py --verify build/libs/GTNH-Chronicle-2.2.0.jar` validates the
release JAR. `python smoke.py` uses the actual Forge 1614 ASM discovery
parser and Forge ClientTickEvent classes with isolated SRG-shaped game
fixtures. Eclipse ECJ is downloaded only to compile these independently
separated test fixtures: it is not used for the release JAR.

The smoke test verifies mod discovery (66 Java 8 class files in the verified 2.2.0 artifact), annotated entry point, lifecycle,
dimension changes, inventory first observation, duplicate suppression,
private identity exclusion, and JSONL/manifest consistency. It is not a
substitute for a complete GTNH client/server canary. Follow the canary
instructions in README.zh-CN.md.

For the packaged behavioral fixtures use `python tests/run_extra.py` after a verified build; it includes crafting/AOE, storage, production, multiblock diagnostics, travel, exploration/workspace pseudonymization, milestone and journal-pressure fixtures. Focused `tests/test_reward_claims.py`, `tests/test_tool_capture.py`, `tests/test_quest_details.py`, `tests/test_travel_production.py` also accept the actual release JAR as their first positional argument. The `tests/check_*.py` integration runners require a JDK and verify summary/managed-viewer/row-budget/actual Studio parser behavior. Native official build logs and repeat SHA evidence are in `research/BUILD-TASKS.txt`, pinned provenance in `research/BUILD-TOOLCHAIN.txt`.

## Version sources

- [Official GTNHGradle 2.0.34](https://github.com/GTNewHorizons/GTNHGradle/tree/2.0.34), pinned source commit 04d5d0f931b569497b00e493a0c9a9f606bd2f60.
- [RetroFuturaGradle 2.0.6](https://github.com/GTNewHorizons/RetroFuturaGradle/tree/2.0.6), resolved by the above plugin.
- [ExampleMod official template](https://github.com/GTNewHorizons/ExampleMod1.7.10/tree/bd8e4160b677466de3cfff2c4011a3806fa74942).
- [BetterQuesting GTNH 3.8.96](https://github.com/GTNewHorizons/BetterQuesting/tree/3.8.96-GTNH) — release-specific convention configuration.
- [GTNH 2.9.3 manifest](https://github.com/GTNewHorizons/DreamAssemblerXXL/blob/5774aeded4bf6a8ac3ffe829306475e6bda8ab40/releases/manifests/2.9.3.json).
- [GTNH official Prism template](https://github.com/GTNewHorizons/DreamAssemblerXXL/blob/5774aeded4bf6a8ac3ffe829306475e6bda8ab40/src/daxxl/defs.py) pins Forge 10.13.4.1614, Minecraft 1.7.10.
