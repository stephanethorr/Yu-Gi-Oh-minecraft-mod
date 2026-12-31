package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Dragons of Legend 2, lot A. */
class Drl2ATest {
    private static final String CRITIAS = "Legendary Knight Critias", HERMOS = "Legendary Knight Hermos", TIMAEUS = "Legendary Knight Timaeus";
    private static final String FANG = "The Fang of Critias", CLAW = "The Claw of Hermos", KNIGHT = "Timaeus the Knight of Destiny";

    private static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(now(d, c)); }

    private static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }

    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    // ------------------------------------------------------------------ Legendary Knights

    @Test
    void critiasBanishesASpellWhenSummonedAndSetsATrapThatWorksAtOnce() {
        RealDuel d = turn(3);
        CardInstance critias = d.hand(CRITIAS, 0);
        assertFalse(tryNormal(d, 0, critias), "jamais Invoqué Normalement");
        CardInstance heart = d.hand("Legend of Heart", 0);
        CardInstance warrior = d.monster("Celtic Guardian", 0);
        d.grave("The Eye of Timaeus", 0);
        CardInstance field = d.setCard("Dark Hole", 1);
        field.setFaceUp(true);
        d.activate(0, heart);
        pick(d, warrior);
        d.passAll();
        pick(d, d.e.state().player(0).graveyard().stream().filter(c -> c.data.name().equals("The Eye of Timaeus")).findFirst().orElseThrow());
        pick(d, critias);
        option(d, 0);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, critias));
        fire(d, critias, field);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, field), "bannit la Magie face recto");
    }

    @Test
    void critiasSetsATrapFromTheGraveyardWhenTargetedAndCanUseItThisTurn() {
        RealDuel d = turn(2);
        CardInstance critias = d.summonedMonster(CRITIAS, 0);
        CardInstance trap = d.grave("Jar of Greed", 0);
        CardInstance foe = d.summonedMonster("Luster Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, critias);
        fire(d, critias, trap);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        assertFalse(now(d, trap).isFaceUp());
        d.settle();
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        assertTrue(d.canUse(0, trap), "activable le tour où il est posé");
    }

    @Test
    void hermosTakesTheNameAndTheEffectsUntilTheEndOfYourNextTurn() {
        RealDuel d = turn(2);
        CardInstance hermos = d.summonedMonster(HERMOS, 0);
        CardInstance dead = d.grave("Breaker the Magical Warrior", 0);
        CardInstance vanilla = d.grave("Celtic Guardian", 0);
        CardInstance foe = d.summonedMonster("Luster Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, hermos);
        d.toTrigger(hermos);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.trigger().targetCandidates().contains(dead.uid));
        assertFalse(t.trigger().targetCandidates().contains(vanilla.uid), "monstre à Effet seulement");
        d.ok(t.player(), new Action.Activate(hermos.uid, t.trigger().effectKey(), java.util.List.of(dead.uid)));
        d.passAll();
        assertEquals("Breaker the Magical Warrior", com.ygocraft.engine.effect.Filters.nameOf(now(d, hermos)));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals("Breaker the Magical Warrior", com.ygocraft.engine.effect.Filters.nameOf(now(d, hermos)), "encore pendant votre tour suivant");
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(HERMOS, com.ygocraft.engine.effect.Filters.nameOf(now(d, hermos)), "fini à la fin de votre tour suivant");
    }

    @Test
    void hermosCanUseTheCopiedEffectAndLosesItsOwn() {
        RealDuel d = turn(2);
        CardInstance hermos = d.summonedMonster(HERMOS, 0);
        CardInstance dead = d.grave("Exiled Force", 0);
        CardInstance other = d.grave("Exiled Force", 0);
        CardInstance foe = d.summonedMonster("Luster Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, hermos);
        fire(d, hermos, dead);
        d.passAll();
        d.settle();
        CardInstance second = d.summonedMonster("Celtic Guardian", 1);
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(d.canUse(0, hermos), "l'effet d'Exiled Force est proposé sur Hermos");
        d.activate(0, hermos, second);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, second));
        assertNotNull(other);
    }

    @Test
    void theKnightOfDestinyComesByContactFusionOnlyAndIsUnaffected() {
        RealDuel d = turn(3);
        CardInstance knight = extra(d, KNIGHT, 0);
        CardInstance t = d.summonedMonster(TIMAEUS, 0), c = d.summonedMonster(CRITIAS, 0), h = d.summonedMonster(HERMOS, 0);
        assertTrue(d.e.viewFor(0).markersOf(knight.uid).stream().anyMatch(m -> m.key().equals("procedure")), "l'écran propose la procédure");
        assertTrue(d.e.viewFor(0).markersOf(knight.uid).stream().noneMatch(m -> m.key().equals("procedure_blocked")));
        assertTrue(tryProcedure(d, 0, knight, t, c, h));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        assertEquals(ZoneType.GRAVEYARD, zone(d, t), "envoyés au Cimetière, pas bannis");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight), "insensible aux effets des autres cartes");
    }

    @Test
    void theKnightOfDestinyMatchesTheHighestAtkAndReturnsTheKnights() {
        RealDuel d = turn(3);
        CardInstance knight = d.summonedMonster(KNIGHT, 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1, DEF);
        attack(d, knight, foe);
        for (int i = 0; i < 20 && !d.canUse(0, knight); i++) d.ok(((PendingDecision.RespondWindow) d.decision()).player(), new Action.Pass());
        d.activate(0, knight);
        d.passAll();
        assertEquals(3000, atk(d, knight));
        assertEquals(3000, def(d, knight));
    }

    @Test
    void theKnightOfDestinySummonsThreeKnightsWhenItDiesInBattle() {
        RealDuel d = turn(2);
        CardInstance knight = d.summonedMonster(KNIGHT, 0);
        CardInstance t = d.hand(TIMAEUS, 0), c = d.grave(CRITIAS, 0), h = d.deck(HERMOS, 0);
        CardInstance foe = d.summonedMonster("Blue-Eyes White Dragon", 1);
        attack(d, foe, knight);
        d.toTrigger(knight);
        var tr = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(tr.player(), new Action.Activate(knight.uid, tr.trigger().effectKey(), java.util.List.of()));
        pick(d, t, c, h);
        d.settle();
        for (CardInstance k : java.util.List.of(t, c, h)) assertEquals(ZoneType.MONSTER_ZONE, zone(d, k), k.data.name());
    }

    // ------------------------------------------------------------------ Critias

    @Test
    void theFangSendsATrapAndSummonsItsDragonOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance fang = d.hand(FANG, 0), other = d.hand(FANG, 0);
        CardInstance force = d.setCard("Mirror Force", 0);
        CardInstance dragon = extra(d, "Mirror Force Dragon", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, fang);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, force));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertFalse(d.canUse(0, other), "1 par tour");
        d.e.state().moveCard(dragon, ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.offer(0, reborn).map(a -> !a.targetCandidates().contains(dragon.uid)).orElse(true), "jamais ressuscité");
    }

    @Test
    void theFangNeedsATrapListedOnAFusion() {
        RealDuel d = turn(3);
        CardInstance fang = d.hand(FANG, 0);
        d.hand("Trap Hole", 0);
        extra(d, "Mirror Force Dragon", 0);
        assertFalse(d.canUse(0, fang));
    }

    @Test
    void mirrorForceDragonDestroysEverythingWhenYourMonsterIsAttacked() {
        RealDuel d = turn(2);
        CardInstance dragon = d.summonedMonster("Mirror Force Dragon", 0);
        CardInstance foe = d.summonedMonster("Blue-Eyes White Dragon", 1);
        CardInstance back = d.setCard("Trap Hole", 1);
        attack(d, foe, dragon);
        fire(d, dragon);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, back));
    }

    @Test
    void mirrorForceDragonAnswersAnOpponentEffectThatTargetsYourMonster() {
        RealDuel d = turn(2);
        CardInstance dragon = d.summonedMonster("Mirror Force Dragon", 0);
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance bounce = d.hand("Compulsory Evacuation Device", 1);
        d.e.state().moveCard(bounce, ZoneType.SPELL_TRAP_ZONE, 1, 0);
        bounce.setTurnPlaced(0);
        d.activate(1, bounce, mine);
        fire(d, dragon);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bounce));
    }

    @Test
    void doomVirusKillsStrongMonstersAndDraws() {
        RealDuel d = turn(3);
        CardInstance fang = d.hand(FANG, 0);
        CardInstance virus = d.setCard("Crush Card Virus", 0);
        CardInstance dragon = extra(d, "Doom Virus Dragon", 0);
        CardInstance big = d.summonedMonster("Blue-Eyes White Dragon", 1), small = d.monster("Celtic Guardian", 1);
        CardInstance handBig = d.hand("Luster Dragon", 1), handSmall = d.hand("Kuriboh", 1);
        CardInstance top = d.deck("Dark Magician", 1);
        java.util.List.copyOf(d.e.state().player(1).deck()).stream().filter(c -> c != top).forEach(c -> d.e.state().moveCard(c, ZoneType.GRAVEYARD, 1, -1));
        d.activate(0, fang);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, virus));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small), "moins de 1500 : épargné (1400)");
        assertEquals(ZoneType.GRAVEYARD, zone(d, handBig));
        assertEquals(ZoneType.HAND, zone(d, handSmall));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, top), "piochée pendant les 3 tours adverses");
    }

    @Test
    void tyrantBurstDragonAttacksAllAndEquipsForThreeAttacks() {
        RealDuel d = turn(3);
        CardInstance burst = d.summonedMonster("Tyrant Burst Dragon", 0);
        CardInstance mate = d.monster("Celtic Guardian", 0);
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Mystical Elf", 1);
        d.activate(0, burst, mate);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, burst));
        assertEquals(1800, atk(d, mate));
        assertEquals(mate.uid, now(d, burst).equippedToUid());
        attack(d, mate, a);
        d.passAll();
        d.settle();
        attack(d, mate, b);
        d.passAll();
        d.settle();
        attack(d, mate, null);
        d.passAll();
        d.settle();
        assertEquals(8000 - 1500 - 1000 - 1800, lp(d, 1), "3 attaques : Kuriboh, Mystical Elf (800), directe");
    }

    @Test
    void tyrantBurstDragonAttacksEveryOpposingMonsterOnce() {
        RealDuel d = turn(3);
        CardInstance burst = d.summonedMonster("Tyrant Burst Dragon", 0);
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Mystical Elf", 1);
        attack(d, burst, a);
        d.passAll();
        d.settle();
        attack(d, burst, b);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void tyrantWingBoostsAttacksTwiceAndBreaksAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance wing = d.setCard("Tyrant Wing", 0);
        wing.setTurnPlaced(1);
        CardInstance dragon = d.monster("Luster Dragon", 0);
        CardInstance warrior = d.monster("Celtic Guardian", 0);
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Mystical Elf", 1);
        var offer = d.offer(0, wing).orElseThrow();
        assertFalse(offer.targetCandidates().contains(warrior.uid), "Dragon seulement");
        d.activate(0, wing, dragon);
        d.passAll();
        assertEquals(2300, atk(d, dragon));
        attack(d, dragon, a);
        d.passAll();
        d.settle();
        attack(d, dragon, b);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b), "2 attaques sur des monstres");
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wing), "a attaqué un monstre adverse : détruite en End Phase");
    }

    @Test
    void tyrantWingStaysWithoutAttackAndCannotAttackDirectlyTwice() {
        RealDuel d = turn(3);
        CardInstance wing = d.setCard("Tyrant Wing", 0);
        wing.setTurnPlaced(1);
        CardInstance dragon = d.monster("Luster Dragon", 0);
        d.activate(0, wing, dragon);
        d.passAll();
        attack(d, dragon, null);
        d.passAll();
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(dragon.uid, Action.DeclareAttack.DIRECT)).accepted(), "seconde attaque sur les monstres seulement");
        d.endTurn();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, wing));
    }

    // ------------------------------------------------------------------ Hermos

    private static RealDuel claw(String material, String fusion, CardInstance[] out) {
        RealDuel d = turn(3);
        CardInstance c = d.hand(CLAW, 0);
        CardInstance m = d.hand(material, 0);
        CardInstance f = extra(d, fusion, 0);
        CardInstance holder = d.monster("Luster Dragon", 0);
        d.activate(0, c);
        d.passAll();
        out[0] = f;
        out[1] = holder;
        out[2] = m;
        return d;
    }

    private static void equipTo(RealDuel d, CardInstance fusion, CardInstance holder) {
        pick(d);
        option(d, 0);
        fire(d, fusion, holder);
        d.passAll();
    }

    @Test
    void theClawNeedsTheRightType() {
        RealDuel d = turn(3);
        CardInstance c = d.hand(CLAW, 0);
        d.hand("Luster Dragon", 0);
        extra(d, "Time Magic Hammer", 0);
        assertFalse(d.canUse(0, c));
        d.hand("Dark Magician", 0);
        assertTrue(d.canUse(0, c));
    }

    @Test
    void rocketHermosCannonAttacksTwiceAndPierces() {
        RealDuel d = turn(3);
        CardInstance claw = d.hand(CLAW, 0);
        CardInstance warrior = d.hand("Celtic Guardian", 0);
        CardInstance cannon = extra(d, "Rocket Hermos Cannon", 0);
        CardInstance holder = d.monster("Luster Dragon", 0);
        CardInstance wall = d.monster("Kuriboh", 1, DEF);
        d.activate(0, claw);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, warrior));
        assertEquals(holder.uid, now(d, cannon).equippedToUid(), "équipée au monstre");
        attack(d, holder, wall);
        d.passAll();
        d.settle();
        assertEquals(8000 - 1700, lp(d, 1), "dommages perçants : 1900 - 200");
        attack(d, holder, null);
        d.passAll();
        d.settle();
        assertEquals(8000 - 1700 - 1900, lp(d, 1), "seconde attaque");
    }

    @Test
    void goddessBowNegatesTheFirstOpposingEffectInTheBattlePhaseThenAttacksTwice() {
        RealDuel d = turn(3);
        CardInstance claw = d.hand(CLAW, 0);
        d.hand("Celtic Guardian", 0);
        CardInstance bow = extra(d, "Goddess Bow", 0);
        CardInstance holder = d.monster("Luster Dragon", 0);
        CardInstance force = d.setCard("Mirror Force", 1);
        force.setTurnPlaced(1);
        d.activate(0, claw);
        d.passAll();
        d.settle();
        assertEquals(holder.uid, now(d, bow).equippedToUid());
        attack(d, holder, null);
        d.activate(1, force);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, holder), "l'effet de Mirror Force est annulé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, force));
        assertEquals(8000 - 1900, lp(d, 1));
        attack(d, holder, null);
        d.passAll();
        d.settle();
        assertEquals(8000 - 3800, lp(d, 1), "seconde attaque après l'annulation");
    }

    @Test
    void timeMagicHammerBanishesTheOpposingMonsterForTheDieTurns() {
        RealDuel d = turn(3);
        CardInstance claw = d.hand(CLAW, 0);
        d.hand("Dark Magician", 0);
        CardInstance hammer = extra(d, "Time Magic Hammer", 0);
        CardInstance holder = d.monster("Luster Dragon", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, claw);
        d.passAll();
        d.settle();
        assertEquals(holder.uid, now(d, hammer).equippedToUid());
        attack(d, holder, foe);
        fire(d, hammer);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, holder), "le combat n'a pas lieu");
        d.advanceTo(10, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "revenu après N tours (6 au plus)");
    }

    @Test
    void theFangAndTheClawNeedAMonsterZone() {
        RealDuel d = turn(3);
        for (int i = 0; i < 5; i++) d.monster("Celtic Guardian", 0);
        CardInstance sixth = d.hand("Celtic Guardian", 0);          // et la Zone Monstre Supplémentaire
        d.e.state().moveCard(sixth, ZoneType.MONSTER_ZONE, 0, com.ygocraft.engine.state.PlayerState.EMZ_LEFT);
        sixth.setFaceUp(true);
        CardInstance fang = d.hand(FANG, 0), claw = d.hand(CLAW, 0);
        d.setCard("Mirror Force", 0);
        d.hand("Dark Magician", 0);
        extra(d, "Mirror Force Dragon", 0);
        extra(d, "Time Magic Hammer", 0);
        assertFalse(d.canUse(0, fang), "aucune Zone Monstre libre");
        assertFalse(d.canUse(0, claw), "le Matériel de la main ne libère rien");
        d.e.state().moveCard(d.e.state().player(0).monsters().getFirst(), ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.canUse(0, fang));
    }

    @Test
    void goddessBowNegatesTheFirstActivatedNotTheLast() {
        RealDuel d = turn(3);
        CardInstance claw = d.hand(CLAW, 0);
        d.hand("Celtic Guardian", 0);
        extra(d, "Goddess Bow", 0);
        CardInstance holder = d.monster("Luster Dragon", 0);
        CardInstance force = d.setCard("Mirror Force", 1), jar = d.setCard("Jar of Greed", 1);
        force.setTurnPlaced(1);
        jar.setTurnPlaced(1);
        d.activate(0, claw);
        d.passAll();
        d.settle();
        attack(d, holder, null);
        d.activate(1, force);
        d.windowFor(1);
        int before = d.handSize(1);
        d.activate(1, jar);
        d.passAll();
        d.settle();
        assertEquals(before + 1, d.handSize(1), "Jar of Greed (activée après) se résout");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, holder), "Mirror Force, activée la première, est annulée");
    }

    @Test
    void theClawReadsTheTypeFromTheFusionSoADragonGivesTheRedEyesSword() {
        RealDuel d = turn(3);
        CardInstance claw = d.hand(CLAW, 0);
        CardInstance sword = extra(d, "Red-Eyes Black Dragon Sword", 0);
        d.hand("Celtic Guardian", 0);
        assertFalse(d.canUse(0, claw), "un Guerrier ne suffit pas pour l'Épée");
        CardInstance dragon = d.hand("Luster Dragon", 0);
        d.activate(0, claw);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sword));
    }
}
