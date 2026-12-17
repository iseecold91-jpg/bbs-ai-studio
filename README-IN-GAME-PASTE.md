# BBS AI Studio 0.2.0: in-game paste

## Build on GitHub from Android (browser)

1. Create a new repository on github.com (use "Desktop site" in your browser menu if buttons are missing).
2. **Add file -> Upload files**, choose the project ZIP (do not extract it), then **Commit changes**.
3. **Add file -> Create new file**. Name it `.github/workflows/build.yml`, paste the full contents of
   `build.yml`, then **Commit changes**.
4. Open **Actions**. The "Build BBS AI Studio" run starts by itself. (Or press **Run workflow**.)
5. When it is green, open the run and download the **bbs-ai-studio** artifact at the bottom. It is a ZIP:
   extract it. Use `bbs-ai-studio-0.2.0.jar`, not the `-sources` jar.

If the run is red, open the failed step and copy the error lines to Claude or ChatGPT.

To update later, delete the old ZIP from the repository before uploading a new one (only one is allowed).

## Install in PojavLauncher

1. Use a Minecraft 1.20.4 profile with Fabric Loader 0.16.10 or newer.
2. Put these in that profile's `mods` folder (by default `.minecraft/mods`): Fabric API 0.97.2+1.20.4,
   BBS FS 2.7-1.20.4, and `bbs-ai-studio-0.2.0.jar`. Remove any older BBS AI Studio jar.
3. Java 17 runtime.

## Use

1. Send `docs/AI_PROMPT_COPY.txt` to ChatGPT or Claude, followed by your animation idea.
2. Copy only the JSON code block it returns.
3. In a world, run `/bbsai studio`.
4. **Paste Clipboard**, read the preview (**Page Up / Page Down**), then **Build BBS Film**.
5. Open the BBS dashboard -> Films. A film with the same name is never overwritten; it gets `_2`, `_3`...

The scene is placed where you are standing when you press Build, so stand on flat open ground.

If Paste Clipboard says the clipboard is empty, copy the text again while Pojav is open, or save the JSON as
`.minecraft/config/bbs_ai_studio/scenes/myscene.json` and run `/bbsai build myscene`.

## Supported

Actor movement, facing, poses (including custom bones) and camera shots. No particles, sound, lighting,
blocks or facial animation. See `docs/SCENE_SCRIPT.md`.
