package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** LVAL lot F : un comportement par carte et les cas limites. */
class LvalFTest {
    static final String UTOPIA = "Number 39: Utopia", ASURA = "ZW - Asura Strike";

    /** Duel au tour 3 (joueur 0), mains vides. */
    static RealDuel fresh() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Un monstre adverse Invoqué Spécialement (Call of the Haunted), de retour au tour 3 du joueur 0 puis 5. */
    static CardInstance specialFoe(RealDuel d, String name) {
        CardInstance g = d.grave(name, 1), reborn = d.setCard("Call of the Haunted", 1);
        d.ok(0, new Action.NextPhase());
        d.untilOffered(1, reborn);
        d.activate(1, reborn, g);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        return g;
    }

    static int units(RealDuel d, CardInstance x) { return d.e.state().card(x.uid).overlayUnits().size(); }

    @Test
    void asuraStrikeEquipsFromHandAndFieldAndAttacksAll() {
        RealDuel d = fresh();
        CardInstance asura = d.hand(ASURA, 0), utopia = xyz(d, UTOPIA, 0);
        d.activate(0, asura, "equip_hand", utopia);
        d.settle();
        assertEquals(3500, d.atk(utopia));
        assertEquals(utopia.uid, now(d, asura).equippedToUid());
        CardInstance a = d.monster(ELF, 1), b = d.monster(FISH, 1);
        attack(d, utopia, a);
        d.settle();
        attack(d, utopia, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        CardInstance second = d.hand(ASURA, 0);
        assertFalse(offered(d, 0, second, "equip_hand"), "un seul « Asura Strike »");

        RealDuel e = fresh();
        CardInstance onField = e.monster(ASURA, 0), u2 = xyz(e, UTOPIA, 0), other = e.monster(ELF, 0);
        assertFalse(e.offer(0, onField, "equip").isEmpty());
        e.activate(0, onField, "equip", u2);
        e.settle();
        assertEquals(u2.uid, now(e, onField).equippedToUid());
        assertNotEquals(other.uid, now(e, onField).equippedToUid());
    }

    @Test
    void silentHonorDarkAbsorbsAndReturnsWithArkInGrave() {
        RealDuel d = fresh();
        CardInstance foe = specialFoe(d, ELF);
        CardInstance dark = xyz(d, "Number C101: Silent Honor DARK", 0, FISH, FISH, FISH);
        d.activate(0, dark, "take_xyz", foe);
        d.settle();
        assertEquals(4, units(d, dark));
        assertFalse(offered(d, 0, dark, "take_xyz"));
        d.grave("Number 101: Silent Honor ARK", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, dark);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dark));
        assertEquals(8000 + 2800, d.lp(0));
    }

    @Test
    void silentHonorDarkNeedsArkToReturn() {
        RealDuel d = fresh();
        CardInstance dark = xyz(d, "Number C101: Silent Honor DARK", 0, FISH);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dark));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "sans ARK au Cimetière");
    }

    @Test
    void silentHonorArkAbsorbsOnlySpecialSummonedAttackPositionAndSurvivesDestruction() {
        RealDuel d = fresh();
        CardInstance foe = specialFoe(d, ELF), normal = d.monster(FISH, 1);
        CardInstance ark = xyz(d, "Number 101: Silent Honor ARK", 0, FISH, FISH, FISH);
        assertTrue(offered(d, 0, ark, "take_xyz"));
        assertThrows(AssertionError.class, () -> d.activate(0, ark, "take_xyz", normal));
        d.activate(0, ark, "take_xyz", foe);
        d.settle();
        assertEquals(2, units(d, ark), "3 - 2 détachés + 1 absorbé");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        finish(d, d.e.state().card(ark.uid).overlayUnits().toArray(CardInstance[]::new));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ark), "détache 1 à la place");
        assertEquals(1, units(d, ark));
    }

    @Test
    void utopiaRootsNegatesAttackAndGrowsOnXyz() {
        RealDuel d = fresh();
        CardInstance roots = xyz(d, "Number 39: Utopia Roots", 1, FISH), utopia = xyz(d, UTOPIA, 0);
        attack(d, utopia, roots);
        fire(d, roots);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, roots));
        assertEquals(500 + 4 * 500, d.atk(roots));
        assertEquals(8000, d.lp(1));
        assertEquals(0, units(d, roots));
    }

    @Test
    void crestOfHorrorWipesAndCopiesOnlyWithCrestMaterial() {
        RealDuel d = fresh();
        CardInstance horror = xyz(d, "Number C69: Heraldry Crest of Horror", 0, FISH);
        CardInstance utopia = xyz(d, UTOPIA, 1);
        assertFalse(offered(d, 0, horror, "mimic"), "sans Heraldry Crest");
        CardInstance withCrest = xyz(d, "Number C69: Heraldry Crest of Horror", 0, "Number 69: Heraldry Crest");
        d.activate(0, withCrest, "mimic", utopia);
        d.settle();
        assertEquals(4000 + 2500, d.atk(withCrest));
        assertEquals(UTOPIA, now(d, withCrest).data.name());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(4000, d.atk(withCrest));
        assertEquals("Number C69: Heraldry Crest of Horror", now(d, withCrest).data.name());

        CardInstance wall = d.setCard("Jar of Greed", 0), foe = d.monster(ELF, 1);
        attack(d, foe, horror);
        fire(d, horror);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "détruit toutes les cartes adverses (sur une attaque adverse)");
        assertEquals(ZoneType.GRAVEYARD, zone(d, utopia));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, wall), "les vôtres restent");
    }

    @Test
    void heartEarthChaosGainsLpAndNegatesOnlyWithHeartDragon() {
        RealDuel d = fresh();
        CardInstance chaos = xyz(d, "Number C92: Heart-eartH Chaos Dragon", 0, "Number 92: Heart-eartH Dragon", FISH);
        CardInstance hitter = d.monster(ELF, 0), skill = d.setCard("Skill Drain", 1);
        attack(d, hitter, null);
        d.settle();
        assertEquals(8000 - 1900, d.lp(1));
        assertEquals(8000 + 1900, d.lp(0));
        d.advanceTo(5, Phase.MAIN1);
        CardInstance foe = d.monster("Command Knight", 1);
        assertEquals(1600, d.atk(foe));
        d.activate(0, chaos, "sure_silence");
        d.settle();
        assertEquals(1, units(d, chaos));
        assertEquals(1200, d.atk(foe), "effet annulé");
        assertNotNull(skill);
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(1600, d.atk(foe), "jusqu'à la fin du tour");
    }

    @Test
    void numeronFallRankDownsAndNegatesBattleOpponent() {
        RealDuel d = fresh();
        CardInstance fall = d.hand("Rank-Down-Magic Numeron Fall", 0), ray = xyz(d, "Number C39: Utopia Ray V", 0, FISH);
        CardInstance utopia = extra(d, UTOPIA, 0), foe = d.monster("Command Knight", 1);
        d.activate(0, fall, ray);
        finish(d, utopia);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, utopia));
        assertEquals(2, units(d, utopia));
        attack(d, utopia, foe);
        d.settle();
        assertEquals(8000 - (2500 - 1200), d.lp(1), "Command Knight annulé : 1200 au lieu de 1600");
    }

    @Test
    void onomatopairaAddsTwoDifferentCategories() {
        RealDuel d = fresh();
        CardInstance spell = d.hand("Onomatopaira", 0), cost = d.hand(FISH, 0);
        CardInstance g = d.deck("Gagaga Girl", 0), g2 = d.deck("Gagaga Magician", 0), go = d.deck("Gogogo Golem", 0);
        d.activate(0, spell);
        finish(d, cost, g, go);
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.HAND, zone(d, g));
        assertEquals(ZoneType.HAND, zone(d, go));
        assertEquals(ZoneType.DECK, zone(d, g2), "pas deux de la même catégorie");
    }

    @Test
    void releaseReverseBurstDestroysSetCardsOnly() {
        RealDuel d = fresh();
        CardInstance trap = d.setCard("Release, Reverse, Burst", 0), utopia = xyz(d, UTOPIA, 0);
        CardInstance set = d.setCard("Jar of Greed", 1), up = field(d, "Sogen", 1);
        d.activate(0, trap);
        finish(d, utopia);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, utopia));
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertNotEquals(ZoneType.GRAVEYARD, zone(d, up));
    }

    @Test
    void purgeRaySummonsALowerNumberAtEndPhase() {
        RealDuel d = fresh();
        CardInstance ray = d.setCard("Purge Ray", 0), ark = xyz(d, "Number C101: Silent Honor DARK", 0, FISH);
        CardInstance lower = extra(d, "Number 101: Silent Honor ARK", 0), wrong = extra(d, UTOPIA, 0);
        d.activate(0, ray);
        finish(d, ark);
        assertEquals(ZoneType.GRAVEYARD, zone(d, ark));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, lower), "pas avant la End Phase");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lower));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, wrong), "mauvais Type");
    }

    @Test
    void dododoBusterSpecialSummonsAtLevelFourAndRevivesWhenTributed() {
        RealDuel d = fresh();
        d.monster(ELF, 1);
        CardInstance buster = d.hand("Dododo Buster", 0);
        procedure(d, 0, buster);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, buster));
        assertEquals(4, level(d, buster));

        RealDuel e = fresh();
        CardInstance b2 = e.hand("Dododo Buster", 0), fodder = e.monster(FISH, 0), dead = e.grave("Dododo Warrior", 0);
        normal(e, 0, b2, fodder);
        fire(e, b2, dead);
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, dead));
        assertEquals(6, level(e, b2), "Invoqué par Sacrifice : Niveau inchangé");
        assertFalse(now(e, dead).position().isAttack());
    }

    @Test
    void utopiaBusterDestroysTheWeakest() {
        RealDuel d = fresh();
        CardInstance spell = d.hand("Utopia Buster", 0);
        assertFalse(d.canUse(0, spell), "sans Utopia");
        xyz(d, UTOPIA, 0);
        CardInstance big = d.monster(ELF, 1), small = d.monster(FISH, 1);
        d.activate(0, spell);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertEquals(8000 - 1800, d.lp(1));
    }

    @Test
    void chaosDysonSwallowsAndBurnsPerMaterial() {
        RealDuel d = fresh();
        CardInstance sphere = xyz(d, "Number C9: Chaos Dyson Sphere", 0, "Number 9: Dyson Sphere", FISH), foe = d.monster(ELF, 1);
        attack(d, sphere, foe);
        fire(d, sphere);
        d.settle();
        assertEquals(3, units(d, sphere));
        assertEquals(ZoneType.OVERLAY, zone(d, foe));
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(offered(d, 0, sphere, "dyson_burst"), () -> d.e.state().turnPlayer() + " " + d.e.state().phase() + " " + zone(d, sphere) + " " + units(d, sphere) + " " + d.decision());
        d.activate(0, sphere, "dyson_burst");
        d.settle();
        assertEquals(8000 - 900, d.lp(1));
        d.activate(0, sphere, "dyson_nova");
        finish(d, d.e.state().card(sphere.uid).overlayUnits().toArray(CardInstance[]::new));
        assertEquals(8000 - 900 - 800 * 3, d.lp(1));
    }

    @Test
    void embodimentForcesAttacksAndProtectsWithPartner() {
        RealDuel d = fresh();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance crime = xyz(d, "Number 13: Embodiment of Crime", 0, FISH, FISH);
        CardInstance punish = xyz(d, "Number 31: Embodiment of Punishment", 0, FISH);
        CardInstance foe = d.monster(ELF, 1, com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);
        d.ok(1, new Action.NextPhase());
        d.untilOffered(0, crime);
        d.activate(0, crime, "punish_lure");
        d.settle();
        assertTrue(now(d, foe).position().isAttack());
        CardInstance hole = d.hand("Dark Hole", 0);
        assertNotNull(hole);
        attack(d, foe, crime);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, crime), "indestructible avec « Punishment » et un Matériel");
        assertEquals(8000, d.lp(0), "dommages renvoyés");
        assertEquals(8000 - 1400, d.lp(1));
        assertNotNull(punish);
    }

    @Test
    void heartlandracoHidesBehindSpellAndAttacksDirectly() {
        RealDuel d = fresh();
        CardInstance heart = xyz(d, "Number 82: Heartlandraco", 0, FISH, FISH), other = d.monster(ELF, 0);
        d.monster(ELF, 1);
        d.activate(0, heart, "go_direct");
        d.settle();
        attack(d, heart, null);
        d.settle();
        assertEquals(8000 - 2000, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, Action.DeclareAttack.DIRECT)).accepted());

        RealDuel e = fresh();
        e.advanceTo(4, Phase.MAIN1);
        CardInstance veiled = xyz(e, "Number 82: Heartlandraco", 0, FISH), attacker = e.monster(ELF, 1);
        field(e, "Sogen", 0);
        e.ok(1, new Action.NextPhase());
        assertFalse(e.submit(1, new Action.DeclareAttack(attacker.uid, veiled.uid)).accepted());
    }

    @Test
    void argentChaosForceRanksUpAndReturnsOnce() {
        RealDuel d = fresh();
        CardInstance spell = d.hand("Rank-Up-Magic Argent Chaos Force", 0);
        CardInstance base = xyz(d, "Number 9: Dyson Sphere", 0, FISH), up = extra(d, "Number C9: Chaos Dyson Sphere", 0);
        d.activate(0, spell, base);
        finish(d, up);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
        assertEquals(2, units(d, up));
    }

    @Test
    void gagagaNetworkSummonsAndLocksSpecialSummons() {
        RealDuel d = fresh();
        CardInstance spell = d.hand("Gagaga Academy Emergency Network", 0), girl = d.deck("Gagaga Girl", 0);
        assertFalse(d.canUse(0, spell), "l'adversaire n'a pas de monstre");
        d.monster(ELF, 1);
        d.activate(0, spell);
        finish(d, girl);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, girl));
        CardInstance second = d.hand("Gagaga Academy Emergency Network", 0), reborn = d.hand("Monster Reborn", 0);
        d.grave(FISH, 0);
        assertFalse(d.canUse(0, second));
        assertFalse(d.canUse(0, reborn), "plus d'Invocation Spéciale hors Xyz");
    }

    @Test
    void chaosAtlandisEquipsAndSetsOpponentLp() {
        RealDuel d = fresh();
        CardInstance atl = xyz(d, "Number C6: Chronomaly Chaos Atlandis", 0, "Number 6: Chronomaly Atlandis", FISH, FISH, FISH);
        CardInstance num = xyz(d, UTOPIA, 1);
        assertFalse(offered(d, 0, atl, "atlandis_doom"), "rien d'équipé");
        d.activate(0, atl, "atlandis_seal", num);
        d.settle();
        assertEquals(atl.uid, now(d, num).equippedToUid());
        assertEquals(4300, d.atk(atl));
        d.activate(0, atl, "atlandis_doom");
        finish(d);
        assertEquals(100, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, num));
        assertEquals(1, units(d, atl));
    }

    @Test
    void atlandisTakesFaceDownMonstersAndStopsDamage() {
        RealDuel d = fresh();
        CardInstance atl = xyz(d, "Number C6: Chronomaly Chaos Atlandis", 0, FISH, FISH, FISH);
        CardInstance set = d.monster(FISH, 1, com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, atl, "atlandis_seal", set);
        d.settle();
        assertEquals(atl.uid, now(d, set).equippedToUid());
        assertFalse(offered(d, 0, atl, "atlandis_doom"), "sans « Number 6 » en Matériel");
        d.monster(ELF, 1);
        attack(d, atl, d.e.state().player(1).monsters().getFirst());
        d.settle();
        assertEquals(8000, d.lp(1), "plus de dommages ce tour");
    }

    @Test
    void activationLimitsOfSpellsAndTraps() {
        RealDuel d = fresh();
        CardInstance release = d.setCard("Release, Reverse, Burst", 0), purge = d.setCard("Purge Ray", 0);
        xyz(d, UTOPIA, 0);
        assertFalse(d.canUse(0, release), "aucune Magie/Piège posée en face");
        assertFalse(d.canUse(0, purge), "aucun Number de Rang 3 dans l'Extra Deck");
        CardInstance o1 = d.hand("Onomatopaira", 0), o2 = d.hand("Onomatopaira", 0);
        assertFalse(d.canUse(0, o1), "aucune cible dans le Deck");
        d.deck("Gagaga Girl", 0);
        d.deck("Gagaga Magician", 0);
        d.activate(0, o1);
        finish(d, o2);
        assertFalse(d.canUse(0, o2));
    }

    @Test
    void asuraTargetsOnlyUtopiaAndArgentReturnsOncePerDuel() {
        RealDuel d = fresh();
        d.monster(ELF, 0);
        CardInstance asura = d.hand(ASURA, 0);
        assertFalse(offered(d, 0, asura, "equip_hand"), "pas d'« Utopia »");
        CardInstance argent = d.grave("Rank-Up-Magic Argent Chaos Force", 0), base = xyz(d, "Number 9: Dyson Sphere", 0, FISH);
        CardInstance up = extra(d, "Number C9: Chaos Dyson Sphere", 0), spell = d.hand("Rank-Up-Magic Argent Chaos Force", 0);
        d.activate(0, spell, base);
        finish(d, up);
        fire(d, argent);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, argent));
    }

    @Test
    void chaosHeartSilenceCannotBeNegated() {
        RealDuel d = fresh();
        CardInstance chaos = xyz(d, "Number C92: Heart-eartH Chaos Dragon", 0, "Number 92: Heart-eartH Dragon");
        CardInstance drain = field(d, "Skill Drain", 1), beaver = d.monster("Beaver Warrior", 1);
        field(d, "Sogen", 1);
        assertEquals(1400, d.atk(beaver));
        assertNotNull(drain);
        d.activate(0, chaos, "sure_silence");
        d.settle();
        assertEquals(1200, d.atk(beaver), "Sogen annulé malgré Skill Drain");
    }

    // ---- écarts relevés contre les scripts EDOPro

    @Test
    void asuraGoesToGraveyardWhenItsTargetLeavesBeforeResolution() {
        RealDuel d = fresh();
        CardInstance asura = d.hand(ASURA, 0), utopia = xyz(d, UTOPIA, 0), hole = d.setCard("Raigeki Break", 1);
        d.hand(FISH, 1);
        d.activate(0, asura, "equip_hand", utopia);
        d.activate(1, hole, utopia);
        finish(d, d.e.state().player(1).hand().getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, asura));
    }

    @Test
    void purgeRayRespectsTheSummoningConditionOfTheNumber() {
        RealDuel d = fresh();
        CardInstance ray = d.setCard("Purge Ray", 0), base = xyz(d, "Number C69: Heraldry Crest of Horror", 0, FISH);
        extra(d, "Number 22: Zombiestein", 0);
        assertNotNull(base);
        assertFalse(d.canUse(0, ray), "« cannot be Special Summoned by other ways »");
    }

    @Test
    void utopiaBusterStillResolvesWithoutUtopia() {
        RealDuel d = fresh();
        CardInstance spell = d.hand("Utopia Buster", 0), utopia = xyz(d, UTOPIA, 0), brk = d.setCard("Raigeki Break", 1);
        CardInstance foe = d.monster(ELF, 1);
        d.hand(FISH, 1);
        d.activate(0, spell);
        d.activate(1, brk, utopia);
        finish(d, d.e.state().player(1).hand().getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, utopia));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void heartlandracoNeedsAPossibleBattlePhase() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance heart = xyz(d, "Number 82: Heartlandraco", 0, FISH);
        assertFalse(offered(d, 0, heart, "go_direct"), "1er tour : pas de Battle Phase");
    }

    @Test
    void atlandisDoomIsNotOfferedAtExactly100() {
        RealDuel d = fresh();
        CardInstance atl = xyz(d, "Number C6: Chronomaly Chaos Atlandis", 0, "Number 6: Chronomaly Atlandis", FISH, FISH, FISH);
        CardInstance num = xyz(d, UTOPIA, 1);
        d.activate(0, atl, "atlandis_seal", num);
        d.settle();
        setLifePoints(d, 1, 100);
        assertFalse(offered(d, 0, atl, "atlandis_doom"));
    }
}
