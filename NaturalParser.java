package studio.bbsai;

import java.util.*;
import java.util.regex.*;

/**
 * Offline, rule-based fallback: turns plain English into a Scene Script (JSON text).
 * It understands a deliberately small vocabulary; for anything richer, let Claude/ChatGPT write the
 * script using docs/AI_PROMPT.md. Both routes end in the same compiler.
 */
public final class NaturalParser {
    private static final Pattern NUM = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(blocks?|meters?|metres?|m)\\b");
    private static final Pattern SEC = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(seconds?|secs?|s)\\b");
    private static final String RIVAL = "(another|alex|rival|second character|other character|the other|enemy|friend)";

    private NaturalParser() {}

    public static String toScript(String name, String text) {
        String t = text.toLowerCase(Locale.ROOT).replace("’", "'");
        boolean two = t.matches("(?s).*\\b(another|alex|rival|second|other|enemy|friend|each other|towards?)\\b.*");
        StringBuilder actors = new StringBuilder();
        actors.append("{\"id\":\"hero\",\"label\":\"Hero\",\"model\":\"player/steve\",\"pos\":[0,0,0],\"yaw\":-90}");
        if (two) actors.append(",{\"id\":\"rival\",\"label\":\"Rival\",\"model\":\"player/alex\",\"pos\":[12,0,0],\"yaw\":90}");

        List<String> steps = new ArrayList<>();
        boolean aura = false, orbit = false, close = false, follow = false;
        for (String raw : t.split("\\s*(?:,|;|\\.|\\bthen\\b|\\band then\\b|\\bafter that\\b|\\bnext\\b|\\band\\b)\\s*")) {
            String c = raw.trim();
            if (c.isEmpty()) continue;
            String who = (two && c.matches("^(the |then )?" + RIVAL + ".*")) ? "rival" : "hero";
            String other = who.equals("hero") ? "rival" : "hero";
            int dur = -1;
            Matcher sm = SEC.matcher(c);
            if (sm.find()) dur = (int) Math.round(Double.parseDouble(sm.group(1)) * 20);
            String d = dur > 0 ? ",\"duration\":" + dur : "";
            String a = "{\"actor\":\"" + who + "\",";
            if (c.matches(".*\\b(orbit|orbits|orbiting|circle around|circles around)\\b.*")) { orbit = true; continue; }
            if (c.matches(".*\\b(close[- ]?up|zoom(s)? in|push(es)? in)\\b.*")) { close = true; continue; }
            if (c.matches(".*\\bfollow(s|ing)? (him|her|them|the)\\b.*|.*\\bcamera follows\\b.*")) { follow = true; continue; }
            if (c.matches(".*\\b(aura|power(s|ing)? up|charg(e|es|ing)|energy|glow(s|ing)?|transform(s|ing)?)\\b.*")) {
                aura = true; steps.add(a + "\"do\":\"aura\"" + (dur > 0 ? d : ",\"duration\":80") + "}"); continue; }
            if (c.matches(".*\\bturn(s|ing)? (around|back)\\b.*")) { steps.add(a + "\"do\":\"turn_around\"}"); continue; }
            if (c.matches(".*\\bturn(s|ing)? right\\b.*")) { steps.add(a + "\"do\":\"turn\",\"by\":90}"); continue; }
            if (c.matches(".*\\bturn(s|ing)? left\\b.*")) { steps.add(a + "\"do\":\"turn\",\"by\":-90}"); continue; }
            if (c.matches(".*\\b(look(s|ing)? at|stare(s)? at|face(s)?)\\b.*")) { steps.add(a + "\"do\":\"look\",\"to\":\"" + other + "\"}"); continue; }
            if (c.matches(".*\\b(walk|walks|walking|run|runs|running|sprint|approach|approaches|head|heads|go|goes|move|moves|step|steps)\\b.*")) {
                String verb = c.matches(".*\\b(run|runs|running|sprint)\\b.*") ? "run_to" : "walk_to";
                Matcher nm = NUM.matcher(c);
                boolean toward = two && c.matches(".*\\b(toward|towards|to|approach(es)?|at)\\b.*" + RIVAL + ".*|.*approach.*");
                if (nm.find()) steps.add(a + "\"do\":\"" + verb + "\",\"forward\":" + nm.group(1) + "}");
                else if (toward) steps.add(a + "\"do\":\"" + verb + "\",\"to\":\"" + other + "\",\"stop_distance\":3}");
                else steps.add(a + "\"do\":\"" + verb + "\",\"forward\":6}");
                continue;
            }
            if (c.matches(".*\\b(stop|stops|stopp(?:ing|ed)|pause|pauses|paus(?:ing|ed)|wait|waits|waiting|stand|stands|freeze|freezes|hesitate|hesitates)\\b.*")) {
                steps.add(a + "\"do\":\"wait\"" + (dur > 0 ? d : ",\"duration\":20") + "}"); continue; }
            if (c.matches(".*\\b(jump|jumps|leap|leaps|hop|hops)\\b.*")) { steps.add(a + "\"do\":\"jump\"}"); continue; }
            if (c.matches(".*\\b(wave|waves|greet|greets|say hi|hello)\\b.*")) { steps.add(a + "\"do\":\"wave\"" + d + "}"); continue; }
            if (c.matches(".*\\b(punch|punches|attack|attacks|strike|strikes|hit|hits)\\b.*")) { steps.add(a + "\"do\":\"punch\"}"); continue; }
            if (c.matches(".*\\b(crouch|crouches|kneel|kneels|sneak|sneaks)\\b.*")) { steps.add(a + "\"do\":\"pose\",\"pose\":\"crouch\",\"hold\":30}"); continue; }
            if (c.matches(".*\\b(point|points)\\b.*")) { steps.add(a + "\"do\":\"pose\",\"pose\":\"point\",\"hold\":30}"); continue; }
            if (c.matches(".*\\b(cheer|cheers|celebrate|celebrates)\\b.*")) { steps.add(a + "\"do\":\"pose\",\"pose\":\"cheer\",\"hold\":40}"); continue; }
            if (c.matches(".*\\b(salute|salutes)\\b.*")) { steps.add(a + "\"do\":\"pose\",\"pose\":\"salute\",\"hold\":30}"); continue; }
        }
        if (steps.isEmpty()) steps.add("{\"actor\":\"hero\",\"do\":\"wait\",\"duration\":40}");

        StringBuilder cam = new StringBuilder();
        if (two) cam.append("{\"shot\":\"two_shot\",\"a\":\"hero\",\"b\":\"rival\",\"duration\":80}");
        else cam.append("{\"shot\":\"follow\",\"target\":\"hero\",\"distance\":5,\"duration\":80}");
        if (follow && two) { cam.setLength(0); cam.append("{\"shot\":\"follow\",\"target\":\"hero\",\"distance\":4,\"duration\":80}"); }
        if (close) cam.append(",{\"shot\":\"push_in\",\"target\":\"hero\",\"from\":6,\"to\":2.5,\"angle\":160,\"duration\":40,\"ease\":\"cubic_inout\"}");
        if (orbit || aura) cam.append(",{\"shot\":\"orbit\",\"target\":\"hero\",\"radius\":3.5,\"from\":160,\"to\":330,\"duration\":90}");

        return "{\"name\":\"" + name.replaceAll("[^A-Za-z0-9_\\-]", "_") + "\",\"actors\":[" + actors + "],\"steps\":[" + String.join(",", steps) + "],\"camera\":[" + cam + "]}";
    }
}
