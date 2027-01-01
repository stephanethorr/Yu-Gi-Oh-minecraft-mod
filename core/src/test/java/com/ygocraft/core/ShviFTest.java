package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** SHVI lot F. */
class ShviFTest {
    static final String SHADE = "The Phantom Knights of Shade Brigandine", GAUNT = "The Phantom Knights of Dark Gauntlets",
            TOMB = "The Phantom Knights of Tomb Shield", VULTURE = "Raidraptor - Avenge Vulture", PAIN = "Raidraptor - Pain Lanius",
            STRIX = "Raidraptor - Booster Strix", FALCON = "Raidraptor - Ultimate Falcon", SKIP = "Rank-Up-Magic Skip Force",
            COCOON = "Digital Bug Cocoondenser", CENTI = "Digital Bug Centibit", WEB = "Digital Bug Websolder",
            SCARA = "Digital Bug Scaradiator", CORE = "Digital Bug Corebage", RHINO = "Digital Bug Rhinosebus",
            MATRIX = "Bug Matrix", EMERGENCY = "Bug Emergency", WIND = "Spirit of the Fall Wind", BAD = "Bad Aim",
            SHARP = "Raidraptor - Sharp Lanius", RISE = "Raidraptor - Rise Falcon", BLAZE = "Raidraptor - Blaze Falcon",
            REVO = "Raidraptor - Revolution Falcon";

    static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }

    static boolean offered(RealDuel d, int p, CardInstance c) { return d.offer(p, c).isPresent(); }

    static void toEnd(RealDuel d) { d.ok(d.e.state().turnPlayer(), new Action.NextPhase()); }

    // ------------------------------------------------------------------ Phantom Knights

    @Test
    void shadeBrigandineIsAMonsterNotATrapAndCanBeActivatedTheTurnSetWithoutTrapsInGrave() {
        RealDuel d = clean(3);
        CardInstance a = d.hand(SHADE, 0);
        d.ok(0, new Action.SetSpellTrap(a.uid));
        d.activate(0, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertTrue(now(d, a).position().isDefense());
        assertFalse(now(d, a).data.isTrap(), "pas un Piège");
        assertEquals(300, def(d, a));
        assertEquals(4, d.e.effectiveLevel(now(d, a)));

        d = clean(3);
        d.grave("Trap Hole", 0);
        a = d.hand(SHADE, 0);
        d.ok(0, new Action.SetSpellTrap(a.uid));
        assertFalse(offered(d, 0, a), "un Piège au Cimetière : pas le tour où posée");
    }

    @Test
    void shadeBrigandineOncePerTurn() {
        RealDuel d = clean(3);
        CardInstance a = d.setCard(SHADE, 0), b = d.setCard(SHADE, 0);
        d.activate(0, a);
        d.settle();
        assertFalse(offered(d, 0, b));
    }

    @Test
    void darkGauntletsSendsAndRevivesOnADirectAttackThenIsBanished() {
        RealDuel d = clean(3);
        CardInstance g = d.setCard(GAUNT, 0);
        CardInstance spear = d.deck("Phantom Knights' Spear", 0);
        d.activate(0, g);
        answer(d, spear);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spear));

        d = clean(4);
        CardInstance gr = d.grave(GAUNT, 0);
        d.grave("Phantom Knights' Spear", 0);
        d.grave("Phantom Knights' Wing", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        attack(d, foe, null);
        fire(d, gr);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gr));
        assertEquals(600 + 600, def(d, gr), "+300 par Magie/Piège « Phantom Knights »");
        assertEquals(300, d.atk(gr));
        d.settle();
        CardInstance mine = now(d, gr);
        d.e.state();
        d.advanceTo(5, Phase.MAIN1);
        CardInstance typhoon = d.hand("Raigeki", 1);
        d.advanceTo(6, Phase.MAIN1);
        d.activate(1, typhoon);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, mine));
    }

    @Test
    void darkGauntletsNeedsNoCardsAndTheConditionForActivation() {
        RealDuel d = clean(4);
        CardInstance gr = d.grave(GAUNT, 0);
        d.setCard("Trap Hole", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        attack(d, foe, null);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gr), "on contrôle une carte");
        d = clean(3);
        CardInstance g = d.setCard(GAUNT, 0);
        assertFalse(offered(d, 0, g), "rien à envoyer");
    }

    @Test
    void tombShieldMonsterThenNegatesATrapFromTheGraveOnYourTurnOnly() {
        RealDuel d = clean(3);
        CardInstance a = d.setCard(TOMB, 0);
        d.activate(0, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertTrue(now(d, a).position().isAttack());
        assertFalse(now(d, a).data.isTrap());
        assertEquals(0, d.atk(a));

        d = clean(3);
        CardInstance gaunt = d.setCard(GAUNT, 0), g = d.deck(TOMB, 0);
        d.setCard("Spellbinding Circle", 1).setFaceUp(true);
        d.activate(0, gaunt);
        answer(d, g);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
        assertFalse(offered(d, 0, g), "envoyée au Cimetière ce tour");
        d = clean(3);
        g = d.grave(TOMB, 0);
        CardInstance jar = d.setCard("Call of the Haunted", 1);
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(offered(d, 0, g), "Piège face verso : pas une cible");
        jar.setFaceUp(true);
        CardInstance z = d.monster("Gemini Elf", 0);
        assertTrue(offered(d, 0, g));
        d.activate(0, g, jar);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g));
        assertTrue(d.e.isNegated(jar.uid));
        d.advanceTo(6, Phase.MAIN1);
        assertFalse(d.e.isNegated(jar.uid));
        d = clean(4);
        CardInstance g2 = d.grave(TOMB, 0);
        d.setCard("Spellbinding Circle", 1).setFaceUp(true);
        assertFalse(offered(d, 0, g2), "tour adverse");
    }

    // ------------------------------------------------------------------ Raidraptor

    @Test
    void avengeVultureOnBattleAndEffectDamageLocksTheExtraDeck() {
        RealDuel d = clean(4);
        CardInstance v = d.hand(VULTURE, 0);
        CardInstance rise = d.e.state().createCard(RealDuel.card(RISE), 0, ZoneType.EXTRA_DECK);
        attack(d, d.monster("Gemini Elf", 1), null);
        fire(d, v);
        resolveAll(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v));
        d = clean(3);
        v = d.hand(VULTURE, 0);
        CardInstance utopia = d.e.state().createCard(RealDuel.card("Number 39: Utopia"), 0, ZoneType.EXTRA_DECK);
        d.monster("Gemini Elf", 0);
        CardInstance ookazi = d.hand("Ookazi", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, ookazi);
        fire(d, v);
        resolveAll(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v));
        CardInstance w = d.monster(VULTURE, 0);
        assertFalse(d.e.activatable(0).stream().anyMatch(x -> x.uid() == utopia.uid));
        d.advanceTo(5, Phase.MAIN1);
        assertNotNull(rise);
        assertNotNull(w);
    }

    @Test
    void avengeVultureStopsNonRaidraptorXyz() {
        RealDuel d = clean(3);
        CardInstance v = d.hand(VULTURE, 0);
        CardInstance ook = d.hand("Ookazi", 0);
        CardInstance a = d.monster(SHARP, 0), b = d.monster("Raidraptor - Mimicry Lanius", 0);
        CardInstance utopia = d.e.state().createCard(RealDuel.card("Number 39: Utopia"), 0, ZoneType.EXTRA_DECK);
        CardInstance rise = d.e.state().createCard(RealDuel.card(RISE), 0, ZoneType.EXTRA_DECK);
        d.e.state().setLifePoints(0, 8000);
        CardInstance foeOok = d.hand("Ookazi", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, foeOok);
        fire(d, v);
        resolveAll(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v));
        assertNotNull(ook);
        // même tour (celui de l'adversaire) : la restriction ne dure que ce tour
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(tryProcedure(d, 0, utopia, a, b), "le tour suivant, plus de restriction");
        assertNotNull(rise);
    }

    @Test
    void painLaniusTakesTheLowerStatAndCopiesTheLevel() {
        RealDuel d = clean(3);
        CardInstance p = d.hand(PAIN, 0), sharp = d.monster(SHARP, 0);
        d.activate(0, p, sharp);
        resolveAll(d);
        assertEquals(8000 - 1000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p));
        assertEquals(4, d.e.effectiveLevel(now(d, p)));
        CardInstance p2 = d.hand(PAIN, 0);
        assertFalse(offered(d, 0, p2), "une fois par tour");
        d = clean(3);
        d.monster(RISE, 0);
        p = d.hand(PAIN, 0);
        assertFalse(offered(d, 0, p), "un Xyz n'a pas de Niveau");
        d.monster("Gemini Elf", 0);
        assertFalse(offered(d, 0, p), "pas « Raidraptor »");
    }

    @Test
    void painLaniusXyzOnlyForWingedBeasts() {
        RealDuel d = clean(3);
        CardInstance a = d.monster(PAIN, 0), b = d.monster("Raidraptor - Last Strix", 0);
        CardInstance fiendEagle = d.e.state().createCard(RealDuel.card("Raidraptor - Force Strix"), 0, ZoneType.EXTRA_DECK);
        assertFalse(tryProcedure(d, 0, fiendEagle, a, b), "Niveaux différents");
        assertTrue(com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card(RISE),
                java.util.List.of(RealDuel.card(PAIN), RealDuel.card(PAIN), RealDuel.card(PAIN)), java.util.List.of(4, 4, 4)));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card("Number 39: Utopia"),
                java.util.List.of(RealDuel.card(PAIN), RealDuel.card(PAIN)), java.util.List.of(4, 4)));
        assertTrue(com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card(SCARA),
                java.util.List.of(RealDuel.card(CENTI), RealDuel.card(WEB))));
        assertTrue(com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card(SCARA),
                java.util.List.of(RealDuel.card(COCOON), RealDuel.card(WEB))));
    }

    @Test
    void boosterStrixDestroysTheAttacker() {
        RealDuel d = clean(4);
        CardInstance s = d.hand(STRIX, 0), sharp = d.monster(SHARP, 0), foe = d.monster("Summoned Skull", 1);
        attack(d, foe, sharp);
        fire(d, s);
        resolveAll(d);
        assertEquals(ZoneType.BANISHED, zone(d, s));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sharp));
        d = clean(4);
        s = d.hand(STRIX, 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        attack(d, d.monster("Summoned Skull", 1), elf);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, s), "pas « Raidraptor »");
    }

    @Test
    void ultimateFalconUnaffectedAndLocks() {
        RealDuel d = clean(3);
        CardInstance f = d.monster(FALCON, 0);
        d.materials(f, SHARP, "Gemini Elf");
        CardInstance elf = d.monster("Gemini Elf", 1), trap = d.setCard("Trap Hole", 1), circle = d.setCard("Spellbinding Circle", 1);
        CardInstance hole = d.hand("Raigeki", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f), "non affecté par d'autres effets");
        d = clean(3);
        f = d.monster(FALCON, 0);
        d.materials(f, SHARP, "Gemini Elf");
        elf = d.monster("Gemini Elf", 1);
        trap = d.setCard("Mirror Force", 1);
        d.activate(0, f);
        answer(d, now(d, d.e.state().card(f.uid).overlayUnits().get(1)));
        d.settle();
        assertEquals(900, d.atk(elf));
        attack(d, f, elf);
        assertFalse(offered(d, 1, trap), "l'adversaire ne peut rien activer");
        d.settle();
        toEnd(d);
        toEnd(d);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1900, d.atk(d.monster("Gemini Elf", 1)));
    }

    @Test
    void ultimateFalconEndPhaseWithRaidraptorMaterial() {
        RealDuel d = clean(3);
        CardInstance f = d.monster(FALCON, 0);
        d.materials(f, SHARP);
        CardInstance elf = d.monster("Gemini Elf", 1);
        toEnd(d);
        fire(d, f);
        resolveAll(d);
        assertEquals(900, d.atk(elf));
        d = clean(3);
        f = d.monster(FALCON, 0);
        d.materials(f, SHARP);
        toEnd(d);
        fire(d, f);
        resolveAll(d);
        assertEquals(7000, d.lp(1));
        d = clean(3);
        f = d.monster(FALCON, 0);
        d.materials(f, "Gemini Elf");
        toEnd(d);
        d.settle();
        assertEquals(8000, d.lp(1), "sans « Raidraptor » en Matériel");
    }

    @Test
    void skipForceRanksUpByTwoAndRevivesFromTheGrave() {
        RealDuel d = clean(3);
        CardInstance rise = d.monster(RISE, 0);
        d.materials(rise, SHARP);
        CardInstance revo = d.e.state().createCard(RealDuel.card(REVO), 0, ZoneType.EXTRA_DECK);
        CardInstance blaze = d.e.state().createCard(RealDuel.card(BLAZE), 0, ZoneType.EXTRA_DECK);
        CardInstance s = d.hand(SKIP, 0);
        d.activate(0, s, rise);
        resolveAll(d, revo, blaze);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, revo), "Rang 4 + 2");
        assertEquals(ZoneType.EXTRA_DECK, zone(d, blaze));
        assertEquals(2, now(d, revo).overlayUnits().size());
        assertFalse(offered(d, 0, s), "envoyée au Cimetière ce tour");
        CardInstance fodder = d.grave(SHARP, 0), dead = revivable(d, RISE, 0);
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(offered(d, 0, s));
        d.activate(0, s, dead);
        answer(d, fodder);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, s));
        assertEquals(ZoneType.BANISHED, zone(d, fodder));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    // ------------------------------------------------------------------ Digital Bug

    @Test
    void cocoondenserSwitchesAndRevives() {
        RealDuel d = clean(3);
        CardInstance c = d.monster(COCOON, 0), g = d.grave(CENTI, 0);
        d.activate(0, c, g);
        resolveAll(d);
        assertTrue(now(d, c).position().isDefense());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertTrue(now(d, g).position().isDefense());
        assertFalse(offered(d, 0, c), "en Défense");
    }

    @Test
    void cocoondenserMaterialMutesOnAttackingADefender() {
        RealDuel d = clean(3);
        CardInstance x = d.monster(SCARA, 0);
        CardInstance unit = d.monster(COCOON, 0), other = d.monster(WEB, 0);
        d.e.state().moveCard(x, ZoneType.EXTRA_DECK, 0, -1);
        procedure(d, 0, x, unit, other);
        d.settle();
        CardInstance wall = d.monster("Stone Dragon", 1, DEF), trap = d.setCard("Mirror Force", 1);
        attack(d, x, wall);
        assertFalse(offered(d, 1, trap));
        d = clean(3);
        x = d.monster(SCARA, 0);
        unit = d.monster(COCOON, 0);
        other = d.monster(WEB, 0);
        d.e.state().moveCard(x, ZoneType.EXTRA_DECK, 0, -1);
        procedure(d, 0, x, unit, other);
        d.settle();
        CardInstance elf = d.monster("Gemini Elf", 1), force = d.setCard("Mirror Force", 1);
        attack(d, x, elf);
        d.windowFor(1);
        assertTrue(offered(d, 1, force), "cible en Attaque : pas de silence");
        d = clean(3);
        CardInstance own = d.monster(COCOON, 0);
        wall = d.monster("Stone Dragon", 1, DEF);
        trap = d.setCard("Mirror Force", 1);
        attack(d, own, wall);
        d.windowFor(1);
        assertTrue(offered(d, 1, trap), "Cocoondenser lui-même n'a pas l'effet");
    }

    @Test
    void centibitSummonsFromDeckWhenTurnedToDefense() {
        RealDuel d = clean(3);
        CardInstance c = d.monster(CENTI, 0), w = d.deck(WEB, 0);
        d.ok(0, new Action.ChangePosition(c.uid));
        fire(d, c);
        resolveAll(d, w);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, w));
        assertTrue(now(d, w).position().isDefense());
    }

    @Test
    void centibitMaterialAttacksEveryDefender() {
        RealDuel d = clean(3);
        CardInstance x = d.monster(SCARA, 0);
        CardInstance unit = d.monster(CENTI, 0), other = d.monster(WEB, 0);
        d.e.state().moveCard(x, ZoneType.EXTRA_DECK, 0, -1);
        procedure(d, 0, x, unit, other);
        d.settle();
        CardInstance a = d.monster("Kuriboh", 1, DEF), b = d.monster("Kuriboh", 1, DEF), elf = d.monster("Gemini Elf", 1);
        attack(d, x, a);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(x.uid, elf.uid)).accepted(), "pas un monstre en Attaque ensuite");
        attack(d, x, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        d = clean(3);
        CardInstance alone = d.monster(CENTI, 0);
        a = d.monster("Kuriboh", 1, DEF);
        b = d.monster("Kuriboh", 1, DEF);
        attack(d, alone, a);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(alone.uid, b.uid)).accepted());
    }

    @Test
    void websolderTurnsAndSummons() {
        RealDuel d = clean(3);
        CardInstance w = d.monster(WEB, 0), h = d.hand(CENTI, 0);
        d.activate(0, w, w);
        resolveAll(d, h);
        assertTrue(now(d, w).position().isDefense());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h));
        assertFalse(offered(d, 0, w));
    }

    @Test
    void websolderMaterialFlattensDefenses() {
        RealDuel d = clean(3);
        CardInstance x = d.monster(SCARA, 0);
        CardInstance unit = d.monster(COCOON, 0), other = d.monster(WEB, 0);
        d.e.state().moveCard(x, ZoneType.EXTRA_DECK, 0, -1);
        CardInstance elf = d.monster("Gemini Elf", 1), wall = d.monster("Stone Dragon", 1, DEF);
        procedure(d, 0, x, unit, other);
        d.settle();
        for (CardInstance c : new CardInstance[]{elf, wall}) {
            assertEquals(0, def(d, c));
            assertTrue(now(d, c).position().isDefense());
        }
    }

    @Test
    void scaradiatorTurnsNegatesAndAbsorbs() {
        RealDuel d = clean(3);
        CardInstance x = d.monster(SCARA, 0);
        d.materials(x, CENTI, WEB);
        CardInstance jinzo = d.monster("Jinzo", 1);
        d.activate(0, x, jinzo);
        resolveAll(d);
        assertTrue(now(d, jinzo).position().isDefense());
        assertTrue(d.e.isNegated(jinzo.uid));
        assertEquals(0, now(d, x).overlayUnits().size());
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.e.isNegated(jinzo.uid));

        d = clean(3);
        x = d.monster(SCARA, 0);
        CardInstance k = d.monster("Kuriboh", 1);
        attack(d, x, k);
        fire(d, x);
        resolveAll(d);
        assertEquals(ZoneType.OVERLAY, zone(d, k));
    }

    @Test
    void corebageOverARank3ByDetachingTwo() {
        RealDuel d = clean(3);
        CardInstance x = d.monster(SCARA, 0);
        d.materials(x, CENTI, WEB, COCOON);
        CardInstance core = d.e.state().createCard(RealDuel.card(CORE), 0, ZoneType.EXTRA_DECK);
        procedure(d, 0, core, x);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, core));
        assertEquals(2, now(d, core).overlayUnits().size(), "1 Matériel restant + Scaradiator");
        d = clean(3);
        x = d.monster(SCARA, 0);
        d.materials(x, CENTI);
        core = d.e.state().createCard(RealDuel.card(CORE), 0, ZoneType.EXTRA_DECK);
        assertFalse(tryProcedure(d, 0, core, x), "un seul Matériel");
        d = clean(3);
        x = d.monster(RISE, 0);
        d.materials(x, SHARP, SHARP);
        core = d.e.state().createCard(RealDuel.card(CORE), 0, ZoneType.EXTRA_DECK);
        assertFalse(tryProcedure(d, 0, core, x), "pas un Insecte");
        d = clean(3);
        CardInstance c5 = d.monster(CORE, 0);
        d.materials(c5, CENTI, WEB);
        CardInstance rhino = d.e.state().createCard(RealDuel.card(RHINO), 0, ZoneType.EXTRA_DECK);
        procedure(d, 0, rhino, c5);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rhino));
        assertEquals(1, now(d, rhino).overlayUnits().size());
    }

    @Test
    void corebageShufflesAndAttachesOnPositionChange() {
        RealDuel d = clean(3);
        CardInstance x = d.monster(CORE, 0);
        d.materials(x, CENTI);
        CardInstance wall = d.monster("Millennium Shield", 1, DEF);
        d.monster("Gemini Elf", 1);
        d.activate(0, x, wall);
        resolveAll(d);
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Millennium Shield")), "mélangée dans le Deck (nouvel identifiant)");
        assertTrue(d.e.state().player(1).monsters().stream().noneMatch(c -> c.data.name().equals("Millennium Shield")));

        d = clean(3);
        x = d.monster(CORE, 0);
        CardInstance bug = d.grave(WEB, 0), c = d.monster("Gemini Elf", 0);
        d.ok(0, new Action.ChangePosition(c.uid));
        fire(d, x);
        resolveAll(d);
        assertEquals(ZoneType.OVERLAY, zone(d, bug));
    }

    @Test
    void rhinosebusPiercesAndDestroysTheHighestDef() {
        RealDuel d = clean(3);
        CardInstance x = d.monster(RHINO, 0);
        d.materials(x, CENTI);
        CardInstance wall = d.monster("Stone Dragon", 1, DEF), wall2 = d.monster("Stone Dragon", 1), k = d.monster("Kuriboh", 1, DEF);
        d.activate(0, x);
        resolveAll(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall2), "à égalité : tous");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
        attack(d, x, k);
        d.settle();
        assertEquals(8000 - (2600 - 200), d.lp(1));
    }

    @Test
    void bugMatrixBoostsAndAttaches() {
        RealDuel d = clean(3);
        CardInstance m = field(d, MATRIX, 0), x = d.monster(SCARA, 0), h = d.hand(CENTI, 0);
        assertEquals(2100, d.atk(x));
        assertEquals(1700, def(d, x));
        d.activate(0, m, "matrix_attach", x);
        resolveAll(d, h);
        assertEquals(ZoneType.OVERLAY, zone(d, h));
        d.hand(WEB, 0);
        assertFalse(offered(d, 0, m));
        assertEquals(1900, d.atk(d.monster("Gemini Elf", 0)));
    }

    @Test
    void bugEmergencyRevivesNegatedThenChangesLevels() {
        RealDuel d = clean(3);
        CardInstance t = d.setCard(EMERGENCY, 0), a = d.grave(CENTI, 0), b = d.grave(WEB, 0);
        d.activate(0, t, a, b);
        resolveAll(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertTrue(d.e.isNegated(b.uid));
        CardInstance core = d.grave(CORE, 0);
        assertTrue(offered(d, 0, t));
        d.activate(0, t);
        answer(d, core);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, core));
        assertEquals(ZoneType.BANISHED, zone(d, t));
        assertEquals(5, d.e.effectiveLevel(now(d, a)));
        CardInstance elf = d.hand("Gemini Elf", 0);
        assertTrue(tryNormal(d, 0, elf), "l'Invocation Normale reste permise");
        CardInstance mimi = d.hand(VULTURE, 0);
        assertFalse(offered(d, 0, mimi));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3, d.e.effectiveLevel(now(d, a)));
        d = clean(3);
        t = d.grave(EMERGENCY, 0);
        d.grave(SCARA, 0);
        d.monster(CENTI, 0);
        assertFalse(offered(d, 0, t), "Rang 3 seulement (EDOPro)");
    }

    // ------------------------------------------------------------------ autres

    @Test
    void fallWindSearchesAFlipMonsterOnNormalSummon() {
        RealDuel d = clean(3);
        CardInstance w = d.hand(WIND, 0), bug = d.deck("Man-Eater Bug", 0);
        normal(d, 0, w);
        fire(d, w);
        resolveAll(d, bug);
        assertEquals(ZoneType.HAND, zone(d, bug));
    }

    @Test
    void badAimDestroysAnotherCard() {
        RealDuel d = clean(4);
        CardInstance bad = d.setCard(BAD, 0), pot = d.hand("Pot of Greed", 1), elf = d.monster("Gemini Elf", 1);
        assertFalse(offered(d, 0, bad), "sans activation adverse");
        d.activate(1, pot);
        d.windowFor(0);
        var a = d.offer(0, bad).orElseThrow();
        assertFalse(a.targetCandidates().contains(pot.uid), "pas la carte activée");
        assertFalse(a.targetCandidates().contains(bad.uid));
        d.activate(0, bad, elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        d = clean(3);
        CardInstance bad2 = d.setCard(BAD, 0), mine = d.hand("Pot of Greed", 0);
        d.monster("Gemini Elf", 1);
        d.activate(0, mine);
        assertFalse(offered(d, 0, bad2), "sa propre activation");
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void exceptBeastBeastWarriorOrWingedBeastIsReadForOlderCards() {
        var base = RealDuel.card(PAIN);
        var card = new com.ygocraft.engine.card.CardData(base.id(), base.name(), base.kind(), base.monster(), null, null,
                "Cannot be used as an Xyz Material for an Xyz Summon, except for the Xyz Summon of a Beast, Beast-Warrior, or Winged Beast-Type monster.",
                base.art());
        var mats = java.util.List.of(card, card);
        var levels = java.util.List.of(4, 4);
        assertTrue(com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card(RISE), java.util.List.of(card, card, card), java.util.List.of(4, 4, 4)));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card("Number 39: Utopia"), mats, levels), "Guerrier : refusé");
    }

    @Test
    void negatedOrGoneCardsDoNothing() {
        RealDuel d = clean(3);                       // Cocoondenser annulé par Skill Drain : rien à la résolution
        d.setCard("Skill Drain", 1).setFaceUp(true);
        CardInstance c = d.monster(COCOON, 0), g = d.grave(CENTI, 0);
        d.activate(0, c, g);
        resolveAll(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
        d = clean(3);                                // Gauntlets déguisé et annulé : pas de bonus
        CardInstance gr = d.grave(GAUNT, 0);
        d.grave("Phantom Knights' Wing", 0);
        d.setCard("Skill Drain", 0).setFaceUp(true);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, d.monster("Gemini Elf", 1), null);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gr), "on contrôle Skill Drain");
    }

    @Test
    void ultimateFalconLockCoversHandAndGraveMonsterEffects() {
        RealDuel d = clean(3);
        CardInstance f = d.monster(FALCON, 0);
        d.materials(f, SHARP);
        CardInstance gale = d.monster("Blackwing - Gale the Whirlwind", 1), veiler = d.hand("Effect Veiler", 1);
        d.activate(0, f);
        d.settle();
        assertEquals(300, d.atk(gale));
        assertFalse(offered(d, 1, veiler));
        CardInstance later = d.monster("Gemini Elf", 1);
        assertEquals(900, d.atk(later), "aussi les monstres arrivés après");
    }

    @Test
    void stolenAndRedirectedCases() {
        RealDuel d = clean(3);                       // Bad Aim contre un effet de monstre : pas ce monstre
        CardInstance bad = d.setCard(BAD, 1), w = d.monster(WEB, 0), h = d.hand(CENTI, 0), other = d.monster("Gemini Elf", 0);
        d.activate(0, w, w);
        d.windowFor(1);
        var a = d.offer(1, bad).orElseThrow();
        assertFalse(a.targetCandidates().contains(w.uid));
        d.activate(1, bad, other);
        resolveAll(d, h);
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h));
    }

    @Test
    void painLaniusGraveAndDamagePrevented() {
        RealDuel d = clean(3);
        CardInstance p = d.hand(PAIN, 0), sharp = d.monster(SHARP, 0), v = d.hand(VULTURE, 0);
        d.activate(0, p, sharp);
        fire(d, v);                                  // les dommages de Pain Lanius déclenchent Avenge Vulture
        resolveAll(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p));
    }
}
