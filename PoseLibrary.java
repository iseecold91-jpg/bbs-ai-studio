package studio.bbsai;

import java.util.*;

/** Named poses for the BBS player models (bones: head, body, left_arm, right_arm, left_leg, right_leg). Radians. */
public final class PoseLibrary {
    private PoseLibrary() {}

    public static double[] b(double rx, double ry, double rz) { return new double[] {rx, ry, rz, 0, 0, 0}; }

    public static Map<String, double[]> get(String name) {
        Map<String, double[]> p = new LinkedHashMap<>();
        switch (name == null ? "neutral" : name.toLowerCase(Locale.ROOT)) {
            case "neutral", "idle", "stand" -> {}
            case "arms_up", "aura_charge", "power_up" -> {
                p.put("head", b(-0.35, 0, 0));
                p.put("left_arm", b(2.7, 0.25, 0));
                p.put("right_arm", b(2.7, -0.25, 0));
            }
            case "point" -> p.put("right_arm", b(1.57, 0, 0));
            case "salute" -> { p.put("right_arm", b(2.6, 0, 0.0)); p.put("head", b(0, 0, 0)); }
            case "punch" -> { p.put("right_arm", b(1.55, 0, 0)); p.put("body", b(0, 0.35, 0)); }
            case "punch_windup" -> { p.put("right_arm", b(-0.6, 0, 0)); p.put("body", b(0, -0.3, 0)); }
            case "look_down" -> p.put("head", b(0.6, 0, 0));
            case "look_up" -> p.put("head", b(-0.6, 0, 0));
            case "crouch" -> { p.put("body", b(0.5, 0, 0)); p.put("head", b(-0.3, 0, 0));
                p.put("left_leg", b(-0.4, 0, 0)); p.put("right_leg", b(-0.4, 0, 0)); }
            case "arms_forward" -> { p.put("left_arm", b(1.57, 0, 0)); p.put("right_arm", b(1.57, 0, 0)); }
            case "wave" -> p.put("right_arm", b(2.8, 0, 0));
            case "dab", "cheer" -> { p.put("left_arm", b(2.9, 0, 0)); p.put("right_arm", b(2.9, 0, 0)); }
            case "think" -> { p.put("right_arm", b(1.9, 0, 0)); p.put("head", b(0.25, 0.2, 0)); }
            default -> { return null; }
        }
        return p;
    }

    public static boolean exists(String name) { return get(name) != null; }

    public static final String NAMES =
        "neutral, arms_up, aura_charge, point, salute, punch, punch_windup, look_down, look_up, crouch, arms_forward, wave, cheer, think";
}
