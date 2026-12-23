package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** FET, lot E : Sacrifices et Invocations. */
class FetBatchETest {

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    @Test
    void whirlwindProdigyCountsAsTwoTributesForWind() {
        RealDuel d = new RealDuel();
        CardInstance kaze = d.hand("Kazejin", 0), prodigy = d.monster("Whirlwind Prodigy", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(kaze.uid, List.of(prodigy.uid)));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kaze));
    }

    @Test
    void flameRulerCountsAsTwoTributesForFire() {
        RealDuel d = new RealDuel();
        CardInstance phoenix = d.hand("Sacred Phoenix of Nephthys", 0), ruler = d.monster("Flame Ruler", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(phoenix.uid, List.of(ruler.uid)));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, phoenix));
    }

    @Test
    void behemothWithOneTributeHas2000AtkAndReturnsOneBeast() {
        RealDuel d = new RealDuel();
        CardInstance behemoth = d.hand("Behemoth the King of All Animals", 0), t = d.monster("Dark Gray", 0);
        CardInstance fang = d.grave("Silver Fang", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(behemoth.uid, List.of(t.uid)));
        PgdBatchDTest.fire(d, behemoth, "return", fang);
        d.settle();
        assertEquals(2000, d.atk(behemoth));
        assertEquals(ZoneType.HAND, zone(d, fang), "1 Sacrifié : 1 Bête");
    }

    @Test
    void behemothWithTwoTributesKeepsItsAtk() {
        RealDuel d = new RealDuel();
        CardInstance behemoth = d.hand("Behemoth the King of All Animals", 0), t1 = d.monster("Dark Gray", 0), t2 = d.monster("Mystical Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(behemoth.uid, List.of(t1.uid, t2.uid)));
        d.settle();
        assertEquals(2700, d.atk(behemoth));
    }

    @Test
    void handOfNephthysCallsTheSacredPhoenix() {
        RealDuel d = new RealDuel();
        CardInstance hand = d.monster("Hand of Nephthys", 0);
        d.monster("Dark Gray", 0);
        CardInstance phoenix = d.deck("Sacred Phoenix of Nephthys", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, hand);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hand));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, phoenix));
    }

    @Test
    void sacredPhoenixRisesAtYourNextStandbyAndClearsSpellsAndTraps() {
        RealDuel d = new RealDuel();
        CardInstance phoenix = d.monster("Sacred Phoenix of Nephthys", 0);
        CardInstance foeTrap = d.setCard("Threatening Roar", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.setCard("Assault on GHQ", 0), phoenix);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, phoenix));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, phoenix), "pas à la Standby adverse");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, phoenix));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foeTrap));
    }

    @Test
    void rescueCatCallsTwoSmallBeastsThatDieAtTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance cat = d.monster("Rescue Cat", 0);
        CardInstance a = d.deck("Silver Fang", 0), b = d.deck("Dark Gray", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, cat);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void centrifugalFieldBringsBackAMaterialOfADestroyedFusion() {
        RealDuel d = new RealDuel();
        CardInstance swordsman = d.monster("Flame Swordsman", 0);
        CardInstance manip = d.grave("Flame Manipulator", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Centrifugal Field", 0));
        d.settle();
        d.activate(0, d.setCard("Assault on GHQ", 0), swordsman);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, manip));
    }

    @Test
    void darkHexSealedFusionTributesMaterialsForADarkFusion() {
        RealDuel d = new RealDuel();
        CardInstance hex = d.monster("The Dark - Hex-Sealed Fusion", 0), grass = d.monster("Firegrass", 0);
        CardInstance dragon = d.e.state().createCard(RealDuel.card("Darkfire Dragon"), 0, ZoneType.EXTRA_DECK);
        d.e.state().createCard(RealDuel.card("Flame Swordsman"), 0, ZoneType.EXTRA_DECK);   // FIRE : pas proposé
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, hex);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hex));
        assertEquals(ZoneType.GRAVEYARD, zone(d, grass));
    }
}
