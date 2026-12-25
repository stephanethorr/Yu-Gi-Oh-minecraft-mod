package com.ygocraft.core;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.booster.RarityDefinition;
import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.millennium.Millennium;
import com.ygocraft.core.millennium.Millennium.Item;
import com.ygocraft.core.millennium.Millennium.Stat;
import com.ygocraft.core.millennium.MillenniumTally;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.profile.ProfileCodec;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.summon.SummonType;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Objets du Millénium : conditions, progression sauvegardée, décompte des duels, chance aux boosters, protocole. */
class MillenniumTest {

    static long[] stats(Stat s, long n) {
        long[] a = new long[Stat.values().length];
        a[s.ordinal()] = n;
        return a;
    }

    @Test
    void eachItemUnlocksByItsOwnFeatInAnyOrder() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        assertTrue(Millennium.claimable(p).isEmpty());
        p.addMillenniumStats(stats(Stat.TRIBUTE_SUMMONS, 99));
        assertFalse(Millennium.unlocked(p, Item.KEY));
        long[] before = p.millenniumStats();
        p.addMillenniumStats(stats(Stat.TRIBUTE_SUMMONS, 1));
        assertEquals(List.of(Item.KEY), Millennium.newlyUnlocked(before, p.millenniumStats()));
        p.addMillenniumStats(stats(Stat.DAMAGE_TAKEN, 1_000_000));
        assertEquals(List.of(Item.KEY, Item.SCALE), Millennium.claimable(p));
        p.setMillenniumMasks(Item.KEY.bit(), 0, 0);                 // réclamé : ne revient pas dans les quêtes
        assertEquals(List.of(Item.SCALE), Millennium.claimable(p));
        // objectifs demandés
        assertEquals(1_000_000, Item.ROD.goal); assertEquals(Stat.DAMAGE_DEALT, Item.ROD.stat);
        assertEquals(1_000_000, Item.SCALE.goal); assertEquals(Stat.DAMAGE_TAKEN, Item.SCALE.stat);
        assertEquals(100, Item.PUZZLE.goal); assertEquals(Stat.WINS, Item.PUZZLE.stat);
        assertEquals(100, Item.KEY.goal); assertEquals(Stat.TRIBUTE_SUMMONS, Item.KEY.stat);
        assertEquals(1_000, Item.NECKLACE.goal); assertEquals(Stat.TRAPS_USED, Item.NECKLACE.stat);
        assertEquals(1_000, Item.EYE.goal); assertEquals(Stat.SPELLS_USED, Item.EYE.stat);
        assertEquals(500, Item.RING.goal); assertEquals(Stat.DUELS, Item.RING.stat);
    }

    @Test
    void onlyRealDuelsOfThreeTurnsCount() {
        assertTrue(Millennium.countsForProgress(3, false));
        assertFalse(Millennium.countsForProgress(2, false));
        assertFalse(Millennium.countsForProgress(10, true));       // bot d'entraînement (défi de la Table)
    }

    @Test
    void progressIsSavedWithTheProfileAndOldProfilesStillLoad() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        p.addMillenniumStats(stats(Stat.SPELLS_USED, 42));
        p.setMillenniumMasks(Item.EYE.bit() | Item.RING.bit(), Item.RING.bit(), Item.RING.bit());
        p.setMillenniumCharged(Item.RING.bit());
        PlayerProfile back = ProfileCodec.decode(ProfileCodec.encode(p));
        assertEquals(42, back.millenniumStat(Stat.SPELLS_USED));
        assertEquals(Item.EYE.bit() | Item.RING.bit(), back.millenniumClaimed());
        assertEquals(Item.RING.bit(), back.millenniumEquipped());
        assertEquals(Item.RING.bit(), back.millenniumHidden());
        assertEquals(Item.RING.bit(), back.millenniumCharged());
        String old = ProfileCodec.encode(new PlayerProfile(UUID.randomUUID())).replaceAll("(?s),\\s*\"millennium\": \\{[^}]*}", "");
        assertFalse(old.contains("millennium"));
        assertEquals(0, ProfileCodec.decode(old).millenniumClaimed());
    }

    @Test
    void tallyCreditsTheRightDuelistAndAddsTheDuel() {
        UUID alice = UUID.randomUUID(), bob = UUID.randomUUID();
        var cfg = new ProtocolAndSessionTest();
        DuelSession s = new DuelSession("d1", alice, bob, List.of("Alice", "Bob"), engineOf(cfg), DuelSession.Timeouts.STANDARD);
        s.start(new DuelDeck(Collections.nCopies(40, ProtocolAndSessionTest.HORSEMAN.id()), List.of()),
                new DuelDeck(Collections.nCopies(40, ProtocolAndSessionTest.TRAP_HOLE.id()), List.of()), 0, 0);
        int trap = s.engine().state().allCards().stream().filter(c -> c.owner == 1).findFirst().orElseThrow().uid;
        int monster = s.engine().state().allCards().stream().filter(c -> c.owner == 0).findFirst().orElseThrow().uid;
        MillenniumTally t = new MillenniumTally();
        t.accept(s, List.of(
                new DuelEvent.BattleDamage(1, 1300),                    // Alice inflige 1300 à Bob
                new DuelEvent.EffectDamage(0, 500, -1),                 // Alice subit 500
                new DuelEvent.Summoned(monster, 0, SummonType.TRIBUTE),
                new DuelEvent.Summoned(monster, 0, SummonType.NORMAL),
                new DuelEvent.ChainLinkAdded(1, trap, "e", 1)));
        long[] a = t.totalsFor(alice, true), b = t.totalsFor(bob, false);
        assertEquals(1300, a[Stat.DAMAGE_DEALT.ordinal()]); assertEquals(500, a[Stat.DAMAGE_TAKEN.ordinal()]);
        assertEquals(500, b[Stat.DAMAGE_DEALT.ordinal()]); assertEquals(1300, b[Stat.DAMAGE_TAKEN.ordinal()]);
        assertEquals(1, a[Stat.TRIBUTE_SUMMONS.ordinal()]);
        assertEquals(1, b[Stat.TRAPS_USED.ordinal()]); assertEquals(0, b[Stat.SPELLS_USED.ordinal()]);
        assertEquals(1, a[Stat.WINS.ordinal()]); assertEquals(0, b[Stat.WINS.ordinal()]);
        assertEquals(1, a[Stat.DUELS.ordinal()]); assertEquals(1, b[Stat.DUELS.ordinal()]);
    }

    static com.ygocraft.engine.DuelEngine engineOf(ProtocolAndSessionTest t) {
        return t.newSession().engine();
    }

    @Test
    void allSevenEquippedGiveASmallBoosterLuck() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        p.setMillenniumMasks(Millennium.ALL, Millennium.ALL & ~Item.EYE.bit(), 0);
        assertEquals(0, Millennium.boosterLuck(p));
        p.setMillenniumMasks(Millennium.ALL, Millennium.ALL, Millennium.ALL);   // masqués mais équipés : compte
        assertEquals(0, Millennium.boosterLuck(p));                               // ... sauf s'ils sont déchargés
        p.setMillenniumCharged(Millennium.ALL & ~Item.ROD.bit());
        assertEquals(0, Millennium.boosterLuck(p));
        assertFalse(Millennium.active(p, Item.ROD));
        assertTrue(Millennium.active(p, Item.KEY));
        p.setMillenniumCharged(Millennium.ALL);
        assertEquals(0.10, Millennium.boosterLuck(p));

        Map<String, RarityDefinition> rarities = Map.of(
                "rare", new RarityDefinition("rare", null, 1.0, 1, "#fff"),
                "super_rare", new RarityDefinition("super_rare", null, 1.0, 2, "#fff"),
                "ultra_rare", new RarityDefinition("ultra_rare", null, 1.0, 3, "#fff"),
                "secret_rare", new RarityDefinition("secret_rare", null, 1.0, 4, "#fff"));
        var slot = new BoosterDefinition.Slot(1, Map.of("rare", 26, "super_rare", 6, "ultra_rare", 3, "secret_rare", 1));
        BoosterOpener base = new BoosterOpener(null, null, rarities);
        var normal = base.slotOddsWithLuck(slot);
        var lucky = base.withLuck(0.10).slotOddsWithLuck(slot);
        assertEquals(1 / 36.0, normal.get("secret_rare"), 1e-9);
        assertEquals(1.1 / 37.0, lucky.get("secret_rare"), 1e-9);    // 2,78 % → 2,97 %
        assertEquals(3.3 / 37.0, lucky.get("ultra_rare"), 1e-9);     // 8,33 % → 8,92 %
        assertEquals(6.6 / 37.0, lucky.get("super_rare"), 1e-9);     // 16,67 % → 17,84 %
        assertEquals(26 / 37.0, lucky.get("rare"), 1e-9);            // 72,22 % → 70,27 %
    }

    @Test
    void slotsTabSettingIsSavedAndShownByDefault() {
        var d = com.ygocraft.core.settings.ClientSettings.DEFAULT;
        assertTrue(d.millenniumTab());
        var hidden = com.ygocraft.core.settings.ClientSettings.parse(d.withMillenniumTab(false).toJson());
        assertFalse(hidden.millenniumTab());
        assertTrue(hidden.withPixelArt(false).withMillenniumTab(true).millenniumTab());
        assertTrue(com.ygocraft.core.settings.ClientSettings.parse("{}").millenniumTab());   // ancien fichier
    }

    @Test
    void anyItemGoesInAnySlot() {
        int order = Millennium.DEFAULT_ORDER;
        for (Millennium.Item item : Millennium.Item.values())
            for (int slot = 0; slot < Millennium.COUNT; slot++) {
                var displaced = Millennium.itemAt(order, slot);
                int from = Millennium.slotOf(order, item);
                order = Millennium.move(order, item, slot);
                assertEquals(item, Millennium.itemAt(order, slot));
                assertEquals(displaced, Millennium.itemAt(order, from), "l'ancien prend la place libérée");
                assertEquals(order, Millennium.checkedOrder(order), "toujours une permutation");
            }
        assertEquals(Millennium.DEFAULT_ORDER, Millennium.checkedOrder(0), "7 fois le même objet : refusé");
        assertEquals(Millennium.DEFAULT_ORDER, Millennium.checkedOrder(-1));
    }

    @Test
    void protocolRoundTrip() {
        var a = new Message.MillenniumAction(Message.MillenniumOp.SLOT_CLICK, 3);
        assertEquals(a, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(a)));
        var st = new Message.MillenniumState(List.of(1L, 2_000_000L, 3L, 4L, 5L, 6L, 7L), 5, 4, 1, 4, Millennium.move(Millennium.DEFAULT_ORDER, Millennium.Item.EYE, 6));
        assertEquals(st, ProtocolCodec.decode(ProtocolCodec.encode(st)));
        var w = new Message.MillenniumWearers(List.of(new Message.MillenniumWearer(UUID.randomUUID().toString(), 0x7F)));
        assertEquals(w, ProtocolCodec.decode(ProtocolCodec.encode(w)));
    }
}
