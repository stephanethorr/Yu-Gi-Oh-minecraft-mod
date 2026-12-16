package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.LodBatchBTest.priorityInDamageStep;
import static com.ygocraft.core.LodBatchBTest.question;
import static com.ygocraft.core.LodBatchBTest.untilOptionalTrigger;
import static com.ygocraft.core.LodBatchCTest.summon;
import static org.junit.jupiter.api.Assertions.*;

/** LOD, lot D (24d-5) — 19 derniers monstres à effet, avec les vraies données ({@link RealDuel}). */
class LodBatchDTest {

    /** Joueur 0 : Battle Phase du tour 3 avec ce monstre Invoqué Normalement (pour les Spirits). */
    static CardInstance attackerOnTurn3(RealDuel d, String name) {
        CardInstance c = d.hand(name, 0);
        d.advanceTo(3, Phase.MAIN1);
        summon(d, 0, c);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        return c;
    }

    // ------------------------------------------------------------------ Gray Wing / Troop Dragon / Airknight

    @Test
    void grayWingAttacksTwiceAfterADiscardInMainPhase1() {
        RealDuel d = new RealDuel();
        CardInstance wing = d.monster("Gray Wing", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, wing, "wing");
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(wing.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.ok(0, new Action.DeclareAttack(wing.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 2600, d.lp(1));
        d.advanceTo(3, Phase.MAIN2);
        assertTrue(d.offer(0, wing).isEmpty(), "seulement en Main Phase 1");
    }

    @Test
    void troopDragonCallsAnotherWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance troop = d.monster("Troop Dragon", 1);
        CardInstance next = d.deck("Troop Dragon", 1);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(blue.uid, troop.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, next.zone());
    }

    @Test
    void airknightPiercesAndDraws() {
        RealDuel d = new RealDuel();
        CardInstance knight = d.monster("Airknight Parshath", 0);
        CardInstance wall = d.monster("Kagemusha of the Blue Flame", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        int hand = d.e.state().player(0).hand().size();
        d.ok(0, new Action.DeclareAttack(knight.uid, wall.uid));
        d.settle();
        assertEquals(8000 - 1500, d.lp(1));
        assertEquals(hand + 1, d.e.state().player(0).hand().size());
    }

    // ------------------------------------------------------------------ Serpentine Princess

    @Test
    void serpentinePrincessReturnedToTheDeckCallsALevel3() {
        RealDuel d = new RealDuel();
        d.monster("Celtic Guardian", 0);
        CardInstance guard = d.monster("Mysterious Guard", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance princess = d.monster("Serpentine Princess", 0);
        CardInstance small = d.deck("Petit Dragon", 0);
        d.ok(0, new Action.FlipSummon(guard.uid));
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.ok(d.decision().player(), new Action.Pass());
        d.ok(0, new Action.Activate(guard.uid, "flip", List.of(princess.uid)));   // votre propre Princesse au-dessus du Deck
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.ok(d.decision().player(), new Action.Pass());
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision(), "Serpentine Princess se déclenche");
        d.ok(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        assertTrue(q.candidates().contains(small.uid));
        d.ok(0, new Action.Select(List.of(small.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, small.zone());
    }

    // ------------------------------------------------------------------ Patrician of Darkness

    @Test
    void patricianChoosesTheTargetOfTheOpponentsAttack() {
        RealDuel d = new RealDuel();
        d.monster("Patrician of Darkness", 1);
        CardInstance weak = d.monster("Kagemusha of the Blue Flame", 1);
        CardInstance strong = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance attacker = d.monster("Gemini Elf", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(attacker.uid, weak.uid));
        PendingDecision.SelectCards q = question(d);
        assertEquals(1, q.player());
        assertEquals("ygocraft.select.patrician", q.promptKey());
        d.ok(1, new Action.Select(List.of(strong.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, attacker.zone(), "l'attaque a visé Blue-Eyes");
        assertEquals(ZoneType.MONSTER_ZONE, weak.zone());
    }

    // ------------------------------------------------------------------ Thunder Nyan Nyan / Gradius' Option / Woodland Sprite

    @Test
    void thunderNyanNyanIsDestroyedWithANonLightMonster() {
        RealDuel d = new RealDuel();
        CardInstance nyan = d.hand("Thunder Nyan Nyan", 0);
        d.monster("Petit Angel", 0);
        summon(d, 0, nyan);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, nyan.zone());
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.activate(0, d.hand("Red Medicine", 0));                             // n'importe quelle action
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, nyan.zone());
        assertNotNull(celtic);
    }

    @Test
    void gradiusOptionCopiesItsGradiusAndDiesWithIt() {
        RealDuel d = new RealDuel();
        CardInstance gradius = d.monster("Gradius", 0);
        CardInstance option = d.hand("Gradius' Option", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(option.uid, List.of())).accepted(), "pas d'Invocation Normale");
        d.ok(0, new Action.ProcedureSummon(option.uid, List.of(gradius.uid), Action.ANY_ZONE));
        if (d.decision() instanceof PendingDecision.SelectCards q && q.isOption()) d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, gradius.zone(), "la Gradius reste");
        assertEquals(1200, d.e.effectiveAtk(option));
        assertEquals(800, d.e.effectiveDef(option));
        d.activate(0, d.hand("Legendary Sword", 0), d.monster("Celtic Guardian", 0));
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, option.zone());
        RealDuel d2 = new RealDuel();
        CardInstance g2 = d2.monster("Gradius", 0);
        CardInstance o2 = d2.hand("Gradius' Option", 0);
        d2.ok(0, new Action.ProcedureSummon(o2.uid, List.of(g2.uid), Action.ANY_ZONE));
        if (d2.decision() instanceof PendingDecision.SelectCards q && q.isOption()) d2.ok(0, new Action.Select(List.of(0)));
        d2.settle();
        d2.activate(0, d2.monster("Exiled Force", 0), "exile", g2);
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, o2.zone(), "la Gradius quitte le Terrain : l'Option est détruite");
    }

    @Test
    void woodlandSpriteSendsAnEquipFor500() {
        RealDuel d = new RealDuel();
        CardInstance sprite = d.monster("Woodland Sprite", 0);
        assertTrue(d.offer(0, sprite).isEmpty(), "aucun Équipement");
        CardInstance axe = d.hand("Axe of Despair", 0);
        d.activate(0, axe, sprite);
        d.settle();
        d.activate(0, sprite, "sprite");
        d.ok(0, new Action.Select(List.of(axe.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, axe.zone());
        assertEquals(8000 - 500, d.lp(1));
    }

    // ------------------------------------------------------------------ Twin-Headed Behemoth / Injection Fairy Lily

    @Test
    void twinHeadedBehemothComesBackOnceAt1000() {
        RealDuel d = new RealDuel();
        CardInstance behemoth = d.monster("Twin-Headed Behemoth", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        PendingDecision.PlaceTrigger t = untilOptionalTrigger(d, behemoth, "behemoth", 1);
        assertNotNull(t);
        d.ok(0, new Action.Activate(behemoth.uid, "behemoth", List.of()));
        d.passAll();
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, behemoth.zone());
        assertEquals(1000, d.e.effectiveAtk(behemoth));
        assertEquals(1000, d.e.effectiveDef(behemoth));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertNull(untilOptionalTrigger(d, behemoth, "behemoth", 2), "une fois par Duel");
    }

    @Test
    void injectionFairyLilyPays2000ForPlus3000OnceThisBattle() {
        RealDuel d = new RealDuel();
        CardInstance lily = d.monster("Injection Fairy Lily", 0);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(lily.uid, blue.uid));
        priorityInDamageStep(d, 0);
        for (int i = 0; i < 5 && d.offer(0, lily).isEmpty(); i++) d.ok(d.decision().player(), new Action.Pass());
        d.activate(0, lily, "lily");
        d.passAll();
        assertTrue(d.offer(0, lily).isEmpty(), "une fois par combat");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, blue.zone(), "3400 contre 3000");
        assertEquals(6000, d.lp(0));
        assertEquals(400, d.e.effectiveAtk(lily), "seulement pendant ce calcul des dommages");
    }

    // ------------------------------------------------------------------ Spirits

    @Test
    void inabaAttacksDirectlyAndReturns() {
        RealDuel d = new RealDuel();
        d.monster("Blue-Eyes White Dragon", 1);
        CardInstance rabbit = attackerOnTurn3(d, "Inaba White Rabbit");
        d.ok(0, new Action.DeclareAttack(rabbit.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 700, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.HAND, rabbit.zone());
    }

    @Test
    void susaSoldierHalvesItsBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance susa = attackerOnTurn3(d, "Susa Soldier");
        d.ok(0, new Action.DeclareAttack(susa.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1000, d.lp(1));
    }

    @Test
    void yamataDragonDrawsUpToFive() {
        RealDuel d = new RealDuel();
        for (int i = 0; i < 2; i++) d.monster("Celtic Guardian", 0);
        CardInstance yamata = d.hand("Yamata Dragon", 0);
        d.advanceTo(3, Phase.MAIN1);
        List<CardInstance> tributes = d.e.state().player(0).monsters();
        summon(d, 0, yamata, tributes.get(0), tributes.get(1));
        d.settle();
        for (CardInstance c : List.copyOf(d.e.state().player(0).hand())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(yamata.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(5, d.e.state().player(0).hand().size());
    }

    @Test
    void fushiNoToriGainsTheDamage() {
        RealDuel d = new RealDuel();
        CardInstance bird = attackerOnTurn3(d, "Fushi No Tori");
        d.ok(0, new Action.DeclareAttack(bird.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 + 1200, d.lp(0));
    }

    @Test
    void greatLongNoseSkipsTheNextBattlePhase() {
        RealDuel d = new RealDuel();
        d.monster("Celtic Guardian", 0);
        CardInstance nose = d.hand("Great Long Nose", 0);
        d.advanceTo(3, Phase.MAIN1);
        summon(d, 0, nose, d.e.state().player(0).monsters().getFirst());
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(nose.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "Battle Phase sautée");
    }

    @Test
    void asuraPriestAttacksEachMonsterOnce() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Kagemusha of the Blue Flame", 1), b = d.monster("Petit Dragon", 1);
        CardInstance priest = attackerOnTurn3(d, "Asura Priest");
        d.ok(0, new Action.DeclareAttack(priest.uid, a.uid));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(priest.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(0, new Action.DeclareAttack(priest.uid, b.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        assertEquals(ZoneType.GRAVEYARD, b.zone());
        assertFalse(d.submit(0, new Action.DeclareAttack(priest.uid, Action.DeclareAttack.DIRECT)).accepted(), "plus d'attaque");
    }

    @Test
    void otohimeChangesAPositionWhenSummoned() {
        RealDuel d = new RealDuel();
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance oto = d.hand("Otohime", 0);
        summon(d, 0, oto);
        d.passAll();
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        assertTrue(t.optional());
        d.ok(0, new Action.Activate(oto.uid, "charm", List.of(blue.uid)));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, blue.position());
    }

    @Test
    void hinoKaguTsuchiEmptiesTheOpponentsHandBeforeTheirNextDraw() {
        RealDuel d = new RealDuel();
        for (int i = 0; i < 2; i++) d.monster("Celtic Guardian", 0);
        CardInstance hino = d.hand("Hino-Kagu-Tsuchi", 0);
        d.advanceTo(3, Phase.MAIN1);
        List<CardInstance> tributes = d.e.state().player(0).monsters();
        summon(d, 0, hino, tributes.get(0), tributes.get(1));
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(hino.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        int before = d.e.state().player(1).hand().size();
        assertTrue(before > 0);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, d.e.state().player(1).hand().size(), "main défaussée, puis la pioche normale");
        assertEquals(before, d.e.state().player(1).graveyard().size());
    }

    @Test
    void maharaghiLooksAtTheTopCardBeforeTheNextDraw() {
        RealDuel d = new RealDuel();
        CardInstance mah = d.hand("Maharaghi", 0);
        summon(d, 0, mah);
        d.settle();
        CardInstance top = d.e.state().player(0).deck().getFirst();
        for (int i = 0; i < 200 && !(d.decision() instanceof PendingDecision.SelectCards); i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.OpenGameState o) d.ok(o.player(), new Action.NextPhase());
            else if (x instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            else d.ok(x.player(), new Action.Pass());
        }
        assertEquals(3, d.e.state().turnNumber());
        assertEquals(Phase.DRAW, d.e.state().phase());
        PendingDecision.SelectCards look = question(d);
        assertEquals("ygocraft.select.maharaghi", look.promptKey());
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.ChainLinkAdded.class).stream().noneMatch(c -> c.effectKey().equals("peek")),
                "sans chaîne (EDOPro : PREDRAW)");
        assertEquals(List.of(top.uid), look.candidates());
        assertEquals(top.data.id(), look.shownIds().getFirst(), "vous voyez la carte");
        d.ok(0, new Action.Select(List.of(top.uid)));
        d.ok(0, new Action.Select(List.of(1)));                             // dessous
        d.settle();
        assertNotEquals(top.data.id() + ":" + top.uid, d.e.state().player(0).hand().getLast().data.id() + ":" + d.e.state().player(0).hand().getLast().uid);
        assertEquals(ZoneType.DECK, d.e.state().player(0).deck().getLast().zone());
        assertEquals(top.data.id(), d.e.state().player(0).deck().getLast().data.id(), "remise en dessous du Deck");
    }
}
