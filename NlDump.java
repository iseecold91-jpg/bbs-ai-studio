import mchorse.bbs_mod.data.DataToString;
import studio.bbsai.*;
public class NlDump { public static void main(String[] a) {
    String s = NaturalParser.toScript("nl_test", a[0]);
    System.out.println(s);
    Plan p = SceneCompiler.compile(DataToString.mapFromString(s));
    System.out.println("duration=" + p.duration + " warnings=" + p.warnings + " camKeys=" + p.camera.size());
    p.actors.forEach(x -> System.out.println(x.id + " end pos=" + java.util.Arrays.toString(x.xyz.lastEntry().getValue()) + " yawEnd=" + x.yaw.lastEntry().getValue()));
}}
