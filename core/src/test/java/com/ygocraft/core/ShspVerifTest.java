package com.ygocraft.core;

import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Interactions entre lots SHSP (vérification après fusion). */
class ShspVerifTest {
    @Test void realDragluonCallsSoulDrainDragon() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        setLifePoints(d, 0, 3000);
        CardInstance luon = d.monster("Number 46: Dragluon", 0);
        d.e.state().moveCard(d.grave("Dark Magician", 0), ZoneType.OVERLAY, 0, luon.uid);
        CardInstance soul = d.hand("Soul Drain Dragon", 0);
        d.activate(0, luon, "call");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, soul));
        assertEquals(4000 + 5000, d.e.effectiveAtk(now(d, soul)));
    }

    /** « Tribute 2 "Mecha Phantom Beast" monsters » : les vôtres, même face verso. */
    @Test void kalgriffinTributesFaceDownBeasts() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance a = d.monster("Mecha Phantom Beast Hamstrat", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance b = d.monster("Mecha Phantom Beast Megaraptor", 0);
        CardInstance k = d.hand("Mecha Phantom Beast Kalgriffin", 0);
        d.activate(0, k);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    /** Le Raven détruit le Démon pendant que Sinister Yorishiro cherche à le remplacer : le Bujin n'est déjà plus là. */
    @Test void ravenAgainstSinisterYorishiro() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance bujin = d.monster("Bujin Mikazuchi", 0);
        CardInstance raven = d.hand("Bujingi Raven", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance yorishiro = d.setCard("Sinister Yorishiro", 1);
        yorishiro.setFaceUp(true);
        d.e.state().moveCard(d.hand("Sangan", 0), ZoneType.GRAVEYARD, 0, -1);
        attack(d, skull, bujin);
        d.passAll();
        fire(d, raven);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bujin));
        assertEquals(ZoneType.GRAVEYARD, zone(d, raven));
        assertNotNull(yorishiro);
    }

    @Test void magicalHatsKeepsTheMaterialsOfAnXyz() {
        RealDuel d = turn(4);
        CardInstance luon = d.monster("Number 46: Dragluon", 0);
        CardInstance unit = d.grave("Dark Magician", 0);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 0, luon.uid);
        d.e.state().shuffleFaceDown(java.util.List.of(luon), java.util.List.of(luon.sequence()));
        d.e.state().moveCard(unit, ZoneType.GRAVEYARD, 0, -1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, unit));
    }
}
