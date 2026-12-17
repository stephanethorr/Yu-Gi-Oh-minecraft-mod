package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** FET, lot C : « chaque fois que … » sans chaîne. */
class FetBatchCTest {

    @Test
    void majiGirePandaGrowsWhenAnyBeastIsDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance panda = d.monster("Maji-Gire Panda", 0);
        CardInstance foe = d.monster("Silver Fang", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Lightning Vortex", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(foe.uid).zone());
        assertEquals(1500, d.atk(panda));
    }

    @Test
    void firebirdOnlyCountsYourWingedBeasts() {
        RealDuel d = new RealDuel();
        CardInstance bird = d.monster("Firebird", 0);
        CardInstance harpie = d.monster("Harpie Lady", 0);
        d.monster("Harpie Lady", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Lightning Vortex", 0));   // la Harpie adverse : rien
        d.settle();
        assertEquals(1000, d.atk(bird));
        d.activate(0, d.setCard("Assault on GHQ", 0), harpie);
        d.settle();
        assertEquals(1500, d.atk(bird));
    }

    @Test
    void poisonFangsAddsDamageWhenABeastHitsTheOpponent() {
        RealDuel d = new RealDuel();
        CardInstance fang = d.monster("Silver Fang", 0);
        CardInstance pf = d.setCard("Poison Fangs", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, pf);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(fang.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1200 - 500, d.lp(1));
    }

    @Test
    void spellAbsorptionGainsAfterEachOtherSpellResolves() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Spell Absorption", 0));
        d.settle();
        assertEquals(8000, d.lp(0), "pas pour sa propre activation");
        d.activate(0, d.hand("Meteor of Destruction", 0));
        d.settle();
        assertEquals(8500, d.lp(0));
    }

    @Test
    void blastMagicianChargesOnSpellsThenDestroysByRemovingCounters() {
        RealDuel d = new RealDuel();
        CardInstance blast = d.monster("Blast Magician", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance elf = d.monster("Mystical Elf", 1);       // 800 ATK : 2 compteurs
        CardInstance beaver = d.monster("Beaver Warrior", 1);  // 1200 ATK : 2 compteurs
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, blast), "aucun compteur");
        d.activate(0, d.hand("Meteor of Destruction", 0));
        d.settle();
        d.activate(0, d.hand("Meteor of Destruction", 0));
        d.settle();
        assertEquals(2, MfcSpellCounterTest.counters(d, 0, blast));
        d.activate(0, blast, elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(elf.uid).zone());
        assertEquals(0, MfcSpellCounterTest.counters(d, 0, blast));
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(beaver.uid).zone());
    }

}
