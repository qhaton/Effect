# NOTICE — third-party assets and attribution

Effect is MIT-licensed (see LICENSE). Several features are modelled on other
open-source mods. Each entry below names the project, its license, and the
Effect class that credits it. Where Effect's Javadoc says the code is an
"own implementation" the behaviour was reproduced, not the source copied.

## Sort button sprites (`assets/effect/textures/gui/sprites/widget/sort*.png`)

Copied from the **ClientSort** mod (https://github.com/TerminalMC/ClientSort),
built on the work of Evan Steinkerchner (Roundaround) and TerminalMC, under the
Apache License, Version 2.0. Copyright (c) 2021 Evan Steinkerchner (Roundaround),
Copyright (c) 2026 TerminalMC. See https://www.apache.org/licenses/LICENSE-2.0

## Behaviour credited in code

| Project | License | Effect classes |
|---------|---------|----------------|
| FastQuit (contariaa/FastQuit) | MIT | `BackgroundSaves`, `MinecraftDisconnectMixin`, `WorldOpenFlowsMixin` |
| Ksyxis (VidTu/Ksyxis) | MIT | `MinecraftJoinMixin`, `PrepareSpawnTask*Mixin` |
| Continuity (model-wrapping approach) | LGPL-3.0 (verify) | `ConnectedGlassModels`, `OreGlowModels` |
| LambDynamicLights (idea and falloff) | license to verify | `DynamicLights` |
| ItemPhysic (idea of flat grounded items) | license to verify | `ItemEntityRendererMixin`, `GroundedItemState` |
| SleepWarp (time acceleration while sleeping) | MPL-2.0 | `SleepWarpMixin` |

Notes for the maintainer:

- SleepWarp is MPL-2.0. Its comment has been reworded, but if any code was
  taken from it, the MPL-2.0 file-level obligations apply to that file. Check
  the source before publishing a binary.
- Continuity is LGPL-3.0. Effect uses the same Fabric model-loading hook but
  its code was written for Effect. Confirm that no Continuity code is copied.
- The previous Panda Falling Trees implementation (GPL-3.0) was removed; its
  replacement in `FallingTreesMixin` is a fresh implementation. It remains in
  git history on earlier commits.

## All other assets

Effect's own textures, masks, clouds and generated PNGs are original or
generated in place (see `tools/`). No other third-party assets are bundled.
