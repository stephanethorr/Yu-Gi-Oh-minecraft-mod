package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.SearchEffects;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Anciens « écarts restants » de CARD_FIDELITY (lot SHSP) : questions après une modification, recherches, redirections. */
class EcartsShspTest {

    /** Hero Blast du joueur 1 : rend Elemental HERO Neos à sa main PUIS détruit la victime (question après modification). */
    private static PendingDecision.SelectCards blast(RealDuel d, CardInstance victim) {
        CardInstance neos = d.grave("Elemental HERO Neos", 1), blast = d.setCard("Hero Blast", 1);
        d.activate(1, blast, neos);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards q && q.player() == 1) d.ok(1, new Action.Select(List.of(victim.uid)));
        assertEquals(ZoneType.HAND, zone(d, neos), "le duel a déjà changé quand la question arrive");
        return (PendingDecision.SelectCards) d.decision();
    }

    @Test void archfiendGiantMayDeclineAfterAChange() {
        RealDuel d = start(2);
        CardInstance giant = d.monster("Archfiend Giant", 0);
        var q = blast(d, giant);
        assertEquals(0, q.player());
        assertEquals("ygocraft.select.pay_500_instead", q.promptKey());
        assertFalse(d.submit(0, new Action.Pass()).accepted(), "seule la réponse est acceptée");
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, giant));
        assertEquals(8000, d.lp(0));
    }

    @Test void archfiendGiantMayPayAfterAChange() {
        RealDuel d = start(2);
        CardInstance giant = d.monster("Archfiend Giant", 0);
        blast(d, giant);
        d.ok(0, new Action.Select(List.of(giant.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, giant));
        assertEquals(7500, d.lp(0));
    }

    @Test void pumprincessAsksAfterAChange() {
        for (boolean yes : new boolean[]{true, false}) {
            RealDuel d = start(2);
            CardInstance p = d.monster("Pumprincess the Princess of Ghosts", 0);
            var q = blast(d, p);
            assertEquals("ygocraft.select.place_as_spell", q.promptKey());
            d.ok(0, new Action.Select(yes ? List.of(p.uid) : List.of()));
            d.settle();
            assertEquals(yes ? ZoneType.SPELL_TRAP_ZONE : ZoneType.GRAVEYARD, zone(d, p));
        }
    }

    @Test void leadYokeAsksAfterAChange() {
        RealDuel d = start(2);
        CardInstance yoke = xyz(d, "Battlin' Boxer Lead Yoke", 0, "Battlin' Boxer Switchitter", "Battlin' Boxer Sparrer");
        var q = blast(d, yoke);
        assertEquals(0, q.player());
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, yoke), "le joueur peut refuser de détacher");
    }

    @Test void yorishiroAsksAfterAChange() {
        RealDuel d = start(3);
        CardInstance trap = d.setCard("Sinister Yorishiro", 0), skull = d.hand("Summoned Skull", 0);
        trap.setFaceUp(true);
        normal(d, 0, skull);
        d.passAll();
        d.advanceTo(4, Phase.MAIN1);
        var q = blast(d, skull);
        assertEquals(0, q.player());
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
    }

    @Test void searchersCannotBeActivatedUnderMistakeButNotFromTheGraveyard() {
        RealDuel d = start(3);
        CardInstance army = d.hand("Reinforcement of the Army", 0);
        d.deck("Celtic Guardian", 0);
        assertTrue(d.canUse(0, army));
        CardInstance mistake = d.setCard("Mistake", 1);
        mistake.setFaceUp(true);
        assertFalse(d.canUse(0, army));
        CardInstance emblem = d.hand("Emblem of Dragon Destroyer", 0);
        d.deck("Buster Blader", 0);
        assertFalse(d.canUse(0, emblem), "Deck ou Cimetière : rien au Cimetière");
        CardInstance buried = d.grave("Buster Blader", 0);
        d.activate(0, emblem);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, buried), "seul le Cimetière est proposé");
    }

    @Test void everyDeclaredSearchKeyExistsInItsScript() {
        SearchEffects.KEYS.forEach((id, keys) -> keys.forEach(key -> assertTrue(
                RealDuel.scripts().effectsOf(id).stream().anyMatch(e -> e.key().equals(key)), id + " " + key)));
    }

    @Test void lanternAnswersAnAttackRedirectedToAGhostrick() {
        RealDuel d = start(2);
        CardInstance lantern = d.hand("Ghostrick Lantern", 0), ghost = d.monster("Ghostrick Stein", 0),
                beaver = d.monster("Beaver Warrior", 0), foe = d.monster("Summoned Skull", 1), shift = d.setCard("Shift", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, beaver.uid));
        assertFalse(d.canUse(0, lantern));
        d.activate(0, shift, ghost);
        d.passAll();
        fire(d, lantern);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lantern));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ghost), "attaque annulée");
    }

    @Test void vividKnightsReturnGoesToTheGraveyardWithoutAFreeZone() {
        RealDuel d = start(4);
        CardInstance y = d.monster("Bujin Yamato", 0), big = d.monster("Blue-Eyes White Dragon", 1), v = d.hand("Vivid Knight", 0);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(big.uid, y.uid));
        fire(d, v);
        d.settle();
        for (int i = 0; i < 4; i++) d.monster("Mystical Elf", 0);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
    }

    @Test void onlyControlOneIsPerPlayer() {
        RealDuel d = start(3);
        d.monster("Bujin Yamato", 1);
        CardInstance mine = d.hand("Bujin Yamato", 0);
        normal(d, 0, mine);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "celui de l'adversaire ne compte pas");
        CardInstance second = d.hand("Bujin Yamato", 0);
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(second.uid, List.of())).accepted());
    }

    private static RealDuel start(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static ZoneType zone(RealDuel d, CardInstance c) { return TdgsKit.zone(d, c); }
    private static void normal(RealDuel d, int p, CardInstance c, CardInstance... tributes) { TdgsKit.normal(d, p, c, tributes); }
    private static void fire(RealDuel d, CardInstance c) { TdgsKit.fire(d, c); }

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        for (String u : units) d.e.state().moveCard(d.grave(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    @Test void aBotHoldingThePiecesSummonsNaturiaExterio() {
        RealDuel d = start(3);
        d.monster("Naturia Beast", 0);
        d.monster("Naturia Barkion", 0);
        d.hand("Polymerization", 0);
        CardInstance ex = d.e.state().createCard(RealDuel.card("Naturia Exterio"), 0, ZoneType.EXTRA_DECK);
        var bot = new com.ygocraft.core.duel.DuelBot(com.ygocraft.core.duel.BotDifficulty.EXPERT, 1L);
        for (int i = 0; i < 12 && zone(d, ex) != ZoneType.MONSTER_ZONE; i++) {
            int seat = d.decision() instanceof PendingDecision.RespondWindow w ? w.player()
                    : d.decision() instanceof PendingDecision.SelectCards q ? q.player() : 0;
            d.ok(seat, seat == 0 ? bot.choose(d.e, 0) : new Action.Pass());
        }
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ex));
    }

    @Test void ultimateOfferingAsksAgainWhenTheChosenMonsterIsGone() {
        RealDuel d = start(3);
        CardInstance offer = d.setCard("Ultimate Offering", 0), a = d.hand("Kuriboh", 0), b = d.hand("Mystical Elf", 0);
        offer.setFaceUp(true);
        d.activate(0, offer);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        d.e.state().moveCard(a, ZoneType.GRAVEYARD, 0, -1);      // le duel change entre la question et la réponse
        d.ok(0, new Action.Select(List.of(a.uid)));
        var again = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(b.uid), again.candidates());
        assertNotEquals(q.candidates(), again.candidates());
        d.ok(0, new Action.Select(List.of(b.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }
}
