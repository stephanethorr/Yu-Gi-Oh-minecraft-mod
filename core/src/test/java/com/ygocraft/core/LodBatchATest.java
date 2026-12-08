package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LOD, lot A (Magies), 1re partie — jouées avec les vraies données et les vrais scripts, uniquement via ce que
 * l'interface propose ({@link RealDuel}). Un test par interaction particulière.
 */
class LodBatchATest {

    // ------------------------------------------------------------------ The A. Forces

    @Test
    void aForcesCountsWarriorsAndSpellcastersButBoostsOnlyWarriors() {
        RealDuel d = new RealDuel();
        CardInstance w1 = d.monster("Celtic Guardian", 0), w2 = d.monster("Gaia The Fierce Knight", 0);
        CardInstance caster = d.monster("Gemini Elf", 0);                  // Magicien
        CardInstance down = d.monster("Celtic Guardian", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance beast = d.monster("Beaver Warrior", 0);               // Bête-Guerrier : ni compté ni renforcé
        CardInstance enemy = d.monster("Celtic Guardian", 1);
        d.activate(0, d.hand("The A. Forces", 0));
        d.settle();
        int bonus = 200 * 3;                                              // 2 Guerriers + 1 Magicien face recto
        assertEquals(1400 + bonus, d.e.effectiveAtk(w1));
        assertEquals(1200, d.e.effectiveAtk(beast));
        assertEquals(2300 + bonus, d.e.effectiveAtk(w2));
        assertEquals(1900, d.e.effectiveAtk(caster), "le Magicien compte mais ne gagne rien");
        assertEquals(1400, d.e.effectiveAtk(enemy), "seulement vos monstres");
        assertNotNull(down);
    }

    // ------------------------------------------------------------------ Spring of Rebirth

    @Test
    void springOfRebirthAlsoCountsTheOpponentsMonsters() {
        RealDuel d = new RealDuel();
        d.activate(0, d.hand("Spring of Rebirth", 0));
        d.settle();
        CardInstance hane = d.monster("Hane-Hane", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.FlipSummon(hane.uid));
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.ok(d.decision().player(), new Action.Pass());
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        d.ok(1, new Action.Activate(hane.uid, t.trigger().effectKey(), List.of(foe.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, foe.zone());
        assertEquals(8000 + 500, d.lp(0), "le contrôleur de Spring of Rebirth gagne 500, même pour un monstre adverse");
    }

    @Test
    void springOfRebirthWithAWingbeat() {
        RealDuel d = new RealDuel();
        d.activate(0, d.hand("Spring of Rebirth", 0));
        d.settle();
        CardInstance dragon = d.monster("Tri-Horned Dragon", 0);
        d.activate(0, d.hand("A Wingbeat of Giant Dragon", 0));
        d.settle();
        assertEquals(ZoneType.HAND, dragon.zone());
        assertEquals(8000, d.lp(0), "Spring of Rebirth est détruite par le même effet : elle n'est plus là pour se déclencher");
    }

    // ------------------------------------------------------------------ Fusion Sword Murasame Blade

    @Test
    void murasameBladeWarriorOnlyPlus800AndSurvivesEffects() {
        RealDuel d = new RealDuel();
        CardInstance warrior = d.monster("Celtic Guardian", 0);
        CardInstance dragon = d.monster("Beaver Warrior", 0);              // Bête-Guerrier
        CardInstance blade = d.hand("Fusion Sword Murasame Blade", 0);
        List<Integer> targets = d.offer(0, blade).orElseThrow().targetCandidates();
        assertTrue(targets.contains(warrior.uid));
        assertFalse(targets.contains(dragon.uid), "Équipement réservé aux Guerriers");
        d.activate(0, blade, warrior);
        d.settle();
        assertEquals(2200, d.e.effectiveAtk(warrior));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), blade);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, blade.zone(), "ne peut pas être détruite par un effet");
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, warrior.zone());
        assertEquals(ZoneType.GRAVEYARD, blade.zone(), "plus de monstre équipé : envoyée au Cimetière par la règle");
    }

    // ------------------------------------------------------------------ Heart of Clear Water

    @Test
    void heartOfClearWaterProtectsFromBattleAndTargetingEffectsOnly() {
        RealDuel d = new RealDuel();
        CardInstance small = d.monster("Kuriboh", 0);                       // 300 ATK
        CardInstance heart = d.hand("Heart of Clear Water", 0);
        d.activate(0, heart, small);
        d.settle();
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance smash = d.hand("Fissure", 1);                         // ne cible pas : détruit quand même ?
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(gaia.uid, small.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, small.zone(), "pas détruit au combat");
        assertEquals(8000 - (2300 - 300), d.lp(0), "les dommages restent normaux");
        d.advanceTo(2, Phase.MAIN2);
        assertNotNull(smash);
        d.activate(1, d.hand("Tribute to the Doomed", 1), small);          // cible : pas détruit
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, small.zone(), "un effet qui cible ne le détruit pas");
        d.activate(1, d.hand("Fissure", 1));                                // ne cible pas : détruit
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, small.zone());
    }

    @Test
    void heartOfClearWaterBreaksAt1300Atk() {
        RealDuel d = new RealDuel();
        CardInstance small = d.monster("Kuriboh", 0);                       // 300 ATK
        CardInstance heart = d.hand("Heart of Clear Water", 0);
        d.activate(0, heart, small);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, heart.zone());
        d.activate(0, d.hand("Axe of Despair", 0), small);                  // +1000 → 1300
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, heart.zone(), "ATK ≥ 1300 : détruite");
    }

    // ------------------------------------------------------------------ Smoke Grenade of the Thief

    @Test
    void smokeGrenadeDestroyedByAnEffectWhileEquippedMakesTheOpponentDiscard() {
        RealDuel d = new RealDuel();
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        CardInstance smoke = d.hand("Smoke Grenade of the Thief", 0);
        d.activate(0, smoke, beaver);
        d.settle();
        int hand = d.e.state().player(1).hand().size();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), smoke);
        d.passAll();
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        assertEquals(0, t.player());
        d.ok(0, new Action.Activate(smoke.uid, t.trigger().effectKey(), List.of()));
        d.passAll();
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(0, q.player());
        assertTrue(q.shownIds().stream().noneMatch(id -> id == 0L), "la main adverse est montrée");
        d.ok(0, new Action.Select(List.of(q.candidates().getFirst())));
        d.settle();
        assertEquals(hand + 1 - 1, d.e.state().player(1).hand().size(), "pioche du tour 2, MST jouée, 1 défausse");
    }

    @Test
    void smokeGrenadeSetFaceDownOrLosingItsMonsterDoesNothing() {
        RealDuel d = new RealDuel();
        CardInstance setSmoke = d.setCard("Smoke Grenade of the Thief", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        CardInstance smoke = d.hand("Smoke Grenade of the Thief", 0);
        d.activate(0, smoke, beaver);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), setSmoke);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, setSmoke.zone());
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "Posée face verso : pas équipée");
        d.activate(1, d.hand("Fissure", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, smoke.zone(), "détruite par la règle (plus de monstre)");
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    // ------------------------------------------------------------------ Reinforcement of the Army / Warrior Returning Alive

    @Test
    void reinforcementOfTheArmyOnlyLevel4OrLowerWarriors() {
        RealDuel d = new RealDuel();
        // le Deck : 40 Beaver Warrior (Bêtes-Guerriers) + 2 Guerriers ajoutés
        CardInstance small = d.deck("Celtic Guardian", 0), big = d.deck("Gaia The Fierce Knight", 0);
        CardInstance r = d.hand("Reinforcement of the Army", 0);
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, r);
        d.passAll();
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(List.of(small.uid), q.candidates(), "seul Guerrier de Niveau 4 ou moins : pas Gaia (Niv. 7), pas les Bêtes-Guerriers");
        d.ok(0, new Action.Select(List.of(small.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, small.zone());
        assertEquals(ZoneType.DECK, big.zone());
        assertEquals(hand - 1 + 1, d.e.state().player(0).hand().size());
    }

    @Test
    void reinforcementStillResolvesWhenDestroyedInChainByDustTornado() {
        RealDuel d = new RealDuel();
        CardInstance small = d.deck("Celtic Guardian", 0);
        CardInstance dust = d.setCard("Dust Tornado", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance r = d.hand("Reinforcement of the Army", 0);
        d.activate(0, r);
        d.activate(1, dust, r);                     // Dust Tornado détruit, n'annule pas
        d.passAll();
        d.settle();
        if (d.decision() instanceof PendingDecision.SelectCards) d.ok(0, new Action.Select(List.of(small.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, r.zone());
        assertEquals(ZoneType.HAND, small.zone(), "Magie Normale détruite en chaîne : son effet se résout quand même");
    }

    @Test
    void torrentialTributeAnswersSummonsNotALaterSpell() {
        RealDuel d = new RealDuel();
        CardInstance tt = d.setCard("Torrential Tribute", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance m = d.hand("Celtic Guardian", 0);
        CardInstance r = d.hand("Reinforcement of the Army", 0);
        d.deck("Celtic Guardian", 0);
        d.ok(0, new Action.NormalSummon(m.uid, List.of()));
        assertTrue(d.canUse(1, tt), "répond à l'Invocation");
        d.passAll();
        d.settle();
        d.activate(0, r);
        assertFalse(d.canUse(1, tt), "une Magie activée ensuite n'est pas une Invocation");
    }

    @Test
    void warriorReturningAliveTargetsOnlyYourGraveyardWarriors() {
        RealDuel d = new RealDuel();
        CardInstance w = d.grave("Gaia The Fierce Knight", 0);
        CardInstance notW = d.grave("Beaver Warrior", 0);
        CardInstance theirs = d.grave("Celtic Guardian", 1);
        CardInstance spell = d.hand("The Warrior Returning Alive", 0);
        List<Integer> t = d.offer(0, spell).orElseThrow().targetCandidates();
        assertEquals(List.of(w.uid), t);
        d.activate(0, spell, w);
        d.settle();
        assertEquals(ZoneType.HAND, w.zone());
        assertNotNull(notW);
        assertNotNull(theirs);
    }

    // ------------------------------------------------------------------ A Wingbeat of Giant Dragon

    @Test
    void wingbeatNeedsALevel5DragonAndDestroysEverySpellTrap() {
        RealDuel d = new RealDuel();
        CardInstance wing = d.hand("A Wingbeat of Giant Dragon", 0);
        CardInstance small = d.monster("Petit Dragon", 0);                  // Niv. 2
        assertFalse(d.canUse(0, wing), "pas de Dragon de Niveau 5 ou plus");
        CardInstance big = d.monster("Tri-Horned Dragon", 0);
        CardInstance s1 = d.setCard("Mystical Space Typhoon", 1), s2 = d.setCard("Trap Hole", 0);
        d.activate(0, d.hand("Messenger of Peace", 0));
        d.settle();
        d.activate(0, wing);
        d.settle();
        assertEquals(ZoneType.HAND, big.zone());
        assertEquals(ZoneType.MONSTER_ZONE, small.zone());
        assertEquals(ZoneType.GRAVEYARD, s1.zone());
        assertEquals(ZoneType.GRAVEYARD, s2.zone());
        assertTrue(d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> true).isEmpty());
    }

    // ------------------------------------------------------------------ Dragon's Gunfire

    @Test
    void dragonsGunfireOffersTwoEffectsOnlyWithADragon() {
        RealDuel d = new RealDuel();
        CardInstance gunfire = d.hand("Dragon's Gunfire", 0);
        CardInstance weak = d.monster("Kuriboh", 1);                       // DEF 200
        CardInstance strong = d.monster("Mystic Horseman", 1);             // DEF 1550
        assertFalse(d.canUse(0, gunfire), "pas de Dragon");
        d.monster("Petit Dragon", 0);
        Set<String> keys = new HashSet<>();
        d.e.activatable(0).stream().filter(a -> a.uid() == gunfire.uid).forEach(a -> keys.add(a.effectKey()));
        assertEquals(Set.of("burn", "destroy"), keys);
        assertEquals(List.of(weak.uid), d.offer(0, gunfire, "destroy").orElseThrow().targetCandidates().stream()
                .filter(u -> d.e.state().card(u).controller() == 1).toList());
        d.activate(0, gunfire, "destroy", weak);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, weak.zone());
        assertEquals(ZoneType.MONSTER_ZONE, strong.zone());
        d.activate(0, d.hand("Dragon's Gunfire", 0), "burn");
        d.settle();
        assertEquals(8000 - 800, d.lp(1));
    }

    // ------------------------------------------------------------------ Stamping Destruction

    @Test
    void stampingDestructionDamagesTheDestroyedCardsController() {
        RealDuel d = new RealDuel();
        CardInstance stamp = d.hand("Stamping Destruction", 0);
        CardInstance target = d.setCard("Trap Hole", 1);
        assertFalse(d.canUse(0, stamp));
        d.monster("Petit Dragon", 0);
        d.activate(0, stamp, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, target.zone());
        assertEquals(8000 - 500, d.lp(1));
        // sa propre carte : c'est lui qui prend les dommages
        CardInstance own = d.setCard("Trap Hole", 0);
        d.activate(0, d.hand("Stamping Destruction", 0), own);
        d.settle();
        assertEquals(8000 - 500, d.lp(0));
    }

    // ------------------------------------------------------------------ Fengsheng Mirror

    @Test
    void fengshengMirrorShowsTheHandAndDiscardsOnlyASpirit() {
        RealDuel d = new RealDuel();
        CardInstance spirit = d.hand("Yata-Garasu", 1);
        CardInstance other = d.hand("Pot of Greed", 1);
        d.activate(0, d.hand("Fengsheng Mirror", 0));
        d.passAll();
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertTrue(q.candidates().containsAll(List.of(spirit.uid, other.uid)), "toute la main est montrée");
        assertEquals(1, q.min());
        d.ok(0, new Action.Select(List.of(other.uid)));                      // pas un Spirit : rien n'est défaussé
        d.settle();
        assertEquals(ZoneType.HAND, other.zone());
        d.activate(0, d.hand("Fengsheng Mirror", 0));
        d.passAll();
        d.ok(0, new Action.Select(List.of(spirit.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, spirit.zone());
    }

    @Test
    void fengshengMirrorWithoutSpiritsJustLooks() {
        RealDuel d = new RealDuel();
        d.hand("Pot of Greed", 1);
        d.activate(0, d.hand("Fengsheng Mirror", 0));
        d.passAll();
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(0, q.min(), "aucun Spirit : on regarde seulement");
        d.ok(0, new Action.Select(List.of()));
        d.settle();
    }

    // ------------------------------------------------------------------ Creature Swap

    @Test
    void creatureSwapEachPlayerChoosesAndPositionsAreLocked() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Kuriboh", 0), mine2 = d.monster("Beaver Warrior", 0);
        CardInstance theirs = d.monster("Gaia The Fierce Knight", 1);
        CardInstance swap = d.hand("Creature Swap", 0);
        d.activate(0, swap);
        d.passAll();
        PendingDecision.SelectCards a = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(0, a.player());
        assertEquals(Set.of(mine.uid, mine2.uid), new HashSet<>(a.candidates()));
        d.ok(0, new Action.Select(List.of(mine.uid)));
        PendingDecision.SelectCards b = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(1, b.player(), "l'adversaire choisit lui-même");
        d.ok(1, new Action.Select(List.of(theirs.uid)));
        d.settle();
        assertEquals(1, mine.controller());
        assertEquals(0, theirs.controller());
        assertFalse(d.submit(0, new Action.ChangePosition(theirs.uid)).accepted(), "position bloquée ce tour-ci");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(0, theirs.controller(), "échange permanent");
        assertTrue(d.submit(0, new Action.ChangePosition(theirs.uid)).accepted());
    }

    @Test
    void creatureSwapNeedsMonstersOnBothSides() {
        RealDuel d = new RealDuel();
        CardInstance swap = d.hand("Creature Swap", 0);
        d.monster("Kuriboh", 0);
        assertFalse(d.canUse(0, swap));
    }

    // ------------------------------------------------------------------ Emergency Provisions

    @Test
    void emergencyProvisionsSendsOtherSpellTrapsAsCost() {
        RealDuel d = new RealDuel();
        CardInstance a = d.setCard("Trap Hole", 0), b = d.setCard("Pot of Greed", 0);
        CardInstance provisions = d.setCard("Emergency Provisions", 0);
        assertTrue(d.canUse(0, provisions));
        d.ok(0, new Action.Activate(provisions.uid, "activate", List.of()));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(Set.of(a.uid, b.uid), new HashSet<>(q.candidates()), "pas elle-même");
        d.ok(0, new Action.Select(List.of(a.uid, b.uid)));
        assertEquals(ZoneType.GRAVEYARD, a.zone(), "coût payé dès l'activation");
        d.settle();
        assertEquals(8000 + 2000, d.lp(0));
    }

    @Test
    void emergencyProvisionsNeedsAnotherSpellTrap() {
        RealDuel d = new RealDuel();
        assertFalse(d.canUse(0, d.hand("Emergency Provisions", 0)));
    }

    // ------------------------------------------------------------------ The Puppet Magic of Dark Ruler

    @Test
    void puppetMagicBanishesExactLevelsThenRevivesTheFiend() {
        RealDuel d = new RealDuel();
        CardInstance fiend = d.grave("Summoned Skull", 0);                  // Démon Niv. 6
        CardInstance l4 = d.monster("Beaver Warrior", 0), l2 = d.monster("Petit Dragon", 0), l3 = d.monster("Fairy Guardian", 0);
        CardInstance puppet = d.hand("The Puppet Magic of Dark Ruler", 0);
        d.activate(0, puppet, fiend);
        d.passAll();
        PendingDecision.SelectCards q1 = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(Set.of(l4.uid, l2.uid), new HashSet<>(q1.candidates()), "le Niv. 3 ne permet pas une somme de 6");
        d.ok(0, new Action.Select(List.of(l4.uid)));
        PendingDecision.SelectCards q2 = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(List.of(l2.uid), q2.candidates());
        d.ok(0, new Action.Select(List.of(l2.uid)));
        d.settle();
        assertEquals(ZoneType.BANISHED, l4.zone());
        assertEquals(ZoneType.BANISHED, l2.zone());
        assertEquals(ZoneType.MONSTER_ZONE, l3.zone());
        assertEquals(ZoneType.MONSTER_ZONE, fiend.zone());
    }

    @Test
    void puppetMagicNeedsAnExactSum() {
        RealDuel d = new RealDuel();
        CardInstance fiend = d.grave("Summoned Skull", 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Fairy Guardian", 0);                                    // 4 + 3 ≠ 6
        CardInstance puppet = d.hand("The Puppet Magic of Dark Ruler", 0);
        assertFalse(d.canUse(0, puppet));
        assertNotNull(fiend);
    }

    // ================================================================== 2e partie (mécaniques ajoutées au moteur)

    // ------------------------------------------------------------------ Double Snare

    @Test
    void doubleSnareDestroysOnlyACardThatNegatesTraps() {
        RealDuel d = new RealDuel();
        CardInstance snare = d.hand("Double Snare", 0);
        CardInstance other = d.monster("Gaia The Fierce Knight", 1);
        assertFalse(d.canUse(0, snare), "aucune carte qui annule les Pièges");
        CardInstance jinzo = d.monster("Jinzo", 1);
        assertEquals(List.of(jinzo.uid), d.offer(0, snare).orElseThrow().targetCandidates());
        d.activate(0, snare, jinzo);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, jinzo.zone());
        assertEquals(ZoneType.MONSTER_ZONE, other.zone());
    }

    @Test
    void doubleSnareIgnoresAFaceDownJinzo() {
        RealDuel d = new RealDuel();
        d.monster("Jinzo", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertFalse(d.canUse(0, d.hand("Double Snare", 0)), "face verso : son effet ne s'applique pas");
    }

    // ------------------------------------------------------------------ Magic Reflector

    @Test
    void magicReflectorSavesTheSpellOnceFromAnEffect() {
        RealDuel d = new RealDuel();
        CardInstance messenger = d.hand("Messenger of Peace", 0);
        d.activate(0, messenger);
        d.settle();
        CardInstance reflector = d.hand("Magic Reflector", 0);
        List<Integer> t = d.offer(0, reflector).orElseThrow().targetCandidates();
        assertEquals(List.of(messenger.uid), t, "seulement une Magie face recto que vous contrôlez");
        d.activate(0, reflector, messenger);
        d.settle();
        assertTrue(d.e.viewFor(1).markersOf(messenger.uid).stream().anyMatch(m -> m.key().equals("shown_shield") && m.value() == 1),
                "le compteur est visible par l'adversaire");
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), messenger);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, messenger.zone(), "compteur retiré à la place");
        assertTrue(d.e.viewFor(1).markersOf(messenger.uid).isEmpty());
        d.activate(1, d.hand("Mystical Space Typhoon", 1), messenger);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, messenger.zone(), "plus de compteur");
    }

    @Test
    void magicReflectorCannotTargetTheOpponentsSpellsOrNothing() {
        RealDuel d = new RealDuel();
        CardInstance reflector = d.hand("Magic Reflector", 0);
        assertFalse(d.canUse(0, reflector));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Messenger of Peace", 1));
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(0, reflector), "la Magie de l'adversaire ne compte pas");
    }

    // ------------------------------------------------------------------ Array of Revealing Light

    @Test
    void arrayOfRevealingLightStopsFreshlySummonedMonstersOfTheDeclaredType() {
        RealDuel d = new RealDuel();
        CardInstance old = d.monster("Gaia The Fierce Knight", 0);            // Guerrier déjà là
        CardInstance fresh = d.hand("Celtic Guardian", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Array of Revealing Light", 0));
        d.passAll();
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        int warrior = q.optionKeys().indexOf("ygocraft.race.warrior");
        d.ok(0, new Action.Select(List.of(q.candidates().get(warrior))));
        d.settle();
        d.ok(0, new Action.NormalSummon(fresh.uid, List.of()));
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(fresh.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "Guerrier Invoqué ce tour-ci : pas d'attaque");
        assertTrue(d.submit(0, new Action.DeclareAttack(old.uid, Action.DeclareAttack.DIRECT)).accepted(), "déjà sur le Terrain : attaque");
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        assertTrue(d.submit(0, new Action.DeclareAttack(fresh.uid, Action.DeclareAttack.DIRECT)).accepted(), "tour suivant : attaque");
    }

    // ------------------------------------------------------------------ The Secret of the Bandit

    @Test
    void secretOfTheBanditDiscardsARandomCardForEachBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 0);
        d.hand("Pot of Greed", 1);
        d.hand("Trap Hole", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance secret = d.hand("The Secret of the Bandit", 0);
        d.activate(0, secret, gaia);
        d.settle();
        int hand = d.e.state().player(1).hand().size();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(gaia.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 2300, d.lp(1));
        assertEquals(hand - 1, d.e.state().player(1).hand().size(), "1 carte défaussée au hasard");
    }

    @Test
    void secretOfTheBanditOnlyDuringMainPhase1AndOnlyThatTurn() {
        RealDuel d = new RealDuel();
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 0);
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(d.canUse(0, d.hand("The Secret of the Bandit", 0)), "Main Phase 2 : impossible");
        RealDuel d2 = new RealDuel();
        CardInstance g2 = d2.monster("Gaia The Fierce Knight", 0);
        d2.advanceTo(3, Phase.MAIN1);
        d2.activate(0, d2.hand("The Secret of the Bandit", 0), g2);
        d2.settle();
        d2.advanceTo(5, Phase.MAIN1);
        int hand = d2.e.state().player(1).hand().size();
        d2.toBattle(5);
        d2.ok(0, new Action.DeclareAttack(g2.uid, Action.DeclareAttack.DIRECT));
        d2.settle();
        assertEquals(hand, d2.e.state().player(1).hand().size(), "tour suivant : plus d'effet");
        assertNotNull(gaia);
    }

    // ------------------------------------------------------------------ After the Struggle

    @Test
    void afterTheStruggleDestroysEveryMonsterThatBattledAtTheEndOfTheBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 0);
        CardInstance idle = d.monster("Celtic Guardian", 0);
        CardInstance wall = d.monster("Mystic Horseman", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 1550 : survit au combat
        CardInstance far = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("After the Struggle", 0));
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(gaia.uid, wall.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, wall.zone(), "détruit au combat (2300 > 1550)");
        assertEquals(ZoneType.MONSTER_ZONE, gaia.zone(), "pas encore : à la fin de la Battle Phase");
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(ZoneType.GRAVEYARD, gaia.zone(), "a combattu : détruit à la fin de la Battle Phase");
        assertEquals(ZoneType.MONSTER_ZONE, idle.zone());
        assertEquals(ZoneType.MONSTER_ZONE, far.zone());
    }

    @Test
    void afterTheStruggleOnlyDuringMainPhase1() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(d.canUse(0, d.hand("After the Struggle", 0)));
    }

    // ------------------------------------------------------------------ Super Rejuvenation

    @Test
    void superRejuvenationDrawsForEachDragonTributedOrDiscardedThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance petit = d.monster("Petit Dragon", 0);
        CardInstance notDragon = d.monster("Celtic Guardian", 0);
        CardInstance big = d.hand("Summoned Skull", 0);                     // Niv. 6 : 1 Sacrifice
        CardInstance doomed = d.hand("Tribute to the Doomed", 0);
        CardInstance discarded = d.hand("Tri-Horned Dragon", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(big.uid, List.of(petit.uid)));      // Dragon Sacrifié
        d.settle();
        d.ok(0, new Action.Activate(doomed.uid, "activate", List.of(foe.uid)));
        PendingDecision.SelectCards cost = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(0, new Action.Select(List.of(discarded.uid)));                 // Dragon défaussé (coût)
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, discarded.zone());
        d.activate(0, d.hand("Super Rejuvenation", 0));
        d.settle();
        int hand = d.e.state().player(0).hand().size();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(hand + 2, d.e.state().player(0).hand().size(), "2 Dragons : 2 cartes piochées à l'End Phase");
        assertEquals(ZoneType.MONSTER_ZONE, notDragon.zone());
        assertNotNull(cost);
    }

    @Test
    void superRejuvenationWithoutDragonsDrawsNothing() {
        RealDuel d = new RealDuel();
        CardInstance notDragon = d.monster("Celtic Guardian", 0);
        CardInstance big = d.hand("Summoned Skull", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(big.uid, List.of(notDragon.uid)));
        d.settle();
        d.activate(0, d.hand("Super Rejuvenation", 0));
        d.settle();
        int hand = d.e.state().player(0).hand().size();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(hand, d.e.state().player(0).hand().size());
    }

    // ------------------------------------------------------------------ Second Coin Toss

    /** Lance Barrel Dragon sur ce monstre et renvoie l'invite de Second Coin Toss (ou null). */
    static PendingDecision.SelectCards barrel(RealDuel d, CardInstance barrel, CardInstance target) {
        d.activate(0, barrel, "barrel", target);
        d.passAll();
        return d.decision() instanceof PendingDecision.SelectCards q && "ygocraft.select.second_coin_toss".equals(q.promptKey()) ? q : null;
    }

    @Test
    void secondCoinTossShowsTheResultAndRedoesAllThreeCoins() {
        RealDuel d = new RealDuel(11);
        CardInstance barrel = d.monster("Barrel Dragon", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.activate(0, d.hand("Second Coin Toss", 0));
        d.settle();
        PendingDecision.SelectCards q = barrel(d, barrel, foe);
        assertNotNull(q, "Second Coin Toss propose de relancer");
        assertEquals(0, q.player());
        assertTrue(q.optionKeys().getFirst().matches("ygocraft\\.option\\.coins_keep_[0-3]_of_3"), q.optionKeys().toString());
        assertEquals("ygocraft.option.coin_redo", q.optionKeys().get(1));
        d.ok(0, new Action.Select(List.of(q.candidates().get(1))));         // relancer
        d.settle();
        assertEquals(3, d.events(com.ygocraft.engine.event.DuelEvent.CoinTossed.class).size(), "seulement les 3 pièces finales");
        long heads = d.events(com.ygocraft.engine.event.DuelEvent.CoinTossed.class).stream().filter(c -> c.heads()).count();
        assertEquals(heads >= 2 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, foe.zone());
    }

    @Test
    void secondCoinTossKeepingGivesExactlyTheShownResult() {
        for (long seed = 1; seed <= 8; seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance barrel = d.monster("Barrel Dragon", 0);
            CardInstance foe = d.monster("Beaver Warrior", 1);
            d.activate(0, d.hand("Second Coin Toss", 0));
            d.settle();
            PendingDecision.SelectCards q = barrel(d, barrel, foe);
            int shown = Integer.parseInt(q.optionKeys().getFirst().replaceAll("\\D*_(\\d)_of_3", "$1"));
            d.ok(0, new Action.Select(List.of(q.candidates().getFirst())));     // garder
            d.settle();
            long heads = d.events(com.ygocraft.engine.event.DuelEvent.CoinTossed.class).stream().filter(c -> c.heads()).count();
            assertEquals(shown, heads, "le résultat gardé est celui qui a été montré (seed " + seed + ")");
            assertEquals(shown >= 2 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, foe.zone());
        }
    }

    @Test
    void secondCoinTossOncePerTurnAndOnlyForYourOwnTosses() {
        RealDuel d = new RealDuel(3);
        CardInstance barrel = d.monster("Barrel Dragon", 0);
        CardInstance wizard = d.monster("Time Wizard", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.activate(0, d.hand("Second Coin Toss", 0));
        d.settle();
        PendingDecision.SelectCards q = barrel(d, barrel, foe);
        d.ok(0, new Action.Select(List.of(q.candidates().get(1))));         // utilisé ce tour-ci
        d.settle();
        d.activate(0, wizard);
        d.passAll();
        PendingDecision.SelectCards call = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertNotEquals("ygocraft.select.second_coin_toss", call.promptKey(), "annonce Pile/Face de Time Wizard");
        d.ok(0, new Action.Select(List.of(call.candidates().getFirst())));
        assertFalse(d.decision() instanceof PendingDecision.SelectCards s && "ygocraft.select.second_coin_toss".equals(s.promptKey()),
                "déjà utilisée ce tour-ci");
        d.settle();
        // l'adversaire lance une pièce : Second Coin Toss (joueur 0) ne s'applique pas
        CardInstance foeBarrel = d.monster("Barrel Dragon", 1);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, foeBarrel, "barrel", mine);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.SelectCards s && "ygocraft.select.second_coin_toss".equals(s.promptKey()));
        d.settle();
    }

    @Test
    void withoutSecondCoinTossNoQuestionIsAsked() {
        RealDuel d = new RealDuel(4);
        CardInstance barrel = d.monster("Barrel Dragon", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        assertNull(barrel(d, barrel, foe));
        d.settle();
        assertEquals(3, d.events(com.ygocraft.engine.event.DuelEvent.CoinTossed.class).size());
    }

    // ------------------------------------------------------------------ A Legendary Ocean

    @Test
    void legendaryOceanBoostsWaterAndLowersLevelsInHandAndOnTheField() {
        RealDuel d = new RealDuel();
        CardInstance seadra = d.hand("Spike Seadra", 0);                    // EAU Niv. 5, 1600
        CardInstance mine = d.monster("Bottom Dweller", 0);                 // EAU Niv. 5, 1650
        CardInstance foeWater = d.monster("Spike Seadra", 1);
        CardInstance land = d.monster("Celtic Guardian", 0);
        CardInstance foeHand = d.hand("Misairuzame", 1);
        d.activate(0, d.hand("A Legendary Ocean", 0));
        d.settle();
        assertEquals(1850, d.e.effectiveAtk(mine));
        assertEquals(1800, d.e.effectiveAtk(foeWater), "les monstres EAU des deux joueurs");
        assertEquals(1400, d.e.effectiveAtk(land));
        assertEquals(4, d.e.effectiveLevel(seadra), "Niveau réduit dans la main");
        assertEquals(4, d.e.effectiveLevel(mine), "et sur le Terrain");
        assertEquals(4, d.e.effectiveLevel(foeHand), "aussi dans la main adverse");
        assertEquals(4, d.e.effectiveLevel(land), "pas EAU : inchangé");
        // le client reçoit le Niveau actuel de SA carte en main, jamais celui de la main adverse
        assertEquals(4, d.e.viewFor(0).cards().stream().filter(v -> v.uid() == seadra.uid).findFirst().orElseThrow().level());
        assertEquals(0, d.e.viewFor(0).cards().stream().filter(v -> v.uid() == foeHand.uid).findFirst().orElseThrow().level());
        // Niveau 4 : Invocation Normale SANS Sacrifice
        d.ok(0, new Action.NormalSummon(seadra.uid, List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, seadra.zone());
    }

    @Test
    void legendaryOceanCountsAsUmiForTheLegendaryFisherman() {
        RealDuel d = new RealDuel();
        CardInstance fisher = d.monster("The Legendary Fisherman", 0);
        d.activate(0, d.hand("A Legendary Ocean", 0));
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));                                // Magie : sans effet sur lui (Umi sur le Terrain)
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, fisher.zone(), "A Legendary Ocean compte comme Umi");
    }

    @Test
    void withoutTheOceanTheLevel5NeedsATribute() {
        RealDuel d = new RealDuel();
        CardInstance seadra = d.hand("Spike Seadra", 0);
        assertEquals(5, d.e.effectiveLevel(seadra));
        assertFalse(d.submit(0, new Action.NormalSummon(seadra.uid, List.of())).accepted());
    }

    // ------------------------------------------------------------------ Convulsion of Nature

    @Test
    void convulsionOfNatureTurnsBothDecksOverAndShowsTheirTopCard() {
        RealDuel d = new RealDuel();
        CardInstance bottom0 = d.e.state().player(0).deck().getLast();
        CardInstance bottom1 = d.e.state().player(1).deck().getLast();
        assertTrue(d.e.viewFor(1).cards().stream().noneMatch(v -> v.zone() == ZoneType.DECK), "Decks cachés au départ");
        CardInstance convulsion = d.hand("Convulsion of Nature", 0);
        d.activate(0, convulsion);
        d.settle();
        for (int viewer = 0; viewer < 2; viewer++) {
            List<com.ygocraft.engine.state.CardView> tops = d.e.viewFor(viewer).cards().stream().filter(v -> v.zone() == ZoneType.DECK).toList();
            assertEquals(Set.of(bottom0.uid, bottom1.uid), tops.stream().map(com.ygocraft.engine.state.CardView::uid).collect(java.util.stream.Collectors.toSet()),
                    "les anciennes cartes du dessous sont maintenant visibles par le joueur " + viewer);
            assertTrue(tops.stream().noneMatch(com.ygocraft.engine.state.CardView::hidden));
        }
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, bottom1.zone(), "on pioche la carte visible");
        // la carte quitte le Terrain : les Decks se retournent de nouveau
        d.activate(1, d.hand("Mystical Space Typhoon", 1), convulsion);
        d.settle();
        assertFalse(d.e.state().decksFaceUp());
        assertTrue(d.e.viewFor(0).cards().stream().noneMatch(v -> v.zone() == ZoneType.DECK));
    }

    @Test
    void convulsionOfNatureNegatedByImperialOrder() {
        RealDuel d = new RealDuel();
        d.activate(0, d.hand("Convulsion of Nature", 0));
        d.settle();
        assertTrue(d.e.state().decksFaceUp());
        CardInstance order = d.setCard("Imperial Order", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, order);
        d.settle();
        assertFalse(d.e.state().decksFaceUp(), "effet annulé : Decks remis à l'endroit");
    }
}
