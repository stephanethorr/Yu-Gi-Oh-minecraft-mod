package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** JOTL lot B : un test de comportement au moins par carte. */
class JotlBTest {

    static RealDuel start() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static int count(RealDuel d, int p, ZoneType z, String name) {
        return d.where(p, z, c -> c.data.name().equals(name)).size();
    }

    // ---- World of Prophecy

    @Test void mondeAjouteDeuxLivresPuisDetruitTout() {
        RealDuel d = start();
        CardInstance world = d.grave("World of Prophecy", 0);
        d.grave("Spellbook Magician of Prophecy", 0);
        CardInstance a = d.grave("Spellbook of Secrets", 0), b = d.grave("Spellbook of Power", 0);
        d.hand("Spellbook of Fate", 0);
        d.hand("Spellbook of Eternity", 0);
        CardInstance bystander = d.monster("Beaver Warrior", 1);
        d.activate(0, d.hand("Spellbook of Life", 0));
        d.choose(d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Spellbook Magician of Prophecy")).getFirst(),
                d.where(0, ZoneType.HAND, c -> c.data.name().equals("Spellbook of Fate")).getFirst());
        d.choose(world);
        fire(d, world, a, b);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        fire(d, world);
        d.choose(d.where(0, ZoneType.HAND, c -> c.data.name().startsWith("Spellbook")).toArray(CardInstance[]::new));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bystander), "tout le reste détruit");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, world));
    }

    @Test void mondeSansLivreNiMagicienNeProposeRien() {
        RealDuel d = start();
        CardInstance world = d.grave("World of Prophecy", 0);
        d.grave("Spellbook of Secrets", 0);
        d.grave("Spellbook of Power", 0);
        d.activate(0, d.hand("Monster Reborn", 0), world);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, world));
        assertTrue(d.offer(0, world).isEmpty());
    }

    // ---- Noble Knight Drystan

    @Test void drystanProtegeLesFaiblesEtDetruitQuandEquipe() {
        RealDuel d = start();
        CardInstance drystan = d.summonedMonster("Noble Knight Drystan", 0);
        d.monster("Noble Knight Gwalchavad", 0);
        CardInstance weak = d.monster("Kuriboh", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, d.hand("Noble Arms of Destiny", 0), drystan);
        d.passAll();
        fire(d, drystan, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "équipé : détruit la cible");
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(attacker.uid, weak.uid)).accepted(), "faible non ciblable");
        assertTrue(d.submit(1, new Action.DeclareAttack(attacker.uid, drystan.uid)).accepted());
    }

    // ---- Madolche Chickolates

    @Test void chocolatsRemetUnMonstreEnDefenseEtLeNeutralise() {
        RealDuel d = start();
        d.monster("Madolche Chickolates", 0);
        CardInstance puddy = d.monster("Madolche Mewfeuille", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.ok(0, new Action.ChangePosition(puddy.uid));
        fire(d, d.onField(0, "Madolche Chickolates"), foe);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, foe.position());
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, puddy.uid)).accepted());
    }

    @Test void chocolatsRetourneAuDeckQuandDetruit() {
        RealDuel d = start();
        CardInstance choco = d.monster("Madolche Chickolates", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(1, count(d, 0, ZoneType.DECK, "Madolche Chickolates"));
    }

    // ---- The Atmosphere

    @Test void atmosphereSInvoqueEnBannissantEtAvale() {
        RealDuel d = start();
        CardInstance atm = d.hand("The Atmosphere", 0);
        CardInstance a = d.monster("Kuriboh", 0), b = d.monster("Sangan", 0), g = d.grave("Beaver Warrior", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        procedure(d, 0, atm, a, b, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, atm));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        d.activate(0, atm, foe);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, foe));
        assertEquals(1000 + 3000, d.atk(atm));
        assertTrue(d.offer(0, atm).isEmpty(), "1 seul monstre équipé");
    }

    @Test void atmosphereNonInvocableSansMateriel() {
        RealDuel d = start();
        CardInstance atm = d.hand("The Atmosphere", 0);
        d.monster("Kuriboh", 0);
        d.grave("Beaver Warrior", 0);
        assertFalse(tryNormal(d, 0, atm));
        assertFalse(tryProcedure(d, 0, atm));
    }

    // ---- Super Defense Robot Elephan

    @Test void elephanInvoqueDepuisLaMainEtPasseNiveau8() {
        RealDuel d = start();
        CardInstance elephan = d.hand("Super Defense Robot Elephan", 0);
        CardInstance orbital = d.hand("Orbital 7", 0);
        normal(d, 0, elephan, d.monster("Kuriboh", 0), d.monster("Sangan", 0));
        fire(d, elephan);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, orbital));
        d.activate(0, elephan, orbital);
        d.settle();
        assertEquals(8, d.e.effectiveLevel(orbital));
    }

    // ---- Masked Chameleon

    @Test void cameleonRanimeUnZeroDefEnNegationEtInterditLesAutres() {
        RealDuel d = start();
        CardInstance cam = d.hand("Masked Chameleon", 0);
        CardInstance zero = d.grave("Battle Fader", 0);
        CardInstance other = d.grave("Kuriboh", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        normal(d, 0, cam);
        fire(d, cam, zero);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zero));
        assertTrue(d.offer(0, reborn).isEmpty(), "plus d'autre Invocation Spéciale");
    }

    @Test void cameleonInterditAvecUnNiveau5MaisPeutEtrePose() {
        RealDuel d = start();
        d.monster("Blue-Eyes White Dragon", 0);
        CardInstance cam = d.hand("Masked Chameleon", 0);
        assertFalse(tryNormal(d, 0, cam));
        assertTrue(d.submit(0, new Action.SetMonster(cam.uid, List.of())).accepted());
    }

    // ---- Coach Captain Bearman

    @Test void bearmanSansSacrificeA1300PuisNiveau8() {
        RealDuel d = start();
        CardInstance bear = d.hand("Coach Captain Bearman", 0);
        CardInstance small = d.monster("Gene-Warped Warwolf", 0);
        normal(d, 0, bear);
        d.settle();
        assertEquals(1300, d.atk(bear));
        d.activate(0, bear);
        d.settle();
        assertEquals(8, d.e.effectiveLevel(small));
    }

    // ---- Corrupted Keys

    @Test void clesAlterees3JetonsDetruitsAvecLeXyz() {
        RealDuel d = start();
        CardInstance xyz = d.summonedMonster("Number 39: Utopia", 0);
        CardInstance keys = d.setCard("Corrupted Keys", 0);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, keys, xyz);
        d.settle();
        assertEquals(4, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size());
        CardInstance token = d.where(0, ZoneType.MONSTER_ZONE, c -> c.isToken()).getFirst();
        assertEquals(2500, d.atk(token));
        d.advanceTo(6, Phase.MAIN1);
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertTrue(d.where(0, ZoneType.MONSTER_ZONE, c -> true).isEmpty());
    }

    // ---- Traptrix

    @Test void myrmeleoChercheUneTrappeEtDetruitUnBackrow() {
        RealDuel d = start();
        CardInstance hole = d.deck("Bottomless Trap Hole", 0);
        CardInstance myr = d.hand("Traptrix Myrmeleo", 0);
        normal(d, 0, myr);
        fire(d, myr);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, hole));
        CardInstance set = d.setCard("Mystical Space Typhoon", 1);
        CardInstance myr2 = d.grave("Traptrix Myrmeleo", 0);
        d.activate(0, d.hand("Monster Reborn", 0), myr2);
        d.settle();
        if (d.decision() instanceof PendingDecision.SelectCards) fire(d, set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

    @Test void traptrixInsensibleAuxTrappes() {
        RealDuel d = start();
        CardInstance bottomless = d.setCard("Bottomless Trap Hole", 1);
        CardInstance atrax = d.hand("Traptrix Atrax", 0);
        normal(d, 0, atrax);
        d.untilOffered(1, bottomless);
        d.activate(1, bottomless);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, atrax), "insensible : ni détruite ni bannie");
        assertEquals(ZoneType.GRAVEYARD, zone(d, bottomless));
    }

    @Test void mesTrappesNePeuventPasEtreAnnulees() {
        RealDuel d = start();
        d.monster("Traptrix Atrax", 0);
        CardInstance hole = d.setCard("Bottomless Trap Hole", 0);
        CardInstance tools = d.setCard("Seven Tools of the Bandit", 1);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance big = d.grave("Blue-Eyes White Dragon", 1);
        d.activate(1, d.hand("Monster Reborn", 1), big);
        d.untilOffered(0, hole);
        d.activate(0, hole);
        d.activate(1, tools);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, big), "activation non annulée");
    }

    @Test void atraxTrappeDepuisLaMain() {
        RealDuel d = start();
        d.monster("Traptrix Atrax", 0);
        CardInstance hole = d.hand("Bottomless Trap Hole", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance foe = d.hand("Blue-Eyes White Dragon", 1);
        CardInstance big = d.grave("Blue-Eyes White Dragon", 1);
        d.activate(1, d.hand("Monster Reborn", 1), big);
        d.untilOffered(0, hole);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, big));
    }

    @Test void nepenthesAjouteUnTraptrixApresUneTrappe() {
        RealDuel d = start();
        d.monster("Traptrix Atrax", 0);
        d.monster("Traptrix Nepenthes", 0);
        CardInstance myr = d.deck("Traptrix Myrmeleo", 0);
        CardInstance hole = d.setCard("Bottomless Trap Hole", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance foe = d.grave("Blue-Eyes White Dragon", 1);
        d.activate(1, d.hand("Monster Reborn", 1), foe);
        d.untilOffered(0, hole);
        d.activate(0, hole);
        fire(d, d.onField(0, "Traptrix Nepenthes"));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, myr), "décision : " + d.decision());
    }

    @Test void cauchemarAnnuleEtDetruitUnMonstreInvoqueCeTour() {
        RealDuel d = start();
        CardInstance nightmare = d.setCard("Traptrix Trap Hole Nightmare", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance blader = d.grave("Junk Blader", 1);
        CardInstance junk = d.grave("Junk Synchron", 1);
        d.activate(1, d.hand("Monster Reborn", 1), blader);
        d.settle();
        d.activate(1, blader);
        d.choose(junk);
        d.untilOffered(0, nightmare);
        d.activate(0, nightmare);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, blader), "annulé et détruit");
    }

    @Test void cauchemarInsensibleSurUnTraptrix() {
        RealDuel d = start();
        CardInstance nightmare = d.setCard("Traptrix Trap Hole Nightmare", 0);
        CardInstance spell = d.setCard("Mystical Space Typhoon", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance myr = d.grave("Traptrix Myrmeleo", 1);
        d.activate(1, d.hand("Monster Reborn", 1), myr);
        d.toTrigger(myr);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(1, new Action.Activate(myr.uid, t.trigger().effectKey(), List.of(spell.uid)));
        d.untilOffered(0, nightmare);
        d.activate(0, nightmare);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, myr), "insensible aux Trappes");
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell), "effet non annulé");
    }

    @Test void mondeImpossibleApresUneAutreInvocationSpeciale() {
        RealDuel d = start();
        CardInstance world = d.grave("World of Prophecy", 0);
        d.grave("Spellbook Magician of Prophecy", 0);
        d.grave("Spellbook of Secrets", 0);
        d.grave("Spellbook of Power", 0);
        d.hand("Spellbook of Fate", 0);
        CardInstance other = d.grave("Kuriboh", 0);
        d.activate(0, d.hand("Monster Reborn", 0), other);
        d.settle();
        d.activate(0, d.hand("Spellbook of Life", 0));
        d.choose(d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Spellbook Magician of Prophecy")).getFirst(),
                d.where(0, ZoneType.HAND, c -> c.data.name().equals("Spellbook of Fate")).getFirst());
        d.choose(world);
        d.settle();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, world));
    }

    @Test void cameleonImpossibleApresUneInvocationDuCimetiere() {
        RealDuel d = start();
        CardInstance other = d.grave("Kuriboh", 0);
        d.grave("Battle Fader", 0);
        d.activate(0, d.hand("Monster Reborn", 0), other);
        d.settle();
        CardInstance cam = d.hand("Masked Chameleon", 0);
        normal(d, 0, cam);
        d.settle();
        assertEquals(0, count(d, 0, ZoneType.MONSTER_ZONE, "Battle Fader"));
    }

    @Test void cancrelatsIgnoreUnEffetDeMonstreQuiLeCible() {
        RealDuel d = start();
        CardInstance c = d.hand("Confronting the \"C\"", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance utopia = extra(d, "Number 39: Utopia", 1);
        d.monster("Gogogo Golem", 1);
        d.monster("Gogogo Golem", 1);
        procedure(d, 1, utopia, d.where(1, ZoneType.MONSTER_ZONE, x -> x.data.name().equals("Gogogo Golem")).toArray(CardInstance[]::new));
        fire(d, c);
        d.settle();
        CardInstance myr = d.hand("Traptrix Myrmeleo", 1);
        d.monster("Man-Eater Bug", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance bug = d.onField(1, "Man-Eater Bug");
        d.ok(1, new Action.FlipSummon(bug.uid));
        fire(d, bug, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c), "insensible à l'effet qui la cible");
    }

    @Test void materielsXyzRestreints() {
        var utopia = RealDuel.card("Number 39: Utopia");
        var bear = RealDuel.card("Coach Captain Bearman");
        var elephan = RealDuel.card("Super Defense Robot Elephan");
        assertFalse(com.ygocraft.engine.summon.MaterialRules.xyz(utopia, List.of(bear, bear), List.of(4, 4)));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.xyz(utopia, List.of(elephan, elephan), List.of(4, 4)));
        var gearGiant = RealDuel.card("Gear Gigant X");
        assertTrue(com.ygocraft.engine.summon.MaterialRules.xyz(gearGiant, List.of(elephan, elephan), List.of(4, 4)), "Xyz Machine permis");
    }

    // ---- autres

    @Test void cocoricoNiveau3PuisBanni() {
        RealDuel d = start();
        CardInstance c = d.hand("Cockadoodledoo", 0);
        procedure(d, 0, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertEquals(3, d.e.effectiveLevel(c));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, c));
    }

    @Test void cocoricoNiveau4ContreUnAdversaire() {
        RealDuel d = start();
        d.monster("Beaver Warrior", 1);
        CardInstance c = d.hand("Cockadoodledoo", 0);
        procedure(d, 0, c);
        d.settle();
        assertEquals(4, d.e.effectiveLevel(c));
    }

    @Test void herautRecupereEtMelange() {
        RealDuel d = start();
        CardInstance herald = d.summonedMonster("Herald of Pure Light", 0);
        d.e.state().moveCard(d.e.state().createCard(RealDuel.card("Kuriboh"), 0, ZoneType.HAND), ZoneType.OVERLAY, 0, herald.uid);
        CardInstance g = d.grave("Beaver Warrior", 0);
        int before = count(d, 0, ZoneType.DECK, "Beaver Warrior");
        CardInstance unit = herald.overlayUnits().getFirst();
        d.activate(0, herald);                               // la cible se choisit après le détachement
        pick(d, unit);
        pick(d, g);
        d.settle();
        assertEquals(before + 1, count(d, 0, ZoneType.DECK, "Beaver Warrior"), "ajouté puis mélangé (seule carte en main)");
    }

    @Test void cancrelatsSInvoqueQuandExtraAdverse() {
        RealDuel d = start();
        CardInstance c = d.hand("Confronting the \"C\"", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Kuriboh", 1);
        CardInstance utopia = extra(d, "Number 39: Utopia", 1);
        d.monster("Gogogo Golem", 1);
        CardInstance g2 = d.monster("Gogogo Golem", 1);
        procedure(d, 1, utopia, d.where(1, ZoneType.MONSTER_ZONE, x -> x.data.name().equals("Gogogo Golem")).toArray(CardInstance[]::new));
        fire(d, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
    }

    @Test void epeisteBannitUnRobotEtGagne400() {
        RealDuel d = start();
        CardInstance blader = d.monster("Junk Blader", 0);
        CardInstance junk = d.grave("Junk Synchron", 0);
        d.activate(0, blader);
        d.choose(junk);
        d.settle();
        assertEquals(2200, d.atk(blader));
        assertEquals(ZoneType.BANISHED, zone(d, junk));
    }

    @Test void sixiemeSensPiocheOuMeule() {
        RealDuel d = start();
        CardInstance sense = d.setCard("Sixth Sense", 0);
        d.advanceTo(5, Phase.MAIN1);
        int deck = d.where(0, ZoneType.DECK, x -> true).size();
        d.activate(0, sense);
        d.settle();
        int gone = deck - d.where(0, ZoneType.DECK, x -> true).size();
        assertTrue(gone >= 1 && gone <= 6);
    }

    @Test void sargassoPunitLesXyz() {
        RealDuel d = start();
        d.activate(0, d.hand("Sargasso the D.D. Battlefield", 0));
        d.settle();
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        CardInstance g1 = d.monster("Gogogo Golem", 0), g2 = d.monster("Gogogo Golem", 0);
        procedure(d, 0, utopia, g1, g2);
        d.settle();
        assertEquals(7500, d.lp(0));
        d.endTurn();
        assertEquals(7000, d.lp(0), "End Phase : Xyz face recto");
    }
}
