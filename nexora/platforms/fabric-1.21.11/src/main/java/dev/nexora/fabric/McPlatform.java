package dev.nexora.fabric;

import dev.nexora.core.Platform;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.glfw.GLFW;

/** Read-only view of the game. Nothing here changes gameplay or sends packets. */
final class McPlatform implements Platform {
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final InputHooks input;

    McPlatform(InputHooks input) { this.input = input; }

    public String username() { return mc.getSession().getUsername(); }
    public boolean inWorld() { return mc.world != null && mc.player != null; }

    public String session() {
        if (!inWorld()) return "Main menu";
        if (mc.isInSingleplayer()) return "Singleplayer";
        return mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : "Multiplayer";
    }

    public int fps() { return mc.getCurrentFps(); }

    public int ping() {
        if (mc.player == null || mc.getNetworkHandler() == null) return -1;
        PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return e == null ? -1 : e.getLatency();
    }

    public double x() { return mc.player == null ? 0 : mc.player.getX(); }
    public double y() { return mc.player == null ? 0 : mc.player.getY(); }
    public double z() { return mc.player == null ? 0 : mc.player.getZ(); }
    public float yaw() { return mc.player == null ? 0 : mc.player.getYaw(); }
    public float pitch() { return mc.player == null ? 0 : mc.player.getPitch(); }
    public float health() { return mc.player == null ? 0 : mc.player.getHealth(); }
    public boolean sprinting() { return mc.player != null && mc.player.isSprinting(); }
    public boolean sneaking() { return mc.player != null && mc.player.isSneaking(); }

    public boolean pressed(Input in) {
        var o = mc.options;
        return switch (in) {
            case FORWARD -> o.forwardKey.isPressed();
            case LEFT -> o.leftKey.isPressed();
            case BACK -> o.backKey.isPressed();
            case RIGHT -> o.rightKey.isPressed();
            case JUMP -> o.jumpKey.isPressed();
            case SPRINT -> o.sprintKey.isPressed() || sprinting();
            case SNEAK -> o.sneakKey.isPressed();
            case ATTACK_BUTTON -> input.mouseHeld(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            case USE_BUTTON -> input.mouseHeld(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        };
    }

    public boolean isOnline(String name) {
        return mc.getNetworkHandler() != null && mc.getNetworkHandler().getPlayerList().stream()
                .anyMatch(e -> e.getProfile().name().equalsIgnoreCase(name));
    }

    public void clickSound(float volume) {
        mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK.value(), 1.25f, volume));
    }

    public void copy(String text) { mc.keyboard.setClipboard(text); }
    public boolean supportsBlur() { return true; }
}
