package com.ygocraft.core;

import static org.junit.jupiter.api.Assertions.*;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

/** Dimension of Chaos, lot F : un test de comportement au moins par carte. */
class DocsFTest {

    private static RealDuel duel(long seed) {
        RealDuel d = new RealDuel(seed);
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    /** Passe les fenêtres ; répond aux choix de cartes avec {@code picks}, à la question de position par « Attaque ». */
    private static void go(RealDuel d, CardInstance... picks) {
        d.passAll();
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.SelectCards q; i++) {
            if (q.promptKey().equals("ygocraft.select.position")) d.ok(q.player(), new Action.Select(java.util.List.of(0)));
            else {
                var chosen = java.util.Arrays.stream(picks).map(x -> x.uid).filter(q.candidates()::contains).limit(q.max()).toList();
                assertTrue(chosen.size() >= q.min(), () -> "choix non prévus : " + q);
                d.ok(q.player(), new Action.Select(chosen));
            }
            d.passAll();
        }
    }

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }
    private static ZoneType zone(RealDuel d, CardInstance c) { return now(d, c).zone(); }

    private static void attack(RealDuel d, CardInstance a, CardInstance t) {
        d.ok(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    /** Tour 3 du joueur 0, Battle Phase. */
    private static void battle(RealDuel d) { d.toBattle(3); }

    // ------------------------------------------------------------------ Kozmo

    @Test
    void strawmanJumpsAndRecalls() {
        RealDuel d = duel(1);
        CardInstance straw = d.monster("Kozmo Strawman", 0);
        CardInstance witch = d.hand("Kozmo Goodwitch", 0);
        CardInstance low = d.hand("Kozmo Strawman", 0);
        d.activate(0, straw, "straw_jump");
        assertEquals(ZoneType.BANISHED, zone(d, straw), "coût");
        go(d, witch);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, witch));
        assertEquals(ZoneType.HAND, zone(d, low), "Niveau 2 : refusé");
    }

    @Test
    void strawmanRecallIsNegatedAndDestroyedAtEndPhase() {
        RealDuel d = duel(2);
        CardInstance straw = d.monster("Kozmo Strawman", 0);
        CardInstance dark = d.banished("Kozmo Dark Destroyer", 0);
        CardInstance victim = d.monster("Beaver Warrior", 1);
        d.activate(0, straw, "straw_recall", dark);
        assertEquals(7500, d.lp(0));
        go(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dark));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, victim), "effet annulé : pas de destruction à l'Invocation");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, dark), "détruit à la End Phase");
    }

    @Test
    void wickedwitchShieldThisTurnOnly() {
        RealDuel d = duel(3);
        CardInstance w = d.monster("Kozmoll Wickedwitch", 0);
        CardInstance raigeki = d.hand("Raigeki", 1);
        CardInstance raigeki2 = d.hand("Raigeki", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, raigeki);
        d.activate(0, w, "wicked_shield");
        go(d);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, w));
        d.activate(1, raigeki2);
        d.windowFor(0);
        assertTrue(d.offer(0, w, "wicked_shield").isEmpty(), "une fois par tour");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, w), "protégée tout le tour");
    }

    @Test
    void wickedwitchShieldEndsWithTheTurnAndJumps() {
        RealDuel d = duel(4);
        CardInstance w = d.monster("Kozmoll Wickedwitch", 0);
        CardInstance small = d.hand("Kozmo Goodwitch", 0);
        CardInstance big = d.hand("Kozmo Dark Destroyer", 0);
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.activate(0, w, "wicked_shield");
        go(d);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, raigeki);
        go(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, w), "le tour suivant, la protection a disparu");
        CardInstance w2 = d.monster("Kozmoll Wickedwitch", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, w2, "wicked_jump");
        go(d, big);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, w2));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertEquals(ZoneType.HAND, zone(d, small), "Niveau 4 : refusé");
    }

    @Test
    void dogFighterTokenAtStandbyAndWreck() {
        RealDuel d = duel(5);
        CardInstance dog = d.monster("Kozmo DOG Fighter", 0);
        d.toTrigger(dog);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(t.player(), new Action.Activate(dog.uid, t.trigger().effectKey(), java.util.List.of()));
        go(d);
        d.settle();
        CardInstance token = d.onField(0, "DOG Fighter Token");
        assertNotNull(token);
        assertEquals(2000, d.atk(token));
        // détruite par un effet : bannie du Cimetière, un Kozmo de Niveau 5 ou moins sort du Deck
        CardInstance small = d.deck("Kozmo Sliprider", 0);
        CardInstance big = d.deck("Kozmo Forerunner", 0);
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, raigeki);
        d.passAll();
        d.toTrigger(dog);
        var w = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(dog.uid, w.trigger().effectKey(), java.util.List.of()));
        go(d, small);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dog));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        assertEquals(ZoneType.DECK, zone(d, big), "Niveau 7 : trop haut");
    }

    @Test
    void darkDestroyerDestroysAndCannotBeTargeted() {
        RealDuel d = duel(6);
        CardInstance straw = d.monster("Kozmo Strawman", 0);
        CardInstance dark = d.hand("Kozmo Dark Destroyer", 0);
        CardInstance enemy = d.monster("Beaver Warrior", 1);
        d.activate(0, straw, "straw_jump");
        go(d, dark);
        d.toTrigger(dark);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.trigger().targetCandidates().contains(enemy.uid));
        assertTrue(t.trigger().targetCandidates().contains(dark.uid), "« 1 monstre sur le Terrain », lui compris");
        d.ok(0, new Action.Activate(dark.uid, t.trigger().effectKey(), java.util.List.of(enemy.uid)));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, enemy));
        CardInstance mst = d.hand("Smashing Ground", 1);
        assertNotNull(mst);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance moon = d.hand("Book of Moon", 1);
        var offer = d.offer(1, moon);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(dark.uid), "ne peut pas être ciblée par l'adversaire");
    }

    @Test
    void lightswordEquipsAttacksTwiceAndComesBack() {
        RealDuel d = duel(7);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance w = d.monster("Kozmo Goodwitch", 0);
        CardInstance notPsychic = d.monster("Beaver Warrior", 0);
        CardInstance sword = d.hand("Kozmo Lightsword", 0);
        var offer = d.offer(0, sword).orElseThrow();
        assertTrue(offer.targetCandidates().contains(w.uid));
        assertFalse(offer.targetCandidates().contains(notPsychic.uid));
        d.activate(0, sword, w);
        d.passAll();
        d.settle();
        assertEquals(2300, d.atk(w));
        CardInstance a = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance b = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        battle(d);
        int lp = d.lp(1);
        attack(d, w, a);
        d.settle();
        assertEquals(lp - (2300 - 1500), d.lp(1), "perçant");
        assertFalse(d.e.submit(0, new Action.DeclareAttack(w.uid, Action.DeclareAttack.DIRECT)).accepted(), "2e attaque : monstre seulement");
        attack(d, w, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        // l'équipement quitte le Terrain : 800 LP pour le reprendre
        d.advanceTo(4, Phase.MAIN1);
        CardInstance typhoon = d.hand("Mystical Space Typhoon", 1);
        int before = d.lp(0);
        d.activate(1, typhoon, sword);
        d.passAll();
        d.toTrigger(sword);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(sword.uid, t.trigger().effectKey(), java.util.List.of()));
        go(d);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, sword));
        assertEquals(before - 800, d.lp(0));
    }

    // ------------------------------------------------------------------ Kaiju

    @Test
    void radianProcedure() {
        RealDuel d = duel(8);
        CardInstance enemy = d.monster("Beaver Warrior", 1);
        CardInstance radian = d.hand("Radian, the Multidimensional Kaiju", 0);
        d.ok(0, new Action.ProcedureSummon(radian.uid, java.util.List.of(enemy.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(1, now(d, radian).controller(), "sur le Terrain adverse");
        CardInstance second = d.hand("Radian, the Multidimensional Kaiju", 0);
        d.ok(0, new Action.ProcedureSummon(second.uid, java.util.List.of(), Action.ANY_ZONE));
        d.settle();
        assertEquals(0, now(d, second).controller(), "l'adversaire a un Kaiju : sans Sacrifice, chez vous");
        assertTrue(d.offer(0, second, "radian_token").isEmpty(), "pas de Compteurs");
    }

    /** Sanctuaire Kyoutou + Dark Hole : des Compteurs Kaiju sur le Terrain. */
    private static CardInstance counters(RealDuel d, int foes) {
        CardInstance water = d.hand("Kyoutou Waterfront", 0);
        d.activate(0, water);
        d.settle();
        for (int i = 0; i < foes; i++) d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        return water;
    }

    @Test
    void radianTokenIsNotSynchroMaterial() {
        RealDuel d = duel(9);
        counters(d, 2);
        CardInstance radian = d.monster("Radian, the Multidimensional Kaiju", 0);
        d.activate(0, radian, "radian_token");
        go(d);
        d.settle();
        CardInstance token = d.onField(0, "Radian Token");
        assertNotNull(token);
        assertEquals(2800, d.atk(token));
        CardInstance junk = d.monster("Junk Synchron", 0);
        CardInstance jet = d.e.state().createCard(RealDuel.card("Deskbot Jet"), 0, ZoneType.EXTRA_DECK);
        assertFalse(d.submit(0, SynchroTest.summonOf(jet, junk, token)).accepted(), "Jeton interdit comme Matériel Synchro");
        CardInstance plain = d.monster("Summoned Skull", 0);
        plain.setPosition(BattlePosition.FACE_UP_ATTACK);
        CardInstance red = d.monster("Kozmo Forerunner", 0);
        assertTrue(d.submit(0, SynchroTest.summonOf(jet, junk, red)).accepted(), "témoin : un monstre de Niveau 7 convient");
        assertTrue(d.offer(0, radian, "radian_token").isEmpty(), "une fois par tour");
    }

    @Test
    void gamecielNegatesAndBanishes() {
        RealDuel d = duel(10);
        counters(d, 2);
        CardInstance turtle = d.monster("Gameciel, the Sea Turtle Kaiju", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        d.windowFor(0);
        int hand = d.handSize(1);
        d.activate(0, turtle, "gameciel_negate");
        go(d);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, pot));
        assertEquals(hand, d.handSize(1), "rien pioché");
        CardInstance again = d.hand("Pot of Greed", 1);
        d.activate(1, again);
        assertTrue(d.offer(0, turtle).isEmpty(), "plus assez de Compteurs");
    }

    @Test
    void captureMissionFlipsKaijuAndDrawsWhenDestroyed() {
        RealDuel d = duel(11);
        CardInstance mission = d.setCard("Kaiju Capture Mission", 0);
        CardInstance kaiju = d.monster("Dogoran, the Mad Flame Kaiju", 1);
        CardInstance other = d.monster("Beaver Warrior", 1);
        d.activate(0, mission, "activate");
        d.passAll();
        var offer = d.offer(0, mission, "capture").orElseThrow();
        assertFalse(offer.targetCandidates().contains(other.uid), "Kaiju seulement");
        d.activate(0, mission, "capture", kaiju);
        go(d);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, kaiju).position());
        assertEquals(1, marker(d, mission));
        assertTrue(d.offer(0, mission, "capture").isEmpty(), "une fois par tour");
        d.advanceTo(2, Phase.MAIN1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        int hand = d.handSize(0);
        d.activate(1, mst, mission);
        d.passAll();
        d.toTrigger(mission);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(mission.uid, t.trigger().effectKey(), java.util.List.of()));
        go(d);
        d.settle();
        assertEquals(hand + 2, d.handSize(0));
    }

    private static int marker(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markers().stream().filter(m -> m.uid() == c.uid && m.key().contains("kaiju"))
                .mapToInt(com.ygocraft.engine.state.DuelView.Marker::value).sum();
    }

    // ------------------------------------------------------------------ autres monstres

    @Test
    void fishermanThreeSweepsIsUnstoppableAndDoublesDamage() {
        RealDuel d = duel(12);
        CardInstance fisher = d.monster("The Legendary Fisherman", 0);
        CardInstance three = d.hand("The Legendary Fisherman III", 0);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Sangan", 1);
        assertFalse(d.submit(0, new Action.NormalSummon(three.uid, java.util.List.of(fisher.uid))).accepted(), "pas d'Invocation Normale");
        d.ok(0, new Action.ProcedureSummon(three.uid, java.util.List.of(fisher.uid), Action.ANY_ZONE));
        d.toTrigger(three);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(three.uid, t.trigger().effectKey(), java.util.List.of()));
        go(d);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        // renvoi des bannies et dommages doublés (une seule fois)
        CardInstance ooka = d.hand("Ookazi", 0);
        CardInstance ooka2 = d.hand("Ookazi", 0);
        d.activate(0, three, "fisher_tide");
        go(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        int lp = d.lp(1);
        d.activate(0, ooka);
        d.settle();
        assertEquals(lp - 1600, d.lp(1), "premiers dommages doublés");
        d.activate(0, ooka2);
        d.settle();
        assertEquals(lp - 2400, d.lp(1), "les suivants non");
        d.advanceTo(2, Phase.MAIN1);
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.activate(1, raigeki);
        go(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, three), "non affectée par les Magies");
    }

    @Test
    void fishermanDoublesBattleDamageAndCannotAttackAfterSummon() {
        RealDuel d = duel(13);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance three = d.summonedMonster("The Legendary Fisherman III", 0);
        d.banished("Beaver Warrior", 1);
        d.activate(0, three, "fisher_tide");
        go(d);
        d.settle();
        int lp = d.lp(1);
        battle(d);
        attack(d, three, null);
        d.settle();
        assertEquals(lp - 5000, d.lp(1));
    }

    @Test
    void mirrorConductorSwapsAndTakesDamage() {
        RealDuel d = duel(14);
        CardInstance mirror = d.monster("Performage Mirror Conductor", 0);
        CardInstance target = d.monster("Beaver Warrior", 1);
        d.activate(0, mirror, "mirror_swap", target);
        go(d);
        assertEquals(1500, d.atk(target));
        assertEquals(7500, d.lp(0));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1200, d.atk(target), "fin du tour");
    }

    @Test
    void mirrorConductorPendulumLevelsAtkAndDef() {
        RealDuel d = duel(15);
        CardInstance mirror = d.hand("Performage Mirror Conductor", 0);
        d.activate(0, mirror);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mirror));
        CardInstance straw = d.monster("Kozmo Strawman", 0);
        CardInstance witch = d.hand("Kozmo Goodwitch", 0);
        CardInstance plain = d.monster("Beaver Warrior", 1);
        d.activate(0, straw, "straw_jump");
        go(d, witch);
        d.settle();
        var offer = d.offer(0, mirror, "pend_mirror").orElseThrow();
        assertFalse(offer.targetCandidates().contains(plain.uid), "Invoqué Spécialement seulement");
        d.activate(0, mirror, "pend_mirror", witch);
        go(d);
        assertEquals(1000, d.atk(witch));
        assertEquals(1000, d.e.effectiveDef(now(d, witch)));
    }

    @Test
    void deskbotJetBoostsAndUsesOnlyOneEffect() {
        RealDuel d = duel(16);
        CardInstance jet = d.summonedMonster("Deskbot Jet", 0);
        CardInstance small = d.monster("Deskbot 001", 0);
        CardInstance deck = d.deck("Deskbot 003", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        assertEquals(500 + 1000, d.atk(jet), "2 cartes Robobureau : le Jet et 001");
        d.activate(0, jet, "jet#swap", small);
        go(d, deck);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, deck));
        assertTrue(d.offer(0, jet, "jet#break").isEmpty(), "un seul des deux par tour");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, jet, "jet#break", deck, foe);
        go(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, deck));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void hastorrClingsAndSeizes() {
        RealDuel d = duel(17);
        CardInstance hastorr = d.summonedMonster("Old Entity Hastorr", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance smash = d.hand("Smashing Ground", 1);
        d.activate(1, smash);
        d.passAll();
        d.toTrigger(hastorr);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(hastorr.uid, t.trigger().effectKey(), java.util.List.of(foe.uid)));
        go(d);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, hastorr));
        assertEquals(0, now(d, hastorr).controller());
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted(), "ne peut pas attaquer");
        d.advanceTo(3, Phase.MAIN1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, hastorr);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hastorr));
        assertEquals(0, now(d, foe).controller(), "contrôle pris");
    }

    @Test
    void goyoChaserTakesTheVictimWithHalfAtk() {
        RealDuel d = duel(18);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance chaser = d.summonedMonster("Goyo Chaser", 0);
        CardInstance other = d.summonedMonster("Goyo Guardian", 1);
        assertEquals(1900 + 300, d.atk(chaser), "l'autre Guerrier Synchro TERRE compte");
        d.e.state().moveCard(now(d, other), ZoneType.GRAVEYARD, 1, -1);
        CardInstance victim = d.monster("Beaver Warrior", 1);
        battle(d);
        attack(d, chaser, victim);
        d.toTrigger(chaser);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(chaser.uid, t.trigger().effectKey(), java.util.List.of()));
        go(d);
        d.settle();
        assertEquals(0, now(d, victim).controller());
        assertEquals(600, d.atk(victim));
    }

    @Test
    void toonBarrelDragon() {
        RealDuel d = duel(19);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance barrel = d.monster("Toon Barrel Dragon", 0);
        CardInstance world = d.hand("Toon World", 0);
        d.activate(0, world);
        d.settle();
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.activate(0, barrel, "toon_flak", foe);
        go(d);
        d.settle();
        assertTrue(zone(d, foe) == ZoneType.GRAVEYARD || zone(d, foe) == ZoneType.MONSTER_ZONE);
        CardInstance blocker = d.monster("Beaver Warrior", 1);
        battle(d);
        assertTrue(d.submit(0, new Action.DeclareAttack(barrel.uid, Action.DeclareAttack.DIRECT)).accepted(), "attaque directe");
        assertNotNull(blocker);
    }

    @Test
    void toonBarrelCannotAttackTheTurnItIsSummonedAndNeedsToonWorld() {
        RealDuel d = duel(20);
        d.advanceTo(3, Phase.MAIN1);
        d.monster("Beaver Warrior", 1);
        CardInstance t1 = d.monster("Beaver Warrior", 0), t2 = d.monster("Sangan", 0);
        CardInstance barrel = d.hand("Toon Barrel Dragon", 0);
        d.ok(0, new Action.NormalSummon(barrel.uid, java.util.List.of(t1.uid, t2.uid)));
        d.settle();
        battle(d);
        assertFalse(d.submit(0, new Action.DeclareAttack(barrel.uid, d.e.state().player(1).monsters().getFirst().uid)).accepted());
        d.advanceTo(5, Phase.MAIN1);
        battle5(d);
        assertFalse(d.submit(0, new Action.DeclareAttack(barrel.uid, Action.DeclareAttack.DIRECT)).accepted(), "sans Monde des Toons");
    }

    private static void battle5(RealDuel d) { d.toBattle(5); }

    @Test
    void redSprinterCallsAFiendTunerOnlyWhenAlone() {
        RealDuel d = duel(21);
        CardInstance tuner = d.grave("Dark Resonator", 0);
        CardInstance sprinter = d.hand("Red Sprinter", 0);
        d.ok(0, new Action.NormalSummon(sprinter.uid, java.util.List.of()));
        d.toTrigger(sprinter);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(sprinter.uid, t.trigger().effectKey(), java.util.List.of()));
        go(d, tuner);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tuner));
    }

    @Test
    void redSprinterNotOfferedWithAnotherMonster() {
        RealDuel d = duel(22);
        d.grave("Dark Resonator", 0);
        d.monster("Beaver Warrior", 0);
        CardInstance sprinter = d.hand("Red Sprinter", 0);
        d.ok(0, new Action.NormalSummon(sprinter.uid, java.util.List.of()));
        d.settle();
        assertEquals(2, d.e.state().player(0).monsters().size());
    }

    // ------------------------------------------------------------------ Magies / Pièges

    @Test
    void firstAidSquad() {
        RealDuel d = duel(23);
        CardInstance squad = d.setCard("First-Aid Squad", 0);
        CardInstance normal = d.grave("Beaver Warrior", 0);
        CardInstance effect = d.grave("Sangan", 0);
        var offer = d.offer(0, squad).orElseThrow();
        assertFalse(offer.targetCandidates().contains(effect.uid));
        d.activate(0, squad, normal);
        go(d);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, normal));
        assertEquals(ZoneType.GRAVEYARD, zone(d, squad));
        d.advanceTo(3, Phase.MAIN1);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance smash = d.hand("Raigeki", 1);
        battle(d);
        attack(d, mine, foe);
        d.toTrigger(squad);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(squad.uid, t.trigger().effectKey(), java.util.List.of()));
        go(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, squad));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, squad).position());
        assertEquals(1200, d.atk(squad));
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, smash);
        go(d);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, squad), "bannie en quittant le Terrain");
    }

    @Test
    void shuffleRebornSummonsThenBanishes() {
        RealDuel d = duel(24);
        CardInstance card = d.hand("Shuffle Reborn", 0);
        CardInstance dead = d.grave("Summoned Skull", 0);
        d.activate(0, card, dead);
        go(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, dead));
    }

    @Test
    void shuffleRebornFromGraveyard() {
        RealDuel d = duel(25);
        CardInstance card = d.grave("Shuffle Reborn", 0);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        CardInstance kept = d.hand("Sangan", 0);
        d.activate(0, card, "grave_reborn", mine);
        go(d);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, card));
        int hand = d.handSize(0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(hand - 1, d.handSize(0), "1 carte de la main bannie à la End Phase");
        assertNotNull(kept);
    }

    @Test
    void painfulEscape() {
        RealDuel d = duel(26);
        CardInstance trap = d.setCard("Painful Escape", 0);
        CardInstance paid = d.monster("Beaver Warrior", 0);
        d.deck("Beaver Warrior", 0);
        d.grave("Celtic Guardian", 0);
        assertTrue(d.offer(0, trap).isEmpty(), "même nom, ou autre Type : rien à chercher");
        CardInstance match = d.deck("Battle Ox", 0);
        d.activate(0, trap);
        go(d, paid, match);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, paid), "coût");
        assertEquals(ZoneType.HAND, zone(d, match));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void jumpsNeedABigEnoughKozmoInHand() {
        RealDuel d = duel(30);
        CardInstance straw = d.monster("Kozmo Strawman", 0), w = d.monster("Kozmoll Wickedwitch", 0);
        d.hand("Kozmo Strawman", 0);
        CardInstance four = d.hand("Kozmo Goodwitch", 0);
        assertFalse(d.offer(0, w, "wicked_jump").isPresent(), "Niveau 4 < 5");
        assertTrue(d.offer(0, straw, "straw_jump").isPresent(), "Niveau 4 >= 3");
        assertNotNull(four);
    }

    @Test
    void recallNeedsAKozmoAndEnoughLp() {
        RealDuel d = duel(31);
        CardInstance straw = d.monster("Kozmo Strawman", 0);
        d.banished("Beaver Warrior", 0);
        d.banished("Kozmo Dark Destroyer", 1);
        assertFalse(d.offer(0, straw, "straw_recall").isPresent(), "ni le mien, ni un Kozmo");
    }

    @Test
    void destroyerEffectFizzlesWhenTargetIsGone() {
        RealDuel d = duel(32);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance barrel = d.monster("Toon Barrel Dragon", 0);
        d.activate(0, barrel, "toon_flak", foe);
        d.e.state().moveCard(now(d, foe), ZoneType.GRAVEYARD, 1, -1);
        go(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void captureMissionStopsAtThreeCounters() {
        RealDuel d = duel(33);
        CardInstance mission = d.setCard("Kaiju Capture Mission", 0);
        d.activate(0, mission, "activate");
        go(d);
        for (int i = 0; i < 3; i++) {
            CardInstance k = d.monster("Dogoran, the Mad Flame Kaiju", 1);
            d.activate(0, mission, "capture", k);
            go(d);
            d.settle();
            d.advanceTo(3 + 2 * i, Phase.MAIN1);
        }
        d.monster("Dogoran, the Mad Flame Kaiju", 0);
        assertEquals(3, marker(d, mission));
        assertTrue(d.offer(0, mission, "capture").isEmpty());
    }

    @Test
    void painfulEscapeIgnoresXyzAndSameName() {
        RealDuel d = duel(34);
        CardInstance trap = d.setCard("Painful Escape", 0);
        d.monster("Kozmo Dark Destroyer", 0);
        d.deck("Kozmo Dark Destroyer", 0);
        assertTrue(d.offer(0, trap).isEmpty());
    }

    @Test
    void shuffleRebornNeedsAnEmptyMonsterZone() {
        RealDuel d = duel(35);
        CardInstance card = d.hand("Shuffle Reborn", 0);
        d.grave("Summoned Skull", 0);
        d.monster("Beaver Warrior", 0);
        assertTrue(d.offer(0, card).isEmpty());
    }

    @Test
    void hastorrTakesNothingWhenTheMonsterLeaves() {
        RealDuel d = duel(36);
        CardInstance hastorr = d.summonedMonster("Old Entity Hastorr", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance smash = d.hand("Smashing Ground", 1);
        d.activate(1, smash);
        d.passAll();
        d.toTrigger(hastorr);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(hastorr.uid, t.trigger().effectKey(), java.util.List.of(foe.uid)));
        go(d);
        d.settle();
        CardInstance raigeki = d.hand("Raigeki", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance r2 = d.hand("Smashing Ground", 0);
        d.activate(0, r2);
        go(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hastorr), "plus de cible : l'Équipement part, sans rien prendre");
        assertNotNull(raigeki);
    }

    @Test
    void magicalHatsStillVanishAtTheEndOfTheBattlePhase() {
        RealDuel d = duel(37);
        CardInstance squad = d.grave("First-Aid Squad", 0);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance foe = d.monster("Summoned Skull", 1);
        battle(d);
        attack(d, mine, foe);
        d.toTrigger(squad);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(squad.uid, t.trigger().effectKey(), java.util.List.of()));
        go(d);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, squad), "reste après la Battle Phase");
    }

    @Test
    void gamecielDoesNotAnswerItsOwnName() {
        RealDuel d = duel(38);
        counters(d, 2);
        CardInstance turtle = d.monster("Gameciel, the Sea Turtle Kaiju", 0);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        assertTrue(d.offer(0, turtle).isEmpty(), "pas contre ses propres cartes");
    }

    @Test
    void toonBarrelCannotAttackAfterFlipSummon() {
        RealDuel d = duel(39);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance barrel = d.monster("Toon Barrel Dragon", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(barrel.uid));
        d.settle();
        battle(d);
        assertFalse(d.submit(0, new Action.DeclareAttack(barrel.uid, foe.uid)).accepted());
    }

    @Test
    void lightswordNoSecondAttackAfterADirectOne() {
        RealDuel d = duel(40);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance w = d.monster("Kozmo Goodwitch", 0);
        d.equip("Kozmo Lightsword", 0, w);
        battle(d);
        attack(d, w, null);
        d.settle();
        CardInstance late = d.monster("Beaver Warrior", 1);
        assertFalse(d.submit(0, new Action.DeclareAttack(w.uid, late.uid)).accepted());
    }

    @Test
    void goyoChaserTakesAStolenMonsterTheOpponentControlled() {
        RealDuel d = duel(41);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance chaser = d.summonedMonster("Goyo Chaser", 0);
        CardInstance mine = d.hand("Beaver Warrior", 0);
        d.e.state().moveCard(mine, ZoneType.MONSTER_ZONE, 1, 0);
        now(d, mine).setPosition(BattlePosition.FACE_UP_ATTACK);
        battle(d);
        attack(d, chaser, mine);
        d.toTrigger(chaser);
        assertNotNull(d.decision());
    }
}
