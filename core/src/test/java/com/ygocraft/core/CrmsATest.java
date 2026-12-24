package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Crimson Crisis, lot A. */
class CrmsATest {
    private static final String AMA = "Assault Mode Activate";

    private static boolean on(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.MONSTER_ZONE; }

    private static void synchroSummon(RealDuel d, CardInstance s, CardInstance... mats) {
        d.ok(0, new Action.ProcedureSummon(s.uid, Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
    }

    // ---------------------------------------------------------------- Assault Mode Activate et conditions d'Invocation

    @Test
    void assaultModeActivateTributesASynchroAndSummonsTheMatchingForm() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard(AMA, 0), stardust = d.monster("Stardust Dragon", 0);
        CardInstance upgrade = onDeck(d, "Stardust Dragon/Assault Mode", 0), other = onDeck(d, "Arcanite Magician/Assault Mode", 0);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, stardust));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, upgrade));
        assertTrue(now(d, upgrade).position().isAttack());
        assertEquals(ZoneType.DECK, zone(d, other));
    }

    @Test
    void assaultModeActivateNeedsASynchroWithItsFormInTheDeck() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard(AMA, 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Stardust Dragon", 0);
        onDeck(d, "Arcanite Magician/Assault Mode", 0);
        assertFalse(d.canUse(0, trap), "aucune forme pour Stardust, Beaver n'est pas un Synchro");
    }

    @Test
    void assaultFormsCannotBeNormalSummonedNorRevived() {
        RealDuel d = turn(3);
        for (String name : List.of("Red Dragon Archfiend/Assault Mode", "Doomkaiser Dragon/Assault Mode", "Hyper Psychic Blaster/Assault Mode",
                "Arcanite Magician/Assault Mode", "Stardust Dragon/Assault Mode")) {
            assertFalse(tryNormal(d, 0, d.hand(name, 0)), name);
            CardInstance dead = d.grave(name, 0);
            dead.markProperlySummoned();
            CardInstance reborn = d.hand("Monster Reborn", 0);
            var offer = d.offer(0, reborn);
            assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(dead.uid), name);
        }
    }

    @Test
    void colossalFighterAssaultModeSummonedByActivateSendsWarriors() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard(AMA, 0);
        d.monster("Colossal Fighter", 0);
        CardInstance upgrade = onDeck(d, "Colossal Fighter/Assault Mode", 0);
        onDeck(d, "Speed Warrior", 0);
        d.activate(0, trap);
        d.passAll();
        d.toTrigger(upgrade);
        fire(d, upgrade);
        d.settle();
        assertTrue(on(d, upgrade));
        assertTrue(d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Speed Warrior")).size() == 1);
    }

    // ---------------------------------------------------------------- les formes /Assault Mode

    private static void destroyedFormBringsBack(String form, String base) {
        RealDuel d = turn(3);
        CardInstance assault = d.monster(form, 0), dead = d.grave(base, 0);
        dead.markProperlySummoned();
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, assault);
        d.settle();
        assertTrue(on(d, dead), form);
    }

    @Test
    void eachDestroyedFormBringsBackItsSynchro() {
        destroyedFormBringsBack("Red Dragon Archfiend/Assault Mode", "Red Dragon Archfiend");
        destroyedFormBringsBack("Doomkaiser Dragon/Assault Mode", "Doomkaiser Dragon");
        destroyedFormBringsBack("Hyper Psychic Blaster/Assault Mode", "Hyper Psychic Blaster");
        destroyedFormBringsBack("Arcanite Magician/Assault Mode", "Arcanite Magician");
    }

    @Test
    void reviveNeedsAProperlySummonedSynchro() {
        RealDuel d = turn(3);
        d.monster("Red Dragon Archfiend/Assault Mode", 0);
        d.grave("Red Dragon Archfiend", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertNull(d.onField(0, "Red Dragon Archfiend"));
    }

    @Test
    void archfiendAssaultDestroysEverythingElseAfterAttacking() {
        RealDuel d = turn(3);
        CardInstance rda = d.monster("Red Dragon Archfiend/Assault Mode", 0), mine = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Gemini Elf", 1), other = d.monster("Blue-Eyes White Dragon", 1, DEF);
        attack(d, rda, foe);
        d.settle();
        assertTrue(on(d, rda));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void archfiendAssaultDoesNothingWhenItIsAttacked() {
        RealDuel d = turn(2);
        CardInstance rda = d.monster("Red Dragon Archfiend/Assault Mode", 0), mine = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        attack(d, foe, rda);
        d.settle();
        assertTrue(on(d, mine));
    }

    @Test
    void doomkaiserAssaultRaisesZombiesFromBothGraveyardsNegatedUntilTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard(AMA, 0);
        d.monster("Doomkaiser Dragon", 0);
        CardInstance upgrade = onDeck(d, "Doomkaiser Dragon/Assault Mode", 0);
        CardInstance mine = d.grave("Ryu Kokki", 0), theirs = d.grave("Ryu Kokki", 1), notZombie = d.grave("Gemini Elf", 0);
        d.activate(0, trap);
        d.passAll();
        d.toTrigger(upgrade);
        fire(d, upgrade);
        d.passAll();
        pick(d, mine, theirs);
        d.settle();
        assertTrue(on(d, mine));
        assertTrue(on(d, theirs));
        assertEquals(0, now(d, theirs).controller());
        assertEquals(ZoneType.GRAVEYARD, zone(d, notZombie));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
    }

    @Test
    void hyperPsychicAssaultDrainsTheMonsterItBattled() {
        RealDuel d = turn(3);
        CardInstance blaster = d.monster("Hyper Psychic Blaster/Assault Mode", 0), foe = d.monster("Gemini Elf", 1);
        attack(d, blaster, foe);
        d.settle();
        assertEquals(8000 - (3500 - 1900) - 900, d.lp(1), "dommages de combat puis DEF 900");
        assertEquals(8000 + 1900, d.lp(0), "LP = ATK 1900");
    }

    @Test
    void hyperPsychicAssaultAlsoDrainsWhenAttackedAndSurviving() {
        RealDuel d = turn(2);
        CardInstance blaster = d.monster("Hyper Psychic Blaster/Assault Mode", 0, DEF), foe = d.monster("Gemini Elf", 1);
        attack(d, foe, blaster);
        d.settle();
        assertEquals(8000 - 1100 - 900, d.lp(1), "Elf rebondit sur DEF 3000 (-1100) puis DEF 900");
        assertEquals(9900, d.lp(0));
    }

    @Test
    void arcaniteAssaultGainsCountersAndWipesTheOpponentsField() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard(AMA, 0);
        d.monster("Arcanite Magician", 0);
        CardInstance upgrade = onDeck(d, "Arcanite Magician/Assault Mode", 0);
        CardInstance foe = d.monster("Gemini Elf", 1), set = d.setCard("Mirror Force", 1);
        d.activate(0, trap);
        d.passAll();
        d.settle();
        assertEquals(900 + 2000, d.atk(upgrade));
        d.activate(0, upgrade);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(900, d.atk(upgrade));
        assertFalse(d.canUse(0, upgrade), "plus de compteurs");
    }

    // ---------------------------------------------------------------- Stardust Dragon/Assault Mode

    @Test
    void stardustAssaultNegatesAndReturnsInTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard(AMA, 0);
        d.monster("Stardust Dragon", 0);
        CardInstance upgrade = onDeck(d, "Stardust Dragon/Assault Mode", 0);
        d.activate(0, trap);
        d.settle();
        CardInstance pot = d.hand("Pot of Greed", 0);
        int before = d.handSize(0);
        d.activate(0, pot);
        d.ok(1, new Action.Pass());
        d.activate(0, upgrade);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, upgrade));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
        assertEquals(before - 1, d.handSize(0), "pas de pioche");
        d.toTrigger(upgrade);
        fire(d, upgrade);
        d.settle();
        assertTrue(on(d, upgrade));
    }

    @Test
    void stardustAssaultDoesNotReturnIfItsEffectWasNotUsed() {
        RealDuel d = turn(3);
        CardInstance assault = d.monster("Stardust Dragon/Assault Mode", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, assault));
    }

    @Test
    void stardustAssaultDestroyedBringsBackStardust() {
        RealDuel d = turn(3);
        CardInstance assault = d.monster("Stardust Dragon/Assault Mode", 0), dead = d.grave("Stardust Dragon", 0);
        dead.markProperlySummoned();
        d.activate(0, d.hand("Dark Hole", 0));
        d.ok(1, new Action.Pass());
        d.activate(0, assault);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, assault));
        RealDuel e = turn(3);
        CardInstance a2 = e.monster("Stardust Dragon/Assault Mode", 0), dead2 = e.grave("Stardust Dragon", 0);
        dead2.markProperlySummoned();
        e.activate(0, e.hand("Dark Hole", 0));
        e.passAll();
        fire(e, a2, dead2);
        e.settle();
        assertTrue(on(e, dead2));
    }

    // ---------------------------------------------------------------- cartes de soutien

    @Test
    void assaultOverloadBurnsBothPlayers() {
        RealDuel d = turn(3);
        CardInstance spell = d.setCard("Assault Overload", 0);
        assertFalse(d.canUse(0, spell));
        CardInstance m = d.monster("Red Dragon Archfiend/Assault Mode", 0);
        d.activate(0, spell);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
        assertEquals(8000 - 2000, d.lp(0));
        assertEquals(8000 - 2000, d.lp(1));
    }

    @Test
    void assaultTeleportReturnsAFormAndDrawsTwo() {
        RealDuel d = turn(3);
        CardInstance spell = d.hand("Assault Teleport", 0);
        assertFalse(d.canUse(0, spell));
        d.hand("Arcanite Magician/Assault Mode", 0);
        int before = d.handSize(0);
        d.activate(0, spell);
        d.settle();
        assertEquals(before - 2 + 2, d.handSize(0));
        assertEquals(1, d.e.state().player(0).deck().stream().filter(c -> c.data.name().contains("/Assault Mode")).count()
                + d.e.state().player(0).hand().stream().filter(c -> c.data.name().contains("/Assault Mode")).count());
    }

    @Test
    void assaultRevivalBringsAFormBackNegatedUntributableAndBanishedWhenItLeaves() {
        RealDuel d = turn(3);
        CardInstance spell = d.setCard("Assault Revival", 0), activate = d.grave(AMA, 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        CardInstance form = d.grave("Arcanite Magician/Assault Mode", 0);
        d.activate(0, spell);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, activate));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
        assertTrue(on(d, form));
        assertEquals(900, d.atk(form), "effets annulés : ni compteurs ni bonus");
        assertFalse(d.submit(0, new Action.NormalSummon(d.hand("Summoned Skull", 0).uid, List.of(form.uid))).accepted(), "pas de Sacrifice");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, form));
    }

    @Test
    void assaultRevivalCanBringBackAFormItJustDestroyed() {
        RealDuel d = turn(3);
        CardInstance spell = d.setCard("Assault Revival", 0);
        d.grave(AMA, 0);
        CardInstance form = d.monster("Hyper Psychic Blaster/Assault Mode", 0);
        d.activate(0, spell);
        d.settle();
        assertTrue(on(d, form));
    }

    @Test
    void assaultRevivalNeedsAnActivateInTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance spell = d.setCard("Assault Revival", 0);
        d.grave("Arcanite Magician/Assault Mode", 0);
        assertFalse(d.canUse(0, spell));
    }

    @Test
    void assaultSlashNeedsAFormAndDestroysOnlyFaceUpMonsters() {
        RealDuel d = turn(3);
        CardInstance slash = d.setCard("Assault Slash", 0);
        d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, slash));
        CardInstance form = d.monster("Red Dragon Archfiend/Assault Mode", 0), hidden = d.monster("Beaver Warrior", 1, DOWN);
        d.activate(0, slash);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, form));
        assertTrue(on(d, hidden));
        assertNull(d.onField(1, "Gemini Elf"));
    }

    @Test
    void assaultCounterNegatesSpellsAndMonsterEffects() {
        RealDuel d = turn(2);
        CardInstance counter = d.setCard("Assault Counter", 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        assertFalse(d.canUse(0, counter), "sans forme");
        d.settle();
        d.monster("Red Dragon Archfiend/Assault Mode", 0);
        CardInstance second = d.hand("Pot of Greed", 1);
        int hand = d.handSize(1);
        d.activate(1, second);
        d.activate(0, counter);
        d.settle();
        assertEquals(hand - 1, d.handSize(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, second));
    }

    @Test
    void assaultArmorEquipsALoneWarriorAndLetsItAttackTwice() {
        RealDuel d = turn(3);
        CardInstance armor = d.hand("Assault Armor", 0), warrior = d.monster("Speed Warrior", 0);
        CardInstance second = d.monster("Gemini Elf", 0);
        assertFalse(d.canUse(0, armor), "pas le seul monstre");
        d.e.state().moveCard(second, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, armor, warrior);
        d.settle();
        int base = 900;
        assertEquals(base + 300, d.atk(warrior));
        d.activate(0, armor);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, armor));
        assertEquals(base, d.atk(warrior));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(warrior.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.ok(0, new Action.DeclareAttack(warrior.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 2 * base, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(warrior.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void assaultArmorFallsOffWhenTheWarriorIsNoLongerAlone() {
        RealDuel d = turn(3);
        CardInstance armor = d.hand("Assault Armor", 0), warrior = d.monster("Speed Warrior", 0);
        d.activate(0, armor, warrior);
        d.settle();
        normal(d, 0, d.hand("Gemini Elf", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, armor));
    }

    @Test
    void assaultMercenaryPaysWithAnActivateAndDestroysASpellOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance merc = d.monster("Assault Mercenary", 0), set = d.setCard("Mirror Force", 1), other = d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, merc));
        CardInstance fuel = d.grave(AMA, 0);
        d.hand(AMA, 0);
        d.activate(0, merc, set);
        pick(d, fuel);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(1, d.e.state().player(0).deck().stream().filter(c -> c.data.name().equals(AMA)).count());
        assertFalse(d.canUse(0, merc), "une fois par tour");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, other));
    }

    @Test
    void assaultBeastIsDiscardedToSearchTheActivate() {
        RealDuel d = turn(3);
        CardInstance beast = d.hand("Assault Beast", 0);
        assertFalse(d.canUse(0, beast), "rien à chercher");
        onDeck(d, AMA, 0);
        d.activate(0, beast);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
        assertEquals(1, d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals(AMA)).count());
    }

    // ---------------------------------------------------------------- Synchros

    @Test
    void doomkaiserAssaultZombiesHaveTheirEffectsNegated() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard(AMA, 0);
        d.monster("Doomkaiser Dragon", 0);
        CardInstance upgrade = onDeck(d, "Doomkaiser Dragon/Assault Mode", 0), turtle = d.grave("Pyramid Turtle", 0);
        onDeck(d, "Ryu Kokki", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.activate(0, trap);
        d.passAll();
        d.toTrigger(upgrade);
        fire(d, upgrade);
        d.passAll();
        pick(d, turtle);
        d.settle();
        attack(d, turtle, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, turtle));
        assertNull(d.onField(0, "Ryu Kokki"), "l'effet de Pyramid Turtle est annulé");
    }

    @Test
    void arcaniteMagicianSynchroSummonedDestroysUsingCounters() {
        RealDuel d = turn(3);
        CardInstance magician = extra(d, "Arcanite Magician", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), caster = d.monster("Skilled Dark Magician", 0);
        CardInstance foe = d.monster("Gemini Elf", 1), set = d.setCard("Mirror Force", 1);
        int sum = tuner.data.monster().level() + caster.data.monster().level();
        synchroSummon(d, magician, tuner, caster);
        d.settle();
        assertEquals(7, sum);
        assertEquals(400 + 2000, d.atk(magician));
        d.activate(0, magician, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        d.activate(0, magician, set);
        d.settle();
        assertEquals(400, d.atk(magician));
        assertFalse(d.canUse(0, magician));
    }

    @Test
    void synchroMaterialRules() {
        var rda = RealDuel.card("Arcanite Magician");
        var sea = RealDuel.card("Sea Dragon Lord Gishilnodon");
        var golgar = RealDuel.card("Cosmic Fortress Gol'gar");
        var hpb = RealDuel.card("Hyper Psychic Blaster");
        var junk = RealDuel.card("Junk Synchron");                 // Niveau 3, Guerrier
        var beaver = RealDuel.card("Beaver Warrior");              // Niveau 4
        assertFalse(MaterialRules.synchro(rda, List.of(junk, beaver)), "non-Tuner Magicien");
        assertFalse(MaterialRules.synchro(hpb, List.of(junk, RealDuel.card("Gemini Elf"), junk)), "non-Tuner Psychic");
        assertFalse(MaterialRules.synchro(sea, List.of(junk, RealDuel.card("Skilled Dark Magician"))), "Niveau 3 non-Tuner");
        assertTrue(MaterialRules.synchro(sea, List.of(RealDuel.card("Plaguespreader Zombie"), junk), List.of(2, 3), List.of(true, false)));
        assertFalse(MaterialRules.synchro(sea, List.of(junk, beaver), List.of(1, 4), List.of(true, false)));
        assertFalse(MaterialRules.synchro(golgar, List.of(RealDuel.card("Alien Ammonite"), beaver), List.of(1, 4), List.of(true, false)));
        assertTrue(MaterialRules.synchro(golgar, List.of(RealDuel.card("Alien Ammonite"), RealDuel.card("Alien Warrior")), List.of(1, 4), List.of(true, false)));
        assertFalse(MaterialRules.synchro(golgar, List.of(junk, RealDuel.card("Alien Warrior")), List.of(1, 4), List.of(true, false)), "Alien Ammonite");
    }

    @Test
    void hyperPsychicBlasterPiercesAndGainsTheSurplus() {
        RealDuel d = turn(3);
        CardInstance blaster = d.monster("Hyper Psychic Blaster", 0), foe = d.monster("Gemini Elf", 1, DEF);
        attack(d, blaster, foe);
        d.settle();
        assertEquals(8000 - 2100, d.lp(1));
        assertEquals(8000 + 2100, d.lp(0), "3000 - DEF 900, d'après les valeurs d'origine une fois parti");
    }

    @Test
    void hyperPsychicBlasterGainsNothingAgainstAttackPosition() {
        RealDuel d = turn(3);
        CardInstance blaster = d.monster("Hyper Psychic Blaster", 0), foe = d.monster("Gemini Elf", 1);
        attack(d, blaster, foe);
        d.settle();
        assertEquals(8000, d.lp(0));
    }

    @Test
    void darkStrikeFighterTributesForDamageOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance fighter = d.monster("Dark Strike Fighter", 0), beaver = d.monster("Beaver Warrior", 0);
        d.monster("Gemini Elf", 0);
        d.activate(0, fighter);
        pick(d, beaver);
        d.settle();
        assertEquals(8000 - 800, d.lp(1));
        assertFalse(d.canUse(0, fighter));
    }

    @Test
    void golgarReturnsSpellsForACountersThenSpendsTwoToDestroy() {
        RealDuel d = turn(3);
        CardInstance golgar = d.monster("Cosmic Fortress Gol'gar", 0), mine = d.setCard("Mirror Force", 0), theirs = d.setCard("Mirror Force", 1);
        CardInstance foe = d.monster("Gemini Elf", 1);
        mine.setFaceUp(true);
        theirs.setFaceUp(true);
        assertFalse(d.canUse(0, golgar) && d.offer(0, golgar, "purge").isPresent(), "pas de Compteurs A");
        d.activate(0, golgar, "recall", mine, theirs);
        for (int i = 0; i < 2; i++) pick(d, foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mine));
        assertEquals(ZoneType.HAND, zone(d, theirs));
        assertEquals(1, d.e.viewFor(0).markersOf(foe.uid).stream().filter(m -> m.toString().contains("2")).count());
        d.activate(0, golgar, "purge", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertFalse(d.canUse(0, golgar), "une fois par tour chacun");
    }

    @Test
    void assaultCounterNegatesAMonsterEffectAndATrap() {
        RealDuel d = turn(2);
        d.monster("Red Dragon Archfiend/Assault Mode", 0);
        CardInstance counter = d.setCard("Assault Counter", 0), second = d.setCard("Assault Counter", 0);
        CardInstance fighter = d.monster("Dark Strike Fighter", 1), fodder = d.monster("Beaver Warrior", 1);
        d.activate(1, fighter);
        pick(d, fodder);
        d.activate(0, counter);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fighter));
        assertEquals(8000, d.lp(0));
        CardInstance jar = d.setCard("Jar of Greed", 1);
        int hand = d.handSize(1);
        d.activate(1, jar);
        d.activate(0, second);
        d.settle();
        assertEquals(hand, d.handSize(1));
    }

    @Test
    void assaultArmorRefusesNonWarriors() {
        RealDuel d = turn(3);
        CardInstance armor = d.hand("Assault Armor", 0);
        d.monster("Gemini Elf", 0);
        assertFalse(d.canUse(0, armor));
    }

    @Test
    void darkStrikeFighterOnlyInMainPhaseOne() {
        RealDuel d = turn(3);
        CardInstance fighter = d.monster("Dark Strike Fighter", 0);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertFalse(d.canUse(0, fighter));
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {AMA, "Stardust Dragon/Assault Mode", "Red Dragon Archfiend/Assault Mode", "Doomkaiser Dragon/Assault Mode",
                "Hyper Psychic Blaster/Assault Mode", "Arcanite Magician/Assault Mode", "Colossal Fighter/Assault Mode", "Colossal Fighter",
                "Stardust Dragon", "Red Dragon Archfiend", "Arcanite Magician", "Doomkaiser Dragon", "Hyper Psychic Blaster",
                "Assault Overload", "Assault Teleport", "Assault Revival", "Assault Slash", "Assault Counter", "Assault Armor",
                "Assault Mercenary", "Assault Beast", "Dark Strike Fighter", "Cosmic Fortress Gol'gar", "Alien Ammonite", "Alien Warrior",
                "Ryu Kokki", "Speed Warrior", "Junk Synchron", "Krebons", "Apprentice Magician", "Mystical Space Typhoon"};
        String[] extra = {"Stardust Dragon", "Red Dragon Archfiend", "Arcanite Magician", "Doomkaiser Dragon", "Hyper Psychic Blaster", "Colossal Fighter", "Dark Strike Fighter", "Cosmic Fortress Gol'gar"};
        FocusFuzzTest.run(240, 730000, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) {
                String n = cards[rng.nextInt(cards.length)];
                if (!java.util.Arrays.asList(extra).contains(n)) ids.add(RealDuel.card(n).id());
            }
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(extra).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
