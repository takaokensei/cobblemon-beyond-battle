import dev.companions.*;
import java.util.*;
import kotlin.Unit;

// Print a deterministic transcript. Run once per JAR, in separate JVMs.
public class RecoveryCheck {
    public static void main(String[] args) {
        var a = new UUID(0, 1);
        var b = new UUID(0, 2);
        for (var target : new UUID[]{a, null}) {
            for (String scenario : List.of("stop","blocked","substituted","double")) {
                for (int cut = 0; cut <= 36; cut++) {
                    var s = new FieldAction(target, 40L);
                    int[] hits = {0};
                    StringBuilder events = new StringBuilder();
                    for (int t=0;t<=37;t++) {
                        if (t == cut && scenario.equals("stop")) s.cancel();
                        boolean valid = !(t == cut && scenario.equals("blocked"));
                        UUID current = t == cut && scenario.equals("substituted") ? b : target;
                        Phase phase = s.step(40L+t, current, valid, () -> {hits[0]++;return Unit.INSTANCE;});
                        if (t==cut && scenario.equals("double"))
                            s.step(40L+t,current,valid,()->{hits[0]++;return Unit.INSTANCE;});
                        events.append(phase.name()).append(hits[0]).append(' ');
                        if (hits[0]>1) throw new AssertionError();
                    }
                    System.out.println(target+" "+scenario+" "+cut+" "+events.toString().trim());
                }
            }
        }
        for (int t=0;t<=36;t++) {
            for (int n : new int[]{9,12,24}) {
                for (Spark p : Jet.INSTANCE.sample(t,n))
                    System.out.println(t+" "+n+" "+p.getAlong()+" "+p.getAcross()+" "+p.getUp()+" "+p.getHot());
            }
        }
    }
}
