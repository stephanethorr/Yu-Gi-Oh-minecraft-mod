package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CBLZ / SDOK, lot D (ABYR) : Brotherhood of the Fire Fist, Fire Formation, Hazy, Fire King. */
class AbyrDTest {
    private static final String F = "Brotherhood of the Fire Fist - ";
    private static final String TENSU = "Fire Formation - Tensu", TENKI = "Fire Formation - Tenki",
            TENSEN = "Fire Formation - Tensen", TENKEN = "Fire Formation - Tenken", SEITO = "Ultimate Fire Formation - Seito";

    private static RealDuel start() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static CardInstance card(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    private static void quietly(RealDuel d) { d.settle(); }

    private static boolean offered(RealDuel d, int p, CardInstance c, String key) { return d.offer(p, c, key).isPresent(); }

    private static void act(RealDuel d, CardInstance c, String key, CardInstance... targets) {
        d.activate(0, c, key, targets);
        d.settle();
    }

    private static List<String> names(List<CardInstance> l) { return l.stream().map(c -> c.data.name()).toList(); }

    private static List<String> backrow(RealDuel d, int p) { return names(d.e.state().player(p).spellTraps()); }

    private static boolean special(RealDuel d, int p, CardInstance c) {
        return d.submit(p, new Action.ProcedureSummon(c.uid, List.of(), Action.ANY_ZONE)).accepted();
    }

    private static void destroyByEffect(RealDuel d, CardInstance victim) {
        CardInstance fissure = d.hand("Mystical Space Typhoon", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
    }

    // ------------------------------------------------------------------ Fire Fist

    @Test
    void hawkSetsAFormationSpellWhenTheOpponentDestroysItAndBoostsTheFists() {
        RealDuel d = start();
        CardInstance hawk = d.monster(F + "Hawk", 0), wolf = d.monster(F + "Bear", 0);
        assertEquals(200, d.atk(hawk), "sans Formation face recto : rien");
        CardInstance set = field(d, TENSEN, 0);
        assertEquals(700 + 300, d.atk(hawk), "Hawk : +500 et Tensen +300");
        d.e.state().moveCard(set, ZoneType.GRAVEYARD, 0, -1);
        d.deck(TENKI, 0);
        CardInstance attacker = d.monster("Gaia The Fierce Knight", 1);
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        d.ok(1, new Action.DeclareAttack(attacker.uid, hawk.uid));
        d.toTrigger(hawk);
        d.ok(0, new Action.Activate(hawk.uid, "nest", List.of()));
        d.settle();
        assertEquals(List.of(TENKI), backrow(d, 0));
        assertFalse(d.e.state().player(0).spellTraps().getFirst().isFaceUp(), "Posée face verso");
        assertNotNull(wolf);
    }

    @Test
    void ravenSetsASpellWhenItLeavesTheFieldAndProtectsFormationsFromTheOpponentOnly() {
        RealDuel d = start();
        CardInstance raven = d.monster(F + "Raven", 0), tensu = field(d, TENSU, 0);
        d.deck(TENKI, 0);
        d.endTurn();
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, tensu);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, card(d, tensu).zone(), "protégée de l'adversaire");
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.toTrigger(raven);
        d.ok(0, new Action.Activate(raven.uid, "roost", List.of()));
        d.settle();
        assertTrue(backrow(d, 0).contains(TENKI));
    }

    @Test
    void gorillaSetsOnABattleKillAndSendsAFormationToDestroyASpellOrTrap() {
        RealDuel d = start();
        CardInstance gorilla = d.monster(F + "Gorilla", 0), prey = d.monster("Kuriboh", 1);
        d.deck(TENKI, 0);
        CardInstance enemy = d.setCard("Mirror Force", 1);
        assertFalse(offered(d, 0, gorilla, "smash"), "sans Formation à envoyer");
        attack(d, gorilla, prey);
        d.toTrigger(gorilla);
        d.ok(0, new Action.Activate(gorilla.uid, "rampage", List.of()));
        d.settle();
        CardInstance tenki = d.e.state().player(0).spellTraps().getFirst();
        assertEquals(TENKI, tenki.data.name());
        d.endTurn();
        d.endTurn();
        assertFalse(offered(d, 0, gorilla, "smash"), "la Formation Posée n'est pas face recto");
        card(d, tenki).setFaceUp(true);
        act(d, gorilla, "smash", enemy);
        assertEquals(ZoneType.GRAVEYARD, card(d, enemy).zone());
        assertEquals(ZoneType.GRAVEYARD, card(d, tenki).zone());
    }

    @Test
    void bearSetsOnDamageAndDestroysAMonster() {
        RealDuel d = start();
        CardInstance bear = d.monster(F + "Bear", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        d.deck(TENKI, 0);
        CardInstance tensu = field(d, TENSU, 0);
        act(d, bear, "crush", foe);
        assertEquals(ZoneType.GRAVEYARD, card(d, foe).zone());
        assertEquals(ZoneType.GRAVEYARD, card(d, tensu).zone(), "coût");
        attack(d, bear, null);
        d.toTrigger(bear);
        d.ok(0, new Action.Activate(bear.uid, "maul", List.of()));
        d.settle();
        assertEquals(List.of(TENKI), backrow(d, 0));
    }

    @Test
    void dragonSetsATrapAfterAFormationActivationAndRevivesAFist() {
        RealDuel d = start();
        CardInstance dragon = d.monster(F + "Dragon", 0);
        CardInstance hand = d.hand(TENSU, 0);
        d.deck(TENSEN, 0);
        d.activate(0, hand);
        d.toTrigger(dragon);
        d.ok(0, new Action.Activate(dragon.uid, "herald", List.of()));
        d.settle();
        CardInstance set = d.e.state().player(0).spellTraps().stream().filter(c -> c.data.name().equals(TENSEN)).findFirst().orElseThrow();
        assertFalse(set.isFaceUp());
        CardInstance dead = d.grave(F + "Raven", 0), other = d.grave(F + "Dragon", 0);
        card(d, set).setFaceUp(true);
        assertFalse(d.offer(0, dragon, "summon_fist").orElseThrow().targetCandidates().contains(other.uid), "sauf Dragon");
        act(d, dragon, "summon_fist", dead);
        assertNotNull(d.onField(0, F + "Raven"));
        assertEquals(0, d.e.state().player(0).spellTraps().size(), "2 Formations envoyées");
    }

    @Test
    void snakeSetsATrapWhenAFormationGoesToTheGraveyardAndDrawsAlone() {
        RealDuel d = start();
        CardInstance snake = d.monster(F + "Snake", 0);
        CardInstance a = field(d, TENSU, 0), b = field(d, TENKI, 0);
        d.deck(TENSEN, 0);
        d.deck("Kuriboh", 0);
        int hand = d.handSize(0);
        d.activate(0, snake, "coil");
        d.toTrigger(snake);
        d.ok(0, new Action.Activate(snake.uid, "shed", List.of()));
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertEquals(List.of(TENSEN), backrow(d, 0));
        d.monster("Kuriboh", 0);
        assertFalse(offered(d, 0, snake, "coil"), "un autre monstre : pas de pioche");
        assertNotNull(a);
        assertNotNull(b);
    }

    @Test
    void swallowSummonsByThreeFormationsSetsATrapAndProtectsBeastWarriors() {
        RealDuel d = start();
        CardInstance swallow = d.hand(F + "Swallow", 0), bear = d.monster(F + "Bear", 0);
        field(d, TENSU, 0);
        field(d, TENKI, 0);
        assertFalse(special(d, 0, swallow), "il faut 3 Formations");
        CardInstance third = field(d, TENSEN, 0);
        d.deck(TENKEN, 0);
        CardInstance mats = d.e.state().player(0).spellTraps().get(0);
        procedure(d, 0, swallow, mats, d.e.state().player(0).spellTraps().get(1), third);
        d.toTrigger(swallow);
        d.ok(0, new Action.Activate(swallow.uid, "swoop", List.of()));
        d.settle();
        assertEquals(List.of(TENKEN), backrow(d, 0));
        assertEquals(1600, d.atk(bear), "plus de Formation face recto");
        d.endTurn();
        CardInstance mst = d.hand("Book of Moon", 1);
        d.monster("Kuriboh", 1);
        assertFalse(d.offer(1, mst).orElseThrow().targetCandidates().contains(bear.uid), "Bête-Guerrier non ciblable par l'adversaire");
    }

    @Test
    void tigerKingSetsNegatesAndCallsTwins() {
        RealDuel d = start();
        CardInstance a = d.monster(F + "Bear", 0), b = d.monster(F + "Gorilla", 0), king = extra(d, F + "Tiger King", 0);
        d.deck(TENKI, 0);
        CardInstance foe = d.monster(F + "Snake", 1);
        CardInstance effect = d.monster("Command Knight", 1);
        assertEquals(1600, d.atk(effect));
        d.ok(0, new Action.ProcedureSummon(king.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.toTrigger(king);
        d.ok(0, new Action.Activate(king.uid, "command", List.of()));
        d.settle();
        assertEquals(List.of(TENKI), backrow(d, 0));
        d.e.state().player(0).spellTraps().getFirst().setFaceUp(true);
        CardInstance now = d.onField(0, F + "Tiger King");
        act(d, now, "roar");
        assertEquals(1200, d.atk(effect), "effet annulé");
        assertEquals(1800, d.atk(foe), "les Bêtes-Guerriers non");
        CardInstance x = d.deck(F + "Raven", 0), y = d.deck(F + "Hawk", 0);
        field(d, TENSU, 0);
        field(d, TENSEN, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.toTrigger(now);
        d.ok(0, new Action.Activate(now.uid, "cubs", List.of()));
        while (!(d.decision() instanceof PendingDecision.SelectCards q && q.candidates().contains(x.uid))) {
            if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
            else d.settleOneForTest();
        }
        d.ok(0, new Action.Select(List.of(x.uid)));
        d.ok(0, new Action.Select(List.of(y.uid)));
        d.settle();
        assertNotNull(d.onField(0, F + "Raven"));
        assertNotNull(d.onField(0, F + "Hawk"));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.onField(0, F + "Hawk").position());
        assertNotNull(x);
        assertNotNull(y);
    }

    @Test
    void horsePrinceCallsALevel3FireAndForbidsBigSpecialSummons() {
        RealDuel d = start();
        CardInstance tuner = d.monster(F + "Spirit", 0), mat = d.monster(F + "Raven", 0), horse = extra(d, F + "Horse Prince", 0);
        CardInstance low = d.deck(F + "Hawk", 0);
        CardInstance big = d.grave("Gaia The Fierce Knight", 0);
        d.synchro(0, horse, tuner, mat);
        CardInstance now = d.onField(0, F + "Horse Prince");
        d.toTrigger(now);
        d.ok(0, new Action.Activate(now.uid, "charge", List.of()));
        d.settle();
        assertNotNull(d.onField(0, F + "Hawk"));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(x -> x.targetCandidates().contains(big.uid)).orElse(false), "Niveau 7 interdit");
        assertNotNull(low);
    }

    @Test
    void spiritSummonsInDefenseAndBlocksOtherAttackers() {
        RealDuel d = start();
        CardInstance spirit = d.hand(F + "Spirit", 0), dead = d.grave(F + "Spirit", 0);
        CardInstance outsider = d.monster("Gaia The Fierce Knight", 0), bear = d.monster(F + "Bear", 0);
        d.monster("Kuriboh", 1);
        CardInstance defHigh = d.grave(F + "Raven", 0), lv4 = d.grave(F + "Snake", 0);
        normal(d, 0, spirit);
        d.toTrigger(spirit);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(dead.uid), t.trigger().targetCandidates(), "FEU Niveau 3, DEF 200 ou moins");
        d.ok(0, new Action.Activate(spirit.uid, "kindle", List.of(dead.uid)));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, card(d, dead).position());
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(outsider.uid, d.onField(1, "Kuriboh").uid)).accepted());
        assertTrue(d.submit(0, new Action.DeclareAttack(bear.uid, d.onField(1, "Kuriboh").uid)).accepted());
    }

    @Test
    void spiritCanOnlyBeSynchroMaterialForABeastWarrior() {
        RealDuel d = start();
        CardInstance tuner = d.monster(F + "Spirit", 0), mat = d.monster(F + "Raven", 0);
        CardInstance other = extra(d, "Magical Android", 0), horse = extra(d, F + "Horse Prince", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(other.uid, List.of(tuner.uid, mat.uid), Action.ANY_ZONE)).accepted());
        d.synchro(0, horse, tuner, mat);
    }

    @Test
    void lionEmperorRecoversAFireMonsterButNotSummonableThatTurn() {
        RealDuel d = start();
        CardInstance a = d.monster(F + "Raven", 0), b = d.monster(F + "Hawk", 0), lion = extra(d, F + "Lion Emperor", 0);
        CardInstance dead = d.grave(F + "Bear", 0), copy = d.hand(F + "Bear", 0), other = d.hand(F + "Snake", 0);
        d.ok(0, new Action.ProcedureSummon(lion.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance now = d.onField(0, F + "Lion Emperor");
        act(d, now, "recall", dead);
        assertEquals(ZoneType.HAND, card(d, dead).zone());
        assertFalse(tryNormal(d, 0, copy), "même nom : pas d'Invocation Normale");
        assertTrue(tryNormal(d, 0, other));
    }

    // ------------------------------------------------------------------ Fire Formation

    @Test
    void tensuGivesOneExtraBeastWarriorSummonAndAtk() {
        RealDuel d = start();
        CardInstance tensu = d.hand(TENSU, 0), a = d.hand(F + "Bear", 0), b = d.hand(F + "Gorilla", 0), c = d.hand(F + "Snake", 0);
        act(d, tensu, "activate");
        normal(d, 0, a);
        d.settle();
        assertEquals(1700, d.atk(a));
        normal(d, 0, b);
        d.settle();
        assertFalse(tryNormal(d, 0, c), "une seule fois par tour");
    }

    @Test
    void tenkiSearchesALowBeastWarriorOncePerTurn() {
        RealDuel d = start();
        CardInstance tenki = d.hand(TENKI, 0), two = d.hand(TENKI, 0), wanted = d.deck(F + "Raven", 0);
        d.activate(0, tenki);
        d.passAll();
        pick(d, wanted);
        d.settle();
        assertEquals(ZoneType.HAND, card(d, wanted).zone());
        assertTrue(d.offer(0, two).isEmpty(), "1 seule activation par tour");
        assertEquals(300, d.atk(d.monster(F + "Raven", 0)));
    }

    @Test
    void tensenPumpsItsTargetUntilTheEndOfTheTurnAndAllBeastWarriors() {
        RealDuel d = start();
        CardInstance bear = d.monster(F + "Bear", 0), gaia = d.monster("Gaia The Fierce Knight", 0);
        CardInstance tensen = d.setCard(TENSEN, 0);
        assertFalse(d.offer(0, tensen).orElseThrow().targetCandidates().contains(gaia.uid));
        act(d, tensen, "activate", bear);
        assertEquals(1600 + 700 + 300, d.atk(bear));
        d.e.state().moveCard(card(d, tensen), ZoneType.GRAVEYARD, 0, -1);
        assertEquals(1600 + 700, d.atk(bear), "le gain reste");
        d.endTurn();
        assertEquals(1600, d.atk(bear));
    }

    @Test
    void tenkenNegatesAndShieldsItsTargetUntilTheEndOfMainPhase1() {
        RealDuel d = start();
        CardInstance bear = d.monster(F + "Hawk", 0), raven = d.monster(F + "Raven", 0);
        field(d, TENSU, 0);
        CardInstance tenken = d.setCard(TENKEN, 0);
        act(d, tenken, "activate", bear);
        assertEquals(200 + 300, d.atk(bear), "effet annulé ; Tensu ne l'atteint plus, Tenken si");
        assertEquals(200 + 300 + 100 + 500, d.atk(raven) + 500, "Raven : Tensu et Tenken (l'aura de Hawk est annulée)");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, card(d, bear).zone(), "insensible à Dark Hole");
        assertEquals(ZoneType.GRAVEYARD, card(d, raven).zone());
        d.toBattle(3);
        assertEquals(200 + 100 + 300 + 500, d.atk(bear), "fin de la Main Phase 1");
        CardInstance again = d.setCard(TENKEN, 0);
        assertTrue(d.offer(0, again).isEmpty(), "seulement en Main Phase 1");
    }

    @Test
    void seitoBanishesSevenRevivesAllFistsAndSetsUpToAsManyFormations() {
        RealDuel d = start();
        CardInstance seito = d.setCard(SEITO, 0);
        for (int i = 0; i < 6; i++) d.grave(TENSU, 0);
        CardInstance a = d.grave(F + "Bear", 0), b = d.grave(F + "Raven", 0);
        assertTrue(d.offer(0, seito).isEmpty(), "6 Formations seulement");
        d.grave(TENKI, 0);
        CardInstance s1 = d.deck(TENSEN, 0), s2 = d.deck(TENKEN, 0);
        d.deck(SEITO, 0);
        d.activate(0, seito);
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.SelectCards s && s.candidates().contains(s1.uid)); i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
            else d.settleOneForTest();
        }
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(2, q.max(), "autant que de monstres Invoqués");
        assertEquals(2, q.candidates().size(), "Seito exclu");
        d.ok(0, new Action.Select(List.of(s1.uid, s2.uid)));
        d.settle();
        assertNotNull(d.onField(0, F + "Bear"));
        assertNotNull(d.onField(0, F + "Raven"));
        assertTrue(backrow(d, 0).containsAll(List.of(TENSEN, TENKEN)));
        assertEquals(7, d.e.state().player(0).banished().size());
        assertNotNull(a);
        assertNotNull(b);
    }

    // ------------------------------------------------------------------ Hazy

    @Test
    void cerbereusCanBeNormalSummonedWithoutTributesButNotSetAndSearchesWhenDestroyed() {
        RealDuel d = start();
        CardInstance c = d.hand("Hazy Flame Cerbereus", 0), pillar = d.deck("Hazy Pillar", 0);
        assertFalse(d.submit(0, new Action.SetMonster(c.uid, List.of())).accepted());
        normal(d, 0, c);
        d.settle();
        assertEquals(1000, d.atk(c));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.toTrigger(c);
        d.ok(0, new Action.Activate(c.uid, "howl", List.of()));
        d.settle();
        assertEquals(ZoneType.HAND, card(d, pillar).zone());
    }

    @Test
    void griffinSpecialSummonsOnlyWithFireMonsters() {
        RealDuel d = start();
        CardInstance g = d.hand("Hazy Flame Griffin", 0);
        assertFalse(special(d, 0, g), "l'adversaire n'a pas de monstre");
        d.monster("Kuriboh", 1);
        CardInstance dead = d.grave("Kuriboh", 0);
        assertFalse(special(d, 0, g), "un monstre non FEU au Cimetière");
        d.e.state().moveCard(card(d, dead), ZoneType.DECK, 0, -1);
        d.monster(F + "Bear", 0);
        procedure(d, 0, g);
        d.settle();
        assertNotNull(d.onField(0, "Hazy Flame Griffin"));
    }

    @Test
    void sphynxMillsAndSummonsAFireMonsterWhenTheTypeMatches() {
        RealDuel d = start();
        CardInstance sphynx = d.monster("Hazy Flame Sphynx", 0), fire = d.hand(F + "Bear", 0);
        CardInstance top = d.e.state().player(0).deck().getFirst();
        d.activate(0, sphynx, "riddle");
        option(d, 0);                                                    // Monstre
        pick(d, fire);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(top.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, card(d, fire).zone());
        assertFalse(offered(d, 0, sphynx, "riddle"), "une fois par tour");
    }

    @Test
    void sphynxWithTheWrongTypeSummonsNothing() {
        RealDuel d = start();
        CardInstance sphynx = d.monster("Hazy Flame Sphynx", 0), fire = d.hand(F + "Bear", 0);
        d.activate(0, sphynx, "riddle");
        option(d, 2);                                                    // Piège
        d.settle();
        assertEquals(ZoneType.HAND, card(d, fire).zone());
    }

    @Test
    void perytonIsOnlySummonedByHazyFlameAndMoltsIntoTwo() {
        RealDuel d = start();
        CardInstance p = d.monster("Hazy Flame Peryton", 0), food = d.hand(F + "Bear", 0);
        CardInstance a = d.deck("Hazy Flame Sphynx", 0), b = d.deck("Hazy Flame Peryton", 0);
        d.activate(0, p, "molt");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, card(d, p).zone());
        assertEquals(ZoneType.GRAVEYARD, card(d, food).zone());
        assertNotNull(d.onField(0, "Hazy Flame Sphynx"));
        assertNotNull(d.onField(0, "Hazy Flame Peryton"));
        CardInstance dead = d.grave("Hazy Flame Peryton", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(x -> x.targetCandidates().contains(dead.uid)).orElse(false));
        assertNotNull(a);
        assertNotNull(b);
    }

    @Test
    void basiltriceGainsPowersWithItsMaterialsAndBanishes() {
        RealDuel d = start();
        List<Integer> mats = new ArrayList<>();
        for (int i = 0; i < 5; i++) mats.add(d.monster("Hazy Flame Sphynx", 0).uid);
        CardInstance x = extra(d, "Hazy Flame Basiltrice", 0), over = extra(d, "Hazy Flame Basiltrice", 0);
        CardInstance foe = d.monster("Kuriboh", 1), dead = d.grave("Gaia The Fierce Knight", 1);
        d.ok(0, new Action.ProcedureSummon(x.uid, mats, Action.ANY_ZONE));
        d.settle();
        CardInstance b = d.onField(0, "Hazy Flame Basiltrice");
        assertEquals(2500 + 1000, d.atk(b));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, card(d, b).zone(), "5 Matériels : indestructible par effet");
        act(d, b, "gaze", dead);
        assertEquals(ZoneType.BANISHED, card(d, dead).zone());
        assertEquals(2500 + 800, d.atk(b), "4 Matériels");
        assertNotNull(over);
        assertNotNull(foe);
    }

    @Test
    void basiltriceRefusesMoreThanFiveMaterials() {
        RealDuel d = start();
        for (int i = 0; i < 5; i++) d.monster("Hazy Flame Sphynx", 0);
        var line = com.ygocraft.engine.summon.MaterialRules.xyzLine(RealDuel.card("Hazy Flame Basiltrice"));
        assertEquals(5, line.max());
        assertEquals(2, line.count());
        assertEquals(6, line.level());
    }

    @Test
    void mantikorSurvivesEffectsThisTurnByPayingAFireMonster() {
        RealDuel d = start();
        CardInstance m = d.monster("Hazy Flame Mantikor", 0);
        assertFalse(offered(d, 0, m, "armor"), "aucun autre FEU");
        CardInstance food = d.hand(F + "Bear", 0);
        act(d, m, "armor");
        assertEquals(ZoneType.GRAVEYARD, card(d, food).zone());
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, card(d, m).zone());
    }

    @Test
    void pillarLowersTheTributeForSummonOnlyAndAttachesMaterial() {
        RealDuel d = start();
        CardInstance pillar = field(d, "Hazy Pillar", 0), six = d.hand("Hazy Flame Sphynx", 0), food = d.monster("Kuriboh", 0);
        assertTrue(d.e.viewFor(0).markersOf(six.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.ONE_FEWER_TRIBUTE_SUMMON)));
        assertFalse(d.submit(0, new Action.SetMonster(six.uid, List.of())).accepted(), "la Pose garde son Sacrifice");
        normal(d, 0, six);
        d.settle();
        CardInstance x = extra(d, "Hazy Flame Basiltrice", 0);
        CardInstance m1 = d.monster("Hazy Flame Mantikor", 0), m2 = d.monster("Hazy Flame Mantikor", 0);
        CardInstance unit = d.hand("Hazy Flame Griffin", 0);
        d.ok(0, new Action.ProcedureSummon(x.uid, List.of(m1.uid, m2.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance host = d.onField(0, "Hazy Flame Basiltrice");
        d.activate(0, pillar, "feed", host);
        d.passAll();
        pick(d, unit);
        d.settle();
        assertEquals(3, d.e.state().card(host.uid).overlayUnits().size());
    }

    @Test
    void pillarAndGloryStackToSummonForFree() {
        RealDuel d = start();
        field(d, "Hazy Pillar", 0);
        CardInstance glory = field(d, "Hazy Glory", 0), six = d.hand("Hazy Flame Sphynx", 0);
        assertFalse(d.submit(0, new Action.SetMonster(six.uid, List.of(six.uid))).accepted());
        normal(d, 0, six);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, card(d, six).zone());
        CardInstance old = d.grave("Hazy Pillar", 0);
        d.activate(0, glory, "salvage", old);
        d.settle();
        assertEquals(ZoneType.HAND, card(d, old).zone());
        assertEquals(ZoneType.GRAVEYARD, card(d, glory).zone());
    }

    // ------------------------------------------------------------------ Fire King (SDOK)

    @Test
    void garunixReturnsAtTheNextStandbyAndWipesTheField() {
        RealDuel d = start();
        CardInstance g = d.monster("Fire King High Avatar Garunix", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, card(d, g).zone());
        CardInstance foe2 = d.monster("Gaia The Fierce Knight", 1);
        toUpkeep(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, card(d, g).zone(), "revenu à la Standby suivante");
        assertEquals(ZoneType.GRAVEYARD, card(d, foe2).zone(), "tous les autres détruits");
        assertNotNull(foe);
    }

    @Test
    void garunixDestroyedByBattleCallsAnotherFireKing() {
        RealDuel d = start();
        CardInstance g = d.monster("Fire King High Avatar Garunix", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        d.deck("Fire King Avatar Barong", 0);
        attack(d, g, big);
        d.toTrigger(g);
        d.ok(0, new Action.Activate(g.uid, "heir", List.of()));
        d.settle();
        assertNotNull(d.onField(0, "Fire King Avatar Barong"));
        toUpkeep(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, card(d, g).zone(), "détruit au combat : pas de retour");
    }

    @Test
    void barongAndKirinJumpInAndKirinSendsAFireMonsterWhileBarongSearchesLater() {
        RealDuel d = start();
        CardInstance barong = d.monster("Fire King Avatar Barong", 0), kirin = d.hand("Fire King Avatar Kirin", 0);
        CardInstance fire = d.deck(F + "Bear", 0), found = d.deck("Circle of the Fire Kings", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.toTrigger(kirin);
        d.ok(0, new Action.Activate(kirin.uid, "leap", List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, card(d, kirin).zone());
        toUpkeep(d);
        d.settle();
        assertEquals(ZoneType.HAND, card(d, found).zone(), "Barong cherche à la Standby suivante");
        d.advanceTo(d.e.state().turnNumber(), Phase.MAIN1);
        CardInstance again = d.hand("Dark Hole", d.e.state().turnPlayer());
        d.activate(d.e.state().turnPlayer(), again);
        d.toTrigger(card(d, kirin));
        d.ok(0, new Action.Activate(kirin.uid, "ember", List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, card(d, fire).zone());
        assertNotNull(barong);
    }

    @Test
    void barongDoesNotJumpForABattleDestruction() {
        RealDuel d = start();
        CardInstance small = d.monster("Fire King Avatar Kirin", 0), barong = d.hand("Fire King Avatar Barong", 0);
        attack(d, small, d.monster("Blue-Eyes White Dragon", 1));
        d.settle();
        assertEquals(ZoneType.HAND, card(d, barong).zone());
    }

    @Test
    void hyppogrifTributesAnotherFireMonsterToGrow() {
        RealDuel d = start();
        CardInstance h = d.monster("Hazy Flame Hyppogrif", 0);
        assertFalse(offered(d, 0, h, "feast"), "seul");
        CardInstance food = d.monster(F + "Bear", 0);
        act(d, h, "feast");
        assertEquals(2400, d.atk(h));
        assertEquals(ZoneType.GRAVEYARD, card(d, food).zone());
    }

    @Test
    void onslaughtSummonsAFireBeastWithoutEffectsAndDestroysItAtTheEnd() {
        RealDuel d = start();
        CardInstance o = d.hand("Onslaught of the Fire Kings", 0), target = d.deck(F + "Bear", 0);
        assertTrue(d.offer(0, o).isEmpty(), "l'adversaire n'a pas de monstre");
        d.monster("Kuriboh", 1);
        d.activate(0, o);
        while (!(d.decision() instanceof PendingDecision.SelectCards q && q.candidates().contains(target.uid))) d.settleOneForTest();
        d.ok(0, new Action.Select(List.of(target.uid)));
        d.settle();
        CardInstance g = d.onField(0, F + "Bear");
        assertNotNull(g);
        d.advanceTo(d.e.state().turnNumber() + 1, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, card(d, target).zone());
    }

    @Test
    void circleDestroysYourFireMonsterAndRevivesAnother() {
        RealDuel d = start();
        CardInstance mine = d.monster(F + "Bear", 0), back = d.grave(F + "Raven", 0), c = d.hand("Circle of the Fire Kings", 0);
        d.activate(0, c, "activate", mine, back);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, card(d, mine).zone());
        assertEquals(ZoneType.MONSTER_ZONE, card(d, back).zone());
    }

    @Test
    void theScreenMarksTheHandProceduresOnlyWhenPossible() {
        RealDuel d = start();
        CardInstance swallow = d.hand(F + "Swallow", 0), griffin = d.hand("Hazy Flame Griffin", 0);
        assertFalse(marked(d, griffin));
        d.monster("Kuriboh", 1);
        assertTrue(marked(d, griffin));
        for (int i = 0; i < 3; i++) field(d, TENSU, 0);
        assertTrue(marked(d, swallow));
    }

    private static boolean marked(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE))
                && d.e.viewFor(0).markersOf(c.uid).stream().noneMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE_BLOCKED));
    }
}
