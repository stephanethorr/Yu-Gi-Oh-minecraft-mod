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

/** WSUP lot F : comportement de chaque carte. */
class WsupFTest {

    static RealDuel start() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static CardInstance xyzWith(RealDuel d, String name, int p, String... mats) {
        CardInstance x = d.summonedMonster(name, p);
        for (String m : mats) d.e.state().moveCard(d.e.state().createCard(RealDuel.card(m), p, ZoneType.HAND), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    /** Passe les fenêtres, pose les déclencheurs, répond aux questions avec les cartes {@code picks}. */
    private static void run(RealDuel d, CardInstance... picks) {
        var wanted = new java.util.ArrayList<>(java.util.Arrays.stream(picks).map(x -> x.uid).toList());
        for (int i = 0; i < 40; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards o && o.promptKey().equals("ygocraft.select.top_or_bottom")) break;
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.PlaceTrigger t) {
                var c = t.trigger().targetCandidates();
                var chosen = wanted.stream().filter(c::contains).limit(t.trigger().maxTargets()).toList();
                wanted.removeAll(chosen);
                d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), chosen));
            }
            else if (d.decision() instanceof PendingDecision.SelectCards q) {
                var chosen = q.promptKey().equals("ygocraft.select.position") || q.promptKey().equals("ygocraft.select.detach")
                        && wanted.stream().noneMatch(q.candidates()::contains) ? List.of(q.candidates().getFirst())
                        : wanted.stream().filter(q.candidates()::contains).limit(q.max()).toList();
                assertTrue(chosen.size() >= q.min(), () -> "choix non prévu : " + q);
                wanted.removeAll(chosen);
                d.ok(q.player(), new Action.Select(chosen));
            } else break;
        }
        assertTrue(wanted.isEmpty(), () -> "jamais demandé : " + wanted);
    }

    private static int count(RealDuel d, int p, ZoneType z, String name) {
        return d.where(p, z, c -> c.data.name().equals(name)).size();
    }

    private static boolean offered(RealDuel d, int p, CardInstance c, String key) {
        return d.offer(p, c, key).isPresent();
    }

    private static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(c); }

    // ---- Chronomaly

    @Test void nebraChercheUneAutreChronomalALInvocationNormale() {
        RealDuel d = start();
        CardInstance nebra = d.hand("Chronomaly Nebra Disk", 0);
        CardInstance jet = d.deck("Chronomaly Golden Jet", 0);
        normal(d, 0, nebra);
        d.toTrigger(nebra);
        run(d, jet);
        assertEquals(ZoneType.HAND, zone(d, jet));
    }

    @Test void nebraRevientEnDefenseEtInterditLesAutresActivations() {
        RealDuel d = start();
        d.monster("Chronomaly Golden Jet", 0);
        CardInstance nebra = d.grave("Chronomaly Nebra Disk", 0);
        CardInstance pot = d.hand("Pot of Greed", 0);
        assertTrue(offered(d, 0, nebra, "grave_nebra#revive"));
        d.activate(0, nebra);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nebra));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, nebra).position());
        d.assertNeverOffered(0, pot);
    }

    @Test void nebraRefuseApresUneAutreActivationOuAvecUnAutreMonstre() {
        RealDuel d = start();
        d.monster("Chronomaly Golden Jet", 0);
        CardInstance nebra = d.grave("Chronomaly Nebra Disk", 0);
        d.deck("Mystical Elf", 0);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertFalse(offered(d, 0, nebra, "grave_nebra#revive"), "carte non Chronomaly déjà activée");
        RealDuel e = start();
        e.monster("Chronomaly Golden Jet", 0);
        e.monster("Mystical Elf", 0);
        assertFalse(offered(e, 0, e.grave("Chronomaly Nebra Disk", 0), "grave_nebra#revive"));
        RealDuel f = start();
        assertFalse(offered(f, 0, f.grave("Chronomaly Nebra Disk", 0), "grave_nebra#revive"), "min. 1 monstre");
    }

    @Test void nebraUnSeulEffetParTour() {
        RealDuel d = start();
        d.monster("Chronomaly Golden Jet", 0);
        CardInstance second = d.grave("Chronomaly Nebra Disk", 0);
        CardInstance nebra = d.hand("Chronomaly Nebra Disk", 0);
        d.deck("Chronomaly Golden Jet", 0);
        d.activate(0, second);
        d.settle();
        normal(d, 0, nebra);
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "déjà un effet de ce nom ce tour");
        d.settle();
        assertEquals(0, d.where(0, ZoneType.HAND, c -> c.data.name().contains("Jet")).size());
    }

    @Test void huyukEstInvoqueAvecDeuxChronomal() {
        RealDuel d = start();
        CardInstance a = d.monster("Chronomaly Golden Jet", 0), b = d.monster("Chronomaly Mud Golem", 0);
        CardInstance bad = d.monster("Gogogo Golem", 0);
        CardInstance x = extra(d, "Number 36: Chronomaly Chateau Huyuk", 0);
        assertFalse(tryProcedure(d, 0, x, a, bad), "Matériels « Chronomaly » seulement");
        procedure(d, 0, x, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
    }

    @Test void huyukMetLAtkAZeroPuisDetruitLeMonstreModifie() {
        RealDuel d = start();
        CardInstance x = xyzWith(d, "Number 36: Chronomaly Chateau Huyuk", 0, "Chronomaly Golden Jet", "Chronomaly Mud Golem");
        CardInstance fodder = d.monster("Chronomaly Golden Jet", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        assertFalse(offered(d, 0, x, "huyuk#destroy"), "aucune cible à l'ATK modifiée");
        d.activate(0, x, "huyuk#zero", foe);
        d.settle();
        assertEquals(0, d.atk(foe));
        d.activate(0, x, "huyuk#destroy", foe);
        run(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    // ---- Héraldique

    @Test void amphisbaenaArriveEnDefaussantEtGagne800() {
        RealDuel d = start();
        CardInstance amphis = d.hand("Heraldic Beast Amphisbaena", 0);
        assertFalse(offered(d, 0, amphis, "amphis#summon"), "rien à défausser (elle-même exclue)");
        CardInstance eale = d.hand("Heraldic Beast Eale", 0);
        d.activate(0, amphis);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, amphis));
        assertEquals(ZoneType.GRAVEYARD, zone(d, eale));
        d.hand("Heraldic Beast Leo", 0);
        d.activate(0, amphis, "amphis#boost");
        d.settle();
        assertEquals(2500, d.atk(amphis));
        d.hand("Heraldic Beast Leo", 0);
        assertFalse(offered(d, 0, amphis, "amphis#boost"), "1 fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1700, d.atk(amphis));
    }

    @Test void patriarchGardeUnDetruitLesAutresEtInterditLeurInvocation() {
        RealDuel d = start();
        CardInstance x = xyzWith(d, "Number 18: Heraldry Patriarch", 0, "Gogogo Golem", "Gogogo Giant");
        assertFalse(offered(d, 0, x, "patriarch#choose"), "pas de doublon");
        CardInstance a = d.monster("Mystical Elf", 1), b = d.monster("Mystical Elf", 1), c = d.monster("Mystical Elf", 0);
        d.activate(0, x, "patriarch#choose");
        run(d, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        CardInstance copy = d.hand("Mystical Elf", 1);
        CardInstance down = d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance mine = d.hand("Mystical Elf", 0);
        assertTrue(tryNormal(d, 0, mine), "vous pouvez toujours l'Invoquer");
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(tryNormal(d, 1, copy), "adversaire : pas d'Invocation Normale");
        assertFalse(d.submit(1, new Action.ChangePosition(down.uid)).accepted(), "ni d'Invocation par Flip");
    }

    @Test void patriarchEnvoyeAuCimetiereEnvoieDeuxBetesDuDeck() {
        RealDuel d = start();
        CardInstance x = xyzWith(d, "Number 18: Heraldry Patriarch", 0, "Gogogo Golem", "Gogogo Giant");
        CardInstance a = d.deck("Heraldic Beast Eale", 0), b = d.deck("Heraldic Beast Leo", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.toTrigger(x);
        run(d, a, b);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test void augmentationProtegeLesXyzPsychiquesEtCherche() {
        RealDuel d = start();
        CardInstance x = xyzWith(d, "Number 18: Heraldry Patriarch", 1, "Gogogo Golem", "Gogogo Giant");
        CardInstance field = field(d, "Augmented Heraldry", 0);
        CardInstance hole = d.hand("Book of Moon", 0);
        CardInstance other = d.monster("Mystical Elf", 1);
        assertFalse(d.e.activatable(0).stream().anyMatch(a -> a.uid() == hole.uid && a.targetCandidates().contains(x.uid)));
        d.activate(0, hole, other);
        d.settle();
        CardInstance beast = d.hand("Heraldic Beast Eale", 0);
        CardInstance record = d.deck("Heraldry Record", 0);
        d.activate(0, field, "augment");
        run(d, beast, record);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, record));
        assertFalse(tryNormal(d, 0, d.hand("Mystical Elf", 0)));
        assertTrue(tryNormal(d, 0, d.hand("Heraldic Beast Leo", 0)));
    }

    @Test void augmentationRefuseeApresUneInvocationHorsFamille() {
        RealDuel d = start();
        CardInstance field = field(d, "Augmented Heraldry", 0);
        d.hand("Heraldic Beast Eale", 0);
        d.deck("Heraldry Record", 0);
        normal(d, 0, d.hand("Mystical Elf", 0));
        d.settle();
        assertFalse(offered(d, 0, field, "augment"));
    }

    // ---- Onomatopées

    @Test void sisterChercheEtAdditionneLesNiveaux() {
        RealDuel d = start();
        CardInstance sister = d.hand("Gagaga Sister", 0);
        CardInstance bolt = d.deck("Gagagabolt", 0);
        CardInstance girl = d.monster("Gagaga Girl", 0);
        normal(d, 0, sister);
        d.toTrigger(sister);
        run(d, bolt);
        assertEquals(ZoneType.HAND, zone(d, bolt));
        d.activate(0, sister, "sister#levels", girl);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(sister));
        assertEquals(5, d.e.effectiveLevel(girl));
        assertFalse(offered(d, 0, sister, "sister#levels"));
    }

    @Test void goliathDonne800DefEtReprendUnRocher() {
        RealDuel d = start();
        CardInstance x = xyzWith(d, "Number 55: Gogogo Goliath", 0, "Gogogo Golem", "Gogogo Giant");
        CardInstance elf = d.monster("Mystical Elf", 0), foe = d.monster("Mystical Elf", 1);
        assertEquals(2800, def(d, elf));
        assertEquals(2000, def(d, foe));
        assertEquals(2000, def(d, x));
        CardInstance rock = d.grave("Gogogo Golem", 0);
        d.grave("Gogogo Ghost", 0);
        d.activate(0, x, "goliath#add", rock);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, rock));
    }

    @Test void dodododrawEnvoieUnDododoEtPioche2() {
        RealDuel d = start();
        CardInstance draw = d.hand("Dodododraw", 0);
        assertTrue(d.offer(0, draw).isEmpty(), "aucun « Dododo »");
        CardInstance bot = d.monster("Dododo Bot", 0);
        d.deck("Mystical Elf", 0);
        d.deck("Mystical Elf", 0);
        d.activate(0, draw);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bot));
        assertEquals(2, d.handSize(0));
        CardInstance again = d.hand("Dodododraw", 0);
        d.hand("Dododo Witch", 0);
        assertTrue(d.offer(0, again).isEmpty(), "1 par tour");
    }

    @Test void onomatopiaCompteLesUtopiaEtInvoqueDuDeck() {
        RealDuel d = start();
        CardInstance field = field(d, "Onomatopia", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance call = d.deck("Gagaga Girl", 0);
        assertFalse(offered(d, 0, field, "onomatopia#call"));
        CardInstance a = extra(d, "Number 39: Utopia", 0);
        procedure(d, 0, a, d.monster("Gogogo Golem", 0), d.monster("Gogogo Giant", 0));
        d.settle();
        assertEquals(1000, d.atk(elf));
        assertEquals(2200, def(d, elf));
        CardInstance b = extra(d, "Number 39: Utopia", 0);
        procedure(d, 0, b, d.monster("Gogogo Golem", 0), d.monster("Gogogo Giant", 0));
        d.settle();
        assertEquals(1200, d.atk(elf));
        d.activate(0, field, "onomatopia#call");
        run(d, call);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, call));
        assertEquals(800, d.atk(elf), "compteurs retirés");
    }

    @Test void samuraiAccordeUneSecondeAttaque() {
        RealDuel d = start();
        CardInstance x = xyzWith(d, "Gagaga Samurai", 0, "Gogogo Golem", "Gogogo Giant");
        CardInstance girl = d.monster("Gagaga Girl", 0);
        d.activate(0, x, "samurai#twice", girl);
        d.settle();
        d.toBattle(3);
        attack(d, girl, null);
        d.settle();
        attack(d, girl, null);
        d.settle();
        assertEquals(8000 - 2000, d.lp(1));
    }

    @Test void samuraiPrendLAttaqueALaPlaceDUnAutre() {
        RealDuel d = start();
        CardInstance x = xyzWith(d, "Gagaga Samurai", 0, "Gogogo Golem", "Gogogo Giant");
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_ATTACK);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        attack(d, foe, elf);
        d.toTrigger(x);
        run(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, x), "2500 contre 1600 DEF");
        assertEquals(8000, d.lp(0));
    }

    @Test void mancerInvoqueUnGagagaPuisBloqueLesAutres() {
        RealDuel d = start();
        CardInstance mancer = d.monster("Gagaga Mancer", 0);
        CardInstance girl = d.grave("Gagaga Girl", 0);
        CardInstance elf = d.grave("Mystical Elf", 0);
        d.activate(0, mancer, "mancer#call", girl);
        run(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, girl));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.e.activatable(0).stream().anyMatch(a -> a.uid() == reborn.uid && a.targetCandidates().contains(elf.uid)));
    }

    @Test void mancerDetacheDonne500AUnXyz() {
        RealDuel d = start();
        CardInstance x = xyzWith(d, "Number 55: Gogogo Goliath", 0, "Gagaga Mancer", "Gogogo Giant");
        CardInstance rock = d.grave("Gogogo Golem", 0);
        CardInstance mancer = x.overlayUnits().stream().filter(c -> c.data.name().equals("Gagaga Mancer")).findFirst().orElseThrow();
        d.activate(0, x, "goliath#add", rock);
        pick(d, mancer);
        run(d, x);
        d.settle();
        assertEquals(2900, d.atk(x));
    }

    @Test void guardGoRessusciteEtSortLaMainEnDefense() {
        RealDuel d = start();
        CardInstance golem = d.monster("Gogogo Golem", 0);
        CardInstance trap = d.setCard("Guard Go!", 0);
        CardInstance a = d.hand("Gagaga Girl", 0), b = d.hand("Dododo Bot", 0);
        d.hand("Mystical Elf", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.untilOffered(0, trap);
        d.activate(0, trap, golem);
        run(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, b).position());
    }

    @Test void guardGoPasSansDestruction() {
        RealDuel d = start();
        d.grave("Gogogo Golem", 0);
        CardInstance trap = d.setCard("Guard Go!", 0);
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.offer(0, trap).isEmpty());
    }

    // ---- Autres

    @Test void conscriptionAjouteUnMaterielEtBloqueSonNom() {
        RealDuel d = start();
        extra(d, "Elemental HERO Flame Wingman", 0);
        CardInstance avian = d.deck("Elemental HERO Avian", 0);
        CardInstance spell = d.hand("Fusion Conscription", 0);
        d.activate(0, spell);
        run(d, d.where(0, ZoneType.EXTRA_DECK, c -> true).getFirst(), avian);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, avian));
        assertFalse(tryNormal(d, 0, avian));
        assertFalse(d.submit(0, new Action.SetMonster(avian.uid, List.of())).accepted(), "ni Posé");
        assertTrue(tryNormal(d, 0, d.hand("Mystical Elf", 0)));
    }

    @Test void conscriptionSansMaterielNonActivable() {
        RealDuel d = start();
        extra(d, "Elemental HERO Flame Wingman", 0);
        assertTrue(d.offer(0, d.hand("Fusion Conscription", 0)).isEmpty());
    }

    @Test void rassemblementNiveauProtectionEtArgent() {
        RealDuel d = start();
        CardInstance trap = d.setCard("Marshalling Field", 0);
        CardInstance big = d.monster("Cyber Dragon", 0);
        CardInstance x = xyzWith(d, "Gear Gigant X", 0, "Gogogo Golem", "Gogogo Giant");
        for (int i = 0; i < 4; i++) { d.deck("Mystical Elf", 0); d.deck("Mystical Elf", 1); }
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, trap);
        d.settle();
        CardInstance elfInGrave = d.grave("Mystical Elf", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.e.activatable(0).stream().anyMatch(a -> a.uid() == reborn.uid && a.targetCandidates().contains(elfInGrave.uid)));
        d.activate(0, trap, "muster");
        option(d, 4);
        d.settle();
        assertEquals(9, d.e.effectiveLevel(big));
        CardInstance argent = d.deck("Rank-Up-Magic Argent Chaos Force", 0);
        d.advanceTo(6, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        run(d, trap, argent);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x), "le Xyz Machine est sauvé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.HAND, zone(d, argent));
    }

    @Test void miroirPasseDevantEtRevientAuDeck() {
        RealDuel d = start();
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_ATTACK);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance shield = d.hand("Moon Mirror Shield", 0);
        d.activate(0, shield, elf);
        d.settle();
        d.toBattle(3);
        attack(d, elf, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "2600 contre 2500");
        assertEquals(8000 - 100, d.lp(1));
        assertEquals(800, d.atk(elf), "seulement pendant le calcul");
    }

    @Test void miroirDetruitPaye500EtRetourneSurLeDeck() {
        RealDuel d = start();
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance shield = d.equip("Moon Mirror Shield", 0, elf);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        run(d);
        option(d, 0);
        d.settle();
        assertEquals(7500, d.lp(0));
        assertEquals(1, count(d, 0, ZoneType.DECK, "Moon Mirror Shield"));
    }

    @Test void kabukiChangeLaPositionDuMonstreAttaque() {
        RealDuel d = start();
        CardInstance kabuki = d.monster("Kabuki Dragon", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, kabuki, foe);
        d.toTrigger(kabuki);
        run(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "2300 contre 1200 DEF");
    }

    @Test void kabukiChangeAussiVotreMonstreAttaque() {
        RealDuel d = start();
        d.monster("Kabuki Dragon", 0);
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_ATTACK);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        attack(d, foe, elf);
        d.toTrigger(d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Kabuki Dragon")).getFirst());
        run(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf), "détruit en Défense, sans dommages");
        assertEquals(8000, d.lp(0));
    }

    @Test void captorRecupereUnPenduleApresDestruction() {
        RealDuel d = start();
        CardInstance captor = d.monster("P.M. Captor", 0);
        CardInstance foe = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_ATTACK);
        CardInstance pend = d.grave("Dragoons of Draconia", 0);
        d.toBattle(3);
        attack(d, captor, foe);
        d.toTrigger(captor);
        run(d, pend);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, pend));
    }

    @Test void wattsychicRemetUneCarteAdverseDansLeDeck() {
        RealDuel d = start();
        CardInstance watt = d.hand("Wattsychic Fighter", 0);
        CardInstance dead = d.grave("Raigeki", 1);
        normal(d, 0, watt);
        d.toTrigger(watt);
        run(d, dead);
        option(d, 1);
        d.settle();
        assertEquals("Raigeki", d.e.state().player(1).deck().getLast().data.name(), "au-dessous");
        assertEquals(0, count(d, 1, ZoneType.GRAVEYARD, "Raigeki"));
    }

    @Test void diceversityChangeLeNiveau() {
        RealDuel d = start();
        CardInstance trap = d.setCard("Diceversity", 0);
        CardInstance girl = d.monster("Gagaga Girl", 0);
        CardInstance sister = d.monster("Gagaga Sister", 0);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, trap);
        d.settle();
        assertFalse(offered(d, 0, trap, "dice"), "aucun Niveau modifié");
        d.activate(0, sister, "sister#levels", girl);
        d.settle();
        d.activate(0, trap, "dice", girl);
        d.settle();
        int level = d.e.effectiveLevel(girl);
        assertTrue(level >= 1 && level <= 6, "" + level);
    }

    @Test void oscillationInvoqueParPenduleAvecLesEchellesAdverses() {
        RealDuel d = start();
        CardInstance left = d.hand("Dragoons of Draconia", 1), right = d.hand("Lancephorhynchus", 1);   // Échelles 2 et 7
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, left, "pendulum_scale");
        d.settle();
        d.activate(1, right, "pendulum_scale");
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        CardInstance inExtra = extra(d, "P.M. Captor", 0);
        now(d, inExtra).setFaceUp(true);
        CardInstance inHand = d.hand("P.M. Captor", 0);
        CardInstance osc = d.hand("Harmonic Oscillation", 0);
        assertTrue(d.e.pendulumCandidates(0).isEmpty());
        d.activate(0, osc, left, right);
        d.settle();
        assertEquals(2, d.e.state().player(1).pendulumScales().size(), "Échelles " + d.e.state().player(1).pendulumScales());
        assertEquals(ZoneType.GRAVEYARD, zone(d, osc));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, inExtra));
        assertTrue(now(d, inExtra).isFaceUp(), "face recto");
        assertEquals(List.of(inExtra.uid), d.e.pendulumCandidates(0), "Extra Deck seulement");
        assertFalse(d.submit(0, new Action.PendulumSummon(List.of(inHand.uid))).accepted());
        d.ok(0, new Action.PendulumSummon(List.of(inExtra.uid)));
        run(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, inExtra));
    }

    @Test void patriarchRetourneFaceVersoOublieLesNomsChoisis() {
        RealDuel d = start();
        CardInstance x = xyzWith(d, "Number 18: Heraldry Patriarch", 0, "Gogogo Golem", "Gogogo Giant");
        CardInstance a = d.monster("Mystical Elf", 1);
        d.monster("Mystical Elf", 1);
        d.activate(0, x, "patriarch#choose");
        run(d, a);
        d.settle();
        d.activate(0, d.hand("Book of Moon", 0), x);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(tryNormal(d, 1, d.hand("Mystical Elf", 1)));
    }

    @Test void captorEchelleRendSesZombiesIndestructibles() {
        RealDuel d = start();
        CardInstance left = d.hand("P.M. Captor", 0), right = d.hand("Lancephorhynchus", 0);      // Échelles 5 et 7 : Niveau 6
        CardInstance low = d.hand("Dragoons of Draconia", 0);                                        // Échelle 2
        CardInstance zombie = d.hand("P.M. Captor", 0);
        d.activate(0, left, "pendulum_scale");
        d.settle();
        d.activate(0, low, "pendulum_scale");
        d.settle();
        d.ok(0, new Action.PendulumSummon(List.of(zombie.uid)));
        run(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zombie));
        CardInstance other = d.monster("Mystical Elf", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zombie), "indestructible ce tour");
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test void oscillationAfficheLeMonstreInvocableAuClient() {
        RealDuel d = start();
        CardInstance left = d.hand("Dragoons of Draconia", 1), right = d.hand("Lancephorhynchus", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, left, "pendulum_scale");
        d.settle();
        d.activate(1, right, "pendulum_scale");
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        CardInstance inExtra = extra(d, "P.M. Captor", 0);
        now(d, inExtra).setFaceUp(true);
        d.activate(0, d.hand("Harmonic Oscillation", 0), left, right);
        d.settle();
        assertTrue(d.e.viewFor(0).markersOf(inExtra.uid).stream()
                .anyMatch(m -> m.key().equals(com.ygocraft.engine.state.DuelView.Marker.PENDULUM_SUMMONABLE)));
    }

    @Test void captorDefenseurRecupereAussi() {
        RealDuel d = start();
        CardInstance captor = d.monster("P.M. Captor", 0, BattlePosition.FACE_UP_ATTACK);
        CardInstance foe = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_ATTACK);
        CardInstance pend = d.grave("Dragoons of Draconia", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        attack(d, foe, captor);
        d.toTrigger(captor);
        run(d, pend);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, pend));
    }
}
