package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.MfcBatchETest.placeTrigger;
import static com.ygocraft.core.PgdBatchBTest.until;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/** MFC, lot E' (24f-6-bis) : les monstres qui demandaient une mécanique nouvelle ({@link RealDuel}). */
class MfcBatchEBisTest {

    @Test
    void amazonessFighterTakesNoBattleDamageAndSwordsWomanSendsItBack() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Amazoness Fighter", 0);
        CardInstance woman = d.monster("Amazoness Swords Woman", 0);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, 0, fighter, blue);
        assertEquals(8000, d.lp(0), "Fighter : pas de dommages de combat pour son contrôleur");
        assertEquals(8000, d.lp(1));
        attack(d, 0, woman, blue);
        assertEquals(8000, d.lp(0));
        assertEquals(8000 - 1500, d.lp(1), "Swords Woman : l'adversaire subit les dommages à la place");
    }

    @Test
    void chaosCommandMagicianNegatesAMonsterEffectThatTargetsOnlyIt() {
        RealDuel d = new RealDuel();
        CardInstance ccm = d.monster("Chaos Command Magician", 1);
        CardInstance ovm = d.monster("Old Vindictive Magician", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(ovm.uid));
        placeTrigger(d, ovm, "flip", ccm);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, ccm.zone(), "effet du monstre qui le cible annulé");
    }

    @Test
    void catsEarTribeMakesTheAttackersOriginalAtk200DuringTheDamageStep() {
        RealDuel d = new RealDuel();
        CardInstance cat = d.monster("Cat's Ear Tribe", 1);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 0);
        assertEquals(3000, d.e.effectiveAtk(blue), "hors du Damage Step");
        d.toBattle(3);
        attack(d, 0, blue, cat);
        assertEquals(ZoneType.GRAVEYARD, blue.zone(), "200 contre 200 : les deux sont détruits");
        assertEquals(ZoneType.GRAVEYARD, cat.zone());
        assertEquals(8000, d.lp(1));
    }

    @Test
    void magicalScientistCallsAFusionThatGoesBackAtTheEndOfTurn() {
        RealDuel d = new RealDuel();
        CardInstance sci = d.monster("Magical Scientist", 0);
        CardInstance fusion = d.e.state().createCard(RealDuel.card("Flame Swordsman"), 0, ZoneType.EXTRA_DECK);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, sci, "scientist");
        until(d, "ygocraft.select.special_summon");
        pick(d, fusion);
        d.settle();
        assertEquals(8000 - 1000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, fusion.zone());
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(fusion.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas d'attaque directe");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.EXTRA_DECK, fusion.zone(), "renvoyée dans l'Extra Deck à la fin du tour");
    }

    @Test
    void helpingRoboDrawsThenPutsACardUnderTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance robo = d.monster("Helping Robo for Combat", 0);
        CardInstance foe = d.monster("Kuriboh", 1);
        d.toBattle(3);
        int hand = d.e.state().player(0).hand().size();
        d.ok(0, new Action.DeclareAttack(robo.uid, foe.uid));
        PendingDecision.SelectCards q = until(d, "ygocraft.select.to_deck_bottom");
        assertEquals(hand + 1, q.candidates().size(), "la carte piochée peut être choisie");
        int chosen = q.candidates().getLast();
        long id = d.e.state().card(chosen).data.id();
        d.ok(0, new Action.Select(List.of(chosen)));
        d.settle();
        assertEquals(hand, d.e.state().player(0).hand().size());
        assertEquals(id, d.e.state().player(0).deck().getLast().data.id(), "en dessous du Deck");
    }

    @Test
    void rouletteBarrelRollsTwiceThenDestroysAMonsterOfTheChosenLevel() {
        RealDuel d = new RealDuel();
        CardInstance barrel = d.monster("Roulette Barrel", 0);
        d.advanceTo(3, Phase.MAIN1);
        List<CardInstance> foes = new java.util.ArrayList<>();
        for (String n : List.of("Kuriboh", "Mystical Elf", "Celtic Guardian")) foes.add(d.monster(n, 1));
        d.activate(0, barrel, "roulette");
        for (int i = 0; i < 20; i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
            else if (x instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else break;
        }
        List<Integer> rolls = d.events(DuelEvent.DiceRolled.class).stream().map(DuelEvent.DiceRolled::value).toList();
        assertEquals(2, rolls.size(), "deux lancers");
        foes.add(barrel);
        int chosen = rolls.getFirst();                               // 1re option choisie (premier résultat)
        long gone = foes.stream().filter(f -> f.zone() == ZoneType.GRAVEYARD).count();
        boolean hit = foes.stream().anyMatch(f -> f.data.monster().level() == chosen);
        assertEquals(hit ? 1 : 0, gone, "1 monstre du Niveau choisi détruit (s'il y en a)");
        foes.stream().filter(f -> f.zone() == ZoneType.GRAVEYARD).forEach(f -> assertEquals(chosen, f.data.monster().level()));
        assertTrue(d.offer(0, barrel, "roulette").isEmpty(), "une fois par tour");
    }

    @Test
    void nekoManeKingEndsTheOpponentsTurnWhenTheyDestroyIt() {
        RealDuel d = new RealDuel();
        CardInstance neko = d.monster("Neko Mane King", 1);
        d.advanceTo(3, Phase.MAIN1);
        int before = d.events(DuelEvent.PhaseChanged.class).size();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, neko.zone());
        assertTrue(d.e.state().phase() == Phase.END || d.e.state().turnNumber() == 4, "le tour passe à l'End Phase");
        var after = d.events(DuelEvent.PhaseChanged.class);
        assertTrue(after.subList(before, after.size()).stream().noneMatch(p -> p.phase() == Phase.BATTLE), "pas de Battle Phase");
    }
}
