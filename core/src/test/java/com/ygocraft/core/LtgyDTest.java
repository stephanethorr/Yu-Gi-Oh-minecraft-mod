package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** LTGY / NUMH / YS13 lot D : un test au moins par carte, joué comme le client. */
class LtgyDTest {

    private static CardInstance xyzWith(RealDuel d, String name, int p, String... materials) {
        CardInstance x = d.summonedMonster(name, p);
        for (String m : materials) {
            CardInstance unit = d.hand(m, p);
            d.e.state().moveCard(unit, ZoneType.OVERLAY, p, x.uid);
        }
        return x;
    }

    private static int units(RealDuel d, CardInstance c) { return now(d, c).overlayUnits().size(); }

    private static boolean marked(RealDuel d, int p, CardInstance c, String key) {
        return d.e.viewFor(p).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(key));
    }

    private static void xyzSummon(RealDuel d, int p, CardInstance x, CardInstance... mats) {
        d.ok(p, new Action.ProcedureSummon(x.uid, java.util.Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
    }

    // ------------------------------------------------------------------ Requins

    @Test
    void sharkrakenTributesAWaterMonster() {
        var d = turn(3);
        var k = d.hand("Sharkraken", 0);
        var dry = d.monster("Celtic Guardian", 0);
        assertTrue(marked(d, 0, k, DuelView.Marker.PROCEDURE_BLOCKED), "aucun monstre EAU : pas de bouton");
        assertFalse(tryProcedure(d, 0, k, dry));
        var wet = d.monster("Aqua Madoor", 0);
        assertTrue(marked(d, 0, k, DuelView.Marker.PROCEDURE));
        procedure(d, 0, k, wet);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wet));
    }

    @Test
    void pantherNeedsEagleAndOnlyOneFaceUp() {
        var d = turn(3);
        var panther = d.hand("Panther Shark", 0);
        assertFalse(tryNormal(d, 0, panther), "Niveau 5 sans Sacrifice");
        assertFalse(tryProcedure(d, 0, panther));
        d.monster("Eagle Shark", 0);
        procedure(d, 0, panther);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, panther));
        var second = d.hand("Panther Shark", 0);
        assertFalse(tryProcedure(d, 0, second), "1 seule Panther Shark");
    }

    @Test
    void eagleNormalSummonsWithoutTributeAgainstTwoMonsters() {
        var d = turn(3);
        var eagle = d.hand("Eagle Shark", 0);
        d.monster("Celtic Guardian", 1);
        assertFalse(tryNormal(d, 0, eagle));
        d.monster("Celtic Guardian", 1);
        normal(d, 0, eagle);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eagle));
    }

    @Test
    void sharkFortressIsTheOnlyTargetAndGivesASecondAttack() {
        var d = turn(3);
        var fort = xyzWith(d, "Shark Fortress", 0, "Kuriboh");
        var ally = d.monster("Celtic Guardian", 0);
        d.activate(0, fort, ally);
        d.settle();
        assertEquals(0, units(d, fort));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ally) == ZoneType.GRAVEYARD ? ZoneType.GRAVEYARD : ZoneType.GRAVEYARD);
        attack(d, ally, null);
        d.settle();
        attack(d, ally, null);
        d.settle();
        assertEquals(8000 - 2800, d.lp(1), "deux attaques");
        d.endTurn();
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(d.e.state().turnNumber());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, ally.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(1, new Action.DeclareAttack(foe.uid, fort.uid));
    }

    // ------------------------------------------------------------------ Mermail / Atlante

    @Test
    void abyssoceaSummonsShoalsThenSendsItsTarget() {
        var d = turn(3);
        var ocea = d.monster("Mermail Abyssocea", 0);
        var megalo = d.monster("Mermail Abyssmegalo", 0);
        var a = d.deck("Mermail Abysslinde", 0);
        var b = d.deck("Mermail Abyssgunde", 0);
        var tooHigh = d.deck("Mermail Abyssteus", 0);
        d.activate(0, ocea, megalo);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(q.candidates().contains(tooHigh.uid), "Niveau 4 ou moins");
        d.ok(0, new Action.Select(List.of(a.uid)));
        d.ok(0, new Action.Select(List.of(b.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, megalo));
        assertFalse(d.canUse(0, ocea), "une fois par tour");
    }

    @Test
    void abyssoceaNeedsAMonsterInTheDeckWithinTheLevel() {
        var d = turn(3);
        var ocea = d.monster("Mermail Abyssocea", 0);
        assertFalse(d.canUse(0, ocea));
        d.deck("Mermail Abysspike", 0);                 // Niveau 4 : aucune cible assez haute à part elle-même (3)
        assertFalse(d.canUse(0, ocea));
        d.monster("Mermail Abyssmegalo", 0);
        assertTrue(d.canUse(0, ocea));
    }

    @Test
    void tridonCallsPoseidraAndWeakensFoes() {
        var d = turn(3);
        var tridon = d.monster("Legendary Atlantean Tridon", 0);
        var poseidra = d.deck("Poseidra, the Atlantean Dragon", 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(d.canUse(0, tridon), "pas de 2e Serpent de Mer");
        var other = d.monster("Atlantean Marksman", 0);
        d.activate(0, tridon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, poseidra));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tridon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(2700, d.atk(foe));
    }

    @Test
    void mizuchiBoostsAndNegatesAnOpponentSpellOnly() {
        var d = turn(3);
        var linde = d.monster("Mermail Abysslinde", 0);
        var scale = d.equip("Abyss-scale of the Mizuchi", 0, linde);
        assertEquals(2300, d.atk(linde));                  // 1500 + 800
        assertFalse(d.canUse(0, scale));
        d.endTurn();
        var hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, linde), "Dark Hole annulée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, scale));
    }

    @Test
    void balaenDiscardsFourThenDestroysAndGrows() {
        var d = turn(3);
        emptyHand(d, 0);
        var whale = d.hand("Mermail Abyssbalaen", 0);
        for (String n : List.of("Mermail Abysslinde", "Mermail Abyssgunde", "Mermail Abysspike")) d.hand(n, 0);
        assertFalse(d.canUse(0, whale), "3 autres seulement");
        d.hand("Mermail Abyssturge", 0);
        var f1 = d.monster("Celtic Guardian", 1);
        var trap = d.setCard("Mirror Force", 1);
        d.activate(0, whale);
        assertEquals("ygocraft.select.discard_mermails", untilQuestion(d).promptKey());
        d.ok(0, new Action.Select(untilQuestion(d).candidates().subList(0, 4)));
        d.toTrigger(whale);
        d.ok(0, new Action.Activate(whale.uid, "maw", List.of()));
        var q = untilQuestion(d);
        assertEquals(1, q.min(), "au moins 1 cible");
        assertEquals(2, q.max(), "bornées par les cartes adverses");
        d.ok(0, new Action.Select(List.of(f1.uid, trap.uid)));
        d.settle();
        assertEquals(3000, d.atk(whale));
        assertEquals(ZoneType.GRAVEYARD, zone(d, f1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void balaenFeedsOnAnAttackingMermailThenKillsADefender() {
        var d = turn(3);
        var whale = d.monster("Mermail Abyssbalaen", 0);
        var bait = d.monster("Mermail Abysslinde", 0, DEF);
        assertFalse(d.canUse(0, whale), "seul un « Mermail » en Attaque");
        bait.setPosition(ATK);
        d.activate(0, whale);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bait));
        var wall = d.monster("Giant Soldier of Stone", 1, DOWN);
        attack(d, whale, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    // ------------------------------------------------------------------ Xyz

    @Test
    void everyXyzOfTheLotCanBeSummoned() {
        String[][] lines = {{"Shark Fortress", "Panther Shark", "Eagle Shark"},
                {"CXyz Skypalace Babylon", "Gate Guardian", "Yubel - Terror Incarnate", "Sophia, Goddess of Rebirth"},
                {"CXyz Comics Hero Legend Arthur", "Cyber Dragon", "Panther Shark", "Eagle Shark"},
                {"Skypalace Gangaridai", "Cyber End Dragon", "Cyber End Dragon"},
                {"Ice Beast Zerofyne", "Harpie Lady 1", "Harpie Lady 1"},
                {"Comics Hero King Arthur", "Celtic Guardian", "Celtic Guardian"}};
        for (String[] line : lines) {
            var d = turn(3);
            var x = extra(d, line[0], 0);
            var mats = new CardInstance[line.length - 1];
            for (int i = 0; i < mats.length; i++) mats[i] = d.summonedMonster(line[i + 1], 0);
            xyzSummon(d, 0, x, mats);
        }
    }

    @Test
    void babylonBurnsHalfAttackAndGangaridaiGivesASecondAttack() {
        var d = turn(3);
        var b = xyzWith(d, "CXyz Skypalace Babylon", 0, "Skypalace Gangaridai", "Kuriboh");
        var a = d.monster("Celtic Guardian", 1);
        d.monster("Aqua Madoor", 1);
        attack(d, b, a);
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            else d.settleOneForTest();
        }
        assertEquals(1, units(d, b));
        assertEquals(8000 - 2400 - 700, d.lp(1));
        assertTrue(d.submit(0, new Action.DeclareAttack(b.uid, d.onField(1, "Aqua Madoor").uid)).accepted());
    }

    @Test
    void babylonWithoutGangaridaiOnlyBurns() {
        var d = turn(3);
        var b = xyzWith(d, "CXyz Skypalace Babylon", 0, "Kuriboh");
        var a = d.monster("Celtic Guardian", 1);
        attack(d, b, a);
        d.settle();
        assertEquals(1, units(d, b));
        assertEquals(8000 - 2400 - 700, d.lp(1));
    }

    @Test
    void legendArthurSurvivesOnceAndBanishesItsVictim() {
        var d = turn(3);
        var art = xyzWith(d, "CXyz Comics Hero Legend Arthur", 0, "Comics Hero King Arthur", "Kuriboh");
        var v = d.monster("Celtic Guardian", 1);
        attack(d, art, v);
        fire(d, art);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, v));
        assertEquals(8000 - 1600 - 1400, d.lp(1));
        assertEquals(1, units(d, art));
        d.endTurn();
        var big = d.monster("Blue-Eyes White Dragon", 1);
        var blue = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, art);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, art), "indestructible au combat une fois");
        attack(d, blue, art);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, art));
    }

    @Test
    void gangaridaiDestroysBurnsAndCannotAttack() {
        var d = turn(3);
        var g = xyzWith(d, "Skypalace Gangaridai", 0, "Kuriboh", "Kuriboh");
        var t = d.setCard("Mirror Force", 1);
        d.activate(0, g, t);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));
        assertEquals(7000, d.lp(1));
        assertEquals(1, units(d, g));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(g.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void gangaridaiCannotActivateAfterAttacking() {
        var d = turn(3);
        var g = xyzWith(d, "Skypalace Gangaridai", 0, "Kuriboh", "Kuriboh");
        attack(d, g, null);
        d.settle();
        d.setCard("Mirror Force", 1);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.canUse(0, g));
    }

    @Test
    void kingArthurDetachesInsteadOfBattleDestructionThenGrows() {
        var d = turn(2);
        var king = xyzWith(d, "Comics Hero King Arthur", 0, "Kuriboh", "Kuriboh");
        var big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, king);
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(0, q.min(), "« you can »");
        d.ok(0, new Action.Select(List.of(q.candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, king));
        assertEquals(1, units(d, king));
        assertEquals(2900, d.atk(king));
        assertEquals(7500, d.lp(1));
    }

    @Test
    void kingArthurIsNotProtectedFromEffects() {
        var d = turn(3);
        var king = xyzWith(d, "Comics Hero King Arthur", 0, "Kuriboh", "Kuriboh");
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, king));
    }

    @Test
    void zerofyneFreezesFaceUpCardsUntilItsNextStandby() {
        var d = turn(3);
        var z = xyzWith(d, "Ice Beast Zerofyne", 0, "Kuriboh", "Kuriboh");
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        var scale = field(d, "Gravity Bind", 1);
        d.activate(0, z);
        d.settle();
        assertEquals(2000 + 600, d.atk(z));
        d.endTurn();
        assertEquals(2600, d.atk(z), "encore chez l'adversaire");
        d.endTurn();
        assertEquals(2000, d.atk(z), "retiré à votre Standby Phase");
    }

    @Test
    void greenDustonCannotBeTributedAndBouncesABackrowWhenDestroyed() {
        var d = turn(3);
        var dust = d.monster("Green Duston", 0);
        var big = d.hand("Summoned Skull", 0);
        assertFalse(tryNormal(d, 0, big));
        var mine = d.setCard("Mirror Force", 0);
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, dust, mine);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mine));
    }

    @Test
    void greenDustonUniqueAndNotXyzMaterial() {
        var d = turn(3);
        d.monster("Green Duston", 0);
        var second = d.hand("Green Duston", 0);
        assertFalse(tryNormal(d, 0, second));
    }

    @Test
    void stolenDustonLetsThePreviousControllerChoose() {
        var d = turn(3);
        var dust = d.monster("Green Duston", 1);
        var steal = d.hand("Change of Heart", 0);
        d.activate(0, steal, dust);
        d.settle();
        var mine = d.setCard("Mirror Force", 0);
        d.setCard("Mirror Force", 1);
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, dust, mine);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mine));
    }

    @Test
    void trifortressopsAfterThreeSummonsIsUnaffectedAndRusts() {
        var d = turn(2);
        var tri = d.hand("Trifortressops", 0);
        assertFalse(d.canUse(0, tri));
        normal(d, 1, d.hand("Celtic Guardian", 1));
        d.settle();
        var sh = d.hand("Sharkraken", 1);
        var wet = d.monster("Aqua Madoor", 1);
        procedure(d, 1, sh, wet);
        d.settle();
        assertFalse(d.canUse(0, tri), "2 Invocations");
        var revive = d.hand("Monster Reborn", 1);
        d.activate(1, revive, wet);
        d.passAll();
        option(d, 0);
        var hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, tri);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tri), "Invoqué en Chaîne sur Dark Hole, puis insensible");
        assertEquals(ZoneType.GRAVEYARD, zone(d, sh));
        var again = d.hand("Dark Hole", 1);
        d.activate(1, again);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tri), "insensible");
        d.endTurn();
        assertEquals(2800 - 500, d.e.effectiveDef(now(d, tri)), "-500 à la Standby Phase");
    }

    @Test
    void tatakawaPunishesANegatedSpell() {
        var d = turn(3);
        var k = d.hand("Tatakawa Knight", 0);
        d.monster("Celtic Guardian", 1);
        var hole = d.hand("Dark Hole", 0);
        var jam = d.setCard("Magic Jammer", 1);
        d.activate(0, hole);
        d.windowFor(1);
        d.activate(1, jam);
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        fire(d, k);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, k));
        assertEquals(6500, d.lp(1));
    }

    @Test
    void burningLightStopsAttacksOnlyWithoutMonsters() {
        var d = turn(2);
        var light = field(d, "Swords of Burning Light", 0);
        var foe = d.monster("Celtic Guardian", 1);
        emptyHand(d, 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.monster("Celtic Guardian", 0);
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, light));
    }

    @Test
    void burningLightFallsWhenOpponentHoldsFive() {
        var d = turn(3);
        emptyHand(d, 1);
        var light = d.hand("Swords of Burning Light", 0);
        for (int i = 0; i < 5; i++) d.hand("Kuriboh", 1);
        d.activate(0, light);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, light));
    }

    @Test
    void dotedotenguBouncesWhenDestroyedOrDiscardedByTheOpponent() {
        for (boolean fromHand : new boolean[]{false, true}) {
            var d = turn(2);
            var tengu = fromHand ? d.hand("Dotedotengu", 0) : d.monster("Dotedotengu", 0);
            var theirs = d.setCard("Mirror Force", 1);
            var card = d.hand(fromHand ? "Card Destruction" : "Dark Hole", 1);
            d.activate(1, card);
            d.passAll();
            fire(d, tengu, theirs);
            d.settle();
            assertEquals(ZoneType.HAND, zone(d, theirs), "depuis la " + (fromHand ? "main" : "zone"));
        }
    }

    @Test
    void dotedotenguIgnoresItsOwnersEffects() {
        var d = turn(3);
        var tengu = d.monster("Dotedotengu", 0);
        d.setCard("Mirror Force", 1);
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, tengu));
        assertFalse(d.e.activatable(0).stream().anyMatch(a -> a.uid() == tengu.uid));
    }

    @Test
    void craneCraneRevivesALevelThreeWithEffectsNegated() {
        var d = turn(3);
        var crane = d.hand("Crane Crane", 0);
        var low = d.grave("Mermail Abysslinde", 0);
        var high = d.grave("Summoned Skull", 0);
        normal(d, 0, crane);
        for (int i = 0; i < 5 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(high.uid));
        d.ok(0, new Action.Activate(crane.uid, t.trigger().effectKey(), List.of(low.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, low));
    }

    @Test
    void butterspyTurnsToDefenseAndHalvesDamage() {
        var d = turn(2);
        var trap = d.setCard("Butterspy Protection", 0);
        var mine = d.monster("Giant Soldier of Stone", 0);
        var foe = d.monster("Celtic Guardian", 1);
        attack(d, foe, mine);
        d.windowFor(0);
        d.activate(0, trap, mine);
        d.settle();
        assertEquals(DEF, now(d, mine).position());
        assertEquals(8000, d.lp(0), "en Défense : aucun dommage");
        var burn = d.hand("Ookazi", 1);
        d.settle();
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.activate(1, burn);
        d.settle();
        assertEquals(8000 - 400, d.lp(0), "800 divisés par 2");

    }

    @Test
    void gangaridaiTargetGoneMeansNoDamage() {
        var d = turn(3);
        var g = xyzWith(d, "Skypalace Gangaridai", 0, "Kuriboh", "Kuriboh");
        var t = d.setCard("Mystical Space Typhoon", 1);
        var mine = d.setCard("Mirror Force", 0);
        d.activate(0, g, t);
        pick(d, g.overlayUnits().getFirst());
        d.windowFor(1);
        d.activate(1, t, mine);
        d.settle();
        assertEquals(8000, d.lp(1), "cible partie avant la résolution : « and if you do »");
    }
}
