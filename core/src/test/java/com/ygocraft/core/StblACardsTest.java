package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** STBL / STOR, lot A : le reste. */
class StblACardsTest {
    private static final String GAIA = "Gaia The Fierce Knight", DRUMSS = "Symphonic Warrior Drumss", ROSE = "Black Rose Dragon";

    private static boolean canAttack(RealDuel d, CardInstance a, CardInstance t) {
        return d.submit(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    @Test
    void redScreenStopsAttacksPaysUpkeepAndTradesForATuner() {
        RealDuel d = turn(2);
        CardInstance screen = field(d, "Red Screen", 0), g = d.monster(GAIA, 1);
        d.toBattle(2);
        assertFalse(canAttack(d, g, null));
        CardInstance tuner = d.grave("Plaguespreader Zombie", 0);
        assertFalse(d.canUse(0, screen), "pas de Red Dragon Archfiend, et Niveau 2");
        d.advanceTo(3, Phase.MAIN1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(8000 - 1000, d.lp(0));
        assertNotNull(tuner);

        RealDuel poor = turn(1);
        CardInstance s = field(poor, "Red Screen", 0);
        setLifePoints(poor, 0, 900);
        poor.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(poor, s));

        RealDuel call = turn(3);
        CardInstance sc = field(call, "Red Screen", 0), one = call.grave("Spore", 0);
        call.monster("Red Dragon Archfiend", 0);
        call.activate(0, sc, one);
        call.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(call, sc));
        assertEquals(ZoneType.MONSTER_ZONE, zone(call, one));
    }

    @Test
    void maleficRedEyesBanishesFromDeckAndNeedsAField() {
        RealDuel d = turn(3);
        CardInstance m = d.hand("Malefic Red-Eyes Black Dragon", 0), red = onDeck(d, "Red-Eyes Black Dragon", 0);
        assertFalse(tryNormal(d, 0, m));
        field(d, "Sogen", 0);
        procedure(d, 0, m, red);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, red));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        CardInstance other = d.monster("Gemini Elf", 0);
        d.toBattle(3);
        assertFalse(canAttack(d, other, null));

        RealDuel none = turn(3);
        CardInstance alone = none.monster("Malefic Red-Eyes Black Dragon", 0);
        none.ok(0, new Action.NextPhase());
        none.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(none, alone));
    }

    @Test
    void drumssChangesAttributesFromFieldAndGraveyard() {
        RealDuel d = turn(3);
        CardInstance drum = d.monster(DRUMSS, 0);
        d.activate(0, drum, drum);
        option(d, 1);
        d.settle();
        assertEquals(Attribute.DARK, attr(d, drum));
        assertFalse(d.canUse(0, drum), "une fois par tour");

        RealDuel g = turn(3);
        CardInstance field = g.monster(DRUMSS, 0), dead = g.grave(DRUMSS, 0);
        g.activate(0, dead, field);
        option(g, 0);
        g.settle();
        assertEquals(ZoneType.BANISHED, zone(g, dead));
        assertEquals(Attribute.LIGHT, attr(g, field));
    }

    private static int level(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow().level();
    }

    private static Attribute attr(RealDuel d, CardInstance c) {
        int v = d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals("shown_new_attribute")).mapToInt(m -> m.value()).findFirst().orElse(0);
        return v == 0 ? c.data.monster().attribute() : Attribute.values()[v - 1];
    }

    @Test
    void chainDogReturnsWithExactlyTwoBeastsAndIsBanishedWhenItLeaves() {
        RealDuel d = turn(3);
        CardInstance dog = d.grave("Chain Dog", 0);
        d.monster("Des Koala", 0);
        assertFalse(d.canUse(0, dog), "1 seule Bête");
        d.monster("Behemoth the King of All Animals", 0);
        d.activate(0, dog);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dog));
        CardInstance fissure = d.hand("Dark Hole", 0);
        d.activate(0, fissure);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dog));
    }

    @Test
    void chainDogOnlyServesBeastSynchros() {
        CardData dog = RealDuel.card("Chain Dog"), tuner = RealDuel.card("Junk Synchron");
        assertFalse(MaterialRules.synchro(RealDuel.card(ROSE), List.of(tuner, dog), List.of(3, 4)));
    }

    @Test
    void powerGiantLosesLevelsAndStillNormalSummonable() {
        RealDuel d = turn(3);
        CardInstance giant = d.hand("Power Giant", 0), elf = d.hand("Gemini Elf", 0);
        procedure(d, 0, giant, elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, giant));
        assertEquals(2, level(d, giant));

        RealDuel n = turn(3);
        CardInstance g2 = n.hand("Power Giant", 0), t1 = n.monster("Beaver Warrior", 0);
        normal(n, 0, g2, t1);
    }

    @Test
    void majioshaleonCannotBeTargetedWhileAttackerHasBackrowAndPierces() {
        RealDuel d = turn(2);
        CardInstance m = d.monster("Majioshaleon", 0), g = d.monster(GAIA, 1);
        CardInstance trap = d.setCard("Trap Hole", 1);
        d.toBattle(2);
        assertFalse(canAttack(d, g, m));
        RealDuel p = turn(3);
        CardInstance maj = p.monster("Majioshaleon", 0), wall = p.monster("Beaver Warrior", 1, DEF);
        p.toBattle(3);
        attack(p, maj, wall);
        p.settle();
        assertEquals(8000 - (2000 - 1500), p.lp(1));
        assertNotNull(trap);
    }

    @Test
    void needleSoldierGivesItsSynchroPiercing() {
        RealDuel d = turn(3);
        CardInstance tuner = d.monster("Plaguespreader Zombie", 0), needle = d.monster("Needle Soldier", 0), beaver = d.monster("Beaver Warrior", 0),
                rose = extra(d, ROSE, 0), wall = d.monster("Beaver Warrior", 1, DEF);
        procedure(d, 0, rose, tuner, needle, beaver);
        d.settle();
        d.toBattle(3);
        attack(d, rose, wall);
        d.settle();
        assertEquals(8000 - (2400 - 1500), d.lp(1));
    }

    @Test
    void viceBerserkerBurnsTheSummonerAndBoostsTheSynchro() {
        RealDuel d = turn(3);
        CardInstance tuner = d.monster("Junk Synchron", 0), vice = d.monster("Vice Berserker", 0), rose = extra(d, ROSE, 0);
        procedure(d, 0, rose, tuner, vice);
        d.settle();
        assertEquals(6000, d.lp(0));
        assertEquals(4400, d.e.effectiveAtk(now(d, rose)));
    }

    @Test
    void vortexFetchesAWingedBeast() {
        RealDuel d = turn(2);
        CardInstance vortex = d.monster("Vortex the Whirlwind", 0), beast = onDeck(d, "Blackwing - Gale the Whirlwind", 0),
                g = d.monster(GAIA, 1);
        d.toBattle(2);
        attack(d, g, vortex);
        fire(d, vortex);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beast));
    }

    @Test
    void gravityCollapseNegatesASummonAndStopsSummons() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Gravity Collapse", 0), synchro = d.monster(ROSE, 0), elf = d.hand("Gemini Elf", 1),
                second = d.hand("Power Giant", 1), food = d.hand("Beaver Warrior", 1);
        normal(d, 1, elf);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, synchro));
        assertFalse(tryProcedure(d, 1, second, food), "plus d'Invocation ce tour");
    }

    @Test
    void halfCounterAddsHalfTheAttackerAtk() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Half Counter", 0), mine = d.monster("Gemini Elf", 0), g = d.monster(GAIA, 1);
        d.toBattle(2);
        attack(d, g, mine);
        d.untilOffered(0, trap);
        for (int i = 0; i < 10 && d.e.state().damageTiming() != com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION; i++) d.settleOneForTest();
        d.activate(0, trap, mine);
        d.settle();
        assertEquals(1900 + 1150, d.e.effectiveAtk(now(d, mine)));
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
    }

    @Test
    void darkworldShacklesWeakensLocksAndBurns() {
        RealDuel d = turn(3);
        CardInstance shackles = d.hand("Darkworld Shackles", 0), foe = d.monster(GAIA, 1);
        d.activate(0, shackles, foe);
        d.settle();
        assertEquals(100, d.e.effectiveAtk(now(d, foe)));
        assertEquals(100, d.e.effectiveDef(now(d, foe)));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(8000, d.lp(1), "votre Standby, pas la sienne");
        d.toBattle(4);
        assertFalse(canAttack(d, foe, null));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(7500, d.lp(1));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, shackles);
        d.settle();
        assertEquals(2300, d.e.effectiveAtk(now(d, foe)));
    }

    @Test
    void skullMeisterNegatesAGraveyardEffectOnly() {
        RealDuel d = turn(3);
        CardInstance meister = d.hand("Skull Meister", 1), drum = d.monster(DRUMSS, 0), dead = d.grave(DRUMSS, 0);
        d.activate(0, dead, drum);
        option(d, 0);
        d.untilOffered(1, meister);
        d.activate(1, meister);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, meister));
        assertEquals(Attribute.WIND, attr(d, drum));

        RealDuel f = turn(3);
        CardInstance m = f.hand("Skull Meister", 1), onField = f.monster(DRUMSS, 0);
        f.activate(0, onField, onField);
        option(f, 0);
        assertFalse(f.canUse(1, m), "effet activé sur le Terrain");
    }

    @Test
    void creationResonatorNeedsALevel8Synchro() {
        RealDuel d = turn(3);
        CardInstance res = d.hand("Creation Resonator", 0);
        d.monster(ROSE, 0);
        assertFalse(tryProcedure(d, 0, res));
        d.monster("Stardust Dragon", 0);
        procedure(d, 0, res);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, res));
    }

    @Test
    void tokenSundaeDestroysTokensThenAsManyCards() {
        RealDuel d = turn(3);
        CardInstance sundae = d.hand("Token Sundae", 0), foe = d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, sundae), "aucun Jeton");
        CardInstance scapegoat = d.setCard("Scapegoat", 0);
        d.activate(0, scapegoat);
        d.settle();
        d.activate(0, sundae);
        var q = untilQuestion(d);
        assertTrue(q.max() >= 1 && q.max() <= 4);
        pick(d, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertTrue(d.e.state().player(0).monsters().isEmpty());
    }
}
