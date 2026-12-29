# GTNH Chronicle

Local-first documentary event recorder and offline Chronicle Studio for GT New Horizons 2.9.3. Companion to ReplayMod; records observed gameplay milestones without recording the screen or modifying the world.

- Current source baseline: **2.2.0**
- [中文使用说明](README.zh-CN.md) · [Build instructions](BUILDING.md) · [Event schema](SCHEMA.zh-CN.md) · [Verification](VERIFICATION.zh-CN.md)
- Companion rendering workflow: [GTNH Chronicle Director](https://github.com/Asriel1134/gtnh-chronicle-director).

The recorder and viewer keep recordings and logs local. Never commit actual session data, replays, world-scope keys, or gameplay saves. Third-party notices are retained under `licenses/`.

## Releases

[Download official releases](https://github.com/Asriel1134/gtnh-chronicle/releases). Main branch commits and pull requests build, test and validate the distribution without publishing a Release. Push a matching stable version tag (`vMAJOR.MINOR.PATCH`) to publish the verified assets and automatic release notes; the workflow rejects malformed or mismatched tags. See [release procedure](CONTRIBUTING.md#releasing).
