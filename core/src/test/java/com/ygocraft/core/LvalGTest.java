package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Legacy of the Valiant, lot G. */
class LvalGTest {
    static RealDuel start() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static CardInstance xyzOn(RealDuel d, String name, int p, int materials) {
        CardInstance x = d.monster(name, p);
        for (int i = 0; i < materials; i++) {
            CardInstance m = d.grave("Beaver Warrior", p);
            d.e.state().moveCard(m, ZoneType.OVERLAY, p, x.uid);
        }
        return x;
    }

    private static void select(RealDuel d, CardInstance... cards) {
        var q = untilQuestion(d);
        d.ok(q.player(), new Action.Select(java.util.Arrays.stream(cards).map(c -> c.uid).toList()));
    }

    private static Object hidden(RealDuel d, String method, CardInstance c) {
        try {
            var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod(method, CardInstance.class);
            m.setAccessible(true);
            return m.invoke(d.e, now(d, c));
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    // ---- Photon Chargeman

    @Test void chargemanDoubleJusquALaProchaineStandbyEtNAttaquePas() {
        RealDuel d = start();
        CardInstance c = d.monster("Photon Chargeman", 0);
        d.activate(0, c);
        d.passAll();
        assertEquals(2000, d.atk(c));
        assertFalse(d.canUse(0, c), "une fois par tour");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(c.uid, Action.DeclareAttack.DIRECT)).accepted(), "ne peut plus attaquer");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2000, d.atk(c), "tient pendant le tour adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(1000, d.atk(c), "retombe à votre Standby Phase");
    }

    @Test void chargemanPasApresAvoirAttaque() {
        RealDuel d = start();
        CardInstance c = d.monster("Photon Chargeman", 0);
        attack(d, c, null);
        d.passAll();
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(d.canUse(0, c));
    }

    // ---- Paladin of Photon Dragon / Luminous Dragon Ritual

    @Test void paladinInvoqueRituellementAvecExactement4() {
        RealDuel d = start();
        CardInstance pal = d.hand("Paladin of Photon Dragon", 0);
        CardInstance two = d.hand("Sasuke Samurai", 0), two2 = d.hand("Man-Eater Bug", 0), seven = d.hand("Dark Magician", 0);
        CardInstance rit = d.hand("Luminous Dragon Ritual", 0);
        d.activate(0, rit);
        d.passAll();
        select(d, pal);
        var q = untilQuestion(d);
        assertFalse(d.submit(q.player(), new Action.Select(java.util.List.of(seven.uid))).accepted() && now(d, pal).zone() == ZoneType.MONSTER_ZONE,
                "7 Niveaux : pas exactement 4");
        select(d, two, two2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pal));
        assertEquals(ZoneType.GRAVEYARD, zone(d, two));
    }

    @Test void ritueLDepuisLeCimetiereBannitPuisInvoque() {
        RealDuel d = start();
        CardInstance pal = d.hand("Paladin of Photon Dragon", 0);
        CardInstance rit = d.grave("Luminous Dragon Ritual", 0);
        CardInstance a = d.grave("Sasuke Samurai", 0), b = d.grave("Man-Eater Bug", 0);
        d.activate(0, rit);
        d.passAll();
        select(d, a, b);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, rit));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pal));
    }

    @Test void rituelDuCimetierePasSansLeCompteExactNiPaladin() {
        RealDuel d = start();
        CardInstance rit = d.grave("Luminous Dragon Ritual", 0);
        d.grave("Dark Magician", 0);
        d.hand("Paladin of Photon Dragon", 0);
        assertFalse(d.canUse(0, rit), "7 Niveaux seulement");
        d.grave("Sasuke Samurai", 0);
        d.grave("Man-Eater Bug", 0);
        assertTrue(d.canUse(0, rit));
        emptyHand(d, 0);
        assertFalse(d.canUse(0, rit), "aucun Paladin en main");
    }

    @Test void paladinSacrifiePourGalaxyEyes() {
        RealDuel d = start();
        CardInstance pal = d.monster("Paladin of Photon Dragon", 0);
        assertFalse(d.canUse(0, pal), "aucun Galaxy-Eyes");
        CardInstance dragon = d.deck("Galaxy-Eyes Photon Dragon", 0);
        d.activate(0, pal);
        d.passAll();
        select(d, dragon);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pal));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
    }

    @Test void paladinPiocheQuandIlDetruitAuCombat() {
        RealDuel d = start();
        CardInstance pal = d.monster("Paladin of Photon Dragon", 0);
        CardInstance foe = d.monster("Silver Fang", 1);
        int before = d.handSize(0);
        attack(d, pal, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(before + 1, d.handSize(0));
    }

    // ---- Chevaliers Nobles

    @Test void peredurEquipeDevientDarkNiveau5EtRecupereUneArme() {
        RealDuel d = start();
        CardInstance p = d.monster("Noble Knight Peredur", 0);
        CardInstance arm = d.grave("Noble Arms - Caliburn", 0);
        assertEquals(4, hidden(d, "effectiveLevel", p));
        d.equip("Noble Arms - Gallatin", 0, p);
        assertEquals(5, hidden(d, "effectiveLevel", p));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, p, arm);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, arm));
    }

    @Test void peredurSansArmeNeRecupereRien() {
        RealDuel d = start();
        CardInstance p = d.monster("Noble Knight Peredur", 0);
        d.grave("Noble Arms - Caliburn", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test void gwenhwyfarSEquipeDepuisLaMainEtProtegeLeLight() {
        RealDuel d = start();
        CardInstance k = d.monster("Noble Knight Medraut", 0);
        CardInstance g = d.hand("Gwenhwyfar, Queen of Noble Arms", 0);
        int atk = d.atk(k);
        d.activate(0, g, k);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, g));
        assertEquals(atk + 300, d.atk(k));
        assertEquals(com.ygocraft.engine.card.Attribute.LIGHT, hidden(d, "attributeOf", k), "pas une Magie « Noble Arms » : Medraut reste normal");
        d.activate(0, d.hand("Dark Hole", 0));
        d.ok(1, new Action.Pass());
        d.ok(0, new Action.Pass());
        select(d, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k), "Gwenhwyfar détruite à la place");
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
    }

    @Test void gwenhwyfarUneFoisParTourMemeDepuisLeCimetiere() {
        RealDuel d = start();
        CardInstance k = d.monster("Noble Knight Medraut", 0);
        CardInstance g = d.grave("Gwenhwyfar, Queen of Noble Arms", 0);
        CardInstance g2 = d.hand("Gwenhwyfar, Queen of Noble Arms", 0);
        d.activate(0, g, k);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, g));
        assertFalse(d.canUse(0, g2));
    }

    @Test void gwenhwyfarDarkDetruitLAdversaireAuDebutDuDamageStepPuisSeDetruit() {
        RealDuel d = start();
        CardInstance k = d.monster("Noble Knight Peredur", 0);
        d.equip("Noble Arms - Gallatin", 0, k);          // Peredur devient DARK
        CardInstance g = d.hand("Gwenhwyfar, Queen of Noble Arms", 0);
        d.activate(0, g, k);
        d.passAll();
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, k, foe);
        fire(d, g);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
    }

    // ---- Astral Force

    @Test void astralForceMonteDeDeuxRangsEtBloqueLesAutresInvocations() {
        RealDuel d = start();
        CardInstance base = xyzOn(d, "Number 91: Thunder Spark Dragon", 0, 1);
        CardInstance up = extra(d, "Hieratic Dragon King of Atum", 0);
        CardInstance rum = d.hand("Rank-Up-Magic Astral Force", 0);
        d.activate(0, rum, base);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
        assertEquals(2, now(d, up).overlayUnits().size(), "base et son Matériel");
    }

    @Test void astralForceSeulementLeRangLePlusHautEtRevientDuCimetiereALaPioche() {
        RealDuel d = start();
        CardInstance low = xyzOn(d, "Number 91: Thunder Spark Dragon", 0, 1);
        xyzOn(d, "Number 11: Big Eye", 0, 1);                            // Rang 7 : le plus haut, pas de Rang 9
        extra(d, "Hieratic Dragon King of Atum", 0);
        CardInstance rum = d.hand("Rank-Up-Magic Astral Force", 0);
        assertFalse(d.canUse(0, rum), "le Rang le plus haut n'a pas d'évolution");
        assertNotNull(low);
        CardInstance grave = d.grave("Rank-Up-Magic Astral Force", 0);
        d.advanceTo(4, Phase.MAIN1);
        int before = d.handSize(0);
        fire(d, grave);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, grave));
        assertEquals(before + 1, d.handSize(0), "à la place de la pioche normale");
        CardInstance dead = d.grave("Beaver Warrior", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(dead.uid)).orElse(false), "plus d'Invocation Spéciale");
    }

    // ---- Downerd Magician

    @Test void downerdPar3OuMoinsSeulementEnMainPhase2() {
        RealDuel d = start();
        CardInstance base = xyzOn(d, "Gachi Gachi Gantetsu", 0, 2);
        CardInstance dm = extra(d, "Downerd Magician", 0);
        assertFalse(tryProcedure(d, 0, dm, base), "pas en Main Phase 1");
        d.toBattle(3);
        d.advanceTo(3, Phase.MAIN2);
        procedure(d, 0, dm, base);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dm));
        assertEquals(3, now(d, dm).overlayUnits().size(), "les Matériels suivent");
        assertEquals(2100 + 600, d.atk(dm));
    }

    @Test void downerdPercePuisDetache() {
        RealDuel d = start();
        CardInstance dm = xyzOn(d, "Downerd Magician", 0, 2);
        CardInstance wall = d.monster("Giant Soldier of Stone", 1, BattlePosition.FACE_UP_DEFENSE);
        int lp = d.lp(1);
        attack(d, dm, wall);
        d.settle();
        assertTrue(d.lp(1) < lp, "dommages perçants");
        assertEquals(1, now(d, dm).overlayUnits().size());
        assertEquals(2300, d.atk(dm));
    }

    // ---- The First Monarch

    @Test void premierMonarqueDeclareUnAttributEtCompteDouble() {
        RealDuel d = start();
        CardInstance m = d.setCard("The First Monarch", 0);
        CardInstance fodder = d.hand("Beaver Warrior", 0);
        CardInstance mobius = d.hand("Mobius the Mega Monarch", 0);
        CardInstance dead = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance water = d.grave("Mobius the Mega Monarch", 0);
        d.activate(0, m);
        d.passAll();
        fire(d, m);
        select(d, fodder);
        option(d, com.ygocraft.engine.card.Attribute.WATER.ordinal());
        d.settle();
        assertEquals(com.ygocraft.engine.card.Attribute.WATER, hidden(d, "attributeOf", m));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder), "défaussée");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(dead.uid)).orElse(false), "LIGHT interdit");
        assertTrue(d.offer(0, reborn).map(a -> a.targetCandidates().contains(water.uid)).orElse(false), "EAU permis");
        normal(d, 0, mobius, m);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mobius), "1 seul Sacrifice (vaut 2)");
    }

    // ---- Mobius the Mega Monarch

    @Test void mobiusAvecUnMonstreSacrifieDetruit3EtBloqueLaReponseSiEau() {
        RealDuel d = start();
        CardInstance water = d.hand("Mobius the Mega Monarch", 0);
        normal(d, 0, water, d.monster("Beaver Warrior", 0), d.monster("Silver Fang", 0));
        d.passAll();
        d.advanceTo(5, Phase.MAIN1);
        emptyHand(d, 0);
        CardInstance a = d.setCard("Mirror Force", 1), b = d.setCard("Raigeki Break", 1);
        CardInstance m = d.hand("Mobius the Mega Monarch", 0);
        normal(d, 0, m, water);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m), "1 monstre Invoqué par Sacrifice");
        fire(d, m, a, b);
        assertFalse(d.canUse(1, b), "carte ciblée : pas de réponse (EAU sacrifiée)");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test void mobiusSansEauLaisseRepondre() {
        RealDuel d = start();
        CardInstance t1 = d.monster("Beaver Warrior", 0), t2 = d.monster("Silver Fang", 0);
        CardInstance trap = d.setCard("Jar of Greed", 1);
        CardInstance m = d.hand("Mobius the Mega Monarch", 0);
        normal(d, 0, m, t1, t2);
        fire(d, m, trap);
        d.windowFor(1);
        assertTrue(d.canUse(1, trap));
    }

    // ---- Stand-Off

    @Test void standOffAnnuleEtProtegeTantQuIlsRestentEnAttaque() {
        RealDuel d = start();
        CardInstance mine = d.monster("Exiled Force", 0), theirs = d.monster("Skilled Dark Magician", 1);
        CardInstance card = d.hand("Stand-Off", 0);
        d.activate(0, card, mine, theirs);
        d.settle();
        assertFalse(d.canUse(0, mine), "effets annulés");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "insensible");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        int atk = d.atk(mine);
        d.activate(0, d.hand("Sogen", 0));
        d.settle();
        assertEquals(atk, d.atk(mine), "insensible au Terrain posé ensuite");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, theirs.uid)).accepted(), "n'attaque pas");
    }

    // ---- Alpacaribou

    @Test void alpacaribouProtegeSelonSaPosition() {
        RealDuel d = start();
        CardInstance a = d.monster("Alpacaribou, Mystical Beast of the Forest", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance plant = d.monster("Naturia Cherries", 0, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant), "protégée contre la destruction");
        assertEquals(ZoneType.GRAVEYARD, zone(d, a), "pas lui-même (Bête)");
    }

    @Test void alpacaribouEnAttaqueProtegeAuCombat() {
        RealDuel d = start();
        d.monster("Alpacaribou, Mystical Beast of the Forest", 0);
        CardInstance plant = d.monster("Naturia Cherries", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, plant);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant));
    }

    // ---- Xyz Shift

    @Test void xyzShiftRemplaceEtEnvoieEnEndPhase() {
        RealDuel d = start();
        CardInstance base = xyzOn(d, "Number 39: Utopia", 0, 1);
        CardInstance other = extra(d, "Heroic Champion - Excalibur", 0);
        CardInstance shift = d.hand("Xyz Shift", 0);
        d.activate(0, shift);
        select(d, base);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        assertEquals(1, now(d, other).overlayUnits().size(), "Xyz Shift attachée");
        assertFalse(d.canUse(0, d.hand("Xyz Shift", 0)), "une par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    // ---- Oath of Companionship

    @Test void sermentPrendLeControleDUnMonstreDeLExtraDeck() {
        RealDuel d = start();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance x = extra(d, "Number 39: Utopia", 1);
        CardInstance m1 = d.monster("Mystical Elf", 1), m2 = d.monster("Neo the Magic Swordsman", 1);
        CardInstance oath = d.setCard("Oath of Companionship", 0);
        procedure(d, 1, x, m1, m2);
        d.passAll();
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, oath, x);
        d.settle();
        assertEquals(0, now(d, x).controller());
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(1, now(d, x).controller());
    }

    // ---- Queen Angel of Roses

    @Test void reineAngeliqueUnePlanteSuffitEtDetruitLePlusFaible() {
        RealDuel d = start();
        CardInstance plant = d.monster("Naturia Cherries", 0);
        CardInstance q = d.hand("Queen Angel of Roses", 0);
        CardInstance weak = d.monster("Man-Eater Bug", 1);
        normal(d, 0, q, plant);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, q));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, q));
    }

    // ---- Powered Inzektron

    @Test void inzektronInvoqueSynchroEstProtege() {
        RealDuel d = start();
        CardInstance tuner = d.monster("Junk Synchron", 0);
        CardInstance other = d.monster("Silver Fang", 0);
        CardInstance inz = extra(d, "Powered Inzektron", 0);
        d.synchro(0, inz, tuner, other);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, inz));
        int lp = d.lp(0);
        d.activate(0, d.hand("Tremendous Fire", 0));
        d.settle();
        assertEquals(lp, d.lp(0), "aucun dommage ce tour");
    }

    // ---- Kalantosa

    @Test void kalantosaInvoqueParUneBeteDetruit() {
        RealDuel d = start();
        CardInstance rat = d.monster("Giant Rat", 0);
        CardInstance k = d.deck("Kalantosa, Mystical Beast of the Forest", 0);
        CardInstance target = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, rat, target);
        fire(d, rat);
        d.passAll();
        select(d, k);
        d.passAll();
        fire(d, k, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
    }

    @Test void kalantosaParUneMagieNeFaitRien() {
        RealDuel d = start();
        CardInstance k = d.grave("Kalantosa, Mystical Beast of the Forest", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, d.hand("Monster Reborn", 0), k);
        d.settle();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    // ---- Black Brachios

    @Test void brachiosMetEnDefense() {
        RealDuel d = start();
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance b = d.hand("Black Brachios", 0);
        normal(d, 0, b);
        fire(d, b, foe);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, foe).position());
    }

    // ---- Shadow Feeler

    @Test void antenneRevientApresUneAttaqueDirecte() {
        RealDuel d = start();
        CardInstance feeler = d.grave("Gimmick Puppet Shadow Feeler", 0);
        CardInstance foe = d.monster("Silver Fang", 1);
        d.advanceTo(4, Phase.MAIN1);
        int lp = d.lp(0);
        attack(d, foe, null);
        fire(d, feeler);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, feeler));
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, feeler).position());
        assertEquals(lp - 1200 - 1000, d.lp(0));
    }

    @Test void antenneBannieQuandElleQuitteUnXyz() {
        RealDuel d = start();
        CardInstance x = d.monster("Gachi Gachi Gantetsu", 0);
        CardInstance feeler = d.grave("Gimmick Puppet Shadow Feeler", 0);
        d.e.state().moveCard(feeler, ZoneType.OVERLAY, 0, x.uid);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, feeler));
    }

    // ---- Mavelus

    @Test void mavelusSInvoqueAvecSesMateriels() {
        RealDuel d = start();
        CardInstance a = d.hand("Tyhone", 0), b = d.hand("Wings of Wicked Flame", 0);
        CardInstance fusion = extra(d, "Mavelus", 0);
        d.activate(0, d.hand("Polymerization", 0));
        d.passAll();
        select(d, fusion);
        select(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
    }
}
