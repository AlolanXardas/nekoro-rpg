package dev.xardas.nekororpg.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import dev.xardas.nekororpg.talent.TalentEffects;

/**
 * Double jump talent: pressing jump again in the air jumps once more (per rank). Player movement is decided by the
 * player's own game, so the jump happens here; the server only clears the fall distance (TalentEffects.airJump).
 */
final class DoubleJump {
    private static boolean wasDown;
    private static int used;
    /** Ticks since the player left the ground: the press that made the normal jump must not count. */
    private static int airTicks;

    private DoubleJump() { }

    static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) {
            wasDown = false;
            used = 0;
            airTicks = 0;
            return;
        }
        boolean down = mc.options.keyJump.isDown();
        boolean pressed = down && !wasDown;
        wasDown = down;
        if (p.onGround() || p.isInWater() || p.isInLava() || p.onClimbable() || p.getAbilities().flying) {
            used = 0;
            airTicks = 0;
            return;
        }
        airTicks++;
        if (!pressed || airTicks < 2 || mc.screen != null || p.isPassenger() || p.isFallFlying() || p.isSpectator()) return;
        if (used >= TalentEffects.clientAirJumps()) return;
        used++;
        Vec3 v = p.getDeltaMovement();
        double jump = p.getAttributeValue(Attributes.JUMP_STRENGTH) + p.getJumpBoostPower();
        p.setDeltaMovement(v.x, jump, v.z);
        p.resetFallDistance();
        for (int i = 0; i < 6; i++) {
            p.level().addParticle(ParticleTypes.CLOUD, p.getX() + (p.getRandom().nextDouble() - 0.5) * 0.6, p.getY(),
                    p.getZ() + (p.getRandom().nextDouble() - 0.5) * 0.6, 0, -0.05, 0);
        }
        ClientRpg.send("double_jump", "");
    }
}
