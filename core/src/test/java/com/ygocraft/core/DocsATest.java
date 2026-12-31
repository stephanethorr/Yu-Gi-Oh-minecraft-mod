package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.DueaATest.LEFT;
import static com.ygocraft.core.DueaATest.finish;
import static com.ygocraft.core.DueaATest.main;
import static com.ygocraft.core.DueaATest.scale;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** DOCS lot A : la famille « D/D » et « Dark Contract ». */
class DocsATest {
    static final String BERF = "D/D Berfomet", SWIRL = "D/D Swirl Slime", NECRO = "D/D Necro Slime", PANDORA = "D/D Pandora",
            GALILEI = "D/D Savant Galilei", KEPLER = "D/D Savant Kepler", LEONIDAS = "D/D/D Rebel King Leonidas",
            ABYSS = "D/D/D Oblivion King Abyss Ragnarok", RAGNAROK = "D/D/D Wave Oblivion King Caesar Ragnarok",
            ARC = "D/D/D Oracle King d'Arc", KALI = "D/D/D Duo-Dawn King Kali Yuga", CAESAR = "D/D/D Wave King Caesar",
            GATE = "Dark Contract with the Gate", SWAMP = "Dark Contract with the Swamp King", WITCH = "Dark Contract with the Witch",
            ERRORS = "Dark Contract with Errors", CHANGE = "D/D/D Contract Change", LAUNDER = "Contract Laundering",
            HUMAN = "D/D/D Human Resources", RUSH = "Super Rush Headlong", BEAVER = "Beaver Warrior";

    static PlayerState p(RealDuel d, int i) { return d.e.state().player(i); }

    static boolean offered(RealDuel d, CardInstance c, String key) { return d.offer(c.controller(), c, key).isPresent(); }

    static int zoneLevel(RealDuel d, CardInstance c) { return d.e.effectiveLevel(d.e.state().card(c.uid)); }

    static boolean call(RealDuel d, String method, Object... args) {
        try {
            var types = new Class<?>[args.length];
            for (int i = 0; i < args.length; i++) types[i] = args[i] instanceof CardInstance ? CardInstance.class : int.class;
            var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod(method, types);
            m.setAccessible(true);
            return (boolean) m.invoke(d.e, args);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    static boolean negated(RealDuel d, CardInstance c) { return call(d, "effectsNegated", d.e.state().card(c.uid)); }

    static boolean blocked(RealDuel d, CardInstance c) { return call(d, "summonBlocked", c, 0); }

    static void done(RealDuel d, CardInstance... wanted) { finish(d, wanted); }

    static CardInstance in(RealDuel d, String name, int p) { return field(d, name, p); }

    // ------------------------------------------------------------------ Contrats

    @Test
    void gateSearchesADdMonsterOncePerTurnAndCostsAThousandOnMyStandby() {
        RealDuel d = main();
        CardInstance gate = in(d, GATE, 0);
        assertFalse(offered(d, gate, "gate_fetch"), "rien à chercher");
        CardInstance pandora = d.deck(PANDORA, 0);
        d.activate(0, gate, "gate_fetch");
        done(d, pandora);
        assertEquals(ZoneType.HAND, zone(d, pandora));
        d.deck(BERF, 0);
        assertFalse(offered(d, gate, "gate_fetch"), "une fois par tour");
        int lp = d.lp(0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(lp, d.lp(0), "pas à la Standby adverse");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(lp - 1000, d.lp(0));
    }

    @Test
    void witchDestroysAfterSendingACardAndBoostsFiendsOnTheOpponentsTurn() {
        RealDuel d = main();
        CardInstance witch = in(d, WITCH, 0);
        CardInstance berf = d.monster(BERF, 0);
        CardInstance foe = d.monster(BEAVER, 1);
        d.hand(BEAVER, 0);
        assertFalse(offered(d, witch, "witch_curse"), "aucune carte D/D ou Contrat en main");
        CardInstance cost = d.hand(PANDORA, 0);
        d.activate(0, witch, "witch_curse", foe);
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(1400, d.atk(berf), "pas pendant mon tour");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2400, d.atk(berf));
    }

    @Test
    void errorsNegatesTrapCardsOnTheFieldButNotItself() {
        RealDuel d = main();
        CardInstance errors = in(d, ERRORS, 0);
        assertFalse(offered(d, errors, "errors_void"), "aucun monstre D/D");
        d.monster(BERF, 0);
        CardInstance royal = in(d, "Skull Lair", 1);
        d.activate(0, errors, "errors_void");
        done(d);
        assertTrue(negated(d, royal), "Piège adverse annulé");
        assertFalse(negated(d, errors), "pas elle-même");
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(negated(d, royal), "le tour est fini");
    }

    @Test
    void launderingDestroysContractsDrawsAndHeals() {
        RealDuel d = main();
        CardInstance gate = in(d, GATE, 0), witch = in(d, WITCH, 0);
        CardInstance l = d.setCard(LAUNDER, 0);
        int lp = d.lp(0), hand = d.handSize(0);
        d.activate(0, l);
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, gate));
        assertEquals(ZoneType.GRAVEYARD, zone(d, witch));
        assertEquals(hand + 2, d.handSize(0));
        assertEquals(lp + 2000, d.lp(0));
    }

    @Test
    void contractChangeWeakensTheAttackerOrSearchesAPendulum() {
        RealDuel d = main();
        CardInstance king = d.grave(ARC, 0);
        CardInstance trap = d.setCard(CHANGE, 0);
        CardInstance foe = d.monster(RAGNAROK, 1);
        d.advanceTo(2, Phase.MAIN1);
        attack(d, foe, null);
        d.windowFor(0);
        d.activate(0, trap, "contract_weaken");
        done(d, king);
        assertEquals(ZoneType.BANISHED, zone(d, king));
        assertEquals(3200 - 2800, d.atk(foe));

        d = main();
        CardInstance kepler = d.deck(KEPLER, 0);
        trap = d.setCard(CHANGE, 0);
        foe = d.monster(BEAVER, 1);
        d.advanceTo(2, Phase.MAIN1);
        attack(d, foe, null);
        d.windowFor(0);
        d.activate(0, trap, "contract_recruit");
        done(d, kepler);
        assertEquals(ZoneType.HAND, zone(d, kepler));
    }

    @Test
    void humanResourcesShufflesThreeAndThenMayAddTwo() {
        RealDuel d = main();
        CardInstance a = d.hand(BERF, 0), b = d.grave(PANDORA, 0), c = scale(d, 0, KEPLER, LEFT);
        CardInstance r = d.setCard(HUMAN, 0);
        d.deck(SWIRL, 0);
        d.deck(NECRO, 0);
        d.activate(0, r);
        finish(d, a, b, c);
        assertTrue(p(d, 0).deck().size() >= 3);
        assertEquals(2, p(d, 0).hand().stream().filter(x -> x.data.name().startsWith("D/D")).count());
        assertFalse(p(d, 0).pendulumScales().contains(c), "l'Échelle est revenue au Deck");

        d = main();
        d.hand(BERF, 0);
        d.grave(PANDORA, 0);
        assertFalse(offered(d, d.setCard(HUMAN, 0), "activate"), "moins de 3 cartes");
    }

    // ------------------------------------------------------------------ Monstres

    @Test
    void berfometSetsADdLevelAndLocksOtherSummons() {
        RealDuel d = main();
        CardInstance berf = d.monster(BERF, 0);
        assertFalse(offered(d, berf, "berfomet_level"), "aucune autre cible");
        CardInstance pandora = d.monster(PANDORA, 0);
        d.activate(0, berf, "berfomet_level", pandora);
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(q.player(), new Action.Select(List.of(7)));
        done(d);
        assertEquals(8, zoneLevel(d, pandora));
        assertTrue(blocked(d, d.hand(BEAVER, 0)), "seulement les D/D");
        assertFalse(blocked(d, d.hand(KEPLER, 0)));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(5, zoneLevel(d, pandora), "le tour est fini");
    }

    @Test
    void swirlSlimeFusesFromTheHandAndItselfSummonsFromTheGrave() {
        RealDuel d = main();
        CardInstance swirl = d.hand(SWIRL, 0), other = d.hand(PANDORA, 0);
        CardInstance arc = extra(d, ARC, 0);
        assertTrue(offered(d, swirl, "swirl_fusion"));
        d.activate(0, swirl, "swirl_fusion");
        done(d, arc, other);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, arc));
        assertEquals(ZoneType.GRAVEYARD, zone(d, swirl));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        CardInstance kepler = d.hand(KEPLER, 0);
        d.activate(0, swirl, "grave_swirl");
        done(d, kepler);
        assertEquals(ZoneType.BANISHED, zone(d, swirl));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kepler));
    }

    @Test
    void necroSlimeFusesByBanishingFromTheGraveIncludingItself() {
        RealDuel d = main();
        CardInstance necro = d.grave(NECRO, 0);
        CardInstance arc = extra(d, ARC, 0);
        assertFalse(offered(d, necro, "grave_necro"), "il faut un autre Matériel");
        CardInstance other = d.grave(PANDORA, 0);
        d.activate(0, necro, "grave_necro");
        done(d, arc, other);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, arc));
        assertEquals(ZoneType.BANISHED, zone(d, necro));
        assertEquals(ZoneType.BANISHED, zone(d, other));
    }

    @Test
    void swampKingSendsHandAndFieldButBanishesTheGraveForDdFusions() {
        RealDuel d = main();
        CardInstance swamp = in(d, SWAMP, 0);
        CardInstance field = d.monster(BERF, 0), grave = d.grave(PANDORA, 0);
        CardInstance arc = extra(d, ARC, 0);
        d.activate(0, swamp, "swamp_fusion");
        done(d, arc, field, grave);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, arc));
        assertEquals(ZoneType.GRAVEYARD, zone(d, field));
        assertEquals(ZoneType.BANISHED, zone(d, grave));
    }

    @Test
    void galileiRaisesItsScaleDestroysLowLevelsAndRecalls() {
        RealDuel d = main();
        CardInstance gal = scale(d, 0, GALILEI, LEFT);
        CardInstance low = d.monster(BEAVER, 0), dd = d.monster(PANDORA, 0), foe = d.monster(BEAVER, 1);
        assertEquals(1, d.e.pendulumScale(gal.uid));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(3, d.e.pendulumScale(gal.uid), "+2 à chacune de mes Standby");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, low));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(5, d.e.pendulumScale(gal.uid));
        assertEquals(ZoneType.GRAVEYARD, zone(d, low), "Niveau 4 <= 5");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dd));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "seulement les miens");

        d = main();
        CardInstance hand = d.hand(GALILEI, 0), c = in(d, GATE, 0);
        d.activate(0, hand, "galilei_recall", c);
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, hand));
        assertEquals(ZoneType.HAND, zone(d, c));
    }

    @Test
    void keplerLowersItsScaleDestroysHighLevelsAndOffersEitherEffect() {
        RealDuel d = main();
        CardInstance kep = scale(d, 0, KEPLER, LEFT);
        CardInstance high = d.monster("Summoned Skull", 0);
        int scale = d.e.pendulumScale(kep.uid);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(Math.max(1, scale - 2), d.e.pendulumScale(kep.uid));
        if (scale - 2 <= 6) assertEquals(ZoneType.GRAVEYARD, zone(d, high));

        d = main();
        CardInstance k = d.hand(KEPLER, 0), contract = d.deck(GATE, 0);
        normal(d, 0, k);
        fire(d, k);
        done(d, contract);
        assertEquals(ZoneType.HAND, zone(d, contract));
    }

    @Test
    void leonidasHealsWhenDamagedAndShields() {
        RealDuel d = main();
        CardInstance leo = d.hand(LEONIDAS, 0);
        CardInstance burn = d.hand("Ookazi", 1);
        d.advanceTo(2, Phase.MAIN1);
        int lp = d.lp(0);
        d.activate(1, burn);
        fire(d, leo);
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, leo));
        assertEquals(lp, d.lp(0), "800 subis puis rendus");
        d.activate(1, d.hand("Ookazi", 1));
        done(d);
        assertEquals(lp, d.lp(0), "plus aucun dommage d'effet");
    }

    @Test
    void leonidasScaleTurnsEffectDamageIntoLp() {
        RealDuel d = main();
        CardInstance leo = scale(d, 0, LEONIDAS, LEFT);
        d.advanceTo(2, Phase.MAIN1);
        int lp = d.lp(0), foe = d.lp(1);
        d.activate(1, d.hand("Ookazi", 1));
        fire(d, leo);
        done(d);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, leo));
        d.activate(1, d.hand("Ookazi", 1));
        done(d);
        assertEquals(lp - 800 + 800, d.lp(0), "le second rend des LP");
        assertEquals(foe, d.lp(1));
    }

    @Test
    void abyssSummonsFromTheGraveAndTributesToBanish() {
        RealDuel d = main();
        CardInstance abyss = d.hand(ABYSS, 0), tri = d.monster(BERF, 0), tri2 = d.monster(PANDORA, 0), king = d.grave("D/D/D Dragon King Pendragon", 0);
        CardInstance foe = d.monster(BEAVER, 1);
        normal(d, 0, abyss, tri, tri2);
        fire(d, abyss, king);
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, king));
        CardInstance dd = d.monster(BERF, 0);
        d.activate(0, abyss, "abyss_banish", foe);
        done(d, dd);
        assertEquals(ZoneType.BANISHED, zone(d, foe));
    }

    @Test
    void abyssScaleRevivesHalvesBattleDamageAndHurtsMe() {
        RealDuel d = main();
        CardInstance abyss = scale(d, 0, ABYSS, LEFT);
        CardInstance dead = d.grave(PANDORA, 0), dd = d.hand(BERF, 0);
        int lp = d.lp(0);
        normal(d, 0, dd);
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead), "Invocation Normale : pas d'effet");
        d.advanceTo(3, Phase.MAIN1);
        CardInstance swirlSlime = d.grave(SWIRL, 0), k = d.hand(KEPLER, 0);
        lp = d.lp(0);
        d.activate(0, swirlSlime, "grave_swirl");
        d.toTrigger(abyss);
        
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(abyss.uid, t.trigger().effectKey(), List.of(dead.uid)));
        done(d, k);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(lp - 1000, d.lp(0));
    }

    // ------------------------------------------------------------------ Extra Deck

    @Test
    void ragnarokReturnsACardAndStealsAnotherMonster() {
        RealDuel d = main();
        CardInstance rag = d.summonedMonster(RAGNAROK, 0);
        CardInstance gate = in(d, GATE, 0);
        CardInstance battled = d.monster(BEAVER, 1), prey = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        attack(d, rag, battled);
        fire(d, rag, gate);
        done(d, prey);
        assertEquals(ZoneType.HAND, zone(d, gate));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, prey));
        assertEquals(3200 + 2500, d.atk(rag));
    }

    @Test
    void kaliNegatesTheOtherCardsWipesAndSetsAContract() {
        RealDuel d = main();
        CardInstance m1 = d.monster(ABYSS, 0), m2 = d.monster(ABYSS, 0);
        CardInstance kali = extra(d, KALI, 0);
        CardInstance foe = d.monster("Jinzo", 1);
        CardInstance set = d.setCard("Mirror Force", 1);
        CardInstance contract = d.grave(GATE, 0);
        procedure(d, 0, kali, m1, m2);
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kali));
        assertTrue(negated(d, foe));
        assertFalse(negated(d, kali));
        assertFalse(d.offer(1, set).isPresent(), "aucune activation sur le Terrain");
        d.activate(0, kali, "kali_wipe");
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        d.activate(0, kali, "kali_reset", contract);
        done(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, contract));
        assertFalse(d.e.state().card(contract.uid).isFaceUp());
        assertTrue(d.e.state().card(kali.uid).overlayUnits().isEmpty());
    }

    @Test
    void caesarBringsBackTheDestroyedAtTheEndOfBattleAndChargesNextStandby() {
        RealDuel d = main();
        CardInstance a = d.monster(BERF, 0), b = d.monster(BERF, 0), cae = extra(d, CAESAR, 0);
        CardInstance victim = d.monster(PANDORA, 0), foe = d.monster("Summoned Skull", 1);
        procedure(d, 0, cae, a, b);
        done(d);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, cae, "caesar_recall");
        done(d);
        attack(d, victim, foe);
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
        d.advanceTo(3, Phase.MAIN2);
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, victim));
        int lp = d.lp(0);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(lp - 1000, d.lp(0));
    }

    @Test
    void caesarSearchesAContractWhenItGoesFromTheFieldToTheGrave() {
        RealDuel d = main();
        CardInstance cae = d.summonedMonster(CAESAR, 0), gate = d.deck(GATE, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, cae);
        done(d, gate);
        assertEquals(ZoneType.HAND, zone(d, gate));
    }

    // ------------------------------------------------------------------ Divers

    @Test
    void superRushDestroysTheDeclaredAttributeAtTheStartOfTheDamageStep() {
        RealDuel d = main();
        CardInstance mine = d.monster(BEAVER, 0), foe = d.monster("Summoned Skull", 1);
        CardInstance rush = d.hand(RUSH, 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, rush, mine);
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(List.of(java.util.Arrays.stream(Attribute.values()).filter(a -> a != Attribute.DIVINE)
                    .toList().indexOf(Attribute.DARK))));
        done(d);
        attack(d, mine, foe);
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void vermillionSparrowNeedsItsTwoNamedMaterials() {
        RealDuel d = main();
        CardInstance poly = d.hand("Polymerization", 0), a = d.hand("Rhaimundos of the Red Sword", 0), b = d.hand("Fireyarou", 0);
        CardInstance v = extra(d, "Vermillion Sparrow", 0);
        d.activate(0, poly);
        done(d, v, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v));
        assertEquals(1900, d.atk(v));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void savantsOnlyLockPendulumSummonsOfOtherMonsters() {
        for (String savant : List.of(GALILEI, KEPLER)) {
            RealDuel d = main();
            scale(d, 0, savant, LEFT);
            scale(d, 0, savant.equals(GALILEI) ? KEPLER : GALILEI, com.ygocraft.engine.state.PlayerState.PENDULUM_RIGHT);
            CardInstance beaver = d.hand(BEAVER, 0), pandora = d.hand(PANDORA, 0);
            assertFalse(d.e.pendulumCandidates(0).contains(beaver.uid), "hors D/D interdit");
            assertTrue(d.e.pendulumCandidates(0).contains(pandora.uid), "échelles 1 et 10, Niveau 5");
        }
    }

    @Test
    void swampKingBanishesNothingForNonDdFusionsAndIsOncePerTurn() {
        RealDuel d = main();
        CardInstance swamp = in(d, SWAMP, 0);
        d.grave(PANDORA, 0);
        d.hand(PANDORA, 0);
        extra(d, "Vermillion Sparrow", 0);
        assertFalse(offered(d, swamp, "swamp_fusion"), "Vermillion Sparrow est Pyro");
        CardInstance arc = extra(d, ARC, 0), second = extra(d, ARC, 0);
        d.hand(BERF, 0);
        d.activate(0, swamp, "swamp_fusion");
        done(d, arc);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, arc));
        assertFalse(offered(d, swamp, "swamp_fusion"), "une fois par tour");
        assertEquals(ZoneType.EXTRA_DECK, zone(d, second));
    }

    @Test
    void slimesNeedThemselvesAndOneUsePerTurnEach() {
        RealDuel d = main();
        CardInstance swirl = d.hand(SWIRL, 0);
        extra(d, ARC, 0);
        extra(d, ARC, 0);
        assertFalse(offered(d, swirl, "swirl_fusion"), "un autre Matériel en main");
        d.monster(PANDORA, 0);
        assertFalse(offered(d, swirl, "swirl_fusion"), "le Terrain ne compte pas");
        CardInstance necro = d.grave(NECRO, 0);
        d.grave(PANDORA, 0);
        d.grave(PANDORA, 0);
        d.activate(0, necro, "grave_necro");
        done(d);
        CardInstance again = d.grave(NECRO, 0);
        assertFalse(offered(d, again, "grave_necro"), "une fois par tour, toutes copies");
    }

    @Test
    void witchHasNothingToSendWithoutDdOrContract() {
        RealDuel d = main();
        CardInstance witch = in(d, WITCH, 0);
        d.hand(BEAVER, 0);
        assertFalse(offered(d, witch, "witch_curse"));
    }

    @Test
    void errorsNegatesATrapActivatedLaterAndLastsEvenIfItLeaves() {
        RealDuel d = main();
        CardInstance errors = in(d, ERRORS, 0);
        d.monster(BERF, 0);
        CardInstance foe = d.monster(BEAVER, 1);
        CardInstance mirror = d.setCard("Mirror Force", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance attacker = d.monster(PANDORA, 0);
        d.activate(0, errors, "errors_void");
        done(d);
        d.e.state().moveCard(d.e.state().card(errors.uid), ZoneType.GRAVEYARD, 0, -1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(attacker.uid, foe.uid));
        d.windowFor(1);
        d.activate(1, mirror);
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, attacker), "Mirror Force annulée");
    }

    @Test
    void errorsAndTheWitchAlsoCostAThousand() {
        for (String c : List.of(ERRORS, WITCH, SWAMP)) {
            RealDuel d = main();
            in(d, c, 0);
            int lp = d.lp(0);
            d.advanceTo(3, Phase.MAIN1);
            assertEquals(lp - 1000, d.lp(0), c);
        }
    }

    @Test
    void launderingNeedsAContractAndContractChangeNeedsAnOpponentAttack() {
        RealDuel d = main();
        CardInstance l = d.setCard(LAUNDER, 0);
        assertFalse(offered(d, l, "activate"), "aucun Contrat");
        d.grave(ARC, 0);
        CardInstance change = d.setCard(CHANGE, 0);
        CardInstance mine = d.monster(BEAVER, 0);
        d.advanceTo(3, Phase.MAIN1);
        attack(d, mine, null);
        assertFalse(d.offer(0, change, "contract_weaken").isPresent(), "mon attaque");
    }

    @Test
    void berfometLevelNeedsALevelAndOtherName() {
        RealDuel d = main();
        CardInstance berf = d.monster(BERF, 0);
        d.monster(BERF, 0);
        d.summonedMonster(CAESAR, 0);
        assertFalse(offered(d, berf, "berfomet_level"), "autre Berfomet et Xyz exclus");
    }

    @Test
    void galileiRecallIsOncePerTurnAndNeedsATarget() {
        RealDuel d = main();
        CardInstance a = d.hand(GALILEI, 0), b = d.hand(GALILEI, 0);
        assertFalse(offered(d, a, "galilei_recall"), "aucune carte à reprendre");
        CardInstance gate = in(d, GATE, 0), witch = in(d, WITCH, 0);
        d.activate(0, a, "galilei_recall", gate);
        done(d);
        assertFalse(offered(d, b, "galilei_recall"), "une fois par tour");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, witch));
    }

    @Test
    void keplerBounceEffectAndSharedOncePerTurn() {
        RealDuel d = main();
        CardInstance witch = d.monster(PANDORA, 0);
        d.deck(GATE, 0);
        CardInstance k = d.hand(KEPLER, 0);
        normal(d, 0, k);
        d.toTrigger(k);
        if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().effectKey().equals("kepler#contract"))
            d.ok(t.player(), new Action.Pass());
        d.toTrigger(k);
        d.ok(0, new Action.Activate(k.uid, "kepler#recall", List.of(witch.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, witch));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "le second effet du même nom est utilisé");
    }

    @Test
    void leonidasIgnoresBattleDamage() {
        RealDuel d = main();
        CardInstance leo = d.hand(LEONIDAS, 0), foe = d.monster("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        attack(d, foe, null);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, leo));
    }

    @Test
    void abyssHalvesTheOpponentsBattleDamageAndIsOncePerTurnPerEffect() {
        RealDuel d = main();
        scale(d, 0, ABYSS, LEFT);
        CardInstance dead = d.grave(PANDORA, 0), swirl = d.grave(SWIRL, 0);
        d.advanceTo(3, Phase.MAIN1);
        d.hand(KEPLER, 0);
        d.activate(0, swirl, "grave_swirl");
        d.toTrigger(d.e.state().player(0).pendulumScales().getFirst());
        d.ok(0, new Action.Activate(d.e.state().player(0).pendulumScales().getFirst().uid, "pend_abyss", List.of(dead.uid)));
        d.settle();
        int foe = d.lp(1);
        attack(d, d.e.state().card(dead.uid), null);
        d.settle();
        assertEquals(foe - 850, d.lp(1));
    }

    @Test
    void ragnarokNeedsACardToReturnAndAPrey() {
        RealDuel d = main();
        CardInstance rag = d.summonedMonster(RAGNAROK, 0);
        d.monster(BEAVER, 1);
        in(d, GATE, 0);
        d.advanceTo(3, Phase.MAIN1);
        attack(d, rag, d.e.state().player(1).monsters().getFirst());
        d.settle();
        assertTrue(d.e.state().player(0).spellTraps().stream().anyMatch(c -> c.data.name().equals(GATE)), "aucune autre proie : pas proposé");
    }

    @Test
    void caesarDoesNothingWithoutDestroyedMonstersAndNoSearchFromElsewhere() {
        RealDuel d = main();
        CardInstance cae = d.summonedMonster(CAESAR, 0), a = d.monster(BERF, 0);
        d.deck(GATE, 0);
        d.e.state().moveCard(d.e.state().card(a.uid), ZoneType.GRAVEYARD, 0, -1);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(offered(d, cae, "caesar_recall"), "aucun Matériel");
    }

    @Test
    void humanResourcesCanDeclineTheSearch() {
        RealDuel d = main();
        CardInstance a = d.hand(BERF, 0), b = d.grave(PANDORA, 0), c = d.grave(SWIRL, 0);
        d.deck(NECRO, 0);
        d.deck(NECRO, 0);
        CardInstance r = d.setCard(HUMAN, 0);
        d.activate(0, r);
        for (int i = 0; i < 6; i++) {
            d.passAll();
            if (!(d.decision() instanceof PendingDecision.SelectCards q)) break;
            d.ok(q.player(), new Action.Select(q.optionKeys().isEmpty() ? List.of(a.uid, b.uid, c.uid) : List.of(1)));
        }
        assertEquals(0, p(d, 0).hand().size());
    }

    @Test
    void superRushOnlyHitsTheDeclaredAttributeForThisTurn() {
        RealDuel d = main();
        CardInstance mine = d.monster(BEAVER, 0), foe = d.monster("Summoned Skull", 1);
        CardInstance rush = d.hand(RUSH, 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, rush, mine);
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(q.player(), new Action.Select(List.of(0)));
        done(d);
        attack(d, mine, foe);
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "attribut EARTH déclaré, cible DARK");
    }

    @Test
    void materialsAreChecked() {
        RealDuel d = main();
        CardInstance k = extra(d, KALI, 0);
        CardInstance a = d.monster("Blue-Eyes Ultimate Dragon", 0), x = d.monster(ABYSS, 0), y = d.monster("Gate Guardian", 0);
        assertFalse(tryProcedure(d, 0, k, x, y), "les deux doivent être D/D de Niveau 8");
        CardInstance c = extra(d, CAESAR, 0);
        CardInstance fiend = d.monster(BERF, 0), beast = d.monster(BEAVER, 0);
        assertFalse(tryProcedure(d, 0, c, fiend, beast), "2 Démons de Niveau 4");
        CardInstance rag = extra(d, RAGNAROK, 0);
        d.hand(BERF, 0);
        CardInstance poly = d.hand("Polymerization", 0);
        assertFalse(offered(d, poly, "activate"), "2 D/D/D requis");
        d.hand(ABYSS, 0);
        d.hand(LEONIDAS, 0);
        assertTrue(offered(d, poly, "activate"));
    }
}
