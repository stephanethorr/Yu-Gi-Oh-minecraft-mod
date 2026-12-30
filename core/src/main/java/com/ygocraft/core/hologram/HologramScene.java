package com.ygocraft.core.hologram;

import com.ygocraft.core.protocol.Message.Holo;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/**
 * Hologrammes des monstres : où chaque monstre flotte dans le monde. Calculé UNIQUEMENT depuis la vue SPECTATEUR
 * (tout le monde voit la même scène) : un monstre face verso n'a jamais d'identifiant, même pour son propriétaire.
 */
public final class HologramScene {
    private HologramScene() {}

    /**
     * Devant d'un camp : centre de sa rangée de monstres, direction horizontale (unitaire) vers l'adversaire,
     * écart entre deux zones et taille des hologrammes.
     */
    public record Side(double x, double y, double z, double dirX, double dirZ, double spacing, float scale) {}

    /** @param sides camp 0 puis camp 1 */
    public static List<Holo> build(DuelView view, Side[] sides) {
        if (view.viewer() != DuelView.SPECTATOR)
            throw new IllegalArgumentException("les hologrammes ne se calculent que sur la vue spectateur");
        List<Holo> out = new ArrayList<>();
        for (CardView c : view.cards()) {
            if (c.zone() != ZoneType.MONSTER_ZONE || c.position() == null || c.controller() < 0 || c.controller() > 1) continue;
            Side s = sides[c.controller()];
            boolean up = c.faceUp() && c.position().isFaceUp();
            // zones 0 à 4 de gauche à droite (vu de son camp) ; au-delà (zones Monstre Extra) : une rangée devant
            int seq = c.sequence();
            double across = (seq < 5 ? seq - 2 : seq == 5 ? -1 : 1) * s.spacing();
            double ahead = seq < 5 ? 0 : s.spacing();
            double x = s.x() - s.dirZ() * across + s.dirX() * ahead;
            double z = s.z() + s.dirX() * across + s.dirZ() * ahead;
            float yaw = (float) Math.toDegrees(Math.atan2(-s.dirX(), s.dirZ()));     // convention Minecraft : 0 = sud (+z)
            out.add(new Holo(c.uid(), up ? c.cardId() : CardView.HIDDEN, c.controller(), c.position(), x, s.y(), z, yaw, s.scale(),
                    up ? c.atk() : 0, up ? c.def() : 0));
        }
        return out;
    }
}
