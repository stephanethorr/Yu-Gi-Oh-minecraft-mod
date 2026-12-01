package com.ygocraft.engine;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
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
import static com.ygocraft.engine.PsvBatchCTest.activateWhenPossible;
import static com.ygocraft.engine.PsvBatchCTest.faceUp;
import static com.ygocraft.engine.PsvBatchCTest.setTrap;
import static com.ygocraft.engine.TestCards.BEAVER_WARRIOR;
import static org.junit.jupiter.api.Assertions.*;

/** Labyrinth of Nightmare (LON), lot D : cartes liées entre elles, attaques détournées, Destiny Board. */
class LonBatchDTest {
    static final CardData CHOSEN = CardData.spell(21888494L, "Chosen One", SpellType.NORMAL, "");
    static final CardData DISPEL = CardData.spell(20765952L, "Mask of Dispel", SpellType.CONTINUOUS, "");
    static final CardData WALL = CardData.trap(18605135L, "Tornado Wall", TrapType.CONTINUOUS, "");
    static final CardData UMI = CardData.spell(22702055L, "Umi", SpellType.FIELD, "");
    static final CardData SCROLL = CardData.spell(10352095L, "Scroll of Bewitchment", SpellType.EQUIP, "");
    static final CardData BLADE = CardData.spell(55226821L, "Lightning Blade", SpellType.EQUIP, "");
    static final CardData SPRITE = effect(8687195L, "Dreamsprite", Attribute.LIGHT, MonsterRace.PLANT, 2, 300, 200);
    static final CardData COLLECTED = CardData.trap(7565547L, "Collected Power", TrapType.NORMAL, "");
    static final CardData SILENT = CardData.trap(93599951L, "Dark Spirit of the Silent", TrapType.NORMAL, "");
    static final CardData LAIR = CardData.trap(6733059L, "Skull Lair", TrapType.CONTINUOUS, "");
    static final CardData PUNCH = CardData.trap(5616412L, "Destruction Punch", TrapType.NORMAL, "");
    static final CardData BLIND = CardData.trap(32015116L, "Blind Destruction", TrapType.CONTINUOUS, "");
    static final CardData EKIBYO = CardData.spell(69954399L, "Ekibyo Drakmord", SpellType.EQUIP, "");
    static final CardData BOARD = CardData.trap(94212438L, "Destiny Board", TrapType.CONTINUOUS, "");
    static final CardData MSG_I = CardData.spell(31893528L, "Spirit Message \"I\"", SpellType.CONTINUOUS, "");
    static final CardData MSG_N = CardData.spell(67287533L, "Spirit Message \"N\"", SpellType.CONTINUOUS, "");
    static final CardData MSG_A = CardData.spell(94772232L, "Spirit Message \"A\"", SpellType.CONTINUOUS, "");
    static final CardData MSG_L = CardData.spell(30170981L, "Spirit Message \"L\"", SpellType.CONTINUOUS, "");
    static final CardData MST = CardData.spell(5318639L, "Mystical Space Typhoon", SpellType.QUICK_PLAY, "");
    static final CardData POT = CardData.spell(55144522L, "Pot of Greed", SpellType.NORMAL, "");
    static final CardData WARRIOR = monster(1001L, "Warrior", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1500, 1200);
    static final CardData FIEND = monster(1021L, "Fiend", MonsterFrame.NORMAL, Attribute.DARK, MonsterRace.FIEND, 4, 1600, 1000);
    static final CardData SHELL = monster(1022L, "Shell", MonsterFrame.NORMAL, Attribute.WATER, MonsterRace.ROCK, 3, 300, 2000);

    static DuelEngine engine() { return engine(43L); }

    static DuelEngine engine(long seed) {
        return LonBatchATest.engine(List.of(CHOSEN, DISPEL, WALL, UMI, SCROLL, BLADE, SPRITE, COLLECTED, SILENT, LAIR, PUNCH, BLIND, EKIBYO,
                BOARD, MSG_I, MSG_N, MSG_A, MSG_L, MST, POT, WARRIOR, FIEND, SHELL, BEAVER_WARRIOR), seed);
    }

    @Test
    void chosenOneEitherSummonsTheMonsterOrLosesEverything() {
        int summoned = 0, lost = 0;
        for (long seed = 1; seed <= 30; seed++) {                   // plusieurs tirages : les deux issues doivent apparaître
            DuelEngine e = engine(seed);
            for (CardInstance c : e.state().player(0).hand()) e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
            CardInstance spell = inHand(e, CHOSEN, 0);
            inHand(e, POT, 0);
            CardInstance monster = inHand(e, FIEND, 0);
            assertFalse(canActivate(e, 0, spell), "il faut 2 cartes non-monstres en plus de Chosen One");
            inHand(e, MST, 0);
            play(e, 0, spell);
            assertTrue(e.state().player(0).hand().isEmpty());
            if (monster.zone() == ZoneType.MONSTER_ZONE) summoned++; else { lost++; assertEquals(ZoneType.GRAVEYARD, monster.zone()); }
        }
        assertTrue(summoned > 0 && lost > summoned, "environ 1 chance sur 3 : " + summoned + " réussites, " + lost + " échecs");
    }

    @Test
    void maskOfDispelFollowsTheChosenSpell() {
        DuelEngine e = engine();
        CardInstance umi = put(e, UMI, 1, ZoneType.FIELD_ZONE, 0);
        umi.setFaceUp(true);
        CardInstance mask = inHand(e, DISPEL, 0);
        play(e, 0, mask, umi);
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(7500, lp(e, 1));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, mask.zone());
        play(e, 0, inHand(e, MST, 0), umi);
        assertEquals(ZoneType.GRAVEYARD, mask.zone(), "la Magie choisie est partie");
    }

    @Test
    void tornadoWallNeedsUmiAndStopsAttackDamage() {
        DuelEngine e = engine();
        CardInstance wall = setTrap(e, WALL, 0, 0);
        CardInstance attacker = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        advanceTo(e, 2, Phase.MAIN1);
        assertFalse(canActivate(e, 0, wall));
        CardInstance umi = put(e, UMI, 1, ZoneType.FIELD_ZONE, 0);
        umi.setFaceUp(true);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
        activateWhenPossible(e, 0, wall, List.of());
        drain(e);
        assertEquals(8000, lp(e, 0));
        advanceTo(e, 2, Phase.MAIN2);
        play(e, 1, inHand(e, MST, 1), umi);
        assertEquals(ZoneType.GRAVEYARD, wall.zone(), "Umi est partie : détruite");
    }

    @Test
    void scrollOfBewitchmentChangesTheAttributeForOtherEffects() {
        DuelEngine e = engine();
        CardInstance fiend = put(e, FIEND, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance warrior = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        play(e, 0, inHand(e, BLADE, 0), warrior);
        assertEquals(1600, e.effectiveAtk(fiend));
        CardInstance scroll = inHand(e, SCROLL, 0);
        use(e, 0, scroll, "activate", fiend);
        PsvBatchITest.choose(e, "ygocraft.attribute.water");
        drain(e);
        assertEquals(1100, e.effectiveAtk(fiend), "devenu EAU : -500 avec Lightning Blade");
        play(e, 0, inHand(e, MST, 0), scroll);
        assertEquals(1600, e.effectiveAtk(fiend));
    }

    @Test
    void dreamspriteRedirectsTheAttack() {
        DuelEngine e = engine();
        CardInstance sprite = put(e, SPRITE, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance other = put(e, FIEND, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance attacker = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, sprite.uid)));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, sprite.zone());
        assertEquals(ZoneType.MONSTER_ZONE, other.zone());
        assertEquals(ZoneType.GRAVEYARD, attacker.zone(), "1500 contre 1600");
    }

    @Test
    void collectedPowerMovesEquipsAndDestroysTheWrongOnes() {
        DuelEngine e = engine();
        CardInstance warrior = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance fiend = put(e, FIEND, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance blade = inHand(e, BLADE, 0), ekibyo = inHand(e, EKIBYO, 0);
        play(e, 0, blade, warrior);
        play(e, 0, ekibyo, warrior);
        CardInstance trap = setTrap(e, COLLECTED, 0, 4);
        advanceTo(e, 3, Phase.MAIN1);
        play(e, 0, trap, fiend);
        assertEquals(ZoneType.GRAVEYARD, blade.zone(), "Guerrier seulement : cible incorrecte");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, ekibyo.zone());
        assertEquals(fiend.uid, (int) ekibyo.equippedToUid());
        assertEquals(1500, e.effectiveAtk(warrior));
    }

    @Test
    void darkSpiritOfTheSilentMakesAnotherMonsterAttack() {
        DuelEngine e = engine();
        CardInstance trap = setTrap(e, SILENT, 0, 0);
        CardInstance mine = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance strong = put(e, FIEND, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance weak = put(e, SHELL, 1, ZoneType.MONSTER_ZONE, 1);
        weak.setPosition(BattlePosition.FACE_UP_DEFENSE);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(strong.uid, mine.uid)));
        activateWhenPossible(e, 0, trap, List.of(weak.uid));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone());
        assertEquals(ZoneType.MONSTER_ZONE, strong.zone());
        assertEquals(ZoneType.GRAVEYARD, weak.zone(), "mis en Attaque (300) puis attaque contre 1500");
        assertEquals(8000 - 1200, lp(e, 1));
        assertFalse(e.submit(1, new Action.DeclareAttack(strong.uid, mine.uid)).accepted(), "son attaque a été annulée");
    }

    @Test
    void skullLairBanishesExactlyTheTargetsLevel() {
        DuelEngine e = engine();
        CardInstance lair = faceUp(e, LAIR, 0, 0);
        CardInstance level4 = put(e, FIEND, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance level3 = put(e, SHELL, 1, ZoneType.MONSTER_ZONE, 1);
        List<CardInstance> dead = new ArrayList<>();
        for (int i = 0; i < 3; i++) dead.add(put(e, WARRIOR, 0, ZoneType.GRAVEYARD, 0));
        var offer = e.activatable(0).stream().filter(a -> a.uid() == lair.uid).findFirst().orElseThrow();
        assertEquals(List.of(level3.uid), offer.targetCandidates(), "3 monstres au Cimetière : Niveau 3 au plus");
        use(e, 0, lair, "feast", level3);
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(3, q.min());
        assertEquals(3, q.max());
        ok(e.submit(0, new Action.Select(q.candidates())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, level3.zone());
        assertEquals(ZoneType.MONSTER_ZONE, level4.zone());
        dead.forEach(c -> assertEquals(ZoneType.BANISHED, c.zone()));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, lair.zone());
    }

    @Test
    void destructionPunchDestroysAWeakerAttackerAfterNormalDamage() {
        DuelEngine e = engine();
        CardInstance trap = setTrap(e, PUNCH, 0, 0);
        CardInstance shell = put(e, SHELL, 0, ZoneType.MONSTER_ZONE, 0);
        shell.setPosition(BattlePosition.FACE_UP_DEFENSE);
        CardInstance attacker = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, shell.uid)));
        activateWhenPossible(e, 0, trap, List.of());
        drain(e);
        assertEquals(8000 - 500, lp(e, 1), "le calcul des dommages a lieu normalement");
        assertEquals(ZoneType.GRAVEYARD, attacker.zone());
    }

    @Test
    void blindDestructionDestroysTheRolledLevelAndShowsTheDie() {
        DuelEngine e = engine();
        faceUp(e, BLIND, 0, 0);
        List<CardInstance> byLevel = new ArrayList<>();
        for (int level = 1; level <= 5; level++)
            byLevel.add(put(e, monster(1100L + level, "L" + level, MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.ROCK, level, 100, 100),
                    1, ZoneType.MONSTER_ZONE, level - 1));
        CardInstance big = put(e, monster(1108L, "L8", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.ROCK, 8, 100, 100), 0, ZoneType.MONSTER_ZONE, 0);
        int die = 0;
        for (int i = 0; i < 80 && die == 0; i++) {
            PendingDecision d = e.pendingDecision();
            SubmitResult r = d instanceof PendingDecision.RespondWindow w ? e.submit(w.player(), new Action.Pass())
                    : d instanceof PendingDecision.PlaceTrigger t ? e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()))
                    : d instanceof PendingDecision.DiscardExcess x ? e.submit(x.player(), new Action.Discard(x.handUids().subList(0, x.count())))
                    : e.submit(e.state().turnPlayer(), new Action.NextPhase());
            ok(r);
            for (DuelEvent ev : r.events()) if (ev instanceof DuelEvent.DiceRolled roll) die = roll.value();
        }
        assertTrue(die >= 1 && die <= 6, "le résultat est montré");
        assertEquals(3, e.state().turnNumber(), "votre Standby Phase");
        for (int level = 1; level <= 5; level++)
            assertEquals(level == die ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, byLevel.get(level - 1).zone(), "Niveau " + level + ", dé " + die);
        assertEquals(die == 6 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, big.zone());
    }

    @Test
    void ekibyoDrakmordKillsAfterTwoTurnsOfTheControllerAndComesBack() {
        DuelEngine e = engine();
        CardInstance victim = put(e, FIEND, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance ekibyo = inHand(e, EKIBYO, 0);
        play(e, 0, ekibyo, victim);
        toBattleStep(e, 2);
        assertFalse(e.submit(1, new Action.DeclareAttack(victim.uid, Action.DeclareAttack.DIRECT)).accepted());
        advanceTo(e, 4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, victim.zone(), "fin de son 2e tour seulement");
        advanceTo(e, 5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, victim.zone());
        assertEquals(ZoneType.HAND, ekibyo.zone());
    }

    /** Destiny Board face recto et les 4 messages : I et A dans le Deck, N et L dans la main. */
    static CardInstance board(DuelEngine e) {
        CardInstance board = faceUp(e, BOARD, 0, 0);
        e.state().createCard(MSG_I, 0, ZoneType.DECK);
        e.state().createCard(MSG_A, 0, ZoneType.DECK);
        e.state().createCard(MSG_N, 0, ZoneType.HAND);
        e.state().createCard(MSG_L, 0, ZoneType.HAND);
        for (CardInstance c : e.state().player(0).hand())                         // main courte : aucune défausse
            if (c.data.id() == BEAVER_WARRIOR.id()) e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        return board;
    }

    static List<Long> messages(DuelEngine e) {
        return e.state().player(0).spellTraps().stream().map(c -> c.data.id()).filter(id -> id != BOARD.id()).toList();
    }

    @Test
    void destinyBoardPlacesTheMessagesInOrderThenWins() {
        DuelEngine e = engine();
        board(e);
        CardInstance inHand = e.state().player(0).hand().stream().filter(c -> c.data.id() == MSG_N.id()).findFirst().orElseThrow();
        assertFalse(e.submit(0, new Action.SetSpellTrap(inHand.uid, 3)).accepted(), "ne peut pas être Posée");
        assertFalse(canActivate(e, 0, inHand));
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(List.of(MSG_I.id()), messages(e));
        advanceTo(e, 5, Phase.MAIN1);
        assertEquals(List.of(MSG_I.id(), MSG_N.id()), messages(e));
        advanceTo(e, 7, Phase.MAIN1);
        assertEquals(List.of(MSG_I.id(), MSG_N.id(), MSG_A.id()), messages(e));
        assertFalse(e.state().isOver());
        for (int i = 0; i < 80 && !e.state().isOver(); i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.PlaceTrigger t) ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
            else if (d instanceof PendingDecision.SelectCards x) ok(e.submit(x.player(), new Action.Select(x.candidates().subList(0, x.min()))));
            else if (d instanceof PendingDecision.DiscardExcess x) ok(e.submit(x.player(), new Action.Discard(x.handUids().subList(0, x.count()))));
            else ok(e.submit(e.state().turnPlayer(), new Action.NextPhase()));
        }
        assertEquals(0, e.state().winner());
        assertEquals("special_win", e.state().endReason());
    }

    @Test
    void destinyBoardFallsApartWhenAMessageLeaves() {
        DuelEngine e = engine();
        CardInstance board = board(e);
        advanceTo(e, 5, Phase.MAIN1);
        CardInstance first = e.state().player(0).spellTraps().stream().filter(c -> c.data.id() == MSG_I.id()).findFirst().orElseThrow();
        advanceTo(e, 6, Phase.MAIN1);
        play(e, 1, inHand(e, MST, 1), first);
        assertEquals(ZoneType.GRAVEYARD, board.zone());
        assertTrue(messages(e).isEmpty(), "toutes les cartes sont envoyées au Cimetière");
    }
}
