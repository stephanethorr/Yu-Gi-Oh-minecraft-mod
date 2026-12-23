package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PtdnTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/** PTDN, lot A : monstres TÉNÈBRES. */
class PtdnBatchATest {

    @Test
    void darkGrepherDiscardsToSummonThenSendsFromDeck() {
        RealDuel d = main();
        CardInstance g = d.hand("Dark Grepher", 0), big = d.hand("Dark Horus", 0);
        CardInstance fodder = d.hand("Dark Crusader", 0), deck = d.deck("Dark Crusader", 0);
        assertTrue(procedure(d, g));
        pick(d, big);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        d.activate(0, get(d, g), "grepher");
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, deck));
    }

    @Test
    void rainbowDarkDragonNeedsSevenDifferentNames() {
        RealDuel d = main();
        CardInstance r = d.hand("Rainbow Dark Dragon", 0);
        String[] names = {"Dark Crusader", "Dark Grepher", "Dark Horus", "Armageddon Knight", "Vengeful Shinobi", "Goblin Zombie"};
        java.util.List<CardInstance> picked = new java.util.ArrayList<>();
        for (String n : names) picked.add(d.grave(n, 0));
        d.grave("Dark Crusader", 0);
        assertFalse(procedure(d, r), "6 noms seulement");
        picked.add(d.grave("Legendary Fiend", 0));
        assertTrue(procedure(d, r));
        pick(d, picked.toArray(CardInstance[]::new));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, r));
        CardInstance other = d.monster("Dark Crusader", 0);
        d.activate(0, get(d, r), "banish");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, other));
        assertEquals(4000 + 500 * 2, d.atk(get(d, r)), "le monstre et la Dark Crusader restée au Cimetière");
    }

    @Test
    void samsaraLotusComesBackWithoutSpellsAndBurnsItsOwner() {
        RealDuel d = main();
        CardInstance lotus = d.grave("Samsara Lotus", 0);
        d.toTrigger(lotus);
        PgdBatchDTest.fire(d, lotus, "revive");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lotus));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(7000, d.lp(0));
    }

    @Test
    void regeneratingRoseLeavesTwoTokens() {
        RealDuel d = new RealDuel();
        CardInstance rose = def(d, "Regenerating Rose", 0), foe = d.monster("Dark Horus", 1);
        d.toBattle(2);
        attack(d, 1, foe, rose);
        d.toTrigger(rose);
        PgdBatchDTest.fire(d, rose, "tokens");
        d.settle();
        assertEquals(2, d.e.state().player(0).monsters().size());
    }

    @Test
    void yubelReflectsTheAttackAndSummonsItsNextForm() {
        RealDuel d = new RealDuel();
        CardInstance yubel = d.monster("Yubel", 0), foe = d.monster("Dark Horus", 1);
        d.monster("Mystical Elf", 0);
        CardInstance incarnate = d.deck("Yubel - Terror Incarnate", 0);
        d.toBattle(2);
        attack(d, 1, foe, yubel);
        d.settle();
        assertEquals(8000 - 3000, d.lp(1));
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, yubel));
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.activate(1, d.hand("Fissure", 1));
        d.toTrigger(yubel);
        PgdBatchDTest.fire(d, yubel, "reborn");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, incarnate));
    }

    @Test
    void terrorIncarnateWipesTheFieldThenNightmareAppears() {
        RealDuel d = main();
        CardInstance incarnate = d.monster("Yubel - Terror Incarnate", 0), other = d.monster("Mystical Elf", 1);
        CardInstance nightmare = d.deck("Yubel - The Ultimate Nightmare", 0);
        d.advanceTo(1, Phase.END);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, incarnate));
        assertEquals(ZoneType.DECK, zone(d, nightmare));
    }

    @Test
    void ultimateNightmareDestroysTheAttackerAndBurns() {
        RealDuel d = new RealDuel();
        CardInstance n = d.monster("Yubel - The Ultimate Nightmare", 0), foe = d.monster("Dark Horus", 1);
        d.toBattle(2);
        attack(d, 1, foe, n);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(5000, d.lp(1));
    }

    @Test
    void darkHorusRevivesAfterAnOpponentSpell() {
        RealDuel d = new RealDuel();
        CardInstance horus = d.monster("Dark Horus", 0), lv4 = d.grave("Dark Crusader", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.toTrigger(horus);
        PgdBatchDTest.fire(d, horus, "horus", lv4);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lv4));
    }

    @Test
    void darkCreatorNeedsFiveDarkAndNoMonsters() {
        RealDuel d = main();
        CardInstance c = d.hand("The Dark Creator", 0);
        java.util.List<CardInstance> g = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) g.add(d.grave("Dark Crusader", 0));
        assertTrue(procedure(d, c));
        d.settle();
        d.activate(0, get(d, c), "creator");
        pick(d, g.get(0));
        pick(d, g.get(1));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g.get(0)));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g.get(1)));
    }

    @Test
    void darkNephthysComesBackAndDestroysASpell() {
        RealDuel d = main();
        CardInstance n = d.hand("Dark Nephthys", 0);
        CardInstance a = d.grave("Dark Crusader", 0), b = d.grave("Dark Crusader", 0);
        d.grave("Dark Crusader", 0);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.activate(0, n, "nephthys_send");
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, n));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, n));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void darkArmedDragonNeedsExactlyThreeAndShoots() {
        RealDuel d = main();
        CardInstance dad = d.hand("Dark Armed Dragon", 0);
        CardInstance a = d.grave("Dark Crusader", 0);
        d.grave("Dark Crusader", 0);
        assertFalse(procedure(d, dad));
        d.grave("Dark Crusader", 0);
        assertTrue(procedure(d, dad));
        d.settle();
        CardInstance foe = d.monster("Mystical Elf", 1);
        d.activate(0, get(d, dad), "armed", foe);
        pick(d, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void darkCrusaderPumpsByDiscardingDark() {
        RealDuel d = main();
        CardInstance c = d.monster("Dark Crusader", 0), card = d.hand("Dark Horus", 0);
        d.activate(0, c, "crusader");
        pick(d, card);
        d.settle();
        assertEquals(2000, d.atk(c));
    }

    @Test
    void armageddonKnightSendsADarkOnSummon() {
        RealDuel d = main();
        CardInstance k = d.hand("Armageddon Knight", 0), card = d.deck("Dark Horus", 0);
        normal(d, k);
        PgdBatchDTest.fire(d, k, "knight");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, card));
    }

    @Test
    void doomsdayHorrorCountsBanishedDarkAndReturnsThem() {
        RealDuel d = main();
        CardInstance horror = d.monster("Doomsday Horror", 0);
        CardInstance a = d.grave("Dark Crusader", 0), b = d.grave("Dark Grepher", 0);
        d.e.state().moveCard(a, ZoneType.BANISHED, 0, -1);
        d.e.state().moveCard(b, ZoneType.BANISHED, 0, -1);
        assertEquals(600, d.atk(horror));
        d.activate(0, d.setCard("Raigeki Break", 0), horror);
        pick(d, d.e.state().player(0).hand().getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void obsidianDragonStopsSpellsTargetingYourDark() {
        RealDuel d = main();
        d.monster("Obsidian Dragon", 0);
        CardInstance mine = d.monster("Dark Crusader", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance snatch = d.hand("Snatch Steal", 1);
        d.activate(1, snatch, mine);
        d.settle();
        assertEquals(0, get(d, mine).controller());
    }

    @Test
    void shadowpriestessBurns() {
        RealDuel d = main();
        CardInstance p = d.monster("Shadowpriestess of Ohm", 0), t = d.monster("Dark Crusader", 0);
        d.activate(0, p, "ohm");
        pick(d, t);
        d.settle();
        assertEquals(7200, d.lp(1));
    }

    @Test
    void vengefulShinobiDrawsWhenAttacked() {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster("Vengeful Shinobi", 0), foe = d.monster("Dark Horus", 1);
        d.toBattle(2);
        int before = d.handSize(0);
        attack(d, 1, foe, s);
        d.settle();
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void immortalBushiReturnsOnlyWithWarriorsInGraveyard() {
        RealDuel d = main();
        CardInstance b = d.grave("The Immortal Bushi", 0);
        d.toTrigger(b);
        PgdBatchDTest.fire(d, b, "bushi");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        CardInstance tribute = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(tribute.uid, java.util.List.of(b.uid))).accepted(), "Démon : pas de Sacrifice");
    }

    @Test
    void imprisonedQueenPaysUpkeep() {
        RealDuel d = main();
        d.monster("Imprisoned Queen Archfiend", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(7000, d.lp(0));
    }

    @Test
    void darklordZeratoDestroysThenDiesAtEndPhase() {
        RealDuel d = main();
        CardInstance z = d.monster("Darklord Zerato", 0), card = d.hand("Dark Crusader", 0), foe = d.monster("Mystical Elf", 1);
        d.activate(0, z, "zerato");
        pick(d, card);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, z));
    }

    @Test
    void darklordZeratoCanBeTributeSummonedWithOneDark() {
        RealDuel d = main();
        for (String n : new String[]{"Dark Crusader", "Dark Grepher", "Dark Horus", "Armageddon Knight"}) d.grave(n, 0);
        CardInstance z = d.hand("Darklord Zerato", 0), t = d.monster("Vengeful Shinobi", 0);
        normal(d, z, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, z));
    }

    @Test
    void metaboGlobsterLeavesThreeTokensWhenTributedForDark() {
        RealDuel d = main();
        CardInstance m = d.monster("Metabo Globster", 0), big = d.hand("Summoned Skull", 0);
        normal(d, big, m);
        d.settle();
        assertEquals(4, d.e.state().player(0).monsters().size());
    }

    @Test
    void belialProtectsYourOtherMonsters() {
        RealDuel d = new RealDuel();
        CardInstance belial = d.monster("Belial - Marquis of Darkness", 0), other = d.monster("Mystical Elf", 0);
        CardInstance foe = d.monster("Dark Horus", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, other.uid)).accepted());
        attack(d, 1, foe, belial);
        d.settle();
        assertFalse(d.offer(1, d.hand("Snatch Steal", 1)).map(a -> a.targetCandidates().contains(other.uid)).orElse(false));
    }

    @Test
    void legendaryFiendGrowsEachStandby() {
        RealDuel d = main();
        CardInstance f = d.monster("Legendary Fiend", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(2200, d.atk(f));
    }

    @Test
    void vampiresCurseReturnsStrongerForFiveHundred() {
        RealDuel d = new RealDuel();
        CardInstance v = d.monster("Vampire's Curse", 0), foe = d.monster("Dark Horus", 1);
        d.toBattle(2);
        attack(d, 1, foe, v);
        d.toTrigger(v);
        PgdBatchDTest.fire(d, v, "curse");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v));
        assertEquals(2500, d.atk(v));
        assertTrue(d.lp(0) <= 7500);
    }

    @Test
    void darkEyesIllusionistBindsAMonster() {
        RealDuel d = main();
        CardInstance i = d.monster("Dark-Eyes Illusionist", 0, BattlePosition.FACE_DOWN_DEFENSE), foe = d.monster("Dark Horus", 1);
        d.ok(0, new Action.FlipSummon(i.uid));
        PgdBatchDTest.fire(d, i, "flip", foe);
        d.settle();
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, i.uid)).accepted());
    }

    @Test
    void goblinZombieMillsAndSearches() {
        RealDuel d = new RealDuel();
        CardInstance g = d.monster("Goblin Zombie", 0), zombie = d.deck("Goblin Zombie", 0);
        d.toBattle(3);
        int deck = d.e.state().player(1).deck().size();
        attack(d, 0, g, null);
        d.settle();
        assertEquals(deck - 1, d.e.state().player(1).deck().size());
        d.activate(0, d.setCard("Raigeki Break", 0), g);
        pick(d, d.e.state().player(0).hand().getFirst());
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, zombie));
    }

    @Test
    void darkRedEnchanterStoresCountersAndDiscards() {
        RealDuel d = main();
        CardInstance e = d.hand("Dark Red Enchanter", 0), t1 = d.monster("Mystical Elf", 0);
        d.hand("Mystical Elf", 1);
        normal(d, e, t1);
        d.settle();
        assertEquals(1700 + 600, d.atk(e));
        int before = d.handSize(1);
        d.activate(0, get(d, e), "enchant");
        d.settle();
        assertEquals(before - 1, d.handSize(1));
        assertEquals(1700, d.atk(e));
    }

    @Test
    void destinyHeroDepartedIsBanishedWhenDiscardedAndJumpsToTheOpponent() {
        RealDuel d = main();
                CardInstance dp = d.hand("Destiny HERO - Departed", 0);
        d.hand("Mystical Elf", 1);
        d.activate(0, d.hand("Card Destruction", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dp), "défaussée par un effet : bannie");
        CardInstance gone = d.grave("Destiny HERO - Departed", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gone));
        assertEquals(1, get(d, gone).controller());
    }
}
