package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PtdnTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/** PTDN, lot C : les Magies. */
class PtdnBatchCTest {

    static CardInstance extra(RealDuel d, String name, int p) {
        return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK);
    }

    @Test
    void rainbowVeilNegatesTheOpponentsBattler() {
        RealDuel d = main();
        CardInstance mine = d.monster("Dark Horus", 0), v = d.hand("Rainbow Veil", 0);
        d.activate(0, v, mine);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance foe = def(d, "Castle Gate", 1);
        d.toBattle(3);
        attack(d, 0, mine, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "effet annulé : Castle Gate n'est plus indestructible");
    }

    @Test
    void superPolymerizationUsesBothFieldsAndCannotBeAnswered() {
        RealDuel d = main();
        CardInstance avian = d.monster("Elemental HERO Avian", 0), burst = d.monster("Elemental HERO Burstinatrix", 1);
        CardInstance fusion = extra(d, "Elemental HERO Flame Wingman", 0), card = d.hand("Mystical Elf", 0);
        d.setCard("Solemn Judgment", 1);
        d.activate(0, d.hand("Super Polymerization", 0));
        pick(d, card);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        assertEquals(ZoneType.GRAVEYARD, zone(d, burst));
        assertEquals(ZoneType.GRAVEYARD, zone(d, avian));
    }

    @Test
    void viciousClawComesBackAndDestroysAnotherMonster() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Mystical Elf", 0), claw = d.hand("Vicious Claw", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, claw, mine);
        d.settle();
        CardInstance foe = d.monster("Dark Horus", 1), other = d.monster("Mystical Elf", 1);
        d.toBattle(2);
        attack(d, 1, foe, mine);
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        pick(d, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.HAND, zone(d, claw));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(7400, d.lp(1));
        assertNotNull(d.onField(1, "Evil Token"));
    }

    @Test
    void instantNeoSpaceBringsNeosWhenTheFusionLeaves() {
        RealDuel d = main();
        CardInstance f = d.monster("Elemental HERO Flare Neos", 0), neos = d.deck("Elemental HERO Neos", 0);
        d.activate(0, d.hand("Instant Neo Space", 0), f);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f), "pas obligé de retourner dans l'Extra Deck");
        d.activate(1, d.hand("Fissure", 1));
        d.passAll();
        d.toTrigger(d.e.state().player(0).graveyard().stream().filter(c -> c.data.name().equals("Instant Neo Space")).findFirst().orElseThrow());
        PendingDecision.PlaceTrigger t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, neos));
    }

    @Test
    void mirageTubeInflicts1000WhenAttacked() {
        RealDuel d = new RealDuel();
        CardInstance tube = d.setCard("Mirage Tube", 0), mine = d.monster("Mystical Elf", 0), foe = d.monster("Dark Horus", 1);
        d.toBattle(2);
        attack(d, 1, foe, mine);
        d.untilOffered(0, tube);
        d.activate(0, tube);
        d.settle();
        assertEquals(7000, d.lp(1));
    }

    @Test
    void spellChronicleCountsThenGivesBackAndCharges() {
        RealDuel d = main();
        CardInstance chronicle = d.hand("Spell Chronicle", 0), junk = d.hand("Mystical Elf", 0);
        java.util.List<CardInstance> spells = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) spells.add(d.deck("Pot of Greed", 0));
        d.activate(0, chronicle);
        d.passAll();
        pick(d, spells.toArray(CardInstance[]::new));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, junk));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.settle();
        d.activate(1, d.hand("Pot of Greed", 1));
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        int before = d.handSize(0);
        d.activate(0, get(d, chronicle), "recover");
        d.settle();
        assertEquals(before + 1, d.handSize(0));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), get(d, chronicle));
        d.settle();
        assertEquals(8000 - 4 * 500, d.lp(0));
    }

    @Test
    void dimensionExplosionReturnsAFusionAndRevivesBanished() {
        RealDuel d = main();
        CardInstance f = d.monster("Elemental HERO Flame Wingman", 0), gone = d.grave("Dark Horus", 0);
        d.e.state().moveCard(gone, ZoneType.BANISHED, 0, -1);
        d.activate(0, d.hand("Dimension Explosion", 0));
        d.passAll();
        pick(d, f);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, f));
    }

    @Test
    void cyberneticZoneDoublesThenDestroys() {
        RealDuel d = main();
        CardInstance f = d.monster("Cyber Twin Dragon", 0);
        d.activate(0, d.hand("Cybernetic Zone", 0), f);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, f));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
        assertEquals(5600, d.atk(f));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, f));
    }

    @Test
    void beginningOfTheEndDrawsThree() {
        RealDuel d = main();
        java.util.List<CardInstance> g = new java.util.ArrayList<>();
        for (int i = 0; i < 7; i++) g.add(d.grave("Dark Crusader", 0));
        CardInstance s = d.hand("The Beginning of the End", 0);
        int before = d.handSize(0);
        d.activate(0, s);
        pick(d, g.subList(0, 5).toArray(CardInstance[]::new));
        d.settle();
        assertEquals(before - 1 + 3, d.handSize(0));
    }

    @Test
    void darkEruptionRecoversAWeakDark() {
        RealDuel d = main();
        CardInstance weak = d.grave("Armageddon Knight", 0), strong = d.grave("Dark Horus", 0), s = d.hand("Dark Eruption", 0);
        assertFalse(d.offer(0, s).orElseThrow().targetCandidates().contains(strong.uid));
        d.activate(0, s, weak);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, weak));
    }

    @Test
    void firesOfDoomsdayTokensOnlyFeedDarkTributes() {
        RealDuel d = main();
        d.activate(0, d.hand("Fires of Doomsday", 0));
        d.settle();
        CardInstance token = d.onField(0, "Doomsday Token"), elf = d.hand("Mystical Elf", 0);
        assertNotNull(token);
        assertFalse(d.submit(0, new Action.NormalSummon(elf.uid, List.of())).accepted(), "pas d'autre Invocation");
        d.advanceTo(3, Phase.MAIN1);
        CardInstance skull = d.hand("Summoned Skull", 0), horus = d.hand("Gaia The Fierce Knight", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(horus.uid, List.of(token.uid))).accepted(), "TERRE : Jeton refusé");
        normal(d, skull, token);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
    }

    @Test
    void chainSummoningGivesThreeNormalSummons() {
        RealDuel d = main();
        CardInstance chain = d.hand("Chain Summoning", 0);
        CardInstance a = d.hand("Mystical Elf", 0), b = d.hand("Mystical Elf", 0), c = d.hand("Mystical Elf", 0);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.ok(1, new Action.Pass());
        d.activate(0, d.setCard("Jar of Greed", 0));
        d.ok(1, new Action.Pass());
        d.activate(0, chain);
        d.settle();
        normal(d, a);
        d.settle();
        normal(d, b);
        d.settle();
        normal(d, c);
        d.settle();
        assertEquals(3, d.e.state().player(0).monsters().size());
    }

    @Test
    void acidicDownpourWeakensEarth() {
        RealDuel d = main();
        CardInstance g = d.monster("Gaia The Fierce Knight", 0);
        d.activate(0, d.hand("Acidic Downpour", 0));
        d.settle();
        assertEquals(1800, d.atk(g));
    }

    @Test
    void sixSamuraiUnitedDrawsPerCounter() {
        RealDuel d = main();
        CardInstance u = d.hand("Six Samurai United", 0), s = d.hand("The Six Samurai - Zanji", 0);
        d.activate(0, u);
        d.settle();
        normal(d, s);
        d.settle();
        int before = d.handSize(0);
        d.activate(0, get(d, u), "united");
        d.settle();
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void archfiendShieldProtectsThenReturnsWhenShuffled() {
        RealDuel d = main();
        CardInstance g = d.monster("Gladiator Beast Andal", 0), shield = d.hand("Gladiator Beast's Battle Archfiend Shield", 0);
        d.activate(0, shield, g);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(ZoneType.GRAVEYARD, zone(d, shield));
    }

    @Test
    void provingGroundSearches() {
        RealDuel d = main();
        CardInstance card = d.deck("Gladiator Beast Andal", 0);
        d.activate(0, d.hand("Gladiator Proving Ground", 0));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, card));
    }

    @Test
    void darkWorldGrimoireRevivesAHandLimitDiscard() {
        RealDuel d = main();
        CardInstance book = d.hand("Dark World Grimoire", 0);
        d.activate(0, book);
        d.settle();
        for (int i = 0; i < 7; i++) d.hand("Mystical Elf", 0);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.DiscardExcess); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else d.settleOneForTest();
        }
        PendingDecision.DiscardExcess x = (PendingDecision.DiscardExcess) d.decision();
        d.ok(0, new Action.Discard(x.handUids().subList(0, x.count())));
        d.toTrigger(get(d, book));
        PendingDecision.PlaceTrigger t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), t.trigger().targetCandidates().subList(0, 1)));
        d.settle();
        assertFalse(d.e.state().player(0).monsters().isEmpty());
    }

    @Test
    void allureOfDarknessDrawsTwoAndBanishesADark() {
        RealDuel d = main();
        CardInstance dark = d.hand("Dark Horus", 0), s = d.hand("Allure of Darkness", 0);
        int before = d.handSize(0);
        d.activate(0, s);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, dark);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dark));
        assertEquals(before - 1 + 2 - 1, d.handSize(0));
    }
}
