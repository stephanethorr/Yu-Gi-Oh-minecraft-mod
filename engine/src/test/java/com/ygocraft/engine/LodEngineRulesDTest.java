package com.ygocraft.engine;

import com.ygocraft.cards.lod.LodScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.LonBatchATest.effect;
import static com.ygocraft.engine.LonBatchATest.toBattleStep;
import static com.ygocraft.engine.MrdBatchATest.ok;
import static com.ygocraft.engine.MrdBatchATest.put;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.TestCards.deckOf;
import static com.ygocraft.engine.TestCards.mapRepo;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Règles du moteur ajoutées pour le lot D de LOD (24d-5) : cible d'attaque choisie par l'adversaire, attaques seulement
 * directes, dommages divisés, « attaque chaque monstre une fois », modification « pendant ce calcul des dommages »,
 * Battle Phase sautée, effet différé avant la pioche, mémoire du duel et « détruit sur le Terrain ce tour-ci ».
 */
class LodEngineRulesDTest {
    static final CardData PATRICIAN = effect(19153634L, "Patrician of Darkness", Attribute.DARK, MonsterRace.ZOMBIE, 5, 2000, 1400);
    static final CardData INABA = effect(77084837L, "Inaba White Rabbit", Attribute.EARTH, MonsterRace.BEAST, 3, 700, 500);
    static final CardData SUSA = effect(40473581L, "Susa Soldier", Attribute.EARTH, MonsterRace.THUNDER, 4, 2000, 1600);
    static final CardData ASURA = effect(2134346L, "Asura Priest", Attribute.LIGHT, MonsterRace.FAIRY, 4, 1700, 1200);
    static final CardData LILY = effect(79575620L, "Injection Fairy Lily", Attribute.EARTH, MonsterRace.SPELLCASTER, 3, 400, 1500);
    static final CardData NOSE = effect(2356994L, "Great Long Nose", Attribute.DARK, MonsterRace.BEAST_WARRIOR, 5, 1900, 1700);
    static final CardData HINO = effect(75745607L, "Hino-Kagu-Tsuchi", Attribute.FIRE, MonsterRace.PYRO, 8, 2800, 2900);
    static final CardData BEHEMOTH = effect(43586926L, "Twin-Headed Behemoth", Attribute.WIND, MonsterRace.DRAGON, 3, 1500, 1200);
    static final CardData WEAK = effect(2L, "Weak", Attribute.WATER, MonsterRace.AQUA, 2, 300, 200);
    static final CardData WALL = effect(7L, "Wall", Attribute.EARTH, MonsterRace.ROCK, 4, 0, 2000);
    static final CardData BLUE = effect(6L, "Big Dragon", Attribute.LIGHT, MonsterRace.DRAGON, 8, 3000, 2500);

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LodScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(PATRICIAN, INABA, SUSA, ASURA, LILY, NOSE, HINO, BEHEMOTH, WEAK, WALL, BLUE,
                TestCards.BEAVER_WARRIOR), s, DuelConfig.STANDARD, 5L);
        e.start(deckOf(TestCards.BEAVER_WARRIOR, 40), deckOf(TestCards.BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static int lp(DuelEngine e, int p) { return e.state().player(p).lifePoints(); }

    /** OPPONENT_CHOOSES_ATTACK_TARGETS : l'attaque attend le choix du défenseur, parmi les cibles légales seulement. */
    @Test
    void defenderChoosesTheAttackTarget() {
        DuelEngine e = engine();
        CardInstance patrician = put(e, PATRICIAN, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance weak = put(e, WEAK, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance attacker = put(e, BLUE, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, patrician.uid)));
        PendingDecision.SelectCards s = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(0, s.player());
        assertFalse(e.submit(0, new Action.Select(List.of(attacker.uid))).accepted(), "pas une cible possible");
        ok(e.submit(0, new Action.Select(List.of(weak.uid))));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, weak.zone());
        assertEquals(ZoneType.MONSTER_ZONE, patrician.zone());
        assertEquals(8000 - 2700, lp(e, 0));
    }

    /** CANNOT_ATTACK_MONSTERS + CAN_ATTACK_DIRECTLY ; HALVE_BATTLE_DAMAGE (seulement les dommages infligés à l'adversaire). */
    @Test
    void onlyDirectAttacksAndHalvedDamage() {
        DuelEngine e = engine();
        CardInstance rabbit = put(e, INABA, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance susa = put(e, SUSA, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance weak = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 3);
        assertFalse(e.submit(0, new Action.DeclareAttack(rabbit.uid, weak.uid)).accepted());
        ok(e.submit(0, new Action.DeclareAttack(rabbit.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        assertEquals(8000 - 700, lp(e, 1));
        ok(e.submit(0, new Action.DeclareAttack(susa.uid, weak.uid)));
        drain(e);
        assertEquals(8000 - 700 - 850, lp(e, 1), "(2000 - 300) / 2");
    }

    /** ATTACK_ALL : chaque monstre adverse une fois ; une cible « rejouée » (attaque annulée) redevient possible. */
    @Test
    void attackEachMonsterOnce() {
        DuelEngine e = engine();
        CardInstance asura = put(e, ASURA, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance wall = put(e, WALL, 1, ZoneType.MONSTER_ZONE, 0);
        wall.setPosition(BattlePosition.FACE_UP_DEFENSE);
        CardInstance weak = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 1);
        toBattleStep(e, 3);
        ok(e.submit(0, new Action.DeclareAttack(asura.uid, wall.uid)));
        drain(e);
        assertFalse(e.submit(0, new Action.DeclareAttack(asura.uid, wall.uid)).accepted());
        assertFalse(e.submit(0, new Action.DeclareAttack(asura.uid, Action.DeclareAttack.DIRECT)).accepted());
        ok(e.submit(0, new Action.DeclareAttack(asura.uid, weak.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, weak.zone());
        assertEquals(2, asura.attacksThisTurn(), "deux attaques");
    }

    /** Until.END_OF_DAMAGE_CALCULATION : le bonus compte pour le calcul, puis disparaît. */
    @Test
    void bonusOnlyDuringDamageCalculation() {
        DuelEngine e = engine();
        CardInstance lily = put(e, LILY, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance blue = put(e, BLUE, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(blue.uid, lily.uid)));
        for (int i = 0; i < 10 && e.activatable(0).stream().noneMatch(a -> a.uid() == lily.uid); i++)
            ok(e.submit(e.pendingDecision().player(), new Action.Pass()));
        ok(e.submit(0, new Action.Activate(lily.uid, "injection", List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, blue.zone());
        assertEquals(400, e.effectiveAtk(lily));
        assertEquals(6000, lp(e, 0));
    }

    /** Battle Phase sautée : Main Phase 1 → End Phase ; une seule fois. */
    @Test
    void skippedBattlePhase() {
        DuelEngine e = engine();
        CardInstance nose = put(e, NOSE, 0, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 3);
        ok(e.submit(0, new Action.DeclareAttack(nose.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        advanceTo(e, 4, Phase.MAIN1);
        ok(e.submit(1, new Action.NextPhase()));
        assertEquals(Phase.END, e.state().phase());
        advanceTo(e, 6, Phase.MAIN1);
        ok(e.submit(1, new Action.NextPhase()));
        assertEquals(Phase.BATTLE, e.state().phase(), "seulement la prochaine");
    }

    /** beforeNextDraw : appliqué au début de la prochaine Draw Phase de ce joueur, avant sa pioche. */
    @Test
    void delayedEffectBeforeTheNextDraw() {
        DuelEngine e = engine();
        CardInstance hino = put(e, HINO, 0, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 3);
        ok(e.submit(0, new Action.DeclareAttack(hino.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        int hand = e.state().player(1).hand().size();
        assertTrue(hand > 0);
        advanceTo(e, 4, Phase.MAIN1);
        assertEquals(1, e.state().player(1).hand().size());
        assertEquals(hand, e.state().player(1).graveyard().size());
    }

    /** destroyedOnFieldThisTurn + duelFlag : Twin-Headed Behemoth revient une fois par Duel. */
    @Test
    void destroyedOnFieldThisTurnAndOncePerDuel() {
        DuelEngine e = engine();
        CardInstance behemoth = put(e, BEHEMOTH, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance blue = put(e, BLUE, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(blue.uid, behemoth.uid)));
        drain(e);
        advanceTo(e, 3, Phase.MAIN1);                                    // le déclencheur optionnel est accepté
        assertEquals(ZoneType.MONSTER_ZONE, behemoth.zone());
        assertEquals(1000, e.effectiveAtk(behemoth));
        toBattleStep(e, 4);
        ok(e.submit(1, new Action.DeclareAttack(blue.uid, behemoth.uid)));
        drain(e);
        advanceTo(e, 5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, behemoth.zone(), "une fois par Duel");
    }
}
