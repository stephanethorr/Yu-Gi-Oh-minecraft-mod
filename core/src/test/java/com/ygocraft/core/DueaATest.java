package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** DUEA lot A : les Pendules (règles Master Rule 3) et les cartes liées. */
class DueaATest {
    static final int LEFT = PlayerState.PENDULUM_LEFT, RIGHT = PlayerState.PENDULUM_RIGHT;

    static RealDuel main() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Échelle posée directement (mise en place). */
    static CardInstance scale(RealDuel d, int p, String name, int zone) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.SPELL_TRAP_ZONE, p, zone);
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    static void finish(RealDuel d, CardInstance... wanted) {
        for (int i = 0; i < 30; i++) {
            d.passAll();
            if (!(d.decision() instanceof PendingDecision.SelectCards q)) return;
            List<Integer> chosen = q.optionKeys().isEmpty() ? java.util.Arrays.stream(wanted).map(w -> w.uid)
                    .filter(q.candidates()::contains).limit(q.max()).toList() : List.of(0);
            if (chosen.size() < q.min()) chosen = q.candidates().subList(0, q.min());
            d.ok(q.player(), new Action.Select(chosen));
        }
    }

    static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(now(d, c)); }

    // ------------------------------------------------------------------ règles Pendule

    @Test
    void scaleActivationIsASpellActivationAndCanBeAnswered() {
        RealDuel d = main();
        CardInstance knight = d.hand("Flash Knight", 0), mst = d.setCard("Mystical Space Typhoon", 1);
        assertTrue(d.offer(0, knight, "pendulum_scale").isPresent(), "proposée dans la main");
        d.ok(0, new Action.ActivatePendulumScale(knight.uid, LEFT));
        assertEquals(1, d.e.state().chain().links().size(), "activation = maillon de chaîne");
        d.activate(1, mst, knight);
        finish(d);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, knight), "Pendule détruit : face recto dans l'Extra Deck");
        assertTrue(now(d, knight).isFaceUp());
    }

    @Test
    void pendulumSummonFromHandAndExtraDeck() {
        RealDuel d = main();
        scale(d, 0, "Stargazer Magician", LEFT);       // 4 sans « Magician »/« Odd-Eyes » de l'autre côté
        scale(d, 0, "Timegazer Magician", RIGHT);      // Magician des deux côtés : 1 et 8
        CardInstance beaver = d.hand("Beaver Warrior", 0), flash = d.hand("Flash Knight", 0);
        d.ok(0, new Action.PendulumSummon(List.of(beaver.uid, flash.uid)));
        d.ok(0, new Action.Select(List.of(flash.uid)));       // Flash Knight en Défense
        d.passAll();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, flash).position());
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, beaver).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, flash));
        // une seule fois par tour
        CardInstance other = d.hand("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.PendulumSummon(List.of(other.uid))).accepted());
        // détruit : va face recto à l'Extra Deck, puis revient par Invocation Pendule au tour suivant
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        d.e.state().moveCard(now(d, flash), ZoneType.EXTRA_DECK, 0, -1);
        now(d, flash).setFaceUp(true);
        d.ok(0, new Action.PendulumSummon(List.of(flash.uid)));
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, flash));
    }

    @Test
    void scaleLevelsAreStrictAndFollowTheModifiedScale() {
        RealDuel d = main();
        CardInstance star = scale(d, 0, "Stargazer Magician", LEFT);
        scale(d, 0, "Flash Knight", RIGHT);             // échelle 7, ni Magician ni Odd-Eyes : Stargazer passe à 4
        CardInstance beaver = d.hand("Beaver Warrior", 0), skull = d.hand("Summoned Skull", 0), tiger = d.hand("Gemini Elf", 0);
        assertEquals(4, d.e.viewFor(0).markers().stream().filter(m -> m.uid() == star.uid
                && m.key().equals(DuelView.Marker.PENDULUM_SCALE)).findFirst().orElseThrow().value());
        assertFalse(d.submit(0, new Action.PendulumSummon(List.of(beaver.uid))).accepted(), "Niveau 4 pas strictement entre 4 et 7");
        assertTrue(d.submit(0, new Action.PendulumSummon(List.of(skull.uid))).accepted(), "Niveau 6");
        finish(d);
    }

    @Test
    void pendulumSummonRefusesMonstersThatCannotBeSpecialSummoned() {
        RealDuel d = main();
        scale(d, 0, "Stargazer Magician", LEFT);
        scale(d, 0, "Timegazer Magician", RIGHT);
        CardInstance spirit = d.hand("Yata-Garasu", 0), ritual = d.hand("Black Luster Soldier", 0);
        assertFalse(d.submit(0, new Action.PendulumSummon(List.of(spirit.uid))).accepted(), "Spirit");
        assertFalse(d.submit(0, new Action.PendulumSummon(List.of(ritual.uid))).accepted(), "Rituel depuis la main");
    }

    // ------------------------------------------------------------------ cartes

    @Test
    void stargazerLocksOpponentSpellsWhileMyPendulumBattles() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        scale(d, 0, "Stargazer Magician", LEFT);
        CardInstance knight = d.monster("Flash Knight", 0), foe = d.monster("Beaver Warrior", 1);
        CardInstance mst = d.setCard("Mystical Space Typhoon", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(knight.uid, foe.uid));
        d.windowFor(1);
        assertFalse(d.canUse(1, mst), "Magie interdite pendant le combat d'un Pendule");
        // sans Pendule au combat : autorisée
        RealDuel h = turn(3);
        emptyHand(h, 0);
        scale(h, 0, "Stargazer Magician", LEFT);
        CardInstance beaver = h.monster("Beaver Warrior", 0), foe2 = h.monster("Beaver Warrior", 1);
        CardInstance mst2 = h.setCard("Mystical Space Typhoon", 1);
        h.toBattle(3);
        h.ok(0, new Action.DeclareAttack(beaver.uid, foe2.uid));
        h.windowFor(1);
        assertTrue(h.canUse(1, mst2));
    }

    @Test
    void stargazerMonsterBringsBackTheSameNameAfterAnOpponentBounce() {
        RealDuel d = main();
        CardInstance star = d.monster("Stargazer Magician", 0), flash = d.monster("Flash Knight", 0);
        CardInstance twin = d.hand("Flash Knight", 0);
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance dd = d.hand("Compulsory Evacuation Device", 1);
        d.e.state().moveCard(dd, ZoneType.SPELL_TRAP_ZONE, 1, 0);
        dd.setFaceUp(false);
        dd.setTurnPlaced(0);
        d.activate(1, dd, flash);
        d.passAll();
        fire(d, star);
        finish(d, twin);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin), "le même nom depuis la main");
        assertEquals(ZoneType.HAND, zone(d, flash));
    }

    @Test
    void timegazerNeedsAnEmptyMonsterZoneAndShieldsTheScales() {
        RealDuel d = main();
        CardInstance time = d.hand("Timegazer Magician", 0);
        CardInstance blocker = d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, time), "des monstres : pas d'activation");
        assertFalse(d.submit(0, new Action.ActivatePendulumScale(time.uid, LEFT)).accepted());
        d.e.state().moveCard(blocker, ZoneType.GRAVEYARD, 0, -1);
        d.ok(0, new Action.ActivatePendulumScale(time.uid, LEFT));
        finish(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, time));
        // le monstre : première destruction adverse de chaque carte Pendule empêchée
        d.monster("Timegazer Magician", 0);
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, time);
        finish(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, time), "protégée une fois");
        CardInstance mst2 = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst2, time);
        finish(d);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, time), "la seconde passe");
    }

    @Test
    void aetherReturnsACardWhenPendulumSummoned() {
        RealDuel d = main();
        scale(d, 0, "Stargazer Magician", LEFT);
        scale(d, 0, "Timegazer Magician", RIGHT);
        CardInstance aether = d.hand("Aether, the Empowering Dragon", 0), foe = d.monster("Gemini Elf", 1);
        d.ok(0, new Action.PendulumSummon(List.of(aether.uid)));
        d.ok(0, new Action.Select(List.of()));
        fire(d, aether, foe);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, foe));
    }

    @Test
    void oddEyesDragonBurnsHalfTheOriginalAtk() {
        RealDuel d = turn(3);
        CardInstance odd = d.monster("Odd-Eyes Dragon", 0), foe = d.monster("Gemini Elf", 1);
        int before = lp(d, 1);
        d.toBattle(3);
        attack(d, odd, foe);
        d.settle();
        assertEquals(before - 600 - 950, lp(d, 1), "2500-1900 puis la moitié de 1900");
    }

    @Test
    void dragonHornHunterBoostsAllNormalMonstersAndProtectsMine() {
        RealDuel d = turn(3);
        scale(d, 0, "Dragon Horn Hunter", LEFT);
        CardInstance beaver = d.monster("Beaver Warrior", 0), flash = d.monster("Flash Knight", 0);
        CardInstance foe = d.monster("Man-Eater Bug", 1), foeNormal = d.monster("Beaver Warrior", 1);
        assertEquals(1400, atk(d, beaver));
        assertEquals(2000, atk(d, flash), "Pendule Normal : monstre Normal");
        assertEquals(1400, atk(d, foeNormal), "les deux camps");
        assertEquals(450, atk(d, foe), "pas un monstre Normal");
        int before = lp(d, 0);
        d.toBattle(3);
        attack(d, beaver, foeNormal);
        d.settle();
        assertEquals(before, lp(d, 0), "aucun dommage de combat");
    }

    @Test
    void foucaultDestroysASpellTrapOnlyTheTurnItWasActivated() {
        RealDuel d = main();
        CardInstance cannon = d.hand("Foucault's Cannon", 0), back = d.setCard("Pendulum Back", 1);
        d.monster("Gemini Elf", 1);
        CardInstance umi = d.hand("Umi", 1);
        d.e.state().moveCard(umi, ZoneType.FIELD_ZONE, 1, 0);
        umi.setFaceUp(true);
        d.ok(0, new Action.ActivatePendulumScale(cannon.uid, LEFT));
        finish(d);
        d.ok(0, new Action.NextPhase());
        d.toTrigger(cannon);
        fire(d, cannon, umi);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, umi));
        assertNotNull(back);
    }

    @Test
    void oddEyesPendulumDragonDoublesDamageAndSearches() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance odd = d.monster("Odd-Eyes Pendulum Dragon", 0), foe = d.monster("Gemini Elf", 1);
        int before = lp(d, 1);
        d.toBattle(3);
        attack(d, odd, foe);
        d.settle();
        assertEquals(before - 2 * 600, lp(d, 1), "dommages doublés contre un monstre");

        RealDuel s = main();
        CardInstance scaleCard = scale(s, 0, "Odd-Eyes Pendulum Dragon", LEFT);
        CardInstance found = s.deck("Timegazer Magician", 0);
        s.ok(0, new Action.NextPhase());
        fire(s, scaleCard);
        finish(s, found);
        assertEquals(ZoneType.HAND, zone(s, found));
        assertEquals(ZoneType.EXTRA_DECK, zone(s, scaleCard));
    }

    @Test
    void oddEyesPendulumGuardPreventsBattleDamageOncePerTurn() {
        RealDuel d = turn(3);
        scale(d, 0, "Odd-Eyes Pendulum Dragon", LEFT);
        CardInstance flash = d.monster("Flash Knight", 0), foe = d.monster("Gemini Elf", 1);
        int before = lp(d, 0);
        d.toBattle(3);
        attack(d, flash, foe);
        CardInstance card = d.e.state().player(0).spellTrapZone(LEFT);
        d.passAll();
        var ask = (PendingDecision.SelectCards) d.decision();
        assertEquals("ygocraft.select.pendulum_guard", ask.promptKey());
        assertTrue(d.e.state().chain().isEmpty(), "sans chaîne (ocgcore)");
        d.ok(0, new Action.Select(List.of(card.uid)));
        d.settle();
        assertEquals(before, lp(d, 0));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, flash), "détruit au combat quand même");
    }

    @Test
    void kaleidoscorpBoostsLightAndAttacksAllSpecialSummoned() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        scale(d, 0, "Performapal Kaleidoscorp", LEFT);
        CardInstance flash = d.monster("Flash Knight", 0);
        assertEquals(2100, atk(d, flash), "LUMIÈRE +300");
        CardInstance bug = d.monster("Performapal Kaleidoscorp", 0);
        CardInstance normalFoe = d.monster("Kuriboh", 1);
        CardInstance a = d.grave("Kuriboh", 1), b = d.grave("Kuriboh", 1);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, com.ygocraft.engine.phase.Phase.MAIN1);
        for (CardInstance dead : List.of(a, b)) {
            CardInstance reborn = d.hand("Monster Reborn", 1);
            d.activate(1, reborn, dead);
            finish(d);
        }
        d.advanceTo(5, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(0, bug, flash);
        finish(d);
        d.toBattle(5);
        CardInstance sa = now(d, a), sb = now(d, b);
        attack(d, flash, sa);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(flash.uid, normalFoe.uid)).accepted(), "pas Invoqué Spécialement");
        attack(d, flash, sb);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sa));
        assertEquals(ZoneType.GRAVEYARD, zone(d, sb));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, normalFoe));
    }

    @Test
    void hypnosisterCrushesPendulumSummonedFoesAndLuresAttacks() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance sister = d.monster("Hypnosister", 0), other = d.monster("Beaver Warrior", 0);
        scale(d, 1, "Stargazer Magician", LEFT);
        scale(d, 1, "Timegazer Magician", RIGHT);
        CardInstance summoned = d.hand("Gemini Elf", 1);
        d.ok(1, new Action.PendulumSummon(List.of(summoned.uid)));
        d.ok(1, new Action.Select(List.of()));
        finish(d);
        scale(d, 0, "Flash Knight", LEFT);
        // 3 Échelles : les monstres adverses doivent attaquer Hypnosœur
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertFalse(d.submit(1, new Action.DeclareAttack(summoned.uid, other.uid)).accepted(), "attaque forcée sur Hypnosœur");
        d.ok(1, new Action.DeclareAttack(summoned.uid, sister.uid));
        d.settle();
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, summoned), "Invoqué par Pendule : détruit au début de la Damage Step");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sister));
    }

    @Test
    void turnToadSwapsAtkAndDef() {
        RealDuel d = main();
        CardInstance toad = scale(d, 0, "Performapal Turn Toad", LEFT);
        CardInstance elf = d.monster("Gemini Elf", 1);
        d.activate(0, toad, "pend_flip", elf);
        finish(d);
        assertEquals(900, atk(d, elf));
        RealDuel m = turn(3);
        CardInstance frog = m.monster("Performapal Turn Toad", 0), beaver = m.monster("Beaver Warrior", 0);
        m.toBattle(3);
        m.activate(0, frog, "leap", beaver);
        finish(m);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(m, beaver).position());
        assertEquals(1500, atk(m, beaver));
        assertFalse(m.canUse(0, frog), "une fois par tour");
    }

    @Test
    void hypnosisterGrowsWithScalesAndCrushesPendulumSummonedFoes() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance sister = d.monster("Hypnosister", 0);
        assertEquals(1300, atk(d, sister));
        scale(d, 0, "Stargazer Magician", LEFT);
        assertEquals(2100, atk(d, sister));
        scale(d, 0, "Flash Knight", RIGHT);
        scale(d, 1, "Stargazer Magician", LEFT);
        scale(d, 1, "Timegazer Magician", RIGHT);
        assertEquals(2100, atk(d, sister));
        // 4 Échelles : pioche à la destruction au combat
        CardInstance weak = d.monster("Kuriboh", 1);
        int hand = d.e.state().player(0).hand().size();
        d.toBattle(3);
        attack(d, sister, weak);
        d.settle();
        finish(d);
        assertEquals(hand + 1, d.e.state().player(0).hand().size());
    }

    @Test
    void pendulumBackNeedsTwoScalesAndPicksTheRightLevels() {
        RealDuel d = main();
        CardInstance back = d.setCard("Pendulum Back", 0);
        CardInstance a = d.grave("Beaver Warrior", 0), b = d.grave("Summoned Skull", 0), tooBig = d.grave("Blue-Eyes White Dragon", 0);
        assertFalse(d.canUse(0, back), "sans Échelles");
        scale(d, 0, "Stargazer Magician", LEFT);
        scale(d, 0, "Timegazer Magician", RIGHT);
        var offered = d.offer(0, back).orElseThrow();
        assertFalse(offered.targetCandidates().contains(tooBig.uid));
        d.activate(0, back, a, b);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    @Test
    void doomstarDestroysAScaleOfEitherPlayerAndDraws() {
        RealDuel d = main();
        CardInstance doom = d.monster("Doomstar Magician", 0), cost = d.hand("Beaver Warrior", 0);
        CardInstance theirs = scale(d, 1, "Flash Knight", LEFT);
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, doom, theirs);
        finish(d, cost);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, theirs));
        assertEquals(hand, d.e.state().player(0).hand().size(), "défausse 1, pioche 1");
    }

    @Test
    void doomstarNeedsACardToDraw() {
        RealDuel d = main();
        CardInstance doom = d.monster("Doomstar Magician", 0);
        d.hand("Beaver Warrior", 0);
        scale(d, 1, "Flash Knight", LEFT);
        assertTrue(d.canUse(0, doom));
        while (!d.e.state().player(0).deck().isEmpty())
            d.e.state().moveCard(d.e.state().player(0).deck().getFirst(), ZoneType.GRAVEYARD, 0, -1);
        assertFalse(d.canUse(0, doom), "« détruisez-la, puis piochez » : il faut pouvoir piocher");
    }

    // ------------------------------------------------------------------ correctif : cases, annulations, Magie en zone Pendule

    @Test
    void thePlayerChoosesEachZoneOfAPendulumSummon() {
        RealDuel d = main();
        scale(d, 0, "Stargazer Magician", LEFT);
        scale(d, 0, "Timegazer Magician", RIGHT);
        CardInstance a = d.hand("Beaver Warrior", 0), b = d.hand("Flash Knight", 0);
        CardInstance up = d.e.state().createCard(RealDuel.card("Flash Knight"), 0, ZoneType.EXTRA_DECK);
        up.setFaceUp(true);
        assertFalse(d.submit(0, new Action.PendulumSummon(List.of(a.uid, b.uid), List.of(2, 2))).accepted(), "même case");
        assertFalse(d.submit(0, new Action.PendulumSummon(List.of(a.uid), List.of(5))).accepted(), "main : pas de zone Extra");
        d.ok(0, new Action.PendulumSummon(List.of(a.uid, b.uid, up.uid), List.of(4, 1, 5)));
        finish(d);
        assertEquals(4, now(d, a).sequence());
        assertEquals(1, now(d, b).sequence());
        assertEquals(5, now(d, up).sequence());
    }

    @Test
    void negatedScaleActivationGoesToTheGraveyard() {
        RealDuel d = main();
        CardInstance knight = d.hand("Flash Knight", 0), judgment = d.setCard("Solemn Judgment", 1);
        d.ok(0, new Action.ActivatePendulumScale(knight.uid, LEFT));
        d.windowFor(1);
        d.activate(1, judgment);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight), "ocgcore : activation annulée = pas d'Extra Deck");
    }

    @Test
    void negatedPendulumSummonSendsToTheGraveyard() {
        RealDuel d = main();
        scale(d, 0, "Stargazer Magician", LEFT);
        scale(d, 0, "Timegazer Magician", RIGHT);
        CardInstance knight = d.hand("Flash Knight", 0), judgment = d.setCard("Solemn Judgment", 1);
        d.ok(0, new Action.PendulumSummon(List.of(knight.uid)));
        d.ok(0, new Action.Select(List.of()));
        d.windowFor(1);
        d.activate(1, judgment);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight));
    }

    @Test
    void aScaleIsASpellCardAndNotAMonster() {
        RealDuel d = main();
        CardInstance knight = scale(d, 0, "Flash Knight", LEFT);
        assertTrue(now(d, knight).data.isSpell());
        assertFalse(now(d, knight).data.isMonster());
        d.e.state().moveCard(now(d, knight), ZoneType.EXTRA_DECK, 0, -1);
        assertTrue(now(d, knight).data.isMonster(), "redevient un monstre hors de la zone Pendule");
    }
}
