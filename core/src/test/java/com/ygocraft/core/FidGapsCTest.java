package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.MfcBatchATerTest.windowFor;
import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchATest.option;
import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité (référence EDOPro relue), avec les vraies données ({@link RealDuel}). */
class FidGapsCTest {

    // ================================================================== Dramatic Rescue (EDOPro : tous les ciblés)

    @Test
    void dramaticRescueReturnsEveryTargetedAmazoness() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Amazoness Fighter", 0);
        CardInstance swords = d.monster("Amazoness Swords Woman", 0);
        CardInstance theirs = d.monster("Celtic Guardian", 1);
        CardInstance prong = d.setCard("Two-Pronged Attack", 0);
        CardInstance rescue = d.setCard("Dramatic Rescue", 0);
        CardInstance guardian = d.hand("Gemini Elf", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, prong, fighter, swords, theirs);
        windowFor(d, 0);
        d.activate(0, rescue);
        d.passAll();
        pick(d, guardian);
        option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.HAND, d.e.state().card(fighter.uid).zone());
        assertEquals(ZoneType.HAND, d.e.state().card(swords.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, guardian.zone());
    }

    @Test
    void dramaticRescueNeedsAMonsterToSummonFromTheHand() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Amazoness Fighter", 0);
        CardInstance rescue = d.setCard("Dramatic Rescue", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.e.state().player(0).hand().stream().filter(c -> c.data.isMonster()).toList()
                .forEach(c -> d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1));
        d.activate(1, d.hand("Change of Heart", 1), fighter);
        windowFor(d, 0);
        assertTrue(d.offer(0, rescue).isEmpty(), "EDOPro : un monstre de la main doit pouvoir être Invoqué");
    }

    // ================================================================== Pitch-Black Power Stone (EDOPro : effet rapide, votre tour)

    @Test
    void powerStoneIsAQuickEffectDuringYourTurnOnly() {
        RealDuel d = new RealDuel();
        CardInstance breaker = d.monster("Breaker the Magical Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance stone = MfcSpellCounterTest.powerStone(d, 0);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.offer(0, stone, "power_stone").isEmpty(), "pas pendant le tour adverse");
        d.toBattle(3);
        d.activate(0, stone, "power_stone", breaker);
        d.settle();
        assertEquals(1, MfcSpellCounterTest.counters(d, 0, breaker), "utilisable en Battle Phase");
        assertEquals(2, MfcSpellCounterTest.counters(d, 0, stone));
    }

    // ================================================================== Butterfly Dagger - Elma (EDOPro : détruite AVEC son monstre)

    @Test
    void elmaDestroyedTogetherWithItsMonsterReturns() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance elma = MfcBatchATest.equip(d, "Butterfly Dagger - Elma", 0, celtic);
        d.advanceTo(2, Phase.MAIN1);
        while (d.e.state().player(1).hand().size() < 6) d.hand("Beaver Warrior", 1);
        d.activate(1, d.hand("Final Destiny", 1));
        var cost = assertInstanceOf(com.ygocraft.engine.decision.PendingDecision.SelectCards.class, d.decision());
        d.ok(1, new com.ygocraft.engine.action.Action.Select(cost.candidates().subList(0, 5)));
        assertTrue(DcrBatchATest.triggerOffered(d, elma), "détruite en même temps que le monstre, encore équipée : proposé");
        assertEquals(ZoneType.GRAVEYARD, celtic.zone());
    }

    // ================================================================== Abyssal Designator (EDOPro : déclarations à l'activation)

    @Test
    void abyssalDesignatorDeclaresBeforeTheOpponentCanRespond() {
        RealDuel d = new RealDuel();
        CardInstance designator = d.hand("Abyssal Designator", 0);
        CardInstance dm = d.hand("Dark Magician", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, designator);
        option(d, "ygocraft.attribute.dark");
        option(d, "ygocraft.race.spellcaster");
        assertInstanceOf(com.ygocraft.engine.decision.PendingDecision.RespondWindow.class, d.decision(), "l'adversaire répond en connaissant la déclaration");
        assertEquals(8000 - 1000, d.lp(0));
        d.passAll();
        d.ok(1, new com.ygocraft.engine.action.Action.Select(java.util.List.of(dm.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, dm.zone());
    }

    // ================================================================== Harpies' Hunting Ground (EDOPro : le joueur qui Invoque cible)

    @Test
    void huntingGroundOfTheOpponentLetsTheSummonerTargetAndDestroy() {
        RealDuel d = new RealDuel();
        CardInstance ground = d.hand("Harpies' Hunting Ground", 1);
        CardInstance mine = d.setCard("Mirror Force", 1);
        CardInstance harpie = d.hand("Harpie Lady", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, ground);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new com.ygocraft.engine.action.Action.NormalSummon(harpie.uid, java.util.List.of()));
        d.toTrigger(ground);
        var place = assertInstanceOf(com.ygocraft.engine.decision.PendingDecision.PlaceTrigger.class, d.decision());
        assertEquals(0, place.player(), "le joueur qui a Invoqué active le déclencheur");
        d.ok(0, new com.ygocraft.engine.action.Action.Activate(ground.uid, "hunt", java.util.List.of(mine.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(mine.uid).zone());
    }

    // ================================================================== Eagle Eye (EDOPro : seule l'ACTIVATION des Pièges est interdite)

    @Test
    void eagleEyeStopsTrapCardsButNotTheEffectsOfFaceUpTraps() {
        RealDuel d = new RealDuel();
        d.monster("Summoned Skull", 1);                                   // Démon : Soul Demolition utilisable
        d.grave("Beaver Warrior", 0);
        d.grave("Beaver Warrior", 0);
        d.grave("Beaver Warrior", 1);
        d.grave("Beaver Warrior", 1);
        CardInstance demolition = d.setCard("Soul Demolition", 1);
        CardInstance torrential = d.setCard("Torrential Tribute", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, demolition);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance eagle = d.hand("Eagle Eye", 0);
        d.ok(0, new com.ygocraft.engine.action.Action.NormalSummon(eagle.uid, java.util.List.of()));
        windowFor(d, 1);
        assertTrue(d.offer(1, torrential).isEmpty(), "pas de carte Piège activée en réponse");
        assertTrue(d.offer(1, demolition, "demolish").isPresent(), "l'effet d'un Piège face recto reste permis");
    }

    // ================================================================== Mokey Mokey Smackdown (EDOPro : Fée face recto de votre côté)

    @Test
    void smackdownIgnoresAFaceDownFairy() {
        RealDuel d = new RealDuel();
        CardInstance m1 = d.monster("Mokey Mokey", 0);
        CardInstance hidden = d.monster("Mokey Mokey", 0);
        hidden.setPosition(com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance smack = d.hand("Mokey Mokey Smackdown", 0);
        CardInstance breakTrap = d.setCard("Raigeki Break", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, smack);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, breakTrap, hidden);
        var cost = assertInstanceOf(com.ygocraft.engine.decision.PendingDecision.SelectCards.class, d.decision());
        d.ok(1, new com.ygocraft.engine.action.Action.Select(cost.candidates().subList(0, 1)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(hidden.uid).zone());
        assertEquals(300, d.atk(m1), "Fée détruite face verso : rien (EDOPro : IsPreviousPosition(POS_FACEUP))");
    }

    // ================================================================== Tyrant Dragon (le Dragon Sacrifié est choisi même après une modification)

    @Test
    void theCreatorLetsTheControllerChooseTheDragonTributedForTyrant() {
        RealDuel d = new RealDuel();
        CardInstance creator = d.monster("The Creator", 0);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance red = d.monster("Red-Eyes Black Dragon", 0);
        CardInstance tyrant = d.grave("Tyrant Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance fodder = d.hand("Beaver Warrior", 0);
        d.activate(0, creator, "create", tyrant);
        d.passAll();
        pick(d, fodder);
        option(d, "ygocraft.option.attack");
        pick(d, red);                                                     // posée avant l'envoi au Cimetière
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(tyrant.uid).zone());
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(red.uid).zone(), "le Dragon choisi est Sacrifié");
        assertEquals(ZoneType.MONSTER_ZONE, blue.zone());
    }

    // ================================================================== Triangle Ecstasy Spark (EDOPro : ATK finale 2700)

    @Test
    void triangleEcstasySparkSetsTheFinalAtkIgnoringBoosts() {
        RealDuel d = new RealDuel();
        d.monster("Harpie Lady Sisters", 0);
        CardInstance sisters = d.onField(0, "Harpie Lady Sisters");
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Harpies' Hunting Ground", 0));
        d.settle();
        assertEquals(1950 + 200, d.atk(sisters));
        d.activate(0, d.hand("Triangle Ecstasy Spark", 0));
        d.settle();
        assertEquals(2700, d.atk(sisters), "« becomes 2700 » : le bonus du Terrain ne s'ajoute pas");
    }

    // ================================================================== Diffusion Wave-Motion (EDOPro MUST_ATTACK : attaque directe imposée)

    @Test
    void aMonsterThatMustAttackAttacksDirectlyWhenNoMonsterIsLeft() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Diffusion Wave-Motion", 0), dm);
        d.settle();
        d.e.state().moveCard(foe, ZoneType.GRAVEYARD, 1, -1);
        d.toBattle(3);
        d.ok(0, new com.ygocraft.engine.action.Action.NextPhase());
        d.settle();
        assertEquals(8000 - 2500, d.lp(1), "doit attaquer s'il le peut : attaque directe");
    }
}
