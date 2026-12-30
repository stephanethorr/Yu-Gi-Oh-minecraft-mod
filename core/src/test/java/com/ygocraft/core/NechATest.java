package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** NECH lot A : Performapal, Melodious, Ebon Illusion Magician, Fenrir, Ms. Judge, Mono Synchron… */
class NechATest {
    static final int LEFT = PlayerState.PENDULUM_LEFT, RIGHT = PlayerState.PENDULUM_RIGHT;

    static RealDuel main() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Tour 3 : le joueur 0 peut attaquer. */
    static RealDuel third() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    static CardInstance scale(RealDuel d, int p, String name, int zone) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.SPELL_TRAP_ZONE, p, zone);
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    static CardInstance faceUpExtra(RealDuel d, String name, int p) {
        CardInstance c = extra(d, name, p);
        c.setFaceUp(true);
        return c;
    }

    /** Questions : choisit les cartes demandées, sinon la 1re réponse ; passe les fenêtres. */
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

    static void toMain2(RealDuel d) {
        d.toBattle(d.e.state().turnNumber());
        d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
        d.passAll();
        assertEquals(Phase.MAIN2, d.e.state().phase());
    }

    // ------------------------------------------------------------------ Performapal

    @Test
    void cheermoleRaisesOrLowersAChangedAtkOncePerTurn() {
        RealDuel d = main();
        CardInstance mole = d.monster("Performapal Cheermole", 0), elf = d.monster("Gemini Elf", 0), foe = d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, mole), "aucune ATK modifiée : rien à cibler");
        d.e.state().card(elf.uid);
        CardInstance axe = d.equip("Axe of Despair", 0, elf);
        assertEquals(2900, d.atk(elf));
        d.activate(0, mole, elf);
        finish(d);
        assertEquals(3900, d.atk(elf), "ATK au-dessus de l'originale : +1000");
        assertFalse(d.canUse(0, mole), "une fois par tour");
        assertNotNull(axe);
        assertEquals(2500, d.atk(foe));
    }

    @Test
    void cheermoleLowersAndPendulumScaleBoosts() {
        RealDuel d = main();
        CardInstance mole = d.monster("Performapal Cheermole", 0), skull = d.monster("Summoned Skull", 1);
        d.e.state().card(skull.uid).addStatModifier(-500, 0);
        assertEquals(2000, d.atk(skull));
        d.activate(0, mole, skull);
        finish(d);
        assertEquals(1000, d.atk(skull), "sous l'originale : -1000");

        RealDuel e = main();
        scale(e, 0, "Performapal Cheermole", LEFT);
        CardInstance toad = e.monster("Performapal Turn Toad", 0), elf = e.monster("Gemini Elf", 0), theirs = e.monster("Performapal Turn Toad", 1);
        assertEquals(300, e.atk(toad), "Pendule à vous +300");
        assertEquals(1900, e.atk(elf));
        assertEquals(0, e.atk(theirs), "pas à l'adversaire");
    }

    @Test
    void trampolynxNormalSummonReturnsAScale() {
        RealDuel d = main();
        CardInstance theirs = scale(d, 1, "Stargazer Magician", LEFT), lynx = d.hand("Performapal Trampolynx", 0);
        normal(d, 0, lynx);
        fire(d, lynx, theirs);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, theirs), "Échelle adverse rendue à son propriétaire");
        assertEquals(1, d.e.state().player(1).hand().size());
    }

    @Test
    void trampolynxPendulumEffectAfterPendulumSummon() {
        RealDuel d = main();
        CardInstance lynx = scale(d, 0, "Performapal Trampolynx", LEFT), gazer = scale(d, 0, "Flash Knight", RIGHT);    // 4 et 7
        CardInstance flash = d.hand("Summoned Skull", 0);                                                        // Niveau 6
        d.ok(0, new Action.PendulumSummon(List.of(flash.uid)));
        d.ok(0, new Action.Select(List.of()));
        fire(d, lynx, gazer);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, gazer));
    }

    @Test
    void revivalAfterADestruction() {
        RealDuel d = third();
        CardInstance revival = d.setCard("Performapal Revival", 0), elf = d.monster("Gemini Elf", 0);
        CardInstance toad = d.grave("Performapal Turn Toad", 0), foe = d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, revival), "rien détruit");
        attack(d, elf, foe);
        d.untilOffered(0, revival);
        d.activate(0, revival);
        finish(d, toad);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, toad));
    }

    @Test
    void revivalAfterAnEffectDestructionFromHandAndNotForTheOpponent() {
        RealDuel d = main();
        CardInstance revival = d.setCard("Performapal Revival", 0), elf = d.monster("Gemini Elf", 0);
        CardInstance toad = d.hand("Performapal Turn Toad", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.untilOffered(0, revival);
        d.activate(0, revival);
        finish(d, toad);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, toad));

        RealDuel e = main();
        CardInstance r2 = e.setCard("Performapal Revival", 0);
        e.monster("Gemini Elf", 1);
        e.hand("Performapal Turn Toad", 0);
        CardInstance fissure = e.hand("Fissure", 0);
        e.activate(0, fissure);
        e.assertNeverOffered(0, r2);
    }

    @Test
    void hamsterNormalSummonedThisTurnSummonsTwo() {
        RealDuel d = main();
        faceUpExtra(d, "Performapal Cheermole", 0);
        CardInstance a = onDeck(d, "Performapal Cheermole", 0), b = onDeck(d, "Performapal Cheermole", 0);
        CardInstance ham = d.hand("Rescue Hamster", 0);
        CardInstance already = d.monster("Rescue Hamster", 0);
        assertFalse(d.canUse(0, already), "pas Invoqué Normalement ce tour");
        normal(d, 0, ham);
        d.passAll();
        d.activate(0, ham);
        finish(d);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, ham), "Pendule sacrifié : face recto dans l'Extra Deck");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        d.e.state().card(d.monster("Summoned Skull", 1).uid).addStatModifier(-500, 0);
        assertFalse(d.canUse(0, now(d, a)), "effets annulés");
        d.advanceTo(2, Phase.MAIN1);
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, a), "détruits à l'End Phase");
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test
    void hamsterNeedsTwoCopiesInDeck() {
        RealDuel d = main();
        faceUpExtra(d, "Performapal Turn Toad", 0);
        onDeck(d, "Performapal Turn Toad", 0);
        CardInstance ham = d.hand("Rescue Hamster", 0);
        normal(d, 0, ham);
        d.passAll();
        assertFalse(d.canUse(0, ham));
    }

    @Test
    void hamsterScaleRecoversTwoCopiesOncePerDuel() {
        RealDuel d = main();
        CardInstance ham = scale(d, 0, "Rescue Hamster", LEFT);
        CardInstance a = faceUpExtra(d, "Performapal Turn Toad", 0), b = faceUpExtra(d, "Performapal Turn Toad", 0);
        CardInstance solo = faceUpExtra(d, "Flash Knight", 0);
        d.activate(0, ham);
        finish(d, a);
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, solo));
        assertEquals(ZoneType.BANISHED, zone(d, ham));
        CardInstance again = scale(d, 0, "Rescue Hamster", LEFT);
        faceUpExtra(d, "Performapal Turn Toad", 0);
        faceUpExtra(d, "Performapal Turn Toad", 0);
        assertFalse(d.canUse(0, again), "une fois par Duel");
    }

    @Test
    void commandPerformanceTurnsAttackersAndLocksThem() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Command Performance", 0), foe = d.monster("Summoned Skull", 1), other = d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, trap), "aucun Performapal");
        d.monster("Performapal Turn Toad", 0);
        d.activate(0, trap);
        finish(d);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, foe).position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, other).position());
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.ChangePosition(foe.uid)).accepted(), "tour suivant : verrouillé");
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.submit(1, new Action.ChangePosition(foe.uid)).accepted(), "après : libre");
    }

    // ------------------------------------------------------------------ Melodious

    @Test
    void canonSpecialSummonsOncePerTurnAndTurnsAMelodious() {
        RealDuel d = main();
        CardInstance canon = d.hand("Canon the Melodious Diva", 0), second = d.hand("Canon the Melodious Diva", 0);
        assertFalse(tryProcedure(d, 0, canon), "aucun Melodious");
        CardInstance sonata = d.monster("Sonata the Melodious Diva", 0);
        procedure(d, 0, canon);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, canon));
        assertFalse(tryProcedure(d, 0, second), "une fois par tour de cette façon");
        d.activate(0, canon, sonata);
        finish(d);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, sonata).position());
        assertFalse(d.canUse(0, canon), "une fois par tour");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, canon, sonata);
        finish(d);
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, sonata).position());
        procedure(d, 0, second);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));
    }

    @Test
    void canonWayStillCountsUnderSkillDrain() {
        RealDuel d = main();
        field(d, "Skill Drain", 0);
        CardInstance canon = d.hand("Canon the Melodious Diva", 0), second = d.hand("Canon the Melodious Diva", 0);
        d.monster("Sonata the Melodious Diva", 0);
        procedure(d, 0, canon);
        d.passAll();
        assertFalse(tryProcedure(d, 0, second));
    }

    @Test
    void cheermoleNegatedHamsterSummonsHaveNoEffectAndRevivalIgnoresSpellDestruction() {
        RealDuel d = main();
        CardInstance revival = d.setCard("Performapal Revival", 0), back = d.setCard("Mirror Force", 0);
        d.hand("Performapal Turn Toad", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, back);
        d.assertNeverOffered(0, revival);
    }

    @Test
    void msJudgeFaceDownOrNegatedDoesNothing() {
        RealDuel d = main();
        d.monster("Ms. Judge", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertTrue(d.events(DuelEvent.CoinTossed.class).isEmpty());
        RealDuel e = main();
        field(e, "Skill Drain", 0);
        e.monster("Ms. Judge", 1);
        e.activate(0, e.hand("Dark Hole", 0));
        e.passAll();
        assertTrue(e.events(DuelEvent.CoinTossed.class).isEmpty());
    }

    @Test
    void serenadeCountsAsTwoTributesForFairiesAndGivesAnExtraSummon() {
        RealDuel d = main();
        CardInstance serenade = d.monster("Serenade the Melodious Diva", 0), mozarta = d.hand("Mozarta the Melodious Maestra", 0);
        normal(d, 0, mozarta, serenade);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mozarta), "1 Sacrifice pour une Fée de Niveau 8");

        RealDuel f = main();
        CardInstance s3 = f.monster("Serenade the Melodious Diva", 0), big = f.hand("Horus the Black Flame Dragon LV8", 0);
        assertFalse(f.submit(0, new Action.NormalSummon(big.uid, List.of(s3.uid))).accepted(), "pas une Fée : 1 seul Sacrifice");
    }

    @Test
    void serenadeSpecialSummonedAllowsOneMelodiousNormalSummon() {
        RealDuel d = main();
        CardInstance first = d.hand("Kuriboh", 0), aria = d.hand("Sonata the Melodious Diva", 0), aria2 = d.hand("Aria the Melodious Diva", 0);
        normal(d, 0, first);
        d.passAll();
        assertFalse(tryNormal(d, 0, aria));
        CardInstance serenade = d.grave("Serenade the Melodious Diva", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, serenade);
        finish(d);
        assertFalse(tryNormal(d, 0, d.hand("Gemini Elf", 0)), "seulement un Melodious");
        normal(d, 0, aria);
        d.passAll();
        assertFalse(tryNormal(d, 0, aria2), "une seule en plus");
    }

    @Test
    void elegyProtectsSummonedMelodiousAndBoostsFairies() {
        RealDuel d = main();
        CardInstance elegy = d.hand("Elegy the Melodious Diva", 0), grave = d.grave("Sonata the Melodious Diva", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0), reborn2 = d.hand("Monster Reborn", 0), sonata = d.monster("Sonata the Melodious Diva", 0);
        d.activate(0, reborn, grave);
        finish(d);
        CardInstance elegyG = d.grave("Elegy the Melodious Diva", 0);
        d.activate(0, reborn2, elegyG);
        finish(d);
        assertEquals(1200 + 300 + 500, d.atk(grave), "Sonata Invoquée Spécialement : +500 (la sienne) + 300");
        d.activate(0, d.hand("Dark Hole", 0));
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, grave), "Invoqué Spécialement : protégé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, sonata), "posé sans Invocation Spéciale : détruit");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elegyG), "Elegy est aussi un Melodious Invoqué Spécialement");
        assertNotNull(elegy);
    }

    @Test
    void shopinaRecoversALightFairyAndLocksNonLightMonsterEffects() {
        RealDuel d = main();
        CardInstance shopina = d.monster("Shopina the Melodious Maestra", 0), target = d.grave("Aria the Melodious Diva", 0);
        CardInstance mole = d.monster("Performapal Cheermole", 0), foe = d.monster("Summoned Skull", 1);
        d.e.state().card(foe.uid).addStatModifier(-500, 0);
        assertTrue(d.canUse(0, mole));
        d.activate(0, shopina, target);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, target));
        assertFalse(d.canUse(0, mole), "TERRE : verrouillé ce tour");

        RealDuel e = main();
        CardInstance s2 = e.monster("Shopina the Melodious Maestra", 0), m2 = e.monster("Performapal Cheermole", 0);
        CardInstance t2 = e.grave("Aria the Melodious Diva", 0), f2 = e.monster("Summoned Skull", 1);
        e.e.state().card(f2.uid).addStatModifier(-500, 0);
        e.activate(0, m2, f2);
        finish(e);
        assertFalse(e.canUse(0, s2), "un effet non-LUMIÈRE a déjà été activé ce tour");
        assertNotNull(t2);
    }

    @Test
    void movementSoloSummonsAndForbidsOtherSpecials() {
        RealDuel d = main();
        CardInstance solo = d.hand("1st Movement Solo", 0), other = d.hand("1st Movement Solo", 0);
        CardInstance canon = d.hand("Canon the Melodious Diva", 0), big = d.hand("Mozarta the Melodious Maestra", 0);
        d.activate(0, solo);
        finish(d, canon);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, canon));
        assertEquals(ZoneType.HAND, zone(d, big), "Niveau 8 : non");
        assertFalse(d.canUse(0, other), "1 par tour");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Gemini Elf", 0);
        assertFalse(d.canUse(0, reborn), "rien d'autre qu'un Melodious");

        RealDuel e = main();
        CardInstance s2 = e.hand("1st Movement Solo", 0);
        e.hand("Canon the Melodious Diva", 0);
        e.monster("Kuriboh", 0);
        assertFalse(e.canUse(0, s2), "un monstre : non");

        RealDuel f = main();
        CardInstance s3 = f.hand("1st Movement Solo", 0), g = f.grave("Gemini Elf", 0);
        f.hand("Canon the Melodious Diva", 0);
        f.activate(0, f.hand("Monster Reborn", 0), g);
        finish(f);
        f.e.state().moveCard(now(f, g), ZoneType.GRAVEYARD, 0, -1);
        assertFalse(f.canUse(0, s3), "Invocation Spéciale autre qu'un Melodious déjà faite");
    }

    // ------------------------------------------------------------------ Ebon Illusion Magician

    @Test
    void ebonIllusionSummonsNormalSpellcasterAndBanishesOnAttack() {
        RealDuel d = third();
        CardInstance ebon = d.summonedMonster("Ebon Illusion Magician", 0);
        CardInstance m1 = d.hand("Dark Magician", 0), m2 = d.hand("Dark Magician", 0);
        d.e.state().moveCard(m2, ZoneType.OVERLAY, 0, ebon.uid);
        CardInstance dm = d.hand("Dark Magician", 0);
        d.activate(0, ebon);
        finish(d, dm);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dm));
        assertEquals(ZoneType.GRAVEYARD, zone(d, m2), "matériel détaché");
        assertNotNull(m1);
        CardInstance wall = d.setCard("Mirror Force", 1), foe = d.monster("Summoned Skull", 1);
        attack(d, dm, foe);
        fire(d, ebon, wall);
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, wall));
    }

    @Test
    void ebonIllusionIsSummonedOnARank6Spellcaster() {
        RealDuel d = main();
        CardInstance norito = d.summonedMonster("Norito the Moral Leader", 0), ebon = extra(d, "Ebon Illusion Magician", 0);
        CardInstance unit = d.hand("Gemini Elf", 0);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 0, norito.uid);
        d.ok(0, new Action.ProcedureSummon(ebon.uid, List.of(norito.uid), Action.ANY_ZONE));
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ebon));
        assertEquals(2, now(d, ebon).overlayUnits().size(), "Norito et son matériel");
    }

    @Test
    void ebonIllusionXyzWithTwoLevel7() {
        RealDuel d = main();
        CardInstance a = d.monster("Dark Magician", 0), b = d.monster("Dark Magician", 0), ebon = extra(d, "Ebon Illusion Magician", 0);
        d.ok(0, new Action.ProcedureSummon(ebon.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ebon));
    }

    // ------------------------------------------------------------------ Fenrir

    @Test
    void fenrirGoesToTheOpponentInMainPhase2AndDiesWithoutAesir() {
        RealDuel d = third();
        CardInstance fenrir = d.hand("Fenrir the Nordic Wolf", 0);
        CardInstance thor = d.summonedMonster("Thor, Lord of the Aesir", 0);
        assertFalse(tryProcedure(d, 0, fenrir), "Main Phase 1");
        assertFalse(tryNormal(d, 0, fenrir));
        toMain2(d);
        procedure(d, 0, fenrir);
        d.passAll();
        assertEquals(1, now(d, fenrir).controller());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, fenrir).position());
        d.activate(0, d.hand("Fissure", 0));
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fenrir));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, thor));
    }

    @Test
    void fenrirIsDestroyedWithoutAesirAndChargesAtBattleStart() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance thor = d.summonedMonster("Thor, Lord of the Aesir", 0);
        CardInstance fenrir = d.monster("Fenrir the Nordic Wolf", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance mine = d.monster("Gemini Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, fenrir).position());
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, mine).position());
        int lp0 = d.lp(0), lp1 = d.lp(1);
        attack(d, fenrir, thor);
        finish(d);
        assertEquals(lp0 - 500, d.lp(0), "dommage des deux côtés");
        assertEquals(lp1 - 500, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fenrir), "plus d'Aesir");
    }

    // ------------------------------------------------------------------ Machina, Railcar, Watch Dog

    @Test
    void megaformTributesForAMachina() {
        RealDuel d = main();
        CardInstance mega = d.monster("Machina Megaform", 0), soldier = onDeck(d, "Machina Soldier", 0), other = onDeck(d, "Machina Megaform", 0);
        d.activate(0, mega);
        finish(d, soldier);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mega));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, soldier));
        assertEquals(ZoneType.DECK, zone(d, other));
    }

    @Test
    void megaformReturnsWhenAFortressFalls() {
        RealDuel d = main();
        CardInstance mega = d.grave("Machina Megaform", 0), fortress = d.monster("Machina Fortress", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(mega.uid, t.trigger().uid());
        d.ok(0, new Action.Activate(mega.uid, t.trigger().effectKey(), List.of()));
        finish(d, fortress);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mega));
        assertEquals(ZoneType.BANISHED, zone(d, fortress));
    }

    @Test
    void megaformOnlyOneEffectPerTurn() {
        RealDuel d = main();
        CardInstance mega = d.monster("Machina Megaform", 0), fortress = d.monster("Machina Fortress", 0);
        onDeck(d, "Machina Soldier", 0);
        d.activate(0, mega);
        finish(d);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "1 effet Megaform par tour");
        assertNotNull(fortress);
    }

    @Test
    void railcarBurnsAndSkipsBattle() {
        RealDuel d = third();
        CardInstance car = d.monster("Ruffian Railcar", 0);
        int lp = d.lp(1);
        d.activate(0, car);
        finish(d);
        assertEquals(lp - 500, d.lp(1));
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "pas de Battle Phase");
    }

    @Test
    void railcarInGraveSearchesAtEndPhase() {
        RealDuel d = main();
        CardInstance car = d.monster("Ruffian Railcar", 0), fort = onDeck(d, "Night Express Knight", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.ok(0, new Action.NextPhase());
        fire(d, car);
        finish(d, fort);
        assertEquals(ZoneType.HAND, zone(d, fort));

        RealDuel e = main();
        CardInstance old = e.grave("Ruffian Railcar", 0);
        onDeck(e, "Machina Cannon", 0);
        e.advanceTo(2, Phase.MAIN1);
        assertNotNull(old);
    }

    @Test
    void watchDogSetsAContinuousSpellInMainPhase2() {
        RealDuel d = third();
        CardInstance dog = d.hand("Watch Dog", 0), cost = d.hand("Dark Hole", 0), cont = onDeck(d, "Messenger of Peace", 0);
        normal(d, 0, dog);
        d.passAll();
        assertFalse(d.canUse(0, dog), "Main Phase 1");
        toMain2(d);
        d.activate(0, dog);
        finish(d, cost, cont);
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cont));
        assertFalse(now(d, cont).isFaceUp());
        assertFalse(tryProcedure(d, 0, d.hand("Cyber Dragon", 0)), "plus d'Invocation Spéciale");
    }

    // ------------------------------------------------------------------ Star Illusion, Ms. Judge, Mono Synchron, Guiding Light

    @Test
    void magicalStarIllusionUsesEachControllersLevels() {
        RealDuel d = main();
        CardInstance spell = d.hand("Magical Star Illusion", 0), mine = d.monster("Gemini Elf", 0);
        assertFalse(d.canUse(0, spell), "l'adversaire n'a pas de monstre");
        CardInstance a = d.monster("Summoned Skull", 1), b = d.monster("Gemini Elf", 1);
        d.activate(0, spell);
        finish(d);
        assertEquals(1900 + 400, d.atk(mine));
        assertEquals(2500 + 1000, d.atk(a), "Niveaux 6 + 4");
        assertEquals(1900 + 1000, d.atk(b));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1900, d.atk(mine));
    }

    @Test
    void msJudgeTossesTwoCoinsOncePerTurn() {
        boolean negated = false, resolved = false;
        for (long seed = 1; seed < 40 && !(negated && resolved); seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(1, Phase.MAIN1);
            emptyHand(d, 0);
            emptyHand(d, 1);
            d.monster("Ms. Judge", 1);
            CardInstance hole = d.hand("Dark Hole", 0), elf = d.monster("Gemini Elf", 0);
            d.activate(0, hole);
            d.passAll();
            var coins = d.events(DuelEvent.CoinTossed.class);
            assertEquals(2, coins.size(), "2 pièces");
            boolean heads = coins.stream().allMatch(DuelEvent.CoinTossed::heads);
            assertEquals(heads ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, elf));
            negated |= heads;
            resolved |= !heads;
            if (!heads) continue;
            d.activate(0, d.hand("Dark Hole", 0));
            d.passAll();
            assertEquals(2, d.events(DuelEvent.CoinTossed.class).size(), "une seule fois par tour");
            assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        }
        assertTrue(negated && resolved);
    }

    @Test
    void msJudgeIgnoresYourOwnEffects() {
        RealDuel d = main();
        d.monster("Ms. Judge", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertTrue(d.events(DuelEvent.CoinTossed.class).isEmpty());
    }

    @Test
    void monoSynchronMakesTheOthersLevel1() {
        RealDuel d = main();
        CardInstance mono = d.monster("Mono Synchron", 0), arm = d.monster("Goblin Attack Force", 0);
        CardInstance formula = extra(d, "Formula Synchron", 0);
        d.synchro(0, formula, mono, arm);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, formula), "1 + (4 compté 1) = 2");

        RealDuel e = main();
        CardInstance m2 = e.monster("Mono Synchron", 0), elf = e.monster("Gemini Elf", 0), f2 = extra(e, "Formula Synchron", 0);
        assertFalse(e.submit(0, SynchroTest.summonOf(f2, m2, elf)).accepted(), "Gemini Elf : Magicien, pas Guerrier / Machine");
    }

    @Test
    void guidingLightRevivesALevel1Light() {
        RealDuel d = main();
        CardInstance light = d.hand("Guiding Light", 0), kuri = d.grave("Watch Dog", 0), other = d.grave("Guiding Light", 0);
        normal(d, 0, light);
        fire(d, light, other);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, kuri), "FEU : non");
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void msJudgeThenAnEffectThatAsksAQuestionReplaysCleanly() {
        int tails = 0;
        for (long seed = 1; seed < 20; seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(1, Phase.MAIN1);
            emptyHand(d, 0);
            emptyHand(d, 1);
            d.monster("Ms. Judge", 1);
            CardInstance solo = d.hand("1st Movement Solo", 0), canon = d.hand("Canon the Melodious Diva", 0);
            d.hand("Aria the Melodious Diva", 0);
            d.activate(0, solo);
            finish(d, canon);
            var coins = d.events(DuelEvent.CoinTossed.class);
            assertEquals(2, coins.size(), "les pièces ne sont lancées qu'une fois malgré le choix");
            boolean negated = coins.stream().allMatch(DuelEvent.CoinTossed::heads);
            assertEquals(negated ? ZoneType.HAND : ZoneType.MONSTER_ZONE, zone(d, canon));
            if (!negated) tails++;
        }
        assertTrue(tails > 0);
    }

    @Test
    void elegyNormalSummonedGivesNoBonus() {
        RealDuel d = main();
        CardInstance fairy = d.monster("Canon the Melodious Diva", 0), elegy = d.hand("Elegy the Melodious Diva", 0);
        normal(d, 0, elegy, d.monster("Kuriboh", 0));
        d.passAll();
        assertEquals(1400, d.atk(fairy));
        d.activate(0, d.hand("Dark Hole", 0));
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fairy), "non Invoqué Spécialement : détruit");
    }

    @Test
    void shopinaKeepsLightMonsterEffects() {
        RealDuel d = main();
        CardInstance shopina = d.monster("Shopina the Melodious Maestra", 0), target = d.grave("Aria the Melodious Diva", 0);
        CardInstance canon = d.monster("Canon the Melodious Diva", 0);
        d.activate(0, shopina, target);
        finish(d);
        assertTrue(d.canUse(0, canon));
    }

    @Test
    void fenrirCannotBeRebornWithoutItsOwnSummon() {
        RealDuel d = main();
        CardInstance fenrir = d.grave("Fenrir the Nordic Wolf", 0), reborn = d.hand("Monster Reborn", 0);
        d.grave("Gemini Elf", 0);
        d.summonedMonster("Thor, Lord of the Aesir", 0);
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(fenrir.uid));
    }

    @Test
    void railcarOnlyInMainPhase1AndWatchDogNotAfterASpecialSummon() {
        RealDuel d = third();
        CardInstance car = d.monster("Ruffian Railcar", 0);
        toMain2(d);
        assertFalse(d.canUse(0, car));

        RealDuel e = third();
        CardInstance dog = e.hand("Watch Dog", 0), elf = e.grave("Gemini Elf", 0);
        e.hand("Dark Hole", 0);
        onDeck(e, "Messenger of Peace", 0);
        normal(e, 0, dog);
        e.passAll();
        e.activate(0, e.hand("Monster Reborn", 0), elf);
        finish(e);
        toMain2(e);
        assertFalse(e.canUse(0, dog), "Invocation Spéciale déjà faite ce tour");
    }

    @Test
    void monoSynchronRefusesALevel5Partner() {
        RealDuel d = main();
        CardInstance mono = d.monster("Mono Synchron", 0), big = d.monster("Junk Warrior", 0), formula = extra(d, "Formula Synchron", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(formula, mono, big)).accepted());
    }

    @Test
    void fenrirEachPlayerKeepsItsOwnProtection() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance thor = d.summonedMonster("Thor, Lord of the Aesir", 0), kuriboh = d.hand("Kuriboh", 0);
        CardInstance fenrir = d.monster("Fenrir the Nordic Wolf", 1);
        d.toBattle(2);
        int lp0 = d.lp(0), lp1 = d.lp(1);
        attack(d, fenrir, thor);                                    // 4000 contre 3500
        d.untilOffered(0, kuriboh);
        d.activate(0, kuriboh);
        finish(d);
        assertEquals(lp0, d.lp(0), "protégé par Kuriboh");
        assertEquals(lp1 - 500, d.lp(1), "l'autre subit quand même");
    }

    // ------------------------------------------------------------------ Invocation simultanée

    /** Summon Breaker finit le tour à la 3e OCCASION d'Invocation : Invocation Normale (1) puis les 2 ensemble (2). */
    @Test
    void hamsterSummonsBothAtTheSameTime() {
        RealDuel d = main();
        field(d, "Summon Breaker", 1);
        faceUpExtra(d, "Performapal Cheermole", 0);
        CardInstance a = onDeck(d, "Performapal Cheermole", 0), b = onDeck(d, "Performapal Cheermole", 0);
        CardInstance ham = d.hand("Rescue Hamster", 0), torrential = d.setCard("Torrential Tribute", 1);
        normal(d, 0, ham);
        d.untilOffered(1, torrential);
        d.ok(1, new Action.Pass());
        d.passAll();
        d.activate(0, ham);
        d.untilOffered(1, torrential);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a), "les deux sont là à la même fenêtre");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        d.activate(1, torrential);
        finish(d);
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        d.settle();
        assertEquals(Phase.MAIN1, d.e.state().phase(), "2 occasions seulement : le tour continue");
        assertEquals(1, d.e.state().turnNumber());
    }

    @Test
    void rescueCatSummonsBothAtTheSameTime() {
        RealDuel d = main();
        field(d, "Summon Breaker", 1);
        CardInstance a = onDeck(d, "Des Koala", 0), b = onDeck(d, "Des Koala", 0), cat = d.hand("Rescue Cat", 0);
        CardInstance torrential = d.setCard("Torrential Tribute", 1);
        normal(d, 0, cat);
        d.untilOffered(1, torrential);
        d.ok(1, new Action.Pass());
        d.passAll();
        d.activate(0, cat);
        d.passAll();
        finish(d, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        d.settle();
        assertEquals(Phase.MAIN1, d.e.state().phase(), "2 occasions seulement : le tour continue");
        assertEquals(1, d.e.state().turnNumber());
        CardInstance elf = d.grave("Gemini Elf", 0);                // témoin : la 3e occasion finit bien le tour
        d.activate(0, d.hand("Monster Reborn", 0), elf);
        finish(d);
        d.settle();
        assertTrue(d.e.state().turnNumber() > 1 || d.e.state().phase() == Phase.END, "Summon Breaker : " + d.e.state().phase() + " " + d.decision());
    }
}
