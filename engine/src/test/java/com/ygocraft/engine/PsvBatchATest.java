package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pharaoh's Servant (PSV), lot A (vrais IDs). */
class PsvBatchATest {
    static CardData monster(long id, String name, MonsterFrame f, Attribute a, MonsterRace r, int level, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(f, Set.of(), a, r, level, atk, def), "");
    }

    static final CardData RAIN_OF_MERCY = CardData.spell(66719324L, "Rain of Mercy", SpellType.NORMAL, "");
    static final CardData GIFT_OF_ELF = CardData.trap(98299011L, "Gift of The Mystical Elf", TrapType.NORMAL, "");
    static final CardData BUSTER_BLADER = monster(78193831L, "Buster Blader", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.WARRIOR, 7, 2600, 2300);
    static final CardData GRAVITY_BIND = CardData.trap(85742772L, "Gravity Bind", TrapType.CONTINUOUS, "");
    static final CardData INSECT_BARRIER = CardData.spell(23615409L, "Insect Barrier", SpellType.CONTINUOUS, "");
    static final CardData LADYBUG = monster(83994646L, "4-Starred Ladybug of Doom", MonsterFrame.EFFECT, Attribute.WIND, MonsterRace.INSECT, 3, 800, 1200);
    static final CardData BITE_SHOES = monster(50122883L, "Bite Shoes", MonsterFrame.EFFECT, Attribute.DARK, MonsterRace.FIEND, 2, 500, 300);
    static final CardData BACKUP_SOLDIER = CardData.trap(36280194L, "Backup Soldier", TrapType.NORMAL, "");
    static final CardData LIMITER_REMOVAL = CardData.spell(23171610L, "Limiter Removal", SpellType.QUICK_PLAY, "");
    static final CardData VERMIN = monster(6104968L, "Bubonic Vermin", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.BEAST, 3, 900, 600);
    static final CardData INSECT_IMITATION = CardData.spell(96965364L, "Insect Imitation", SpellType.NORMAL, "");

    static final CardData DRAGON = monster(901L, "Dragon", MonsterFrame.NORMAL, Attribute.LIGHT, MonsterRace.DRAGON, 4, 1200, 1000);
    static final CardData LV4 = monster(902L, "Level 4", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1500, 1000);
    static final CardData LV3 = monster(903L, "Level 3", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 3, 1000, 1000);
    static final CardData MACHINE = monster(904L, "Machine", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.MACHINE, 4, 1600, 1000);
    static final CardData INSECT = monster(905L, "Insect", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.INSECT, 4, 1300, 1000);
    static final CardData BIG_NORMAL = monster(906L, "Big Normal", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1800, 1000);
    static final CardData EFFECT_MON = monster(907L, "Effect", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1000, 1000);
    static final CardData FUSION = monster(908L, "Fusion", MonsterFrame.FUSION, Attribute.EARTH, MonsterRace.WARRIOR, 5, 1400, 1000);

    static DuelEngine engine(List<CardData> deck0) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(RAIN_OF_MERCY, GIFT_OF_ELF, BUSTER_BLADER, GRAVITY_BIND, INSECT_BARRIER, LADYBUG,
                BITE_SHOES, BACKUP_SOLDIER, LIMITER_REMOVAL, VERMIN, INSECT_IMITATION, DRAGON, LV4, LV3, MACHINE, INSECT, BIG_NORMAL,
                EFFECT_MON, FUSION, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 7L);
        e.start(MrlBatchETest.deck(deck0), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    static CardInstance setTrap(DuelEngine e, CardData d, int p) {
        CardInstance c = put(e, d, p, ZoneType.SPELL_TRAP_ZONE, 0);
        c.setFaceUp(false);
        return c;
    }

    static int atk(DuelEngine e, CardInstance c) {
        return e.viewFor(0).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow().atk();
    }

    static CardInstance setMonster(DuelEngine e, CardData d, int p, int seq) {
        CardInstance c = put(e, d, p, ZoneType.MONSTER_ZONE, seq);
        c.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        return c;
    }

    @Test
    void rainOfMercyAndGiftOfTheMysticalElfGainLifePoints() {
        DuelEngine e = engine(List.of());
        ok(e.submit(0, new Action.Activate(inHand(e, RAIN_OF_MERCY, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(9000, e.state().player(0).lifePoints());
        assertEquals(9000, e.state().player(1).lifePoints(), "les deux joueurs");
        put(e, LV4, 0, ZoneType.MONSTER_ZONE, 0);
        put(e, LV3, 1, ZoneType.MONSTER_ZONE, 0);
        setMonster(e, LV3, 1, 1);                                        // face verso : compte aussi
        ok(e.submit(0, new Action.Activate(setTrap(e, GIFT_OF_ELF, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(9900, e.state().player(0).lifePoints(), "300 × 3 monstres");
    }

    @Test
    void busterBladerCountsOpponentsFaceUpDragonsAndGraveyardDragons() {
        DuelEngine e = engine(List.of());
        CardInstance blader = put(e, BUSTER_BLADER, 0, ZoneType.MONSTER_ZONE, 0);
        assertEquals(2600, atk(e, blader));
        put(e, DRAGON, 1, ZoneType.MONSTER_ZONE, 0);
        setMonster(e, DRAGON, 1, 1);                                     // face verso : Type inconnu, ne compte pas
        put(e, DRAGON, 1, ZoneType.GRAVEYARD, 0);
        put(e, DRAGON, 0, ZoneType.GRAVEYARD, 0);                        // son propre Cimetière : ne compte pas
        assertEquals(3600, atk(e, blader), "+500 × (1 sur le Terrain + 1 au Cimetière adverse)");
    }

    @Test
    void gravityBindAndInsectBarrierForbidAttacks() {
        DuelEngine e = engine(List.of());
        CardInstance bind = put(e, GRAVITY_BIND, 1, ZoneType.SPELL_TRAP_ZONE, 0);
        bind.setFaceUp(true);
        CardInstance lv4 = put(e, LV4, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance lv3 = put(e, LV3, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance insect = put(e, INSECT, 0, ZoneType.MONSTER_ZONE, 2);
        MrlBatchFTest.advanceTo(e, 3, Phase.BATTLE);
        assertFalse(e.submit(0, new Action.DeclareAttack(lv4.uid, Action.DeclareAttack.DIRECT)).accepted(), "Niveau 4 : interdit");
        CardInstance barrier = put(e, INSECT_BARRIER, 1, ZoneType.SPELL_TRAP_ZONE, 1);
        barrier.setFaceUp(true);
        e.state().moveCard(bind, ZoneType.GRAVEYARD, 1, -1);
        assertFalse(e.submit(0, new Action.DeclareAttack(insect.uid, Action.DeclareAttack.DIRECT)).accepted(), "Insecte adverse : interdit");
        ok(e.submit(0, new Action.DeclareAttack(lv3.uid, Action.DeclareAttack.DIRECT)));
    }

    @Test
    void ladybugDestroysOnlyFaceUpLevel4OpponentMonsters() {
        DuelEngine e = engine(List.of());
        CardInstance bug = setMonster(e, LADYBUG, 0, 0);
        CardInstance up4 = put(e, LV4, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance down4 = setMonster(e, LV4, 1, 1);
        CardInstance up3 = put(e, LV3, 1, ZoneType.MONSTER_ZONE, 2);
        CardInstance mine4 = put(e, LV4, 0, ZoneType.MONSTER_ZONE, 1);
        ok(e.submit(0, new Action.FlipSummon(bug.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, up4.zone());
        assertEquals(ZoneType.MONSTER_ZONE, down4.zone(), "face verso : son Niveau n'est pas connu");
        assertEquals(ZoneType.MONSTER_ZONE, up3.zone());
        assertEquals(ZoneType.MONSTER_ZONE, mine4.zone(), "seulement chez l'adversaire");
    }

    @Test
    void biteShoesChangesTheBattlePositionOfAFaceUpMonster() {
        DuelEngine e = engine(List.of());
        CardInstance shoes = setMonster(e, BITE_SHOES, 0, 0);
        CardInstance target = put(e, LV4, 1, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.FlipSummon(shoes.uid)));
        drain(e);                                                         // le choix prend le 1er monstre face recto
        long changed = e.state().monstersOnField().stream().filter(m -> m.position() == BattlePosition.FACE_UP_DEFENSE).count();
        assertEquals(1, changed, "un monstre face recto est passé en Défense");
        assertTrue(target.position() == BattlePosition.FACE_UP_DEFENSE || shoes.position() == BattlePosition.FACE_UP_DEFENSE);
    }

    @Test
    void backupSoldierReturnsUpToThreeNonEffectMonstersAndFusionsGoBackToTheExtraDeck() {
        DuelEngine e = engine(List.of());
        CardInstance a = put(e, LV3, 0, ZoneType.GRAVEYARD, 0);
        CardInstance fusion = put(e, FUSION, 0, ZoneType.GRAVEYARD, 0);
        CardInstance effect = put(e, EFFECT_MON, 0, ZoneType.GRAVEYARD, 0);
        CardInstance big = put(e, BIG_NORMAL, 0, ZoneType.GRAVEYARD, 0);
        CardInstance soldier = setTrap(e, BACKUP_SOLDIER, 0);
        assertFalse(e.submit(0, new Action.Activate(soldier.uid, "activate", List.of(a.uid))).accepted(), "moins de 5 monstres au Cimetière");
        put(e, LV4, 0, ZoneType.GRAVEYARD, 0);
        assertFalse(e.submit(0, new Action.Activate(soldier.uid, "activate", List.of(effect.uid))).accepted(), "un monstre à effet n'est pas une cible");
        assertFalse(e.submit(0, new Action.Activate(soldier.uid, "activate", List.of(big.uid))).accepted(), "1800 ATK : trop fort");
        ok(e.submit(0, new Action.Activate(soldier.uid, "activate", List.of(a.uid, fusion.uid))));
        drain(e);
        assertEquals(ZoneType.HAND, a.zone());
        assertEquals(ZoneType.EXTRA_DECK, fusion.zone(), "une Fusion « ajoutée à la main » retourne dans l'Extra Deck");
    }

    @Test
    void limiterRemovalDoublesMachinesThenDestroysThemAtTheEndPhase() {
        DuelEngine e = engine(List.of());
        CardInstance machine = put(e, MACHINE, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance other = put(e, LV4, 0, ZoneType.MONSTER_ZONE, 1);
        ok(e.submit(0, new Action.Activate(inHand(e, LIMITER_REMOVAL, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(3200, atk(e, machine));
        assertEquals(1500, atk(e, other));
        MrlBatchFTest.advanceTo(e, 2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, machine.zone(), "détruit pendant la End Phase");
        assertEquals(ZoneType.MONSTER_ZONE, other.zone());
    }

    @Test
    void bubonicVerminSummonsACopyFaceDownFromTheDeck() {
        DuelEngine e = engine(List.of(VERMIN));
        CardInstance vermin = setMonster(e, VERMIN, 0, 0);
        int before = e.state().player(0).monsters().size();
        ok(e.submit(0, new Action.FlipSummon(vermin.uid)));
        drain(e);
        List<CardInstance> copies = e.state().player(0).monsters().stream().filter(m -> m.data.id() == VERMIN.id() && m != vermin).toList();
        assertEquals(before + 1, e.state().player(0).monsters().size());
        assertEquals(1, copies.size());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, copies.getFirst().position());
    }

    @Test
    void insectImitationSummonsAnInsectOneLevelHigher() {
        DuelEngine e = engine(List.of(INSECT));                           // Insecte Niveau 4 dans le Deck
        CardInstance lv4 = put(e, LV4, 0, ZoneType.MONSTER_ZONE, 0);     // Niveau 4 : pas d'Insecte Niveau 5
        CardInstance imitation = inHand(e, INSECT_IMITATION, 0);
        assertFalse(e.submit(0, new Action.Activate(imitation.uid, "activate", List.of())).accepted(), "aucun sacrifice possible");
        CardInstance lv3 = put(e, LV3, 0, ZoneType.MONSTER_ZONE, 1);
        ok(e.submit(0, new Action.Activate(imitation.uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, lv3.zone(), "le Niveau 3 est sacrifié");
        assertEquals(ZoneType.MONSTER_ZONE, lv4.zone());
        assertTrue(e.state().player(0).monsters().stream().anyMatch(m -> m.data.id() == INSECT.id()), "Insecte Niveau 4 Invoqué");
    }
}
