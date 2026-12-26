package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot F (2010) : Machines, Machina, Unions, Équipements. Le joueur 0 attaque aux tours impairs ≥ 3. */
class Lot10FTest {

    private static boolean canAttack(RealDuel d, int p, CardInstance a, CardInstance t) {
        return d.submit(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    /** Attaque puis tout se règle (déclencheurs optionnels refusés). */
    private static void battle(RealDuel d, CardInstance a, CardInstance t) {
        attack(d, a, t);
        d.settle();
    }

    private static boolean nameIs(RealDuel d, CardInstance c, String name) {
        return com.ygocraft.engine.effect.Filters.hasName(now(d, c), name);
    }

    // ------------------------------------------------------------------ Gauntlet Warrior

    @Test
    void gauntletWarriorBoostsWarriorsUntilTheirNextBattleEnds() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Gauntlet Warrior", 0), a = d.monster("Axe Raider", 0), b = d.monster("Axe Raider", 0),
                beast = d.monster("Beaver Warrior", 0), foe = d.monster("Mystical Elf", 1, DEF);
        d.activate(0, g);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
        assertEquals(2200, d.atk(a));
        assertEquals(1200, d.atk(beast), "pas un Guerrier");
        d.toBattle(3);
        battle(d, a, foe);
        assertEquals(1700, d.atk(a), "après son combat");
        assertEquals(2200, d.atk(b), "n'a pas encore combattu");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2200, d.atk(b), "pas de limite de tour");
    }

    @Test
    void gauntletWarriorAloneCannotActivate() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Gauntlet Warrior", 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, g));
    }

    // ------------------------------------------------------------------ Bicular / Tricular

    @Test
    void tricularThenBicularChain() {
        RealDuel d = turn(3);
        CardInstance tri = d.monster("Tricular", 0), foe = d.monster("Beaver Warrior", 1), bi = d.deck("Bicular", 0), uni = d.hand("Unicycular", 0);
        d.toBattle(3);
        attack(d, tri, foe);
        fire(d, tri);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bi));
        CardInstance biNow = now(d, bi);
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        attack(d, biNow, foe);
        fire(d, biNow);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, uni), "Unicycular depuis la main");
    }

    @Test
    void tricularNeedsTheNextCycle() {
        RealDuel d = turn(3);
        CardInstance tri = d.monster("Tricular", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        battle(d, tri, foe);
        assertEquals(ZoneType.GRAVEYARD, zone(d, tri));
        assertTrue(d.e.state().player(0).monsters().isEmpty());
    }

    // ------------------------------------------------------------------ Shreddder

    @Test
    void shreddderDestroysAMonsterOfTheSentLevelOrLower() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Shreddder", 0), elf = d.monster("Mystical Elf", 1), skull = d.monster("Summoned Skull", 1),
                hidden = d.monster("Kuriboh", 1, DOWN), machine = d.hand("Robotic Knight", 0);
        d.activate(0, s);
        pick(d, machine);
        pick(d, elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, machine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden));
        d.hand("Cyber Dragon", 0);
        assertFalse(d.canUse(0, s), "une fois par tour");
    }

    @Test
    void shreddderWithoutAHighEnoughMachineCannotActivate() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Shreddder", 0);
        d.monster("Summoned Skull", 1);
        d.hand("Robotic Knight", 0);
        d.hand("Summoned Skull", 0);
        assertFalse(d.canUse(0, s));
    }

    // ------------------------------------------------------------------ Cyber Dragon Zwei

    @Test
    void zweiGainsAtkOnlyWhileAttackingAMonster() {
        RealDuel d = turn(3);
        CardInstance z = d.monster("Cyber Dragon Zwei", 0), foe = d.monster("Gemini Elf", 1);
        assertEquals(1500, d.atk(z));
        d.toBattle(3);
        battle(d, z, foe);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "1500 + 300 < 1900");
        assertEquals(ZoneType.GRAVEYARD, zone(d, z));
    }

    @Test
    void zweiBeatsAn1700MonsterThanksToTheBonus() {
        RealDuel d = turn(3);
        CardInstance z = d.monster("Cyber Dragon Zwei", 0), foe = d.monster("Axe Raider", 1);
        d.toBattle(3);
        battle(d, z, foe);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, z));
        assertEquals(1500, d.atk(z));
        assertEquals(7900, d.lp(1));
    }

    @Test
    void zweiBecomesCyberDragonByRevealingASpellUntilTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance z = d.monster("Cyber Dragon Zwei", 0);
        assertFalse(d.canUse(0, z), "aucune Magie en main");
        CardInstance spell = d.hand("Pot of Greed", 0);
        d.activate(0, z);
        pick(d, spell);
        d.settle();
        assertTrue(nameIs(d, z, "Cyber Dragon"));
        assertEquals(ZoneType.HAND, zone(d, spell));
        assertFalse(d.canUse(0, z));
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(nameIs(d, z, "Cyber Dragon"));
    }

    @Test
    void zweiIsCyberDragonInTheGraveyardButNotOnTheField() {
        RealDuel d = turn(3);
        CardInstance onField = d.monster("Cyber Dragon Zwei", 0), inGrave = d.grave("Cyber Dragon Zwei", 0);
        assertFalse(nameIs(d, onField, "Cyber Dragon"));
        assertTrue(nameIs(d, inGrave, "Cyber Dragon"));
    }

    // ------------------------------------------------------------------ Oilman

    @Test
    void oilmanEquipsMachinesDrawsAndIsDestroyedInstead() {
        RealDuel d = turn(3);
        CardInstance oil = d.monster("Oilman", 0), host = d.monster("Cyber Dragon", 0), foe = d.monster("Beaver Warrior", 1),
                elf = d.monster("Axe Raider", 0);
        assertFalse(d.offer(0, oil, "union_equip").orElseThrow().targetCandidates().contains(elf.uid), "Machines seulement");
        d.activate(0, oil, "union_equip", host);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, oil));
        assertFalse(d.canUse(0, oil), "une fois par tour");
        int hand = d.handSize(0);
        d.toBattle(3);
        battle(d, host, foe);
        assertEquals(hand + 1, d.handSize(0));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance fissure = d.hand("Smashing Ground", 1);
        d.activate(1, fissure);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, oil), "détruit à la place");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, host));
    }

    @Test
    void oilmanUnequipsInAttackPosition() {
        RealDuel d = turn(3);
        CardInstance oil = d.monster("Oilman", 0), host = d.monster("Cyber Dragon", 0);
        d.activate(0, oil, "union_equip", host);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.e.state().card(oil.uid), "union_unequip");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, oil));
        assertTrue(now(d, oil).position().isAttack());
    }

    // ------------------------------------------------------------------ Rocket Pilder

    @Test
    void rocketPilderProtectsTheAttackerAndWeakensTheTarget() {
        RealDuel d = turn(3);
        CardInstance attacker = d.monster("Beaver Warrior", 0), foe = d.monster("Summoned Skull", 1), pilder = d.hand("Rocket Pilder", 0);
        d.activate(0, pilder, attacker);
        d.settle();
        d.toBattle(3);
        battle(d, attacker, foe);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, attacker), "non détruit en attaquant");
        assertEquals(1300, d.atk(foe), "2500 - 1200");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2500, d.atk(foe), "jusqu'à la End Phase");
    }

    @Test
    void rocketPilderDoesNotProtectWhileBeingAttacked() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Beaver Warrior", 0), foe = d.monster("Summoned Skull", 1), pilder = d.hand("Rocket Pilder", 0);
        d.activate(0, pilder, mine);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        battle(d, foe, mine);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    // ------------------------------------------------------------------ Break! Draw!

    @Test
    void breakDrawDrawsAndDestroysItselfAtTheThirdEndPhase() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Cyber Dragon", 0), beaver = d.monster("Beaver Warrior", 0), foe = d.monster("Beaver Warrior", 1),
                eq = d.hand("Break! Draw!", 0);
        assertFalse(d.offer(0, eq).orElseThrow().targetCandidates().contains(beaver.uid), "Machine seulement");
        d.activate(0, eq, m);
        d.settle();
        int hand = d.handSize(0);
        d.toBattle(3);
        battle(d, m, foe);
        assertEquals(hand + 1, d.handSize(0));
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, eq), "2 End Phase passées (tours 3 et 5)");
        d.advanceTo(8, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, eq), "3e End Phase (tour 7)");
    }

    // ------------------------------------------------------------------ Power Pickaxe

    @Test
    void powerPickaxeBanishesALowerLevelMonsterAndGainsAtk() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Beaver Warrior", 0), small = d.grave("Mystical Elf", 1), big = d.grave("Summoned Skull", 1),
                mine = d.grave("Kuriboh", 0), axe = d.hand("Power Pickaxe", 0);
        d.activate(0, axe, m);
        d.settle();
        var offer = d.offer(0, axe).orElseThrow();
        assertEquals(List.of(small.uid), offer.targetCandidates());
        d.activate(0, axe, small);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, small));
        assertEquals(1700, d.atk(m));
        assertFalse(d.canUse(0, axe), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1200, d.atk(m));
    }

    // ------------------------------------------------------------------ Machine Assembly Line

    @Test
    void assemblyLineCountsDestroyedMachinesAndBringsOneBack() {
        RealDuel d = turn(3);
        CardInstance line = d.hand("Machine Assembly Line", 0), m1 = d.monster("Robotic Knight", 0), m2 = d.monster("Roboyarou", 0),
                m3 = d.monster("Robotic Knight", 1);
        d.activate(0, line);
        d.settle();
        assertEquals(1800, d.atk(m1));
        assertEquals(1800, d.atk(m3), "les deux camps");
        assertFalse(d.canUse(0, line), "aucun compteur");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(1, d.e.viewFor(0).markersOf(line.uid).size());
        assertEquals("2", String.valueOf(d.e.viewFor(0).markersOf(line.uid).getFirst().value()), "simultané = 2 compteurs");
    }

    @Test
    void assemblyLineCountsADestroyedMachineToken() {
        RealDuel d = turn(3);
        CardInstance line = d.hand("Machine Assembly Line", 0);
        CardInstance token = d.e.state().createToken(com.ygocraft.engine.card.CardData.monster(1L, "Machine Token",
                new com.ygocraft.engine.card.MonsterData(com.ygocraft.engine.card.MonsterFrame.NORMAL, java.util.Set.of(),
                        com.ygocraft.engine.card.Attribute.EARTH, com.ygocraft.engine.card.MonsterRace.MACHINE, 1, 0, 0), "t"), 0, 0);
        token.setPosition(com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK);
        token.setFaceUp(true);
        d.activate(0, line);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals("2", String.valueOf(d.e.viewFor(0).markersOf(line.uid).getFirst().value()));
    }

    @Test
    void assemblyLineSpecialSummonsAMachineUpToItsCounterLevel() {
        RealDuel d = turn(3);
        CardInstance line = d.hand("Machine Assembly Line", 0);
        d.monster("Robotic Knight", 0);
        CardInstance big = d.grave("Cyber Dragon", 0), low = d.grave("Mechanical Snail", 0);
        d.activate(0, line);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertFalse(d.canUse(0, line), "Niveaux 3 et 5 > 2 compteurs");
    }

    @Test
    void assemblyLineRevivesAtLevelTwoAndGoesToTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance line = d.hand("Machine Assembly Line", 0), bi = d.grave("Bicular", 0);
        d.monster("Robotic Knight", 0);
        d.activate(0, line);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.activate(0, line, bi);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, line));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bi));
    }

    // ------------------------------------------------------------------ Machine King - 3000 B.C.

    @Test
    void machineKingSummonsItselfThenEatsMachines() {
        RealDuel d = turn(3);
        CardInstance king = d.setCard("Machine King - 3000 B.C.", 0), food = d.monster("Robotic Knight", 0), elf = d.monster("Mystical Elf", 0),
                hand = d.hand("Mystical Elf", 0);
        d.activate(0, king);
        d.settle();
        CardInstance k = d.e.state().card(king.uid);
        assertEquals(ZoneType.MONSTER_ZONE, k.zone());
        assertEquals(1000, d.atk(k));
        assertFalse(tryNormal(d, 0, hand), "plus d'Invocation ce tour");
        d.activate(0, k);
        pick(d, food);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        assertEquals(2600, d.atk(k));
        assertFalse(d.canUse(0, k), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1000, d.atk(k));
    }

    @Test
    void machineKingCannotActivateAfterASummon() {
        RealDuel d = turn(3);
        CardInstance king = d.setCard("Machine King - 3000 B.C.", 0), elf = d.hand("Mystical Elf", 0);
        normal(d, 0, elf);
        d.settle();
        assertFalse(d.canUse(0, king));
    }

    // ------------------------------------------------------------------ Shield Wing

    @Test
    void shieldWingSurvivesTwiceThenDies() {
        RealDuel d = turn(4);
        CardInstance wing = d.monster("Shield Wing", 0, DEF), a = d.monster("Summoned Skull", 1), b = d.monster("Summoned Skull", 1),
                c = d.monster("Summoned Skull", 1);
        d.toBattle(4);
        battle(d, a, wing);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wing));
        battle(d, b, wing);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wing));
        battle(d, c, wing);
        assertEquals(ZoneType.GRAVEYARD, zone(d, wing));
    }

    @Test
    void shieldWingDoesNotResistEffects() {
        RealDuel d = turn(3);
        CardInstance wing = d.monster("Shield Wing", 1, DEF);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wing));
    }

    // ------------------------------------------------------------------ Machina Fortress

    @Test
    void fortressSummonsByDiscardingLevelsFromHandIncludingItself() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance f = d.hand("Machina Fortress", 0), k = d.hand("Robotic Knight", 0);
        procedure(d, 0, f, f, k);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f), "7 + 4 = 11");
        assertEquals(ZoneType.GRAVEYARD, zone(d, k));
    }

    @Test
    void fortressComesBackFromTheGraveyardAndRejectsExtraCards() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance f = d.grave("Machina Fortress", 0), a = d.hand("Robotic Knight", 0), b = d.hand("Robotic Knight", 0),
                c = d.hand("Robotic Knight", 0);
        d.ok(0, new Action.ProcedureSummon(f.uid, List.of(), Action.ANY_ZONE));
        assertFalse(d.submit(0, new Action.Select(List.of(a.uid))).accepted(), "4 < 8");
        assertFalse(d.submit(0, new Action.Select(List.of(a.uid, b.uid, c.uid))).accepted(), "une carte de trop");
        d.ok(0, new Action.Select(List.of(a.uid, b.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
        assertEquals(ZoneType.HAND, zone(d, c));
    }

    @Test
    void fortressNeedsEightLevels() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance f = d.grave("Machina Fortress", 0);
        d.hand("Robotic Knight", 0);
        d.hand("Summoned Skull", 0);
        assertFalse(tryProcedure(d, 0, f), "4 niveaux de Machine");
    }

    @Test
    void fortressCanStillBeNormalSummoned() {
        RealDuel d = turn(3);
        CardInstance f = d.hand("Machina Fortress", 0), a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        normal(d, 0, f, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
    }

    @Test
    void fortressDestroyedByBattleDestroysAnOpponentCard() {
        RealDuel d = turn(3);
        CardInstance f = d.monster("Machina Fortress", 0), foe = d.monster("Blue-Eyes White Dragon", 1), trap = d.setCard("Trap Hole", 1);
        d.toBattle(3);
        attack(d, f, foe);
        fire(d, f, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void fortressLooksAtTheHandWhenTargetedByAMonsterEffect() {
        RealDuel d = turn(3);
        CardInstance f = d.monster("Machina Fortress", 1), shred = d.monster("Shreddder", 0), cyber = d.hand("Cyber Dragon", 0),
                keep = d.hand("Mystical Elf", 0), machine = d.hand("Machina Fortress", 0);
        d.activate(0, shred);
        pick(d, machine);
        pick(d, f);
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(1, s.player(), "le contrôleur de Fortress regarde la main adverse");
        assertTrue(s.candidates().contains(cyber.uid) && s.candidates().contains(keep.uid));
        d.ok(1, new Action.Select(List.of(cyber.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cyber));
        assertEquals(ZoneType.HAND, zone(d, keep));
        assertEquals(ZoneType.GRAVEYARD, zone(d, f), "puis l'effet se résout");
    }

    @Test
    void fortressDoesNotLookForASpellTarget() {
        RealDuel d = turn(3);
        CardInstance f = d.monster("Machina Fortress", 1), keep = d.hand("Mystical Elf", 0);
        d.activate(0, d.hand("Tribute to the Doomed", 0), f);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, keep));
    }

    // ------------------------------------------------------------------ Gearframe / Peacekeeper

    @Test
    void gearframeSearchesAnotherMachinaOnNormalSummon() {
        RealDuel d = turn(3);
        CardInstance gear = d.hand("Machina Gearframe", 0), other = d.deck("Machina Gearframe", 0), fort = d.deck("Machina Fortress", 0);
        normal(d, 0, gear);
        fire(d, gear);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, fort));
        assertEquals(ZoneType.DECK, zone(d, other));
    }

    @Test
    void gearframeEquipsAndIsDestroyedInsteadOfAnEffect() {
        RealDuel d = turn(3);
        CardInstance gear = d.monster("Machina Gearframe", 0), host = d.monster("Robotic Knight", 0);
        d.activate(0, gear, "union_equip", host);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Smashing Ground", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, host));
        assertEquals(ZoneType.GRAVEYARD, zone(d, gear));
    }

    @Test
    void peacekeeperSearchesAUnionWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance keeper = d.monster("Machina Peacekeeper", 0), union = d.deck("Oilman", 0), plain = d.deck("Robotic Knight", 0),
                foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, keeper, foe);
        fire(d, keeper);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, union));
        assertEquals(ZoneType.DECK, zone(d, plain));
    }

    @Test
    void peacekeeperDiscardedFromHandSearchesNothing() {
        RealDuel d = turn(3);
        CardInstance keeper = d.hand("Machina Peacekeeper", 0), union = d.deck("Oilman", 0);
        d.e.state().moveCard(keeper, ZoneType.GRAVEYARD, 0, -1);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, union));
    }

    // ------------------------------------------------------------------ Scrap Recycler

    @Test
    void scrapRecyclerDumpsAndRecycles() {
        RealDuel d = turn(3);
        CardInstance r = d.hand("Scrap Recycler", 0), dumped = d.deck("Cyber Dragon", 0), a = d.grave("Machina Soldier", 0),
                b = d.grave("Machina Gearframe", 0);
        d.deck("Beaver Warrior", 0);
        normal(d, 0, r);
        fire(d, r);
        pick(d, dumped);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dumped));
        CardInstance on = d.e.state().card(r.uid);
        int hand = d.handSize(0);
        d.activate(0, on);
        pick(d, a, b);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Machina Gearframe")));
        assertFalse(d.canUse(0, on), "une fois par tour");
    }

    @Test
    void scrapRecyclerNeedsTwoLevelFourEarthMachines() {
        RealDuel d = turn(3);
        CardInstance r = d.monster("Scrap Recycler", 0);
        d.grave("Robotic Knight", 0);
        d.grave("Cyber Dragon", 0);
        assertFalse(d.canUse(0, r), "Robotic Knight est FEU, Cyber Dragon Niveau 5");
    }

    // ------------------------------------------------------------------ Covington / Soldier / Sniper / Defender / Force

    @Test
    void covingtonCombinesTheTrioIntoForce() {
        RealDuel d = turn(3);
        CardInstance cov = d.monster("Commander Covington", 0), a = d.monster("Machina Soldier", 0), b = d.monster("Machina Sniper", 0),
                c = d.monster("Machina Defender", 0), force = d.deck("Machina Force", 0);
        d.activate(0, cov);
        pick(d, a, b, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, force));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void covingtonNeedsOneOfEachFaceUp() {
        RealDuel d = turn(3);
        CardInstance cov = d.monster("Commander Covington", 0);
        d.monster("Machina Soldier", 0);
        d.monster("Machina Soldier", 0);
        d.monster("Machina Sniper", 0);
        d.monster("Machina Defender", 0, DOWN);
        d.deck("Machina Force", 0);
        assertFalse(d.canUse(0, cov));
    }

    @Test
    void forceCannotBeSummonedOtherwiseAndPaysToAttack() {
        RealDuel d = turn(3);
        CardInstance force = d.grave("Machina Force", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(force.uid)).orElse(false), "jamais ressuscitée sans Covington");
        CardInstance handForce = d.hand("Machina Force", 0);
        assertFalse(tryNormal(d, 0, handForce));
        CardInstance onField = d.monster("Machina Force", 0);
        d.toBattle(3);
        battle(d, onField, null);
        assertEquals(7000, d.lp(0), "1000 LP payés pour attaquer");
    }

    @Test
    void forceSplitsBackIntoTheTrio() {
        RealDuel d = turn(3);
        CardInstance force = d.monster("Machina Force", 0), a = d.grave("Machina Soldier", 0), b = d.grave("Machina Sniper", 0),
                c = d.grave("Machina Defender", 0);
        d.activate(0, force, a, b, c);
        d.settle();
        for (CardInstance x : List.of(a, b, c)) assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(ZoneType.GRAVEYARD, zone(d, force));
    }

    @Test
    void forceSplitNeedsOneOfEach() {
        RealDuel d = turn(3);
        CardInstance force = d.monster("Machina Force", 0);
        d.grave("Machina Soldier", 0);
        d.grave("Machina Soldier", 0);
        d.grave("Machina Sniper", 0);
        assertFalse(d.canUse(0, force));
    }

    @Test
    void soldierCallsAMachinaWhenAlone() {
        RealDuel d = turn(3);
        CardInstance s = d.hand("Machina Soldier", 0), fort = d.hand("Machina Fortress", 0), soldier = d.hand("Machina Soldier", 0);
        normal(d, 0, s);
        fire(d, s);
        d.passAll();
        var sel = (PendingDecision.SelectCards) d.decision();
        assertFalse(sel.candidates().contains(soldier.uid));
        pick(d, fort);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fort));
    }

    @Test
    void soldierWithOtherMonstersDoesNothing() {
        RealDuel d = turn(3);
        d.monster("Beaver Warrior", 0);
        CardInstance s = d.hand("Machina Soldier", 0), fort = d.hand("Machina Fortress", 0);
        normal(d, 0, s);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, fort));
    }

    @Test
    void sniperProtectsTheOtherMachinas() {
        RealDuel d = turn(4);
        CardInstance attacker = d.monster("Summoned Skull", 1), sniper = d.monster("Machina Sniper", 0),
                soldier = d.monster("Machina Soldier", 0), elf = d.monster("Mystical Elf", 0);
        d.toBattle(4);
        assertFalse(canAttack(d, 1, attacker, soldier));
        assertFalse(canAttack(d, 1, attacker, null));
        assertTrue(canAttack(d, 1, attacker, elf), "les autres monstres restent attaquables");
        d.settle();
        CardInstance again = d.monster("Summoned Skull", 1);
        assertTrue(canAttack(d, 1, again, sniper));
    }

    @Test
    void defenderSearchesCovingtonWhenFlipped() {
        RealDuel d = turn(3);
        CardInstance def = d.monster("Machina Defender", 1, DOWN), cov = d.deck("Commander Covington", 1),
                attacker = d.monster("Beaver Warrior", 0);
        d.toBattle(3);
        battle(d, attacker, def);
        assertEquals(ZoneType.HAND, zone(d, cov));
    }

    // ------------------------------------------------------------------ Armored Unit

    @Test
    void armoredUnitReplacesADestroyedMachineWithAWeakerOneOfTheSameAttribute() {
        RealDuel d = turn(3);
        CardInstance unit = d.hand("Machina Armored Unit", 0), m = d.monster("Machina Soldier", 0), foe = d.monster("Summoned Skull", 1),
                weaker = d.deck("Machina Peacekeeper", 0), stronger = d.deck("Machina Sniper", 0), other = d.deck("Robotic Knight", 0);
        d.activate(0, unit);
        d.settle();
        d.toBattle(3);
        attack(d, m, foe);
        fire(d, unit);
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(weaker.uid), s.candidates());
        pick(d, weaker);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weaker));
        assertEquals(ZoneType.DECK, zone(d, stronger));
        assertEquals(ZoneType.DECK, zone(d, other));
    }

    // ------------------------------------------------------------------ Genesis Dragon

    @Test
    void genesisDragonSwapsADragonAndReturnsThemAll() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Genesis Dragon", 0), inHand = d.hand("Luster Dragon", 0), old = d.grave("Blue-Eyes White Dragon", 0);
        d.activate(0, g);
        pick(d, inHand);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, old));
        assertEquals(ZoneType.GRAVEYARD, zone(d, inHand));
        assertFalse(d.canUse(0, g), "une fois par tour");
        CardInstance dead = d.grave("Spear Dragon", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, g);
        d.settle();
        for (String n : List.of("Spear Dragon", "Luster Dragon", "Genesis Dragon"))
            assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals(n)), n);
    }

    @Test
    void genesisDragonNeedsADragonInTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Genesis Dragon", 0);
        d.hand("Luster Dragon", 0);
        assertFalse(d.canUse(0, g));
    }

    // ------------------------------------------------------------------ Orichalcos Shunoros

    @Test
    void shunorosArrivesWhenANormalMonsterDiesAndCountsOpponentMonsters() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance shun = d.hand("Orichalcos Shunoros", 0), beaver = d.monster("Beaver Warrior", 0),
                a = d.monster("Summoned Skull", 1);
        d.monster("Mystical Elf", 1);
        assertFalse(tryNormal(d, 0, shun));
        d.toBattle(3);
        attack(d, beaver, a);
        fire(d, shun);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shun));
        assertEquals(2000, d.atk(shun), "2 monstres adverses");
    }

    @Test
    void shunorosProtectsLevelFourNormalMonstersFromDestruction() {
        RealDuel d = turn(3);
        CardInstance shun = d.monster("Orichalcos Shunoros", 0), beaver = d.monster("Beaver Warrior", 0),
                foe = d.monster("Axe Raider", 1), skull = d.monster("Summoned Skull", 1), elf = d.monster("Mystical Elf", 1, DOWN);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "des deux côtés");
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull), "Niveau 6");
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf), "face verso");
        assertEquals(ZoneType.GRAVEYARD, zone(d, shun));
    }

    // ------------------------------------------------------------------ Card Breaker

    @Test
    void cardBreakerSendsASpellTrapToSummonInAttack() {
        RealDuel d = turn(3);
        CardInstance breaker = d.hand("Card Breaker", 0), trap = d.setCard("Trap Hole", 0);
        assertFalse(tryNormal(d, 0, breaker));
        d.ok(0, new Action.ProcedureSummon(breaker.uid, List.of(), Action.ANY_ZONE));
        pick(d, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, breaker));
        assertTrue(now(d, breaker).position().isAttack());
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void cardBreakerNeedsASpellTrapAndNeverRevives() {
        RealDuel d = turn(3);
        CardInstance breaker = d.hand("Card Breaker", 0);
        assertFalse(tryProcedure(d, 0, breaker));
        CardInstance dead = d.grave("Card Breaker", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(dead.uid)).orElse(false));
    }

    // ------------------------------------------------------------------ Second Booster

    @Test
    void secondBoosterBoostsAnAttackPositionMonster() {
        RealDuel d = turn(3);
        CardInstance b = d.monster("Second Booster", 0), m = d.monster("Beaver Warrior", 0), def = d.monster("Mystical Elf", 0, DEF);
        var offer = d.offer(0, b).orElseThrow();
        assertEquals(List.of(m.uid), offer.targetCandidates());
        d.activate(0, b, m);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(2700, d.atk(m));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1200, d.atk(m));
    }

    // ------------------------------------------------------------------ Archfiend Interceptor

    @Test
    void interceptorBurnsOnEachOpponentAttackWhileInAttack() {
        RealDuel d = turn(4);
        d.monster("Archfiend Interceptor", 0);
        CardInstance elf = d.monster("Mystical Elf", 0, DEF), a = d.monster("Beaver Warrior", 1);
        d.toBattle(4);
        battle(d, a, elf);
        assertEquals(8000 - 500 - 800, d.lp(1), "500 d'effet, puis 800 de combat contre la DEF 2000");
    }

    @Test
    void interceptorInDefenseDoesNothing() {
        RealDuel d = turn(4);
        d.monster("Archfiend Interceptor", 0, DEF);
        CardInstance elf = d.monster("Mystical Elf", 0, DEF), a = d.monster("Beaver Warrior", 1);
        d.toBattle(4);
        battle(d, a, elf);
        assertEquals(7200, d.lp(1), "dommages de combat seulement");
    }

    // ------------------------------------------------------------------ Biofalcon

    @Test
    void biofalconSearchesAWeakMachine() {
        RealDuel d = turn(3);
        CardInstance falcon = d.monster("Biofalcon", 0), snail = d.monster("Mechanical Snail", 0), foe = d.monster("Summoned Skull", 1),
                weak = d.deck("Roboyarou", 0), strong = d.deck("Robotic Knight", 0);
        d.toBattle(3);
        attack(d, snail, foe);
        fire(d, falcon);
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(weak.uid), s.candidates(), "ATK 1000 ou moins");
        pick(d, weak);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, weak));
        assertEquals(ZoneType.DECK, zone(d, strong));
    }

    @Test
    void biofalconIgnoresItsOwnDestructionAndNonMachines() {
        RealDuel d = turn(3);
        CardInstance falcon = d.monster("Biofalcon", 0), beaver = d.monster("Beaver Warrior", 0), foe = d.monster("Summoned Skull", 1),
                weak = d.deck("Roboyarou", 0);
        d.toBattle(3);
        battle(d, beaver, foe);
        battle(d, falcon, foe);
        assertEquals(ZoneType.DECK, zone(d, weak));
    }

    // ------------------------------------------------------------------ Delta Tri / Trigon / Dragon Laser

    @Test
    void deltaTriEquipsAUnionFromTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance tri = d.monster("Delta Tri", 0), foe = d.monster("Kuriboh", 1), union = d.grave("Trigon", 0);
        d.toBattle(3);
        attack(d, tri, foe);
        fire(d, tri, union);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, union));
    }

    @Test
    void deltaTriRecyclesALightMachineAndDraws() {
        RealDuel d = turn(3);
        CardInstance tri = d.monster("Delta Tri", 0), foe = d.monster("Kuriboh", 1), dragon = d.monster("Cyber Dragon", 0);
        int hand = d.handSize(0);
        d.toBattle(3);
        attack(d, tri, foe);
        d.toTrigger(tri);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(t.player(), new Action.Activate(tri.uid, "delta#recycle", List.of(dragon.uid)));
        d.settle();
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Cyber Dragon")));
        assertNull(d.onField(0, "Cyber Dragon"));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void trigonEquipsAndRevivesALowLevelLightMachine() {
        RealDuel d = turn(3);
        CardInstance trigon = d.monster("Trigon", 0), host = d.monster("Cyber Dragon", 0), foe = d.monster("Kuriboh", 1),
                revive = d.grave("X-Head Cannon", 0);
        d.activate(0, trigon, "union_equip", host);
        d.settle();
        d.toBattle(3);
        battle(d, host, foe);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, revive));
    }

    @Test
    void trigonIsDestroyedInsteadOfItsHost() {
        RealDuel d = turn(3);
        CardInstance trigon = d.monster("Trigon", 0), host = d.monster("Cyber Dragon", 0);
        d.activate(0, trigon, "union_equip", host);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Smashing Ground", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trigon));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, host));
    }

    @Test
    void dragonLaserSendsTrigonAndWipesTheOpponent() {
        RealDuel d = turn(3);
        CardInstance trigon = d.monster("Trigon", 0), host = d.monster("Delta Tri", 0), a = d.monster("Summoned Skull", 1),
                b = d.monster("Beaver Warrior", 1, DOWN), laser = d.hand("Dragon Laser", 0);
        assertFalse(d.canUse(0, laser), "Trigon pas encore équipé");
        d.activate(0, trigon, "union_equip", host);
        d.settle();
        d.activate(0, laser);
        pick(d, d.e.state().card(trigon.uid));
        d.settle();
        for (CardInstance x : List.of(trigon, a, b)) assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, host));
    }

    @Test
    void dragonLaserNeedsDeltaTri() {
        RealDuel d = turn(3);
        CardInstance trigon = d.monster("Trigon", 0), host = d.monster("Cyber Dragon", 0), laser = d.hand("Dragon Laser", 0);
        d.monster("Summoned Skull", 1);
        d.activate(0, trigon, "union_equip", host);
        d.settle();
        assertFalse(d.canUse(0, laser));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void bicularDestroyedByAnEffectDoesNothing() {
        RealDuel d = turn(3);
        CardInstance bi = d.monster("Bicular", 0), uni = d.hand("Unicycular", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bi));
        assertEquals(ZoneType.HAND, zone(d, uni));
    }

    @Test
    void gauntletWarriorCanBeUsedDuringTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Gauntlet Warrior", 0), a = d.monster("Axe Raider", 0), foe = d.monster("Gemini Elf", 1);
        d.toBattle(3);
        attack(d, a, foe);
        for (int i = 0; i < 10 && d.e.state().damageTiming() == null && d.decision() instanceof PendingDecision.RespondWindow w; i++)
            d.ok(w.player(), new Action.Pass());
        d.untilOffered(0, g);
        d.activate(0, g);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "1700 + 500 > 1900");
        assertEquals(1700, d.atk(a));
    }

    @Test
    void stolenMonsterGivesTheOpponentTheBicularSearch() {
        RealDuel d = turn(3);
        CardInstance bi = d.monster("Bicular", 1), foe = d.monster("Summoned Skull", 1), uni = d.hand("Unicycular", 1),
                steal = d.hand("Change of Heart", 0);
        d.activate(0, steal, bi);
        d.settle();
        d.toBattle(3);
        attack(d, now(d, bi), foe);
        fire(d, bi);                                             // le propriétaire du Cimetière (joueur 1) invoque
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, uni));
        assertEquals(1, now(d, uni).controller());
    }

    // ------------------------------------------------------------------ fuzz

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Gauntlet Warrior", "Bicular", "Tricular", "Unicycular", "Shreddder", "Cyber Dragon Zwei", "Cyber Dragon", "Oilman",
                "Rocket Pilder", "Break! Draw!", "Power Pickaxe", "Machine Assembly Line", "Machine King - 3000 B.C.", "Shield Wing",
                "Machina Fortress", "Machina Gearframe", "Machina Peacekeeper", "Scrap Recycler", "Commander Covington", "Machina Soldier",
                "Machina Sniper", "Machina Defender", "Machina Force", "Machina Armored Unit", "Genesis Dragon", "Orichalcos Shunoros",
                "Card Breaker", "Second Booster", "Archfiend Interceptor", "Biofalcon", "Delta Tri", "Trigon", "Dragon Laser",
                "Dark Hole", "Smashing Ground", "Mystical Space Typhoon", "Trap Hole", "Beaver Warrior", "Robotic Knight", "Luster Dragon"};
        java.util.function.Function<java.util.SplittableRandom, com.ygocraft.engine.DuelDeck> decks = rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of());
        };
        FocusFuzzTest.run(60, 910_001, decks);
        FocusFuzzTest.run(60, 920_001, decks);
        FocusFuzzTest.run(30, 930_001, decks, true);             // Duel en Équipe
    }
}
