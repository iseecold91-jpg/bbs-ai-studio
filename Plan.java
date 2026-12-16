package studio.bbsai;

import java.util.*;

/** Engine-independent result of compiling a scene script: plain numbers, no BBS/Minecraft types. */
public final class Plan {
    public String name = "ai_scene";
    public int duration = 20;
    public final List<ActorPlan> actors = new ArrayList<>();
    public final List<CamKey> camera = new ArrayList<>();
    public final List<String> warnings = new ArrayList<>();

    public static final class ActorPlan {
        public String id, label, model = "player/steve", texture;
        /** tick -> {x,y,z} (relative to scene origin) */
        public final TreeMap<Integer, double[]> xyz = new TreeMap<>();
        /** tick -> degrees (unwrapped, continuous) */
        public final TreeMap<Integer, Double> yaw = new TreeMap<>();
        public final TreeMap<Integer, Double> pitch = new TreeMap<>();
        /** tick -> bone -> {rx,ry,rz,tx,ty,tz} radians / blocks-ish (BBS pose units) */
        public final TreeMap<Integer, Map<String, double[]>> pose = new TreeMap<>();
        public final Set<String> bones = new LinkedHashSet<>();

        public double[] posAt(double t) {
            return lerpMap(xyz, t, 3);
        }
        public double yawAt(double t) {
            Double v = lerpScalar(yaw, t);
            return v == null ? 0 : v;
        }
    }

    public static final class CamKey {
        public int t;
        public double x, y, z, yaw, pitch, roll, fov = 70;
        public String interp = "linear";
    }

    static Double lerpScalar(TreeMap<Integer, Double> m, double t) {
        if (m.isEmpty()) return null;
        Map.Entry<Integer, Double> lo = m.floorEntry((int) Math.floor(t));
        Map.Entry<Integer, Double> hi = m.ceilingEntry((int) Math.ceil(t));
        if (lo == null) return hi.getValue();
        if (hi == null) return lo.getValue();
        if (lo.getKey().equals(hi.getKey())) return lo.getValue();
        double f = (t - lo.getKey()) / (hi.getKey() - lo.getKey());
        return lo.getValue() + (hi.getValue() - lo.getValue()) * f;
    }

    static double[] lerpMap(TreeMap<Integer, double[]> m, double t, int n) {
        Map.Entry<Integer, double[]> lo = m.floorEntry((int) Math.floor(t));
        Map.Entry<Integer, double[]> hi = m.ceilingEntry((int) Math.ceil(t));
        if (lo == null) return hi.getValue().clone();
        if (hi == null) return lo.getValue().clone();
        if (lo.getKey().equals(hi.getKey())) return lo.getValue().clone();
        double f = (t - lo.getKey()) / (hi.getKey() - lo.getKey());
        double[] r = new double[n];
        for (int i = 0; i < n; i++) r[i] = lo.getValue()[i] + (hi.getValue()[i] - lo.getValue()[i]) * f;
        return r;
    }

    public ActorPlan actor(String id) {
        for (ActorPlan a : actors) if (a.id.equalsIgnoreCase(id)) return a;
        return null;
    }
}
