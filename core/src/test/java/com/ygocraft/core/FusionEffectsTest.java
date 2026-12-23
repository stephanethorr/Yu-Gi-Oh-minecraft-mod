package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.FetBatchATest.windowFor;
import static com.ygocraft.core.MfcBatchATest.pick;
import static org.junit.jupiter.api.Assertions.*;

/** Case 23 : Fusions à effet jamais scriptées (`FusionScripts`). */
class FusionEffectsTest {

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static CardInstance extra(RealDuel d, String name, int p) {
        return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK);
    }

    private static void attack(RealDuel d, CardInstance a, CardInstance target) {
        d.ok(0, new Action.DeclareAttack(a.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
        d.settle();
    }

    // ---------- canons X-Y-Z
    @Test
    void xyzDragonCannonIsSummonedByBanishingItsMaterialsAndNotFromTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0), y = d.monster("Y-Dragon Head", 0), z = d.monster("Z-Metal Tank", 0);
        CardInstance xyz = extra(d, "XYZ-Dragon Cannon", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ProcedureSummon(xyz.uid, List.of(x.uid, y.uid), Action.ANY_ZONE)).accepted(), "il manque Z");
        d.ok(0, new Action.ProcedureSummon(xyz.uid, List.of(x.uid, y.uid, z.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, xyz));
        for (CardInstance m : List.of(x, y, z)) assertEquals(ZoneType.BANISHED, zone(d, m));
    }

    @Test
    void xyzDragonCannonDiscardsToDestroyAnOpponentCard() {
        RealDuel d = new RealDuel();
        CardInstance xyz = d.monster("XYZ-Dragon Cannon", 0);
        CardInstance foe = d.monster("Dark Magician", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, xyz, "fire", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void cannonsCannotBeRevived() {
        RealDuel d = new RealDuel();
        CardInstance xyz = d.grave("XYZ-Dragon Cannon", 0);
        xyz.markProperlySummoned();
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, d.hand("Monster Reborn", 0)));
    }

    // ---------- Dark Paladin, Dark Balter, Ryu Senshi
    @Test
    void darkPaladinNegatesASpellAndGainsPerDragon() {
        RealDuel d = new RealDuel();
        CardInstance paladin = d.monster("Dark Paladin", 0);
        d.hand("Mystical Elf", 0);
        d.grave("Blue-Eyes White Dragon", 1);
        assertEquals(2900 + 500, d.atk(paladin));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Hinotama", 1));
        windowFor(d, 0);
        d.activate(0, paladin, "negate");
        d.settle();
        assertEquals(8000, d.lp(0));
    }

    @Test
    void darkBalterPays1000ToNegateANormalSpellEffect() {
        RealDuel d = new RealDuel();
        CardInstance balter = d.monster("Dark Balter the Terrible", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Hinotama", 1));
        windowFor(d, 0);
        d.activate(0, balter, "balter");
        d.settle();
        assertEquals(7000, d.lp(0), "1000 payés, Hinotama sans effet");
    }

    @Test
    void ryuSenshiPays1000ToNegateANormalTrapEffect() {
        RealDuel d = new RealDuel();
        CardInstance senshi = d.monster("Ryu Senshi", 0);
        CardInstance hole = d.setCard("Trap Hole", 1);
        CardInstance gray = d.hand("Beaver Warrior", 0);              // 1200 ATK : Trap Hole possible
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(gray.uid, List.of()));
        windowFor(d, 1);
        d.activate(1, hole, gray);
        windowFor(d, 0);
        d.activate(0, senshi, "senshi");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gray));
        assertEquals(7000, d.lp(0));
    }

    // ---------- combat
    @Test
    void reaperOnTheNightmareAttacksDirectlyAndMakesTheOpponentDiscard() {
        RealDuel d = new RealDuel();
        CardInstance reaper = d.monster("Reaper on the Nightmare", 0);
        d.monster("Dark Magician", 1);
        d.hand("Mystical Elf", 1);
        d.toBattle(3);
        int hand = d.handSize(1);
        attack(d, reaper, null);
        assertEquals(8000 - 800, d.lp(1));
        assertEquals(hand - 1, d.handSize(1));
    }

    @Test
    void flameWingmanBurnsTheAtkOfWhatItDestroys() {
        RealDuel d = new RealDuel();
        CardInstance wingman = d.monster("Elemental HERO Flame Wingman", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.toBattle(3);
        attack(d, wingman, elf);
        assertEquals(8000 - (2100 - 800) - 800, d.lp(1));
    }

    @Test
    void superRoboyarouGains1000InTheDamageStep() {
        RealDuel d = new RealDuel();
        CardInstance robo = d.monster("Super Roboyarou", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.toBattle(3);
        attack(d, robo, elf);
        assertEquals(8000 - (1200 + 1000 - 800), d.lp(1));
    }

    @Test
    void superRobolandSwapsThroughTheExtraDeck() {
        RealDuel d = new RealDuel();
        CardInstance lady = d.monster("Super Robolady", 0);
        CardInstance yarou = extra(d, "Super Roboyarou", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, lady, "swap");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, yarou));
        assertTrue(d.e.state().player(0).extraDeck().stream().anyMatch(c -> c.data.name().equals("Super Robolady")));
    }

    @Test
    void darkBladeBanishesFromTheOpponentGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance blade = d.monster("Dark Blade the Dragon Knight", 0);
        CardInstance dead = d.grave("Mystical Elf", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(blade.uid, Action.DeclareAttack.DIRECT));
        PgdBatchDTest.fire(d, blade, "banish", dead);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dead));
    }

    @Test
    void mokeyMokeyKingRevivesMokeyMokeys() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Mokey Mokey King", 0);
        CardInstance m1 = d.grave("Mokey Mokey", 0), m2 = d.grave("Mokey Mokey", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        PgdBatchDTest.fire(d, king, "mokeys");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m2));
    }

    // ---------- ignitions
    @Test
    void thunderGiantDestroysAMonsterWithLowerOriginalAtk() {
        RealDuel d = new RealDuel();
        CardInstance giant = d.monster("Elemental HERO Thunder Giant", 0);
        CardInstance elf = d.monster("Mystical Elf", 1), bewd = d.monster("Blue-Eyes White Dragon", 1);
        d.hand("Dark Gray", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertThrows(AssertionError.class, () -> d.activate(0, giant, "vapor_spark", bewd), "ATK d'origine trop haute");
        d.activate(0, giant, "vapor_spark", elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
    }

    @Test
    void kingDragunSummonsADragonFromHand() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("King Dragun", 0);
        CardInstance bewd = d.hand("Blue-Eyes White Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, king, "call");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bewd));
    }

    @Test
    void gatlingDragonDestroysAsManyAsHeads() {
        RealDuel d = new RealDuel();
        CardInstance gatling = d.monster("Gatling Dragon", 0);
        d.monster("Mystical Elf", 1); d.monster("Dark Gray", 1); d.monster("Dark Magician", 1);
        d.advanceTo(1, Phase.MAIN1);
        int before = d.e.state().player(0).monsters().size() + d.e.state().player(1).monsters().size();
        d.activate(0, gatling, "gatling");
        d.settle();
        long heads = d.log.stream().filter(e -> e instanceof DuelEvent.CoinTossed c && c.heads()).count();
        int after = d.e.state().player(0).monsters().size() + d.e.state().player(1).monsters().size();
        assertEquals(heads, before - after);
    }

    @Test
    void thousandEyesRestrictStopsOtherAttacksAndAbsorbs() {
        RealDuel d = new RealDuel();
        CardInstance ter = d.monster("Thousand-Eyes Restrict", 0);
        CardInstance dm = d.monster("Dark Magician", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, ter, "absorb", dm);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, dm));
        assertEquals(2500, d.atk(ter));
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        assertFalse(d.submit(1, new Action.DeclareAttack(elf.uid, ter.uid)).accepted());
    }

    @Test
    void fiendSkullDragonNegatesFlipEffects() {
        RealDuel d = new RealDuel();
        d.monster("Fiend Skull Dragon", 0);
        CardInstance ninja = d.monster("White Ninja", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance wall = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.FlipSummon(ninja.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
    }
}
