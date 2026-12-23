package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.GlasHelp.*;
import static org.junit.jupiter.api.Assertions.*;

/** GLAS : Magies et Pièges. */
class GlasSpellTrapTest {

    private static RealDuel main() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    @Test
    void contactOutSendsTheFusionBackAndCallsItsMaterials() {
        RealDuel d = new RealDuel();
        CardInstance aqua = d.monster("Elemental HERO Aqua Neos", 0);
        d.deck("Elemental HERO Neos", 0);
        d.deck("Neo-Spacian Aqua Dolphin", 0);
        CardInstance out = d.hand("Contact Out", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, out, aqua);
        d.settle();
        assertNotNull(d.onField(0, "Elemental HERO Neos"));
        assertNotNull(d.onField(0, "Neo-Spacian Aqua Dolphin"));
        assertEquals(1, d.where(0, ZoneType.EXTRA_DECK, c -> c.data.name().equals("Elemental HERO Aqua Neos")).size());
    }

    @Test
    void swingOfMemoriesAndSilentDoomReviveNormalMonsters() {
        RealDuel d = new RealDuel();
        CardInstance swing = d.hand("Swing of Memories", 0), doom = d.hand("Silent Doom", 0);
        CardInstance a = d.grave("Summoned Skull", 0), b = d.grave("Ancient Gear Knight", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, swing, a);
        d.settle();
        d.activate(0, doom, b);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(b.uid).position());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a), "détruit à la End Phase");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test
    void superDoubleSummonWakesAGeminiUntilTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance slime = d.monster("Magical Reflect Slime", 0), sds = d.hand("Super Double Summon", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, sds, slime);
        d.settle();
        assertFalse(d.e.activatable(0).stream().anyMatch(x -> x.effectKey().equals("gemini_summon")), "a ses effets");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, slime));
    }

    @Test
    void soulDevouringSwordNeedsAnotherBambooSword() {
        RealDuel d = new RealDuel();
        d.monster("Summoned Skull", 0);
        CardInstance soul = d.hand("Soul Devouring Bamboo Sword", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, soul), "aucune « Bamboo Sword » équipée");
    }

    @Test
    void cunningSwapsASamuraiForOneInTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance z = d.monster("The Six Samurai - Zanji", 0), y = d.grave("The Six Samurai - Yariza", 1);
        CardInstance cun = d.setCard("Cunning of the Six Samurai", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, cun, y);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, z));
        assertNotNull(d.where(1, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("The Six Samurai - Yariza")).stream().findFirst().orElse(null));
    }

    @Test
    void overLimitRevivesSmallNormalsLostThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Mystical Elf", 0), att = d.monster("Blue-Eyes White Dragon", 1), trap = d.setCard("Over Limit", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        attack(d, 1, att, mine);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        d.ok(1, new Action.NextPhase());
        d.untilOffered(0, trap);
        int lp = d.lp(0);
        d.activate(0, trap);
        d.settle();
        assertEquals(lp - 500, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void noEntryPutsAttackersInDefense() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("No Entry!!", 0), m = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, trap);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(m.uid).position());
    }

    @Test
    void releaseFromStoneLinksTheRock() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Release from Stone", 0);
        CardInstance rock = d.grave("Giant Soldier of Stone", 0);
        d.e.state().moveCard(rock, ZoneType.BANISHED, 0, -1);
        CardInstance typhoon = d.setCard("Mystical Space Typhoon", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, trap, rock);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rock));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, typhoon, d.e.state().card(trap.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rock));
    }

    @Test
    void imprisoningMirrorsNegateActivatedEffects() {
        for (String[] c : new String[][]{{"Light-Imprisoning Mirror", "Gladiator Beast Octavius"}, {"Shadow-Imprisoning Mirror", "Sangan"}}) {
            RealDuel d = new RealDuel();
            CardInstance mirror = d.setCard(c[0], 0);
            CardInstance victim = d.monster(c[1], 0), foe = d.monster("Blue-Eyes White Dragon", 1);
            d.deck("Sangan", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, mirror);
            d.settle();
            if (c[1].equals("Sangan")) {
                d.toBattle(3);
                int hand = d.handSize(0);
                attack(d, 0, victim, foe);
                assertEquals(hand, d.handSize(0), c[0] + " annule la recherche");
            }
        }
    }

    @Test
    void swiftstrikeArmorSummonsADrawnSamurai() {
        RealDuel d = new RealDuel();
        CardInstance armor = d.setCard("Swiftstrike Armor", 0);
        armor.setFaceUp(true);
        CardInstance z = d.e.state().createCard(RealDuel.card("The Six Samurai - Zanji"), 0, ZoneType.DECK);
        while (!d.e.state().player(0).deck().getFirst().equals(z)) d.e.state().moveCard(d.e.state().player(0).deck().getFirst(), ZoneType.GRAVEYARD, 0, -1);
        d.advanceTo(2, Phase.MAIN1);
        d.toTrigger(armor);
        PgdBatchDTest.fire(d, armor, "leap");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, z));
    }

    @Test
    void doubleEdgedSwordTechniqueCostsLifeAtTheEnd() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Double-Edged Sword Technique", 0);
        CardInstance a = d.grave("The Six Samurai - Nisashi", 0), b = d.grave("The Six Samurai - Yariza", 0);
        d.advanceTo(1, Phase.MAIN1);
        int lp = d.lp(0);
        d.activate(0, trap, a, b);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertTrue(d.lp(0) < lp, "dégâts égaux aux ATK");
    }

    @Test
    void monolithTurnsDamageIntoLife() {
        RealDuel d = new RealDuel();
        CardInstance burn = d.hand("Ookazi", 1), trap = d.setCard("Energy-Absorbing Monolith", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, burn);
        d.activate(0, trap);
        int lp = d.lp(0);
        d.settle();
        assertEquals(lp + 800, d.lp(0));
    }

    @Test
    void cellExplosionVirusAndDetonatorAndWarp() {
        RealDuel d = new RealDuel();
        CardInstance bomb = d.setCard("Cell Explosion Virus", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        GlasMonsterTest.markWithGrey(d, foe);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(foe.uid, d.e.state().player(0).monsters().getFirst().uid));
        d.untilOffered(0, bomb);
        d.activate(0, bomb);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));

        RealDuel e = new RealDuel();
        CardInstance circle = e.setCard("Detonator Circle \"A\"", 0), foe2 = e.monster("Blue-Eyes White Dragon", 1);
        GlasMonsterTest.markWithGrey(e, foe2);
        int lp0 = e.lp(0), lp1 = e.lp(1);
        e.activate(0, circle, foe2);
        e.settle();
        assertEquals(lp0 - 1000, e.lp(0));
        assertEquals(lp1 - 1000, e.lp(1));

        RealDuel w = new RealDuel();
        CardInstance warp = w.setCard("Interdimensional Warp", 0), foe3 = w.monster("Blue-Eyes White Dragon", 1);
        GlasMonsterTest.markWithGrey(w, foe3);
        CardInstance grey = w.onField(0, "Alien Grey");
        w.activate(0, warp, grey, foe3);
        w.settle();
        assertEquals(0, w.e.state().card(foe3.uid).controller());
        assertEquals(1, w.e.state().card(grey.uid).controller());
    }

    @Test
    void foolishRevivalGivesTheOpponentAMonster() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Foolish Revival", 0), m = d.grave("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, trap, m);
        d.settle();
        assertEquals(1, d.e.state().card(m.uid).controller());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(m.uid).position());
    }

    @Test
    void unfortunateReportGivesASecondBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("An Unfortunate Report", 0), m = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, trap);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        int lp = d.lp(0);
        d.toBattle(2);
        attack(d, 1, m, null);
        d.ok(1, new Action.NextPhase());
        d.settle();
        if (d.e.state().phase() != Phase.BATTLE) { d.ok(1, new Action.NextPhase()); d.settle(); }
        attack(d, 1, m, null);
        assertEquals(lp - 5000, d.lp(0));
    }

    @Test
    void veilOfDarknessRedrawsDarkMonsters() {
        RealDuel d = new RealDuel();
        CardInstance veil = d.setCard("Veil of Darkness", 0);
        veil.setFaceUp(true);
        CardInstance dark = d.e.state().createCard(RealDuel.card("Summoned Skull"), 0, ZoneType.DECK);
        while (!d.e.state().player(0).deck().getFirst().equals(dark)) d.e.state().moveCard(d.e.state().player(0).deck().getFirst(), ZoneType.GRAVEYARD, 0, -1);
        d.deck("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.toTrigger(veil);
        int hand = d.handSize(0);
        PgdBatchDTest.fire(d, veil, "darkness");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dark));
        assertEquals(hand, d.handSize(0));
    }

    @Test
    void securityOrbChangesTheAttackerAndAvengesItself() {
        RealDuel d = new RealDuel();
        CardInstance orb = d.setCard("Security Orb", 0), m = d.monster("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(m.uid, Action.DeclareAttack.DIRECT));
        d.untilOffered(0, orb);
        d.activate(0, orb, m);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(m.uid).position());

        RealDuel e = new RealDuel();
        CardInstance orb2 = e.setCard("Security Orb", 0), foe = e.monster("Summoned Skull", 1), typhoon = e.setCard("Mystical Space Typhoon", 1);
        e.advanceTo(2, Phase.MAIN1);
        e.activate(1, typhoon, orb2);
        e.passAll();
        e.toTrigger(orb2);
        PgdBatchDTest.fire(e, orb2, "revenge", foe);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, foe));
    }

    @Test
    void magicFormulaArmsTheMagicianAndRefunds() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 0), f = d.hand("Magic Formula", 0), mst = d.setCard("Mystical Space Typhoon", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, f, dm);
        d.settle();
        assertEquals(3200, d.atk(dm));
        int lp = d.lp(0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, mst, d.e.state().card(f.uid));
        d.settle();
        assertEquals(lp + 1000, d.lp(0));
    }

    @Test
    void soulTakerDestroysAndHealsTheOpponent() {
        RealDuel d = new RealDuel();
        CardInstance taker = d.hand("Soul Taker", 0), m = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        int lp = d.lp(1);
        d.activate(0, taker, m);
        d.settle();
        assertEquals(lp + 1000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }
}
