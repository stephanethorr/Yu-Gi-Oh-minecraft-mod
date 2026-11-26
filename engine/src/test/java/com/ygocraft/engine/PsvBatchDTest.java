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
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.PsvBatchATest.monster;
import static com.ygocraft.engine.PsvBatchCTest.setTrap;
import static com.ygocraft.engine.PsvBatchCTest.faceUp;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pharaoh's Servant (PSV), lot D : phases / tours sautés, Équipements particuliers, résurrections liées. */
class PsvBatchDTest {
    static final CardData TIME_SEAL = CardData.trap(35316708L, "Time Seal", TrapType.NORMAL, "");
    static final CardData LAWBOOK = CardData.trap(23471572L, "Solomon's Lawbook", TrapType.NORMAL, "");
    static final CardData GAMBLE = CardData.trap(37313786L, "Gamble", TrapType.NORMAL, "");
    static final CardData SEVEN = CardData.spell(86198326L, "7 Completed", SpellType.EQUIP, "");
    static final CardData INVITATION = monster(52675689L, "Invitation to a Dark Sleep", MonsterFrame.EFFECT, Attribute.DARK, MonsterRace.SPELLCASTER, 5, 1500, 1800);
    static final CardData GEARFRIED = monster(423705L, "Gearfried the Iron Knight", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1800, 1600);
    static final CardData TYPE_ZERO = CardData.trap(21237481L, "Type Zero Magic Crusher", TrapType.CONTINUOUS, "");
    static final CardData DUST_TORNADO = CardData.trap(60082869L, "Dust Tornado", TrapType.NORMAL, "");
    static final CardData PREMATURE = CardData.spell(70828912L, "Premature Burial", SpellType.EQUIP, "");
    static final CardData CALL = CardData.trap(97077563L, "Call of the Haunted", TrapType.CONTINUOUS, "");
    static final CardData RECOVERY = CardData.spell(93108433L, "Monster Recovery", SpellType.QUICK_PLAY, "");
    static final CardData MACHINE = monster(931L, "Machine", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.MACHINE, 4, 1600, 1000);
    static final CardData NORMAL = monster(932L, "Normal", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1800, 1000);
    static final CardData SPELL = CardData.spell(12580477L, "Raigeki", SpellType.NORMAL, "");
    static final CardData MST = CardData.spell(5318639L, "Mystical Space Typhoon", SpellType.QUICK_PLAY, "");
    static final CardData DARK_HOLE = CardData.spell(53129443L, "Dark Hole", SpellType.NORMAL, "");
    static final CardData AXE = CardData.spell(97687912L, "Fairy Meteor Crush", SpellType.EQUIP, "");   // Équipement sans autre effet

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(TIME_SEAL, LAWBOOK, GAMBLE, SEVEN, INVITATION, GEARFRIED, TYPE_ZERO, DUST_TORNADO, PREMATURE,
                CALL, RECOVERY, MACHINE, NORMAL, SPELL, MST, DARK_HOLE, AXE, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 17L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    static int atk(DuelEngine e, CardInstance c) {
        return e.viewFor(0).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow().atk();
    }

    @Test
    void timeSealSkipsTheOpponentsNextDraw() {
        DuelEngine e = engine();
        ok(e.submit(0, new Action.Activate(setTrap(e, TIME_SEAL, 0, 0).uid, "activate", List.of())));
        drain(e);
        int hand1 = e.state().player(1).hand().size();
        MrlBatchFTest.advanceTo(e, 2, Phase.MAIN1);
        assertEquals(hand1, e.state().player(1).hand().size(), "pas de pioche au tour 2");
        MrlBatchFTest.advanceTo(e, 4, Phase.MAIN1);
        assertEquals(hand1 + 1, e.state().player(1).hand().size(), "une seule pioche sautée");
    }

    @Test
    void solomonsLawbookSkipsYourNextStandbyPhase() {
        DuelEngine e = engine();
        put(e, CardData.trap(1918087L, "Minor Goblin Official", TrapType.CONTINUOUS, ""), 1, ZoneType.SPELL_TRAP_ZONE, 0).setFaceUp(true);
        ok(e.submit(0, new Action.Activate(setTrap(e, LAWBOOK, 0, 0).uid, "activate", List.of())));
        drain(e);
        // Minor Goblin Official (adverse) inflige 500 pendant CHACUNE de vos Standby Phases : la vôtre est sautée au tour 3
        MrlBatchFTest.advanceTo(e, 3, Phase.MAIN1);
        assertEquals(8000, e.state().player(0).lifePoints(), "Standby Phase du tour 3 sautée");
        MrlBatchFTest.advanceTo(e, 5, Phase.MAIN1);
        assertEquals(7500, e.state().player(0).lifePoints(), "seulement la suivante : celle du tour 5 a lieu");
    }

    @Test
    void gambleWrongCallSkipsYourNextTurn() {
        DuelEngine e = engine();
        CardInstance gamble = setTrap(e, GAMBLE, 0, 0);
        assertTrue(e.activatable(0).stream().noneMatch(a -> a.uid() == gamble.uid), "l'adversaire a moins de 6 cartes");
        while (e.state().player(1).hand().size() < 6) inHand(e, NORMAL, 1);
        while (e.state().player(0).hand().size() > 2) e.state().moveCard(e.state().player(0).hand().getFirst(), ZoneType.GRAVEYARD, 0, -1);
        ok(e.submit(0, new Action.Activate(gamble.uid, "activate", List.of())));
        // annonce : « Face » (option 0) ; le résultat du lancer dépend de la graine
        PendingDecision d = e.pendingDecision();
        assertTrue(d instanceof PendingDecision.RespondWindow || d instanceof PendingDecision.SelectCards, String.valueOf(d));
        drain(e);
        boolean won = e.state().player(0).hand().size() == 5;
        MrlBatchFTest.advanceTo(e, 2, Phase.MAIN1);
        MrlBatchFTest.advanceTo(e, 3, Phase.MAIN1);
        assertEquals(won ? 0 : 1, e.state().turnPlayer(), won ? "pari gagné : main de 5, tour normal" : "pari perdu : tour 3 sauté, l'adversaire rejoue");
    }

    @Test
    void sevenCompletedEquipsOnlyMachinesAndGivesTheChosenStat() {
        DuelEngine e = engine();
        CardInstance warrior = put(e, NORMAL, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance machine = put(e, MACHINE, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance seven = inHand(e, SEVEN, 0);
        assertFalse(e.submit(0, new Action.Activate(seven.uid, "activate", List.of(warrior.uid))).accepted(), "Machines seulement");
        ok(e.submit(0, new Action.Activate(seven.uid, "activate", List.of(machine.uid))));
        drain(e);                                                        // option 0 : ATK
        assertEquals(2300, atk(e, machine));
    }

    @Test
    void invitationToADarkSleepStopsTheChosenMonsterFromAttacking() {
        DuelEngine e = engine();
        CardInstance tribute = put(e, NORMAL, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance foe = put(e, NORMAL, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance other = put(e, MACHINE, 1, ZoneType.MONSTER_ZONE, 1);
        CardInstance inv = inHand(e, INVITATION, 0);
        ok(e.submit(0, new Action.NormalSummon(inv.uid, List.of(tribute.uid))));
        for (int i = 0; i < 20; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.PlaceTrigger t) { ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of(foe.uid)))); continue; }
            if (d instanceof PendingDecision.RespondWindow w) { ok(e.submit(w.player(), new Action.Pass())); continue; }
            break;
        }
        drain(e);
        MrlBatchFTest.advanceTo(e, 2, Phase.BATTLE);
        assertFalse(e.submit(1, new Action.DeclareAttack(foe.uid, inv.uid)).accepted(), "le monstre choisi ne peut pas attaquer");
        ok(e.submit(1, new Action.DeclareAttack(other.uid, inv.uid)));
    }

    @Test
    void gearfriedDestroysEquipCards() {
        DuelEngine e = engine();
        CardInstance gear = put(e, GEARFRIED, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance axe = inHand(e, AXE, 0);
        ok(e.submit(0, new Action.Activate(axe.uid, "activate", List.of(gear.uid))));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, axe.zone(), "l'Équipement est détruit");
    }

    @Test
    void typeZeroMagicCrusherBurnsForEachDiscardedSpell() {
        DuelEngine e = engine();
        CardInstance zero = faceUp(e, TYPE_ZERO, 0, 0);
        CardInstance spell = inHand(e, SPELL, 0);
        ok(e.submit(0, new Action.Activate(zero.uid, "crush", List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, spell.zone());
        assertEquals(7500, e.state().player(1).lifePoints());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zero.zone(), "reste sur le Terrain");
    }

    @Test
    void dustTornadoDestroysThenSetsFromHand() {
        DuelEngine e = engine();
        CardInstance tornado = setTrap(e, DUST_TORNADO, 0, 0);
        CardInstance target = setTrap(e, TIME_SEAL, 1, 0);
        CardInstance mst = inHand(e, MST, 0);
        ok(e.submit(0, new Action.Activate(tornado.uid, "activate", List.of(target.uid))));
        for (int i = 0; i < 20; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.SelectCards x) { ok(e.submit(x.player(), new Action.Select(List.of(mst.uid)))); continue; }
            if (d instanceof PendingDecision.RespondWindow w) { ok(e.submit(w.player(), new Action.Pass())); continue; }
            break;
        }
        assertEquals(ZoneType.GRAVEYARD, target.zone());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, mst.zone());
        assertFalse(mst.isFaceUp(), "Posée face verso");
    }

    @Test
    void prematureBurialRevivesAndTheMonsterDiesWithIt() {
        DuelEngine e = engine();
        CardInstance dead = put(e, NORMAL, 0, ZoneType.GRAVEYARD, 0);
        CardInstance burial = inHand(e, PREMATURE, 0);
        ok(e.submit(0, new Action.Activate(burial.uid, "activate", List.of(dead.uid))));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, dead.zone());
        assertEquals(7200, e.state().player(0).lifePoints(), "800 LP payés");
        ok(e.submit(0, new Action.Activate(inHand(e, MST, 0).uid, "activate", List.of(burial.uid))));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, burial.zone());
        assertEquals(ZoneType.GRAVEYARD, dead.zone(), "détruit avec Premature Burial");
    }

    @Test
    void callOfTheHauntedLinksTheTrapAndTheMonster() {
        DuelEngine e = engine();
        CardInstance dead = put(e, NORMAL, 0, ZoneType.GRAVEYARD, 0);
        CardInstance call = setTrap(e, CALL, 0, 0);
        ok(e.submit(0, new Action.Activate(call.uid, "activate", List.of(dead.uid))));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, dead.zone());
        assertEquals(BattlePosition.FACE_UP_ATTACK, dead.position());
        // le piège quitte le Terrain → le monstre est détruit
        ok(e.submit(0, new Action.Activate(inHand(e, MST, 0).uid, "activate", List.of(call.uid))));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, dead.zone());
        // l'inverse : le monstre détruit → le piège aussi
        CardInstance dead2 = put(e, MACHINE, 0, ZoneType.GRAVEYARD, 0);
        CardInstance call2 = setTrap(e, CALL, 0, 1);
        ok(e.submit(0, new Action.Activate(call2.uid, "activate", List.of(dead2.uid))));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, dead2.zone());
        ok(e.submit(0, new Action.Activate(inHand(e, DARK_HOLE, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, dead2.zone());
        assertEquals(ZoneType.GRAVEYARD, call2.zone(), "le monstre détruit entraîne Call of the Haunted");
    }

    @Test
    void monsterRecoveryShufflesTheMonsterAndHandThenRedraws() {
        DuelEngine e = engine();
        CardInstance mine = put(e, NORMAL, 0, ZoneType.MONSTER_ZONE, 0);
        int hand = e.state().player(0).hand().size();
        CardInstance recovery = inHand(e, RECOVERY, 0);
        ok(e.submit(0, new Action.Activate(recovery.uid, "activate", List.of(mine.uid))));
        drain(e);
        assertTrue(e.state().player(0).monsters().isEmpty(), "le monstre est mélangé dans le Deck");
        assertEquals(hand, e.state().player(0).hand().size(), "autant de cartes piochées que remises");
        assertTrue(e.state().player(0).deck().stream().anyMatch(c -> c.data.id() == NORMAL.id()));
    }
}
