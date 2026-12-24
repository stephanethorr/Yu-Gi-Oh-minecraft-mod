package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ANPR → TF04, lot E : un test par carte au moins. */
class AnprLotETest {

    // ---------------------------------------------------------------- Sabre X

    @Test
    void gardestrikeNeedsTwoXSabersInGraveAndNoMonster() {
        RealDuel d = turn(1);
        CardInstance g = d.hand("XX-Saber Gardestrike", 0);
        d.grave("X-Saber Airbellum", 0);
        assertFalse(tryProcedure(d, 0, g));
        d.grave("X-Saber Galahad", 0);
        CardInstance m = d.monster("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, g), "il contrôle un monstre");
        d.e.state().moveCard(m, ZoneType.GRAVEYARD, 0, -1);
        procedure(d, 0, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
    }

    @Test
    void faultrollOnlyByItsProcedureThenRevivesLowXSaber() {
        RealDuel d = turn(1);
        CardInstance f = d.hand("XX-Saber Faultroll", 0);
        assertFalse(tryNormal(d, 0, f));
        d.monster("X-Saber Airbellum", 0);
        assertFalse(tryProcedure(d, 0, f), "un seul Sabre X");
        d.monster("X-Saber Galahad", 0);
        CardInstance low = d.grave("XX-Saber Ragigura", 0), big = d.grave("XX-Saber Gottoms", 0);
        procedure(d, 0, f);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
        assertThrows(AssertionError.class, () -> d.activate(0, now(d, f), big), "Niveau 9 pas ciblable");
        d.activate(0, now(d, f), low);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, low));
        assertFalse(d.canUse(0, now(d, f)), "une fois par tour");
        // Ragigura Invoqué Spécialement peut reprendre un Sabre X
    }

    @Test
    void faultrollCannotBeRevived() {
        RealDuel d = turn(1);
        CardInstance f = d.grave("XX-Saber Faultroll", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(f.uid));
    }

    @Test
    void ragiguraRecoversAnXSaberOnSummon() {
        RealDuel d = turn(1);
        CardInstance r = d.hand("XX-Saber Ragigura", 0), old = d.grave("XX-Saber Faultroll", 0);
        normal(d, 0, r);
        fire(d, now(d, r), "recover", old);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, old));
    }

    @Test
    void ragiguraWorksOnSpecialSummonAndIsOptional() {
        RealDuel d = turn(1);
        CardInstance r = d.grave("XX-Saber Ragigura", 0), old = d.grave("X-Saber Airbellum", 0);
        d.activate(0, d.hand("Monster Reborn", 0), r);
        option(d, 0);
        fire(d, now(d, r), "recover", old);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, old));
    }

    @Test
    void gottomsNeedsEarthNonTunersAndDiscards() {
        RealDuel d = turn(1);
        CardInstance g = extra(d, "XX-Saber Gottoms", 0);
        CardInstance tuner = d.monster("X-Saber Airbellum", 0), earth = d.monster("XX-Saber Faultroll", 0);
        SynchroTest.synchro(d, g, tuner, earth);      // 3 + 6 = 9
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        CardInstance fodder = d.monster("X-Saber Galahad", 0);
        int hand = d.handSize(1);
        d.activate(0, now(d, g));
        pick(d, fodder);
        d.settle();
        assertEquals(hand - 1, d.handSize(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
    }

    @Test
    void gottomsRefusesANonEarthMaterial() {
        RealDuel d = turn(1);
        CardInstance g = extra(d, "XX-Saber Gottoms", 0);
        CardInstance tuner = d.monster("X-Saber Airbellum", 0), dragon = d.monster("Red-Eyes Black Dragon", 0);   // 3 + 7 = 10
        CardInstance dark = d.monster("Summoned Skull", 0);                                                        // 3 + 6 = 9, DARK
        assertFalse(d.submit(0, SynchroTest.summonOf(g, tuner, dark)).accepted());
        assertFalse(d.submit(0, SynchroTest.summonOf(g, tuner, dragon)).accepted());
    }

    @Test
    void gottomsNoActivationWithoutOpponentHand() {
        RealDuel d = turn(1);
        CardInstance g = d.monster("XX-Saber Gottoms", 0);
        emptyHand(d, 1);
        assertFalse(d.canUse(0, g));
    }

    @Test
    void fulhelmknightNegatesOneAttackOnce() {
        RealDuel d = turn(2);
        CardInstance knight = d.monster("XX-Saber Fulhelmknight", 0), a = d.monster("Summoned Skull", 1), b = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, a, knight);
        fire(d, knight, "parry", a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        attack(d, b, knight);                       // 1200 < 1300 : Beaver est détruit, pas de 2e annulation
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == knight.uid, "une seule fois");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void fulhelmknightRevivesAfterKillingADefender() {
        RealDuel d = turn(3);
        CardInstance knight = d.monster("XX-Saber Fulhelmknight", 0), weak = d.monster("Kuriboh", 1, DOWN);
        CardInstance low = d.grave("XX-Saber Ragigura", 0);
        d.toBattle(3);
        attack(d, knight, weak);
        fire(d, knight, "recall", low);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, low));
    }

    @Test
    void fulhelmknightDoesNotReviveAfterKillingAnAttacker() {
        RealDuel d = turn(3);
        CardInstance knight = d.monster("XX-Saber Fulhelmknight", 0), weak = d.monster("Kuriboh", 1);
        CardInstance low = d.grave("XX-Saber Ragigura", 0);
        d.toBattle(3);
        attack(d, knight, weak);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, low));
    }

    @Test
    void swordOfSparklesDestroysAfterAKillAndComesBack() {
        RealDuel d = turn(3);
        CardInstance saber = d.monster("X-Saber Galahad", 0), prey = d.monster("Kuriboh", 1), other = d.monster("Summoned Skull", 1);
        CardInstance sword = d.hand("Sword of Sparkles", 0);
        CardInstance notSaber = d.monster("Beaver Warrior", 0);
        assertThrows(AssertionError.class, () -> d.activate(0, sword, notSaber));
        d.activate(0, sword, saber);
        d.passAll();
        d.toBattle(3);
        attack(d, saber, prey);
        fire(d, now(d, sword), "slash");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        d.e.state().moveCard(now(d, sword), ZoneType.GRAVEYARD, 0, -1);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, now(d, sword), "grave_return");
        pick(d, notSaber);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, notSaber));
        assertEquals("Sword of Sparkles", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void atOneWithTheSwordOnlyWithALoneXSaberAndDraws() {
        RealDuel d = turn(3);
        CardInstance saber = d.monster("X-Saber Galahad", 0), prey = d.monster("Kuriboh", 1);
        CardInstance trap = d.setCard("At One With the Sword", 0);
        CardInstance extra = d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, trap), "deux monstres");
        d.e.state().moveCard(extra, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, trap, saber);
        d.settle();
        assertEquals(1800 + 800, d.atk(saber));
        int hand = d.handSize(0);
        d.toBattle(3);
        attack(d, saber, prey);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void axelDrawsWhenASaberDiesInBattle() {
        RealDuel d = turn(3);
        d.monster("X-Saber Axel", 0, DEF);
        CardInstance saber = d.monster("X-Saber Galahad", 0), killer = d.monster("Summoned Skull", 1);
        int hand = d.handSize(0);
        d.toBattle(3);
        attack(d, saber, killer);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, saber));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void axelIgnoresOtherDeathsAndItsOwn() {
        RealDuel d = turn(3);
        CardInstance axel = d.monster("X-Saber Axel", 0), prey = d.monster("Summoned Skull", 1);
        int hand = d.handSize(0);
        d.toBattle(3);
        attack(d, axel, prey);
        d.settle();
        assertEquals(hand, d.handSize(0));
    }

    @Test
    void uruzSendsTheKillToTheDeckTop() {
        RealDuel d = turn(3);
        CardInstance uruz = d.monster("X-Saber Uruz", 0), prey = d.monster("Kuriboh", 1);
        d.toBattle(3);
        attack(d, uruz, prey);
        fire(d, uruz, "bury");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, uruz));
        assertEquals("Kuriboh", d.e.state().player(1).deck().getFirst().data.name());
    }

    @Test
    void saberSlashDestroysExactlyAsManyFaceUpCards() {
        RealDuel d = turn(1);
        CardInstance slash = d.hand("Saber Slash", 0);
        d.monster("X-Saber Galahad", 0);
        d.monster("X-Saber Airbellum", 0, DEF);      // ne compte pas
        CardInstance a = d.monster("Summoned Skull", 1), b = d.monster("Kuriboh", 1);
        d.activate(0, slash);
        pick(d, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test
    void saberSlashNeedsAnAttackPositionXSaber() {
        RealDuel d = turn(1);
        CardInstance slash = d.hand("Saber Slash", 0);
        d.monster("X-Saber Airbellum", 0, DEF);
        d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, slash));
    }

    // ---------------------------------------------------------------- Cloche de Feu

    @Test
    void firedogRecruitsAfterAKillButNotItself() {
        RealDuel d = turn(3);
        CardInstance dog = d.monster("Flamvell Firedog", 0), prey = d.monster("Kuriboh", 1);
        CardInstance next = d.deck("Flamvell Magician", 0);
        d.deck("Flamvell Firedog", 0);
        d.toBattle(3);
        attack(d, dog, prey);
        fire(d, dog, "summon");
        pick(d, next);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
    }

    @Test
    void flamvellCounterNegatesASpellByBanishing() {
        RealDuel d = turn(2);
        CardInstance counter = d.setCard("Flamvell Counter", 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        CardInstance fuel = d.grave("Flamvell Magician", 0);
        int hand = d.handSize(1);
        d.activate(1, pot);
        d.activate(0, counter);
        pick(d, fuel);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fuel));
        assertEquals(hand - 1, d.handSize(1), "aucune pioche");
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
    }

    @Test
    void flamvellCounterNeedsExactly200Def() {
        RealDuel d = turn(2);
        CardInstance counter = d.setCard("Flamvell Counter", 0);
        d.grave("Kuriboh", 0);
        d.grave("Flame Swordsman", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        assertFalse(d.canUse(0, counter));
    }

    @Test
    void commandoNeedsAFlamvellTributeAndBurns() {
        RealDuel d = turn(1);
        CardInstance c = d.hand("Flamvell Commando", 0);
        CardInstance other = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(c.uid, java.util.List.of(other.uid))).accepted());
        assertFalse(d.submit(0, new Action.SetMonster(c.uid, java.util.List.of(other.uid))).accepted(), "Pose comprise");
        CardInstance fl = d.monster("Flamvell Magician", 0);
        normal(d, 0, c, fl);
        d.settle();
        CardInstance fuel = d.grave("Flamvell Firedog", 0);
        d.activate(0, now(d, c));
        pick(d, fuel);
        d.settle();
        assertEquals(8000 - 1900, d.lp(1));
        assertEquals(ZoneType.BANISHED, zone(d, fuel));
        assertFalse(d.canUse(0, now(d, c)));
    }

    @Test
    void commandoCannotBeRevived() {
        RealDuel d = turn(1);
        CardInstance c = d.grave("Flamvell Commando", 0);
        var offer = d.offer(0, d.hand("Monster Reborn", 0));
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(c.uid));
    }

    @Test
    void dragnovBurnsThenSearchesAnother() {
        RealDuel d = turn(3);
        CardInstance drag = d.monster("Flamvell Dragnov", 0), killer = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, drag, killer);
        d.settle();
        assertEquals(8000 - 500, d.lp(1));
        d.advanceTo(3, Phase.MAIN2);
        CardInstance other = d.deck("Flamvell Dragnov", 0);
        assertFalse(d.canUse(0, now(d, drag)), "aucun monstre FEU");
        CardInstance fire = d.monster("Flamvell Magician", 0);
        d.activate(0, now(d, drag), "grave_search");
        pick(d, fire);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fire));
        assertEquals(ZoneType.BANISHED, zone(d, drag));
        assertEquals(1, d.where(0, ZoneType.HAND, x -> x.data.name().equals("Flamvell Dragnov")).size());
    }

    @Test
    void flamvellMagicianGrowsWithAllyOfJustice() {
        RealDuel d = turn(1);
        CardInstance m = d.monster("Flamvell Magician", 0);
        assertEquals(1400, d.atk(m));
        d.monster("Ally of Justice Catastor", 0);
        assertEquals(1800, d.atk(m));
    }

    @Test
    void uruquizasPiercesAndGrows() {
        RealDuel d = turn(3);
        CardInstance u = d.monster("Flamvell Uruquizas", 0), wall = d.monster("Kuriboh", 1, DEF);
        d.toBattle(3);
        attack(d, u, wall);
        d.settle();
        assertEquals(8000 - (2100 - 200), d.lp(1));
        assertEquals(2400, d.atk(u));
    }

    // ---------------------------------------------------------------- Barrière de Glace

    @Test
    void blizzedDrawsWhenDestroyedByBattle() {
        RealDuel d = turn(3);
        CardInstance b = d.monster("Blizzed, Defender of the Ice Barrier", 0), killer = d.monster("Summoned Skull", 1);
        int hand = d.handSize(0);
        d.toBattle(3);
        attack(d, b, killer);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void cryomancerStopsLevelFourWithAnotherIceBarrier() {
        RealDuel d = turn(2);
        CardInstance cryo = d.monster("Cryomancer of the Ice Barrier", 0, DEF);
        CardInstance four = d.monster("Gemini Elf", 1), small = d.monster("Kuriboh", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(four.uid, cryo.uid));       // seul : permis
        d.settle();
        RealDuel d2 = turn(2);
        CardInstance other = d2.monster("Blizzed, Defender of the Ice Barrier", 0, DEF);
        d2.monster("Cryomancer of the Ice Barrier", 0, DEF);
        CardInstance big = d2.monster("Gemini Elf", 1), little = d2.monster("Kuriboh", 1);
        d2.toBattle(2);
        assertFalse(d2.submit(1, new Action.DeclareAttack(big.uid, other.uid)).accepted());
        d2.ok(1, new Action.DeclareAttack(little.uid, other.uid));
    }

    @Test
    void brionacDiscardsThenBouncesAsManyOncePerTurn() {
        RealDuel d = turn(1);
        CardInstance bri = d.monster("Brionac, Dragon of the Ice Barrier", 0), a = d.monster("Summoned Skull", 1), b = d.monster("Kuriboh", 1),
                c = d.setCard("Pot of Greed", 1);
        CardInstance h1 = d.hand("Beaver Warrior", 0), h2 = d.hand("Kuriboh", 0);
        d.activate(0, bri);
        pick(d, h1, h2);
        var s = (PendingDecision.SelectCards) d.decision();
        assertFalse(d.submit(0, new Action.Select(java.util.List.of(a.uid))).accepted(), "autant que défaussées");
        d.ok(0, new Action.Select(java.util.List.of(a.uid, c.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, c));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, h1));
        assertFalse(d.canUse(0, bri));
    }

    // ---------------------------------------------------------------- Vallée de Brume

    @Test
    void thunderbirdComesBackButCannotAttackThatTurn() {
        RealDuel d = turn(3);
        CardInstance bird = d.monster("Mist Valley Thunderbird", 0), shaman = d.monster("Mist Valley Shaman", 0);
        d.activate(0, shaman);
        pick(d, bird);
        d.settle();
        assertEquals(1700, d.atk(shaman));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bird));
        assertFalse(d.canUse(0, now(d, shaman)), "une fois par tour");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(bird.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1200, d.atk(shaman), "jusqu'à la End Phase");
    }

    @Test
    void thunderbirdFaceDownStaysInHandAndShamanNeedsAnotherMonster() {
        RealDuel d = turn(3);
        CardInstance shaman = d.monster("Mist Valley Shaman", 0);
        assertFalse(d.canUse(0, shaman));
        CardInstance bird = d.monster("Mist Valley Thunderbird", 0, DOWN);
        d.activate(0, shaman);
        pick(d, bird);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, bird));
    }

    @Test
    void soldierBouncesASurvivorAfterBattle() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Mist Valley Soldier", 0), wall = d.monster("Kuriboh", 1, DEF);
        CardInstance big = d.monster("Big Shield Gardna", 1, DEF);
        d.toBattle(3);
        attack(d, s, big);                               // 1700 contre 2600 en Défense
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
    }

    // ---------------------------------------------------------------- Aile Noire

    @Test
    void mistralZeroesTheNextBattleDamageThisTurnOnly() {
        RealDuel d = turn(2);
        CardInstance mistral = d.monster("Blackwing - Mistral the Silver Shield", 0), a = d.monster("Summoned Skull", 1),
                b = d.monster("Gemini Elf", 1), c = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, a, mistral);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mistral));
        int lp = d.lp(0);
        attack(d, b, null);
        d.settle();
        assertEquals(lp, d.lp(0), "prochains dommages annulés");
        attack(d, c, null);
        d.settle();
        assertEquals(lp - 1200, d.lp(0), "une seule fois");
    }

    @Test
    void mistralShieldEndsWithTheTurn() {
        RealDuel d = turn(1);
        CardInstance mistral = d.monster("Blackwing - Mistral the Silver Shield", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mistral));
        CardInstance a = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, a, null);
        d.settle();
        assertEquals(8000 - 1900, d.lp(0));
    }

    @Test
    void vayuCannotBeSynchroMaterialOnField() {
        RealDuel d = turn(1);
        CardInstance s = extra(d, "Blackwing Armed Wing", 0);
        CardInstance vayu = d.monster("Blackwing - Vayu the Emblem of Honor", 0), sirocco = d.monster("Blackwing - Sirocco the Dawn", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(s, vayu, sirocco)).accepted());
    }

    @Test
    void vayuBanishesFromGraveToBringASynchroWithNegatedEffects() {
        RealDuel d = turn(1);
        CardInstance vayu = d.grave("Blackwing - Vayu the Emblem of Honor", 0), sirocco = d.grave("Blackwing - Sirocco the Dawn", 0);
        CardInstance wrong = extra(d, "Blackwing - Silverwind the Ascendant", 0), ok = extra(d, "Blackwing Armed Wing", 0);   // 1 + 5 = 6
        d.activate(0, vayu, sirocco);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, vayu));
        assertEquals(ZoneType.BANISHED, zone(d, sirocco));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ok));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, wrong));
        assertTrue(d.e.state().card(ok.uid).isFaceUp());
        assertFalse(d.canUse(0, now(d, ok)), "effets annulés");
    }

    @Test
    void vayuNeedsAMatchingSynchro() {
        RealDuel d = turn(1);
        CardInstance vayu = d.grave("Blackwing - Vayu the Emblem of Honor", 0);
        d.grave("Blackwing - Sirocco the Dawn", 0);
        assertFalse(d.canUse(0, vayu));
    }

    @Test
    void faneAttacksDirectlyAndTurnsAMonsterToDefense() {
        RealDuel d = turn(3);
        CardInstance fane = d.monster("Blackwing - Fane the Steel Chain", 0), foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, fane, null);
        d.settle();
        assertEquals(8000 - 500, d.lp(1));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, foe).position());
    }

    @Test
    void silverwindDestroysTwoWeakDefendersAndSkipsBattle() {
        RealDuel d = turn(1);
        CardInstance s = extra(d, "Blackwing - Silverwind the Ascendant", 0);
        CardInstance tuner = d.monster("Blackwing - Gale the Whirlwind", 0), one = d.monster("Blackwing - Bora the Spear", 0),
                two = d.monster("Kuriboh", 0);
        // 3 + 4 + 1 = 8
        CardInstance a = d.monster("Summoned Skull", 1), b = d.monster("Gemini Elf", 1), big = d.monster("Big Shield Gardna", 1);
        SynchroTest.synchro(d, s, tuner, one, two);
        fire(d, now(d, s), "gale", a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    @Test
    void silverwindActivationForbidsTheBattlePhase() {
        RealDuel d = turn(3);
        CardInstance s = extra(d, "Blackwing - Silverwind the Ascendant", 0);
        CardInstance tuner = d.monster("Blackwing - Gale the Whirlwind", 0), one = d.monster("Blackwing - Bora the Spear", 0),
                two = d.monster("Kuriboh", 0), a = d.monster("Kuriboh", 1);
        SynchroTest.synchro(d, s, tuner, one, two);
        fire(d, now(d, s), "gale", a);
        d.settle();
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void stolenDragnovBurnsItsOwnerWhenItDies() {
        RealDuel d = turn(3);
        CardInstance drag = d.monster("Flamvell Dragnov", 1);
        d.activate(0, d.hand("Change of Heart", 0), drag);
        d.settle();
        CardInstance killer = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, drag, killer);
        d.settle();
        assertEquals(8000 - 1400, d.lp(0));                 // dommages de combat
        assertEquals(8000 - 500, d.lp(1), "le contrôleur du Dragon brûle SON adversaire");
    }

    @Test
    void silverwindNeedsTwoNonTuners() {
        RealDuel d = turn(1);
        CardInstance s = extra(d, "Blackwing - Silverwind the Ascendant", 0);
        CardInstance tuner = d.monster("Blackwing - Gale the Whirlwind", 0), five = d.monster("Blackwing - Sirocco the Dawn", 0);   // 3 + 5
        assertFalse(d.submit(0, SynchroTest.summonOf(s, tuner, five)).accepted());
    }

    @Test
    void silverwindSavesTheFirstBlackwingOfEachOpponentTurn() {
        RealDuel d = turn(2);
        d.monster("Blackwing - Silverwind the Ascendant", 0);
        CardInstance w1 = d.monster("Blackwing - Bora the Spear", 0), w2 = d.monster("Blackwing - Gale the Whirlwind", 0);
        CardInstance a = d.monster("Summoned Skull", 1), b = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, a, w1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, w1), "premier sauvé");
        attack(d, b, w2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, w2), "le 2e tombe");
    }

    // ---------------------------------------------------------------- Enfernité

    @Test
    void infernityBeastLocksSpellTrapsOnlyWithoutHand() {
        RealDuel d = turn(3);
        CardInstance beast = d.monster("Infernity Beast", 0), foe = d.monster("Kuriboh", 1);
        CardInstance trap = d.setCard("Jar of Greed", 1);
        d.toBattle(3);
        emptyHand(d, 0);
        attack(d, beast, foe);
        assertFalse(d.canUse(1, trap));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void infernityBeastDoesNotLockWithCards() {
        RealDuel d = turn(3);
        CardInstance beast = d.monster("Infernity Beast", 0), foe = d.monster("Kuriboh", 1);
        CardInstance trap = d.setCard("Jar of Greed", 1);
        d.toBattle(3);
        attack(d, beast, foe);
        d.untilOffered(1, trap);
        assertTrue(d.canUse(1, trap));
    }

    @Test
    void necromancerKneelsAndRaisesOnlyWithoutHand() {
        RealDuel d = turn(1);
        CardInstance n = d.hand("Infernity Necromancer", 0), dwarf = d.grave("Infernity Dwarf", 0),
                twin = d.grave("Infernity Necromancer", 0);
        normal(d, 0, n);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, n).position());
        assertFalse(d.canUse(0, now(d, n)), "main non vide");
        emptyHand(d, 0);
        assertThrows(AssertionError.class, () -> d.activate(0, now(d, n), twin));
        d.activate(0, now(d, n), dwarf);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dwarf));
        assertFalse(d.canUse(0, now(d, n)));
    }

    @Test
    void infernityForceDestroysTheAttackerAndRevives() {
        RealDuel d = turn(2);
        CardInstance dwarf = d.monster("Infernity Dwarf", 0), force = d.setCard("Infernity Force", 0);
        CardInstance back = d.grave("Infernity Guardian", 0), a = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        emptyHand(d, 0);
        attack(d, a, dwarf);
        d.activate(0, force);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, back));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dwarf));
    }

    @Test
    void infernityForceNeedsEmptyHand() {
        RealDuel d = turn(2);
        CardInstance dwarf = d.monster("Infernity Dwarf", 0), force = d.setCard("Infernity Force", 0);
        d.grave("Infernity Guardian", 0);
        CardInstance a = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, a, dwarf);
        assertFalse(d.canUse(0, force));
    }

    // ---------------------------------------------------------------- fuzz

    @Test
    void fuzz() {
        String[] cards = {"XX-Saber Gardestrike", "XX-Saber Faultroll", "XX-Saber Ragigura", "XX-Saber Fulhelmknight", "Sword of Sparkles",
                "At One With the Sword", "X-Saber Axel", "X-Saber Uruz", "Saber Slash", "X-Saber Airbellum", "X-Saber Galahad",
                "Flamvell Firedog", "Flamvell Counter", "Flamvell Commando", "Flamvell Dragnov", "Flamvell Magician",
                "Blizzed, Defender of the Ice Barrier", "Cryomancer of the Ice Barrier", "Mist Valley Thunderbird", "Mist Valley Shaman",
                "Mist Valley Soldier", "Blackwing - Mistral the Silver Shield", "Blackwing - Vayu the Emblem of Honor",
                "Blackwing - Fane the Steel Chain", "Blackwing - Sirocco the Dawn", "Blackwing - Gale the Whirlwind", "Infernity Beast",
                "Infernity Necromancer", "Infernity Force", "Infernity Dwarf", "Monster Reborn", "Pot of Greed"};
        java.util.List<Long> extras = java.util.stream.Stream.of("XX-Saber Gottoms", "Flamvell Uruquizas", "Brionac, Dragon of the Ice Barrier",
                "Blackwing - Silverwind the Ascendant", "Blackwing Armed Wing", "Ally of Justice Catastor").map(n -> RealDuel.card(n).id()).toList();
        FocusFuzzTest.run(200, 905_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, extras);
        });
    }
}
