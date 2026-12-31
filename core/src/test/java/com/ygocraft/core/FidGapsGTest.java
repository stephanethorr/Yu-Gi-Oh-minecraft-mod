package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot G : matériels de Fusion et écarts IOC (référence EDOPro). */
class FidGapsGTest {

    // ================================================================== matériels de Fusion

    @Test
    void everyFusionMonsterKnowsAtLeastTwoMaterials() {
        List<String> broken = RealDuel.catalog().all().stream()
                .filter(c -> c.isMonster() && c.monster().frame() == MonsterFrame.FUSION && MaterialRules.fusionCount(c) < 2
                        && !c.text().startsWith("Must be Special Summoned with \"The Claw of Hermos\""))     // invoquées par la Magie seule
                .map(CardData::name).filter(n -> !n.equals("Neo-Spacian Marine Dolphin") && !n.equals("Neo-Spacian Twinkle Moss")
                        && !n.equals("Chimeratech Fortress Dragon") && !n.startsWith("Masked HERO")
                        && !RealDuel.card(n).text().startsWith("Must be Special Summoned with")).toList();   // NEX, procédure, Mask Change, Griffes et Crocs
        assertEquals(List.of(), broken, "Fusions impossibles à Invoquer : « materials » absent de cards/<set>.json");
    }

    /**
     * L'importeur peut citer l'identifiant d'une autre illustration (Dark Magician 46986414 au lieu de 36996508). Un matériel dont la
     * carte n'est pas encore dans le mod est permis (Necroid Shaman et Necroshade) : la Fusion attend simplement son ajout.
     */
    @Test
    void everyNamedFusionMaterialIsACardOfTheModOrNotAddedYet() {
        java.util.Set<String> names = RealDuel.catalog().all().stream().map(CardData::name).collect(java.util.stream.Collectors.toSet());
        List<String> broken = RealDuel.catalog().all().stream().filter(CardData::isMonster).filter(c -> {
            long unknownIds = c.monster().namedMaterials().stream().distinct().filter(m -> RealDuel.catalog().find(m).isEmpty()).count();
            long notAddedYet = java.util.regex.Pattern.compile("\"([^\"]+)\"").matcher(c.text().lines().findFirst().orElse("")).results()
                    .map(m -> m.group(1)).distinct().filter(n -> !names.contains(n)).count();
            return unknownIds > notAddedYet;
        }).map(c -> c.name() + " : " + c.monster().namedMaterials()).toList();
        assertEquals(List.of(), broken, "la carte est dans le mod, mais sous un autre identifiant : à corriger dans cards/<set>.json");
    }

    @Test
    void uforoidFighterNeedsUforoidAndOneWarrior() {
        CardData fighter = RealDuel.card("UFOroid Fighter"), ufo = RealDuel.card("UFOroid"), celtic = RealDuel.card("Celtic Guardian"),
                beaver = RealDuel.card("Beaver Warrior"), swamp = RealDuel.card("King of the Swamp");
        assertTrue(MaterialRules.fusion(fighter, List.of(celtic, ufo)));
        assertFalse(MaterialRules.fusion(fighter, List.of(ufo, beaver)), "Bête-Guerrier");
        assertFalse(MaterialRules.fusion(fighter, List.of(ufo, ufo)));
        assertFalse(MaterialRules.fusion(fighter, List.of(celtic, celtic)));
        assertFalse(MaterialRules.fusion(fighter, List.of(swamp, celtic)), "« only (…) with the above Fusion Material Monsters » : aucun substitut");
        assertFalse(MaterialRules.fusion(fighter, List.of(swamp, ufo)), "mais pas le Guerrier générique");
        assertFalse(MaterialRules.fusionPossible(fighter, List.of(ufo, beaver)));
        assertTrue(MaterialRules.fusionPossible(fighter, List.of(beaver, celtic, ufo)));
    }

    @Test
    void kingDragunIsFusionSummonedWithRagnarokAndASubstitute() {
        RealDuel d = new RealDuel();
        d.e.state().createCard(RealDuel.card("King Dragun"), 0, ZoneType.EXTRA_DECK);
        d.hand("Divine Dragon Ragnarok", 0);
        d.hand("King of the Swamp", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, poly);
        d.settle();
        assertNotNull(d.onField(0, "King Dragun"));
    }

    // ================================================================== Dark Magician of Chaos

    @Test
    void darkMagicianOfChaosIsBanishedWhereverItGoes() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician of Chaos", 0);
        CardInstance device = d.setCard("Compulsory Evacuation Device", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, device, dm);
        d.settle();
        assertEquals(ZoneType.BANISHED, d.e.state().card(dm.uid).zone(), "renvoi en main remplacé");

        RealDuel d2 = new RealDuel();
        CardInstance dm2 = d2.monster("Dark Magician of Chaos", 0);
        CardInstance hidden = d2.monster("Dark Magician of Chaos", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d2.advanceTo(1, Phase.MAIN1);
        d2.activate(0, d2.hand("Dark Hole", 0));
        d2.settle();
        assertEquals(ZoneType.BANISHED, dm2.zone());
        assertEquals(ZoneType.GRAVEYARD, hidden.zone(), "face verso : pas remplacé");
    }

    // ================================================================== Manticore of Darkness

    @Test
    void manticoreDiscardedFromTheHandComesBackTheSameTurn() {
        RealDuel d = new RealDuel();
        CardInstance manticore = d.hand("Manticore of Darkness", 0), beast = d.hand("Big Koala", 0), mage = d.monster("Cybernetic Magician", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, mage, mage);
        d.ok(0, new Action.Select(List.of(manticore.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, manticore.zone());
        d.toTrigger(manticore);
        PgdBatchDTest.fire(d, manticore, "manticore");
        d.ok(0, new Action.Select(List.of(beast.uid)));
        assertEquals(ZoneType.GRAVEYARD, beast.zone(), "coût payé à l'activation");
        d.settle();
        assertNotNull(d.onField(0, "Manticore of Darkness"));
    }

    // ================================================================== Gora Turtle of Illusion

    @Test
    void goraTurtleAcceptsItsControllersSpellsAndRefusesTheOpponentsTraps() {
        RealDuel d = new RealDuel();
        CardInstance gora = d.monster("Gora Turtle of Illusion", 0), break_ = d.setCard("Raigeki Break", 1);
        CardInstance axe = d.hand("Axe of Despair", 0);
        int base = d.atk(gora);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, axe, gora);
        d.settle();
        assertEquals(base + 1000, d.atk(gora), "sa propre Magie s'applique");
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, break_, gora);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, gora.zone(), "Piège adverse annulé");
    }

    // ================================================================== Dimension Fusion

    @Test
    void dimensionFusionLetsEachPlayerChooseMonstersAndPositions() {
        RealDuel d = new RealDuel();
        for (int i = 0; i < 4; i++) d.monster("Beaver Warrior", 1);
        CardInstance mine = banished(d, "Summoned Skull", 0), a = banished(d, "Big Koala", 1), b = banished(d, "Celtic Guardian", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Dimension Fusion", 0));
        d.passAll();
        d.ok(0, new Action.Select(List.of(mine.uid)));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(1, q.player(), "l'adversaire choisit les siens");
        assertEquals(1, q.max(), "une seule zone libre");
        d.ok(1, new Action.Select(List.of(b.uid)));
        d.ok(0, new Action.Select(List.of(1)));
        d.ok(1, new Action.Select(List.of(1)));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, mine.position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, b.position());
        assertEquals(ZoneType.BANISHED, a.zone());
    }

    private static CardInstance banished(RealDuel d, String name, int p) {
        CardInstance c = d.e.state().createCard(RealDuel.card(name), p, ZoneType.BANISHED);
        c.setFaceUp(true);
        return c;
    }

    // ================================================================== Balloon Lizard

    @Test
    void balloonLizardBurnsTheControllerOfTheCardThatDestroyedIt() {
        for (int destroyer = 0; destroyer < 2; destroyer++) {
            RealDuel d = new RealDuel();
            d.monster("Balloon Lizard", 0);
            CardInstance hole = d.hand("Dark Hole", destroyer);
            d.advanceTo(3 + destroyer, Phase.MAIN1);
            d.activate(destroyer, hole);
            d.settle();
            assertEquals(8000, d.lp(1 - destroyer));
            assertEquals(8000 - 400, d.lp(destroyer), "1 compteur (Standby du tour 3)");
        }
    }

    /** Lézard contrôlé par l'adversaire de son propriétaire, détruit au combat par le propriétaire. */
    @Test
    void balloonLizardUnderAnotherControlStillBurnsTheKiller() {
        RealDuel d = new RealDuel();
        CardInstance lizard = d.monster("Balloon Lizard", 1), skull = d.monster("Summoned Skull", 1), steal = d.hand("Snatch Steal", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, steal, lizard);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(4);
        int before = d.lp(1);
        d.ok(1, new Action.DeclareAttack(skull.uid, lizard.uid));
        d.settle();
        assertEquals(before - 400, d.lp(1), "un compteur (tour 3), brûle le joueur qui l'a détruit");
    }

    // ================================================================== Spirit of the Pot of Greed

    @Test
    void spiritOfThePotOfGreedIsAChoiceOfTheActivatingPlayer() {
        for (boolean accept : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance spirit = d.monster("Spirit of the Pot of Greed", 0), pot = d.hand("Pot of Greed", 1);
            d.advanceTo(2, Phase.MAIN1);
            int hand = d.handSize(1), mine = d.handSize(0);
            d.activate(1, pot);
            if (accept) PgdBatchDTest.fire(d, spirit, "spirit");
            d.settle();
            assertEquals(hand - 1 + (accept ? 3 : 2), d.handSize(1), "l'adversaire a activé la carte : c'est lui qui pioche");
            assertEquals(mine, d.handSize(0));
        }
    }
}
