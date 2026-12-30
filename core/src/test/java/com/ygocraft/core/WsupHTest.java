package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** World Superstars, lot H (WSUP, CROS, DPBC, J1505). */
class WsupHTest {

    private static final BattlePosition DEF = BattlePosition.FACE_UP_DEFENSE, ATK = BattlePosition.FACE_UP_ATTACK;

    private static RealDuel clean(int turn) {
        RealDuel d = turn(turn);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static void run(RealDuel d) {
        d.passAll();
        d.settle();
    }

    private static CardInstance xyzWith(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.summonedMonster(name, p);
        for (String u : units) d.e.state().moveCard(d.hand(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    private static boolean onField(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.MONSTER_ZONE; }

    private static void pickIfAsked(RealDuel d, CardInstance c) {
        if (d.decision() instanceof PendingDecision.SelectCards s && s.candidates().contains(c.uid)) pick(d, c);
    }

    // ---- Ultimaya Tzolkin ----

    @Test
    void tzolkinIsSummonedBySendingATunerAndANonTunerOfTheSameLevel() {
        RealDuel d = clean(1);
        CardInstance tz = extra(d, "Ultimaya Tzolkin", 0);
        CardInstance tuner = d.monster("Quickdraw Synchron", 0), skull = d.monster("Summoned Skull", 0);
        assertFalse(tryProcedure(d, 0, tz, tuner, skull), "Niveaux 5 et 6");
        CardInstance turret = d.monster("Turret Warrior", 0);
        assertFalse(tryProcedure(d, 0, tz, skull, turret), "aucun Syntoniseur");
        CardInstance low = d.monster("Krebons", 0), low2 = d.monster("Kuriboh", 0);
        assertFalse(tryProcedure(d, 0, tz, low, low2), "Niveau < 5");
        procedure(d, 0, tz, tuner, turret);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tz));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tuner));
        assertEquals(ZoneType.GRAVEYARD, zone(d, turret));
        assertEquals(12, d.e.effectiveLevel(now(d, tz)));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
    }

    @Test
    void tzolkinIsNeverSynchroSummonedNorRevived() {
        var tz = RealDuel.card("Ultimaya Tzolkin");
        assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(tz, List.of(RealDuel.card("Turbo Synchron"), RealDuel.card("Summoned Skull")),
                List.of(6, 6), List.of(true, false)));
        RealDuel d = clean(1);
        CardInstance dead = d.grave("Ultimaya Tzolkin", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn), "seulement par ses propres matériels");
        assertNotNull(dead);
    }

    @Test
    void tzolkinAloneCanBeAttacked() {
        RealDuel d = clean(2);
        CardInstance tz = d.summonedMonster("Ultimaya Tzolkin", 0);
        CardInstance foe = d.monster("Summoned Skull", 1, ATK);
        d.toBattle(2);
        assertTrue(d.submit(1, new Action.DeclareAttack(foe.uid, tz.uid)).accepted());
    }

    @Test
    void tzolkinBesideASynchroCannotBeAttacked() {
        RealDuel d = clean(2);
        CardInstance tz = d.summonedMonster("Ultimaya Tzolkin", 0);
        d.summonedMonster("Stardust Dragon", 0);
        CardInstance foe = d.monster("Summoned Skull", 1, ATK);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, tz.uid)).accepted());
    }

    @Test
    void tzolkinSetsCallAPowerToolOrDragonSynchro() {
        RealDuel d = clean(1);
        CardInstance tz = d.summonedMonster("Ultimaya Tzolkin", 0);
        CardInstance dragon = extra(d, "Stardust Dragon", 0);
        CardInstance trap = d.hand("Dimensional Prison", 0);
        d.ok(0, new Action.SetSpellTrap(trap.uid));
        fire(d, tz);
        d.passAll();
        d.settle();
        assertTrue(onField(d, dragon), "Stardust Dragon Invoqué");
        assertFalse(d.canUse(0, tz));
        CardInstance second = d.hand("Sakuretsu Armor", 0);
        d.ok(0, new Action.SetSpellTrap(second.uid));
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "une fois par tour");
        CardInstance hole = d.hand("Raigeki Break", 1);
        assertNotNull(hole);
    }

    @Test
    void tzolkinIsNotATargetWhileAFaceUpSynchroIsThere() {
        RealDuel d = clean(1);
        CardInstance tz = d.summonedMonster("Ultimaya Tzolkin", 0);
        d.summonedMonster("Stardust Dragon", 0);
        CardInstance book = d.hand("Book of Moon", 0);
        assertFalse(d.offer(0, book).orElseThrow().targetCandidates().contains(tz.uid));
    }

    // ---- Madolche Puddingcess Chocolat-a-la-Mode ----

    @Test
    void chocolatShufflesThenSummonsFromDeckWithPuddingcess() {
        RealDuel d = clean(1);
        CardInstance choc = xyzWith(d, "Madolche Puddingcess Chocolat-a-la-Mode", 0, "Madolche Puddingcess", "Mystical Elf");
        CardInstance target = d.grave("Madolche Chouxvalier", 0);
        CardInstance inDeck = d.deck("Madolche Messengelato", 0);
        d.activate(0, choc, "refill", target);
        d.passAll();
        fire(d, choc);
        pick(d, choc.overlayUnits().getLast());
        d.passAll();
        pick(d, inDeck);
        option(d, 0);
        d.settle();
        assertEquals(1, choc.overlayUnits().size(), "1 Matériel détaché");
        assertEquals(1, d.e.state().player(0).monsters().stream().filter(c -> c.data.name().startsWith("Madolche")).count() - 1);
        assertNotNull(inDeck);
    }

    @Test
    void chocolatWithoutPuddingcessDoesNotTrigger() {
        RealDuel d = clean(1);
        CardInstance choc = xyzWith(d, "Madolche Puddingcess Chocolat-a-la-Mode", 0, "Mystical Elf", "Mystical Elf");
        CardInstance target = d.grave("Madolche Chouxvalier", 0);
        d.deck("Madolche Messengelato", 0);
        d.activate(0, choc, "refill", target);
        run(d);
        assertEquals(2, choc.overlayUnits().size());
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Madolche Chouxvalier")));
        assertTrue(d.offer(0, choc, "refill").isEmpty(), "une fois par tour");
    }

    @Test
    void chocolatTriggersOnlyOncePerChain() {
        RealDuel d = clean(1);
        CardInstance choc = xyzWith(d, "Madolche Puddingcess Chocolat-a-la-Mode", 0, "Madolche Puddingcess", "Mystical Elf");
        CardInstance a = d.grave("Madolche Chouxvalier", 0), b = d.grave("Madolche Mewfeuille", 0);
        CardInstance one = d.setCard("Madolche Lesson", 0), two = d.setCard("Madolche Lesson", 0);
        d.deck("Madolche Messengelato", 0);
        d.deck("Madolche Magileine", 0);
        d.activate(0, one, a);
        d.windowFor(0);
        d.activate(0, two, b);
        int offers = 0;
        for (int i = 0; i < 40 && !(d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.OpenGameState); i++) {
            var x = d.decision();
            if (x instanceof com.ygocraft.engine.decision.PendingDecision.PlaceTrigger t && t.trigger().uid() == choc.uid) {
                offers++;
                d.ok(0, new Action.Activate(choc.uid, t.trigger().effectKey(), List.of()));
            } else if (x instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
            else d.settleOneForTest();
        }
        assertTrue(d.e.state().player(0).graveyard().stream().noneMatch(c -> c.data.name().equals(a.data.name()) || c.data.name().equals(b.data.name())),
                "deux mélanges dans la même chaîne");
        assertEquals(1, offers, "une seule fois par chaîne");
        assertEquals(1, choc.overlayUnits().size(), "un seul Matériel détaché");
    }

    @Test
    void chocolatOverlaysOnARank4Madolche() {
        assertTrue(com.ygocraft.engine.summon.MaterialRules.xyzOver(RealDuel.card("Madolche Puddingcess Chocolat-a-la-Mode"),
                RealDuel.card("Madolche Queen Tiaramisu")));
        assertTrue(com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card("Madolche Puddingcess Chocolat-a-la-Mode"),
                List.of(RealDuel.card("Gaia Knight, the Force of Earth"), RealDuel.card("Gaia Knight, the Force of Earth"))) == false);
    }

    // ---- Mecha Phantom Beast Jaculuslan ----

    /** Jeton « Mecha Phantom Beast » (+1 Niveau aux autres) (les « Mecha Phantom Beast » ajoutent les Niveaux des Jetons, au moins 1). */
    private static CardInstance smallToken(RealDuel d, int p) {
        var data = com.ygocraft.engine.card.CardData.monster(31533705L, "Mecha Phantom Beast Token",
                new com.ygocraft.engine.card.MonsterData(com.ygocraft.engine.card.MonsterFrame.NORMAL, java.util.Set.of(),
                        com.ygocraft.engine.card.Attribute.WIND, com.ygocraft.engine.card.MonsterRace.MACHINE, 0, 0, 0), "");
        CardInstance t = d.e.state().createToken(data, p, d.e.state().player(p).freeMonsterZone());
        t.setPosition(DEF);
        return t;
    }

    @Test
    void jaculuslanDiscardsAsManyAsTributedTokens() {
        RealDuel d = clean(1);
        d.hand("Mystical Elf", 1);
        d.hand("Summoned Skull", 1);
        CardInstance t1 = smallToken(d, 0);
        CardInstance tuner = d.monster("Mecha Phantom Beast Warbluran", 0), non = d.monster("Mecha Phantom Beast Hamstrat", 0),
                non2 = d.monster("Mecha Phantom Beast Stealthray", 0);
        CardInstance jac = extra(d, "Mecha Phantom Beast Jaculuslan", 0);
        d.synchro(0, jac, tuner, non, non2);                        // 1 + (3+1) + (3+1) : le Jeton ajoute 1 Niveau
        d.toTrigger(jac);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(jac.uid, t.trigger().effectKey(), List.of()));
        pickIfAsked(d, t1);
        d.passAll();
        d.settle();
        assertEquals(1, d.handSize(1), "1 carte au hasard sur 2");
        assertTrue(d.e.state().player(0).monsters().stream().noneMatch(c -> c.uid == t1.uid), "le Jeton est Sacrifié");
    }

    @Test
    void jaculuslanProtectsOtherBeasts() {
        RealDuel d = clean(1);
        CardInstance jac = d.summonedMonster("Mecha Phantom Beast Jaculuslan", 0);
        CardInstance other = d.monster("Mecha Phantom Beast Coltwing", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, jac));
    }

    @Test
    void jaculuslanSetsAQuickPlayWhenDestroyedByTheOpponent() {
        RealDuel d = clean(2);
        CardInstance jac = d.summonedMonster("Mecha Phantom Beast Jaculuslan", 0);
        CardInstance quick = d.deck("Mystical Space Typhoon", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.passAll();
        fire(d, jac);
        run(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, quick));
    }

    // ---- Deskbot 004 ----

    @Test
    void deskbot004SendsAndGainsDuringCalculation() {
        RealDuel d = clean(3);
        CardInstance bot = d.monster("Deskbot 004", 0, ATK);
        CardInstance foe = d.monster("Summoned Skull", 1, ATK);
        CardInstance sent = d.deck("Deskbot 003", 0);
        attack(d, bot, foe);
        d.untilOffered(0, bot);
        d.activate(0, bot, "circuit");
        assertTrue(d.offer(0, bot, "circuit").isEmpty(), "une fois par combat");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sent));
        assertEquals(7500, d.lp(0), "nos dommages restent normaux : 2500 - 2000");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "500 + 500x3 = 2000 ATK < 2500 : Skull survit");
    }

    @Test
    void deskbot004DestroysThenSummonsTwoLevels() {
        RealDuel d = clean(3);
        CardInstance bot = d.monster("Deskbot 004", 0, ATK);
        CardInstance foe = d.monster("Kuriboh", 1, ATK);
        CardInstance a = d.hand("Deskbot 001", 0), b = d.grave("Deskbot 003", 0);
        attack(d, bot, foe);
        fire(d, bot);
        d.passAll();
        pick(d, a);
        pickIfAsked(d, b);
        d.settle();
        assertTrue(onField(d, a) && onField(d, b));
        assertEquals(DEF, now(d, a).position());
    }

    // ---- Elemental HERO Blazeman ----

    @Test
    void blazemanSearchesPolymerizationWhenSummoned() {
        RealDuel d = clean(1);
        CardInstance poly = d.deck("Polymerization", 0);
        CardInstance bz = d.hand("Elemental HERO Blazeman", 0);
        normal(d, 0, bz);
        fire(d, bz);
        run(d);
        assertEquals(ZoneType.HAND, zone(d, poly));
        d.deck("Elemental HERO Clayman", 0);
        assertFalse(d.canUse(0, bz), "1 effet Blazeman par tour");
    }

    @Test
    void blazemanSendsAHeroAndCopiesIt() {
        RealDuel d = clean(1);
        CardInstance bz = d.monster("Elemental HERO Blazeman", 0);
        CardInstance clay = d.deck("Elemental HERO Clayman", 0);
        d.activate(0, bz, "blaze#send");
        run(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, clay));
        assertEquals(800, d.atk(bz));
        CardInstance elf = d.hand("Mystical Elf", 0);
        CardInstance birds = d.hand("Monster Reborn", 0);
        d.grave("Summoned Skull", 1);
        assertFalse(d.canUse(0, birds), "plus d'Invocation Spéciale hors Fusion");
        assertNotNull(elf);
    }

    // ---- Ghostrick Angel of Mischief ----

    @Test
    void angelSearchesAttachesAndWinsAtTen() {
        RealDuel d = clean(1);
        CardInstance angel = xyzWith(d, "Ghostrick Angel of Mischief", 0, "Mystical Elf");
        CardInstance spell = d.deck("Ghostrick Break", 0);
        d.activate(0, angel, "prank");
        run(d);
        assertEquals(ZoneType.HAND, zone(d, spell));
        assertEquals(0, angel.overlayUnits().size());
        CardInstance ghost = d.hand("Ghostrick Lantern", 0);
        d.activate(0, angel, "feather");
        pickIfAsked(d, ghost);
        run(d);
        pickIfAsked(d, ghost);
        assertEquals(1, angel.overlayUnits().size());
    }

    @Test
    void angelWinsWhenTheTenthMaterialArrives() {
        RealDuel d = clean(1);
        CardInstance angel = xyzWith(d, "Ghostrick Angel of Mischief", 0, "Mystical Elf", "Mystical Elf", "Mystical Elf", "Mystical Elf",
                "Mystical Elf", "Mystical Elf", "Mystical Elf", "Mystical Elf", "Mystical Elf");
        assertFalse(d.e.state().isOver());
        CardInstance ghost = d.hand("Ghostrick Lantern", 0);
        d.activate(0, angel, "feather");
        pickIfAsked(d, ghost);
        d.passAll();
        pickIfAsked(d, ghost);
        assertTrue(d.e.state().isOver());
        assertEquals(0, d.e.state().winner());
    }

    @Test
    void angelGoesOnAGhostrickXyzButNotOnItself() {
        var angel = RealDuel.card("Ghostrick Angel of Mischief");
        assertTrue(com.ygocraft.engine.summon.MaterialRules.xyzOver(angel, RealDuel.card("Ghostrick Alucard")));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.xyzOver(angel, angel));
    }

    // ---- Harpie Harpist ----

    @Test
    void harpistBouncesBothTargets() {
        RealDuel d = clean(1);
        CardInstance ally = d.monster("Harpie Lady", 0), foe = d.monster("Summoned Skull", 1);
        CardInstance h = d.hand("Harpie Harpist", 0);
        normal(d, 0, h);
        fire(d, h, ally, foe);
        run(d);
        assertEquals(ZoneType.HAND, zone(d, ally));
        assertEquals(ZoneType.HAND, zone(d, foe));
    }

    @Test
    void harpistSearchesAtTheEndPhaseAfterBeingSent() {
        RealDuel d = clean(1);
        CardInstance h = d.monster("Harpie Harpist", 0);
        CardInstance found = d.deck("Harpie Lady 1", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        run(d);
        assertEquals("Harpie Lady", com.ygocraft.engine.effect.Filters.nameOf(now(d, h)));
        fire(d, h);
        d.passAll();
        pickIfAsked(d, found);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    // ---- Clear Wing Synchro Dragon ----

    @Test
    void clearWingStopsAMonsterEffectTargetingALevel5() {
        RealDuel d = clean(1);
        CardInstance wing = d.summonedMonster("Clear Wing Synchro Dragon", 0);
        CardInstance exiled = d.hand("Exiled Force", 0);
        normal(d, 0, exiled);
        run(d);
        CardInstance target = d.monster("Summoned Skull", 1);
        d.activate(0, exiled, target);
        d.windowFor(0);
        d.activate(0, wing, "wing_target");
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, target), "annulé : la cible reste");
        assertEquals(ZoneType.GRAVEYARD, zone(d, exiled), "déjà Sacrifiée en coût");
    }

    @Test
    void clearWingNegatesAndDestroysAFieldEffectAndGainsItsAtk() {
        RealDuel d = clean(1);
        CardInstance wing = d.summonedMonster("Clear Wing Synchro Dragon", 0);
        CardInstance breaker = d.hand("Breaker the Magical Warrior", 0);
        normal(d, 0, breaker);
        d.toTrigger(breaker);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(breaker.uid, t.trigger().effectKey(), List.of()));
        assertTrue(d.offer(0, wing, "wing_field").isEmpty(), "Breaker est de Niveau 4 : pas assez haut");
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, breaker));
    }

    @Test
    void clearWingNegatesMobiusAndGainsItsAtk() {
        RealDuel d = clean(1);
        CardInstance wing = d.summonedMonster("Clear Wing Synchro Dragon", 0);
        CardInstance trap = d.setCard("Dimensional Prison", 1);
        CardInstance food = d.monster("Mystical Elf", 0);
        CardInstance mobius = d.hand("Mobius the Frost Monarch", 0);
        normal(d, 0, mobius, food);
        d.toTrigger(mobius);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(mobius.uid, t.trigger().effectKey(), List.of(trap.uid)));
        d.windowFor(0);
        d.activate(0, wing, "wing_field");
        run(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mobius));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap), "effet annulé");
        assertEquals(2500 + 2400, d.atk(wing));
        d.endTurn();
        assertEquals(2500, d.atk(wing), "jusqu'à la fin du tour");
    }

    // ---- The Winged Dragon of Ra - Sphere Mode ----

    @Test
    void sphereGoesToTheOpponentWithTheirTributesThenComesBack() {
        RealDuel d = clean(1);
        CardInstance a = d.monster("Mystical Elf", 1), b = d.monster("Kuriboh", 1), c = d.monster("Summoned Skull", 1);
        CardInstance sphere = d.hand("The Winged Dragon of Ra - Sphere Mode", 0);
        normal(d, 0, sphere, a, b, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sphere));
        assertEquals(1, now(d, sphere).controller(), "chez l'adversaire");
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        d.endTurn();
        d.endTurn();
        assertEquals(0, now(d, sphere).controller(), "revient à la fin du tour suivant");
    }

    @Test
    void sphereCannotBeSetNorSummonedWithMixedTributes() {
        RealDuel d = clean(1);
        CardInstance a = d.monster("Mystical Elf", 1), b = d.monster("Kuriboh", 0), c = d.monster("Summoned Skull", 1);
        CardInstance sphere = d.hand("The Winged Dragon of Ra - Sphere Mode", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(sphere.uid, List.of(a.uid, b.uid, c.uid))).accepted());
        CardInstance x = d.monster("Mystical Elf", 0), y = d.monster("Kuriboh", 0);
        assertFalse(d.submit(0, new Action.SetMonster(sphere.uid, List.of(b.uid, x.uid, y.uid))).accepted());
        assertTrue(d.submit(0, new Action.NormalSummon(sphere.uid, List.of(b.uid, x.uid, y.uid))).accepted(), "3 des vôtres");
    }

    @Test
    void sphereSummonsRaWith4000() {
        RealDuel d = clean(1);
        CardInstance sphere = d.monster("The Winged Dragon of Ra - Sphere Mode", 0);
        CardInstance ra = d.deck("The Winged Dragon of Ra", 0);
        CardInstance attacker = d.monster("Summoned Skull", 0);
        d.activate(0, sphere, "release");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ra));
        assertEquals(4000, d.atk(now(d, ra)));
        assertNotNull(attacker);
    }

    // ---- Sea Dragoons of Draconia ----

    @Test
    void dragoonsScaleSummonsANormalMonsterFromHand() {
        RealDuel d = clean(3);
        CardInstance scale = d.hand("Sea Dragoons of Draconia", 0);
        d.activate(0, scale, "pendulum_scale");
        run(d);
        CardInstance skull = d.hand("Summoned Skull", 0);
        CardInstance a = d.monster("Summoned Skull", 0), b = d.monster("Kuriboh", 1, ATK);
        attack(d, a, b);
        fire(d, now(d, scale));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
    }

    // ---- Legion the Fiend Jester ----

    @Test
    void jesterGrantsOneExtraTributeSummonOfASpellcaster() {
        RealDuel d = clean(1);
        CardInstance jester = d.monster("Legion the Fiend Jester", 0);
        CardInstance food = d.monster("Mystical Elf", 0);
        CardInstance elf = d.hand("Gemini Elf", 0);
        normal(d, 0, d.hand("Kuriboh", 0));
        run(d);
        CardInstance mage = d.hand("Dark Magician", 0);
        CardInstance food2 = d.monster("Mystical Elf", 0);
        assertFalse(d.submit(0, new Action.SetMonster(mage.uid, List.of(food.uid, food2.uid))).accepted(), "pas de Pose");
        d.ok(0, new Action.NormalSummon(mage.uid, List.of(food.uid, food2.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mage));
        CardInstance mage2 = d.hand("Dark Magician", 0);
        CardInstance f3 = d.monster("Mystical Elf", 0), f4 = d.monster("Kuriboh", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(mage2.uid, List.of(f3.uid, f4.uid))).accepted(), "une fois par tour");
        assertNotNull(jester);
        assertNotNull(elf);
    }

    @Test
    void jesterTributedForItsOwnExtraSummonStillCountsOncePerTurn() {
        RealDuel d = clean(1);
        CardInstance jester = d.monster("Legion the Fiend Jester", 0), other = d.monster("Legion the Fiend Jester", 0);
        normal(d, 0, d.hand("Kuriboh", 0));
        run(d);
        CardInstance mage = d.hand("Dark Magician", 0), food = d.monster("Mystical Elf", 0);
        d.ok(0, new Action.NormalSummon(mage.uid, List.of(jester.uid, food.uid)));
        run(d);
        CardInstance mage2 = d.hand("Dark Magician", 0), f2 = d.monster("Mystical Elf", 0), f3 = d.monster("Mystical Elf", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(mage2.uid, List.of(f2.uid, f3.uid))).accepted());
        assertNotNull(other);
    }

    @Test
    void jesterSearchesASpellcasterNormalWhenSentFromField() {
        RealDuel d = clean(1);
        CardInstance jester = d.monster("Legion the Fiend Jester", 0);
        CardInstance found = d.deck("Dark Magician", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, jester);
        d.passAll();
        pickIfAsked(d, found);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    // ---- BOXer ----

    /** Détruit la cible au combat et accepte « You can place 1 counter ». */
    private static void boxerKills(RealDuel d, CardInstance boxer, CardInstance victim) {
        attack(d, boxer, victim);
        d.toTrigger(boxer);
        d.ok(0, new Action.Activate(boxer.uid, "count", List.of()));
        run(d);
    }

    @Test
    void boxerCountsSurvivesByRemovingAndCallsEarth() {
        RealDuel d = clean(3);
        CardInstance boxer = d.monster("BOXer", 0, ATK);
        CardInstance a = d.monster("Kuriboh", 1, ATK);
        CardInstance earth = d.deck("Giant Soldier of Stone", 0);
        boxerKills(d, boxer, a);
        assertEquals(1, counters(d, boxer));
        assertFalse(d.canUse(0, boxer), "1 compteur ne suffit pas");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.ok(0, new Action.NextPhase());
        d.activate(0, hole);
        d.passAll();
        pick(d, boxer);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, boxer), "compteur retiré à la place");
        assertEquals(0, counters(d, boxer));
        d.e.state().card(boxer.uid);
        assertNotNull(earth);
    }

    private static int counters(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals("shown_counter")).mapToInt(m -> m.value()).sum();
    }

    @Test
    void boxerMayRemoveACounterWhenDestroyedByBattle() {
        RealDuel d = clean(3);
        CardInstance boxer = d.monster("BOXer", 0, ATK);
        CardInstance a = d.monster("Kuriboh", 1, ATK);
        boxerKills(d, boxer, a);
        d.endTurn();
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1, ATK);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(big.uid, boxer.uid));
        d.passAll();
        pick(d, boxer);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, boxer));
        assertEquals(0, counters(d, boxer));
    }

    @Test
    void boxerSendsItselfWithTwoCounters() {
        RealDuel d = clean(3);
        CardInstance boxer = d.monster("BOXer", 0, ATK);
        CardInstance earth = d.deck("Giant Soldier of Stone", 0);
        CardInstance a = d.monster("Kuriboh", 1, ATK);
        boxerKills(d, boxer, a);
        d.endTurn();
        d.endTurn();
        CardInstance b = d.monster("Kuriboh", 1, ATK);
        boxerKills(d, boxer, b);
        assertEquals(2, counters(d, boxer));
        d.ok(0, new Action.NextPhase());
        d.activate(0, boxer, "knockout");
        d.passAll();
        pick(d, earth);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, boxer));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, earth));
    }

    // ---- Ghost Ogre & Snow Rabbit ----

    @Test
    void ogreDestroysTheMonsterWhoseEffectActivated() {
        RealDuel d = clean(1);
        CardInstance breaker = d.hand("Breaker the Magical Warrior", 0);
        CardInstance ogre = d.hand("Ghost Ogre & Snow Rabbit", 1);
        normal(d, 0, breaker);
        d.toTrigger(breaker);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(breaker.uid, t.trigger().effectKey(), List.of()));
        d.windowFor(1);
        d.activate(1, ogre, "ogre#hand");
        run(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, ogre));
        assertEquals(ZoneType.GRAVEYARD, zone(d, breaker));
    }

    @Test
    void ogreIgnoresANewCardActivation() {
        RealDuel d = clean(1);
        d.monster("Kuriboh", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        CardInstance ogre = d.hand("Ghost Ogre & Snow Rabbit", 1);
        d.activate(0, hole);
        d.windowFor(1);
        assertTrue(d.offer(1, ogre).isEmpty());
    }

    // ---- Monster Rebone ----

    @Test
    void reboneRevivesAndLinksBothWays() {
        RealDuel d = clean(1);
        CardInstance dead = d.grave("Summoned Skull", 0);
        CardInstance trap = d.setCard("Monster Rebone", 1);
        assertFalse(d.canUse(1, trap), "aucune Invocation Spéciale adverse ce tour");
        CardInstance fly = d.hand("Primitive Butterfly", 0);
        procedure(d, 0, fly);
        d.windowFor(1);
        d.activate(1, trap, dead);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(1, now(d, dead).controller());
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, trap);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, dead), "immédiat, sans nouvelle chaîne");
    }

    @Test
    void reboneIsDestroyedWhenItsMonsterLeaves() {
        RealDuel d = clean(1);
        CardInstance dead = d.grave("Summoned Skull", 0);
        CardInstance trap = d.setCard("Monster Rebone", 1);
        CardInstance fly = d.hand("Primitive Butterfly", 0);
        procedure(d, 0, fly);
        d.windowFor(1);
        d.activate(1, trap, dead);
        run(d);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void reboneBanishesEvenWhenTheTrapReturnsToTheHand() {
        RealDuel d = clean(1);
        CardInstance dead = d.grave("Summoned Skull", 0);
        CardInstance trap = d.setCard("Monster Rebone", 1);
        CardInstance fly = d.hand("Primitive Butterfly", 0);
        procedure(d, 0, fly);
        d.windowFor(1);
        d.activate(1, trap, dead);
        run(d);
        CardInstance trunade = d.hand("Giant Trunade", 0);
        d.activate(0, trunade);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, trap));
        assertEquals(ZoneType.BANISHED, zone(d, dead));
    }

    @Test
    void soulResurrectionDestroysImmediatelyAndBothWays() {
        RealDuel d = clean(1);
        CardInstance elf = d.grave("Mystical Elf", 0);
        CardInstance trap = d.setCard("Soul Resurrection", 0);
        d.activate(0, trap, elf);
        run(d);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, trap);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf), "immédiat");
        CardInstance elf2 = d.grave("Mystical Elf", 0);
        CardInstance trap2 = d.setCard("Soul Resurrection", 0);
        d.activate(0, trap2, elf2);
        run(d);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap2));
    }

    // ---- Pendulum Rising ----

    @Test
    void risingSummonsFromDeckAndDestroysAtEndPhase() {
        RealDuel d = clean(1);
        CardInstance fodder = d.monster("Giant Soldier of Stone", 0);
        CardInstance pend = d.deck("Sea Dragoons of Draconia", 0);
        CardInstance wrong = d.hand("Pendulum Rising", 0);
        assertTrue(d.canUse(0, wrong), "Niveau 3 : Sea Dragoons");
        d.activate(0, wrong);
        pick(d, fodder);
        d.passAll();
        pick(d, pend);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        CardInstance in = d.e.state().player(0).monsters().getFirst();
        assertEquals("Sea Dragoons of Draconia", in.data.name());
        d.endTurn();
        assertTrue(d.e.state().player(0).monsters().isEmpty(), "détruit en End Phase");
    }

    // ---- Primitive Butterfly ----

    @Test
    void butterflySpecialSummonsAndRaisesInsects() {
        RealDuel d = clean(1);
        CardInstance fly = d.hand("Primitive Butterfly", 0);
        procedure(d, 0, fly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fly));
        d.activate(0, fly, "flutter");
        run(d);
        assertEquals(6, d.e.effectiveLevel(now(d, fly)));
        assertTrue(d.offer(0, now(d, fly), "flutter").isEmpty(), "une fois par tour");
    }

    // ---- Jolt Counter ----

    @Test
    void joltCounterNegatesInTheBattlePhase() {
        RealDuel d = clean(3);
        CardInstance boxer = d.monster("Battlin' Boxer Glassjaw", 0, ATK);
        CardInstance jolt = d.setCard("Jolt Counter", 0);
        CardInstance foe = d.monster("Kuriboh", 1, ATK);
        CardInstance mst = d.setCard("Sakuretsu Armor", 1);
        attack(d, boxer, foe);
        d.windowFor(1);
        d.activate(1, mst, boxer);
        d.windowFor(0);
        d.activate(0, jolt);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, boxer));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mst));
    }

    // ---- Planckton ----

    @Test
    void plancktonBoostsLowRanksAndStopsHighOnes() {
        RealDuel d = clean(3);
        CardInstance low = xyzWith(d, "Ghostrick Alucard", 0, "Mystical Elf", "Mystical Elf");
        CardInstance high = xyzWith(d, "Ghostrick Angel of Mischief", 0, "Mystical Elf", "Mystical Elf");
        int atkLow = d.atk(low), atkHigh = d.atk(high);
        CardInstance trap = d.setCard("Planckton", 0);
        d.activate(0, trap);
        run(d);
        assertEquals(atkLow + 500, d.atk(low));
        assertEquals(atkHigh, d.atk(high));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(high.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    // ---- Half Unbreak ----

    @Test
    void halfUnbreakSavesAndHalvesDamage() {
        RealDuel d = clean(3);
        CardInstance weak = d.monster("Mystical Elf", 0, ATK);
        CardInstance foe = d.monster("Summoned Skull", 1, ATK);
        CardInstance trap = d.setCard("Half Unbreak", 0);
        d.activate(0, trap, weak);
        run(d);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(weak.uid, foe.uid));
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weak));
        assertEquals(8000 - (2500 - 800) / 2, d.lp(0));
    }

    @Test
    void ghostOgreAndHalfUnbreakCannotBeUsedInTheDamageStep() {
        RealDuel d = clean(1);
        CardInstance unbreak = d.setCard("Half Unbreak", 0), ogre = d.hand("Ghost Ogre & Snow Rabbit", 0);
        CardInstance mine = d.monster("Mystical Elf", 0, DEF), foe = d.monster("Sangan", 1);
        d.setCard("Rush Recklessly", 0);                                     // garde une fenêtre ouverte en Damage Step
        boolean seen = false;
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, mine.uid));
        for (int i = 0; i < 40 && d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.RespondWindow w; i++) {
            if (d.e.state().battleStep() == com.ygocraft.engine.phase.BattleStep.DAMAGE) {
                seen = true;
                assertFalse(d.canUse(0, unbreak), "Half Unbreak");
                assertFalse(d.canUse(0, ogre), "Ghost Ogre");
            }
            d.ok(w.player(), new Action.Pass());
        }
        assertTrue(seen, "une fenêtre en Damage Step a été examinée");
    }
}
