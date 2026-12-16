# BBS AI Studio (v0.1)

Describe an animation → get a **real BBS film** (replays with model forms, position/rotation keyframes, pose
keyframes and a camera keyframe clip) saved in BBS's own film folder. Open it in BBS and keep editing:
retime keyframes, change camera, swap models, add more replays. It is not a video.

## How it works (what I found in BBS 2.7)
* BBS films are binary `.dat` files (gzip + the "BBS1" container) written through `Film.toData()`.
  Instead of hand-writing that format, this addon **builds the film with BBS's own classes**
  (`Film`, `Replay`, `ModelForm`, `KeyframeChannel`, `KeyframeClip`) and saves it with BBS's own `FilmManager`,
  so BBS can always load it.
* The "AI" is free: Claude/ChatGPT in a normal chat write a small **Scene Script** (JSON, `docs/AI_PROMPT.md`),
  or you use the built-in offline text parser (`/bbsai say ...`). No API keys, no server, nothing paid.
* Pipeline: text → Scene Script → `SceneCompiler` (pure Java, tested) → `Plan` → `BbsFilmBuilder` → BBS film.

## Build (no PC needed)
1. Create a GitHub repo, upload this whole folder (the BBS jar is already in `libs/`).
2. Actions tab → **build** → run. Download artifact `bbs-ai-studio-jar` on your phone (or in Codespaces run
   `gradle build`; jar in `build/libs/`).
3. Put `bbs-ai-studio-0.1.0.jar` in your Pojav profile's `mods` folder next to BBS 2.7 and Fabric API.

## Use
In a world, stand where the scene should happen (the scene origin is your feet), then:
```
/bbsai say a character walks towards another character, stops, turns around and does an aura
/bbsai example             # writes config/bbs_ai_studio/scenes/walk_and_aura.json
/bbsai build walk_and_aura
/bbsai paste my_scene      # Scene Script JSON from clipboard
```
Open the BBS dashboard → Films → your film. Scripts stay in `config/bbs_ai_studio/scenes/`, so every project is
reusable and diff-able. Reference: `docs/SCENE_SCRIPT.md`.

## Honest status
Verified here: the planner runs on BBS's real JSON parser; the BBS adapter type-checks against the real BBS 2.7
jar (every class/method used exists). **Not verified here:** running inside Minecraft (no game in my sandbox) and
the Fabric command layer. Things most likely to need a one-line tweak after first run:
* **Walking limbs**: BBS player models are procedural, so I assumed legs swing from movement. If feet slide, set
  `"walk_cycle": true` on the actor.
* **Rotation units**: poses are written in radians (matches BBS's own `poses.json`); yaw/pitch in degrees.
* **Arm direction** in `aura`/`wave` might be mirrored; fix by editing the pose keys in BBS.
* The aura is body motion only (arms up, shaking, levitation). Glow/particles aren't generated yet — add a
  particle/billboard form as a replay in BBS.
* Not yet: chat/subtitles, items in hands, custom skins beyond `texture`, block placing.
