package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot D (RGBT / DPCT09) : un test par carte. */
class RgbtDTest {
    private static final String CORE = "Iron Core of Koa'ki Meiru";

    /** Va jusqu'à la question d'entretien de la End Phase du tour courant. */
    private static PendingDecision.SelectCards upkeepQuestion(RealDuel d) {
        for (int i = 0; i < 60; i++) {
            var x = d.decision();
            if (x instanceof PendingDecision.SelectCards s) return s;
            if (x instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
        throw new AssertionError("pas de question d'entretien");
    }

    private static void option(RealDuel d, PendingDecision.SelectCards q, String key) {
        int i = q.optionKeys().indexOf("ygocraft.option.koaki_" + key);
        assertTrue(i >= 0, key + " absente de " + q.optionKeys());
        d.ok(q.player(), new Action.Select(List.of(i)));
        d.settle();
    }

    private static void endTurn(RealDuel d) { d.advanceTo(d.e.state().turnNumber() + 1, Phase.MAIN1); }

    @Test
    void upkeepSendsACoreRevealsOrDestroys() {
        String[][] cases = {{"Koa'ki Meiru Guardian", "Giant Soldier of Stone"}, {"Koa'ki Meiru Drago", "Blue-Eyes White Dragon"},
                {"Koa'ki Meiru Powerhand", "Trap Hole"}, {"Koa'ki Meiru Ice", "Messenger of Peace"},
                {"Koa'ki Meiru Doom", "Summoned Skull"}, {"Koa'ki Meiru War Arms", "Celtic Guardian"}};
        for (String[] c : cases) {
            RealDuel d = turn(1);
            CardInstance m = d.monster(c[0], 0), shown = d.hand(c[1], 0);
            option(d, upkeepQuestion(d), "reveal");
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, m), c[0] + " gardée en montrant " + c[1]);
            assertEquals(ZoneType.HAND, zone(d, shown));

            d = turn(1);
            m = d.monster(c[0], 0);
            CardInstance core = d.hand(CORE, 0);
            option(d, upkeepQuestion(d), "send");
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, m), c[0]);
            assertEquals(ZoneType.GRAVEYARD, zone(d, core));

            d = turn(1);
            m = d.monster(c[0], 0);
            d.hand("Sparks", 0);
            endTurn(d);
            assertEquals(ZoneType.GRAVEYARD, zone(d, m), c[0] + " : rien à payer, détruite");
        }
    }

    @Test
    void valafarUpkeepOnlyAcceptsACore() {
        RealDuel d = turn(1);
        CardInstance val = d.monster("Koa'ki Meiru Valafar", 0), core = d.hand(CORE, 0);
        option(d, upkeepQuestion(d), "send");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, val));
        assertEquals(ZoneType.GRAVEYARD, zone(d, core));
        d.hand("Summoned Skull", 0);
        endTurn(d);
        endTurn(d);
        endTurn(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, val), "rien à montrer : détruit");
    }

    @Test
    void upkeepMayBeDeclinedAndOnlyOnYourOwnEndPhase() {
        RealDuel d = turn(2);
        CardInstance m = d.monster("Koa'ki Meiru Guardian", 0);
        endTurn(d);                                                  // End Phase de l'adversaire : rien
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        d.hand(CORE, 0);
        option(d, upkeepQuestion(d), "destroy");
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }

    @Test
    void ironCoreComesBackInsteadOfDrawing() {
        RealDuel d = turn(2);
        CardInstance core = d.grave(CORE, 0);
        int hand = d.handSize(0), deck = d.e.state().player(0).deck().size();
        d.toTrigger(core);
        PgdBatchDTest.fire(d, core, "instead");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, core));
        assertEquals(deck, d.e.state().player(0).deck().size(), "pas de pioche");
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void ironCoreComesBackByDiscardingAKoakiAndKeepsTheDraw() {
        RealDuel d = turn(2);
        CardInstance core = d.grave(CORE, 0), koaki = d.hand("Koa'ki Meiru Doom", 0);
        int deck = d.e.state().player(0).deck().size();
        d.toTrigger(core);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        if (t.trigger().effectKey().equals("instead")) d.ok(0, new Action.Pass());
        PgdBatchDTest.fire(d, core, "discard");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, core));
        assertEquals(ZoneType.GRAVEYARD, zone(d, koaki));
        assertEquals(deck - 1, d.e.state().player(0).deck().size(), "la pioche a lieu");
    }

    @Test
    void guardianNegatesAMonsterEffectAndDestroysIt() {
        RealDuel d = turn(1);
        CardInstance soldier = d.monster("Cannon Soldier", 0), guardian = d.monster("Koa'ki Meiru Guardian", 1),
                fodder = d.monster("Beaver Warrior", 0);
        d.activate(0, soldier);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, fodder);
        d.activate(1, guardian);
        d.settle();
        assertEquals(8000, d.lp(1), "activation annulée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, soldier));
        assertEquals(ZoneType.GRAVEYARD, zone(d, guardian));
    }

    @Test
    void valafarUsesOneKoakiTributeAndPiercesAndResistsTraps() {
        RealDuel d = turn(3);
        CardInstance val = d.hand("Koa'ki Meiru Valafar", 0), plain = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(val.uid, List.of(plain.uid))).accepted(), "1 Sacrifice non Koa'ki refusé");
        CardInstance small = d.monster("Koa'ki Meiru Doom", 0);
        normal(d, 0, val, small);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, val));
        CardInstance wall = d.monster("Beaver Warrior", 1, DEF), trap = d.setCard("Mirror Force", 1);
        attack(d, now(d, val), wall);
        d.activate(1, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, val), "les Pièges ne le détruisent pas");
        assertEquals(8000 - (3000 - 1500), d.lp(1), "perce-défense");
    }

    @Test
    void powerhandNegatesTheLightMonsterItBattles() {
        RealDuel d = turn(3);
        CardInstance hand = d.monster("Koa'ki Meiru Powerhand", 0), mallow = d.monster("Marshmallon", 1);
        attack(d, hand, mallow);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mallow), "Marshmallon n'est plus indestructible");

        d = turn(3);
        CardInstance other = d.monster("Gemini Elf", 0);
        mallow = d.monster("Marshmallon", 1);
        attack(d, other, mallow);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mallow), "sans Powerhand");
    }

    @Test
    void dragoStopsLightAndDarkSpecialSummonsForBothPlayers() {
        RealDuel d = turn(1);
        d.monster("Koa'ki Meiru Drago", 1);
        CardInstance reborn = d.hand("Monster Reborn", 0), dark = d.grave("Summoned Skull", 0), light = d.grave("Mystical Elf", 1);
        assertFalse(d.canUse(0, reborn), "que du LUMIÈRE / TÉNÈBRES au Cimetière");
        CardInstance earth = d.grave("Giant Soldier of Stone", 0);
        var offer = d.offer(0, reborn).orElseThrow();
        assertTrue(offer.targetCandidates().contains(earth.uid));
        assertFalse(offer.targetCandidates().contains(dark.uid));
        assertFalse(offer.targetCandidates().contains(light.uid));
    }

    @Test
    void iceDestroysASpecialSummonedMonsterByDiscardingACard() {
        RealDuel d = turn(1);
        CardInstance ice = d.monster("Koa'ki Meiru Ice", 0), normal = d.monster("Beaver Warrior", 1);
        d.hand("Sparks", 0);
        assertFalse(d.canUse(0, ice), "aucun monstre Invoqué Spécialement");
        CardInstance dead = d.grave("Summoned Skull", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, dead);
        d.settle();
        CardInstance card = d.hand("Sparks", 0);
        d.activate(0, ice, now(d, dead));
        pick(d, card);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
        assertEquals(ZoneType.GRAVEYARD, zone(d, card));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, normal));
    }

    @Test
    void doomNegatesLightAndDarkEffectsInTheMainPhaseOnly() {
        RealDuel d = turn(1);
        d.monster("Koa'ki Meiru Doom", 1);
        CardInstance soldier = d.monster("Cannon Soldier", 0), fodder = d.monster("Beaver Warrior", 0);
        d.activate(0, soldier);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, fodder);
        d.settle();
        assertEquals(8000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder), "le coût est payé");

        d = turn(1);
        d.monster("Koa'ki Meiru Doom", 1);
        CardInstance sent = d.monster("Sangan", 0), cannon = d.monster("Cannon Soldier", 0);
        int before = d.handSize(0);
        d.activate(0, cannon);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, sent);
        d.settle();
        assertEquals(before, d.handSize(0), "Sangan (Cimetière, TÉNÈBRES) : recherche annulée");

        d = turn(3);
        d.monster("Koa'ki Meiru Doom", 1);
        CardInstance sangan = d.monster("Sangan", 0), elf = d.monster("Gemini Elf", 1);
        int hand = d.handSize(0);
        attack(d, sangan, elf);
        d.settle();
        assertEquals(hand + 1, d.handSize(0), "Battle Phase : pas annulé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, sangan));
    }

    @Test
    void immediateDisposalSendsACoreFromTheDeck() {
        RealDuel d = turn(1);
        CardInstance spell = d.hand("Iron Core Immediate Disposal", 0);
        assertFalse(d.canUse(0, spell), "pas de Noyau dans le Deck");
        CardInstance core = d.deck(CORE, 0);
        d.activate(0, spell);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, core));
    }

    @Test
    void warArmsEquipsWarriorsGainsHalfTheirAtkAndLosesThemInsteadOfDying() {
        RealDuel d = turn(3);
        CardInstance arms = d.monster("Koa'ki Meiru War Arms", 0), axe = d.grave("Axe Raider", 0), kid = d.grave("Kagemusha of the Blue Flame", 0);
        assertFalse(d.offer(0, arms).orElseThrow().targetCandidates().contains(axe.uid), "Niveau 4 refusé");
        d.activate(0, arms, kid);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, kid));
        assertEquals(1400 + 800 / 2, d.atk(arms));
        assertFalse(d.canUse(0, arms), "une fois par tour");
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, arms, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, arms));
        assertEquals(ZoneType.GRAVEYARD, zone(d, kid));
        assertEquals(1400, d.atk(arms));
    }

    @Test
    void psychicBorgBoostsTwiceATurn() {
        RealDuel d = turn(1);
        CardInstance borg = d.monster("Reinforced Human Psychic Borg", 0);
        CardInstance a = d.grave("Krebons", 0), b = d.grave("Psychic Snail", 0), c = d.grave("Mind Master", 0);
        for (CardInstance x : List.of(a, b)) {
            d.activate(0, borg);
            pick(d, x);
            d.settle();
            assertEquals(ZoneType.BANISHED, zone(d, x));
        }
        assertEquals(2500, d.atk(borg));
        assertFalse(d.canUse(0, borg), "deux fois par tour");
        endTurn(d);
        endTurn(d);
        assertEquals(2500, d.atk(borg), "gain permanent");
        assertTrue(d.canUse(0, borg));
        assertNotNull(c);
    }

    @Test
    void masterGigDestroysAsManyAsYourPsychics() {
        RealDuel d = turn(1);
        CardInstance gig = d.monster("Master Gig", 0);
        d.monster("Krebons", 0);
        CardInstance x = d.monster("Beaver Warrior", 1), y = d.monster("Sangan", 1), z = d.monster("Mystical Elf", 1);
        d.activate(0, gig);
        pick(d, x, z);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        assertEquals(ZoneType.GRAVEYARD, zone(d, z));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, y));
        assertFalse(d.canUse(0, gig), "une fois par tour");
    }

    @Test
    void alienDogFollowsAnAlienNormalSummonAndPlacesTwoCounters() {
        RealDuel d = turn(1);
        CardInstance dog = d.hand("Alien Dog", 0), shock = d.hand("Alien Shocktrooper", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        normal(d, 0, shock);
        fire(d, dog);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dog));
        assertEquals(2, CrmsDTest.marks(d, foe), "2 Compteurs A");
    }

    @Test
    void psychicPathRecoversBanishedPsychics() {
        RealDuel d = turn(1);
        CardInstance path = d.hand("Psychic Path", 0), a = d.grave("Krebons", 0), b = d.grave("Mind Master", 0);
        assertFalse(d.canUse(0, path), "au Cimetière, pas bannis");
        d.e.state().moveCard(a, ZoneType.BANISHED, 0, -1);
        d.e.state().moveCard(b, ZoneType.BANISHED, 0, -1);
        d.activate(0, path, now(d, a), now(d, b));
        d.settle();
        assertEquals(7200, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    @Test
    void mojaReturnsALevel4BeastWhenDestroyedByBattle() {
        RealDuel d = turn(3);
        CardInstance moja = d.monster("Moja", 1), beast = d.grave("Mad Dog of Darkness", 1), foe = d.monster("Gemini Elf", 0);
        attack(d, foe, moja);
        fire(d, moja, beast);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, beast));
    }
}
