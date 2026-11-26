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
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pharaoh's Servant (PSV), lot C : dommages, LP, Pièges « Quand… », retournement sans effet FLIP. */
class PsvBatchCTest {
    static final CardData HEALER = CardData.trap(2130625L, "Numinous Healer", TrapType.NORMAL, "");
    static final CardData ATTACK_RECEIVE = CardData.trap(63689843L, "Attack and Receive", TrapType.NORMAL, "");
    static final CardData MINOR_GOBLIN = CardData.trap(1918087L, "Minor Goblin Official", TrapType.CONTINUOUS, "");
    static final CardData BURNING_LAND = CardData.spell(24294108L, "Burning Land", SpellType.CONTINUOUS, "");
    static final CardData SOLEMN_WISHES = CardData.trap(35346968L, "Solemn Wishes", TrapType.CONTINUOUS, "");
    static final CardData SKULL_INVITATION = CardData.trap(98139712L, "Skull Invitation", TrapType.CONTINUOUS, "");
    static final CardData CHAIN_DESTRUCTION = CardData.trap(1248895L, "Chain Destruction", TrapType.NORMAL, "");
    static final CardData MICHIZURE = CardData.trap(37580756L, "Michizure", TrapType.NORMAL, "");
    static final CardData SHADOW_OF_EYES = CardData.trap(58621589L, "Shadow of Eyes", TrapType.NORMAL, "");
    static final CardData CEASEFIRE = CardData.trap(36468556L, "Ceasefire", TrapType.NORMAL, "");
    static final CardData FIELD = CardData.spell(4614116L, "Sogen", SpellType.FIELD, "");
    static final CardData NORMAL = monster(921L, "Normal", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1800, 1000);
    static final CardData SMALL = monster(922L, "Small", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 3, 1000, 1000);
    static final CardData BIG = monster(923L, "Big", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 2100, 1000);
    static final CardData FLIPPER = monster(83994646L, "4-Starred Ladybug of Doom", MonsterFrame.EFFECT, Attribute.WIND, MonsterRace.INSECT, 3, 800, 1200);

    static DuelEngine engine(List<CardData> deck0, List<CardData> deck1) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(HEALER, ATTACK_RECEIVE, MINOR_GOBLIN, BURNING_LAND, SOLEMN_WISHES, SKULL_INVITATION,
                CHAIN_DESTRUCTION, MICHIZURE, SHADOW_OF_EYES, CEASEFIRE, FIELD, NORMAL, SMALL, BIG, FLIPPER, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 13L);
        e.start(MrlBatchETest.deck(deck0), MrlBatchETest.deck(deck1), 0);
        return e;
    }

    static CardInstance setTrap(DuelEngine e, CardData d, int p, int seq) {
        CardInstance c = put(e, d, p, ZoneType.SPELL_TRAP_ZONE, seq);
        c.setFaceUp(false);
        return c;
    }

    static CardInstance faceUp(DuelEngine e, CardData d, int p, int seq) {
        CardInstance c = put(e, d, p, ZoneType.SPELL_TRAP_ZONE, seq);
        c.setFaceUp(true);
        return c;
    }

    /** Laisse passer les fenêtres jusqu'à ce que {@code player} puisse activer {@code card}, puis l'active. */
    static void activateWhenPossible(DuelEngine e, int player, CardInstance card, List<Integer> targets) {
        for (int i = 0; i < 40; i++) {
            PendingDecision d = e.pendingDecision();
            if (d.player() == player && (d instanceof PendingDecision.RespondWindow || d instanceof PendingDecision.OpenGameState)
                    && e.activatable(player).stream().anyMatch(a -> a.uid() == card.uid)) {
                ok(e.submit(player, new Action.Activate(card.uid, "activate", targets)));
                return;
            }
            if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.PlaceTrigger t) ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
            else fail("pas de fenêtre pour activer " + card.data.name() + " : " + d);
        }
        fail("jamais activable : " + card.data.name());
    }

    @Test
    void numinousHealerAndAttackAndReceiveAnswerBattleDamage() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance healer = setTrap(e, HEALER, 0, 0);
        CardInstance receive = setTrap(e, ATTACK_RECEIVE, 0, 1);
        put(e, HEALER, 0, ZoneType.GRAVEYARD, 0);
        put(e, ATTACK_RECEIVE, 0, ZoneType.GRAVEYARD, 0);
        put(e, ATTACK_RECEIVE, 0, ZoneType.GRAVEYARD, 0);
        CardInstance attacker = put(e, NORMAL, 1, ZoneType.MONSTER_ZONE, 0);
        assertTrue(e.activatable(0).stream().noneMatch(a -> a.uid() == healer.uid), "pas de dommages : pas activable");
        MrlBatchFTest.advanceTo(e, 2, Phase.BATTLE);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
        activateWhenPossible(e, 0, healer, List.of());
        drain(e);
        assertEquals(8000 - 1800 + 1000 + 500, e.state().player(0).lifePoints(), "+1000 et +500 par Numinous Healer au Cimetière");
        CardInstance attacker2 = put(e, SMALL, 1, ZoneType.MONSTER_ZONE, 1);
        ok(e.submit(1, new Action.DeclareAttack(attacker2.uid, Action.DeclareAttack.DIRECT)));
        activateWhenPossible(e, 0, receive, List.of());
        drain(e);
        assertEquals(8000 - 700 - 600, e.state().player(1).lifePoints(), "700 + 300 × 2 Attack and Receive au Cimetière");
    }

    @Test
    void minorGoblinOfficialAndBurningLandBurnDuringStandbyPhases() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance goblin = setTrap(e, MINOR_GOBLIN, 0, 0);
        assertTrue(e.activatable(0).stream().noneMatch(a -> a.uid() == goblin.uid), "l'adversaire a plus de 3000 LP");
        e.state().setLifePoints(1, 3000);
        CardInstance field = put(e, FIELD, 1, ZoneType.FIELD_ZONE, 0);
        field.setFaceUp(true);
        ok(e.submit(0, new Action.Activate(goblin.uid, "activate", List.of())));
        drain(e);
        ok(e.submit(0, new Action.Activate(e.state().createCard(BURNING_LAND, 0, ZoneType.HAND).uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, field.zone(), "Burning Land détruit les Magies de Terrain à l'activation");
        MrlBatchFTest.advanceTo(e, 2, Phase.MAIN1);
        assertEquals(3000 - 500 - 500, e.state().player(1).lifePoints(), "Standby adverse : Minor Goblin + Burning Land");
        MrlBatchFTest.advanceTo(e, 3, Phase.MAIN1);
        assertEquals(8000 - 500, e.state().player(0).lifePoints(), "votre Standby : seulement Burning Land (joueur du tour)");
        assertEquals(2000, e.state().player(1).lifePoints());
    }

    @Test
    void solemnWishesHealsOncePerDrawAndSkullInvitationBurnsEachCardSent() {
        DuelEngine e = engine(List.of(), List.of());
        faceUp(e, SOLEMN_WISHES, 0, 0);
        MrlBatchFTest.advanceTo(e, 3, Phase.MAIN1);
        assertEquals(8500, e.state().player(0).lifePoints(), "pioche du tour 3 : +500 (pas de pioche au tour 1, tour 2 adverse)");
        faceUp(e, SKULL_INVITATION, 1, 0);
        CardInstance mine = put(e, SMALL, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance theirs1 = put(e, SMALL, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance theirs2 = put(e, SMALL, 1, ZoneType.MONSTER_ZONE, 1);
        // Raigeki (LOB) : les deux monstres adverses vont au Cimetière en même temps → 600 à leur propriétaire
        CardInstance raigeki = e.state().createCard(CardData.spell(12580477L, "Raigeki", SpellType.NORMAL, ""), 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(raigeki.uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, theirs1.zone());
        assertEquals(ZoneType.GRAVEYARD, theirs2.zone());
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone());
        assertEquals(8000 - 600, e.state().player(1).lifePoints(), "300 × 2 cartes au propriétaire");
        assertEquals(8500 - 300, e.state().player(0).lifePoints(), "Raigeki elle-même va au Cimetière : 300 à son propriétaire");
    }

    @Test
    void chainDestructionDestroysCopiesInHandAndDeck() {
        DuelEngine e = engine(List.of(), List.of(SMALL, SMALL));
        CardInstance chain = setTrap(e, CHAIN_DESTRUCTION, 0, 0);
        CardInstance inHand = e.state().createCard(SMALL, 1, ZoneType.HAND);
        CardInstance summoned = e.state().createCard(SMALL, 1, ZoneType.HAND);
        MrlBatchFTest.advanceTo(e, 2, Phase.MAIN1);
        ok(e.submit(1, new Action.NormalSummon(summoned.uid, List.of())));
        activateWhenPossible(e, 0, chain, List.of(summoned.uid));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, inHand.zone());
        assertTrue(e.state().player(1).deck().stream().noneMatch(c -> c.data.id() == SMALL.id()), "copies du Deck envoyées au Cimetière");
        assertEquals(ZoneType.MONSTER_ZONE, summoned.zone(), "le monstre ciblé lui-même reste");
    }

    @Test
    void michizureDestroysAMonsterWhenYoursIsDestroyedByBattle() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance michizure = setTrap(e, MICHIZURE, 0, 0);
        CardInstance weak = put(e, SMALL, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance attacker = put(e, NORMAL, 1, ZoneType.MONSTER_ZONE, 0);
        MrlBatchFTest.advanceTo(e, 2, Phase.BATTLE);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, weak.uid)));
        activateWhenPossible(e, 0, michizure, List.of(attacker.uid));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, weak.zone());
        assertEquals(ZoneType.GRAVEYARD, attacker.zone(), "Michizure détruit l'attaquant");
    }

    @Test
    void shadowOfEyesFlipsASetMonsterWithoutItsFlipEffect() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance shadow = setTrap(e, SHADOW_OF_EYES, 0, 0);
        put(e, NORMAL, 0, ZoneType.MONSTER_ZONE, 0);                    // le Ladybug détruirait un Niveau 4 s'il s'activait
        CardInstance bug = e.state().createCard(FLIPPER, 1, ZoneType.HAND);
        MrlBatchFTest.advanceTo(e, 2, Phase.MAIN1);
        ok(e.submit(1, new Action.SetMonster(bug.uid, List.of())));
        assertTrue(e.pendingDecision() instanceof PendingDecision.RespondWindow w && w.player() == 0, "fenêtre de réponse à la Pose");
        ok(e.submit(0, new Action.Activate(shadow.uid, "activate", List.of(bug.uid))));
        drain(e);
        assertEquals(BattlePosition.FACE_UP_ATTACK, bug.position());
        assertEquals(1, e.state().player(0).monsters().size(), "effet FLIP non activé");
    }

    @Test
    void setWithoutPossibleAnswerOpensNoWindow() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance mon = e.state().createCard(SMALL, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.SetMonster(mon.uid, List.of())));
        assertTrue(e.pendingDecision() instanceof PendingDecision.OpenGameState o && o.player() == 0, "l'adversaire n'a rien : pas de fenêtre");
    }

    @Test
    void ceasefireFlipsFaceDownMonstersWithoutEffectAndBurnsPerEffectMonster() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance fire = setTrap(e, CEASEFIRE, 0, 0);
        CardInstance bug = put(e, FLIPPER, 1, ZoneType.MONSTER_ZONE, 0);
        bug.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance mine = put(e, NORMAL, 0, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(fire.uid, "activate", List.of())));
        drain(e);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, bug.position());
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone(), "l'effet FLIP du Ladybug ne s'active pas");
        assertEquals(8000 - 500, e.state().player(1).lifePoints(), "500 × 1 monstre à effet");
    }
}
