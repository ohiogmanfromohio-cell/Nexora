import dev.nexora.core.Platform;
import java.util.*;

public class FakePlatform implements Platform {
    public final Set<Input> down = EnumSet.noneOf(Input.class);
    public int fps = 144, clicks;
    public String copied;
    public String username() { return "Steve_Dev"; }
    public boolean inWorld() { return true; }
    public String session() { return "Preview session"; }
    public int fps() { return fps; }
    public int ping() { return 38; }
    public double x() { return 128.4; } public double y() { return 71; } public double z() { return -342.7; }
    public float yaw() { return -90; } public float pitch() { return -35; }
    public float health() { return 20; }
    public boolean sprinting() { return false; } public boolean sneaking() { return false; }
    public boolean pressed(Input i) { return down.contains(i); }
    public boolean isOnline(String n) { return n.equals("Alex"); }
    public void clickSound(float v) { clicks++; }
    public boolean supportsBlur() { return true; }
    public float light = 1;
    public float ambient() { return light; }
    public boolean hasAttackCooldown() { return true; }
    public float attackCooldown() { return -1; }
    public void copy(String t) { copied = t; }
}
