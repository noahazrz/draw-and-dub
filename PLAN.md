# Draw & Dub - Plan

## Target
- Minecraft Java **26.3** (Fabric). Confirmed supported by Fabric (loader 0.20.1, Fabric API 0.170.0+26.3, Loom 1.20-SNAPSHOT, official Mojang mappings).
- Java 25 toolchain.

## Concept
A challenge mod: every texture and sound is locked until the player draws/records a replacement. On first use/encounter the action is cancelled and an editor opens; after saving the custom asset replaces vanilla for that world.

## Architecture

### Packages
- `com.noahazrz.drawanddub` (common/init)
  - `DrawAndDubMod` - mod init, registries
  - `lock/` - `LockKind`, `LockKey`, `LockManager` (per-world locked/unlocked state, JSON persistence)
  - `config/` - `DrawAndDubConfig` (JSON)
  - `util/` - pure helpers (sanitization, similarity scoring) + unit-tested
- `com.noahazrz.drawanddub.client`
  - `DrawAndDubClient` - client init, keybind (K), hooks
  - `screen/` - `TextureEditorScreen`, `SoundDubScreen`, `ProgressScreen`
  - `editor/` - `PixelCanvas`, `EditorTool`, undo/redo
  - `audio/` - `MicRecorder` (javax.sound.sampled), `WavUtil`, `SimilarityScorer`
  - `texture/` - `RuntimeResourcePack` (writes PNGs/pack.mcmeta to world folder and registers reload)
  - `sound/` - `CustomSoundManager` (maps sound event ids to custom WAV files)
  - `mixin/` - gate mixins (use/attack, sound play)

### Texture strategy (pragmatic)
- Runtime resource pack on disk at `<world>/draw_and_dub/resourcepack/` (pack.mcmeta + assets overrides).
- On save: write PNG to world store + runtime pack, then trigger resource reload on client thread.
- Locked items/blocks/mobs: gated by interaction mixins (cancel action -> open editor). Placeholder texture provided in runtime pack for locked entries when possible.
- Mob textures: full texture sheet edited with vanilla reference overlay in editor.

### Sound strategy
- Intercept client sound play: if locked cancel and open dub screen; if unlocked play custom WAV via custom SoundInstance/stream.
- Recording via `TargetDataLine` on worker thread; WAV saved. Similarity = normalized RMS-envelope correlation (simple, permissive).
- Mapping keyed by sound event id (vanilla uses distinct event ids per mob, so cow/pig don't collide).

### Persistence
- `<world>/draw_and_dub/locks.json`
- `<world>/draw_and_dub/textures/` and `.../sounds/`
- `config/draw_and_dub.json`

### UI/UX
- Texture editor: 16/32/64 canvas, pencil/eraser/fill/line/picker, HSV + palette, undo/redo, clear, save, vanilla reference panel toggle.
- Sound dub: record/stop, replay original (button), waveform display, similarity %, accept/retry/skip.
- Progress screen (K): searchable list, locked/unlocked, completion %.
- Game paused while recording in singleplayer.

### Command
`/draw_and_dub unlock_all|reset_all|export` (exports runtime pack as ZIP resource pack).

## Milestones
1. Scaffold (this).
2. Core: config, lock manager, persistence, util + tests.
3. Texture editor + runtime pack.
4. Sound recorder + custom playback + similarity.
5. Gating hooks/mixins + progress + command.
6. Polish, docs, CI, release.

## Known limitations (to be honest in README)
- 26.3 is brand new; mixin targets use official Mojang names and may need adjustment across minor 26.x updates.
- Block/item texture replacement uses resource-reload (brief reload on unlock) for reliability across the new rendering pipeline.
- Sound replacement is best-effort client-side; custom recordings stored as WAV (exported as resource-pack compatible files). OGG encoding omitted (no small pure-Java dep bundled) - WAV works for custom playback.
- Multiplayer sync is not implemented (singleplayer-first); hooks are structured so it can be added.
- Microphone requires a working PipeWire/PulseAudio/JACK ALSA device exposed to Java Sound.
