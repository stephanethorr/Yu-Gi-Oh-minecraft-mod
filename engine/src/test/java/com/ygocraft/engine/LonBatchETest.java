package com.ygocraft.engine;

import com.ygocraft.cards.lon.LonScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.LinkArrow;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.LonBatchATest.canActivate;
import static com.ygocraft.engine.LonBatchATest.effect;
import static com.ygocraft.engine.LonBatchATest.faceDown;
import static com.ygocraft.engine.LonBatchATest.flip;
import static com.ygocraft.engine.LonBatchATest.inHand;
import static com.ygocraft.engine.LonBatchATest.lp;
import static com.ygocraft.engine.LonBatchATest.play;
import static com.ygocraft.engine.LonBatchATest.toBattleStep;
import static com.ygocraft.engine.LonBatchATest.use;
import static com.ygocraft.engine.MrdBatchATest.ok;
import static com.ygocraft.engine.MrdBatchATest.put;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.PsvBatchATest.monster;
import static com.ygocraft.engine.PsvBatchCTest.activateWhenPossible;
import static com.ygocraft.engine.PsvBatchCTest.faceUp;
import static com.ygocraft.engine.PsvBatchCTest.setTrap;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Labyrinth of Nightmare (LON), lot E : Jetons, Fusion Gate, Bait Doll, Spirit Elimination ; déclencheur sans cible. */
class LonBatchETest {
    static final CardData MACHINE = CardData.spell(21770260L, "Jam Breeding Machine", SpellType.CONTINUOUS, "");
    static final CardData GATE = CardData.spell(33550694L, "Fusion Gate", SpellType.FIELD, "");
    static final CardData DOLL = CardData.spell(7165085L, "Bait Doll", SpellType.NORMAL, "");
    static final CardData ELIMINATION = CardData.spell(69832741L, "Spirit Elimination", SpellType.NORMAL, "");
    static final CardData JAR = CardData.trap(83968380L, "Jar of Greed", TrapType.NORMAL, "");
    static final CardData CYLINDER = CardData.trap(62279055L, "Magic Cylinder", TrapType.NORMAL, "");
    static final CardData POT = CardData.spell(55144522L, "Pot of Greed", SpellType.NORMAL, "");
    static final CardData MST = CardData.spell(5318639L, "Mystical Space Typhoon", SpellType.QUICK_PLAY, "");
    static final CardData ROCK = effect(76305638L, "The Rock Spirit", Attribute.EARTH, MonsterRace.ROCK, 4, 1700, 1000);
    static final CardData ZOMBYRA = effect(88472456L, "Zombyra the Dark", Attribute.DARK, MonsterRace.WARRIOR, 4, 2100, 500);
    static final CardData MARYOKUTAI = effect(71466592L, "Maryokutai", Attribute.WATER, MonsterRace.AQUA, 3, 900, 900);
    static final CardData LAST_WARRIOR = CardData.monster(86099788L, "The Last Warrior from Another Planet", new MonsterData(MonsterFrame.FUSION,
            Set.of(), Attribute.EARTH, MonsterRace.WARRIOR, 7, 2350, 2300, 0, 0, Set.<LinkArrow>of(), 0, List.of(88472456L, 71466592L), 0), "");
    static final CardData EARTH = monster(1014L, "Earth", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1500, 1000);

    static DuelEngine engine() {
        return LonBatchATest.engine(List.of(MACHINE, GATE, DOLL, ELIMINATION, JAR, CYLINDER, POT, MST, ROCK, ZOMBYRA, MARYOKUTAI,
                LAST_WARRIOR, EARTH, BEAVER_WARRIOR));
    }

    @Test
    void jamBreedingMachineMakesTokensThatVanishAndForbidsOtherSummons() {
        DuelEngine e = engine();
        CardInstance machine = inHand(e, MACHINE, 0);
        play(e, 0, machine);
        CardInstance m = inHand(e, EARTH, 0);
        assertEquals(DuelEngine.E_SUMMON_FORBIDDEN, e.submit(0, new Action.NormalSummon(m.uid, List.of(), 0)).errorKey());
        ok(e.submit(0, new Action.SetMonster(m.uid, List.of(), 4)));
        advanceTo(e, 2, Phase.MAIN1);
        ok(e.submit(1, new Action.NormalSummon(inHand(e, EARTH, 1).uid, List.of(), 0)));       // l'adversaire n'est pas concerné
        drain(e);
        advanceTo(e, 3, Phase.MAIN1);
        CardInstance token = e.state().player(0).monsters().stream().filter(CardInstance::isToken).findFirst().orElseThrow();
        assertEquals(BattlePosition.FACE_UP_ATTACK, token.position());
        assertEquals(LonScripts.SLIME_TOKEN.id(), token.data.id());
        assertEquals(500, e.effectiveAtk(token));
        int uid = token.uid;
        toBattleStep(e, 4);
        CardInstance attacker = e.state().player(1).monsters().getFirst();
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, uid)));
        drain(e);
        assertEquals(8000 - 1000, lp(e, 0));
        assertTrue(e.state().allCards().stream().noneMatch(c -> c.uid == uid), "le Jeton n'existe plus");
        assertTrue(e.state().player(0).graveyard().stream().noneMatch(CardInstance::isToken));
        assertTrue(e.state().player(0).banished().isEmpty());
    }

    @Test
    void fusionGateWorksForTheTurnPlayerOnBothSides() {
        DuelEngine e = engine();
        CardInstance gate = put(e, GATE, 0, ZoneType.FIELD_ZONE, 0);
        gate.setFaceUp(true);
        CardInstance fusion = e.state().createCard(LAST_WARRIOR, 1, ZoneType.EXTRA_DECK);
        CardInstance zombyra = inHand(e, ZOMBYRA, 1), mary = inHand(e, MARYOKUTAI, 1);
        assertFalse(canActivate(e, 0, gate), "pas de Fusion possible pour le joueur 0");
        assertFalse(canActivate(e, 1, gate), "pas le tour du joueur 1");
        advanceTo(e, 2, Phase.MAIN1);
        assertTrue(canActivate(e, 1, gate), "Fusion Gate adverse utilisable par le joueur du tour");
        use(e, 1, gate, "gate");
        for (int i = 0; i < 20; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.PlaceTrigger t) ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
            else if (d instanceof PendingDecision.SelectCards q) {
                assertEquals(1, q.player());
                ok(e.submit(1, new Action.Select(q.candidates().subList(0, q.min()))));
            } else break;
        }
        assertEquals(ZoneType.MONSTER_ZONE, fusion.zone());
        assertEquals(1, fusion.controller());
        assertEquals(ZoneType.BANISHED, zombyra.zone(), "Matériels bannis, pas envoyés au Cimetière");
        assertEquals(ZoneType.BANISHED, mary.zone());
    }

    @Test
    void baitDollForcesACorrectlyTimedTrap() {
        DuelEngine e = engine();
        CardInstance jar = setTrap(e, JAR, 1, 0);
        jar.setTurnPlaced(e.state().turnNumber());                  // Posé ce tour-ci : normalement pas activable
        int theirs = e.state().player(1).hand().size(), deck = e.state().player(0).deck().size();
        use(e, 0, inHand(e, DOLL, 0), "activate", jar);
        drain(e);                                                   // forcée : résolue avec Bait Doll, sans chaîne
        assertEquals(theirs + 1, e.state().player(1).hand().size(), "Jar of Greed s'est résolue");
        assertEquals(ZoneType.GRAVEYARD, jar.zone());
        assertEquals(deck + 1, e.state().player(0).deck().size(), "Bait Doll est mélangée dans le Deck");
        assertTrue(e.state().player(0).deck().stream().anyMatch(c -> c.data.id() == DOLL.id()));
        assertTrue(e.state().player(0).spellTraps().isEmpty());
        assertTrue(e.state().player(0).graveyard().stream().noneMatch(c -> c.data.id() == DOLL.id()));
    }

    @Test
    void baitDollDestroysABadlyTimedTrapAndLeavesSpellsFaceDown() {
        DuelEngine e = engine();
        CardInstance cylinder = setTrap(e, CYLINDER, 1, 0);
        CardInstance spell = setTrap(e, POT, 1, 1);
        SubmitResult last = e.submit(0, new Action.Activate(inHand(e, DOLL, 0).uid, "activate", List.of(cylinder.uid)));
        ok(last);
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, cylinder.zone(), "pas d'attaque : mauvais moment");
        play(e, 0, inHand(e, DOLL, 0), spell);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, spell.zone());
        assertFalse(spell.isFaceUp());
    }

    @Test
    void spiritEliminationUsesFieldMonstersInsteadOfTheGraveyardThisTurn() {
        DuelEngine e = engine();
        CardInstance dead = put(e, EARTH, 0, ZoneType.GRAVEYARD, 0);
        CardInstance field = put(e, EARTH, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance rock = inHand(e, ROCK, 0);
        play(e, 0, inHand(e, ELIMINATION, 0));
        ok(e.submit(0, new Action.ProcedureSummon(rock.uid, List.of(), Action.ANY_ZONE)));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(List.of(field.uid), q.candidates());
        ok(e.submit(0, new Action.Select(q.candidates())));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, rock.zone());
        assertEquals(ZoneType.BANISHED, field.zone());
        assertEquals(ZoneType.GRAVEYARD, dead.zone());
        advanceTo(e, 3, Phase.MAIN1);
        CardInstance second = inHand(e, ROCK, 0);
        ok(e.submit(0, new Action.ProcedureSummon(second.uid, List.of(), Action.ANY_ZONE)));
        q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(List.of(dead.uid), q.candidates(), "seulement pendant le tour où elle est jouée");
    }

    /** Blocage trouvé par les duels de bots : un effet FLIP obligatoire dont la seule cible a disparu avant d'être placé. */
    @Test
    void aMandatoryTriggerWithoutAnyTargetLeftDoesNotBlockTheDuel() {
        CardData flipper = flip(1201L, "Flipper", Attribute.EARTH, MonsterRace.ROCK, 100, 2000);
        CardData punch = CardData.trap(5616412L, "Destruction Punch", TrapType.NORMAL, "");
        CardScriptRegistry scripts = new CardScriptRegistry();
        LonScripts.registerAll(scripts);
        scripts.register(SimpleScript.of(flipper.id(), EffectDefinition.builder("flip", EffectType.FLIP)
                .target(EffectParts.Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> ctx.destroy(ctx.target(0))).build()));
        DuelEngine e = new DuelEngine(mapRepo(flipper, punch, EARTH, BEAVER_WARRIOR), scripts, DuelConfig.STANDARD, 47L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        CardInstance trap = setTrap(e, punch, 0, 0);
        CardInstance hidden = faceDown(e, flipper, 0, 0);
        CardInstance attacker = put(e, EARTH, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, hidden.uid)));
        activateWhenPossible(e, 0, trap, List.of());
        for (int i = 0; i < 20 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
        if (e.pendingDecision() instanceof PendingDecision.PlaceTrigger t)        // FLIP résolu avant la fin de la Damage Step
            ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of(attacker.uid))));
        for (int i = 0; i < 20 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
        assertEquals(ZoneType.GRAVEYARD, attacker.zone(), "détruit à la fin de la Damage Step");
        assertInstanceOf(PendingDecision.OpenGameState.class, e.pendingDecision(), "le duel continue");
        advanceTo(e, 3, Phase.MAIN1);
        faceUp(e, punch, 0, 4);
    }
}
