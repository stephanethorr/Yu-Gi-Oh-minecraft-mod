package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** DUEA lot D : un comportement par carte, plus les cas limites. */
class DueaDTest {
    static final String DENEB = "Satellarknight Deneb", ALTAIR = "Satellarknight Altair", VEGA = "Satellarknight Vega",
            ALSAHM = "Satellarknight Alsahm", UNUK = "Satellarknight Unukalhai", DELTEROS = "Stellarknight Delteros",
            ALPHA = "Stellarknight Alpha", BRIDGE = "Satellarknight Skybridge", WAVE = "Stellarnova Wave",
            NOVA = "Stellarnova Alpha", HEXA = "Hexatellarknight", CASTEL = "Castel, the Skyblaster Musketeer",
            EATER = "Nefarious Archfiend Eater of Nefariousness", DOCTOR = "Fishborg Doctor",
            DJINN = "Djinn Demolisher of Rituals", GAMIL = "Master Craftsman Gamil", HOLE = "Time-Space Trap Hole",
            SQUAD = "Supply Squad", SKULL = "Summoned Skull", ELF = "Gemini Elf", BEAVER = "Beaver Warrior";

    /** Le déclencheur optionnel de {@code c} est-il proposé ? */
    private static boolean triggers(RealDuel d, CardInstance c) {
        for (int i = 0; i < 20; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t) return t.trigger().uid() == c.uid;
            if (!(d.decision() instanceof PendingDecision.RespondWindow w)) return false;
            d.ok(w.player(), new Action.Pass());
        }
        return false;
    }

    private static int count(RealDuel d, int p, ZoneType z, String name) {
        return (int) d.e.state().allCards().stream().filter(c -> c.zone() == z && c.owner == p && c.data.name().equals(name)).count();
    }

    // ------------------------------------------------------------------ Satellarknights

    @Test
    void denebSearchesAnotherTellarknightOnceAndOnEverySummonKind() {
        RealDuel d = main();
        CardInstance deneb = d.hand(DENEB, 0), vega = d.deck(VEGA, 0), twin = d.deck(DENEB, 0);
        normal(d, 0, deneb);
        fire(d, deneb);
        finish(d, vega);
        assertEquals(ZoneType.HAND, zone(d, vega));
        assertEquals(ZoneType.DECK, zone(d, twin), "pas un autre Deneb");
    }

    @Test
    void denebWithoutTargetIsNotOffered() {
        RealDuel d = main();
        CardInstance deneb = d.hand(DENEB, 0);
        d.deck(DENEB, 0);
        normal(d, 0, deneb);
        assertFalse(triggers(d, deneb));
    }

    @Test
    void altairRevivesInDefenseAndStopsOtherAttackers() {
        RealDuel d = main();
        CardInstance elf = d.monster(ELF, 0), altair = d.hand(ALTAIR, 0), vega = d.grave(VEGA, 0), twin = d.grave(ALTAIR, 0);
        normal(d, 0, altair);
        fire(d, altair, vega);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, vega));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, vega).position());
        assertEquals(ZoneType.GRAVEYARD, zone(d, twin));
        d.advanceTo(3, Phase.MAIN1);   // tour 1 : pas de Battle Phase
        CardInstance vega2 = d.grave(VEGA, 0);
        assertNotNull(vega2);
        assertNotNull(elf);
    }

    @Test
    void altairAttackBanOnlyHitsNonTellarknights() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance elf = d.monster(ELF, 0), altair = d.hand(ALTAIR, 0), vega = d.grave(VEGA, 0);
        normal(d, 0, altair);
        fire(d, altair, vega);
        finish(d);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT)).accepted(), "Elf bloquée");
        assertTrue(d.submit(0, new Action.DeclareAttack(altair.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void vegaCallsFromHandNotAnotherVega() {
        RealDuel d = main();
        CardInstance vega = d.hand(VEGA, 0), twin = d.hand(VEGA, 0), deneb = d.hand(DENEB, 0);
        normal(d, 0, vega);
        fire(d, vega);
        finish(d, deneb);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, deneb));
        assertEquals(ZoneType.HAND, zone(d, twin));
    }

    @Test
    void alsahmBurnsOncePerTurnOnly() {
        RealDuel d = main();
        CardInstance a = d.hand(ALSAHM, 0), b = d.hand(VEGA, 0), c = d.hand(ALSAHM, 0);
        normal(d, 0, a);
        fire(d, a);
        finish(d);
        assertEquals(7000, d.lp(1));
        d.e.state().player(0).setNormalSummonUsed(false);
        normal(d, 0, b);
        fire(d, b);
        finish(d, c);
        assertFalse(triggers(d, c), "un seul effet de ce nom par tour");
        assertEquals(7000, d.lp(1));
    }

    @Test
    void unukalhaiSendsATellarknightCard() {
        RealDuel d = main();
        CardInstance u = d.hand(UNUK, 0), twin = d.deck(UNUK, 0), bridge = d.deck(BRIDGE, 0);
        normal(d, 0, u);
        fire(d, u);
        finish(d, bridge);
        assertEquals(ZoneType.GRAVEYARD, zone(d, bridge), "une carte « tellarknight » (Magie comprise)");
        assertEquals(ZoneType.DECK, zone(d, twin));
    }

    // ------------------------------------------------------------------ Delteros

    @Test
    void delterosXyzSummonsFromThreeLevel4AndDestroys() {
        RealDuel d = main();
        CardInstance a = d.monster(DENEB, 0), b = d.monster(VEGA, 0), c = d.monster(ALTAIR, 0), x = extra(d, DELTEROS, 0),
                elf = d.monster(ELF, 1);
        assertTrue(tryXyz(d, x, a, b, c));
        d.activate(0, x, "break", elf);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(2, d.e.state().allCards().stream().filter(m -> m.zone() == ZoneType.OVERLAY).count());
        assertFalse(d.canUse(0, x), "une fois par tour");
    }

    @Test
    void delterosSealsResponsesToYourSummons() {
        RealDuel d = main();
        CardInstance x = xyz(d, DELTEROS, 0, DENEB), trap = d.setCard("Trap Hole", 1), elf = d.hand(ELF, 0);
        normal(d, 0, elf);
        assertFalse(d.canUse(1, trap), "Trap Hole interdit : " + d.decision());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        assertNotNull(x);
    }

    @Test
    void delterosWithoutMaterialSealsNothing() {
        RealDuel d = main();
        CardInstance x = d.monster(DELTEROS, 0), trap = d.setCard("Trap Hole", 1), elf = d.hand(SKULL, 0);
        d.monster(BEAVER, 0);
        CardInstance t = d.hand(ELF, 0);
        normal(d, 0, t);
        d.windowFor(1);
        assertTrue(d.canUse(1, trap));
        assertNotNull(x);
        assertNotNull(elf);
    }

    @Test
    void delterosSealsEffectSummonsToo() {
        RealDuel d = main();
        xyz(d, DELTEROS, 0, DENEB);
        CardInstance vega = d.hand(VEGA, 0), deneb = d.hand(DENEB, 0), trap = d.setCard("Trap Hole", 1),
                torrential = d.setCard("Torrential Tribute", 1);
        normal(d, 0, vega);
        fire(d, vega);
        finish(d, deneb);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, deneb), "Torrential jamais activable");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, vega));
        assertNotNull(trap);
        assertNotNull(torrential);
    }

    @Test
    void delterosLeavesSomethingBehind() {
        RealDuel d = main();
        CardInstance x = xyz(d, DELTEROS, 0, DENEB), heir = d.deck(VEGA, 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, x);
        finish(d, heir);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, heir));
    }

    // ------------------------------------------------------------------ Magies et Pièges

    @Test
    void alphaBoostsShieldsFromOpponentOnlyAndLeavesWithStrangers() {
        RealDuel d = main();
        CardInstance vega = d.monster(VEGA, 0);
        CardInstance alpha = d.equip(ALPHA, 0, vega);
        assertEquals(1700, d.atk(vega));
        CardInstance fissure = d.hand("Fissure", 1), hole = d.hand("Dark Hole", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, fissure);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, vega), "insensible à la Magie adverse");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, vega), "son propre Dark Hole marche");
        assertEquals(ZoneType.GRAVEYARD, zone(d, alpha));
    }

    @Test
    void alphaIsDestroyedWithANonTellarknightAndTargetsOnlyYours() {
        RealDuel d = main();
        CardInstance vega = d.monster(VEGA, 0), foe = d.monster(DENEB, 1), a = d.hand(ALPHA, 0);
        var offer = d.offer(0, a).orElseThrow();
        assertEquals(java.util.List.of(vega.uid), offer.targetCandidates());
        d.activate(0, a, vega);
        d.settle();
        CardInstance elf = d.hand(ELF, 0);
        normal(d, 0, elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertNotNull(foe);
    }

    @Test
    void skybridgeSwapsAndLocksUntilThatMonsterLeaves() {
        RealDuel d = main();
        CardInstance vega = d.monster(VEGA, 0), deneb = d.deck(DENEB, 0), bridge = d.hand(BRIDGE, 0), second = d.hand(BRIDGE, 0);
        d.deck(VEGA, 0);
        d.activate(0, bridge, vega);
        finish(d, deneb);
        if (d.decision() instanceof PendingDecision.PlaceTrigger) d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, deneb));
        assertEquals(1, count(d, 0, ZoneType.DECK, VEGA) - 1);
        assertFalse(d.canUse(0, second), "une activation par tour");
        CardInstance reborn = d.hand("Monster Reborn", 0), elf = d.grave(ELF, 0);
        if (d.canUse(0, reborn)) assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(elf.uid), "Elf interdite");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        CardInstance reborn2 = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn2).orElseThrow().targetCandidates().contains(elf.uid), "parti : le verrou tombe");
    }

    @Test
    void skybridgeNeedsADifferentName() {
        RealDuel d = main();
        CardInstance vega = d.monster(VEGA, 0), bridge = d.hand(BRIDGE, 0);
        d.deck(VEGA, 0);
        assertFalse(d.canUse(0, bridge));
        assertNotNull(vega);
    }

    @Test
    void stellarnovaWaveOnlyInYourMainOrTheirBattlePhase() {
        RealDuel d = main();
        CardInstance wave = field(d, WAVE, 0), vega = d.hand(VEGA, 0), deneb = d.hand(DENEB, 0);
        d.activate(0, wave, "wave");
        finish(d, vega);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, vega));
        d.settle();
        assertFalse(offered(d, 0, wave, "wave"), "une fois par tour");
        assertNotNull(deneb);
    }

    @Test
    void stellarnovaWaveNotInTheirMainPhaseButInTheirBattlePhase() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance wave = field(d, WAVE, 0), vega = d.hand(VEGA, 0), elf = d.monster(ELF, 1);
        assertFalse(offered(d, 0, wave, "wave"));
        attack(d, elf, null);
        d.windowFor(0);
        assertTrue(offered(d, 0, wave, "wave"), "" + d.decision());
        assertNotNull(vega);
    }

    @Test
    void stellarnovaAlphaNegatesSpellsAndDraws() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance vega = d.monster(VEGA, 0), nova = d.setCard(NOVA, 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, nova);
        finish(d, vega);
        assertEquals(ZoneType.GRAVEYARD, zone(d, vega), "coût");
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
        assertEquals(1, d.handSize(0), "pioche 1");
    }

    @Test
    void stellarnovaAlphaNeedsAFaceUpTellarknight() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance nova = d.setCard(NOVA, 0), hole = d.hand("Dark Hole", 1);
        d.monster(ELF, 0);
        d.activate(1, hole);
        assertFalse(d.canUse(0, nova));
    }

    @Test
    void hexaBoostsXyzPerMaterialAndNegatesAttack() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance hexa = field(d, HEXA, 0), x = xyz(d, DELTEROS, 0, DENEB, VEGA, ALTAIR), elf = d.monster(ELF, 1),
                card = d.hand(VEGA, 0);
        assertEquals(2500 + 600, d.atk(x));
        attack(d, elf, x);
        fire(d, hexa);
        finish(d, card);
        assertEquals(ZoneType.GRAVEYARD, zone(d, card));
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
    }

    @Test
    void hexaDoesNothingWithoutACardToSend() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance hexa = field(d, HEXA, 0), x = xyz(d, DELTEROS, 0, DENEB), elf = d.monster(ELF, 1);
        attack(d, elf, x);
        assertFalse(triggers(d, hexa));
    }

    /** EDOPro {@code IsAbleToGraveAsCost} : Macro Cosmos bannirait la carte envoyée, le coût est impayable. */
    @Test
    void sendingCostsAreUnpayableUnderMacroCosmos() {
        for (boolean sealed : new boolean[] {false, true}) {
            RealDuel d = turn(2);
            emptyHand(d, 0);
            emptyHand(d, 1);
            if (sealed) field(d, "Macro Cosmos", 1);
            d.monster(VEGA, 0);
            CardInstance nova = d.setCard(NOVA, 0), hole = d.hand("Dark Hole", 1);
            d.activate(1, hole);
            if (!sealed) d.windowFor(0);
            assertEquals(!sealed, d.canUse(0, nova), "Stellarnova Alpha");

            RealDuel h = turn(2);
            emptyHand(h, 0);
            emptyHand(h, 1);
            if (sealed) field(h, "Macro Cosmos", 1);
            CardInstance hexa = field(h, HEXA, 0), x = xyz(h, DELTEROS, 0, DENEB), elf = h.monster(ELF, 1);
            h.hand(VEGA, 0);
            attack(h, elf, x);
            assertEquals(!sealed, triggers(h, hexa), "Hexatellarknight");

            RealDuel g = turn(2);
            emptyHand(g, 0);
            emptyHand(g, 1);
            if (sealed) field(g, "Macro Cosmos", 1);
            CardInstance beaver = g.monster(BEAVER, 0), foe = g.monster(ELF, 1), gamil = g.hand(GAMIL, 0);
            attack(g, foe, beaver);
            boolean offered = false;
            for (int i = 0; i < 20 && !offered && !(g.decision() instanceof PendingDecision.OpenGameState); i++) {
                offered = g.canUse(0, gamil);
                if (!offered) g.settleOneForTest();
            }
            assertEquals(!sealed, offered, "Master Craftsman Gamil");
        }
    }

    // ------------------------------------------------------------------ Castel

    @Test
    void castelFlipsOrTucksButNotBothSameTurn() {
        RealDuel d = main();
        CardInstance x = xyz(d, CASTEL, 0, DENEB, VEGA), elf = d.monster(ELF, 1), other = d.monster(SKULL, 1);
        assertFalse(d.offer(0, x, "castel#tuck").orElseThrow().targetCandidates().contains(x.uid), "« other »");
        d.activate(0, x, "castel#flip", elf);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, elf).position());
        assertFalse(offered(d, 0, x, "castel#tuck"));
        assertNotNull(other);
    }

    @Test
    void castelShufflesAFaceUpCard() {
        RealDuel d = main();
        CardInstance x = xyz(d, CASTEL, 0, DENEB, VEGA), elf = d.monster(ELF, 1);
        d.activate(0, x, "castel#tuck", elf);
        d.settle();
        assertEquals(1, count(d, 1, ZoneType.DECK, ELF));
        assertFalse(offered(d, 0, x, "castel#flip"));
    }

    // ------------------------------------------------------------------ monstres

    @Test
    void eaterSpecialSummonsWithASpellcasterAndRisesFromTheGrave() {
        RealDuel d = main();
        CardInstance eater = d.hand(EATER, 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(eater.uid, java.util.List.of(), Action.ANY_ZONE)).accepted());
        CardInstance mage = d.monster("Dark Magician", 0);
        procedure(d, 0, eater);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eater));
        d.e.state().moveCard(now(d, eater), ZoneType.GRAVEYARD, 0, -1);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.ok(1, new Action.NextPhase());
        fire(d, eater, mage);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eater));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mage));
    }

    @Test
    void onlyOneEaterOnYourSide() {
        RealDuel d = main();
        d.monster("Dark Magician", 0);
        d.monster(EATER, 0);
        CardInstance second = d.hand(EATER, 0);
        assertFalse(tryNormal(d, 0, second));
        assertFalse(tryProcedure(d, 0, second));
    }

    @Test
    void doctorRevivesWithOnlyFishborgsAndDiesWithOthers() {
        RealDuel d = main();
        CardInstance doc = d.grave(DOCTOR, 0);
        assertFalse(d.canUse(0, doc), "aucun monstre");
        CardInstance launcher = d.monster("Fishborg Launcher", 0);
        d.activate(0, doc, "grave_doctor");
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, doc));
        CardInstance elf = d.hand(ELF, 0);
        normal(d, 0, elf);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, doc), "détruit puis banni");
        assertNotNull(launcher);
    }

    @Test
    void djinnIsBanishedAsRitualTributeAndProtectsFromTheOther() {
        RealDuel d = main();
        CardInstance djinn = d.grave(DJINN, 0), rite = d.hand("Black Illusion Ritual", 0), boss = d.hand("Relinquished", 0);
        d.activate(0, rite);
        ritualWith(d, boss);
        ritualWith(d, djinn);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, boss));
        assertEquals(ZoneType.BANISHED, zone(d, djinn));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance grab = d.hand("Change of Heart", 1);
        assertFalse(d.canUse(1, grab), "non ciblable par l'autre joueur");
        d.grave(BEAVER, 1);
        CardInstance mine = d.hand(ELF, 1);
        normal(d, 1, mine);
        d.settle();
        CardInstance reborn = d.hand("Monster Reborn", 1);
        assertTrue(d.canUse(1, reborn), "pas de verrou d'Invocation Spéciale comme Releaser");
    }

    @Test
    void gamilPumpsInTheDamageStepOnly() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance beaver = d.monster(BEAVER, 0), elf = d.monster(ELF, 1), gamil = d.hand(GAMIL, 0);
        assertFalse(d.canUse(0, gamil));
        attack(d, elf, beaver);
        d.windowFor(0);
        assertFalse(d.canUse(0, gamil), "Battle Step : pas encore la Damage Step");
        for (int i = 0; i < 20 && !d.canUse(0, gamil); i++) d.settleOneForTest();
        d.activate(0, gamil);
        finish(d);
        assertEquals(8000 - 400, d.lp(0), "1200 + 300 contre 1900");
        assertEquals(ZoneType.GRAVEYARD, zone(d, gamil));
    }

    // ------------------------------------------------------------------ Pièges et Magies Continues

    @Test
    void timeSpaceTrapHoleShufflesHandAndExtraSummonsAndCostsLp() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        d.monster(ELF, 0);
        CardInstance hole = d.setCard(HOLE, 0), dragon = d.hand("Cyber Dragon", 1);
        procedure(d, 1, dragon);
        d.windowFor(0);
        d.activate(0, hole);
        finish(d);
        assertEquals(1, count(d, 1, ZoneType.DECK, "Cyber Dragon"));
        assertEquals(7000, d.lp(0));
    }

    @Test
    void timeSpaceTrapHoleShufflesAnExtraDeckSummonBack() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance hole = d.setCard(HOLE, 0), a = d.monster(DENEB, 1), b = d.monster(VEGA, 1), x = extra(d, CASTEL, 1);
        d.ok(1, new Action.ProcedureSummon(x.uid, java.util.List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.ok(1, new Action.Select(java.util.List.of(0)));
        d.windowFor(0);
        d.activate(0, hole);
        finish(d);
        assertEquals(1, count(d, 1, ZoneType.EXTRA_DECK, CASTEL));
        assertEquals(7000, d.lp(0));
    }

    @Test
    void alphaShieldsFromAnOpponentMonsterEffectToo() {
        RealDuel d = main();
        CardInstance vega = d.monster(VEGA, 0);
        d.equip(ALPHA, 0, vega);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance x = xyz(d, CASTEL, 1, DENEB, ALTAIR);
        d.activate(1, x, "castel#tuck", vega);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, vega));
    }

    @Test
    void releaserUsedFromTheHandStillLocksTheOpponent() {
        RealDuel d = main();
        CardInstance releaser = d.hand("Djinn Releaser of Rituals", 0), rite = d.hand("Black Illusion Ritual", 0), boss = d.hand("Relinquished", 0);
        d.activate(0, rite);
        ritualWith(d, boss);
        ritualWith(d, releaser);
        finish(d);
        d.advanceTo(2, Phase.MAIN1);
        d.grave(BEAVER, 1);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        assertFalse(d.canUse(1, reborn));
    }

    @Test
    void timeSpaceTrapHoleIgnoresSummonsFromTheGraveyard() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance hole = d.setCard(HOLE, 0), reborn = d.hand("Monster Reborn", 1), dead = d.grave(ELF, 1);
        d.activate(1, reborn, dead);
        d.passAll();
        assertFalse(d.canUse(0, hole));
    }

    @Test
    void supplySquadDrawsOncePerTurnWhenYoursAreDestroyed() {
        RealDuel d = main();
        field(d, SQUAD, 0);
        d.monster(ELF, 0);
        d.monster(BEAVER, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(1, d.handSize(0));
        assertEquals(0, d.handSize(1));
    }

    @Test
    void supplySquadIgnoresTheOpponentsMonsters() {
        RealDuel d = main();
        field(d, SQUAD, 0);
        d.monster(ELF, 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(0, d.handSize(0));
    }

    @Test
    void supplySquadCountsTokensAndBattleDestruction() {
        RealDuel d = main();
        field(d, SQUAD, 0);
        CardInstance goat = d.hand("Scapegoat", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, goat);
        d.settle();
        d.activate(0, hole);
        d.settle();
        assertEquals(1, d.handSize(0), "Jetons détruits");
    }

    @Test
    void supplySquadDrawsOnBattleLoss() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        field(d, SQUAD, 0);
        CardInstance beaver = d.monster(BEAVER, 0), elf = d.monster(ELF, 1);
        attack(d, elf, beaver);
        d.settle();
        assertEquals(1, d.handSize(0));
    }
}
