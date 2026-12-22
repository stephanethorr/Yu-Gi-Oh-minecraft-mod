package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** RDS, lot G : Invocations et divers. */
class RdsBatchGTest {

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static long onField(RealDuel d, int p, String name) {
        return d.where(p, ZoneType.MONSTER_ZONE, c -> c.data.name().equals(name)).size();
    }

    @Test
    void theCreatorTradesAHandCardForAGraveyardMonster() {
        RealDuel d = new RealDuel();
        CardInstance creator = d.monster("The Creator", 0);
        CardInstance dm = d.grave("Dark Magician", 0);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.handSize(0);
        d.activate(0, creator, dm);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dm));
        assertEquals(hand - 1, d.handSize(0));
    }

    @Test
    void theCreatorIncarnateTributesItselfForTheCreator() {
        RealDuel d = new RealDuel();
        CardInstance inc = d.monster("The Creator Incarnate", 0);
        d.hand("The Creator", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, inc);
        d.settle();
        assertEquals(1, onField(d, 0, "The Creator"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, inc));
    }

    @Test
    void heavyMechSupportPlatformEquipsToAMachine() {
        RealDuel d = new RealDuel();
        CardInstance platform = d.monster("Heavy Mech Support Platform", 0);
        CardInstance king = d.monster("Perfect Machine King", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, platform, "union_equip", king);
        d.settle();
        assertEquals(2700 + 500, d.atk(king));
    }

    @Test
    void machineDuplicationSummonsTwoCopiesFromTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance platform = d.monster("Heavy Mech Support Platform", 0);
        d.deck("Heavy Mech Support Platform", 0);
        d.deck("Heavy Mech Support Platform", 0);
        CardInstance dup = d.hand("Machine Duplication", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, dup, platform);
        RdsBatchETest.toQuestion(d);
        PendingDecision.SelectCards q = LodBatchBTest.question(d);
        d.ok(0, new Action.Select(q.candidates()));
        d.settle();
        assertEquals(3, onField(d, 0, "Heavy Mech Support Platform"));
    }

    @Test
    void mokeyMokeySmackdownPowersUpMokeyMokeyWhenAFairyIsDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance m1 = d.monster("Mokey Mokey", 0);
        CardInstance m2 = d.monster("Mokey Mokey", 0);
        CardInstance smack = d.hand("Mokey Mokey Smackdown", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, smack);
        d.settle();
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, m2.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m2));
        assertEquals(3000, d.atk(m1));
    }

    @Test
    void triangleEcstasySparkLocksAndNegatesOpponentTraps() {
        RealDuel d = new RealDuel();
        d.monster("Harpie Lady Sisters", 0);
        CardInstance sisters = d.onField(0, "Harpie Lady Sisters");
        CardInstance circle = d.setCard("Pikeru's Circle of Enchantment", 1);
        CardInstance barrier = d.setCard("Astral Barrier", 0);
        d.advanceTo(2, Phase.MAIN1);
        LodBatchBTest.flipUp(d, 1, "Chain Burst");
        CardInstance spark = d.hand("Triangle Ecstasy Spark", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, spark);
        d.settle();
        assertEquals(2700, d.atk(sisters));
        assertFalse(d.canUse(1, circle), "l'adversaire ne peut plus activer de Piège");
        d.activate(0, barrier);
        d.settle();
        assertEquals(8000, d.lp(0), "Chain Burst adverse annulé");
    }

    @Test
    void serialSpellCopiesTheNormalSpellBelow() {
        RealDuel d = new RealDuel();
        CardInstance pot = d.hand("Pot of Greed", 0);
        CardInstance serial = d.hand("Serial Spell", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, pot);
        for (int i = 0; i < 5 && d.offer(0, serial).isEmpty() && d.decision() instanceof PendingDecision.RespondWindow w; i++)
            d.ok(w.player(), new Action.Pass());
        d.activate(0, serial);
        d.settle();
        assertEquals(4, d.handSize(0), "main défaussée, puis 2 + 2 cartes piochées");
    }

    @Test
    void baitDollCopiedBySerialSpellIsShuffledOnlyOnce() {
        RealDuel d = new RealDuel();
        CardInstance doll = d.hand("Bait Doll", 0), serial = d.hand("Serial Spell", 0), set = d.setCard("Pot of Greed", 1);
        d.advanceTo(1, Phase.MAIN1);
        int total = d.e.state().allCards().size();
        d.activate(0, doll, set);
        for (int i = 0; i < 5 && d.offer(0, serial).isEmpty() && d.decision() instanceof PendingDecision.RespondWindow w; i++)
            d.ok(w.player(), new Action.Pass());
        d.activate(0, serial);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Bait Doll")).size());
        assertEquals(total, d.e.state().allCards().size());
    }

    @Test
    void harpiesHuntingGroundMakesTheSummonerDestroyASpellOrTrap() {
        RealDuel d = new RealDuel();
        CardInstance ground = d.hand("Harpies' Hunting Ground", 0);
        CardInstance circle = d.setCard("Pikeru's Circle of Enchantment", 1);
        CardInstance harpie = d.hand("Harpie Lady", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, ground);
        d.settle();
        d.ok(0, new Action.NormalSummon(harpie.uid, List.of()));
        d.toTrigger(ground);
        d.ok(0, new Action.Activate(ground.uid, "hunt", List.of(circle.uid)));     // ciblée à l'activation (EDOPro)
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, circle));
        assertEquals(1300 + 200, d.atk(harpie));
    }

    @Test
    void necklaceOfCommandDrawsWhenItsMonsterDiesInBattle() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance necklace = d.hand("Necklace of Command", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, necklace, elf);
        d.settle();
        d.toBattle(2);
        int hand = d.handSize(0);
        d.ok(1, new Action.DeclareAttack(skull.uid, elf.uid));
        PgdBatchDTest.fire(d, necklace, "necklace#draw");
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void fuhRinKaZanNeedsFourAttributesThenWipesTheOpponent() {
        RealDuel d = new RealDuel();
        CardInstance fuh = d.setCard("Fuh-Rin-Ka-Zan", 0);
        d.monster("Harpie Lady", 0);
        d.monster("Fox Fire", 0);
        d.monster("Beaver Warrior", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, fuh).isEmpty(), "pas encore de monstre EAU");
        d.monster("Nightmare Penguin", 0);
        d.activate(0, fuh, "fuh#monsters");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }
}
