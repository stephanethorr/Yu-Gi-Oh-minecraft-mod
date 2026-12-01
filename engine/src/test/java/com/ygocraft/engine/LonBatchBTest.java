package com.ygocraft.engine;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.LonBatchATest.canActivate;
import static com.ygocraft.engine.LonBatchATest.effect;
import static com.ygocraft.engine.LonBatchATest.inHand;
import static com.ygocraft.engine.LonBatchATest.lp;
import static com.ygocraft.engine.LonBatchATest.play;
import static com.ygocraft.engine.LonBatchATest.toBattleStep;
import static com.ygocraft.engine.LonBatchATest.use;
import static com.ygocraft.engine.MrdBatchATest.ok;
import static com.ygocraft.engine.MrdBatchATest.put;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.PsvBatchATest.monster;
import static com.ygocraft.engine.PsvBatchCTest.faceUp;
import static com.ygocraft.engine.PsvBatchCTest.setTrap;
import static com.ygocraft.engine.TestCards.BEAVER_WARRIOR;
import static org.junit.jupiter.api.Assertions.*;

/** Labyrinth of Nightmare (LON), lot B. */
class LonBatchBTest {
    static final CardData DOOMED = CardData.spell(19827717L, "Return of the Doomed", SpellType.NORMAL, "");
    static final CardData PANTHER = effect(38480590L, "Lady Panther", Attribute.EARTH, MonsterRace.BEAST_WARRIOR, 4, 1400, 1300);
    static final CardData SENTRY = effect(28358902L, "Crimson Sentry", Attribute.FIRE, MonsterRace.WARRIOR, 4, 1500, 1200);
    static final CardData MAIDEN = effect(84080938L, "The Forgiving Maiden", Attribute.LIGHT, MonsterRace.FAIRY, 4, 850, 2000);
    static final CardData GUARDIAN = effect(22419772L, "Fairy Guardian", Attribute.WIND, MonsterRace.FAIRY, 3, 1000, 1000);
    static final CardData BOX = CardData.trap(21598948L, "Fairy Box", TrapType.CONTINUOUS, "");
    static final CardData JAM = effect(31709826L, "Revival Jam", Attribute.WATER, MonsterRace.AQUA, 4, 1500, 500);
    static final CardData DEFENDER = CardData.trap(21558682L, "Jam Defender", TrapType.CONTINUOUS, "");
    static final CardData SAFE_RETURN = CardData.spell(57953380L, "Card of Safe Return", SpellType.CONTINUOUS, "");
    static final CardData ZOMBYRA = effect(88472456L, "Zombyra the Dark", Attribute.DARK, MonsterRace.WARRIOR, 4, 2100, 500);
    static final CardData MARYOKUTAI = effect(71466592L, "Maryokutai", Attribute.WATER, MonsterRace.AQUA, 3, 900, 900);
    static final CardData RIRYOKU = CardData.trap(70344351L, "Riryoku Field", TrapType.COUNTER, "");
    static final CardData PHANTOM = CardData.trap(69122763L, "Deal of Phantom", TrapType.NORMAL, "");
    static final CardData DRAGONIC = CardData.spell(32437102L, "Dragonic Attack", SpellType.EQUIP, "");
    static final CardData LASER = CardData.spell(5494820L, "Cyclon Laser", SpellType.EQUIP, "");
    static final CardData GRADIUS = monster(10992251L, "Gradius", MonsterFrame.NORMAL, Attribute.LIGHT, MonsterRace.MACHINE, 4, 1200, 800);
    static final CardData SPIRITUALISM = CardData.spell(15866454L, "Spiritualism", SpellType.NORMAL, "");
    static final CardData IMPERIAL = CardData.trap(61740673L, "Imperial Order", TrapType.CONTINUOUS, "");
    static final CardData JAMMER = CardData.trap(77414722L, "Magic Jammer", TrapType.COUNTER, "");
    static final CardData REBORN = CardData.spell(83764718L, "Monster Reborn", SpellType.NORMAL, "");
    static final CardData MST = CardData.spell(5318639L, "Mystical Space Typhoon", SpellType.QUICK_PLAY, "");
    static final CardData POT = CardData.spell(55144522L, "Pot of Greed", SpellType.NORMAL, "");
    static final CardData WARRIOR = monster(1001L, "Warrior", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1500, 1200);
    static final CardData STRONG = monster(1004L, "Strong", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.ROCK, 4, 1900, 1000);

    static DuelEngine engine() {
        return LonBatchATest.engine(List.of(DOOMED, PANTHER, SENTRY, MAIDEN, GUARDIAN, BOX, JAM, DEFENDER, SAFE_RETURN, ZOMBYRA, MARYOKUTAI,
                RIRYOKU, PHANTOM, DRAGONIC, LASER, GRADIUS, SPIRITUALISM, IMPERIAL, JAMMER, REBORN, MST, POT, WARRIOR, STRONG, BEAVER_WARRIOR));
    }

    /** Tour 3 (joueur 0) : son Guerrier attaque un monstre plus fort et est détruit ; on arrive en Main Phase 2. */
    static CardInstance loseAWarrior(DuelEngine e) {
        CardInstance fallen = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 4);
        CardInstance wall = put(e, STRONG, 1, ZoneType.MONSTER_ZONE, 4);
        toBattleStep(e, 3);
        ok(e.submit(0, new Action.DeclareAttack(fallen.uid, wall.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, fallen.zone());
        advanceTo(e, 3, Phase.MAIN2);
        return fallen;
    }

    @Test
    void recallMonstersReturnAFallenMonsterToTheRightPlace() {
        for (CardData d : List.of(PANTHER, SENTRY, MAIDEN)) {
            DuelEngine e = engine();
            CardInstance caller = put(e, d, 0, ZoneType.MONSTER_ZONE, 0);
            CardInstance old = put(e, WARRIOR, 0, ZoneType.GRAVEYARD, 0);     // pas détruit ce tour-ci
            assertFalse(canActivate(e, 0, caller));
            CardInstance fallen = loseAWarrior(e);
            use(e, 0, caller, "recall");
            drain(e);
            assertEquals(ZoneType.GRAVEYARD, caller.zone(), "Sacrifiée");
            assertEquals(ZoneType.GRAVEYARD, old.zone());
            List<CardInstance> deck = e.state().player(0).deck();
            if (d == PANTHER) assertEquals(WARRIOR.id(), deck.getFirst().data.id());
            else if (d == SENTRY) assertEquals(WARRIOR.id(), deck.getLast().data.id());
            else assertEquals(ZoneType.HAND, fallen.zone());
        }
    }

    @Test
    void returnOfTheDoomedWaitsForTheEndOfTheTurn() {
        DuelEngine e = engine();
        CardInstance spell = inHand(e, DOOMED, 0);
        inHand(e, STRONG, 0);
        CardInstance fallen = loseAWarrior(e);
        for (CardInstance c : e.state().player(0).hand())                   // place dans la main : pas de défausse à la fin
            if (c != spell && e.state().player(0).hand().size() > 4) e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        play(e, 0, spell);
        assertEquals(ZoneType.GRAVEYARD, fallen.zone(), "pas tout de suite");
        advanceTo(e, 4, Phase.MAIN1);
        assertEquals(ZoneType.HAND, fallen.zone());
    }

    @Test
    void fairyGuardianOnlyRecoversSpellsSentByTheOpponent() {
        DuelEngine e = engine();
        CardInstance guardian = put(e, GUARDIAN, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance set = setTrap(e, POT, 0, 0);
        CardInstance theirMst = setTrap(e, MST, 1, 0);
        use(e, 0, inHand(e, POT, 0), "activate");
        assertTrue(canActivate(e, 1, theirMst));
        use(e, 1, theirMst, "activate", set);
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, set.zone());
        use(e, 0, guardian, "recall");
        for (int i = 0; i < 6 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(List.of(set.uid), q.candidates(), "pas Pot of Greed jouée normalement");
        ok(e.submit(0, new Action.Select(List.of(set.uid))));
        drain(e);
        assertEquals(POT.id(), e.state().player(0).deck().getLast().data.id());
    }

    @Test
    void revivalJamComesBackInDefenseAndJamDefenderProtects() {
        DuelEngine e = engine();
        faceUp(e, DEFENDER, 0, 0);
        CardInstance jam = put(e, JAM, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance other = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance attacker = put(e, STRONG, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, other.uid)));
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, e.pendingDecision());
        assertTrue(t.optional());
        ok(e.submit(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of(jam.uid))));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, other.zone());
        assertEquals(ZoneType.GRAVEYARD, jam.zone(), "détruite à la place");
        assertEquals(8000 - 400 - 1000, lp(e, 0), "dommages de combat, puis 1000 LP payés");
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, jam.zone());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, jam.position());
    }

    @Test
    void cardOfSafeReturnDrawsOnlyForYourOwnGraveyard() {
        DuelEngine e = engine();
        faceUp(e, SAFE_RETURN, 0, 0);
        CardInstance mine = put(e, WARRIOR, 0, ZoneType.GRAVEYARD, 0);
        CardInstance theirs = put(e, WARRIOR, 1, ZoneType.GRAVEYARD, 0);
        int hand = e.state().player(0).hand().size();
        play(e, 0, inHand(e, REBORN, 0), theirs);
        assertEquals(hand, e.state().player(0).hand().size(), "Cimetière adverse");
        play(e, 0, inHand(e, REBORN, 0), mine);
        assertEquals(hand + 1, e.state().player(0).hand().size());
    }

    @Test
    void zombyraCannotAttackDirectlyAndLosesAtkAfterAKill() {
        DuelEngine e = engine();
        CardInstance zombyra = put(e, ZOMBYRA, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        assertFalse(e.submit(1, new Action.DeclareAttack(zombyra.uid, Action.DeclareAttack.DIRECT)).accepted());
        CardInstance victim = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(1, new Action.DeclareAttack(zombyra.uid, victim.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, victim.zone());
        assertEquals(1900, e.effectiveAtk(zombyra));
    }

    @Test
    void maryokutaiAndRiryokuFieldNegateSpells() {
        DuelEngine e = engine();
        CardInstance mary = put(e, MARYOKUTAI, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance riryoku = setTrap(e, RIRYOKU, 0, 0);
        CardInstance warrior = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        advanceTo(e, 2, Phase.MAIN1);
        CardInstance pot = inHand(e, POT, 1);
        int hand = e.state().player(1).hand().size();
        use(e, 1, pot, "activate");
        assertFalse(canActivate(e, 0, riryoku), "Pot of Greed ne cible pas");
        assertTrue(canActivate(e, 0, mary));
        use(e, 0, mary, "absorb");
        drain(e);
        assertEquals(hand - 1, e.state().player(1).hand().size(), "Pot of Greed annulée");
        assertEquals(ZoneType.GRAVEYARD, mary.zone());

        use(e, 1, inHand(e, DRAGONIC, 1), "activate", warrior);
        assertTrue(canActivate(e, 0, riryoku));
        use(e, 0, riryoku, "activate");
        drain(e);
        assertEquals(1500, e.effectiveAtk(warrior));
    }

    @Test
    void dragonicAttackMakesADragonAndCyclonLaserPierces() {
        DuelEngine e = engine();
        CardInstance warrior = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance gradius = put(e, GRADIUS, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance laser = inHand(e, LASER, 0);
        assertFalse(e.submit(0, new Action.Activate(laser.uid, "activate", List.of(warrior.uid))).accepted());
        play(e, 0, laser, gradius);
        play(e, 0, inHand(e, DRAGONIC, 0), warrior);
        assertEquals(MonsterRace.DRAGON, e.currentRace(warrior));
        assertEquals(2000, e.effectiveAtk(warrior));
        CardInstance wall = put(e, STRONG, 1, ZoneType.MONSTER_ZONE, 0);        // DEF 1000
        wall.setPosition(BattlePosition.FACE_UP_DEFENSE);
        toBattleStep(e, 3);
        ok(e.submit(0, new Action.DeclareAttack(gradius.uid, wall.uid)));
        drain(e);
        assertEquals(8000 - 500, lp(e, 1), "1500 contre 1000 DEF");
    }

    @Test
    void spiritualismIgnoresImperialOrder() {
        DuelEngine e = engine();
        CardInstance order = faceUp(e, IMPERIAL, 1, 0);
        play(e, 0, inHand(e, SPIRITUALISM, 0));
        assertEquals(ZoneType.HAND, order.zone());
    }

    @Test
    void spiritualismAlsoIgnoresACounterTrap() {
        DuelEngine e = engine();
        CardInstance jammer = setTrap(e, JAMMER, 1, 0);
        CardInstance target = setTrap(e, PHANTOM, 1, 1);
        use(e, 0, inHand(e, SPIRITUALISM, 0), "activate");
        assertTrue(canActivate(e, 1, jammer));
        use(e, 1, jammer, "activate");
        for (int i = 0; i < 10; i++) {                                // coût de Magic Jammer, puis choix de Spiritualism
            if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (e.pendingDecision() instanceof PendingDecision.SelectCards q)
                ok(e.submit(q.player(), new Action.Select(List.of(q.candidates().contains(target.uid) ? target.uid : q.candidates().getFirst()))));
            else break;
        }
        assertEquals(ZoneType.HAND, target.zone(), "Spiritualism se résout quand même");
    }

    @Test
    void dealOfPhantomCountsTheGraveyardAtActivationUntilTheEndOfTheTurn() {
        DuelEngine e = engine();
        CardInstance trap = setTrap(e, PHANTOM, 0, 0);
        CardInstance mine = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        for (int i = 0; i < 3; i++) put(e, WARRIOR, 0, ZoneType.GRAVEYARD, 0);
        put(e, POT, 0, ZoneType.GRAVEYARD, 0);
        advanceTo(e, 3, Phase.MAIN1);
        play(e, 0, trap, mine);
        put(e, WARRIOR, 0, ZoneType.GRAVEYARD, 0);
        assertEquals(1800, e.effectiveAtk(mine));
        advanceTo(e, 4, Phase.MAIN1);
        assertEquals(1500, e.effectiveAtk(mine));
    }

    @Test
    void fairyBoxZeroesTheAttackerOnlyOnACorrectCall() {
        int right = 0, wrong = 0;
        for (int call = 0; call < 2; call++) {                        // même graine : une des deux annonces est la bonne
            DuelEngine e = engine();
            faceUp(e, BOX, 0, 0);
            CardInstance attacker = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
            toBattleStep(e, 2);
            ok(e.submit(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
            for (int i = 0; i < 20; i++) {
                PendingDecision d = e.pendingDecision();
                if (d instanceof PendingDecision.PlaceTrigger t) ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
                else if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
                else if (d instanceof PendingDecision.SelectCards q) ok(e.submit(q.player(), new Action.Select(List.of(call))));
                else break;
            }
            if (lp(e, 0) == 8000) { right++; assertEquals(0, e.effectiveAtk(attacker)); }
            else { wrong++; assertEquals(6500, lp(e, 0)); }
            advanceTo(e, 2, Phase.MAIN2);
            assertEquals(1500, e.effectiveAtk(attacker), "ATK rendue à la fin de la Battle Phase");
        }
        assertEquals(1, right);
        assertEquals(1, wrong);
    }
}
