package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot I — règles permanentes : Talismans, The Sanctuary in the Sky, Dust Barrier, Spell Economics, Protector of the Sanctuary. */
class AstBatchITest {

    /** Carte (Magie/Piège/Terrain) posée face recto sur le Terrain, comme après son activation. */
    static CardInstance faceUp(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    @Test
    void talismanOfTrapSealingNeedsMeiseiAndStopsTraps() {
        RealDuel d = new RealDuel();
        CardInstance talisman = d.hand("Talisman of Trap Sealing", 0);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, talisman), "pas de Sealmaster Meisei");
        d.monster("Sealmaster Meisei", 0);
        d.activate(0, talisman);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, talisman.zone());
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(1, trap), "les Pièges ne s'activent plus");
    }

    @Test
    void talismanOfTrapSealingIsDestroyedWhenMeiseiLeaves() {
        RealDuel d = new RealDuel();
        CardInstance meisei = d.monster("Sealmaster Meisei", 0);
        CardInstance talisman = faceUp(d, "Talisman of Trap Sealing", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, meisei.zone());
        assertEquals(ZoneType.GRAVEYARD, talisman.zone());
    }

    @Test
    void talismanOfSpellSealingStopsSpells() {
        RealDuel d = new RealDuel();
        d.monster("Sealmaster Meisei", 0);
        faceUp(d, "Talisman of Spell Sealing", 0);
        CardInstance spell = d.hand("Raigeki", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, spell));
    }

    @Test
    void sanctuaryInTheSkyCancelsBattleDamageOfFairies() {
        RealDuel d = new RealDuel();
        CardInstance sky = d.hand("The Sanctuary in the Sky", 0);
        d.e.state().moveCard(sky, ZoneType.FIELD_ZONE, 0, 0);
        sky.setFaceUp(true);
        CardInstance fairy = d.monster("Petit Angel", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        int before = d.lp(0);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, fairy.uid));
        d.settle();
        assertEquals(before, d.lp(0), "dommages de combat annulés");
        assertEquals(ZoneType.GRAVEYARD, fairy.zone(), "le monstre est quand même détruit");
    }

    @Test
    void dustBarrierProtectsNormalMonstersOfBothPlayersFromOpponentSpellsThenExpires() {
        RealDuel d = new RealDuel();
        CardInstance barrier = d.hand("Dust Barrier", 0);
        CardInstance mineNormal = d.monster("Feral Imp", 0), mineEffect = d.monster("Sonic Jammer", 0);
        CardInstance foeNormal = d.monster("Gaia The Fierce Knight", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, barrier);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, mineNormal.zone(), "Normal : insensible aux Magies adverses");
        assertEquals(ZoneType.GRAVEYARD, mineEffect.zone());
        assertEquals(ZoneType.MONSTER_ZONE, foeNormal.zone(), "Normal adverse aussi (les Magies de l'adversaire du contrôleur)");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, barrier.zone(), "1re Standby Phase");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, barrier.zone(), "détruite à la 2e Standby Phase");
    }

    @Test
    void spellEconomicsPaysNoLifePointsToActivateSpells() {
        RealDuel d = new RealDuel();
        faceUp(d, "Spell Economics", 0);
        CardInstance lith = d.hand("Hieroglyph Lithograph", 0);
        int before = d.lp(0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, lith);
        d.settle();
        assertEquals(before, d.lp(0));
    }

    @Test
    void lifePointsArePaidWithoutSpellEconomics() {
        RealDuel d = new RealDuel();
        CardInstance lith = d.hand("Hieroglyph Lithograph", 0);
        int before = d.lp(0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, lith);
        d.settle();
        assertEquals(before - 1000, d.lp(0));
    }

    @Test
    void protectorOfTheSanctuaryStopsOpponentEffectDrawsOutsideDrawPhase() {
        RealDuel d = new RealDuel();
        d.monster("Protector of the Sanctuary", 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.advanceTo(2, Phase.MAIN1);
        int hand = d.where(1, ZoneType.HAND, c -> true).size();
        d.activate(1, pot);
        d.settle();
        assertEquals(hand - 1, d.where(1, ZoneType.HAND, c -> true).size(), "Pot of Greed ne pioche pas");
        assertEquals(1, d.where(1, ZoneType.HAND, c -> c.data.name().equals("Beaver Warrior")).stream().count() > 0 ? 1 : 0, "le tirage normal a bien eu lieu");
    }
}
