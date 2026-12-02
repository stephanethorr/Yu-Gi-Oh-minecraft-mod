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

import static com.ygocraft.core.PgdBatchATest.hand;
import static com.ygocraft.core.PgdBatchBTest.until;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static com.ygocraft.core.PgdBatchCTest.flipSummon;
import static com.ygocraft.core.PgdBatchDTest.fire;
import static org.junit.jupiter.api.Assertions.*;

/**
 * PGD, lot D' (24e-5-bis) — Gravekeeper's Vassal, Gravekeeper's Watcher, Gravekeeper's Chief, A Man with Wdjat, Cobraman
 * Sakuzy, Spirit Reaper et Lava Golem, avec les vraies données ({@link RealDuel}).
 */
class PgdBatchDBisTest {

    // ================================================================== Gravekeeper's Vassal

    @Test
    void gravekeepersVassalDealsEffectDamageInsteadOfBattleDamage() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Dark Room of Nightmare", 0));
        d.settle();
        CardInstance vassal = d.monster("Gravekeeper's Vassal", 0);
        d.toBattle(3);
        int battle = d.events(DuelEvent.BattleDamage.class).size();
        attack(d, 0, vassal, null);
        assertEquals(battle, d.events(DuelEvent.BattleDamage.class).size(), "pas de dommages de combat");
        assertTrue(d.events(DuelEvent.EffectDamage.class).stream().anyMatch(e -> e.sourceUid() == vassal.uid && e.amount() == 700));
        assertEquals(8000 - 700 - 300, d.lp(1), "des dommages d'effet : Dark Room of Nightmare ajoute 300");
    }

    // ================================================================== Gravekeeper's Watcher

    @Test
    void gravekeepersWatcherNegatesAnOpponentsDiscardEffect() {
        RealDuel d = new RealDuel();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance watcher = d.hand("Gravekeeper's Watcher", 0);
        CardInstance conf = d.hand("Confiscation", 1);
        d.activate(1, conf);
        assertTrue(d.canUse(0, watcher), "Confiscation fait défausser : Watcher est proposé");
        int before = hand(d, 0);
        d.activate(0, watcher);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, watcher.zone(), "envoyé de la main au Cimetière");
        assertEquals(ZoneType.GRAVEYARD, conf.zone(), "Confiscation annulée et détruite");
        assertEquals(before - 1, hand(d, 0), "seul Watcher a quitté la main");
        assertTrue(d.events(DuelEvent.ActivationNegated.class).stream().anyMatch(e -> e.uid() == conf.uid));
    }

    @Test
    void gravekeepersWatcherIgnoresOtherEffectsAndYourOwn() {
        RealDuel d = new RealDuel();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance watcher = d.hand("Gravekeeper's Watcher", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        assertFalse(d.canUse(0, watcher), "Pot of Greed ne fait pas défausser");
        d.settle();
        RealDuel own = new RealDuel();
        own.advanceTo(3, Phase.MAIN1);
        CardInstance w2 = own.hand("Gravekeeper's Watcher", 0);
        own.activate(0, own.hand("Confiscation", 0));
        assertFalse(own.canUse(0, w2), "seulement contre l'adversaire");
    }

    // ================================================================== Gravekeeper's Chief

    @Test
    void gravekeepersChiefRevivesAGravekeeperDespiteNecrovalley() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Necrovalley", 0));
        d.settle();
        CardInstance spy = d.grave("Gravekeeper's Spy", 0);
        CardInstance tribute = d.monster("Celtic Guardian", 0);
        CardInstance chief = d.hand("Gravekeeper's Chief", 0);
        d.ok(0, new Action.NormalSummon(chief.uid, List.of(tribute.uid)));
        fire(d, chief, "chief", spy);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, spy.zone(), "votre Cimetière n'est pas affecté par Necrovalley");
    }

    @Test
    void gravekeepersChiefProtectsOnlyItsControllersGraveyard() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Necrovalley", 0));
        d.settle();
        d.monster("Gravekeeper's Chief", 0);
        CardInstance mine = d.grave("Celtic Guardian", 0);
        CardInstance theirs = d.grave("Gemini Elf", 1);
        var reborn = d.offer(0, d.hand("Monster Reborn", 0)).orElseThrow();
        assertTrue(reborn.targetCandidates().contains(mine.uid), "votre Cimetière : ciblable");
        assertFalse(reborn.targetCandidates().contains(theirs.uid), "le Cimetière adverse reste sous Necrovalley");
    }

    @Test
    void onlyOneFaceUpGravekeepersChief() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        d.monster("Gravekeeper's Chief", 0);
        CardInstance fodder = d.monster("Celtic Guardian", 0);
        CardInstance second = d.hand("Gravekeeper's Chief", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(second.uid, List.of(fodder.uid))).accepted(), "pas un 2e face recto");
        d.ok(0, new Action.SetMonster(second.uid, List.of(fodder.uid)));   // Poser reste permis
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, second.position());
    }

    @Test
    void aSecondChiefFlippedFaceUpIsDestroyed() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance first = d.monster("Gravekeeper's Chief", 1);
        CardInstance second = d.monster("Gravekeeper's Chief", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance attacker = d.monster("Mystical Elf", 0);              // 800 : ne le détruit pas au combat
        d.toBattle(3);
        attack(d, 0, attacker, second);
        assertEquals(ZoneType.MONSTER_ZONE, first.zone());
        assertEquals(ZoneType.GRAVEYARD, second.zone(), "retourné face recto par l'attaque : un seul Chief face recto");
    }

    // ================================================================== A Man with Wdjat, Cobraman Sakuzy

    @Test
    void aManWithWdjatLooksAtASetCardWhenNormalSummonedAndEachStandby() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance trap = d.setCard("Mirror Force", 1);
        CardInstance wdjat = d.hand("A Man with Wdjat", 0);
        d.ok(0, new Action.NormalSummon(wdjat.uid, List.of()));
        fire(d, wdjat, "wdjat", trap);
        PendingDecision.SelectCards look = until(d, "ygocraft.select.look_at");
        assertEquals(0, look.player());
        assertEquals(List.of(trap.data.id()), look.shownIds(), "la carte est montrée à son joueur");
        d.settle();
        assertFalse(trap.isFaceUp(), "puis remise face verso");
        d.advanceTo(5, Phase.STANDBY);                                   // déclencheur obligatoire placé tout seul
        assertEquals(5, d.e.state().turnNumber());
        assertEquals(Phase.STANDBY, d.e.state().phase());
        assertEquals(List.of(trap.data.id()), until(d, "ygocraft.select.look_at").shownIds(), "à chacune de vos Standby Phases");
    }

    @Test
    void cobramanSakuzyLooksAtEverySetSpellTrapWhenFlipped() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance a = d.setCard("Mirror Force", 1);
        CardInstance b = d.setCard("Dark Hole", 1);
        flipSummon(d, 0, "Cobraman Sakuzy");
        PendingDecision.SelectCards look = until(d, "ygocraft.select.look_at");
        assertEquals(0, look.player());
        assertTrue(look.shownIds().containsAll(List.of(a.data.id(), b.data.id())));
        d.settle();
        assertFalse(a.isFaceUp() || b.isFaceUp());
    }

    // ================================================================== Spirit Reaper

    @Test
    void spiritReaperSurvivesBattleButNotATargetingEffect() {
        RealDuel d = new RealDuel();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance reaper = d.monster("Spirit Reaper", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        attack(d, 1, dragon, reaper);
        assertEquals(ZoneType.MONSTER_ZONE, reaper.zone(), "indestructible au combat");
        assertEquals(8000 - 2700, d.lp(0), "les dommages restent");

        RealDuel t = new RealDuel();
        t.advanceTo(3, Phase.MAIN1);
        CardInstance r2 = t.monster("Spirit Reaper", 0);
        t.activate(0, t.hand("Rush Recklessly", 0), r2);
        t.settle();
        assertEquals(ZoneType.GRAVEYARD, r2.zone(), "détruit après un effet qui le cible");
    }

    @Test
    void spiritReaperDiscardsOnADirectAttack() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance reaper = d.monster("Spirit Reaper", 0);
        d.toBattle(3);
        int before = hand(d, 1);
        attack(d, 0, reaper, null);
        assertEquals(before - 1, hand(d, 1), "1 carte au hasard défaussée");
    }

    // ================================================================== Lava Golem

    @Test
    void lavaGolemGoesToTheOpponentsFieldAndBurnsItsController() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance a = d.monster("Celtic Guardian", 1), b = d.monster("Gemini Elf", 1);
        CardInstance golem = d.hand("Lava Golem", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(golem.uid, List.of())).accepted(), "pas d'Invocation Normale");
        d.ok(0, new Action.ProcedureSummon(golem.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, golem.zone());
        assertEquals(1, golem.controller(), "sur le Terrain adverse");
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        assertEquals(ZoneType.GRAVEYARD, b.zone());
        CardInstance late = d.hand("Celtic Guardian", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(late.uid, List.of())).accepted(), "plus d'Invocation Normale ce tour-ci");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(8000 - 1000, d.lp(1), "1000 dommages à son contrôleur, pendant SA Standby Phase");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(8000, d.lp(0));
    }

    @Test
    void lavaGolemNeedsTwoOpposingMonstersAndNoNormalSummonFirst() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance mine1 = d.monster("Celtic Guardian", 0), mine2 = d.monster("Gemini Elf", 0);
        CardInstance golem = d.hand("Lava Golem", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(golem.uid, List.of(mine1.uid, mine2.uid), Action.ANY_ZONE)).accepted(),
                "vos propres monstres ne conviennent pas");
        CardInstance a = d.monster("Mystical Elf", 1), b = d.monster("Beaver Warrior", 1);
        d.ok(0, new Action.NormalSummon(d.hand("Celtic Guardian", 0).uid, List.of()));
        d.settle();
        assertFalse(d.submit(0, new Action.ProcedureSummon(golem.uid, List.of(a.uid, b.uid), Action.ANY_ZONE)).accepted(),
                "déjà une Invocation Normale ce tour-ci");
    }
}
