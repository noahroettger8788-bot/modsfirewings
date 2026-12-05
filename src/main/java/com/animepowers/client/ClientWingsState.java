package com.animepowers.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Clientseitiger Zustand: welche Spieler haben gerade Fire Wings und wie weit sind die Fluegel geoeffnet.
 * Steuert die Auf-/Zuklapp-Animation, das Flattern und die Partikel. Wird jeden Client-Tick aktualisiert.
 */
@OnlyIn(Dist.CLIENT)
public final class ClientWingsState {
    private static final float OPEN_STEP = 0.08F;  // ca. 12 Ticks zum Oeffnen
    private static final float CLOSE_STEP = 0.10F; // ca. 10 Ticks zum Schliessen

    public static final class Anim {
        public boolean active;
        public float open;
        public float openO;
        public float flight;
        public float flightO;
        public float phase;
        public float phaseO;
    }

    private static final Map<UUID, Anim> ANIMS = new HashMap<>();

    private ClientWingsState() {
    }

    public static Anim get(UUID id) {
        return ANIMS.get(id);
    }

    /** Vom Netzwerkpaket aufgerufen (Client-Thread). */
    public static void setActive(UUID id, boolean active) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Player player = level == null ? null : level.getPlayerByUUID(id);

        Anim anim = ANIMS.get(id);
        if (active) {
            if (anim == null) {
                anim = new Anim();
                ANIMS.put(id, anim);
            }
            if (!anim.active) {
                anim.active = true;
                if (player != null) {
                    WingEffects.activationBurst(level, player);
                }
            }
        } else if (anim != null && anim.active) {
            anim.active = false;
            if (player != null) {
                WingEffects.deactivationBurst(level, player, anim);
            }
        }
    }

    public static void clear() {
        ANIMS.clear();
    }

    /** Einmal pro Client-Tick. */
    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            ANIMS.clear();
            return;
        }
        Iterator<Map.Entry<UUID, Anim>> it = ANIMS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Anim> entry = it.next();
            Anim anim = entry.getValue();
            Player player = level.getPlayerByUUID(entry.getKey());
            if (player == null) {
                it.remove();
                continue;
            }

            anim.openO = anim.open;
            anim.flightO = anim.flight;
            anim.phaseO = anim.phase;

            anim.open = Mth.clamp(anim.open + (anim.active ? OPEN_STEP : -CLOSE_STEP), 0.0F, 1.0F);

            // Flug-Intensitaet: in der Luft = kraeftiges Flattern, am Boden = ruhig
            float flightTarget = (!player.onGround() && !player.isInWater()) ? 1.0F : 0.0F;
            anim.flight += (flightTarget - anim.flight) * 0.15F;
            anim.phase += 0.12F + 0.38F * anim.flight;

            if (!anim.active && anim.open <= 0.0F) {
                it.remove();
                continue;
            }

            if (anim.open > 0.15F && !player.isInvisible() && !player.isSpectator()) {
                if (anim.active) {
                    WingEffects.ambient(level, player, anim);
                } else {
                    WingEffects.fading(level, player, anim);
                }
            }
        }
    }
}
