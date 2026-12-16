import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.MapType;
import studio.bbsai.*;
import java.nio.file.*;

public class PlanDump {
    public static void main(String[] a) throws Exception {
        MapType m = DataToString.mapFromString(Files.readString(Path.of(a[0])));
        Plan p = SceneCompiler.compile(m);
        System.out.println("name=" + p.name + " duration=" + p.duration + " warnings=" + p.warnings);
        for (Plan.ActorPlan ac : p.actors) {
            System.out.println("ACTOR " + ac.id + " model=" + ac.model + " bones=" + ac.bones);
            ac.xyz.forEach((t, v) -> System.out.printf("  pos t=%d %.2f %.2f %.2f%n", t, v[0], v[1], v[2]));
            ac.yaw.forEach((t, v) -> System.out.printf("  yaw t=%d %.1f%n", t, v));
            System.out.println("  pose keys: " + ac.pose.size() + " last=" + ac.pose.lastKey());
        }
        System.out.println("CAMERA keys=" + p.camera.size());
        for (int i = 0; i < p.camera.size(); i += Math.max(1, p.camera.size() / 14)) { Plan.CamKey k = p.camera.get(i);
            System.out.printf("  t=%d pos=%.2f,%.2f,%.2f yaw=%.1f pitch=%.1f fov=%.0f %s%n", k.t, k.x, k.y, k.z, k.yaw, k.pitch, k.fov, k.interp); }
    }
}
