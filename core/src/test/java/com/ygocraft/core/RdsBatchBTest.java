package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.LodBatchBTest.flipUp;
import static org.junit.jupiter.api.Assertions.*;

/** RDS, lot B : défausse en coût (Malice Dispersion, Spell Purification, Monster Reincarnation, Back to Square One), Divine Wrath, A-Team. */
class RdsBatchBTest {

    @Test
    void maliceDispersionDiscardsThenDestroysFaceUpContinuousTraps() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        flipUp(d, 0, "Skill Drain");
        CardInstance drain = d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> c.data.name().equals("Skill Drain")).getFirst();
        CardInstance md = d.hand("Malice Dispersion", 0);
        int grave = d.graveSize(0);
        d.activate(0, md);
        d.settle();
        assertEquals(grave + 3, d.graveSize(0), "défausse + Malice Dispersion + Skill Drain");
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(drain.uid).zone());
    }

    @Test
    void spellPurificationDestroysFaceUpContinuousSpells() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance peace = d.hand("Messenger of Peace", 0);
        d.activate(0, peace);
        d.settle();
        CardInstance purif = d.setCard("Spell Purification", 1);
        d.hand("Dark Magician", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, purif);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(peace.uid).zone());
    }

    @Test
    void monsterReincarnationReturnsAMonsterFromYourGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.grave("Dark Magician", 0);
        CardInstance mr = d.hand("Monster Reincarnation", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, mr, dm);
        d.settle();
        assertEquals(ZoneType.HAND, d.e.state().card(dm.uid).zone());
    }

    @Test
    void backToSquareOnePutsTheTargetOnTopOfItsOwnersDeck() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Mystical Elf", 1);
        CardInstance b = d.hand("Back to Square One", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, b, foe);
        d.settle();
        assertEquals("Mystical Elf", d.e.state().player(1).deck().getFirst().data.name(), "au sommet du Deck");
    }

    @Test
    void divineWrathNegatesAMonsterEffectAndDestroysTheMonster() {
        RealDuel d = new RealDuel();
        CardInstance wrath = d.setCard("Divine Wrath", 0);
        d.hand("Dark Magician", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance wizard = d.monster("Time Wizard", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, wizard);
        d.activate(0, wrath);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(wizard.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(elf.uid).zone(), "Time Wizard annulé");
    }

    @Test
    void aTeamTributesItselfToNegateAnOpponentTrap() {
        RealDuel d = new RealDuel();
        CardInstance team = d.monster("A-Team: Trap Disposal Unit", 0);
        CardInstance hole = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        d.ok(0, new com.ygocraft.engine.action.Action.NormalSummon(beaver.uid, java.util.List.of()));
        d.activate(1, hole, beaver);
        d.activate(0, team);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(team.uid).zone(), "Sacrifiée");
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(hole.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(beaver.uid).zone(), "Trap Hole annulé");
    }
}
