package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Spell Ruler (MRL), lot G (vrais IDs). */
class MrlBatchGTest {
    static CardData mon(long id, String name, int level, int atk, int def, MonsterFrame frame) {
        return CardData.monster(id, name, new MonsterData(frame, Set.of(), Attribute.DARK, MonsterRace.FIEND, level, atk, def), "");
    }

    static final CardData CYBER_JAR = mon(34124316L, "Cyber Jar", 3, 900, 900, MonsterFrame.EFFECT);
    static final CardData WEATHER = mon(72053645L, "Weather Report", 4, 950, 1500, MonsterFrame.EFFECT);
    static final CardData KOTODAMA = mon(19406822L, "Kotodama", 3, 0, 1600, MonsterFrame.EFFECT);
    static final CardData RELINQUISHED = mon(64631466L, "Relinquished", 1, 0, 0, MonsterFrame.RITUAL);
    static final CardData SWORDS = CardData.spell(72302403L, "Swords of Revealing Light", SpellType.NORMAL, "");
    static final CardData CHAIN_ENERGY = CardData.spell(79323590L, "Chain Energy", SpellType.CONTINUOUS, "");
    static final CardData TAILOR = CardData.spell(43641473L, "Tailor of the Fickle", SpellType.QUICK_PLAY, "");
    static final CardData HORN = CardData.spell(64047146L, "Horn of the Unicorn", SpellType.EQUIP, "");
    static final CardData MIRROR = CardData.trap(17653779L, "Fairy's Hand Mirror", TrapType.NORMAL, "");
    static final CardData RUSH = CardData.spell(70046172L, "Rush Recklessly", SpellType.QUICK_PLAY, "");
    static final CardData BIG = CardData.monster(31L, "Big", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.FIRE,
            MonsterRace.WARRIOR, 4, 1800, 1000), "");
    static final CardData SMALL = CardData.monster(32L, "Small", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.FIRE,
            MonsterRace.WARRIOR, 2, 500, 500), "");

    static DuelEngine engine(List<CardData> deck0, List<CardData> deck1) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(CYBER_JAR, WEATHER, KOTODAMA, RELINQUISHED, SWORDS, CHAIN_ENERGY, TAILOR, HORN, MIRROR, RUSH,
                BIG, SMALL, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 12L);
        e.start(MrlBatchETest.deck(deck0), MrlBatchETest.deck(deck1), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    static int atk(DuelEngine e, CardInstance c) {
        return e.viewFor(0).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow().atk();
    }

    @Test
    void cyberJarDestroysEverythingThenSummonsLowLevelMonstersAndDrawsTheRest() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance jar = put(e, CYBER_JAR, 0, ZoneType.MONSTER_ZONE, 0);
        jar.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance other = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 0);
        // dessus des Decks : 2 « Small » (Niveau 2) chez le joueur 0, 1 « Big » (Niveau 4) chez le joueur 1
        for (int i = 0; i < 2; i++) e.state().moveCard(e.state().createCard(SMALL, 0, ZoneType.HAND), ZoneType.DECK, 0, 0);
        e.state().moveCard(e.state().createCard(BIG, 1, ZoneType.HAND), ZoneType.DECK, 1, 0);
        int hand0 = e.state().player(0).hand().size(), hand1 = e.state().player(1).hand().size();
        ok(e.submit(0, new Action.FlipSummon(jar.uid)));
        drain(e);                                             // positions : 1re option (Attaque) pour tous
        assertEquals(ZoneType.GRAVEYARD, jar.zone());
        assertEquals(ZoneType.GRAVEYARD, other.zone());
        assertEquals(2, e.state().player(0).monsters().stream().filter(c -> c.data.id() == SMALL.id()).count(), "2 « Small » Invoqués");
        // les 3 autres cartes révélées sont des Beaver Warrior (Niveau 4) : Invoquées aussi, 5 zones remplies
        assertEquals(5, e.state().player(0).monsters().size());
        assertEquals(hand0, e.state().player(0).hand().size(), "aucune carte non Invocable : rien en main");
        assertEquals(1, e.state().player(1).monsters().stream().filter(c -> c.data.id() == BIG.id()).count(), "Niveau 4 : Invoqué");
        assertEquals(5, e.state().player(1).monsters().size());
        assertEquals(hand1, e.state().player(1).hand().size());
    }

    @Test
    void weatherReportDestroysSwordsAndGrantsASecondBattlePhase() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance swords = put(e, SWORDS, 1, ZoneType.SPELL_TRAP_ZONE, 0);
        swords.setFaceUp(true);
        CardInstance weather = put(e, WEATHER, 0, ZoneType.MONSTER_ZONE, 0);
        weather.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance attacker = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 1);
        advanceTo(e, 3, Phase.MAIN1);
        ok(e.submit(0, new Action.FlipSummon(weather.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, swords.zone(), "Swords of Revealing Light détruite");
        advanceTo(e, 3, Phase.BATTLE);
        ok(e.submit(0, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        ok(e.submit(0, new Action.NextPhase()));             // fin de la 1re Battle Phase → 2de Battle Phase
        drain(e);
        assertEquals(Phase.BATTLE, e.state().phase(), "seconde Battle Phase");
        ok(e.submit(0, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        assertEquals(8000 - 2 * 1800, e.state().player(1).lifePoints(), "le même monstre attaque deux fois");
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        assertEquals(Phase.MAIN2, e.state().phase(), "pas de 3e Battle Phase");
    }

    @Test
    void chainEnergyTaxesCardsPlayedFromTheHand() {
        DuelEngine e = engine(List.of(), List.of());
        ok(e.submit(0, new Action.Activate(inHand(e, CHAIN_ENERGY, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(8000, e.state().player(0).lifePoints(), "Chain Energy n'est pas encore face recto quand on l'active");
        ok(e.submit(0, new Action.NormalSummon(inHand(e, SMALL, 0).uid, List.of())));
        drain(e);
        assertEquals(7500, e.state().player(0).lifePoints(), "500 LP pour Invoquer depuis la main");
        ok(e.submit(0, new Action.SetSpellTrap(inHand(e, MIRROR, 0).uid, Action.ANY_ZONE)));
        assertEquals(7000, e.state().player(0).lifePoints(), "500 LP pour Poser depuis la main");
    }

    @Test
    void tailorMovesAnEquipAndHandMirrorRedirectsASpell() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance a = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance b = put(e, SMALL, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance horn = inHand(e, HORN, 0);
        ok(e.submit(0, new Action.Activate(horn.uid, "activate", List.of(a.uid))));
        drain(e);
        assertEquals(2500, atk(e, a));
        ok(e.submit(0, new Action.Activate(inHand(e, TAILOR, 0).uid, "activate", List.of())));
        for (int i = 0; i < 20; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.SelectCards x && x.promptKey().equals("ygocraft.select.tailor_target"))
                ok(e.submit(0, new Action.Select(List.of(b.uid))));
            else if (d instanceof PendingDecision.SelectCards x) ok(e.submit(x.player(), new Action.Select(x.candidates().subList(0, 1))));
            else if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else break;
        }
        assertEquals(1800, atk(e, a), "la Corne quitte le premier monstre");
        assertEquals(1200, atk(e, b), "et équipe le second (+700)");
        // Fairy's Hand Mirror (joueur 1) détourne Rush Recklessly vers l'autre monstre
        CardInstance mirror = put(e, MIRROR, 1, ZoneType.SPELL_TRAP_ZONE, 0);
        mirror.setFaceUp(false);
        ok(e.submit(0, new Action.Activate(inHand(e, RUSH, 0).uid, "activate", List.of(a.uid))));
        var w = assertInstanceOf(PendingDecision.RespondWindow.class, e.pendingDecision());
        assertTrue(w.activatable().stream().anyMatch(x -> x.uid() == mirror.uid), "Fairy's Hand Mirror activable");
        ok(e.submit(1, new Action.Activate(mirror.uid, "activate", List.of(b.uid))));
        drain(e);
        assertEquals(1800, atk(e, a), "le monstre visé au départ n'est pas modifié");
        assertEquals(1900, atk(e, b), "Rush Recklessly s'applique à la nouvelle cible");
    }

    @Test
    void tailorMovingSnatchStealSwapsTheStolenMonster() {
        CardData snatchData = CardData.spell(45986603L, "Snatch Steal", SpellType.EQUIP, "");
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(snatchData, TAILOR, BIG, SMALL, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 13L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        CardInstance a = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance b = put(e, SMALL, 1, ZoneType.MONSTER_ZONE, 1);
        CardInstance snatch = inHand(e, snatchData, 0);
        ok(e.submit(0, new Action.Activate(snatch.uid, "activate", List.of(a.uid))));
        drain(e);
        assertEquals(0, a.controller());
        ok(e.submit(0, new Action.Activate(inHand(e, TAILOR, 0).uid, "activate", List.of())));
        drain(e);                                             // seule cible correcte : « Small » (contrôlé par l'adversaire)
        assertEquals(1, a.controller(), "l'ancien monstre revient à son propriétaire");
        assertEquals(0, b.controller(), "le nouveau monstre équipé est pris");
    }

    @Test
    void relinquishedAbsorbsAMonsterAndKotodamaDestroysDuplicates() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance rel = put(e, RELINQUISHED, 0, ZoneType.MONSTER_ZONE, 0);
        rel.markProperlySummoned();
        CardInstance victim = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(rel.uid, "absorb", List.of(victim.uid))));
        drain(e);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, victim.zone(), "le monstre adverse devient une Carte d'Équipement");
        assertEquals(1800, atk(e, rel), "Relinquished prend l'ATK du monstre équipé");
        // Kotodama : un 2e « Small » face recto est détruit
        DuelEngine f = engine(List.of(), List.of());
        put(f, KOTODAMA, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance first = put(f, SMALL, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance second = inHand(f, SMALL, 0);
        ok(f.submit(0, new Action.NormalSummon(second.uid, List.of())));
        drain(f);
        assertEquals(ZoneType.GRAVEYARD, second.zone(), "le nouveau « Small » est détruit");
        assertEquals(ZoneType.MONSTER_ZONE, first.zone(), "l'ancien reste");
    }
}
