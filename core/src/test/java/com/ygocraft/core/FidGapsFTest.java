package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot F : vraies ATK/DEF d'origine (EDOPro : SET_BASE_ATTACK) et « devient N ce tour » (SET_ATTACK_FINAL). */
class FidGapsFTest {

    private static void banish(RealDuel d, String name) { d.e.state().createCard(RealDuel.card(name), 0, ZoneType.BANISHED).setFaceUp(true); }

    @Test
    void lostGuardianOriginalDefIsSwitchedByShieldAndSword() {
        RealDuel d = new RealDuel();
        CardInstance g = d.monster("Lost Guardian", 0);
        banish(d, "Monk Fighter");
        banish(d, "Monk Fighter");
        CardInstance swap = d.hand("Shield & Sword", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, swap);
        d.settle();
        assertEquals(1400, d.atk(g), "la DEF d'origine (2 × 700) devient l'ATK");
        assertEquals(100, d.e.effectiveDef(g));
        d.advanceTo(2, Phase.MAIN1);
        banish(d, "Monk Fighter");
        assertEquals(100, d.atk(g));
        assertEquals(2100, d.e.effectiveDef(g), "de nouveau continue après l'échange");
    }

    @Test
    void kingOfTheSkullServantsOriginalAtkIsDoubledByMegamorph() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("King of the Skull Servants", 0);
        d.grave("Skull Servant", 0);
        d.grave("Skull Servant", 0);
        CardInstance mega = d.hand("Megamorph", 0), fissure = d.hand("Ookazi", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, fissure);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(2000, d.e.originalAtk(king));
        d.activate(0, mega, king);
        d.settle();
        assertEquals(4000, d.atk(king), "moins de LP : ATK d'origine doublée");
    }

    @Test
    void tyrannoInfinityOriginalAtkCountsBanishedDinosaurs() {
        RealDuel d = new RealDuel();
        CardInstance t = d.monster("Tyranno Infinity", 0);
        banish(d, "Uraby");
        assertEquals(1000, d.e.originalAtk(t));
        assertEquals(1000, d.atk(t));
        d.setCard("Skill Drain", 1).setFaceUp(true);
        assertEquals(0, d.atk(t), "effet annulé : ATK imprimée « ? »");
    }

    @Test
    void behemothOriginalAtkIs2000AndComesBackWhenNegated() {
        RealDuel d = new RealDuel();
        CardInstance b = d.hand("Behemoth the King of All Animals", 0), t = d.monster("Dark Gray", 0);
        CardInstance drain = d.setCard("Skill Drain", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(b.uid, List.of(t.uid)));
        d.settle();
        assertEquals(2000, d.e.originalAtk(d.e.state().card(b.uid)));
        assertEquals(1500, d.e.effectiveDef(b), "DEF inchangée");
        d.activate(0, drain);
        d.settle();
        assertEquals(2700, d.atk(b), "annulé ensuite : ATK d'origine imprimée");
    }

    @Test
    void megarockOriginalStatsAreLostWhenNegated() {
        RealDuel d = new RealDuel();
        CardInstance a = d.grave("Monk Fighter", 0), mega = d.hand("Megarock Dragon", 0), drain = d.setCard("Skill Drain", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.ProcedureSummon(mega.uid, List.of(), Action.ANY_ZONE));
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards) d.ok(0, new Action.Select(List.of(a.uid)));
        d.settle();
        CardInstance m = d.onField(0, "Megarock Dragon");
        assertEquals(700, d.e.originalAtk(m));
        assertEquals(700, d.e.effectiveDef(m));
        d.activate(0, drain);
        d.settle();
        assertEquals(0, d.atk(m));
        drain.setFaceUp(false);
        assertEquals(0, d.atk(m), "perdues pour de bon (RESET_DISABLE)");
    }

    @Test
    void uforoidFighterGetsItsStatsWithoutAChain() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.e.state().createCard(RealDuel.card("UFOroid Fighter"), 0, ZoneType.EXTRA_DECK);
        CardInstance ufo = d.hand("UFOroid", 0), warrior = d.hand("Celtic Guardian", 0), poly = d.hand("Polymerization", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, poly);
        d.settle();
        CardInstance f = d.onField(0, "UFOroid Fighter");
        assertNotNull(f);
        assertEquals(1200 + 1400, d.e.originalAtk(f));
        assertEquals(1200 + 1400, d.e.effectiveDef(f));
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.ChainLinkAdded.class).stream().noneMatch(l -> l.uid() == f.uid), "pas de maillon");
    }

    // ================================================================== « devient N »

    /** ATK 2000 malgré un bonus antérieur qui part ; un bonus postérieur s'ajoute. */
    @Test
    void cyberneticMagicianIgnoresEarlierBonusesOnly() {
        RealDuel d = new RealDuel();
        CardInstance mage = d.monster("Cybernetic Magician", 0), elf = d.monster("Mystical Elf", 0);
        CardInstance axe = d.hand("Axe of Despair", 0), mst = d.hand("Mystical Space Typhoon", 0), late = d.hand("Axe of Despair", 0);
        d.hand("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, axe, elf);
        d.settle();
        assertEquals(1800, d.atk(elf));
        d.activate(0, mage, elf);
        CardInstance cost = d.where(0, ZoneType.HAND, c -> c.data.name().equals("Beaver Warrior")).getFirst();
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards) d.ok(0, new Action.Select(List.of(cost.uid)));
        d.settle();
        assertEquals(2000, d.atk(elf));
        d.activate(0, mst, axe);
        d.settle();
        assertEquals(2000, d.atk(elf), "le départ de l'Équipement antérieur ne change rien");
        d.activate(0, late, elf);
        d.settle();
        assertEquals(3000, d.atk(elf), "un Équipement posé ensuite s'ajoute");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1800, d.atk(elf), "fin du tour : 800 + 1000");
    }

    @Test
    void microRayAndCatnippedKittySetTheDefToZeroUntilTheEndOfTheTurn() {
        for (String name : List.of("Micro Ray", "Catnipped Kitty")) {
            RealDuel d = new RealDuel();
            CardInstance elf = d.monster("Mystical Elf", 1);
            CardInstance src = name.equals("Micro Ray") ? d.setCard(name, 0) : d.monster(name, 0);
            d.advanceTo(1, Phase.MAIN1);
            d.activate(0, src, elf);
            d.settle();
            assertEquals(0, d.e.effectiveDef(elf), name);
            elf.addStatModifier(0, 500);
            assertEquals(500, d.e.effectiveDef(elf), name + " : un gain ultérieur s'ajoute à 0");
            d.advanceTo(2, Phase.MAIN1);
            assertEquals(2500, d.e.effectiveDef(elf), name);
        }
    }
}
