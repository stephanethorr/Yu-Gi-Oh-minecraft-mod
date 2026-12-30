package com.ygocraft.core;

import com.ygocraft.engine.SubmitResult;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.dfn;
import static com.ygocraft.core.SoiBatchATest.zone;
import static com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE;
import static com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK;
import static com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE;
import static org.junit.jupiter.api.Assertions.*;

/** SOI, lot B : une primitive au moins par carte. */
class SoiBatchBTest {

    private static CardInstance faceUp(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    private static SubmitResult procedure(RealDuel d, int p, CardInstance c, CardInstance... mats) {
        return d.submit(p, new Action.ProcedureSummon(c.uid, Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
    }

    private static SubmitResult summon(RealDuel d, int p, CardInstance c, CardInstance... tributes) {
        return d.submit(p, new Action.NormalSummon(c.uid, Arrays.stream(tributes).map(m -> m.uid).toList()));
    }

    /** Passe tout jusqu'à ce choix, puis répond avec ces cartes. */
    private static void answer(RealDuel d, String prompt, Integer... uids) {
        for (int i = 0; i < 60; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().equals(prompt)) {
                d.ok(s.player(), new Action.Select(List.of(uids)));
                return;
            }
            d.settleOneForTest();
        }
        fail("choix jamais demandé : " + prompt);
    }

    private static BattlePosition position(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).position(); }

    private static int counters(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals("shown_counter")).mapToInt(DuelView.Marker::value).sum();
    }

    // ------------------------------------------------------------------ Bêtes Sacrées

    @Test
    void uriaSendsThreeFaceUpTrapsAndBurnsSetCards() {
        RealDuel d = new RealDuel();
        CardInstance uria = d.hand("Uria, Lord of Searing Flames", 0), a = faceUp(d, "Solemn Wishes", 0), b = faceUp(d, "Solemn Wishes", 0),
                set = d.setCard("Solemn Wishes", 0), foeSet = d.setCard("Dust Tornado", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(summon(d, 0, uria).accepted());
        assertFalse(procedure(d, 0, uria).accepted(), "2 Pièges face recto seulement");
        set.setFaceUp(true);
        assertTrue(procedure(d, 0, uria).accepted());
        d.ok(0, new Action.Select(List.of(a.uid, b.uid, set.uid)));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(3000, d.atk(uria));
        d.activate(0, uria, foeSet);
        assertFalse(d.canUse(1, foeSet), "aucune Carte Magie/Piège en réponse");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foeSet));
        assertFalse(d.canUse(0, uria), "une fois par tour");
    }

    @Test
    void hamonGuardsAndBurns() {
        RealDuel d = new RealDuel();
        CardInstance hamon = d.hand("Hamon, Lord of Striking Thunder", 0), other = d.monster("Beaver Warrior", 0), foe = d.monster("Beaver Warrior", 1);
        CardInstance[] s = {faceUp(d, "Messenger of Peace", 0), faceUp(d, "Burning Land", 0), faceUp(d, "Samsara", 0)};
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(procedure(d, 0, hamon).accepted());
        d.ok(0, new Action.Select(Arrays.stream(s).map(c -> c.uid).toList()));
        d.ok(0, new Action.Select(List.of(1)));
        d.settle();
        assertEquals(FACE_UP_DEFENSE, position(d, hamon));
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, other.uid)).accepted(), "seul Hamon peut être attaqué");
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.ChangePosition(hamon.uid));
        d.settle();
        d.toBattle(3);
        int before = d.lp(1);
        attack(d, 0, hamon, foe);
        d.settle();
        assertEquals(before - 2800 - 1000, d.lp(1));
    }

    @Test
    void ravielTributesFiendsAndMakesTokens() {
        RealDuel d = new RealDuel();
        CardInstance raviel = d.hand("Raviel, Lord of Phantasms", 0), warrior = d.monster("Beaver Warrior", 0);
        CardInstance[] f = {d.monster("Summoned Skull", 0), d.monster("Summoned Skull", 0), d.monster("Summoned Skull", 0)};
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(procedure(d, 0, raviel, f[0], f[1], warrior).accepted());
        assertTrue(procedure(d, 0, raviel, f).accepted());
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        d.activate(0, raviel);
        d.ok(0, new Action.Select(List.of(warrior.uid)));
        d.settle();
        assertEquals(4000 + 1200, d.atk(raviel));
        CardInstance foe = d.hand("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(4000, d.atk(raviel));
        assertTrue(summon(d, 1, foe).accepted());
        answer(d, "ygocraft.select.position", 0);
        d.settle();
        CardInstance token = d.onField(0, "Phantasm Token");
        assertEquals(1000, d.atk(token));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(token.uid, foe.uid)).accepted());
    }

    @Test
    void phantasmalMartyrsSendTheWholeHand() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance martyrs = d.hand("Phantasmal Martyrs", 0);
        assertFalse(d.canUse(0, martyrs));
        d.monster("Uria, Lord of Searing Flames", 0);
        d.activate(0, martyrs);
        assertEquals(0, d.handSize(0));
        d.settle();
        assertEquals(4, d.e.state().player(0).monsters().size());
        assertEquals(FACE_UP_ATTACK, d.onField(0, "Phantasmal Martyr Token").position());
    }

    // ------------------------------------------------------------------ Rouages Ancients

    @Test
    void ancientGearJoinsAnotherInAttackPosition() {
        RealDuel d = new RealDuel();
        CardInstance gear = d.hand("Ancient Gear", 0);
        d.monster("Ancient Gear Soldier", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(procedure(d, 0, gear).accepted(), "« Ancient Gear » exactement");
        d.monster("Ancient Gear", 0);
        assertTrue(procedure(d, 0, gear).accepted());
        assertFalse(d.decision() instanceof PendingDecision.SelectCards, "pas de choix de position");
        d.settle();
        assertEquals(FACE_UP_ATTACK, position(d, gear));
    }

    @Test
    void ancientGearCannonStopsTrapsDuringTheBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance cannon = d.monster("Ancient Gear Cannon", 0), attacker = d.monster("Beaver Warrior", 0), force = d.setCard("Mirror Force", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, cannon);
        d.settle();
        assertEquals(7500, d.lp(1));
        d.toBattle(1 + 2);
        attack(d, 0, attacker, null);
        assertTrue(d.canUse(1, force), "seulement pendant ce tour-là");

        RealDuel e = new RealDuel();
        CardInstance gun = e.monster("Ancient Gear Cannon", 1), beaver = e.monster("Beaver Warrior", 1), mirror = e.setCard("Mirror Force", 0);
        e.advanceTo(2, Phase.MAIN1);
        e.activate(1, gun);
        e.settle();
        e.toBattle(2);
        attack(e, 1, beaver, null);
        assertFalse(e.canUse(0, mirror));
    }

    @Test
    void ancientGearCastleReplacesTributes() {
        RealDuel d = new RealDuel();
        CardInstance castle = faceUp(d, "Ancient Gear Castle", 0), soldier = d.monster("Ancient Gear Soldier", 0), golem = d.hand("Ancient Gear Golem", 0),
                skull = d.hand("Summoned Skull", 0);
        assertEquals(1600, d.atk(soldier));
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(summon(d, 0, d.hand("Beaver Warrior", 0)).accepted());
        d.settle();
        assertEquals(1, counters(d, castle));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.hand("Beaver Warrior", 1);
        d.ok(1, new Action.SetMonster(foe.uid, List.of()));
        d.settle();
        assertEquals(2, counters(d, castle));
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(summon(d, 0, skull, castle).accepted(), "pas un « Ancient Gear »");
        assertFalse(d.submit(0, new Action.SetMonster(golem.uid, List.of(castle.uid))).accepted(), "face recto seulement");
        assertTrue(summon(d, 0, golem, castle).accepted());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        assertEquals(ZoneType.GRAVEYARD, zone(d, castle));
    }

    /** Invocation donnée par un effet (Ultimate Offering) : Castle peut aussi y remplacer les Sacrifices. */
    @Test
    void ancientGearCastleAlsoServesUltimateOffering() {
        RealDuel d = new RealDuel();
        CardInstance castle = faceUp(d, "Ancient Gear Castle", 0), offering = faceUp(d, "Ultimate Offering", 0), golem = d.hand("Ancient Gear Golem", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(summon(d, 0, d.hand("Beaver Warrior", 0)).accepted());
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.hand("Beaver Warrior", 1);
        d.ok(1, new Action.SetMonster(foe.uid, List.of()));
        d.settle();
        assertEquals(2, counters(d, castle));
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, offering);
        answer(d, "ygocraft.select.normal_summon", golem.uid);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        assertEquals(ZoneType.GRAVEYARD, zone(d, castle));
    }

    @Test
    void ancientGearFactoryRemovesTheTributes() {
        RealDuel d = new RealDuel();
        CardInstance factory = d.hand("Ancient Gear Factory", 0), beast = d.hand("Ancient Gear Beast", 0);
        CardInstance a = d.grave("Ancient Gear Soldier", 0), b = d.grave("Ancient Gear Soldier", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, factory), "8 Niveaux sur 12");
        CardInstance c = d.grave("Ancient Gear Soldier", 0), small = d.grave("Ancient Gear", 0);
        d.activate(0, factory);
        answer(d, "ygocraft.select.reveal_gear", beast.uid);
        PendingDecision.SelectCards s = (PendingDecision.SelectCards) d.decision();
        assertFalse(s.candidates().contains(small.uid), "le total ne tomberait pas juste");
        d.settle();
        for (CardInstance x : List.of(a, b, c)) assertEquals(ZoneType.BANISHED, zone(d, x));
        assertTrue(d.e.viewFor(0).markersOf(beast.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.NO_TRIBUTE)));
        assertTrue(d.e.viewFor(1).markersOf(beast.uid).isEmpty(), "l'adversaire ne sait pas où elle est");
        assertTrue(summon(d, 0, beast).accepted());
    }

    @Test
    void ancientGearDrillSetsASpellThatWaits() {
        RealDuel d = new RealDuel();
        CardInstance drill = d.hand("Ancient Gear Drill", 0), pot = d.deck("Pot of Greed", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, drill));
        d.monster("Ancient Gear Soldier", 0);
        d.activate(0, drill);
        d.settle();
        CardInstance set = d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> c.data.name().equals("Pot of Greed")).getFirst();
        assertFalse(set.isFaceUp());
        assertFalse(d.canUse(0, set), "pas ce tour");
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.canUse(0, set));
    }

    // ------------------------------------------------------------------ monstres

    @Test
    void neoBubblemanTakesTheNameAndDestroysItsOpponent() {
        RealDuel d = new RealDuel();
        CardInstance neo = d.hand("Elemental HERO Neo Bubbleman", 0), bubble = d.monster("Elemental HERO Bubbleman", 0), foe = d.monster("Jinzo", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(procedure(d, 0, neo).accepted());
        CardInstance meta = d.hand("Metamorphosis", 0);
        assertTrue(procedure(d, 0, neo).accepted());
        d.ok(0, new Action.Select(List.of(bubble.uid, meta.uid)));
        d.ok(0, new Action.Select(List.of(1)));
        d.settle();
        assertTrue(com.ygocraft.engine.effect.Filters.hasName(d.e.state().card(neo.uid), "Elemental HERO Bubbleman"));
        d.toBattle(2);
        attack(d, 1, foe, neo);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, neo));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "Neo Bubbleman détruit au combat : plus d'effet");
        RealDuel e = new RealDuel();
        CardInstance hero = e.monster("Elemental HERO Neo Bubbleman", 0), wall = e.monster("Jinzo", 1, FACE_UP_DEFENSE);
        e.toBattle(3);
        attack(e, 0, hero, wall);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, wall));
    }

    @Test
    void protoCyberDragonCountsAsCyberDragonForTheReflector() {
        RealDuel d = new RealDuel();
        CardInstance unit = d.setCard("Attack Reflector Unit", 0), proto = d.monster("Proto-Cyber Dragon", 0), barrier = d.deck("Cyber Barrier Dragon", 0);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Beaver Warrior", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, unit);
        d.ok(0, new Action.Select(List.of(proto.uid)));
        d.settle();
        CardInstance dragon = d.onField(0, "Cyber Barrier Dragon");
        assertNotNull(dragon);
        dragon.setPosition(FACE_UP_ATTACK);
        d.toBattle(2);
        attack(d, 1, a, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a), "1re attaque annulée");
        assertEquals(8000, d.lp(1));
        attack(d, 1, b, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(8000 - 400, d.lp(0), "la 2e a lieu : 1200 contre 800");
    }

    @Test
    void adhesiveExplosiveSticksToTheAttacker() {
        RealDuel d = new RealDuel();
        CardInstance bomb = d.monster("Adhesive Explosive", 0, FACE_DOWN_DEFENSE), foe = d.monster("Jinzo", 1);
        d.toBattle(2);
        attack(d, 1, foe, bomb);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, bomb));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void coveredCoreLosesCountersOnWrongCallsThenDies() {
        RealDuel d = new RealDuel();
        CardInstance core = d.hand("B.E.S. Covered Core", 0), t1 = d.monster("Beaver Warrior", 0), t2 = d.monster("Beaver Warrior", 0);
        d.monster("Jinzo", 1, FACE_UP_ATTACK);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(summon(d, 0, core, t1, t2).accepted());
        d.settle();
        assertEquals(2, counters(d, core));
        int turn = 3;
        for (; turn < 60 && zone(d, core) == ZoneType.MONSTER_ZONE; turn += 2) {
            int before = counters(d, core);
            d.toBattle(turn);
            attack(d, 0, core, d.onField(1, "Jinzo"));
            d.settle();
            if (before == 0) assertEquals(ZoneType.GRAVEYARD, zone(d, core));
            else assertTrue(counters(d, core) == before || counters(d, core) == before - 1);
            if (d.onField(1, "Jinzo") == null) d.monster("Jinzo", 1);
        }
        assertEquals(ZoneType.GRAVEYARD, zone(d, core));
    }

    @Test
    void ddGuideChangesSidesAndEatsTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance guide = d.hand("D.D. Guide", 0), lost = d.grave("Jinzo", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(summon(d, 0, guide).accepted());
        d.settle();
        assertEquals(1, d.e.state().card(guide.uid).controller());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, lost));
    }

    @Test
    void chainThrasherAttacksOncePerCopyMore() {
        RealDuel d = new RealDuel();
        CardInstance thrasher = d.monster("Chain Thrasher", 0);
        d.grave("Chain Thrasher", 0);
        d.toBattle(3);
        attack(d, 0, thrasher, null);
        d.settle();
        attack(d, 0, thrasher, null);
        d.settle();
        assertEquals(6000, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(thrasher.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void discipleDestroysDeclaredAttributes() {
        RealDuel d = new RealDuel();
        CardInstance disciple = d.hand("Disciple of the Forbidden Spell", 0), jinzo = d.monster("Jinzo", 1), beaver = d.monster("Beaver Warrior", 1);
        d.grave("Disciple of the Forbidden Spell", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(summon(d, 0, disciple).accepted());
        answer(d, "ygocraft.select.declare_attribute", Attribute.DARK.ordinal());
        d.settle();
        assertTrue(d.e.viewFor(1).markersOf(disciple.uid).stream()
                .anyMatch(m -> m.key().equals("shown_declared") && m.value() == 1 << Attribute.DARK.ordinal()), "Attributs déclarés affichés");
        d.toBattle(3);
        attack(d, 0, disciple, jinzo);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, jinzo));
        assertEquals(8000, d.lp(0));
        d.toBattle(5);
        attack(d, 0, disciple, beaver);
        d.settle();
        assertEquals(7500, d.lp(1), "TERRE non déclaré : combat normal");
    }

    @Test
    void tenkabitoShienIgnoresTraps() {
        RealDuel d = new RealDuel();
        CardInstance shien = d.monster("Tenkabito Shien", 0), other = d.monster("Jinzo", 0), force = d.setCard("Mirror Force", 1);
        d.e.state().moveCard(other, ZoneType.GRAVEYARD, 0, -1);
        faceUp(d, "Skill Drain", 1);
        faceUp(d, "Gravity Bind", 1);
        d.toBattle(3);
        attack(d, 0, shien, null);
        d.activate(1, force);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shien));
        assertEquals(6500, d.lp(1), "ni Gravity Bind (Niveau 4) ni Mirror Force");
        CardInstance second = d.hand("Tenkabito Shien", 0), horn = d.setCard("Horn of Heaven", 1);
        d.monster("Beaver Warrior", 1);
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(summon(d, 0, second).accepted());
        d.activate(1, horn);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, second), "Invocation annulée : pas encore sur le Terrain");
    }

    @Test
    void silentInsectNegatesContinuousCards() {
        RealDuel d = new RealDuel();
        CardInstance insect = d.hand("Silent Insect", 0), soldier = d.monster("Ancient Gear Soldier", 0);
        faceUp(d, "Ancient Gear Castle", 0);
        faceUp(d, "Skill Drain", 1);
        assertEquals(1600, d.atk(soldier));
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(summon(d, 0, insect).accepted());
        d.settle();
        assertEquals(FACE_UP_DEFENSE, position(d, insect));
        assertEquals(1300, d.atk(soldier));
        assertFalse(d.e.viewFor(0).markersOf(insect.uid).stream().anyMatch(m -> m.key().equals("negated")));
    }

    @Test
    void anteatereatingantPaysWithSpellsAndTraps() {
        RealDuel d = new RealDuel();
        CardInstance ant = d.hand("Anteatereatingant", 0), a = d.setCard("Dust Tornado", 0), b = d.setCard("Pot of Greed", 0), foe = d.setCard("Pot of Greed", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(procedure(d, 0, ant).accepted());
        d.ok(0, new Action.Select(List.of(a.uid, b.uid)));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        d.activate(0, ant, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        CardInstance other = d.setCard("Pot of Greed", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, ant, other);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(ant.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void sandMothComesBackSwapped() {
        RealDuel d = new RealDuel();
        CardInstance moth = d.monster("Sand Moth", 1, FACE_DOWN_DEFENSE), hole = d.hand("Dark Hole", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, moth));
        assertEquals(2000, d.atk(moth));
        assertEquals(1000, dfn(d, moth));
    }

    @Test
    void excelionChoosesDifferentEffects() {
        RealDuel d = new RealDuel();
        CardInstance excelion = d.hand("Divine Dragon - Excelion", 0), tribute = d.monster("Beaver Warrior", 0), foe = d.monster("Beaver Warrior", 1);
        for (int i = 0; i < 3; i++) d.grave("Divine Dragon - Excelion", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(summon(d, 0, excelion, tribute).accepted());
        d.settle();
        assertEquals(2500, d.atk(excelion));
        d.toBattle(3);
        attack(d, 0, excelion, foe);
        fire(d, excelion, "excelion_again");
        d.settle();
        assertEquals(8000 - 1300 - 1200, d.lp(1), "combat, puis ATK du monstre détruit");
        attack(d, 0, excelion, null);
        d.settle();
        assertEquals(8000 - 2500 - 2500, d.lp(1));
    }

    // ------------------------------------------------------------------ Magies et Pièges

    @Test
    void samsaraReturnsRitualTributes() {
        RealDuel d = new RealDuel();
        faceUp(d, "Samsara", 1);
        CardInstance ritual = d.hand("End of the World", 0), ruin = d.hand("Ruin, Queen of Oblivion", 0), golem = d.monster("Ancient Gear Golem", 0);
        int deck = d.e.state().player(0).deck().size();
        d.advanceTo(1, Phase.MAIN1);
        int drawn = deck - d.e.state().player(0).deck().size();
        d.activate(0, ritual);
        answer(d, "ygocraft.select.ritual_tributes", golem.uid);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ruin));
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Ancient Gear Golem")).size());
        assertEquals(deck - drawn + 1, d.e.state().player(0).deck().size());
        assertTrue(d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Ancient Gear Golem")).isEmpty());
    }

    @Test
    void cycloneBoomerangBlowsSpellsAndTraps() {
        // « Elemental HERO Wildheart » n'est pas encore dans les données du mod : carte de même nom, sans effet
        CardData wild = CardData.monster(999_001L, "Elemental HERO Wildheart", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH,
                MonsterRace.WARRIOR, 4, 1500, 1600), "");
        RealDuel d = new RealDuel();
        CardInstance hero = d.monster("Beaver Warrior", 0);
        CardInstance wildheart = d.e.state().createCard(wild, 0, ZoneType.HAND);
        d.e.state().moveCard(wildheart, ZoneType.MONSTER_ZONE, 0, 3);
        wildheart.setPosition(FACE_UP_ATTACK);
        CardInstance boomerang = d.hand("Cyclone Boomerang", 0), hole = d.hand("Dark Hole", 0);
        d.setCard("Dust Tornado", 1);
        d.setCard("Pot of Greed", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.offer(0, boomerang).orElseThrow().targetCandidates().contains(hero.uid));
        d.activate(0, boomerang, wildheart);
        d.settle();
        assertEquals(2000, d.atk(wildheart));
        d.activate(0, hole);
        d.settle();
        assertEquals(7800, d.lp(1));
        assertTrue(d.where(1, ZoneType.SPELL_TRAP_ZONE, c -> true).isEmpty());
    }

    @Test
    void fryingPanReturnsTheSpell() {
        RealDuel d = new RealDuel();
        CardInstance pan = d.setCard("Goblin Out of the Frying Pan", 1), pot = d.hand("Pot of Greed", 0);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.handSize(0);
        d.activate(0, pot);
        d.activate(1, pan);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, pot));
        assertEquals(hand, d.handSize(0));
        assertEquals(7500, d.lp(1));
        assertTrue(d.canUse(0, pot));
    }

    @Test
    void malfunctionSetsTheTrapAgain() {
        RealDuel d = new RealDuel();
        CardInstance malfunction = d.setCard("Malfunction", 0), dust = d.setCard("Dust Tornado", 1), a = d.setCard("Pot of Greed", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, dust, a);
        d.activate(0, malfunction);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, dust));
        assertFalse(d.e.state().card(dust.uid).isFaceUp());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, a));
        assertTrue(d.canUse(1, dust), "réactivable tout de suite");
    }

    @Test
    void superJuniorForcesTheWeakestToFight() {
        RealDuel d = new RealDuel();
        CardInstance junior = d.setCard("Super Junior Confrontation", 0), wall = d.monster("Ancient Gear Beast", 0, FACE_UP_DEFENSE),
                strong = d.monster("Jinzo", 1), weak = d.monster("Beaver Warrior", 1);
        d.e.state().moveCard(strong, ZoneType.GRAVEYARD, 1, -1);                 // Jinzo bloquerait le Piège
        strong = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, strong, wall);
        d.activate(0, junior);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
        assertEquals(8000 - 800, d.lp(1), "1200 contre 2000 de DEF");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weak));
        assertEquals(Phase.MAIN2, d.e.state().phase());
    }
}
