package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.Bp01WireKit.turn;
import static org.junit.jupiter.api.Assertions.*;

/** ABYR lots E-H joués par le protocole : les cartes à bouton que les bots du fuzz n'atteignent pas. */
class AbyrWirePlayTest {
    /** Comme l'écran : bouton seulement si le marqueur n'est pas « bloqué ». */
    private static boolean button(Bp01WireKit k, CardInstance c) {
        return k.procedure(0, c) && k.w.view[0].markersOf(c.uid).stream()
                .noneMatch(m -> m.key().equals(com.ygocraft.engine.state.DuelView.Marker.PROCEDURE_BLOCKED));
    }

    private static void summonProc(Bp01WireKit k, CardInstance c, CardInstance... mats) {
        assertTrue(button(k, c), () -> "bouton Invocation Spéciale absent : " + k.now(c));
        k.send(0, new Action.ProcedureSummon(c.uid, java.util.Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(c), () -> "refusé au clic : " + k.now(c));
    }

    @Test
    void handProcedures() {
        for (String[] s : new String[][]{
                {"Heraldic Beast Eale", "Heraldic Beast Leo", "Heraldic Beast Basilisk"},
                {"Gagaga Clerk", "Gagaga Magician"},
                {"Blackwing - Gladius the Midnight Sun", "Blackwing - Bora the Spear"}}) {
            Bp01WireKit k = turn(3);
            CardInstance c = k.hand(s[0], 0);
            k.sync();
            assertFalse(button(k, c), s[0] + " sans condition");
            for (int i = 1; i < s.length; i++) k.mon(s[i], 0);
            k.sync();
            summonProc(k, c);
        }
    }

    @Test
    void xyzOnTheFieldLetsSlasherAndGrandramIn() {
        for (String name : List.of("Photon Slasher", "Grandram")) {
            Bp01WireKit k = turn(3);
            CardInstance c = k.hand(name, 0);
            k.sync();
            assertFalse(button(k, c), name);
            k.xyz("Number 39: Utopia", 1, "Beaver Warrior", "Beaver Warrior");
            k.sync();
            summonProc(k, c);
        }
    }

    @Test
    void garbageLordPaysLifePoints() {
        Bp01WireKit k = turn(3);
        CardInstance lord = k.hand("Garbage Lord", 0);
        k.sync();
        summonProc(k, lord);
        assertEquals(6000, k.lp(0));
    }

    @Test
    void remoraDetachesTwoThenRevivesFish() {
        Bp01WireKit k = turn(3);
        CardInstance remora = k.hand("Xyz Remora", 0);
        CardInstance x = k.xyz("Number 39: Utopia", 0, "Beaver Warrior", "Beaver Warrior");
        CardInstance a = k.grave("Spear Shark", 0), b = k.grave("Double Shark", 0), dead = k.grave("Xyz Remora", 0);
        CardInstance reborn = k.hand("Monster Reborn", 0);
        k.sync();
        assertTrue(k.w.prompt[0].activatable().stream().filter(e -> e.uid() == reborn.uid)
                .anyMatch(e -> e.targetCandidates().contains(dead.uid)), "Remora se réanime (rien ne l'interdit)");
        assertTrue(button(k, remora));
        k.send(0, new Action.ProcedureSummon(remora.uid, List.of(), Action.ANY_ZONE));
        for (int i = 0; i < 4 && k.w.prompt[0].kind() == PromptKind.SELECT; i++) {
            var p = k.w.prompt[0];
            k.send(0, new Action.Select(p.activatable().stream().limit(p.activatable().getFirst().minTargets()).map(e -> e.uid()).toList()));
        }
        k.trigger(0, remora, a, b);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(remora));
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(a));
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(b));
    }

    @Test
    void zwEquipsFromHandAndShowsItsAtk() {
        for (String name : List.of("ZW - Lightning Blade", "ZW - Tornado Bringer")) {
            Bp01WireKit k = turn(3);
            CardInstance utopia = k.xyz("Number 39: Utopia", 0), zw = k.hand(name, 0);
            k.sync();
            assertTrue(k.offered(0, zw), name + " depuis la main");
            k.act(0, zw, utopia);
            k.done();
            assertEquals(ZoneType.SPELL_TRAP_ZONE, k.zone(zw), name);
            assertTrue(k.atk(utopia) > 2500, name);
        }
    }

    @Test
    void ultimateShieldRecoversABanishedXyzThenEquips() {
        Bp01WireKit k = turn(3);
        CardInstance shield = k.hand("ZW - Ultimate Shield", 0), gone = k.xyz("Number 39: Utopia", 0);
        k.w.engine.state().moveCard(gone, ZoneType.BANISHED, 0, -1);
        gone.setFaceUp(true);
        k.sync();
        k.normal(shield);
        k.trigger(0, shield, gone);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(gone));
        k.act(0, shield, gone);
        k.done();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, k.zone(shield));
    }

    @Test
    void stringsPuppetAndLeoPuppetButtons() {
        Bp01WireKit k = turn(3);
        CardInstance strings = k.xyz("Number 40: Gimmick Puppet of Strings", 0, "Beaver Warrior", "Beaver Warrior");
        CardInstance leo = k.xyz("Number 88: Gimmick Puppet of Leo", 0, "Beaver Warrior", "Beaver Warrior", "Beaver Warrior");
        CardInstance foe = k.mon("Beaver Warrior", 1);
        k.sync();
        k.act(0, strings);
        k.done();
        assertTrue(k.w.view[1].markersOf(foe.uid).stream().anyMatch(m -> m.key().startsWith("shown_")), "String Counter visible");
        k.act(0, leo);
        k.done();
        assertTrue(k.w.view[1].markersOf(leo.uid).stream().anyMatch(m -> m.key().equals("shown_destiny")), "Destiny Counter visible");
        k.w.advanceTo(4, "MAIN1");
        k.w.advanceTo(5, "MAIN1");
        assertEquals(ZoneType.GRAVEYARD, k.zone(foe));
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(strings));
    }

    @Test
    void dysonSphereAbsorbsNegatesAndPierces() {
        Bp01WireKit k = turn(2);
        CardInstance dyson = k.xyz("Number 9: Dyson Sphere", 0), a = k.grave("Beaver Warrior", 0), b = k.grave("Beaver Warrior", 0);
        CardInstance foe = k.mon("Blue-Eyes White Dragon", 1);
        k.sync();
        k.battle(2);
        k.attack(foe, dyson);
        k.trigger(0, dyson, a, b);
        for (int i = 0; i < 6 && !k.offered(0, dyson, "sphere") && k.w.prompt[k.w.acting()].kind() == PromptKind.RESPOND; i++)
            k.send(k.w.acting(), new Action.Pass());
        if (k.offered(0, dyson, "sphere")) k.act(0, dyson, "sphere");
        else fail("annulation non proposée : " + k.w.prompt[k.w.acting()]);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(dyson));
        k.w.advanceTo(3, "MAIN1");
        k.act(0, dyson, "pierce");
        k.done();
        k.battle(3);
        k.attack(dyson, null);
        k.done();
        assertEquals(8000 - 2800, k.lp(1));
    }

    @Test
    void heartEarthDragonBanishesNewCardsAndComesBack() {
        Bp01WireKit k = turn(2);
        CardInstance dragon = k.xyz("Number 92: Heart-eartH Dragon", 0, "Beaver Warrior", "Beaver Warrior", "Beaver Warrior");
        CardInstance fresh = k.hand("Beaver Warrior", 1);
        k.sync();
        k.normal(fresh);
        k.pass();
        k.send(1, new Action.NextPhase());
        for (int i = 0; i < 10 && !k.offered(0, dragon); i++) {
            var q = k.w.prompt[k.w.acting()];
            if (q.kind() == PromptKind.OPEN) k.send(k.w.acting(), new Action.NextPhase()); else k.send(k.w.acting(), new Action.Pass());
        }
        k.act(0, dragon);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(fresh));
    }

    @Test
    void heartEarthSwellsAndAscends() {
        Bp01WireKit k = turn(3);
        CardInstance heart = k.xyz("Number 53: Heart-eartH", 0), dragon = k.extra("Number 92: Heart-eartH Dragon", 0);
        CardInstance fissure = k.hand("Fissure", 0);
        k.w.engine.state().moveCard(fissure, ZoneType.DECK, 0, -1);
        CardInstance hole = k.hand("Dark Hole", 0);
        k.sync();
        k.act(0, hole);
        k.trigger(0, heart);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(dragon));
        assertEquals(ZoneType.OVERLAY, k.zone(heart));
    }

    @Test
    void gogogoGhostAndGarbageOgre() {
        Bp01WireKit k = turn(3);
        CardInstance ghost = k.grave("Gogogo Ghost", 0), golem = k.grave("Gogogo Golem", 0), reborn = k.hand("Monster Reborn", 0);
        CardInstance ogre = k.hand("Garbage Ogre", 0);
        k.sync();
        assertFalse(k.offered(0, ogre), "pas de Garbage Lord au Deck");
        CardInstance lord = k.deck("Garbage Lord", 0);
        k.sync();
        k.act(0, ogre);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(lord));
        k.act(0, reborn, ghost);
        k.option(0, 0);
        k.trigger(0, ghost, golem);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(golem));
    }

    @Test
    void skillGainerCopiesOnce() {
        Bp01WireKit k = turn(3);
        CardInstance gainer = k.xyz("One-Eyed Skill Gainer", 0, "Beaver Warrior", "Beaver Warrior", "Beaver Warrior");
        CardInstance foe = k.xyz("Number 39: Utopia", 1);
        k.sync();
        k.act(0, gainer, foe);
        k.done();
        assertFalse(k.offered(0, gainer, "skill_gain"));
    }

    @Test
    void kusanagiNegatesATrap() {
        Bp01WireKit k = turn(3);
        CardInstance kusa = k.xyz("Heroic Champion - Kusanagi", 0, "Beaver Warrior", "Beaver Warrior", "Beaver Warrior");
        CardInstance trap = k.set("Mirror Force", 1);
        k.sync();
        k.battle(3);
        k.attack(kusa, null);
        k.act(1, trap);
        k.act(0, kusa);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(kusa));
        assertEquals(8000 - 3000, k.lp(1));
    }

    @Test
    void heroicAdvanceRedirects() {
        Bp01WireKit k = turn(2);
        CardInstance attacked = k.mon("Heroic Challenger - Extra Sword", 0), other = k.mon("Heroic Challenger - Night Watchman", 0);
        CardInstance advance = k.set("Heroic Advance", 0), foe = k.mon("Blue-Eyes White Dragon", 1);
        k.sync();
        k.battle(2);
        k.attack(foe, attacked);
        k.act(0, advance, other);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(attacked));
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(other));
        assertEquals(8000 - (3000 - 2400), k.lp(0));
    }

    @Test
    void accellightAndGalaxyKnight() {
        Bp01WireKit k = turn(3);
        CardInstance light = k.hand("Accellight", 0), slasher = k.deck("Photon Lizard", 0);
        CardInstance knight = k.hand("Galaxy Knight", 0);
        k.sync();
        k.act(0, light);
        for (int i = 0; i < 3 && k.w.prompt[0].kind() == PromptKind.SELECT; i++)
            k.send(0, new Action.Select(List.of(k.w.prompt[0].activatable().getFirst().uid())));
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(slasher));
    }

    @Test
    void galaxyKnightWithoutTributeRevivesPhotonDragon() {
        Bp01WireKit k = turn(3);
        k.mon("Photon Thrasher", 0);
        CardInstance knight = k.hand("Galaxy Knight", 0), dragon = k.grave("Galaxy-Eyes Photon Dragon", 0);
        k.sync();
        k.send(0, new Action.NormalSummon(knight.uid, List.of(), Action.ANY_ZONE));
        k.trigger(0, knight, dragon);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(dragon));
        assertEquals(1800, k.atk(knight));
    }

    @Test
    void snowdustDragonRemovesIceCounters() {
        Bp01WireKit k = turn(3);
        CardInstance dragon = k.hand("Snowdust Dragon", 0), a = k.mon("Beaver Warrior", 0), b = k.mon("Beaver Warrior", 1);
        k.sync();
        assertFalse(button(k, dragon));
        CardInstance giant = k.xyz("Snowdust Giant", 0, "Beaver Warrior", "Beaver Warrior");
        for (int i = 0; i < 4; i++) k.hand("Gishki Vision", 0);
        k.sync();
        k.act(0, giant);
        for (int i = 0; i < 20; i++) {
            var p = k.pass();
            if (p.kind() != PromptKind.SELECT) break;
            k.send(0, new Action.Select(p.activatable().stream().limit(p.activatable().getFirst().maxTargets()).map(e -> e.uid()).toList()));
        }
        k.done();
        assertTrue(button(k, dragon));
    }

    @Test
    void soldierOfSteelAndAchacha() {
        Bp01WireKit k = turn(3);
        CardInstance soldier = k.xyz("Giant Soldier of Steel", 0, "Beaver Warrior", "Beaver Warrior");
        CardInstance achacha = k.hand("Achacha Chanbara", 0), ookazi = k.hand("Ookazi", 1);
        k.sync();
        assertTrue(k.offered(0, soldier, "guard"), "effet rapide en Main Phase");
        k.act(0, soldier);
        k.done();
        k.w.advanceTo(4, "MAIN1");
        k.act(1, ookazi);
        k.act(0, achacha);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(achacha));
        assertEquals(8000 - 400, k.lp(1));
    }

    @Test
    void sophiaBanishesEverything() {
        Bp01WireKit k = turn(3);
        CardInstance sophia = k.hand("Sophia, Goddess of Rebirth", 0), other = k.hand("Beaver Warrior", 1);
        CardInstance r = k.mon("Relinquished", 0), f = k.mon("Flame Swordsman", 0), s = k.mon("Stardust Dragon", 1);
        CardInstance x = k.xyz("Number 39: Utopia", 0);
        k.sync();
        summonProc(k, sophia, r, f, s, x);
        assertEquals(ZoneType.BANISHED, k.zone(other));
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(sophia));
    }

    @Test
    void punyPenguinAndDimensionSplash() {
        Bp01WireKit k = turn(3);
        CardInstance puny = k.mon("Puny Penguin", 0, BattlePosition.FACE_DOWN_DEFENSE), big = k.grave("Nightmare Penguin", 0);
        CardInstance hole = k.hand("Dark Hole", 0);
        k.sync();
        k.send(0, new Action.FlipSummon(puny.uid));
        k.done();
        k.act(0, hole);
        k.trigger(0, puny, big);
        k.option(0, 1);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(big));
        assertTrue(k.w.seen(1, big.uid).hidden());
    }

    @Test
    void spellWallAsksWhichEffect() {
        Bp01WireKit k = turn(1);
        CardInstance wall = k.hand("Spell Wall", 0), mage = k.mon("Gagaga Magician", 0);
        k.sync();
        assertTrue(k.offered(0, wall));
        var keys = k.w.prompt[0].activatable().stream().filter(a -> a.uid() == wall.uid).map(a -> a.effectKey()).toList();
        for (String key : keys) Bp01WireFuzzTest.translated("ygocraft.ui.action.activate." + key, "Spell Wall");
        assertTrue(Bp01WireFuzzTest.PROBLEMS.isEmpty(), () -> keys + " " + Bp01WireFuzzTest.PROBLEMS);
    }
}
