package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.PsvBatchATest.monster;
import static com.ygocraft.engine.PsvBatchCTest.faceUp;
import static com.ygocraft.engine.PsvBatchCTest.setTrap;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pharaoh's Servant (PSV), lot F : annulations. */
class PsvBatchFTest {
    static final CardData JINZO = monster(77585513L, "Jinzo", MonsterFrame.EFFECT, Attribute.DARK, MonsterRace.MACHINE, 6, 2400, 1500);
    static final CardData IMPERIAL_ORDER = CardData.trap(61740673L, "Imperial Order", TrapType.CONTINUOUS, "");
    static final CardData MYSTIC_PROBE = CardData.trap(49251811L, "Mystic Probe", TrapType.NORMAL, "");
    static final CardData METAL_DETECTOR = CardData.trap(75646520L, "Metal Detector", TrapType.NORMAL, "");
    static final CardData WORLD_SUPPRESSION = CardData.trap(12253117L, "World Suppression", TrapType.NORMAL, "");
    static final CardData ARMORED_GLASS = CardData.trap(36868108L, "Armored Glass", TrapType.NORMAL, "");
    static final CardData MAGIC_DRAIN = CardData.trap(59344077L, "Magic Drain", TrapType.COUNTER, "");
    static final CardData GRAVITY_BIND = CardData.trap(85742772L, "Gravity Bind", TrapType.CONTINUOUS, "");
    static final CardData INSECT_BARRIER = CardData.spell(23615409L, "Insect Barrier", SpellType.CONTINUOUS, "");
    static final CardData SOGEN = CardData.spell(86318356L, "Sogen", SpellType.FIELD, "");
    static final CardData RAIGEKI = CardData.spell(12580477L, "Raigeki", SpellType.NORMAL, "");
    static final CardData LEGENDARY_SWORD = CardData.spell(61854111L, "Legendary Sword", SpellType.EQUIP, "");
    static final CardData TIME_SEAL = CardData.trap(35316708L, "Time Seal", TrapType.NORMAL, "");
    static final CardData WARRIOR = monster(951L, "Warrior", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1500, 1000);
    static final CardData INSECT = monster(952L, "Insect", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.INSECT, 4, 1000, 1000);

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(JINZO, IMPERIAL_ORDER, MYSTIC_PROBE, METAL_DETECTOR, WORLD_SUPPRESSION, ARMORED_GLASS, MAGIC_DRAIN,
                GRAVITY_BIND, INSECT_BARRIER, SOGEN, RAIGEKI, LEGENDARY_SWORD, TIME_SEAL, WARRIOR, INSECT, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 23L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    static int atk(DuelEngine e, CardInstance c) {
        return e.viewFor(0).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow().atk();
    }

    @Test
    void jinzoStopsTrapActivationsAndNegatesFaceUpTraps() {
        DuelEngine e = engine();
        CardInstance seal = setTrap(e, TIME_SEAL, 0, 0);
        faceUp(e, GRAVITY_BIND, 1, 0);
        CardInstance attacker = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        assertTrue(e.activatable(0).stream().anyMatch(a -> a.uid() == seal.uid));
        put(e, JINZO, 1, ZoneType.MONSTER_ZONE, 0);
        assertTrue(e.activatable(0).stream().noneMatch(a -> a.uid() == seal.uid), "Jinzo : pas d'activation de Piège");
        MrlBatchFTest.advanceTo(e, 3, Phase.BATTLE);
        ok(e.submit(0, new Action.DeclareAttack(attacker.uid, e.state().player(1).monsters().getFirst().uid)));   // Gravity Bind annulé
    }

    @Test
    void imperialOrderNegatesSpellsAndCostsSevenHundredEachStandby() {
        DuelEngine e = engine();
        faceUp(e, IMPERIAL_ORDER, 1, 0);
        CardInstance mine = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance theirs = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance raigeki = inHand(e, RAIGEKI, 0);
        ok(e.submit(0, new Action.Activate(raigeki.uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, theirs.zone(), "Raigeki annulé sur le Terrain");
        assertEquals(ZoneType.GRAVEYARD, raigeki.zone(), "la Magie est quand même utilisée");
        CardInstance sogen = put(e, SOGEN, 0, ZoneType.FIELD_ZONE, 0);
        sogen.setFaceUp(true);
        assertEquals(1500, atk(e, mine), "Sogen annulé : pas de bonus");
        MrlBatchFTest.advanceTo(e, 2, Phase.MAIN1);
        assertEquals(7300, e.state().player(1).lifePoints(), "700 LP payés pendant la Standby Phase");
    }

    @Test
    void imperialOrderUnderJinzoIsItselfNegated() {
        DuelEngine e = engine();
        faceUp(e, IMPERIAL_ORDER, 1, 0);
        put(e, JINZO, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance theirs = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(inHand(e, RAIGEKI, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, theirs.zone(), "Imperial Order annulé par Jinzo : Raigeki fonctionne");
    }

    @Test
    void worldSuppressionNegatesTheFieldSpellForThisTurnOnly() {
        DuelEngine e = engine();
        CardInstance suppression = setTrap(e, WORLD_SUPPRESSION, 1, 0);
        CardInstance warrior = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance sogen = inHand(e, SOGEN, 0);
        assertTrue(e.activatable(1).isEmpty() || e.activatable(1).stream().noneMatch(x -> x.uid() == suppression.uid),
                "pas d'activation de Magie de Terrain en cours : pas activable");
        ok(e.submit(0, new Action.Activate(sogen.uid, "activate", List.of())));
        assertTrue(e.pendingDecision() instanceof PendingDecision.RespondWindow w && w.player() == 1);
        ok(e.submit(1, new Action.Activate(suppression.uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.FIELD_ZONE, sogen.zone());
        assertEquals(1500, atk(e, warrior), "Sogen annulé pendant ce tour (pas de +200 aux Guerriers)");
        MrlBatchFTest.advanceTo(e, 2, Phase.MAIN1);
        assertEquals(1700, atk(e, warrior), "tour suivant : Sogen s'applique de nouveau");
    }

    @Test
    void mysticProbeCanOnlyAnswerAContinuousSpellActivation() {
        DuelEngine e = engine();
        CardInstance probe = setTrap(e, MYSTIC_PROBE, 1, 0);
        put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(inHand(e, RAIGEKI, 0).uid, "activate", List.of())));
        if (e.pendingDecision() instanceof PendingDecision.RespondWindow w && w.player() == 1)
            assertTrue(e.activatable(1).stream().noneMatch(x -> x.uid() == probe.uid), "Raigeki n'est pas une Magie Continue");
        drain(e);
        ok(e.submit(0, new Action.Activate(inHand(e, INSECT_BARRIER, 0).uid, "activate", List.of())));
        assertTrue(e.activatable(1).stream().anyMatch(x -> x.uid() == probe.uid), "Insect Barrier : Magie Continue");
    }

    @Test
    void armoredGlassNegatesEquipBonuses() {
        DuelEngine e = engine();
        CardInstance warrior = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(inHand(e, LEGENDARY_SWORD, 0).uid, "activate", List.of(warrior.uid))));
        drain(e);
        assertEquals(1800, atk(e, warrior), "Legendary Sword : +300 (Guerrier)");
        CardInstance glass = setTrap(e, ARMORED_GLASS, 0, 1);
        ok(e.submit(0, new Action.Activate(glass.uid, "activate", List.of())));
        drain(e);
        assertEquals(1500, atk(e, warrior), "bonus d'Équipement annulé ce tour");
        MrlBatchFTest.advanceTo(e, 2, Phase.MAIN1);
        assertEquals(1800, atk(e, warrior), "tour suivant : de nouveau actif");
    }

    @Test
    void magicDrainNegatesUnlessTheOpponentDiscardsASpell() {
        DuelEngine e = engine();
        CardInstance drain = setTrap(e, MAGIC_DRAIN, 1, 0);
        CardInstance theirs = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance raigeki = inHand(e, RAIGEKI, 0);
        ok(e.submit(0, new Action.Activate(raigeki.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Activate(drain.uid, "activate", List.of())));
        drain(e);                                                         // le joueur 0 n'a pas d'autre Magie : annulée
        assertEquals(ZoneType.MONSTER_ZONE, theirs.zone(), "Raigeki annulée");
        assertEquals(ZoneType.GRAVEYARD, raigeki.zone());
    }
}
