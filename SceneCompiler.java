package studio.bbsai;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.*;

/** Compiles a Scene Script (JSON) into an engine-independent {@link Plan}. See docs/SCENE_SCRIPT.md. */
public final class SceneCompiler {
    private static final double WALK = 4.3, RUN = 5.6; // blocks per second

    private final Plan plan = new Plan();
    private final Map<String, State> st = new HashMap<>();

    private static final class State {
        Plan.ActorPlan a;
        int cursor;
        double x, y, z, yaw, pitch;
        Map<String, double[]> pose = new LinkedHashMap<>();
        boolean walkCycle;
    }

    public static Plan compile(MapType s) {
        return new SceneCompiler().run(s);
    }

    private Plan run(MapType s) {
        plan.name = s.getString("name", "ai_scene").replaceAll("[^A-Za-z0-9_\\-]", "_");
        ListType actors = s.getList("actors", new ListType());
        for (int i = 0; i < actors.size(); i++) addActor(actors.getMap(i), i);
        if (plan.actors.isEmpty()) { plan.warnings.add("No actors defined; added a default one."); addActor(new MapType(), 0); }

        ListType steps = s.getList("steps", new ListType());
        for (int i = 0; i < steps.size(); i++) {
            try { step(steps.getMap(i)); }
            catch (RuntimeException e) { plan.warnings.add("steps[" + i + "] skipped: " + e.getMessage()); }
        }
        int end = 0;
        for (State x : st.values()) end = Math.max(end, x.cursor);
        for (State x : st.values()) closeActor(x, end);

        ListType cam = s.getList("camera", new ListType());
        int camEnd = 0;
        for (int i = 0; i < cam.size(); i++) {
            try { camEnd = shot(cam.getMap(i), camEnd, end); }
            catch (RuntimeException e) { plan.warnings.add("camera[" + i + "] skipped: " + e.getMessage()); }
        }
        if (plan.camera.isEmpty()) defaultCamera(Math.max(end, 20));
        plan.duration = Math.max(Math.max(end, camEnd), 20);
        return plan;
    }

    // ---------- actors ----------
    private void addActor(MapType m, int index) {
        State x = new State();
        Plan.ActorPlan a = new Plan.ActorPlan();
        a.id = m.getString("id", "actor" + (index + 1));
        a.label = m.getString("label", a.id);
        a.model = m.getString("model", index % 2 == 0 ? "player/steve" : "player/alex");
        a.texture = m.has("texture") ? m.getString("texture") : null;
        x.a = a;
        x.walkCycle = m.getBool("walk_cycle", false);
        double[] p = vec(m.getList("pos", null), new double[] {index * 6.0, 0, 0});
        x.x = p[0]; x.y = p.length > 2 ? p[1] : 0; x.z = p[p.length - 1];
        if (p.length == 2) { x.x = p[0]; x.y = 0; x.z = p[1]; }
        x.yaw = m.has("yaw") ? m.getDouble("yaw") : 0;
        a.xyz.put(0, new double[] {x.x, x.y, x.z});
        a.yaw.put(0, x.yaw);
        a.pitch.put(0, 0.0);
        a.pose.put(0, new LinkedHashMap<>());
        plan.actors.add(a);
        st.put(a.id.toLowerCase(Locale.ROOT), x);
    }

    private State actor(MapType step) {
        String id = step.getString("actor", plan.actors.get(0).id).toLowerCase(Locale.ROOT);
        State x = st.get(id);
        if (x == null) throw new IllegalArgumentException("unknown actor '" + id + "'");
        return x;
    }

    private void closeActor(State x, int end) {
        if (x.cursor < end) hold(x, end);
    }

    // ---------- steps ----------
    private void step(MapType m) {
        State x = actor(m);
        if (m.has("t")) { int t = m.getInt("t"); if (t > x.cursor) hold(x, t); else x.cursor = t; }
        String act = m.getString("do", "wait").toLowerCase(Locale.ROOT);
        int dur = m.has("duration") ? Math.max(1, m.getInt("duration")) : -1;
        switch (act) {
            case "wait", "stop", "idle" -> hold(x, x.cursor + (dur < 0 ? 20 : dur));
            case "walk_to", "walk" -> travel(x, m, WALK, dur);
            case "run_to", "run" -> travel(x, m, RUN, dur);
            case "teleport" -> {
                double[] to = target(m, x, 0);
                key(x, x.cursor, x.x, x.y, x.z);
                x.x = to[0]; x.y = to[1]; x.z = to[2];
                key(x, x.cursor + 1, x.x, x.y, x.z); x.cursor += 1;
            }
            case "turn", "face", "turn_to", "turn_around", "look_at_actor" -> turn(x, m, dur < 0 ? 12 : dur);
            case "pose" -> {
                Map<String, double[]> target = m.has("bones") ? customBones(m.getMap("bones")) : PoseLibrary.get(m.getString("pose", "neutral"));
                if (target == null) throw new IllegalArgumentException("unknown pose '" + m.getString("pose") + "' (try: " + PoseLibrary.NAMES + ")");
                int tr = dur < 0 ? 10 : dur;
                setPose(x, x.cursor, x.cursor + tr, target);
                x.cursor += tr;
                if (m.has("hold")) hold(x, x.cursor + m.getInt("hold"));
            }
            case "jump" -> jump(x, m.getDouble("height", 1.0), dur < 0 ? 12 : dur);
            case "wave" -> wave(x, dur < 0 ? 50 : dur);
            case "punch" -> punch(x);
            case "aura", "power_up", "charge" -> aura(x, dur < 0 ? 80 : dur, m.getDouble("power", 1.0));
            case "look" -> {
                double[] to = target(m, x, 1.6);
                double dx = to[0] - x.x, dz = to[2] - x.z;
                double rel = wrap(Math.toDegrees(Math.atan2(-dx, dz)) - x.yaw);
                double hp = -Math.toDegrees(Math.atan2(to[1] - (x.y + 1.6), Math.hypot(dx, dz)));
                setPose(x, x.cursor, x.cursor + (dur < 0 ? 8 : dur),
                    Map.of("head", PoseLibrary.b(Math.toRadians(clamp(hp, -60, 60)), Math.toRadians(clamp(-rel, -70, 70)), 0)));
                x.cursor += dur < 0 ? 8 : dur;
            }
            default -> throw new IllegalArgumentException("unknown action '" + act + "'");
        }
    }

    private void travel(State x, MapType m, double speed, int dur) {
        double[] to;
        if (m.has("forward")) { // N blocks along the direction the actor currently faces
            double d = m.getDouble("forward"), r = Math.toRadians(x.yaw);
            to = new double[] {x.x - Math.sin(r) * d, x.y, x.z + Math.cos(r) * d};
        } else to = target(m, x, 0);
        if (m.has("to") && m.get("to").isString()) { // stop short of another actor
            double stop = m.getDouble("stop_distance", 1.6);
            double dx = to[0] - x.x, dz = to[2] - x.z, d = Math.hypot(dx, dz);
            if (d > stop) { to[0] -= dx / d * stop; to[2] -= dz / d * stop; } else { to[0] = x.x; to[2] = x.z; }
        }
        double dx = to[0] - x.x, dz = to[2] - x.z, dist = Math.hypot(dx, dz);
        if (dist < 0.01) { hold(x, x.cursor + Math.max(1, dur)); return; }
        int ticks = dur > 0 ? dur : (int) Math.max(4, Math.round(dist / speed * 20));
        double face = Math.toDegrees(Math.atan2(-dx, dz));
        turnTo(x, x.cursor, face, 6);
        key(x, x.cursor, x.x, x.y, x.z);
        x.x = to[0]; x.y = to[1]; x.z = to[2];
        key(x, x.cursor + ticks, x.x, x.y, x.z);
        if (x.walkCycle) walkCycle(x, x.cursor, ticks, speed > WALK);
        x.cursor += ticks;
        x.a.yaw.put(x.cursor, x.yaw);
    }

    private void turn(State x, MapType m, int dur) {
        double yaw;
        if (m.has("yaw")) yaw = m.getDouble("yaw");
        else if (m.has("by")) yaw = x.yaw + m.getDouble("by");
        else if (m.has("to")) { double[] to = target(m, x, 0); yaw = Math.toDegrees(Math.atan2(-(to[0] - x.x), to[2] - x.z)); }
        else yaw = x.yaw + 180; // "turn around"
        turnTo(x, x.cursor, yaw, dur);
        x.cursor += dur;
    }

    private void turnTo(State x, int t, double yaw, int dur) {
        double target = x.yaw + wrap(yaw - x.yaw);
        if (Math.abs(target - x.yaw) < 0.5) return;
        x.a.yaw.put(t, x.yaw);
        x.a.yaw.put(t + dur, target);
        x.yaw = target;
    }

    private void hold(State x, int to) {
        if (to <= x.cursor) return;
        key(x, x.cursor, x.x, x.y, x.z);
        key(x, to, x.x, x.y, x.z);
        x.a.yaw.put(to, x.yaw);
        x.a.pose.put(to, copyPose(x.pose));
        x.cursor = to;
    }

    private void key(State x, int t, double px, double py, double pz) { x.a.xyz.put(t, new double[] {px, py, pz}); }

    // ---------- pose helpers ----------
    private Map<String, double[]> copyPose(Map<String, double[]> p) {
        Map<String, double[]> r = new LinkedHashMap<>();
        p.forEach((k, v) -> r.put(k, v.clone()));
        return r;
    }

    private Map<String, double[]> customBones(MapType b) {
        Map<String, double[]> r = new LinkedHashMap<>();
        for (String bone : b.keys()) {
            ListType l = b.getList(bone);
            double[] v = new double[6];
            for (int i = 0; i < Math.min(6, l.size()); i++) v[i] = l.getDouble(i);
            if (i3(l)) for (int i = 0; i < 3; i++) v[i] = Math.toRadians(v[i]); // custom bones are given in DEGREES
            r.put(bone, v);
        }
        return r;
    }
    private boolean i3(ListType l) { return true; }

    /** Transition from the actor's current pose to target (bones not in target return to neutral). */
    private void setPose(State x, int t0, int t1, Map<String, double[]> target) {
        x.a.pose.put(t0, copyPose(x.pose));
        Map<String, double[]> next = copyPose(target);
        x.a.pose.put(t1, next);
        x.a.bones.addAll(next.keySet());
        x.a.bones.addAll(x.pose.keySet());
        x.pose = copyPose(next);
    }

    private void poseKey(State x, int t, Map<String, double[]> p) {
        x.a.pose.put(t, copyPose(p));
        x.a.bones.addAll(p.keySet());
        x.pose = copyPose(p);
    }

    private void walkCycle(State x, int t0, int ticks, boolean run) {
        double amp = run ? 0.9 : 0.6;
        int step = run ? 5 : 7;
        int i = 0;
        for (int t = t0; t < t0 + ticks; t += step, i++) {
            double s = (i % 2 == 0 ? 1 : -1) * amp;
            Map<String, double[]> p = new LinkedHashMap<>();
            p.put("left_leg", PoseLibrary.b(s, 0, 0)); p.put("right_leg", PoseLibrary.b(-s, 0, 0));
            p.put("left_arm", PoseLibrary.b(-s * 0.8, 0, 0)); p.put("right_arm", PoseLibrary.b(s * 0.8, 0, 0));
            poseKey(x, t, p);
        }
        poseKey(x, t0 + ticks, new LinkedHashMap<>());
    }

    private void jump(State x, double h, int dur) {
        int t = x.cursor;
        key(x, t, x.x, x.y, x.z);
        key(x, t + dur / 2, x.x, x.y + h, x.z);
        key(x, t + dur, x.x, x.y, x.z);
        x.a.yaw.put(t + dur, x.yaw);
        x.cursor += dur;
    }

    private void wave(State x, int dur) {
        int t = x.cursor;
        Map<String, double[]> a = new LinkedHashMap<>(), b = new LinkedHashMap<>();
        a.put("right_arm", PoseLibrary.b(2.8, 0, 0.45)); b.put("right_arm", PoseLibrary.b(2.8, 0, -0.45));
        setPose(x, t, t + 8, a);
        int cur = t + 8;
        boolean flip = false;
        while (cur + 8 < t + dur - 8) { poseKey(x, cur + 8, flip ? a : b); flip = !flip; cur += 8; }
        poseKey(x, t + dur, new LinkedHashMap<>());
        x.cursor = t + dur;
    }

    private void punch(State x) {
        int t = x.cursor;
        setPose(x, t, t + 8, PoseLibrary.get("punch_windup"));
        poseKey(x, t + 11, PoseLibrary.get("punch"));
        poseKey(x, t + 22, new LinkedHashMap<>());
        hold(x, t + 22);
    }

    /** Charge pose + shaking + levitation. Everything it makes is plain keyframes you can retime in BBS. */
    private void aura(State x, int dur, double power) {
        int t0 = x.cursor;
        int rise = Math.min(25, dur / 3), fall = Math.min(15, dur / 5);
        double lift = 0.6 * power;
        setPose(x, t0, t0 + rise, PoseLibrary.get("aura_charge"));
        key(x, t0, x.x, x.y, x.z);
        key(x, t0 + rise, x.x, x.y + lift, x.z);
        Map<String, double[]> charge = PoseLibrary.get("aura_charge");
        int t = t0 + rise, i = 0;
        while (t + 4 < t0 + dur - fall) {
            t += 4; i++;
            double s = (i % 2 == 0 ? 1 : -1) * 0.06 * power;
            Map<String, double[]> p = copyPose(charge);
            p.put("body", PoseLibrary.b(0, s, s));
            p.put("left_arm", PoseLibrary.b(2.7 + s * 3, 0.25, s));
            p.put("right_arm", PoseLibrary.b(2.7 - s * 3, -0.25, -s));
            poseKey(x, t, p);
            key(x, t, x.x, x.y + lift + (i % 2 == 0 ? 0.06 : -0.02), x.z);
        }
        poseKey(x, t0 + dur, new LinkedHashMap<>());
        key(x, t0 + dur, x.x, x.y, x.z);
        x.a.yaw.put(t0 + dur, x.yaw);
        x.cursor = t0 + dur;
    }

    // ---------- camera ----------
    private int shot(MapType m, int cursor, int sceneEnd) {
        int t0 = m.has("t") ? m.getInt("t") : cursor;
        int dur = m.has("duration") ? Math.max(2, m.getInt("duration")) : Math.max(30, sceneEnd - t0 > 0 && !m.has("duration") && cursor == 0 && m.getString("shot", "").equals("static") ? sceneEnd : 60);
        double fov = m.getDouble("fov", 70), fov2 = m.getDouble("fov_to", fov);
        String interp = m.getString("ease", "linear");
        String kind = m.getString("shot", "static").toLowerCase(Locale.ROOT);
        Plan.CamKey prevLast = plan.camera.isEmpty() ? null : plan.camera.get(plan.camera.size() - 1);
        int shotStart = plan.camera.size();
        int result = shotInner(m, cursor, sceneEnd, t0, dur, fov, fov2, interp, kind);
        // hard cut by default: previous shot's last key holds (constant) until the new shot's first key
        if (prevLast != null && !m.getBool("blend", false) && plan.camera.size() > shotStart) prevLast.interp = "constant";
        return result;
    }

    private int shotInner(MapType m, int cursor, int sceneEnd, int t0, int dur, double fov, double fov2, String interp, String kind) {
        double height = m.getDouble("height", 1.7);
        int step = 4;
        switch (kind) {
            case "static" -> {
                double[] pos = vec(m.getList("pos", null), new double[] {0, 2, 6});
                if (pos.length == 2) pos = new double[] {pos[0], 2, pos[1]};
                for (int t = 0; t <= dur; t += step) cam(t0 + t, pos, lookAt(m, t0 + t, pos), fovAt(fov, fov2, t, dur), interp);
                cam(t0 + dur, pos, lookAt(m, t0 + dur, pos), fov2, interp);
            }
            case "orbit" -> {
                Plan.ActorPlan a = need(m.getString("target"));
                double r = m.getDouble("radius", 4), from = m.getDouble("from", 20), to = m.getDouble("to", 110);
                for (int t = 0; t <= dur; t += step) orbitKey(a, t0, t, dur, r, from, to, height, fov, fov2, interp);
                orbitKey(a, t0, dur, dur, r, from, to, height, fov, fov2, interp);
            }
            case "push_in", "dolly", "pull_back" -> {
                Plan.ActorPlan a = need(m.getString("target"));
                double d0 = m.getDouble("from", kind.equals("pull_back") ? 2.5 : 7), d1 = m.getDouble("to", kind.equals("pull_back") ? 7 : 2.5);
                double ang = Math.toRadians(m.getDouble("angle", 0));
                for (int t = 0; t <= dur; t += step) pushKey(a, t0, t, dur, d0, d1, ang, height, fov, fov2, interp);
                pushKey(a, t0, dur, dur, d0, d1, ang, height, fov, fov2, interp);
            }
            case "follow" -> {
                Plan.ActorPlan a = need(m.getString("target"));
                double d = m.getDouble("distance", 4);
                for (int t = 0; t <= dur; t += step) followKey(a, t0 + t, d, height, fov, interp);
                followKey(a, t0 + dur, d, height, fov, interp);
            }
            case "two_shot" -> {
                Plan.ActorPlan a = need(m.getString("a")), b = need(m.getString("b"));
                for (int t = 0; t <= dur; t += step) twoKey(a, b, t0 + t, m.getDouble("side", 1), height, fov, interp);
                twoKey(a, b, t0 + dur, m.getDouble("side", 1), height, fov, interp);
            }
            case "keys" -> {
                ListType ks = m.getList("keys", new ListType());
                for (int i = 0; i < ks.size(); i++) {
                    MapType k = ks.getMap(i);
                    double[] pos = vec(k.getList("pos", null), new double[] {0, 2, 6});
                    Plan.CamKey ck = new Plan.CamKey();
                    ck.t = t0 + k.getInt("t");
                    ck.x = pos[0]; ck.y = pos.length > 2 ? pos[1] : 2; ck.z = pos[pos.length - 1];
                    if (k.has("look_at")) { double[] la = lookAtVal(k, ck.t, pos); ck.yaw = la[0]; ck.pitch = la[1]; }
                    else { ck.yaw = k.getDouble("yaw", 0); ck.pitch = k.getDouble("pitch", 0); }
                    ck.roll = k.getDouble("roll", 0); ck.fov = k.getDouble("fov", fov);
                    ck.interp = k.getString("ease", interp);
                    add(ck);
                }
                return Math.max(cursor, t0 + dur);
            }
            default -> throw new IllegalArgumentException("unknown shot '" + kind + "'");
        }
        return t0 + dur;
    }

    private double fovAt(double a, double b, int t, int dur) { return a + (b - a) * t / Math.max(1, dur); }

    private void orbitKey(Plan.ActorPlan a, int t0, int t, int dur, double r, double from, double to, double h, double f1, double f2, String ip) {
        double ang = Math.toRadians(from + (to - from) * t / dur);
        double[] p = a.posAt(t0 + t);
        double[] cp = {p[0] + Math.sin(ang) * r, p[1] + h, p[2] + Math.cos(ang) * r};
        cam(t0 + t, cp, aim(cp, new double[] {p[0], p[1] + 1.2, p[2]}), fovAt(f1, f2, t, dur), ip);
    }

    private void pushKey(Plan.ActorPlan a, int t0, int t, int dur, double d0, double d1, double ang, double h, double f1, double f2, String ip) {
        double d = d0 + (d1 - d0) * t / dur;
        double[] p = a.posAt(t0 + t);
        double[] cp = {p[0] + Math.sin(ang) * d, p[1] + h, p[2] + Math.cos(ang) * d};
        cam(t0 + t, cp, aim(cp, new double[] {p[0], p[1] + 1.4, p[2]}), fovAt(f1, f2, t, dur), ip);
    }

    private void followKey(Plan.ActorPlan a, int tick, double d, double h, double fov, String ip) {
        double[] p = a.posAt(tick);
        double yaw = Math.toRadians(a.yawAt(tick));
        double[] cp = {p[0] + Math.sin(yaw) * d, p[1] + h, p[2] - Math.cos(yaw) * d};
        cam(tick, cp, aim(cp, new double[] {p[0], p[1] + 1.4, p[2]}), fov, ip);
    }

    private void twoKey(Plan.ActorPlan a, Plan.ActorPlan b, int tick, double side, double h, double fov, String ip) {
        double[] pa = a.posAt(tick), pb = b.posAt(tick);
        double mx = (pa[0] + pb[0]) / 2, my = (pa[1] + pb[1]) / 2, mz = (pa[2] + pb[2]) / 2;
        double dx = pb[0] - pa[0], dz = pb[2] - pa[2], sep = Math.hypot(dx, dz);
        double d = Math.max(5, sep * 0.9 + 2);
        double nx = -dz / Math.max(sep, 0.001) * side, nz = dx / Math.max(sep, 0.001) * side;
        double[] cp = {mx + nx * d, my + h + 0.3, mz + nz * d};
        cam(tick, cp, aim(cp, new double[] {mx, my + 1.3, mz}), fov, ip);
    }

    private void defaultCamera(int end) {
        double cx = 0, cz = 0; int n = 0; double span = 4;
        double minx = 1e9, maxx = -1e9, minz = 1e9, maxz = -1e9;
        for (Plan.ActorPlan a : plan.actors) for (double[] p : a.xyz.values()) {
            minx = Math.min(minx, p[0]); maxx = Math.max(maxx, p[0]); minz = Math.min(minz, p[2]); maxz = Math.max(maxz, p[2]); }
        cx = (minx + maxx) / 2; cz = (minz + maxz) / 2; span = Math.max(maxx - minx, maxz - minz);
        double d = Math.max(7, span * 0.9 + 4);
        double[] pos = {cx - d * 0.15, 2.8, cz + d};
        double[] look = {cx, 1.2, cz};
        cam(0, pos, aim(pos, look), 70, "linear");
        cam(end, pos, aim(pos, look), 70, "linear");
        plan.warnings.add("No camera shots given; added a wide static shot.");
    }

    private Plan.ActorPlan need(String id) {
        Plan.ActorPlan a = id == null ? null : plan.actor(id);
        if (a == null) throw new IllegalArgumentException("unknown actor '" + id + "'");
        return a;
    }

    private double[] lookAt(MapType m, int tick, double[] camPos) { return lookAtVal(m, tick, camPos); }

    private double[] lookAtVal(MapType m, int tick, double[] camPos) {
        if (!m.has("look_at")) return new double[] {m.getDouble("yaw", 180), m.getDouble("pitch", 10)};
        BaseType v = m.get("look_at");
        double[] tgt;
        if (v.isString()) { Plan.ActorPlan a = need(v.asString()); double[] p = a.posAt(tick); tgt = new double[] {p[0], p[1] + 1.3, p[2]}; }
        else tgt = vec(m.getList("look_at"), new double[] {0, 1, 0});
        if (tgt.length == 2) tgt = new double[] {tgt[0], 1.3, tgt[1]};
        return aim(camPos, tgt);
    }

    private void cam(int t, double[] pos, double[] yp, double fov, String interp) {
        Plan.CamKey k = new Plan.CamKey();
        k.t = t; k.x = pos[0]; k.y = pos[1]; k.z = pos[2]; k.yaw = yp[0]; k.pitch = yp[1]; k.fov = fov; k.interp = interp;
        add(k);
    }

    private void add(Plan.CamKey k) {
        if (!plan.camera.isEmpty()) { // unwrap yaw so the camera takes the short way round
            Plan.CamKey last = plan.camera.get(plan.camera.size() - 1);
            k.yaw = last.yaw + wrap(k.yaw - last.yaw);
        }
        plan.camera.removeIf(o -> o.t == k.t);
        plan.camera.add(k);
        plan.camera.sort(Comparator.comparingInt(o -> o.t));
    }

    static double[] aim(double[] from, double[] to) {
        double dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2];
        return new double[] {Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))};
    }

    // ---------- small utils ----------
    private double[] target(MapType m, State x, double yOffset) {
        BaseType v = m.get("to");
        if (v == null && m.has("toward")) v = m.get("toward");
        if (v == null) throw new IllegalArgumentException("missing 'to'");
        if (v.isString()) {
            State o = st.get(v.asString().toLowerCase(Locale.ROOT));
            if (o == null) throw new IllegalArgumentException("unknown actor '" + v.asString() + "'");
            return new double[] {o.x, o.y, o.z};
        }
        double[] p = vec(m.getList(m.has("to") ? "to" : "toward"), null);
        return p.length == 2 ? new double[] {p[0], x.y, p[1]} : new double[] {p[0], p[1], p[2]};
    }

    private static double[] vec(ListType l, double[] def) {
        if (l == null || l.size() == 0) return def;
        double[] r = new double[l.size()];
        for (int i = 0; i < r.length; i++) r[i] = l.getDouble(i);
        return r;
    }

    static double wrap(double d) { d %= 360; if (d > 180) d -= 360; if (d < -180) d += 360; return d; }
    static double clamp(double v, double a, double b) { return Math.max(a, Math.min(b, v)); }
}
