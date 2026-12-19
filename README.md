# Draw & Dub (Fabric)

A Minecraft Java **Fabric** challenge mod: you can't use anything until you **draw its texture** and **dub its sound** yourself.

> Unofficial fan-made concept inspired by a streamer video challenge. Not affiliated with Mojang/Microsoft or any streamer.

## What it does

- **Locked by default**: block/item/mob textures and game sounds start locked in a world.
- **Draw it**: when you try to use/break/place an item or block (or attack a mob) while its texture is locked, the action is cancelled and a pixel-art editor opens.
- **Dub it**: when a locked sound would play, playback is cancelled and a dub screen opens so you can record your own take.
- **Per-world progress**: unlocks and your creations are stored inside the world folder.
- **Export**: export your creations as a zip you can turn into a resource pack.

## Current feature status (v0.1.0)

### Implemented
- Fabric mod scaffold for **Minecraft 26.3** (Fabric Loader 0.20.1, Fabric API 0.170.0+26.3, Loom 1.20-SNAPSHOT, official Mojang mappings).
- Per-world lock manager (`draw_and_dub/locks.json`) with locked-by-default behavior.
- Texture editor screen (16x16 by default; configurable 16/32/64): pencil, eraser, fill, line, color picker, HSV hue bar, palette, undo/redo, clear, save, reference panel toggle.
- Texture saves as PNG per world under `<world>/draw_and_dub/textures/` and unlocks the entry.
- Sound dub screen: record/stop via system microphone (`javax.sound.sampled`), waveform view, simple similarity score (RMS envelope cosine), accept/retry, skip-similarity config.
- Records to WAV under `<world>/draw_and_dub/sounds/` and plays custom recordings when unlocked.
- Sound gating mixin (`SoundEngine.play`) cancels locked sounds and opens the dub screen; plays custom recording for unlocked sounds.
- Interaction gating for blocks (use/break) and mobs (attack) via Fabric events.
- Config file: `config/draw_and_dub.json` (texture size, reference toggle, similarity threshold, skip check, mic device, per-category toggles).
- `/draw_and_dub status|reset|export` command (export zips the world `draw_and_dub` folder).
- English and Spanish (`es_es`) language files.
- Unit tests for pure logic (sanitize, similarity scoring, WAV round-trip).

### Known limitations / honest notes
- **Minecraft 26.3 is very new** and its APIs/mappings differ from 1.21.x Yarn-era mods. This mod targets 26.3 with official mappings; minor 26.x updates may require mixin/mapping adjustments.
- **Texture application**: v0.1 saves your drawn PNGs and unlocks state, but does not yet do a full runtime atlas/resource-pack injection for every block/item model in the 26.3 rendering pipeline. A resource reload hook is triggered after save; full per-face/per-model replacement is a planned next step.
- **Sound recording format**: recordings are stored as **WAV** (reliable, no native deps). OGG export/encoding is not bundled in v0.1.
- **Mob texture layout**: editor opens the full texture target; UV/layout overlay guidance is minimal in v0.1 (vanilla reference panel is provided as a toggle/placeholder guide).
- **Microphone on Linux**: depends on PipeWire/PulseAudio exposing a capture device to Java Sound. If no device is found, the screen shows an error instead of crashing.
- **Singleplayer-first**. Multiplayer sync of textures/sounds/progress is not implemented.
- **Keybind**: progress keybind is not registered in v0.1 due to 26.3 keybinding API mapping differences; use `/draw_and_dub status` and the editor flow. (Progress screen class exists for future wiring.)

## Install (player)

1. Install Minecraft Java **26.3**.
2. Install [Fabric Loader](https://fabricmc.net/use/) (>= 0.20.1).
3. Put `draw-and-dub-0.1.0.jar` and Fabric API (`fabric-api` 0.170.0+26.3) in your `mods` folder.
4. Launch with the Fabric profile.

## How to use

1. Start a world. Textures/sounds are treated as locked by default.
2. Try to place/break/use a block or item, or attack a mob: if locked, you'll see a message and the editor opens.
3. Draw the texture and press **Done**. Your PNG is saved to `<world>/draw_and_dub/textures/`.
4. When a locked sound plays, the dub screen opens. Press **Record / Stop**, make the sound, then **Done** to accept (or enable skip-similarity in config).
5. Use `/draw_and_dub export` to export your creations as `draw_and_dub_export.zip` in the world folder.

## Config (`config/draw_and_dub.json`)

```json
{
  "textureSize": 16,          // 16, 32, or 64
  "hideReference": false,      // hard mode: hide vanilla reference panel
  "similarityThreshold": 0.30, // 0..1 (lower = more permissive)
  "skipSimilarityCheck": false,
  "micDevice": "",            // substring of mic device name, empty = default
  "lockBlocks": true,
  "lockItems": true,
  "lockMobs": true,
  "lockMobSounds": true,
  "lockBlockSounds": true,
  "lockItemUiSounds": true
}
```

## Development

Requires Java 25 JDK for Minecraft 26.3 toolchain.

```bash
# build
JAVA_HOME=/usr/lib/jvm/java-25-openjdk ./gradlew build

# run client (needs a GUI/X/Wayland session)
JAVA_HOME=/usr/lib/jvm/java-25-openjdk ./gradlew runClient
```

Built jar: `build/libs/draw-and-dub-0.1.0.jar`.

## Project structure

- `src/main/java/...` common/init: config, lock manager, commands, utilities.
- `src/client/java/...` client: screens, editor, audio, mixins.
- `src/main/resources` mod metadata + lang.
- `src/client/resources` client mixins.

## Credits / inspiration

- Concept inspired by a streamer challenge video idea ("draw the texture / dub the sound before you can use it"). This is an independent fan implementation.
- Built on the [Fabric](https://fabricmc.net/) modding toolchain.

## License

MIT (see `LICENSE`).
