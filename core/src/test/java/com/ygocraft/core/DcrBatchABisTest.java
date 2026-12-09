package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.MfcSpellCounterTest.castHinotama;
import static com.ygocraft.core.MfcSpellCounterTest.counters;
import static com.ygocraft.core.PgdBatchATest.faceUpSpell;
import static com.ygocraft.core.PgdBatchATest.option;
import static com.ygocraft.core.PgdBatchBTest.emptyHand;
import static com.ygocraft.core.PgdBatchBTest.until;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/** DCR, lot A' (24g-2-bis) — Magies Rituelles et leurs monstres, Mustering of the Dark Scorpions, Archfiend's Oath ({@link RealDuel}). */
class DcrBatchABisTest {

    /** Active la Magie Rituelle {@code spell} de la main de P0 : Monstre Rituel, Sacrifices, puis position Attaque. */
    static void ritual(RealDuel d, String spell, CardInstance monster, CardInstance... tributes) {
        d.activate(0, d.hand(spell, 0));
        d.passAll();
        pick(d, monster);
        pick(d, tributes);
        option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, monster.zone(), monster.data.name() + " Invoqué");
        assertEquals(SummonType.RITUAL, d.events(DuelEvent.Summoned.class).getLast().type());
        for (CardInstance t : tributes) assertEquals(ZoneType.GRAVEYARD, t.zone());
    }

    // ================================================================== Magies Rituelles

    @Test
    void shinatosArkIncandescentOrdealAndContractWithTheDarkMasterRitualSummonTheirMonster() {
        RealDuel d = new RealDuel();
        CardInstance angel = d.monster("Petit Angel", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance shinato = d.hand("Shinato, King of a Higher Plane", 0);
        ritual(d, "Shinato's Ark", shinato, d.hand("Summoned Skull", 0), angel);     // 6 + 3 ≥ 8

        RealDuel d2 = new RealDuel();
        d2.advanceTo(1, Phase.MAIN1);
        ritual(d2, "Incandescent Ordeal", d2.hand("Legendary Flame Lord", 0),
                d2.hand("Celtic Guardian", 0), d2.hand("Petit Angel", 0));          // 4 + 3 ≥ 7

        RealDuel d3 = new RealDuel();
        d3.advanceTo(1, Phase.MAIN1);
        ritual(d3, "Contract with the Dark Master", d3.hand("Dark Master - Zorc", 0),
                d3.hand("Celtic Guardian", 0), d3.hand("Ryu-Kishin Powered", 0));   // 4 + 4 ≥ 8
    }

    @Test
    void contractWithTheAbyssNeedsADarkRitualMonsterAndExactLevels() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance abyss = d.hand("Contract with the Abyss", 0);
        d.hand("Shinato, King of a Higher Plane", 0);
        d.hand("Celtic Guardian", 0);
        d.hand("Ryu-Kishin Powered", 0);
        assertFalse(d.canUse(0, abyss), "Shinato est LUMIÈRE");

        RealDuel d2 = new RealDuel();
        d2.advanceTo(1, Phase.MAIN1);
        emptyHand(d2, 0);                                                             // pas de Beaver Warrior (Niveau 4)
        CardInstance abyss2 = d2.hand("Contract with the Abyss", 0);
        d2.hand("Dark Master - Zorc", 0);
        d2.hand("Summoned Skull", 0);
        d2.hand("Petit Angel", 0);
        assertFalse(d2.canUse(0, abyss2), "6 + 3 : aucun total exactement égal à 8");

        RealDuel d3 = new RealDuel();
        CardInstance celtic = d3.monster("Celtic Guardian", 0);
        d3.advanceTo(1, Phase.MAIN1);
        CardInstance zorc = d3.hand("Dark Master - Zorc", 0);
        CardInstance ryu = d3.hand("Ryu-Kishin Powered", 0);
        CardInstance angel = d3.hand("Petit Angel", 0);
        d3.activate(0, d3.hand("Contract with the Abyss", 0));
        d3.passAll();
        pick(d3, zorc);
        pick(d3, celtic, ryu, angel);                                                 // 11 : refusé, redemandé
        until(d3, "ygocraft.select.ritual_tributes");
        pick(d3, celtic, ryu);                                                        // 4 + 4 = 8
        option(d3, "ygocraft.option.attack");
        d3.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zorc.zone());
        assertEquals(ZoneType.HAND, angel.zone(), "pas Sacrifié");
    }

    // ================================================================== Monstres Rituels

    @Test
    void shinatoBurnsTheOriginalAtkOfADefensePositionMonsterItDestroys() {
        RealDuel d = new RealDuel();
        CardInstance shinato = d.monster("Shinato, King of a Higher Plane", 0);
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        attack(d, 0, shinato, elf);
        assertEquals(ZoneType.GRAVEYARD, elf.zone());
        assertEquals(8000 - 800, d.lp(1), "ATK d'origine de Mystical Elf");

        RealDuel d2 = new RealDuel();
        CardInstance shinato2 = d2.monster("Shinato, King of a Higher Plane", 0);
        CardInstance hidden = d2.monster("Giant Soldier of Stone", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d2.toBattle(3);
        attack(d2, 0, shinato2, hidden);
        assertEquals(8000 - 1300, d2.lp(1), "monstre face verso en Défense");

        RealDuel d3 = new RealDuel();
        CardInstance shinato3 = d3.monster("Shinato, King of a Higher Plane", 0);
        CardInstance celtic = d3.monster("Celtic Guardian", 1);
        d3.toBattle(3);
        attack(d3, 0, shinato3, celtic);
        assertEquals(8000 - (3300 - 1400), d3.lp(1), "en Attaque : seulement les dommages de combat");
    }

    @Test
    void legendaryFlameLordCountsEverySpellThenWipesTheOtherMonsters() {
        RealDuel d = new RealDuel();
        CardInstance lord = d.monster("Legendary Flame Lord", 0);
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance theirs = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, lord), "sans 3 compteurs");
        castHinotama(d, 0);
        castHinotama(d, 0);
        assertEquals(2, counters(d, 1, lord), "visible par l'adversaire");
        d.advanceTo(2, Phase.MAIN1);
        castHinotama(d, 1);
        assertEquals(3, counters(d, 0, lord), "la Magie de l'adversaire compte aussi");
        castHinotama(d, 1);
        assertEquals(4, counters(d, 0, lord), "pas de maximum");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, lord, "flame");
        d.settle();
        assertEquals(1, counters(d, 0, lord), "3 compteurs retirés");
        assertEquals(ZoneType.GRAVEYARD, mine.zone());
        assertEquals(ZoneType.GRAVEYARD, theirs.zone());
        assertEquals(ZoneType.MONSTER_ZONE, lord.zone(), "sauf elle-même");
    }

    @Test
    void darkMasterZorcRollsOncePerTurnAndDestroysByTheResult() {
        Set<String> seen = new HashSet<>();
        for (long seed = 1; seed <= 40 && seen.size() < 3; seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance zorc = d.monster("Dark Master - Zorc", 0);
            CardInstance mine = d.monster("Celtic Guardian", 0);
            CardInstance a = d.monster("Mystical Elf", 1);
            CardInstance b = d.monster("Petit Angel", 1);
            d.advanceTo(1, Phase.MAIN1);
            d.activate(0, zorc, "zorc");
            d.passAll();
            int die = d.events(DuelEvent.DiceRolled.class).getLast().value();
            if (die >= 3 && die <= 5) pick(d, b);
            d.settle();
            if (die <= 2) {
                seen.add("tous adverses");
                assertEquals(List.of(ZoneType.GRAVEYARD, ZoneType.GRAVEYARD, ZoneType.MONSTER_ZONE), List.of(a.zone(), b.zone(), mine.zone()));
            } else if (die <= 5) {
                seen.add("un adverse");
                assertEquals(List.of(ZoneType.MONSTER_ZONE, ZoneType.GRAVEYARD, ZoneType.MONSTER_ZONE), List.of(a.zone(), b.zone(), mine.zone()));
            } else {
                seen.add("les siens");
                assertEquals(List.of(ZoneType.MONSTER_ZONE, ZoneType.MONSTER_ZONE, ZoneType.GRAVEYARD, ZoneType.GRAVEYARD),
                        List.of(a.zone(), b.zone(), mine.zone(), zorc.zone()));
            }
            if (zorc.zone() == ZoneType.MONSTER_ZONE) assertFalse(d.canUse(0, zorc), "1 fois par tour");
        }
        assertEquals(3, seen.size(), "les trois résultats : " + seen);
    }

    // ================================================================== Magie Normale

    @Test
    void musteringSummonsOneCopyOfEachDarkScorpionWithAFaceUpDonZaloog() {
        RealDuel d = new RealDuel();
        d.monster("Don Zaloog", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance mustering = d.hand("Mustering of the Dark Scorpions", 0);
        d.hand("Dark Scorpion Burglars", 0);
        assertFalse(d.canUse(0, mustering), "Don Zaloog face verso");

        RealDuel d2 = new RealDuel();
        d2.monster("Don Zaloog", 0);
        d2.advanceTo(1, Phase.MAIN1);
        CardInstance burglars = d2.hand("Dark Scorpion Burglars", 0);
        CardInstance burglars2 = d2.hand("Dark Scorpion Burglars", 0);
        CardInstance cliff = d2.hand("Dark Scorpion - Cliff the Trap Remover", 0);
        CardInstance zaloog = d2.hand("Don Zaloog", 0);
        CardInstance celtic = d2.hand("Celtic Guardian", 0);
        d2.activate(0, d2.hand("Mustering of the Dark Scorpions", 0));
        d2.passAll();
        PendingDecision.SelectCards first = until(d2, "ygocraft.select.special_summon");
        assertFalse(first.candidates().contains(celtic.uid), "pas un « Dark Scorpion »");
        assertTrue(first.candidates().contains(zaloog.uid), "Don Zaloog compte (référence EDOPro)");
        pick(d2, burglars);
        PendingDecision.SelectCards second = until(d2, "ygocraft.select.special_summon");
        assertFalse(second.candidates().contains(burglars2.uid), "1 seul exemplaire de chaque");
        assertEquals(0, second.min(), "autant qu'on veut");
        pick(d2, cliff);
        d2.ok(0, new Action.Select(List.of()));                                     // on s'arrête là
        option(d2, "ygocraft.option.attack");
        option(d2, "ygocraft.option.defense");
        d2.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, burglars.position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, cliff.position());
        assertEquals(ZoneType.HAND, burglars2.zone());
        assertEquals(ZoneType.HAND, zaloog.zone());
    }

    // ================================================================== Magie Continue

    @Test
    void archfiendsOathPaysAndAddsTheTopCardOnlyIfItsNameWasDeclared() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance oath = faceUpSpell(d, "Archfiend's Oath", 0);
        List<CardInstance> deck = d.e.state().player(0).deck();
        CardInstance top = deck.getFirst();
        d.activate(0, oath, "oath");
        d.passAll();
        PgdBatchATest.card(d, top.data.name());
        d.settle();
        assertEquals(8000 - 500, d.lp(0));
        assertEquals(ZoneType.HAND, top.zone(), "nom déclaré : en main");
        assertFalse(d.canUse(0, oath), "1 fois par tour");

        d.advanceTo(3, Phase.MAIN1);
        CardInstance next = d.e.state().player(0).deck().getFirst();
        d.activate(0, oath, "oath");
        d.passAll();
        PgdBatchATest.card(d, "Dark Magician");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, next.zone(), "autre nom : au Cimetière");
        assertTrue(d.events(DuelEvent.CardRevealed.class).stream().anyMatch(r -> r.uid() == next.uid), "carte montrée");
    }
}
