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

/** LTGY lot F : un test de comportement au moins par carte. */
class LtgyFTest {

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

    /** Passe les fenêtres et répond : positions en Attaque, sinon la carte attendue parmi {@code picks}. */
    private static void run(RealDuel d, CardInstance... picks) {
        var wanted = new java.util.ArrayList<>(java.util.Arrays.stream(picks).map(x -> x.uid).toList());
        for (int i = 0; i < 30; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.SelectCards q) {
                var chosen = q.promptKey().equals("ygocraft.select.position") ? List.of(q.candidates().getFirst())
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

    // ---- Spellbook

    @Test void wheelRemetLesBannisApresInvocationParUnMagicien() {
        RealDuel d = start();
        CardInstance temperance = d.monster("Temperance of Prophecy", 0);
        CardInstance wheel = d.deck("Wheel of Prophecy", 0);
        CardInstance secrets = d.banished("Spellbook of Secrets", 0);
        CardInstance power = d.banished("Spellbook of Power", 0);
        d.deck("Spellbook of Life", 0);
        d.activate(0, d.hand("Spellbook of Power", 0), temperance);
        d.settle();
        d.activate(0, temperance);
        fire(d, wheel, secrets);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wheel));
        assertEquals(1, count(d, 0, ZoneType.DECK, "Spellbook of Secrets"), "cible mélangée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, power), "l'autre banni revient au Cimetière");
    }

    @Test void wheelNeSeDeclenchePasAutrement() {
        RealDuel d = start();
        CardInstance wheel = d.grave("Wheel of Prophecy", 0);
        d.banished("Spellbook of Power", 0);
        d.activate(0, d.hand("Monster Reborn", 0), wheel);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wheel));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "Invoquée par une Magie : rien");
    }

    @Test void jugementAjouteAutantQueDeMagiesEtInvoque() {
        RealDuel d = start();
        CardInstance judgment = d.hand("Spellbook of Judgment", 0);
        CardInstance second = d.hand("Spellbook of Judgment", 0);
        CardInstance pot1 = d.hand("Pot of Greed", 0);
        CardInstance pot2 = d.hand("Pot of Greed", 0);
        for (int i = 0; i < 5; i++) d.deck("Beaver Warrior", 0);
        CardInstance secrets = d.deck("Spellbook of Secrets", 0);
        CardInstance power = d.deck("Spellbook of Power", 0);
        d.deck("Spellbook of Life", 0);
        CardInstance caster = d.deck("Spellbook Magician of Prophecy", 0);
        d.activate(0, judgment);
        d.settle();
        assertFalse(d.canUse(0, second), "une seule activation par tour");
        d.activate(0, pot1);
        d.settle();
        d.activate(0, pot2);
        d.settle();
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.SelectCards); i++)
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase()); else d.settleOneForTest();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(2, q.max(), "2 Magies activées après la résolution (Judgment non comptée)");
        d.ok(0, new Action.Select(List.of(secrets.uid, power.uid)));
        var sp = (PendingDecision.SelectCards) d.decision();
        assertEquals(0, sp.min(), "« you can »");
        assertTrue(sp.candidates().contains(caster.uid), "Magicien de Niveau 2 ou moins");
        d.ok(0, new Action.Select(List.of(caster.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, secrets));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, caster));
    }

    @Test void miraclesInvoqueLeXyzEtAttache() {
        RealDuel d = start();
        CardInstance norito = d.grave("Norito the Moral Leader", 0);
        norito.markProperlySummoned();
        CardInstance secrets = d.banished("Spellbook of Secrets", 0);
        CardInstance power = d.banished("Spellbook of Power", 0);
        CardInstance miracles = d.hand("Spellbook of Miracles", 0);
        assertFalse(d.offer(0, miracles).orElseThrow().minTargets() < 2);
        d.activate(0, miracles, norito, secrets, power);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, norito));
        assertEquals(2, now(d, norito).overlayUnits().size());
        assertFalse(d.canUse(0, d.hand("Spellbook of Miracles", 0)), "une fois par tour");
    }

    // ---- Madolche

    @Test void hootcakeBanniEtInvoqueDuDeck() {
        RealDuel d = start();
        CardInstance cake = d.monster("Madolche Hootcake", 0);
        CardInstance dead = d.grave("Beaver Warrior", 0);
        d.deck("Madolche Hootcake", 0);
        CardInstance messe = d.deck("Madolche Messengelato", 0);
        d.activate(0, cake, dead);
        run(d, messe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dead));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, messe));
        d.grave("Beaver Warrior", 0);
        assertFalse(d.canUse(0, cake), "une fois par tour");
    }

    @Test void hootcakeDetruiteParLAdversaireRetourneAuDeck() {
        RealDuel d = start();
        CardInstance cake = d.monster("Madolche Hootcake", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, cake, skull);
        d.settle();
        assertEquals(1, count(d, 0, ZoneType.DECK, "Madolche Hootcake"));
    }

    @Test void nightsAnnuleEtMelangeUneCarteDeLaMain() {
        RealDuel d = start();
        d.monster("Madolche Puddingcess", 0);
        CardInstance nights = d.setCard("Madolche Nights", 0);
        CardInstance imps = xyzWith(d, "King of the Feral Imps", 1, "Beaver Warrior", "Beaver Warrior");
        d.deck("Sinister Serpent", 1);
        CardInstance theirs = d.hand("Beaver Warrior", 1);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        emptyHand(d, 1);
        theirs = d.hand("Beaver Warrior", 1);
        d.activate(1, imps);
        d.untilOffered(0, nights);
        d.activate(0, nights);
        d.settle();
        assertEquals(0, count(d, 1, ZoneType.HAND, "Beaver Warrior"), "carte aléatoire mélangée");
        assertEquals(0, count(d, 1, ZoneType.HAND, "Sinister Serpent"), "activation annulée : pas de recherche");
    }

    @Test void nightsImpossibleAvecUnMonstreAuCimetiere() {
        RealDuel d = start();
        CardInstance nights = d.setCard("Madolche Nights", 0);
        d.grave("Beaver Warrior", 0);
        CardInstance imps = xyzWith(d, "King of the Feral Imps", 1, "Beaver Warrior", "Beaver Warrior");
        d.deck("Sinister Serpent", 1);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, imps);
        d.assertNeverOffered(0, nights);
    }

    // ---- Noble Knights

    @Test void gwalchavadRecupereEtDetruitUneArme() {
        RealDuel d = start();
        CardInstance knight = d.monster("Noble Knight Gwalchavad", 0);
        CardInstance dead = d.grave("Noble Knight Medraut", 0);
        assertFalse(d.canUse(0, knight), "Monstre Normal sans arme");
        CardInstance arm = d.equip("Noble Arms of Destiny", 0, knight);
        d.activate(0, knight, dead);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, dead));
        assertEquals(ZoneType.GRAVEYARD, zone(d, arm));
    }

    @Test void destinyProtegeUneFoisEtRevient() {
        RealDuel d = start();
        CardInstance knight = d.monster("Noble Knight Medraut", 0);
        CardInstance arm = d.hand("Noble Arms of Destiny", 0);
        d.activate(0, arm, knight);
        d.settle();
        CardInstance second = d.hand("Noble Arms of Destiny", 0);
        assertFalse(d.canUse(0, second), "1 seule contrôlée");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight), "détruit la 1re fois : protégé");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight));
    }

    @Test void destinyDetruiteSEquipeAUnChevalier() {
        RealDuel d = start();
        CardInstance knight = d.monster("Noble Knight Medraut", 0);
        CardInstance other = d.monster("Noble Knight Gwalchavad", 0);
        CardInstance arm = d.equip("Noble Arms of Destiny", 0, knight);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), arm);
        d.passAll();
        fire(d, arm, other);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, arm));
        assertEquals(other.uid, now(d, arm).equippedToUid());
    }

    // ---- High Tide

    @Test void highTideEauPuisFeu() {
        RealDuel d = start();
        CardInstance tide = d.setCard("High Tide on Fire Island", 0);
        d.monster("Ryu-Ran", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance card = d.hand("Beaver Warrior", 0);
        d.untilOffered(0, tide);
        d.activate(0, tide);
        d.passAll();
        pick(d, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, card), "défausse");
    }

    // ---- Xyz

    @Test void angeneralRedresseEtInflige() {
        RealDuel d = start();
        CardInstance djinn = extra(d, "CXyz Mechquipped Djinn Angeneral", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance a = d.monster("Beaver Warrior", 0);
        CardInstance b = d.monster("Beaver Warrior", 0);
        CardInstance eng = d.monster("Beaver Warrior", 0);
        d.ok(0, SynchroTest.summonOf(djinn, a, b, eng));
        // « Mechquipped Angineer » ne devient un Matériel que par un autre effet : on l'attache ici
        d.e.state().moveCard(d.e.state().createCard(RealDuel.card("Mechquipped Angineer"), 0, ZoneType.HAND), ZoneType.OVERLAY, 0, djinn.uid);
        fire(d, djinn, wall);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, wall).position());
        int lp = d.lp(1);
        attack(d, djinn, wall);
        fire(d, djinn);
        d.settle();
        assertEquals(lp - (2600 - 1200) - 1000, d.lp(1));
    }

    @Test void noritoAnnuleUneMagie() {
        RealDuel d = start();
        CardInstance norito = xyzWith(d, "Norito the Moral Leader", 0, "Beaver Warrior");
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        d.untilOffered(0, norito);
        d.activate(0, norito);
        int hand = d.handSize(1);
        d.settle();
        assertEquals(hand, d.handSize(1), "pas de pioche");
        assertEquals(0, now(d, norito).overlayUnits().size());
    }

    @Test void noritoSInvoqueAvecDeuxMagiciensNiveau6() {
        RealDuel d = start();
        CardInstance x = extra(d, "Norito the Moral Leader", 0);
        CardInstance a = d.monster("Dark Magician Girl", 0);
        CardInstance b = d.monster("Chaos Sorcerer", 0);
        d.ok(0, SynchroTest.summonOf(x, a, b));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
    }

    @Test void papilloperativeGagne300ParMateriel() {
        RealDuel d = start();
        CardInstance butterfly = xyzWith(d, "Night Papilloperative", 0, "Beaver Warrior", "Beaver Warrior");
        xyzWith(d, "King of the Feral Imps", 1, "Beaver Warrior", "Beaver Warrior");
        d.activate(0, butterfly);
        d.settle();
        assertEquals(2600 + 300 * 3, d.atk(butterfly));
        assertFalse(d.canUse(0, butterfly));
    }

    @Test void impsChercheUnReptile() {
        RealDuel d = start();
        CardInstance imps = xyzWith(d, "King of the Feral Imps", 0, "Beaver Warrior", "Beaver Warrior");
        assertFalse(d.canUse(0, imps), "pas de Reptile dans le Deck");
    }

    @Test void impsAjouteLeReptile() {
        RealDuel d = start();
        CardInstance imps = xyzWith(d, "King of the Feral Imps", 0, "Beaver Warrior");
        CardInstance snake = d.deck("Sinister Serpent", 0);
        d.deck("Armored Lizard", 0);
        d.activate(0, imps);
        d.passThenPick(now(d, imps).overlayUnits().getFirst(), snake);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, snake));
    }

    @Test void heraldryAnnuleUnEffetXyzADetachement() {
        RealDuel d = start();
        CardInstance record = d.setCard("Heraldry Record", 0);
        CardInstance imps = xyzWith(d, "King of the Feral Imps", 1, "Beaver Warrior", "Beaver Warrior");
        d.deck("Sinister Serpent", 1);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, imps);
        d.untilOffered(0, record);
        d.activate(0, record);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, imps));
        assertEquals(0, count(d, 1, ZoneType.HAND, "Sinister Serpent"));
    }

    @Test void heraldryInutileSansDetachement() {
        RealDuel d = start();
        CardInstance record = d.setCard("Heraldry Record", 0);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        CardInstance djinn = extra(d, "CXyz Mechquipped Djinn Angeneral", 1);
        CardInstance wall = d.monster("Beaver Warrior", 0, BattlePosition.FACE_UP_DEFENSE);
        d.ok(1, SynchroTest.summonOf(djinn, d.monster("Beaver Warrior", 1), d.monster("Beaver Warrior", 1), d.monster("Beaver Warrior", 1)));
        fire(d, djinn, wall);
        d.assertNeverOffered(0, record);
        assertEquals(1, d.events(com.ygocraft.engine.event.DuelEvent.ChainLinkAdded.class).size(), "l'effet du Xyz a bien été activé");
    }

    // ---- Monstres

    @Test void bachibachiDonneLePercement() {
        RealDuel d = start();
        CardInstance x = extra(d, "Leviair the Sea Dragon", 0);
        CardInstance bachi = d.monster("Bachibachibachi", 0);
        CardInstance wall = d.monster("Kuriboh", 1, BattlePosition.FACE_UP_DEFENSE);
        d.ok(0, SynchroTest.summonOf(x, bachi, d.monster("Sangan", 0)));
        d.settle();
        int lp = d.lp(1);
        attack(d, x, wall);
        d.settle();
        assertEquals(lp - (1800 - 200), d.lp(1));
    }

    @Test void gigasRevientQuandUnGogogoEstInvoqueSpecialement() {
        RealDuel d = start();
        CardInstance gigas = d.grave("Gogogo Gigas", 0);
        CardInstance golem = d.grave("Gogogo Golem", 0);
        d.activate(0, d.hand("Monster Reborn", 0), golem);
        d.passAll();
        fire(d, gigas);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gigas));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, gigas).position());
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test void jewelsEnvoieUnAutreAttribut() {
        RealDuel d = start();
        field(d, "Jewels of the Valiant", 0);
        CardInstance dead = d.grave("Beaver Warrior", 0);
        CardInstance cake = d.monster("Madolche Hootcake", 0);
        d.deck("Madolche Messengelato", 0);
        CardInstance wind = d.deck("Harpie Lady", 0);
        d.deck("Giant Red Seasnake", 0);
        d.activate(0, cake, dead);
        fire(d, d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> c.data.name().equals("Jewels of the Valiant")).getFirst());
        run(d, wind);
        assertEquals(ZoneType.GRAVEYARD, zone(d, wind));
    }

    @Test void zombowwowGagneEtInvoqueUnNiveau1() {
        RealDuel d = start();
        CardInstance z = d.monster("Zombowwow", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance kuri = d.deck("Sangan", 0);
        CardInstance small = d.deck("Battle Fader", 0);
        attack(d, z, foe);
        assertEquals(1500, d.atk(z));
        d.passAll();
        fire(d, z);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        assertEquals(1, count(d, 0, ZoneType.DECK, "Sangan"));
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, small), "détruit à votre prochaine End Phase (ce tour-ci)");
    }

    @Test void gramInvoqueUnBlackwingAnnule() {
        RealDuel d = start();
        CardInstance gram = extra(d, "Blackwing - Gram the Shining Star", 0);
        CardInstance tuner = d.monster("Blackwing - Gale the Whirlwind", 0);
        CardInstance hand = d.hand("Blackwing - Blizzard the Far North", 0);
        CardInstance small = d.hand("Blackwing - Shura the Blue Flame", 0);
        d.ok(0, SynchroTest.summonOf(gram, tuner, d.monster("Ojama Yellow", 0)));
        fire(d, gram);
        run(d, small);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        assertEquals(ZoneType.HAND, zone(d, hand), "Syntoniseur exclu");
    }

    @Test void mimimicSInvoqueUneFoisParTour() {
        RealDuel d = start();
        CardInstance a = d.hand("Mimimic", 0);
        CardInstance b = d.hand("Mimimic", 0);
        assertFalse(tryProcedure(d, 0, a), "sans monstre adverse");
        d.monster("Summoned Skull", 1);
        assertFalse(tryProcedure(d, 0, a), "sans Niveau 3");
        d.monster("Sangan", 0);
        procedure(d, 0, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertFalse(tryProcedure(d, 0, b), "une fois par tour");
    }

    @Test void sonicWarriorRenforceLesPetits() {
        RealDuel d = start();
        CardInstance sonic = d.hand("Sonic Warrior", 0);
        CardInstance small = d.monster("Kuriboh", 0);
        CardInstance big = d.monster("Beaver Warrior", 0);
        CardInstance ball = d.hand("Foolish Burial", 0);
        CardInstance inDeck = d.deck("Sonic Warrior", 0);
        d.activate(0, ball);
        d.passThenPick(inDeck);
        d.settle();
        assertEquals(800, d.atk(small));
        assertEquals(1200, d.atk(big));
    }

    // ---- cas limites

    @Test void highTideRamenesLesDefaussesDUnEffetDeMonstreSeulement() {
        RealDuel d = start();
        CardInstance tide = d.setCard("High Tide on Fire Island", 0);
        CardInstance mega = d.hand("Mermail Abyssmegalo", 0);
        CardInstance a = d.hand("Atlantean Heavy Infantry", 0);
        CardInstance b = d.hand("Atlantean Dragoons", 0);
        CardInstance old = d.grave("Atlantean Heavy Infantry", 0);
        d.activate(0, mega);
        d.settle();
        CardInstance foe = d.monster("Summoned Skull", 1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        d.untilOffered(0, tide);
        d.activate(0, tide);
        run(d, a);                                        // les 2 Invoquées sans choix, puis 1 de mes monstres détruit
        assertEquals(ZoneType.GRAVEYARD, zone(d, old), "celle envoyée autrement reste");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "pas de FEU : pas de 2e partie");
    }

    @Test void highTideImpossibleSansEffetUtile() {
        RealDuel d = start();
        CardInstance tide = d.setCard("High Tide on Fire Island", 0);
        d.monster("Mermail Abyssteus", 0);
        assertFalse(d.canUse(0, tide), "EAU sans rien à ramener");
    }

    @Test void jugementNeComptePasUneMagieAnnulee() {
        RealDuel d = start();
        CardInstance judgment = d.hand("Spellbook of Judgment", 0);
        d.deck("Spellbook of Secrets", 0);
        d.activate(0, judgment);
        d.settle();
        CardInstance norito = xyzWith(d, "Norito the Moral Leader", 1, "Beaver Warrior");
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.untilOffered(1, norito);
        d.activate(1, norito);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, count(d, 0, ZoneType.DECK, "Spellbook of Secrets"), "Magie annulée : 0, rien à ajouter");
    }

    @Test void gigasIndisponibleApresLaBattlePhase() {
        RealDuel d = start();
        CardInstance gigas = d.grave("Gogogo Gigas", 0);
        CardInstance golem = d.grave("Gogogo Golem", 0);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.activate(0, d.hand("Monster Reborn", 0), golem);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gigas));
    }

    @Test void jewelsRienSiDeuxCartesBannies() {
        RealDuel d = start();
        field(d, "Jewels of the Valiant", 0);
        CardInstance a = d.grave("Beaver Warrior", 0);
        d.grave("Beaver Warrior", 0);
        d.deck("Harpie Lady", 0);
        CardInstance soul = d.hand("Soul Release", 0);
        d.activate(0, soul, a, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Beaver Warrior")).get(1));
        d.settle();
        assertEquals(1, count(d, 0, ZoneType.DECK, "Harpie Lady"));
    }

    @Test void angeneralSansAngineerNInfligeRien() {
        RealDuel d = start();
        CardInstance djinn = xyzWith(d, "CXyz Mechquipped Djinn Angeneral", 0, "Beaver Warrior");
        int lp = d.lp(1);
        attack(d, djinn, null);
        d.settle();
        assertEquals(lp - 2600, d.lp(1));
        assertEquals(1, now(d, djinn).overlayUnits().size());
    }

    @Test void noritoIgnoreUnEffetDeCarteDejaPosee() {
        RealDuel d = start();
        CardInstance norito = xyzWith(d, "Norito the Moral Leader", 0, "Beaver Warrior");
        CardInstance imps = xyzWith(d, "King of the Feral Imps", 1, "Beaver Warrior", "Beaver Warrior");
        d.deck("Sinister Serpent", 1);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, imps);
        d.assertNeverOffered(0, norito);
    }

    @Test void destinyProtegeAussiAuCombat() {
        RealDuel d = start();
        CardInstance knight = d.monster("Noble Knight Medraut", 0);
        d.equip("Noble Arms of Destiny", 0, knight);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, knight, skull);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
    }

    @Test void bachibachiSurLeTerrainNePercePas() {
        RealDuel d = start();
        CardInstance bachi = d.monster("Bachibachibachi", 0);
        CardInstance wall = d.monster("Kuriboh", 1, BattlePosition.FACE_UP_DEFENSE);
        int lp = d.lp(1);
        attack(d, bachi, wall);
        d.settle();
        assertEquals(lp, d.lp(1));
    }
}

