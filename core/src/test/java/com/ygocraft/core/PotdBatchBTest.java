package com.ygocraft.core;

import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.PotdBatchATest.*;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.extra;
import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** POTD, lot A, Magies et Pièges. */
class PotdBatchBTest {

    @Test
    void cycloneBladeDestroysASpellTrapAfterAnAttack() {
        RealDuel d = new RealDuel();
        CardInstance dude = d.monster(HERO + "Double Dude", 0), blade = d.hand("Cyclone Blade", 0), trap = d.setCard("Trap Hole", 1);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(List.of(dude.uid), d.offer(0, blade).orElseThrow().targetCandidates());
        d.activate(0, blade, dude);
        d.settle();
        d.toBattle(3);
        attack(d, 0, beaver, null);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap), "l'autre monstre a attaqué");
        attack(d, 0, dude, null);
        fire(d, blade, "cyclone", trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void darkCityHelpsTheWeakerDestinyHero() {
        RealDuel d = new RealDuel();
        CardInstance dude = d.monster(HERO + "Double Dude", 0), wolf = d.monster("Gokipon", 1), city = d.hand("Dark City", 0), big = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, city);
        d.settle();
        d.toBattle(3);
        attack(d, 0, dude, big);
        d.settle();
        assertEquals(8000 - 800, d.lp(1), "2000 contre 1200");
        assertEquals(1000, d.atk(dude));
    }

    @Test
    void fakeHeroReturnsAtTheEndPhaseAndCannotAttack() {
        RealDuel d = new RealDuel();
        CardInstance av = d.hand("Elemental HERO Avian", 0), fake = d.hand("Fake Hero", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, fake);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, av));
        d.toBattle(3);
        assertTrue(attackRefused(d, 0, av, null));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, av));
    }

    @Test
    void spellCallingSetsAQuickPlayWhenAnOpposingSpellDestroysIt() {
        RealDuel d = new RealDuel();
        CardInstance calling = d.setCard("Spell Calling", 0), quick = d.deck("Mystical Space Typhoon", 0), mst = d.hand("Mystical Space Typhoon", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, mst, calling);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, quick));
        assertFalse(d.e.state().card(quick.uid).isFaceUp());
        assertTrue(d.events(DuelEvent.CardRevealed.class).stream().anyMatch(e -> e.uid() == quick.uid));
    }

    @Test
    void vehicroidConnectionZoneProtectsTheFusion() {
        RealDuel d = new RealDuel();
        CardInstance drill = extra(d, "Super Vehicroid Jumbo Drill", 0), zone = d.hand("Vehicroid Connection Zone", 0);
        CardInstance s = d.hand("Steamroid", 0), dr = d.monster("Drillroid", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(0, zone));
        CardInstance sub = d.monster("Submarineroid", 0);
        d.activate(0, zone);
        answer(d, "ygocraft.select.fusion_materials", s.uid, dr.uid, sub.uid);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, drill));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, drill));
        faceUp(d, "Skill Drain", 1);
        CardInstance wall = d.monster("Beaver Warrior", 1, com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        attack(d, 0, drill, wall);
        d.settle();
        assertEquals(8000 - 1500, d.lp(1), "perce malgré Skill Drain");
    }

    @Test
    void dSpiritNeedsAnEmptyHeroField() {
        RealDuel d = new RealDuel();
        CardInstance h = d.hand(HERO + "Defender", 0), spirit = d.hand("D - Spirit", 0), again = d.hand("D - Spirit", 0);
        d.hand(HERO + "Fear Monger", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, spirit);
        answer(d, "ygocraft.select.special_summon", h.uid);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h));
        assertFalse(d.canUse(0, again));
    }

    @Test
    void overloadFusionOnlyMakesDarkMachines() {
        RealDuel d = new RealDuel();
        extra(d, "Cyber Twin Dragon", 0);
        d.grave("Cyber Dragon", 0);
        d.grave("Cyber Dragon", 0);
        CardInstance over = d.hand("Overload Fusion", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, over), "LIGHT");
    }

    @Test
    void cyberSummonBlasterBurnsOnMachineSpecialSummons() {
        RealDuel d = new RealDuel();
        faceUp(d, "Cyber Summon Blaster", 0);
        CardInstance cyber = d.grave("Cyber Dragon", 1), av = d.grave("Elemental HERO Avian", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Monster Reborn", 1), av);
        d.settle();
        assertEquals(8000, d.lp(1));
        d.activate(1, d.hand("Monster Reborn", 1), cyber);
        d.settle();
        assertEquals(7700, d.lp(1));
    }

    @Test
    void fossilExcavationNegatesAndFallsWithItsDinosaur() {
        RealDuel d = new RealDuel();
        CardInstance fossil = d.setCard("Fossil Excavation", 0), ptera = d.grave("Black Ptera", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, fossil);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ptera));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, fossil);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fossil));
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, ptera));

        RealDuel d2 = new RealDuel();
        CardInstance f2 = d2.setCard("Fossil Excavation", 0), stego = d2.grave("Black Stego", 0), atk = d2.monster("Summoned Skull", 1);
        d2.advanceTo(1, Phase.MAIN1);
        d2.activate(0, f2);
        d2.settle();
        d2.toBattle(2);
        d2.e.state().card(stego.uid).setPosition(com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK);
        attack(d2, 1, atk, stego);
        d2.settle();
        assertEquals(8000 - 1300, d2.lp(0), "effet annulé : reste en Attaque");
        assertEquals(ZoneType.GRAVEYARD, zone(d2, f2));
    }

    @Test
    void syntheticSeraphimMakesATokenPerCounterTrap() {
        RealDuel d = new RealDuel();
        faceUp(d, "Synthetic Seraphim", 0);
        d.monster("Beaver Warrior", 0);
        CardInstance judgment = d.setCard("Solemn Judgment", 0), hole = d.hand("Dark Hole", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, hole);
        d.untilOffered(0, judgment);
        d.activate(0, judgment);
        d.settle();
        assertNotNull(d.e.state().player(0).monsters().stream().filter(c -> c.data.name().equals("Synthetic Seraphim Token")).findFirst().orElse(null));
    }

    @Test
    void destinyMirageBringsBackEveryFallenDestinyHero() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster(HERO + "Defender", 0), b = d.monster(HERO + "Fear Monger", 0), av = d.monster("Elemental HERO Avian", 0);
        CardInstance mirage = d.setCard("Destiny Mirage", 0), hole = d.hand("Dark Hole", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, hole);
        d.untilOffered(0, mirage);
        d.activate(0, mirage);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, av));
    }

    /** Avec EOJ : Dreadmaster revenu par Destiny Mirage a l'ATK des autres « Destiny HERO » revenus avec lui. */
    @Test
    void destinyMirageBringsBackDreadmasterWithTheAtkOfTheOthers() {
        RealDuel d = new RealDuel();
        CardInstance dread = d.monster(HERO + "Dreadmaster", 0), dude = d.monster(HERO + "Double Dude", 0), lord = d.monster(HERO + "Doom Lord", 0);
        CardInstance mirage = d.setCard("Destiny Mirage", 0), hole = d.hand("Dark Hole", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, hole);
        d.untilOffered(0, mirage);
        d.activate(0, mirage);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dread));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dude), "Double Dude : jamais Invoqué Spécialement");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lord));
        assertEquals(600, d.atk(dread), "ATK de Doom Lord");
    }

    /** Avec EOJ : un Contre-Piège qui annule une Invocation (Forced Back) donne aussi un Jeton. */
    @Test
    void syntheticSeraphimSeesACounterTrapThatNegatesASummon() {
        RealDuel d = new RealDuel();
        faceUp(d, "Synthetic Seraphim", 0);
        CardInstance back = d.setCard("Forced Back", 0), knight = d.hand("Royal Knight", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new com.ygocraft.engine.action.Action.NormalSummon(knight.uid, java.util.List.of()));
        d.untilOffered(0, back);
        d.activate(0, back);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, knight));
        assertEquals(1, d.e.state().player(0).monsters().stream().filter(c -> c.data.name().equals("Synthetic Seraphim Token")).count());
    }

    @Test
    void dChainBoostsAndBurns() {
        RealDuel d = new RealDuel();
        CardInstance dude = d.monster(HERO + "Double Dude", 0), chain = d.setCard("D - Chain", 0), foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, chain, dude);
        d.settle();
        assertEquals(1500, d.atk(dude));
        d.toBattle(3);
        attack(d, 0, dude, foe);
        d.settle();
        assertEquals(8000 - 300 - 500, d.lp(1));
    }

    @Test
    void cropCirclesFindsAnAlienOfTheSameLevelOrBurns() {
        for (boolean found : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance food = d.monster("Beaver Warrior", 0), crop = d.setCard("Crop Circles", 0);
            CardInstance alien = d.deck(found ? "Alien Hunter" : "Alien Mother", 0);
            d.advanceTo(1, Phase.MAIN1);
            d.activate(0, crop);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, zone(d, food));
            assertEquals(found ? ZoneType.MONSTER_ZONE : ZoneType.DECK, zone(d, alien));
            assertEquals(found ? 8000 : 6000, d.lp(0));
        }
    }

    @Test
    void thePathsOfDestinyFollowsBothCoins() {
        for (long seed = 1; seed < 8; seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance paths = d.setCard("The Paths of Destiny", 0);
            d.advanceTo(1, Phase.MAIN1);
            d.activate(0, paths);
            d.settle();
            var coins = d.events(DuelEvent.CoinTossed.class);
            assertEquals(2, coins.size());
            for (int p = 0; p < 2; p++) assertEquals(coins.get(p).heads() ? 10000 : 6000, d.lp(p));
        }
    }

    @Test
    void orbitalBombardmentSendsAnAlien() {
        RealDuel d = new RealDuel();
        CardInstance alien = d.monster("Alien Hunter", 0), bomb = d.setCard("Orbital Bombardment", 0), trap = d.setCard("Trap Hole", 1);
        d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, bomb);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, alien));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void wonderGarageSummonsASmallRoid() {
        RealDuel d = new RealDuel();
        CardInstance garage = d.setCard("Wonder Garage", 0), sub = d.hand("Submarineroid", 0), mst = d.hand("Mystical Space Typhoon", 1);
        d.hand("Rescueroid", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, mst, garage);
        fire(d, garage, "garage");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sub));
    }

    @Test
    void superchargeNeedsOnlyRoids() {
        for (boolean only : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance sub = d.monster("Submarineroid", 0), charge = d.setCard("Supercharge", 0), atk = d.monster("Beaver Warrior", 1);
            if (!only) d.monster("Elemental HERO Avian", 0);
            d.toBattle(2);
            attack(d, 1, atk, sub);
            int hand = d.handSize(0);
            if (!only) { assertFalse(d.canUse(0, charge)); d.passAll(); continue; }
            d.untilOffered(0, charge);
            d.activate(0, charge);
            d.settle();
            assertEquals(hand + 2, d.handSize(0));
        }
    }
}
