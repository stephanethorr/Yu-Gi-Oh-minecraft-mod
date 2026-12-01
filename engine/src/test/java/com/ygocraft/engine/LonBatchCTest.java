package com.ygocraft.engine;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.LinkArrow;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.decision.PendingDecision;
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
import static com.ygocraft.engine.TestCards.BEAVER_WARRIOR;
import static org.junit.jupiter.api.Assertions.*;

/** Labyrinth of Nightmare (LON), lot C : procédures par bannissement, Fusions, interdictions d'Invoquer. */
class LonBatchCTest {
    static final CardData SOUL = effect(77527210L, "Soul of Purity and Light", Attribute.LIGHT, MonsterRace.FAIRY, 6, 2000, 1800);
    static final CardData FLAMES = effect(13522325L, "Spirit of Flames", Attribute.FIRE, MonsterRace.PYRO, 4, 1700, 1000);
    static final CardData ROCK = effect(76305638L, "The Rock Spirit", Attribute.EARTH, MonsterRace.ROCK, 4, 1700, 1000);
    static final CardData AQUA = effect(40916023L, "Aqua Spirit", Attribute.WATER, MonsterRace.AQUA, 4, 1600, 1200);
    static final CardData GARUDA = effect(12800777L, "Garuda the Wind Spirit", Attribute.WIND, MonsterRace.WINGED_BEAST, 4, 1600, 1200);
    static final CardData NECROFEAR = effect(31829185L, "Dark Necrofear", Attribute.DARK, MonsterRace.FIEND, 8, 2200, 2800);
    static final CardData GILASAURUS = effect(45894482L, "Gilasaurus", Attribute.EARTH, MonsterRace.DINOSAUR, 3, 1400, 400);
    static final CardData BAZOO = effect(40133511L, "Bazoo the Soul-Eater", Attribute.EARTH, MonsterRace.BEAST, 4, 1600, 900);
    static final CardData KYCOO = effect(88240808L, "Kycoo the Ghost Destroyer", Attribute.DARK, MonsterRace.SPELLCASTER, 4, 1800, 700);
    static final CardData JOWGEN = effect(41855169L, "Jowgen the Spiritualist", Attribute.LIGHT, MonsterRace.SPELLCASTER, 3, 200, 1300);
    static final CardData ILLUSIONS = flip(14644902L, "Summoner of Illusions", Attribute.LIGHT, MonsterRace.SPELLCASTER, 800, 900);
    static final CardData SUPPLY = flip(44072894L, "Supply", Attribute.EARTH, MonsterRace.WARRIOR, 1300, 800);
    static final CardData DEFUSION = CardData.spell(95286165L, "De-Fusion", SpellType.QUICK_PLAY, "");
    static final CardData POLYMERIZATION = CardData.spell(24094653L, "Polymerization", SpellType.NORMAL, "");
    static final CardData REBORN = CardData.spell(83764718L, "Monster Reborn", SpellType.NORMAL, "");
    static final CardData MST = CardData.spell(5318639L, "Mystical Space Typhoon", SpellType.QUICK_PLAY, "");
    static final CardData ZOMBYRA = effect(88472456L, "Zombyra the Dark", Attribute.DARK, MonsterRace.WARRIOR, 4, 2100, 500);
    static final CardData MARYOKUTAI = effect(71466592L, "Maryokutai", Attribute.WATER, MonsterRace.AQUA, 3, 900, 900);
    static final CardData LAST_WARRIOR = CardData.monster(86099788L, "The Last Warrior from Another Planet", new MonsterData(MonsterFrame.FUSION,
            Set.of(), Attribute.EARTH, MonsterRace.WARRIOR, 7, 2350, 2300, 0, 0, Set.<LinkArrow>of(), 0, List.of(88472456L, 71466592L), 0), "");
    static final CardData LIGHT = monster(1011L, "Light", MonsterFrame.NORMAL, Attribute.LIGHT, MonsterRace.FAIRY, 4, 1000, 1000);
    static final CardData FIRE = monster(1012L, "Fire", MonsterFrame.NORMAL, Attribute.FIRE, MonsterRace.PYRO, 4, 1000, 1000);
    static final CardData FIEND = monster(1013L, "Fiend", MonsterFrame.NORMAL, Attribute.DARK, MonsterRace.FIEND, 4, 1000, 1000);
    static final CardData EARTH = monster(1014L, "Earth", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1500, 1000);
    static final CardData BOSS = monster(1015L, "Boss", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 8, 3000, 2500);

    static DuelEngine engine() {
        return LonBatchATest.engine(List.of(SOUL, FLAMES, ROCK, AQUA, GARUDA, NECROFEAR, GILASAURUS, BAZOO, KYCOO, JOWGEN, ILLUSIONS,
                SUPPLY, DEFUSION, POLYMERIZATION, REBORN, ZOMBYRA, MARYOKUTAI, LAST_WARRIOR, LIGHT, FIRE, FIEND, EARTH, BOSS, MST, BEAVER_WARRIOR));
    }

    static SubmitResult procedure(DuelEngine e, int p, CardInstance m) {
        return e.submit(p, new Action.ProcedureSummon(m.uid, List.of(), Action.ANY_ZONE));
    }

    @Test
    void spiritsBanishTheRightMonstersChosenByThePlayer() {
        DuelEngine e = engine();
        CardInstance soul = inHand(e, SOUL, 0);
        CardInstance a = put(e, LIGHT, 0, ZoneType.GRAVEYARD, 0);
        put(e, FIRE, 0, ZoneType.GRAVEYARD, 0);
        put(e, LIGHT, 1, ZoneType.GRAVEYARD, 0);                              // Cimetière adverse : ne compte pas
        assertFalse(e.submit(0, new Action.NormalSummon(soul.uid, List.of(), 0)).accepted());
        assertFalse(procedure(e, 0, soul).accepted(), "un seul monstre LUMIÈRE");
        CardInstance b = put(e, LIGHT, 0, ZoneType.GRAVEYARD, 0), c = put(e, LIGHT, 0, ZoneType.GRAVEYARD, 0);
        ok(procedure(e, 0, soul));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(3, q.candidates().size());
        assertEquals(ZoneType.GRAVEYARD, a.zone(), "rien n'est banni avant le choix");
        ok(e.submit(0, new Action.Select(List.of(b.uid, c.uid))));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, soul.zone());
        assertEquals(ZoneType.BANISHED, b.zone());
        assertEquals(ZoneType.BANISHED, c.zone());
        assertEquals(ZoneType.GRAVEYARD, a.zone());
    }

    @Test
    void battlePhaseBonusesDependOnWhoseTurnItIs() {
        DuelEngine e = engine();
        CardInstance flames = put(e, FLAMES, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance rock = put(e, ROCK, 0, ZoneType.MONSTER_ZONE, 1);
        put(e, SOUL, 0, ZoneType.MONSTER_ZONE, 2);
        CardInstance theirs = put(e, EARTH, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        assertEquals(1700, e.effectiveAtk(flames));
        assertEquals(2000, e.effectiveAtk(rock));
        assertEquals(1200, e.effectiveAtk(theirs));
        toBattleStep(e, 3);
        assertEquals(2000, e.effectiveAtk(flames));
        assertEquals(1700, e.effectiveAtk(rock));
        assertEquals(1500, e.effectiveAtk(theirs));
    }

    @Test
    void aquaSpiritLocksThePositionAndGarudaTurnsAtTheEnd() {
        DuelEngine e = engine();
        put(e, AQUA, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance theirs = put(e, EARTH, 1, ZoneType.MONSTER_ZONE, 0);
        advanceTo(e, 2, Phase.MAIN1);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, theirs.position());
        assertFalse(e.submit(1, new Action.ChangePosition(theirs.uid)).accepted(), "position bloquée ce tour-ci");

        DuelEngine f = engine();
        put(f, GARUDA, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance target = put(f, EARTH, 1, ZoneType.MONSTER_ZONE, 0);
        for (int i = 0; i < 60 && !(f.pendingDecision() instanceof PendingDecision.PlaceTrigger); i++) {
            if (f.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(f.submit(w.player(), new Action.Pass()));
            else ok(f.submit(f.state().turnPlayer(), new Action.NextPhase()));
        }
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, f.pendingDecision());
        assertEquals(2, f.state().turnNumber());
        ok(f.submit(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of(target.uid))));
        drain(f);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, target.position());
    }

    @Test
    void darkNecrofearPossessesAMonsterWhileEquipped() {
        DuelEngine e = engine();
        CardInstance necro = put(e, NECROFEAR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance boss = put(e, BOSS, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(boss.uid, necro.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, necro.zone());
        for (int i = 0; i < 40 && !(e.pendingDecision() instanceof PendingDecision.PlaceTrigger); i++) {
            if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else ok(e.submit(e.state().turnPlayer(), new Action.NextPhase()));
        }
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, e.pendingDecision());
        assertFalse(t.optional());
        ok(e.submit(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of(boss.uid))));
        drain(e);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, necro.zone());
        assertEquals(0, necro.controller());
        assertEquals(0, boss.controller(), "contrôle pris");
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(0, boss.controller(), "pas seulement jusqu'à la fin du tour");
        play(e, 0, inHand(e, MST, 0), necro);
        assertEquals(ZoneType.GRAVEYARD, necro.zone());
        assertEquals(1, boss.controller(), "Dark Necrofear partie : le contrôle revient");
    }

    @Test
    void darkNecrofearNeedsThreeFiendsInItsOwnGraveyard() {
        DuelEngine e = engine();
        CardInstance necro = inHand(e, NECROFEAR, 0);
        put(e, FIEND, 0, ZoneType.GRAVEYARD, 0);
        put(e, FIEND, 0, ZoneType.GRAVEYARD, 0);
        put(e, LIGHT, 0, ZoneType.GRAVEYARD, 0);
        put(e, FIEND, 1, ZoneType.GRAVEYARD, 0);
        assertFalse(procedure(e, 0, necro).accepted(), "2 Démons seulement");
        put(e, FIEND, 0, ZoneType.GRAVEYARD, 0);
        ok(procedure(e, 0, necro));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, necro.zone());
        assertTrue(necro.properlySummoned());
        assertEquals(3, e.state().player(0).banished().size());
    }

    @Test
    void gilasaurusLetsTheOpponentSummonOnlyWhenItUsedItsProcedure() {
        DuelEngine e = engine();
        CardInstance theirs = put(e, EARTH, 1, ZoneType.GRAVEYARD, 0);
        ok(e.submit(0, new Action.NormalSummon(inHand(e, GILASAURUS, 0).uid, List.of(), 0)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, theirs.zone(), "Invoqué Normalement : pas d'effet");
        CardInstance second = inHand(e, GILASAURUS, 0);
        ok(procedure(e, 0, second));
        boolean asked = false;
        for (int i = 0; i < 20; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.PlaceTrigger t) ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
            else if (d instanceof PendingDecision.SelectCards q) {
                if (!q.isOption()) {
                    asked = true;
                    assertEquals(1, q.player(), "c'est l'adversaire qui choisit");
                    assertEquals(0, q.min(), "il peut refuser");
                }
                ok(e.submit(q.player(), new Action.Select(q.candidates().subList(0, 1))));
            } else break;
        }
        assertTrue(asked);
        assertEquals(ZoneType.MONSTER_ZONE, theirs.zone());
        assertEquals(1, theirs.controller());
    }

    @Test
    void bazooGainsAtkUntilTheEndOfTheOpponentsTurnAndKycooForbidsIt() {
        DuelEngine e = engine();
        CardInstance bazoo = put(e, BAZOO, 0, ZoneType.MONSTER_ZONE, 0);
        for (int i = 0; i < 4; i++) put(e, EARTH, 0, ZoneType.GRAVEYARD, 0);
        use(e, 0, bazoo, "souls");
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(1, q.min());
        assertEquals(3, q.max());
        ok(e.submit(0, new Action.Select(q.candidates().subList(0, 2))));
        drain(e);
        assertEquals(2200, e.effectiveAtk(bazoo));
        assertFalse(canActivate(e, 0, bazoo), "une fois par tour");
        advanceTo(e, 2, Phase.MAIN1);
        assertEquals(2200, e.effectiveAtk(bazoo), "encore pendant le tour adverse");
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(1600, e.effectiveAtk(bazoo));
        assertTrue(canActivate(e, 0, bazoo));
        put(e, KYCOO, 1, ZoneType.MONSTER_ZONE, 0);
        assertFalse(canActivate(e, 0, bazoo), "Kycoo adverse : impossible de bannir du Cimetière");
        assertFalse(procedure(e, 0, inHand(e, ROCK, 0)).accepted());
    }

    @Test
    void kycooBanishesUpToTwoMonstersAfterBattleDamage() {
        DuelEngine e = engine();
        CardInstance kycoo = put(e, KYCOO, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance a = put(e, EARTH, 0, ZoneType.GRAVEYARD, 0), b = put(e, EARTH, 0, ZoneType.GRAVEYARD, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(kycoo.uid, Action.DeclareAttack.DIRECT)));
        for (int i = 0; i < 12 && !(e.pendingDecision() instanceof PendingDecision.PlaceTrigger); i++)
            if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, e.pendingDecision());
        assertEquals(2, t.trigger().maxTargets());
        ok(e.submit(1, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of(a.uid, b.uid))));
        drain(e);
        assertEquals(6200, lp(e, 0));
        assertEquals(ZoneType.BANISHED, a.zone());
        assertEquals(ZoneType.BANISHED, b.zone());
    }

    @Test
    void jowgenDestroysSpecialSummonsAndForbidsThem() {
        DuelEngine e = engine();
        CardInstance special = put(e, EARTH, 1, ZoneType.GRAVEYARD, 0);
        play(e, 0, inHand(e, REBORN, 0), special);
        assertEquals(ZoneType.MONSTER_ZONE, special.zone());
        CardInstance normal = inHand(e, EARTH, 0);
        ok(e.submit(0, new Action.NormalSummon(normal.uid, List.of(), 3)));
        drain(e);
        CardInstance jowgen = put(e, JOWGEN, 0, ZoneType.MONSTER_ZONE, 4);
        int hand = e.state().player(0).hand().size();
        CardInstance gila = inHand(e, GILASAURUS, 0);
        assertEquals(DuelEngine.E_SUMMON_FORBIDDEN, procedure(e, 0, gila).errorKey());
        use(e, 0, jowgen, "purge");
        drain(e);
        assertEquals(hand, e.state().player(0).hand().size(), "1 carte défaussée au hasard");
        assertEquals(ZoneType.GRAVEYARD, special.zone());
        assertEquals(ZoneType.MONSTER_ZONE, normal.zone(), "Invoqué Normalement");
        CardInstance reborn = inHand(e, REBORN, 0);
        assertFalse(canActivate(e, 0, reborn), "aucun monstre ne peut être Invoqué Spécialement");
    }

    /** Invoque The Last Warrior par Fusion (Zombyra + Maryokutai depuis la main). */
    static CardInstance fuseLastWarrior(DuelEngine e) {
        CardInstance fusion = e.state().createCard(LAST_WARRIOR, 0, ZoneType.EXTRA_DECK);
        CardInstance zombyra = inHand(e, ZOMBYRA, 0), mary = inHand(e, MARYOKUTAI, 0);
        use(e, 0, inHand(e, POLYMERIZATION, 0), "activate");
        for (int i = 0; i < 20; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.PlaceTrigger t) ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
            else if (d instanceof PendingDecision.SelectCards q)
                ok(e.submit(0, new Action.Select(q.candidates().contains(zombyra.uid) && q.min() == 2 ? List.of(zombyra.uid, mary.uid)
                        : q.candidates().contains(zombyra.uid) ? List.of(zombyra.uid)
                        : q.candidates().contains(mary.uid) ? List.of(mary.uid) : q.candidates().subList(0, Math.max(1, q.min())))));
            else break;
        }
        assertEquals(ZoneType.MONSTER_ZONE, fusion.zone());
        return fusion;
    }

    @Test
    void lastWarriorIsAloneAndForbidsSummonsButNotSets() {
        DuelEngine e = engine();
        CardInstance other = put(e, EARTH, 0, ZoneType.MONSTER_ZONE, 4);
        fuseLastWarrior(e);
        assertEquals(ZoneType.GRAVEYARD, other.zone(), "vos autres monstres sont détruits");
        CardInstance m = inHand(e, EARTH, 0);
        assertEquals(DuelEngine.E_SUMMON_FORBIDDEN, e.submit(0, new Action.NormalSummon(m.uid, List.of(), 3)).errorKey());
        CardInstance hidden = faceDown(e, EARTH, 0, 3);
        assertEquals(DuelEngine.E_SUMMON_FORBIDDEN, e.submit(0, new Action.FlipSummon(hidden.uid)).errorKey());
        ok(e.submit(0, new Action.SetMonster(m.uid, List.of(), 2)));
    }

    @Test
    void deFusionReturnsTheFusionAndItsMaterials() {
        DuelEngine e = engine();
        CardInstance fusion = fuseLastWarrior(e);
        use(e, 0, inHand(e, DEFUSION, 0), "activate", fusion);
        drain(e);                                                            // option 0 = oui, en position d'Attaque
        assertEquals(ZoneType.EXTRA_DECK, fusion.zone());
        assertEquals(java.util.Set.of(ZOMBYRA.id(), MARYOKUTAI.id()), e.state().player(0).monsters().stream().map(m -> m.data.id())
                .collect(java.util.stream.Collectors.toSet()), "The Last Warrior est parti : il n'interdit plus rien");
    }

    @Test
    void deFusionDoesNotSummonWhenAMaterialIsNoLongerInTheGraveyard() {
        DuelEngine e = engine();
        CardInstance fusion = fuseLastWarrior(e);
        CardInstance zombyra = e.state().player(0).graveyard().stream().filter(c -> c.data.id() == ZOMBYRA.id()).findFirst().orElseThrow();
        e.state().moveCard(zombyra, ZoneType.BANISHED, 0, -1);
        use(e, 0, inHand(e, DEFUSION, 0), "activate", fusion);
        drain(e);
        assertEquals(ZoneType.EXTRA_DECK, fusion.zone());
        assertTrue(e.state().player(0).monsters().isEmpty());
    }

    @Test
    void supplyReturnsOnlyFusionMaterials() {
        DuelEngine e = engine();
        CardInstance old = put(e, EARTH, 0, ZoneType.GRAVEYARD, 0);
        CardInstance fusion = fuseLastWarrior(e);
        e.state().moveCard(fusion, ZoneType.BANISHED, 0, -1);
        CardInstance supply = faceDown(e, SUPPLY, 0, 3);
        ok(e.submit(0, new Action.FlipSummon(supply.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, old.zone());
        assertTrue(e.state().player(0).hand().stream().anyMatch(c -> c.data.id() == ZOMBYRA.id()));
        assertTrue(e.state().player(0).hand().stream().anyMatch(c -> c.data.id() == MARYOKUTAI.id()));
    }

    @Test
    void summonerOfIllusionsBorrowsAFusionUntilTheEndPhase() {
        DuelEngine e = engine();
        CardInstance fusion = e.state().createCard(LAST_WARRIOR, 0, ZoneType.EXTRA_DECK);
        CardInstance fodder = put(e, EARTH, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance summoner = faceDown(e, ILLUSIONS, 0, 0);
        ok(e.submit(0, new Action.FlipSummon(summoner.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, fodder.zone());
        assertEquals(ZoneType.MONSTER_ZONE, fusion.zone());
        advanceTo(e, 2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, fusion.zone());
        assertFalse(fusion.properlySummoned(), "ne peut pas être ressuscitée ensuite");
    }
}
