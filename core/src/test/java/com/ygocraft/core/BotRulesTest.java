package com.ygocraft.core;

import com.ygocraft.core.duel.BotDifficulty;
import com.ygocraft.core.duel.DuelBot;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Règles minimales des bots, à TOUS les niveaux : une situation réelle par règle, l'action attendue. */
class BotRulesTest {
    /** Tour 3, Main Phase 1 du bot (joueur 0) : il peut attaquer. */
    static RealDuel myTurn() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        return d;
    }

    /** Fait jouer le bot (l'adversaire passe) jusqu'à la fin de son tour ou du duel ; renvoie ses actions. */
    static List<Action> playTurn(RealDuel d, BotDifficulty level, long seed) {
        DuelBot bot = new DuelBot(level, seed);
        List<Action> done = new ArrayList<>();
        int turn = d.e.state().turnNumber();
        for (int i = 0; i < 60 && !d.e.state().isOver() && d.e.state().turnNumber() == turn
                && d.e.state().phase() != Phase.END; i++) {
            int p = d.decision().player();
            if (p != 0) {
                d.settleOneForTest();
                continue;
            }
            Action a = bot.choose(d.e, 0);
            done.add(a);
            d.ok(0, a);
        }
        return done;
    }

    static List<CardInstance> field(RealDuel d) { return d.e.state().player(0).monsters(); }

    static boolean attacked(List<Action> actions) { return actions.stream().anyMatch(a -> a instanceof Action.DeclareAttack); }

    @ParameterizedTest
    @EnumSource(BotDifficulty.class)
    void neverAttacksAStrongerMonsterAndHidesBehindDefense(BotDifficulty level) {
        for (long seed = 1; seed <= 20; seed++) {
            RealDuel d = myTurn();
            CardInstance mine = d.monster("La Jinn the Mystical Genie of the Lamp", 0);
            d.monster("Blue-Eyes White Dragon", 1);
            d.monster("Giant Soldier of Stone", 1, BattlePosition.FACE_UP_DEFENSE);
            var actions = playTurn(d, level, seed);
            // La Jinn (1800) ne bat pas le Dragon, mais peut battre le mur de 2000 ? non : aucune attaque
            assertFalse(attacked(actions), level + " attaque à perte : " + actions);
            assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(mine.uid).position(), level + " " + actions);
            assertTrue(field(d).stream().noneMatch(m -> m.position() == BattlePosition.FACE_UP_ATTACK), level + " " + actions);
        }
    }

    @ParameterizedTest
    @EnumSource(BotDifficulty.class)
    void takesTheDirectWin(BotDifficulty level) {
        for (long seed = 1; seed <= 20; seed++) {
            RealDuel d = myTurn();
            d.monster("La Jinn the Mystical Genie of the Lamp", 0, BattlePosition.FACE_UP_DEFENSE);
            d.e.state().setLifePoints(1, 1000);
            var actions = playTurn(d, level, seed);
            assertTrue(d.e.state().isOver() && d.e.state().winner() == 0, level + " rate la victoire : " + actions);
        }
    }

    @ParameterizedTest
    @EnumSource(BotDifficulty.class)
    void summonsTheBestMonsterAndNeverTributesForAWorseOne(BotDifficulty level) {
        for (long seed = 1; seed <= 10; seed++) {
            RealDuel d = myTurn();
            CardInstance skull = d.monster("Summoned Skull", 0);
            d.hand("Curse of Dragon", 0);
            CardInstance elf = d.hand("Gemini Elf", 0);
            var actions = playTurn(d, level, seed);
            assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(skull.uid).zone(), level + " sacrifie son meilleur : " + actions);
            assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(elf.uid).zone(), level + " " + actions);
        }
    }

    @ParameterizedTest
    @EnumSource(BotDifficulty.class)
    void neverWastesASpell(BotDifficulty level) {
        for (long seed = 1; seed <= 20; seed++) {
            RealDuel d = myTurn();
            d.monster("Summoned Skull", 0);
            d.monster("Man-Eater Bug", 1);
            CardInstance hole = d.hand("Dark Hole", 0);             // son camp perdrait bien plus
            CardInstance medicine = d.hand("Red Medicine", 0);      // LP intacts
            CardInstance sword = d.hand("Legendary Sword", 0);      // Guerrier : aucun chez lui
            d.monster("Giant Soldier of Stone", 1);
            var actions = playTurn(d, level, seed);
            for (CardInstance c : List.of(hole, medicine, sword))
                assertFalse(actions.stream().anyMatch(a -> a instanceof Action.Activate x && x.uid() == c.uid),
                        level + " gaspille " + c.data.name() + " : " + actions);
        }
    }

    @ParameterizedTest
    @EnumSource(BotDifficulty.class)
    void setsItsTrapAndUsesItOnAnAttack(BotDifficulty level) {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);                                 // tour du joueur 0, le bot est le joueur 1
        CardInstance attacker = d.monster("Summoned Skull", 0);
        CardInstance trap = d.setCard("Sakuretsu Armor", 1);
        d.ok(0, new Action.NextPhase());
        d.passAll();
        d.ok(0, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT));
        DuelBot bot = new DuelBot(level, 1);
        boolean used = false;
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            Action a = w.player() == 1 ? bot.choose(d.e, 1) : new Action.Pass();
            used |= a instanceof Action.Activate x && x.uid() == trap.uid;
            d.ok(w.player(), a);
        }
        assertTrue(used, level + " ne défend pas avec son Piège");
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(attacker.uid).zone());

        RealDuel mine = myTurn();
        CardInstance held = mine.hand("Sakuretsu Armor", 0);
        playTurn(mine, level, 1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, mine.e.state().card(held.uid).zone(), level + " ne pose pas son Piège");
    }
}
