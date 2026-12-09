package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchBTest.until;
import static org.junit.jupiter.api.Assertions.*;

/** Écarts de {@code docs/CARD_FIDELITY.md} corrigés après coup, avec les vraies données ({@link RealDuel}). */
class FidelityGapsTest {

    /** DNA Surgery (Piège Continu Posé par le joueur 0) : le Type déclaré s'applique à tous les monstres face recto. */
    private static void dnaSurgery(RealDuel d, String raceKey) {
        CardInstance dna = d.e.state().player(0).spellTraps().stream()
                .filter(c -> c.data.name().equals("DNA Surgery")).findFirst().orElseThrow();
        d.activate(0, dna);
        PendingDecision.SelectCards q = until(d, "ygocraft.select.declare_type");
        d.ok(q.player(), new Action.Select(List.of(q.optionKeys().indexOf(raceKey))));
        d.settle();
    }

    @Test
    void aTypeEquipIsDestroyedWhenTheEquippedMonsterIsNoLongerOfThatType() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);           // Guerrier
        d.setCard("DNA Surgery", 0);
        CardInstance sword = d.hand("Legendary Sword", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, sword, celtic);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, sword.zone());
        dnaSurgery(d, "ygocraft.race.warrior");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, sword.zone(), "toujours Guerrier : reste");
        RealDuel d2 = new RealDuel();
        CardInstance celtic2 = d2.monster("Celtic Guardian", 0);
        d2.setCard("DNA Surgery", 0);
        CardInstance sword2 = d2.hand("Legendary Sword", 0);
        d2.advanceTo(3, Phase.MAIN1);
        d2.activate(0, sword2, celtic2);
        d2.settle();
        dnaSurgery(d2, "ygocraft.race.dragon");
        assertEquals(ZoneType.GRAVEYARD, sword2.zone(), "plus Guerrier : Legendary Sword détruite");
        assertEquals(1400, d2.e.effectiveAtk(celtic2), "bonus perdu");
    }

    @Test
    void paralyzingPotionIsDestroyedWhenTheMonsterBecomesAMachine() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.setCard("DNA Surgery", 0);
        CardInstance potion = d.hand("Paralyzing Potion", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, potion, celtic);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, potion.zone());
        dnaSurgery(d, "ygocraft.race.machine");
        assertEquals(ZoneType.GRAVEYARD, potion.zone(), "« non Machine » seulement");
    }

    @Test
    void fatalAbacusDamagesWithoutAChain() {
        RealDuel d = new RealDuel();
        LodBatchBTest.flipUp(d, 0, "Fatal Abacus");
        CardInstance abacus = d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> c.data.name().equals("Fatal Abacus")).getFirst();
        d.monster("Beaver Warrior", 1);
        d.monster("Celtic Guardian", 1);
        int links = d.events(DuelEvent.ChainLinkAdded.class).size();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(7000, d.lp(1));
        assertEquals(links + 1, d.events(DuelEvent.ChainLinkAdded.class).size(),
                "seul Dark Hole fait un maillon : Fatal Abacus est un effet continu, sans réponse possible (référence EDOPro)");
        assertNotNull(abacus);
    }

    @Test
    void kotodamaDestroysTheNewcomerWithoutAChain() {
        RealDuel d = new RealDuel();
        CardInstance kotodama = d.monster("Kotodama", 1);
        CardInstance first = d.monster("Celtic Guardian", 0);
        CardInstance second = d.hand("Celtic Guardian", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(second.uid, List.of()));
        assertEquals(ZoneType.GRAVEYARD, second.zone(), "détruit tout de suite, sans fenêtre de réponse");
        assertEquals(ZoneType.MONSTER_ZONE, first.zone());
        assertTrue(d.events(DuelEvent.ChainLinkAdded.class).stream().noneMatch(a -> a.uid() == kotodama.uid), "sans maillon");
    }

    @Test
    void mucusYolkGrowsThroughAMandatoryTriggerAtYourStandbyPhase() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance yolk = d.monster("Mucus Yolk", 0);
        d.activate(0, d.hand("Axe of Despair", 0), yolk);                 // ATK 0 : sinon aucun dommage
        d.settle();
        d.toBattle(3);
        PgdBatchCTest.attack(d, 0, yolk, null);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2000, d.e.effectiveAtk(yolk));
        assertTrue(d.events(DuelEvent.ChainLinkAdded.class).stream().anyMatch(a -> a.uid() == yolk.uid && a.effectKey().equals("grow")),
                "déclencheur obligatoire (chaîne), comme EDOPro");
    }

    @Test
    void tribeInfectingVirusDeclaresTheTypeAtActivationForBothPlayersToSee() {
        RealDuel d = new RealDuel();
        CardInstance virus = d.monster("Tribe-Infecting Virus", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance fodder = d.hand("Kuriboh", 0);
        d.activate(0, virus, "virus");
        MfcBatchATest.pick(d, fodder);
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals("ygocraft.select.declare_type", q.promptKey(), "déclaré à l'activation, juste après la défausse");
        d.ok(0, new Action.Select(List.of(q.optionKeys().indexOf("ygocraft.race.dragon"))));
        assertEquals(ZoneType.MONSTER_ZONE, dragon.zone(), "pas encore résolu : l'adversaire peut répondre");
        assertEquals(List.of(new DuelEvent.Declared(0, "ygocraft.race.dragon")), d.events(DuelEvent.Declared.class),
                "Type déclaré public");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, dragon.zone());
    }

    @Test
    void archfiendsOathDeclaresTheNameAtActivation() {
        RealDuel d = new RealDuel();
        LodBatchBTest.flipUp(d, 0, "Archfiend's Oath");
        CardInstance oath = d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> c.data.name().equals("Archfiend's Oath")).getFirst();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance top = d.e.state().player(0).deck().getFirst();
        d.activate(0, oath, "oath");
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals("ygocraft.select.declare_name", q.promptKey());
        d.ok(0, new Action.Select(List.of(q.optionKeys().indexOf("card:" + top.data.id()))));
        assertEquals(7500, d.lp(0), "500 LP payés à l'activation");
        assertEquals(ZoneType.DECK, top.zone(), "pas encore résolu");
        d.settle();
        assertEquals(ZoneType.HAND, top.zone(), "nom déclaré juste : en main");
    }
}
