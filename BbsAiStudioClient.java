package studio.bbsai;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.graphics.window.Window;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

/**
 * BBS AI Studio: /bbsai say|build|paste|list|example|help
 * Scene scripts live in  <game>/config/bbs_ai_studio/scenes/*.json
 */
public class BbsAiStudioClient implements ClientModInitializer {
    private static File scenesDir() {
        File d = new File(FabricLoader.getInstance().getConfigDir().toFile(), "bbs_ai_studio/scenes");
        d.mkdirs();
        return d;
    }

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
            ClientCommandManager.literal("bbsai")
                .executes(c -> help(c))
                .then(ClientCommandManager.literal("help").executes(c -> help(c)))
                .then(ClientCommandManager.literal("example").executes(c -> example(c)))
                .then(ClientCommandManager.literal("list").executes(c -> list(c)))
                .then(ClientCommandManager.literal("paste")
                    .executes(c -> paste(c, null))
                    .then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(c -> paste(c, StringArgumentType.getString(c, "name")))))
                .then(ClientCommandManager.literal("build")
                    .then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(c -> build(c, StringArgumentType.getString(c, "name")))))
                .then(ClientCommandManager.literal("say")
                    .then(ClientCommandManager.argument("text", StringArgumentType.greedyString()).executes(c -> say(c, StringArgumentType.getString(c, "text")))))
        ));
    }

    private static void msg(CommandContext<FabricClientCommandSource> c, String s) { c.getSource().sendFeedback(Text.literal(s)); }

    private int help(CommandContext<FabricClientCommandSource> c) {
        msg(c, "BBS AI Studio  -  builds an editable BBS film at your feet.");
        msg(c, "/bbsai say <description>   quick offline parser (walk, run, turn, aura, wave, jump, punch, orbit...)");
        msg(c, "/bbsai build <name>        build config/bbs_ai_studio/scenes/<name>.json (made by Claude/ChatGPT)");
        msg(c, "/bbsai paste [name]        build from a Scene Script JSON on the clipboard");
        msg(c, "/bbsai example | list      write example scenes | list scenes");
        return 1;
    }

    private int example(CommandContext<FabricClientCommandSource> c) {
        try (InputStream in = getClass().getResourceAsStream("/examples/walk_and_aura.json")) {
            File f = new File(scenesDir(), "walk_and_aura.json");
            Files.write(f.toPath(), in.readAllBytes());
            msg(c, "Wrote " + f.getPath() + "  ->  now run: /bbsai build walk_and_aura");
            return 1;
        } catch (Exception e) { msg(c, "Could not write example: " + e); return 0; }
    }

    private int list(CommandContext<FabricClientCommandSource> c) {
        String[] names = scenesDir().list((d, n) -> n.endsWith(".json"));
        msg(c, scenesDir().getPath());
        msg(c, names == null || names.length == 0 ? "(no scenes yet - try /bbsai example)" : String.join(", ", Arrays.stream(names).map(n -> n.replace(".json", "")).toList()));
        return 1;
    }

    private int build(CommandContext<FabricClientCommandSource> c, String name) {
        File f = new File(scenesDir(), name + ".json");
        if (!f.exists()) { msg(c, "Not found: " + f.getPath()); return 0; }
        try { return make(c, Files.readString(f.toPath(), StandardCharsets.UTF_8), name); }
        catch (Exception e) { msg(c, "Could not read scene: " + e); return 0; }
    }

    private int paste(CommandContext<FabricClientCommandSource> c, String name) {
        String clip = Window.getClipboard();
        if (clip == null || clip.isBlank()) { msg(c, "Clipboard is empty (on Android, paste the JSON into a file instead and use /bbsai build)."); return 0; }
        return make(c, clip, name);
    }

    private int say(CommandContext<FabricClientCommandSource> c, String text) {
        String name = "ai_" + Long.toString(System.currentTimeMillis() / 1000, 36);
        String script = NaturalParser.toScript(name, text);
        try { Files.writeString(new File(scenesDir(), name + ".json").toPath(), script); } catch (Exception ignored) {}
        return make(c, script, name);
    }

    private int make(CommandContext<FabricClientCommandSource> c, String json, String nameOverride) {
        try {
            MapType script = DataToString.mapFromString(json);
            Plan plan = SceneCompiler.compile(script);
            if (nameOverride != null && !script.has("name")) plan.name = nameOverride;
            var p = MinecraftClient.getInstance().player;
            double ox = p == null ? 0 : Math.floor(p.getX()) + 0.5, oy = p == null ? 0 : Math.floor(p.getY()), oz = p == null ? 0 : Math.floor(p.getZ()) + 0.5;
            Film film = BbsFilmBuilder.build(plan, ox, oy, oz);
            boolean ok = BbsFilmBuilder.save(plan.name, film);
            for (String w : plan.warnings) msg(c, "warning: " + w);
            if (!ok) { msg(c, "BBS refused to save film '" + plan.name + "'."); return 0; }
            msg(c, "Saved BBS film '" + plan.name + "' (" + plan.actors.size() + " actors, " + plan.duration + " ticks = " + (plan.duration / 20.0) + "s).");
            msg(c, "Open the BBS dashboard -> Films -> '" + plan.name + "'. Scene origin = where you stood just now.");
            return 1;
        } catch (Throwable e) {
            msg(c, "Failed: " + e);
            e.printStackTrace();
            return 0;
        }
    }
}
