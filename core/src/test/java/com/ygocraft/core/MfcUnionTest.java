package com.ygocraft.core;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchBTest.until;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/** MFC, monstres Union (24f-4) : la règle des Unions et les Unions de MFC, avec les vraies données ({@link RealDuel}). */
class MfcUnionTest {

    /** Équipe l'Union {@code union} (monstre face recto) à {@code holder} par son effet, chaîne résolue. */
    static void equip(RealDuel d, int p, CardInstance union, CardInstance holder) {
        d.activate(p, union, "union_equip", holder);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, union.zone(), union + " équipée");
        assertTrue(union.isFaceUp());
        assertEquals(holder.uid, union.equippedToUid());
    }

    // ================================================================== règle des Unions

    @Test
    void yDragonHeadEquipsToXHeadCannonThenUnequipsOnALaterTurn() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        CardInstance other = d.monster("Celtic Guardian", 0);
        d.monster("Dark Blade", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, y, "union_unequip").isEmpty(), "pas équipée : rien à déséquiper");
        ActivatableEffect a = d.offer(0, y, "union_equip").orElseThrow();
        assertEquals(List.of(x.uid), a.targetCandidates(), "seulement « X-Head Cannon » contrôlé par le joueur");
        assertFalse(a.targetCandidates().contains(other.uid));
        equip(d, 0, y, x);
        assertEquals(1800 + 400, d.e.effectiveAtk(x));
        assertEquals(1500 + 400, d.e.effectiveDef(x));
        assertTrue(d.offer(0, y, "union_unequip").isEmpty(), "une seule fois par tour pour les deux effets");

        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, y, "union_unequip");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, y.zone());
        assertEquals(BattlePosition.FACE_UP_ATTACK, y.position());
        assertNull(y.equippedToUid());
        assertEquals(1800, d.e.effectiveAtk(x), "bonus perdu");
        assertTrue(d.events(DuelEvent.Summoned.class).stream().anyMatch(s -> s.uid() == y.uid && s.type().isSpecial()),
                "Invoquée Spécialement");
        assertTrue(d.offer(0, y, "union_equip").isEmpty(), "déjà utilisé ce tour-ci");
    }

    @Test
    void yDragonHeadIsDestroyedInsteadOfTheMonsterByEffectAndByBattle() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, 0, y, x);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, x.zone(), "Dark Hole : X-Head Cannon reste");
        assertEquals(ZoneType.GRAVEYARD, y.zone(), "Y-Dragon Head détruite à sa place");

        CardInstance z = d.monster("Z-Metal Tank", 0);
        d.advanceTo(3, Phase.MAIN1);
        equip(d, 0, z, x);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, 0, x, blue);
        assertEquals(ZoneType.MONSTER_ZONE, x.zone(), "au combat aussi : X-Head Cannon reste");
        assertEquals(ZoneType.GRAVEYARD, z.zone(), "Z-Metal Tank détruite à sa place");
        assertEquals(8000 - (3000 - 2400), d.lp(0), "les dommages de combat restent");
    }

    @Test
    void aUnionDestroyedTogetherWithItsMonsterCannotBeDestroyedInstead() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 1);
        CardInstance y = d.monster("Y-Dragon Head", 1);
        d.advanceTo(2, Phase.MAIN1);
        equip(d, 1, y, x);
        d.advanceTo(3, Phase.MAIN1);
        while (d.e.state().player(0).hand().size() < 5) d.hand("Beaver Warrior", 0);
        d.activate(0, d.hand("Final Destiny", 0));                       // « Destroy all cards on the field »
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, x.zone(), "l'Union détruite en même temps ne le protège pas (EDOPro)");
        assertEquals(ZoneType.GRAVEYARD, y.zone());
    }

    @Test
    void oldUnionsProtectOnlyInBattleAndAreDestroyedWhenTheMonsterLeaves() {
        RealDuel d = new RealDuel();
        CardInstance blade = d.monster("Dark Blade", 0);
        CardInstance kiryu = d.monster("Kiryu", 0);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, 0, kiryu, blade);
        assertEquals(1800 + 900, d.e.effectiveAtk(blade));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, blade.zone(), "« destroyed as a result of battle » : pas contre un effet");
        assertEquals(ZoneType.GRAVEYARD, kiryu.zone(), "l'Union sans monstre est détruite");
    }

    @Test
    void oneUnionPerMonsterForOldUnionsButModernUnionsStack() {
        RealDuel d = new RealDuel();
        CardInstance blade = d.monster("Dark Blade", 0);
        CardInstance kiryu = d.monster("Kiryu", 0);
        CardInstance pitch = d.monster("Pitch-Dark Dragon", 0);
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, 0, kiryu, blade);
        assertTrue(d.offer(0, pitch, "union_equip").isEmpty(), "Dark Blade a déjà une Union");
        equip(d, 0, y, x);
        CardInstance z = d.hand("Z-Metal Tank", 0);
        d.e.state().moveCard(z, ZoneType.MONSTER_ZONE, 0, d.e.state().player(0).freeMonsterZone());
        z.setPosition(BattlePosition.FACE_UP_ATTACK);
        assertTrue(d.offer(0, z, "union_equip").orElseThrow().targetCandidates().contains(x.uid),
                "Z-Metal Tank (texte actuel) peut aussi s'équiper à X-Head Cannon");
    }

    @Test
    void aUnionWhoseTargetIsGoneIsSentToTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, y, "union_equip", x);
        d.e.state().moveCard(x, ZoneType.HAND, 0, -1);           // la cible quitte le Terrain avant la résolution
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, y.zone(), "cible partie : l'Union est envoyée au Cimetière (EDOPro)");
        assertTrue(d.events(DuelEvent.CardDestroyed.class).stream().noneMatch(c -> c.uid() == y.uid), "envoyée, pas détruite");
    }

    @Test
    void modernUnionsChooseTheirPositionWhenUnequippedOldOnesAttack() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        CardInstance blade = d.monster("Dark Blade", 0);
        CardInstance kiryu = d.monster("Kiryu", 0);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, 0, y, x);
        equip(d, 0, kiryu, blade);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, y, "union_unequip");
        d.passAll();
        PgdBatchATest.option(d, "ygocraft.option.defense");                 // « Special Summon it » : au choix (EDOPro)
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, y.position());
        d.activate(0, kiryu, "union_unequip");
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, kiryu.position(), "« in face-up Attack Position » : sans question");
    }

    @Test
    void aUnionThatLeftTheFieldAndCameBackCanUseItsEffectAgainThatTurn() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, 0, y, x);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, y.zone(), "détruite à la place de X-Head Cannon");
        d.activate(0, d.hand("Monster Reborn", 0), y);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, y.zone());
        assertTrue(y.isFaceUp());
        assertTrue(d.offer(0, y, "union_equip").isPresent(), "revenue sur le Terrain : nouvelle carte, « once per turn » neuf");
    }

    // ================================================================== effets des Unions de MFC

    @Test
    void kiryuIsTributedSoDarkBladeAttacksDirectly() {
        RealDuel d = new RealDuel();
        CardInstance blade = d.monster("Dark Blade", 0);
        CardInstance kiryu = d.monster("Kiryu", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.offer(0, kiryu, "kiryu_direct").isEmpty(), "seulement équipée");
        equip(d, 0, kiryu, blade);
        d.activate(0, kiryu, "kiryu_direct");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, kiryu.zone(), "Sacrifiée");
        assertEquals(1800, d.e.effectiveAtk(blade));
        d.toBattle(3);
        attack(d, 0, blade, null);
        assertEquals(8000 - 1800, d.lp(1), "attaque directe malgré Blue-Eyes");
    }

    @Test
    void pitchDarkDragonAndKoitsuGivePiercingDamage() {
        RealDuel d = new RealDuel();
        CardInstance blade = d.monster("Dark Blade", 0);
        CardInstance pitch = d.monster("Pitch-Dark Dragon", 0);
        CardInstance aitsu = d.monster("Aitsu", 0);
        CardInstance koitsu = d.monster("Koitsu", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance wall2 = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        equip(d, 0, pitch, blade);
        equip(d, 0, koitsu, aitsu);
        assertEquals(2200, d.e.effectiveAtk(blade));
        assertEquals(100 + 3000, d.e.effectiveAtk(aitsu));
        assertEquals(100, d.e.effectiveDef(aitsu), "Koitsu : ATK seulement");
        d.toBattle(3);
        attack(d, 0, blade, wall);
        assertEquals(8000 - (2200 - 1500), d.lp(1));
        attack(d, 0, aitsu, wall2);
        assertEquals(8000 - 700 - (3100 - 1500), d.lp(1));
    }

    @Test
    void freezingBeastDestroysAFaceDownSpellOrTrapAfterBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance burning = d.monster("Burning Beast", 0);
        CardInstance freezing = d.monster("Freezing Beast", 0);
        CardInstance setCard = d.setCard("Trap Hole", 1);
        CardInstance faceUp = d.setCard("Kishido Spirit", 1);
        faceUp.setFaceUp(true);
        d.advanceTo(3, Phase.MAIN1);
        equip(d, 0, freezing, burning);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(burning.uid, Action.DeclareAttack.DIRECT));
        PendingDecision.SelectCards q = until(d, "ygocraft.select.destroy_spell_trap");
        assertEquals(List.of(setCard.uid), q.candidates(), "seulement les cartes face verso");
        pick(d, setCard);
        d.settle();
        assertEquals(8000 - 1500, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, setCard.zone());
        assertTrue(faceUp.zone().isOnField());
    }

    @Test
    void burningBeastDestroysAFaceUpSpellOrTrapIncludingUnionEquips() {
        RealDuel d = new RealDuel();
        CardInstance burning = d.monster("Burning Beast", 0);
        CardInstance freezing = d.monster("Freezing Beast", 0);
        CardInstance faceUp = d.setCard("Kishido Spirit", 1);
        faceUp.setFaceUp(true);
        d.setCard("Trap Hole", 1);
        d.advanceTo(3, Phase.MAIN1);
        equip(d, 0, burning, freezing);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(freezing.uid, Action.DeclareAttack.DIRECT));
        PendingDecision.SelectCards q = until(d, "ygocraft.select.destroy_spell_trap");
        assertTrue(q.candidates().containsAll(List.of(faceUp.uid, burning.uid)), "face recto, l'Union équipée comprise");
        assertEquals(2, q.candidates().size());
        pick(d, faceUp);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, faceUp.zone());
    }

    @Test
    void zombieTigerMakesTheOpponentDiscardWhenItsMonsterDestroysOne() {
        RealDuel d = new RealDuel();
        CardInstance commander = d.monster("Decayed Commander", 0);
        CardInstance tiger = d.monster("Zombie Tiger", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        equip(d, 0, tiger, commander);
        assertEquals(1000 + 500, d.e.effectiveAtk(commander));
        int hand = d.e.state().player(1).hand().size();
        assertTrue(hand > 0);
        d.toBattle(3);
        attack(d, 0, commander, foe);
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(hand - 1, d.e.state().player(1).hand().size(), "1 carte au hasard défaussée");
        assertEquals(1, d.events(DuelEvent.CardDiscarded.class).size());
    }

    @Test
    void secondGoblinChangesGiantOrcsPositionOncePerTurn() {
        RealDuel d = new RealDuel();
        CardInstance orc = d.monster("Giant Orc", 0);
        CardInstance goblin = d.monster("Second Goblin", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, goblin, "goblin_position").isEmpty(), "pas équipée");
        equip(d, 0, goblin, orc);
        d.activate(0, goblin, "goblin_position");
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, orc.position());
        assertTrue(d.offer(0, goblin, "goblin_position").isEmpty(), "une fois par tour");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, goblin, "goblin_position");
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, orc.position());
    }

    @Test
    void vampiricOrchisCallsDesDendleWhichMakesATokenForEachKill() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance orchis = d.hand("Vampiric Orchis", 0);
        CardInstance dendle = d.hand("Des Dendle", 0);
        d.ok(0, new Action.NormalSummon(orchis.uid, List.of()));
        PendingDecision.PlaceTrigger t = null;
        for (int i = 0; i < 10 && t == null; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger p) t = p;
            else d.ok(d.decision().player(), new Action.Pass());
        }
        assertNotNull(t, "déclencheur proposé");
        assertTrue(t.optional());
        d.ok(0, new Action.Activate(orchis.uid, "orchis", List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, dendle.zone(), "Des Dendle Invoqué depuis la main");
        equip(d, 0, dendle, orchis);
        d.toBattle(3);
        attack(d, 0, orchis, foe);
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        List<CardInstance> tokens = d.e.state().player(0).monsters().stream().filter(CardInstance::isToken).toList();
        assertEquals(1, tokens.size(), "1 « Wicked Plant Token »");
        assertEquals(MfcScripts.WICKED_PLANT_TOKEN.id(), tokens.getFirst().data.id());
        assertEquals(800, d.e.effectiveAtk(tokens.getFirst()));
    }
}
