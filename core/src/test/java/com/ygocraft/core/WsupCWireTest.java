package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** World Superstars, lot C : chaque effet joué depuis le client (protocole réseau, invites et vues). */
class WsupCWireTest {

    private static CardInstance scale(Bp01WireKit k, String name, int p, int zone) {
        CardInstance c = k.hand(name, p);
        k.w.engine.state().moveCard(c, ZoneType.SPELL_TRAP_ZONE, p, zone);
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    private static List<String> keys(Bp01WireKit k, int p, CardInstance c) {
        DuelPrompt q = k.w.prompt[p];
        return q.kind() == PromptKind.WAIT ? List.of() : q.activatable().stream().filter(a -> a.uid() == c.uid).map(ActivatableEffect::effectKey).toList();
    }

    @Test void elephammerNoTributeSummonAndAttackTrigger() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance e = k.hand("Performapal Elephammer", 0);
        k.mon("Performapal Hip Hippo", 0); k.mon("Performapal Friendonkey", 0);
        CardInstance ox = k.mon("Battle Ox", 1), mf = k.set("Mirror Force", 1);
        k.sync();
        k.normal(e);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(e));
        k.battle(3);
        k.attack(e, ox);
        k.trigger(0, e);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(mf));
    }

    @Test void bowhopperShowsTwoButtonsAndHighlightsOnlyOtherPals() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance bow = k.mon("Performapal Bowhopper", 0), a = k.mon("Performapal Hip Hippo", 0);
        CardInstance dead = k.grave("Performapal Friendonkey", 0), junk = k.grave("Battle Ox", 0);
        k.sync();
        assertEquals(List.of("bow_burn", "bow_recover"), keys(k, 0, bow).stream().sorted().toList());
        ActivatableEffect rec = k.w.prompt[0].activatable().stream().filter(x -> x.effectKey().equals("bow_recover")).findFirst().orElseThrow();
        assertTrue(rec.targetCandidates().contains(dead.uid));
        assertFalse(rec.targetCandidates().contains(junk.uid));
        k.act(0, bow, "bow_recover", dead);
        k.pick(0, a);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(dead));
    }

    @Test void lizardrawScaleButtonAndDrawTrigger() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance liz = scale(k, "Performapal Lizardraw", 0, PlayerState.PENDULUM_LEFT);
        k.sync();
        assertTrue(keys(k, 0, liz).isEmpty());
        scale(k, "Performapal Trampolynx", 0, PlayerState.PENDULUM_RIGHT);
        k.sync();
        assertEquals(List.of("pend_lizard"), keys(k, 0, liz));
        k.act(0, liz);
        k.done();
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, k.zone(liz));
    }

    @Test void springooseIsOfferedFromTheGraveyard() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance goose = k.grave("Performapal Springoose", 0);
        CardInstance a = scale(k, "Performapal Lizardraw", 0, PlayerState.PENDULUM_LEFT);
        CardInstance b = scale(k, "Performapal Trampolynx", 0, PlayerState.PENDULUM_RIGHT);
        k.sync();
        assertEquals(List.of("grave_goose"), keys(k, 0, goose));
        assertTrue(k.highlighted(0, goose).containsAll(List.of(a.uid, b.uid)));
        k.act(0, goose, a, b);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(goose));
        assertEquals(ZoneType.HAND, k.zone(a));
    }

    @Test void warajiShowsTheProcedureMarker() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance w = k.hand("Superheavy Samurai Big Waraji", 0);
        k.sync();
        assertTrue(k.procedure(0, w));
        k.send(0, new Action.ProcedureSummon(w.uid, List.of(), Action.ANY_ZONE));
        if (k.w.prompt[0].kind() == PromptKind.SELECT) k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(w));
    }

    @Test void gigaglovesGraveEffectIsOfferedOnADirectAttack() {
        Bp01WireKit k = Bp01WireKit.turn(4);
        CardInstance g = k.grave("Superheavy Samurai Gigagloves", 0);
        CardInstance ox = k.mon("Battle Ox", 1);
        k.top("Superheavy Samurai Swordsman", 0);
        k.sync();
        k.battle(4);
        k.attack(ox, null);
        k.trigger(0, g);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(g));
        assertEquals(0, k.atk(ox));
    }

    @Test void battleballTargetsAndSummonsTheSynchro() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance ball = k.mon("Superheavy Samurai Battleball", 0);
        CardInstance dragon = k.mon("Stardust Dragon", 1), ox = k.mon("Battle Ox", 1);
        CardInstance w = k.extra("Superheavy Samurai Warlord Susanowo", 0);
        k.sync();
        assertEquals(List.of(dragon.uid), k.highlighted(0, ball));
        k.act(0, ball, dragon);
        k.pass();
        if (k.w.prompt[0].kind() == PromptKind.SELECT && !k.w.prompt[0].activatable().getFirst().effectKey().startsWith("opt:")) k.pick(0, w);
        if (k.pass().kind() == PromptKind.SELECT) k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(w));
    }

    @Test void gauntletFromHandThenFromFieldAndInTheDamageStep() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance s = k.mon("Superheavy Samurai Swordsman", 0);
        CardInstance g = k.hand("Superheavy Samurai Soulbuster Gauntlet", 0), g2 = k.mon("Superheavy Samurai Soulbuster Gauntlet", 0);
        k.sync();
        assertEquals(List.of("equip_hand"), keys(k, 0, g));
        assertEquals(List.of("equip_field"), keys(k, 0, g2));
        assertEquals(List.of(s.uid), k.highlighted(0, g2).stream().filter(u -> u == s.uid).toList());
        k.act(0, g2, s);
        k.done();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, k.zone(g2));

        Bp01WireKit d = Bp01WireKit.turn(4);
        CardInstance wall = d.mon("Superheavy Samurai Swordsman", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance h = d.hand("Superheavy Samurai Soulbuster Gauntlet", 0), blue = d.mon("Blue-Eyes White Dragon", 1);
        d.sync();
        d.battle(4);
        d.attack(blue, wall);
        for (int i = 0; i < 20 && !d.offered(0, h, "gauntlet_double"); i++) d.send(d.w.acting(), new Action.Pass());
        d.act(0, h, "gauntlet_double");
        d.done();
        assertEquals(ZoneType.GRAVEYARD, d.zone(h));
        assertEquals(ZoneType.MONSTER_ZONE, d.zone(wall));
    }

    @Test void recastingAsksWhichPalsToShuffle() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance r = k.hand("Performapal Recasting", 0), a = k.hand("Performapal Hip Hippo", 0);
        k.sync();
        k.act(0, r);
        k.pick(0, a);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(r));
    }

    @Test void pinchHelperOffersBothEffectsAtTheRightMoment() {
        Bp01WireKit k = Bp01WireKit.turn(4);
        CardInstance t = k.face("Performapal Pinch Helper", 0), pal = k.deck("Performapal Hip Hippo", 0);
        CardInstance ox = k.mon("Battle Ox", 1);
        k.sync();
        k.battle(4);
        k.attack(ox, null);
        k.trigger(0, t);
        k.pick(0, pal);
        if (k.pass().kind() == PromptKind.SELECT) k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(pal));

        Bp01WireKit d = Bp01WireKit.turn(4);
        CardInstance t2 = d.face("Performapal Pinch Helper", 0), small = d.mon("Performapal Hip Hippo", 0);
        CardInstance big = d.mon("Battle Ox", 1);
        d.sync();
        d.battle(4);
        d.attack(big, small);
        d.trigger(0, t2);
        d.done();
        assertEquals(8000, d.lp(0));
    }

    @Test void thunderhinoAsksBeforeBanishingItselfFromTheGraveyard() {
        Bp01WireKit k = Bp01WireKit.turn(4);
        CardInstance rhino = k.grave("Performapal Thunderhino", 0), pal = k.mon("Performapal Hip Hippo", 0);
        CardInstance rai = k.hand("Raigeki", 1);
        k.sync();
        k.act(1, rai);
        k.pick(0, rhino);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(pal));
        assertEquals(ZoneType.BANISHED, k.zone(rhino));
    }

    @Test void pendragonFromHandThenItsButtonOnTheField() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance p = k.hand("D/D/D Dragon King Pendragon", 0), dr = k.hand("Blue-Eyes White Dragon", 0), f = k.mon("Summoned Skull", 0);
        CardInstance spare = k.hand("Battle Ox", 0), mf = k.set("Mirror Force", 1);
        k.sync();
        assertEquals(List.of("pendragon_summon"), keys(k, 0, p));
        k.act(0, p);
        k.pick(0, dr, f);
        if (k.pass().kind() == PromptKind.SELECT) k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(p));
        assertEquals(List.of("pendragon_rage"), keys(k, 0, p));
        k.act(0, p);
        k.pick(0, spare);
        k.pick(0, mf);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(mf));
    }

    @Test void saberFromHandWithItsCostAndTheBattleTrigger() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance s = k.hand("Odd-Eyes Saber Dragon", 0), light = k.mon("Blue-Eyes White Dragon", 0), odd = k.hand("Odd-Eyes Dragon", 0);
        k.sync();
        assertEquals(List.of("saber_summon"), keys(k, 0, s));
        k.act(0, s);
        k.pick(0, light);
        k.pick(0, odd);
        if (k.pass().kind() == PromptKind.SELECT) k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(s));
        CardInstance ox = k.mon("Battle Ox", 1), elf = k.mon("Gemini Elf", 1);
        k.sync();
        k.battle(3);
        k.attack(s, ox);
        k.trigger(0, s);
        k.pick(0, elf);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(elf));
    }

    @Test void keyDjinnTargetsTheGraveyardAndOffersItsButton() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance melo = k.grave("Melomelody the Brass Djinn", 0);
        melo.markProperlySummoned();
        CardInstance h = k.hand("Battle Ox", 0);
        CardInstance key = k.extra("Humhumming the Key Djinn", 0), a = k.mon("Sangan", 0), b = k.mon("Sangan", 0);
        k.sync();
        k.send(0, new Action.ProcedureSummon(key.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        while (k.pass().kind() == PromptKind.SELECT) k.send(0, new Action.Select(List.of(k.w.prompt[0].activatable().getFirst().uid())));
        k.trigger(0, key, melo);
        if (k.pass().kind() == PromptKind.SELECT) k.option(0, 0);
        k.pick(0, h);
        k.done();
        assertEquals(ZoneType.OVERLAY, k.zone(h));
        assertEquals(List.of("key_direct"), keys(k, 0, key));
    }

    @Test void puddingTriggerHighlightsMyScales() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance p = k.mon("Putrid Pudding Body Buddies", 0), sc = scale(k, "Performapal Lizardraw", 0, PlayerState.PENDULUM_LEFT);
        k.sync();
        k.send(0, new Action.NextPhase());
        for (int i = 0; i < 10 && k.w.prompt[0].kind() != PromptKind.TRIGGER; i++)
            k.send(k.w.acting(), k.w.prompt[k.w.acting()].kind() == PromptKind.OPEN ? new Action.NextPhase() : new Action.Pass());
        assertEquals(List.of(sc.uid), k.highlighted(0, p));
        k.act(0, p, sc);
        k.done();
        assertEquals(1, k.now(p).controller());
    }

    @Test void multipleDestructionAsksEachPlayerToOrderTheirHand() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance m = k.set("Multiple Destruction", 0);
        for (int i = 0; i < 3; i++) { k.hand("Battle Ox", 0); k.hand("Gemini Elf", 1); }
        for (int i = 0; i < 6; i++) { k.deck("Battle Ox", 0); k.deck("Gemini Elf", 1); }
        k.sync();
        k.act(0, m);
        for (int seat = 0; seat < 2; seat++) {
            k.pass();
            DuelPrompt q = k.question(seat);
            k.send(seat, new Action.Select(q.activatable().stream().map(ActivatableEffect::uid).toList()));
        }
        k.done();
        assertEquals(8000 - 6 * 300, k.lp(0));
    }

    @Test void loseOneTurnOffersToAlsoTurnTheJustSummonedMonsterDown() {
        Bp01WireKit k = Bp01WireKit.turn(4);
        CardInstance t = k.set("Lose 1 Turn", 0), c = k.hand("Cyber Dragon", 1);
        k.mon("Battle Ox", 0);
        k.sync();
        k.send(1, new Action.ProcedureSummon(c.uid, List.of(), Action.ANY_ZONE));
        if (k.w.prompt[1].kind() == PromptKind.SELECT) k.option(1, 0);
        for (int i = 0; i < 10 && !k.offered(0, t, "activate_down"); i++) k.send(k.w.acting(), new Action.Pass());
        assertEquals(List.of(c.uid), k.w.prompt[0].activatable().stream()
                .filter(a -> a.effectKey().equals("activate_down")).findFirst().orElseThrow().targetCandidates());
        k.act(0, t, "activate_down", c);
        k.done();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, k.now(c).position());
    }

    @Test void loseOneTurnAlreadyFaceUpFiresByItself() {
        Bp01WireKit k = Bp01WireKit.turn(4);
        k.face("Lose 1 Turn", 0);
        CardInstance c = k.hand("Cyber Dragon", 1);
        k.mon("Battle Ox", 0);
        k.sync();
        k.send(1, new Action.ProcedureSummon(c.uid, List.of(), Action.ANY_ZONE));
        if (k.w.prompt[1].kind() == PromptKind.SELECT) k.option(1, 0);
        k.done();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, k.now(c).position());
    }

    @Test void arrowsOfferedOnlyAtTheStartOfTheBattlePhase() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance a = k.set("Anti-Magic Arrows", 0);
        k.mon("Battle Ox", 0);
        k.sync();
        assertFalse(k.offered(0, a));
        k.send(0, new Action.NextPhase());
        assertTrue(k.offered(0, a));
        k.act(0, a);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(a));
    }

    @Test void doomdogSearchAndHumptyButtons() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance dog = k.mon("Doomdog Octhros", 0), big = k.deck("Belial - Marquis of Darkness", 0);
        CardInstance humpty = k.mon("Humpty Grumpty", 0), hole = k.hand("Dark Hole", 0);
        k.sync();
        assertEquals(List.of("set"), keys(k, 0, humpty));
        k.act(0, hole);
        k.pass();
        if (k.w.prompt[0].kind() == PromptKind.TRIGGER) k.act(0, dog);
        k.pass();
        if (k.w.prompt[0].kind() == PromptKind.SELECT) k.pick(0, big);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(big));
    }

    @Test void loseOneTurnTargetsBothMonstersOfAPendulumSummon() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        k.face("Lose 1 Turn", 1);
        scale(k, "Stargazer Magician", 0, PlayerState.PENDULUM_LEFT);
        scale(k, "Timegazer Magician", 0, PlayerState.PENDULUM_RIGHT);
        CardInstance a = k.hand("Performapal Lizardraw", 0), b = k.hand("Performapal Lizardraw", 0);
        k.sync();
        k.send(0, new Action.PendulumSummon(List.of(a.uid, b.uid), List.of(0, 1)));
        for (int i = 0; i < 10 && k.w.prompt[k.w.acting()].kind() != PromptKind.TRIGGER; i++) {
            DuelPrompt q = k.w.prompt[k.w.acting()];
            if (q.kind() == PromptKind.SELECT) k.send(k.w.acting(), new Action.Select(List.of()));
            else k.send(k.w.acting(), new Action.Pass());
        }
        assertEquals(1, k.w.acting());
        k.act(1, k.w.engine.state().player(1).spellTraps().getFirst(), a, b);
        k.done();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, k.now(a).position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, k.now(b).position());
    }
}
