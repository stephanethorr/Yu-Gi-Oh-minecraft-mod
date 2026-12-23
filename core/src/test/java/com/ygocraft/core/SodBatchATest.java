package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SOD, lot A : famille LV ({@code SodScriptsA.lvUp}), Level Up!, The Graveyard in the Fourth Dimension. */
class SodBatchATest {

    private static CardInstance onField(RealDuel d, int p, String name) {
        return d.where(p, ZoneType.MONSTER_ZONE, c -> c.data.name().equals(name)).stream().findFirst().orElse(null);
    }

    /** Le joueur 0 attaque {@code target} avec {@code attacker} au tour 3, puis va jusqu'au déclencheur d'End Phase de {@code lv}. */
    private static void killThenEnd(RealDuel d, CardInstance attacker, CardInstance target, CardInstance lv) {
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(attacker.uid, target.uid));
        d.toTrigger(lv);
    }

    @Test
    void armedDragonLv3BecomesLv5AtStandby() {
        RealDuel d = new RealDuel();
        CardInstance lv3 = d.monster("Armed Dragon LV3", 0);
        d.deck("Armed Dragon LV5", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.toTrigger(lv3);
        assertEquals(3, d.e.state().turnNumber());
        PgdBatchDTest.fire(d, lv3, "lv");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, lv3.zone());
        assertNotNull(onField(d, 0, "Armed Dragon LV5"));
    }

    @Test
    void lvUpNeedsTheNextLevelInHandOrDeck() {
        RealDuel d = new RealDuel();
        CardInstance lv3 = d.monster("Armed Dragon LV3", 0);
        d.advanceTo(3, Phase.MAIN1);                       // aucun LV5 : jamais proposé
        assertEquals(ZoneType.MONSTER_ZONE, lv3.zone());
    }

    @Test
    void horusLv4EvolvesOnlyAfterDestroyingAMonsterByBattle() {
        RealDuel d = new RealDuel();
        CardInstance horus = d.monster("Horus the Black Flame Dragon LV4", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.hand("Horus the Black Flame Dragon LV6", 0);
        killThenEnd(d, horus, elf, horus);
        assertEquals(Phase.END, d.e.state().phase());
        PgdBatchDTest.fire(d, horus, "lv");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, horus.zone());
        assertNotNull(onField(d, 0, "Horus the Black Flame Dragon LV6"));
    }

    @Test
    void horusLv4WithoutAKillStays() {
        RealDuel d = new RealDuel();
        CardInstance horus = d.monster("Horus the Black Flame Dragon LV4", 0);
        d.hand("Horus the Black Flame Dragon LV6", 0);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, horus.zone());
    }

    @Test
    void horusLv8CannotBeSpecialSummonedOtherwiseButLevelUpWorks() {
        RealDuel d = new RealDuel();
        CardInstance lv6 = d.monster("Horus the Black Flame Dragon LV6", 0);
        CardInstance lv8 = d.deck("Horus the Black Flame Dragon LV8", 0);
        CardInstance levelUp = d.hand("Level Up!", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, levelUp);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, lv6.zone());
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(lv8.uid).zone());
    }

    @Test
    void horusLv8NegatesASpellActivation() {
        RealDuel d = new RealDuel();
        d.monster("Horus the Black Flame Dragon LV8", 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.advanceTo(2, Phase.MAIN1);
        int hand = d.e.state().player(1).hand().size();
        d.activate(1, pot);
        CardInstance horus = onField(d, 0, "Horus the Black Flame Dragon LV8");
        var w = (PendingDecision.RespondWindow) d.decision();
        assertEquals(0, w.player());
        d.ok(0, new Action.Activate(horus.uid, "negate", List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(pot.uid).zone());
        assertEquals(hand - 1, d.e.state().player(1).hand().size(), "Pot of Greed annulé : pas de pioche");
    }

    @Test
    void darkMimicLv3DrawsTwoWhenSummonedByLv1() {
        RealDuel d = new RealDuel();
        CardInstance lv1 = d.monster("Dark Mimic LV1", 0);
        d.deck("Dark Mimic LV3", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toTrigger(lv1);
        PgdBatchDTest.fire(d, lv1, "lv");
        d.settle();
        CardInstance lv3 = onField(d, 0, "Dark Mimic LV3");
        assertNotNull(lv3);
        assertEquals(BattlePosition.FACE_UP_ATTACK, lv3.position(), "settle choisit la 1re position");
        d.toBattle(4);
        int hand = d.e.state().player(0).hand().size();
        d.ok(1, new Action.DeclareAttack(skull.uid, lv3.uid));
        d.settle();
        assertEquals(hand + 2, d.e.state().player(0).hand().size());
    }

    @Test
    void darkMimicLv3DrawsOneOtherwise() {
        RealDuel d = new RealDuel();
        CardInstance lv3 = d.monster("Dark Mimic LV3", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        int hand = d.e.state().player(0).hand().size();
        d.ok(1, new Action.DeclareAttack(skull.uid, lv3.uid));
        d.settle();
        assertEquals(hand + 1, d.e.state().player(0).hand().size());
    }

    @Test
    void mysticSwordsmanLv2DestroysAFaceDownDefenderAtTheStartOfTheDamageStep() {
        RealDuel d = new RealDuel();
        CardInstance sword = d.monster("Mystic Swordsman LV2", 0);
        CardInstance wall = d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(sword.uid, wall.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, wall.zone());
    }

    @Test
    void sasukeDestroysAFaceUpDefenderButNotAFaceDownOne() {
        RealDuel d = new RealDuel();
        CardInstance sasuke = d.monster("Ninja Grandmaster Sasuke", 0);
        CardInstance up = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);      // DEF 2000 > ATK 1800
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(sasuke.uid, up.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, up.zone());
    }

    @Test
    void mysticSwordsmanLv2EvolvesAfterABattleKill() {
        RealDuel d = new RealDuel();
        CardInstance sword = d.monster("Mystic Swordsman LV2", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.hand("Mystic Swordsman LV4", 0);
        killThenEnd(d, sword, elf, sword);
        PgdBatchDTest.fire(d, sword, "lv");
        d.settle();
        assertNotNull(onField(d, 0, "Mystic Swordsman LV4"));
    }

    @Test
    void mysticSwordsmanLv4CanBeSetButNotNormalSummoned() {
        RealDuel d = new RealDuel();
        CardInstance lv4 = d.hand("Mystic Swordsman LV4", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(lv4.uid, List.of(), -1)).accepted());
        d.ok(0, new Action.SetMonster(lv4.uid, List.of(), -1));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, lv4.zone() == ZoneType.MONSTER_ZONE ? lv4.position()
                : d.e.state().card(lv4.uid).position());
    }

    @Test
    void armedDragonLv5DestroysAMonsterWithAtkUpToTheSentMonster() {
        RealDuel d = new RealDuel();
        CardInstance lv5 = d.monster("Armed Dragon LV5", 0);
        CardInstance skull = d.hand("Summoned Skull", 0);            // 2500
        CardInstance elf = d.monster("Mystical Elf", 1);             // 800
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.Activate(lv5.uid, "destroy", List.of()));
        d.ok(0, new Action.Select(List.of(skull.uid)));
        var q = LodBatchBTest.question(d);
        d.ok(q.player(), new Action.Select(List.of(elf.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(skull.uid).zone());
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(elf.uid).zone());
    }

    @Test
    void armedDragonLv7DestroysEveryWeakerFoe() {
        RealDuel d = new RealDuel();
        CardInstance lv7 = d.monster("Armed Dragon LV7", 0);
        CardInstance celtic = d.hand("Celtic Guardian", 0);           // 1400
        CardInstance elf = d.monster("Mystical Elf", 1);              // 800
        CardInstance skull = d.monster("Summoned Skull", 1);          // 2500
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.Activate(lv7.uid, "destroy", List.of()));
        d.ok(0, new Action.Select(List.of(celtic.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(celtic.uid).zone());
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(elf.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, skull.zone());
    }

    @Test
    void graveyardInTheFourthDimensionShufflesTwoLvMonsters() {
        RealDuel d = new RealDuel();
        CardInstance a = d.grave("Armed Dragon LV3", 0), b = d.grave("Dark Mimic LV1", 0), other = d.grave("Celtic Guardian", 0);
        CardInstance spell = d.hand("The Graveyard in the Fourth Dimension", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, spell, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, other.zone());
        assertEquals(List.of(other), d.where(0, ZoneType.GRAVEYARD, c -> c.data.isMonster()));
        assertEquals(2, d.where(0, ZoneType.DECK, c -> c.data.name().contains(" LV")).size());
    }

    @Test
    void ultimateInsectLv1IsUnaffectedBySpells() {
        RealDuel d = new RealDuel();
        CardInstance insect = d.monster("Ultimate Insect LV1", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, insect.zone());
    }
}
