package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static org.junit.jupiter.api.Assertions.*;

/** DCR, 24g-4b-2 lot E — Fées, Marron, Kaiser Glider, Different Dimension Dragon, Thousand Needles, Maju Garzett. */
class DcrBatchETest {

    @Test
    void mudoraGains200PerFairyInYourOwnGraveyardOnly() {
        RealDuel d = new RealDuel();
        CardInstance mudora = d.monster("Mudora", 0);
        assertEquals(1500, d.e.effectiveAtk(mudora));
        d.grave("Petit Angel", 0);
        d.grave("Petit Angel", 0);
        d.grave("Petit Angel", 1);
        d.grave("Beaver Warrior", 0);
        assertEquals(1900, d.e.effectiveAtk(mudora));
    }

    @Test
    void keldoShufflesTwoOpponentGraveyardCardsIntoTheirDeckWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance keldo = d.monster("Keldo", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.grave("Beaver Warrior", 1);
        d.grave("Petit Angel", 1);
        d.grave("Celtic Guardian", 1);
        d.toBattle(2);
        int deckBefore = d.e.state().player(1).deck().size();
        d.ok(1, new Action.DeclareAttack(skull.uid, keldo.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, keldo.zone());
        assertEquals(1, d.e.state().player(1).graveyard().size(), "2 des 3 cartes retournent dans le Deck adverse");
        assertEquals(deckBefore + 2, d.e.state().player(1).deck().size());
    }

    @Test
    void keldoDoesNothingWhenDestroyedByAnEffect() {
        RealDuel d = new RealDuel();
        CardInstance keldo = d.monster("Keldo", 0);
        d.grave("Beaver Warrior", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance dh = d.hand("Dark Hole", 0);
        d.activate(0, dh);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, keldo.zone());
        assertEquals(1, d.e.state().player(1).graveyard().size(), "pas détruit au combat : rien ne bouge");
    }

    @Test
    void kelbekReturnsTheAttackerToHandAfterNormalDamage() {
        RealDuel d = new RealDuel();
        CardInstance kelbek = d.monster("Kelbek", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, kelbek.uid));
        d.settle();
        assertEquals(ZoneType.HAND, skull.zone(), "l'attaquant retourne en main");
        assertEquals(ZoneType.GRAVEYARD, kelbek.zone(), "le combat est résolu normalement");
        assertEquals(8000 - (2500 - 1500), d.lp(0));
    }

    @Test
    void zolgaGivesItsOwner2000WhenTributedForATributeSummon() {
        RealDuel d = new RealDuel();
        CardInstance zolga = d.monster("Zolga", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance skull = d.hand("Summoned Skull", 0);
        d.ok(0, new Action.NormalSummon(skull.uid, List.of(zolga.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zolga.zone());
        assertEquals(10000, d.lp(0));
    }

    @Test
    void zolgaDoesNothingWhenItIsJustDestroyed() {
        RealDuel d = new RealDuel();
        d.monster("Zolga", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(8000, d.lp(0));
    }

    @Test
    void agidoSpecialSummonsAFairyWhoseLevelMatchesTheDie() {
        RealDuel d = new RealDuel();
        CardInstance agido = d.monster("Agido", 0);
        CardInstance angel = d.grave("Petit Angel", 0);          // Fée de Niveau 3
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, agido.uid));
        fire(d, agido, "agido");
        d.settle();
        int die = d.events(DuelEvent.DiceRolled.class).getLast().value();
        assertEquals(die == 3 ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, angel.zone(), "dé = " + die);
    }

    @Test
    void marronGoesBackToTheDeckWhenSentToTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance marron = d.monster("Outstanding Dog Marron", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.DECK, marron.zone());
    }

    @Test
    void kaiserGliderSurvivesAnEqualAtkBattleButNotAStrongerOne() {
        RealDuel d = new RealDuel();
        CardInstance glider = d.monster("Kaiser Glider", 0);
        CardInstance twin = d.monster("Kaiser Glider", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(twin.uid, glider.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, glider.zone());
        assertEquals(ZoneType.MONSTER_ZONE, twin.zone());
        assertEquals(8000, d.lp(0));
    }

    @Test
    void kaiserGliderReturnsAMonsterToHandWhenDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance glider = d.monster("Kaiser Glider", 0);
        CardInstance skull = d.monster("Dark Magician", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, glider.uid));    // 2500 contre 2400 : détruit
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, glider.zone());
        assertEquals(ZoneType.HAND, skull.zone(), "seule cible possible : le monstre du Terrain");
    }

    @Test
    void differentDimensionDragonIgnoresUntargetedSpellsButNotTargetedOnes() {
        RealDuel d = new RealDuel();
        CardInstance ddd = d.monster("Different Dimension Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, ddd.zone(), "Dark Hole ne cible pas : pas détruit");
        CardInstance fissure = d.hand("Fissure", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, ddd.zone(), "Raigeki ne cible pas non plus");
    }

    @Test
    void differentDimensionDragonCannotBeDestroyedByWeakAttackersOnly() {
        RealDuel d = new RealDuel();
        CardInstance ddd = d.monster("Different Dimension Dragon", 0);
        CardInstance weak = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(weak.uid, ddd.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, ddd.zone(), "1200 contre 1200 : ATK ≤ 1900");
    }

    @Test
    void differentDimensionDragonIsDestroyedByA2000AtkMonster() {
        RealDuel d = new RealDuel();
        CardInstance ddd = d.monster("Different Dimension Dragon", 0);
        CardInstance big = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(big.uid, ddd.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, ddd.zone());
    }

    @Test
    void thousandNeedlesDestroysAWeakerAttackerInDefense() {
        RealDuel d = new RealDuel();
        CardInstance needles = d.monster("Thousand Needles", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance weak = d.monster("Beaver Warrior", 1);          // 1200 < 1800
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(weak.uid, needles.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, weak.zone());
        assertEquals(ZoneType.MONSTER_ZONE, needles.zone());
    }

    @Test
    void thousandNeedlesDoesNothingAgainstAStrongerAttacker() {
        RealDuel d = new RealDuel();
        CardInstance needles = d.monster("Thousand Needles", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance big = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(big.uid, needles.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, needles.zone());
        assertEquals(ZoneType.MONSTER_ZONE, big.zone());
    }

    @Test
    void majuGarzettTakesTheCombinedOriginalAtkOfItsTwoTributes() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Beaver Warrior", 0);             // 1200
        CardInstance b = d.monster("Celtic Guardian", 0);            // 1400
        d.advanceTo(1, Phase.MAIN1);
        CardInstance maju = d.hand("Maju Garzett", 0);
        d.ok(0, new Action.NormalSummon(maju.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(2600, d.e.effectiveAtk(maju));
    }

    @Test
    void greatMajuGarzettDoublesTheOriginalAtkOfItsTribute() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Celtic Guardian", 0);            // 1400
        d.advanceTo(1, Phase.MAIN1);
        CardInstance maju = d.hand("Great Maju Garzett", 0);
        d.ok(0, new Action.NormalSummon(maju.uid, List.of(a.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(2800, d.e.effectiveAtk(maju));
    }
}
