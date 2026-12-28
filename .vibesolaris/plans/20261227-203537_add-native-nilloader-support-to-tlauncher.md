---
status: superseded
archived_at: 20261227-203537 (2026-12-27 20:35))
title: Add native NilLoader support to TLauncher
---

# VibeSolaris Plan
title: Add native NilLoader support to TLauncher
revision: 13
state: accepted

tasks:
1|0|-|completed|Implement repository release discovery and a cached NilLoader Java agent without running an installer
2|0|1|completed|Expose NilLoader for vanilla catalog versions in Versions and TL Mods and attach its agent only on NilLoader launches
3|0|2|running|Run offline regression and mixin transformation checks and document the integration
