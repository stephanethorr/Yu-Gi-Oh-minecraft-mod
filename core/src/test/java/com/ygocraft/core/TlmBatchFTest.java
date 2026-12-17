package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** TLM, lot F : Hero Signal, Mispolymerization, Token Feastevil, Kozaky's Self-Destruct Button, Nitro Unit. */
class TlmBatchFTest {

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    @Test
    void heroSignalSummonsAHeroWhenYourMonsterDiesInBattle() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance signal = d.setCard("Hero Signal", 0);
        CardInstance avian = d.deck("Elemental HERO Avian", 0);
        d.toBattle(2);
        assertFalse(d.canUse(0, signal));
        d.ok(1, new Action.DeclareAttack(skull.uid, elf.uid));
        d.untilOffered(0, signal);
        d.activate(0, signal);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, elf).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, avian).zone());
    }

    @Test
    void mispolymerizationReturnsEveryFaceUpFusion() {
        RealDuel d = new RealDuel();
        CardInstance other = d.monster("Flame Swordsman", 1);
        CardInstance dead = d.grave("Flame Swordsman", 0);
        dead.markProperlySummoned();
        CardInstance mis = d.setCard("Mispolymerization", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(1, mis));
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.untilOffered(1, mis);
        d.activate(1, mis);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, now(d, dead).zone());
        assertEquals(ZoneType.EXTRA_DECK, now(d, other).zone(), "les Fusions des deux joueurs");
    }

    @Test
    void tokenFeastevilDestroysTokensFor300Each() {
        RealDuel d = new RealDuel();
        CardInstance feast = d.setCard("Token Feastevil", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Stray Lambs", 0));
        d.untilOffered(1, feast);
        d.activate(1, feast);
        d.settle();
        assertTrue(d.e.state().monstersOnField().stream().noneMatch(CardInstance::isToken));
        assertEquals(8000 - 600, d.lp(0));
    }

    @Test
    void kozakysButtonHurtsWhoeverDestroyedIt() {
        RealDuel d = new RealDuel();
        CardInstance button = d.setCard("Kozaky's Self-Destruct Button", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(1, button), "ne s'active pas");
        d.activate(0, d.hand("Mystical Space Typhoon", 0), button);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, button).zone());
        assertEquals(8000 - 1000, d.lp(0));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void nitroUnitBurnsTheOpponentWhenTheEquippedMonsterDiesInBattle() {
        RealDuel d = new RealDuel();
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);              // 800
        CardInstance mine = d.monster("Beaver Warrior", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance nitro = d.hand("Nitro Unit", 0);
        var offer = d.offer(0, nitro).orElseThrow();
        assertFalse(offer.targetCandidates().contains(mine.uid), "seulement un monstre adverse");
        d.activate(0, nitro, elf);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(skull.uid, elf.uid));
        d.settle();
        assertEquals(8000 - 1700 - 800, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, now(d, nitro).zone());
    }

    @Test
    void nitroUnitDoesNothingWhenTheMonsterLeavesOtherwise() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_ATTACK);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance nitro = d.hand("Nitro Unit", 0);
        d.activate(0, nitro, elf);
        d.settle();
        d.activate(0, d.hand("Fissure", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, elf).zone());
        assertEquals(8000, d.lp(1));
        assertEquals(List.of(), d.e.state().player(0).spellTraps());
    }
}
