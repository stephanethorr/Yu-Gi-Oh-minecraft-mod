package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** BOSH lot B : Monarques (SR01), Atlante, Follow Wing, Doriado, Providence… */
class BoshBTest {
    static final String EHTHER = "Ehther the Heavenly Monarch", EREBUS = "Erebus the Underworld Monarch", EIDOS = "Eidos the Underworld Squire",
            EDEA = "Edea the Heavenly Squire", LUCIUS = "Lucius the Shadow Vassal", MITHRA = "Mithra the Thunder Vassal",
            LANDROBE = "Landrobe the Rock Vassal", BERLINETH = "Berlineth the Firestorm Vassal", GARUM = "Garum the Storm Vassal",
            PANTHEISM = "Pantheism of the Monarchs", DOMAIN = "Domain of the True Monarchs", PRIME = "The Prime Monarch",
            TENACITY = "Tenacity of the Monarchs", STORM = "The Monarchs Stormforth", NEPTA = "Neptabyss, the Atlantean Prince",
            DRAGOONS = "Atlantean Dragoons", PULSE = "Dragonpulse Magician", WING = "Follow Wing", DORIADO = "Dark Doriado",
            RENEWAL = "Dark Renewal", PROVIDENCE = "Ultimate Providence", BOOBY = "Booby Trap E", RELEVEL = "Hi-Speed Re-Level",
            BEAVER = "Beaver Warrior", SKULL = "Summoned Skull";

    static RealDuel main() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    static PlayerState p(RealDuel d, int i) { return d.e.state().player(i); }

    static boolean offered(RealDuel d, int p, CardInstance c, String key) { return d.offer(p, c, key).isPresent(); }

    /** Un Summoned Skull Invoqué par Sacrifice au tour 1 ; renvoie le duel au tour 3. */
    static CardInstance tributeSkull(RealDuel d) {
        CardInstance skull = d.hand(SKULL, 0), food = d.monster(BEAVER, 0);
        normal(d, 0, skull, food);
        resolveAll(d);
        d.advanceTo(3, Phase.MAIN1);
        return skull;
    }

    static boolean onMonster(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.MONSTER_ZONE; }

    static CardInstance named(RealDuel d, int p, String name) {
        return p(d, p).monsters().stream().filter(c -> c.data.name().equals(name)).findFirst().orElse(null);
    }

    // ------------------------------------------------------------------ Ehther, Erebus

    @Test
    void ehtherNeedsOneTributeSummonedThenSendsTwoMonarchsAndSummonsFromDeck() {
        RealDuel d = main();
        CardInstance plain = d.monster(BEAVER, 0), ehther = d.hand(EHTHER, 0);
        assertFalse(d.submit(0, new Action.NormalSummon(ehther.uid, List.of(plain.uid))).accepted(), "1 monstre ordinaire ne suffit pas");
        CardInstance skull = tributeSkull(d);
        CardInstance a = d.deck(TENACITY, 0), b = d.hand(PANTHEISM, 0), caius = d.deck("Caius the Shadow Monarch", 0);
        normal(d, 0, ehther, skull);
        fire(d, ehther);
        resolveAll(d, a, b, caius);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertTrue(onMonster(d, caius));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, caius), "retourne en main à l'End Phase");
    }

    @Test
    void ehtherHandEffectTributeSummonsDuringTheOpponentsMainPhase() {
        RealDuel d = main();
        CardInstance skull = tributeSkull(d), ehther = d.hand(EHTHER, 0);
        d.deck(BEAVER, 0);
        d.grave(PANTHEISM, 0);
        assertFalse(offered(d, 0, ehther, "ehther_call"), "pas pendant mon tour");
        d.advanceTo(4, Phase.MAIN1);
        normal(d, 1, d.hand(BEAVER, 1));
        d.activate(0, ehther, "ehther_call");
        resolveAll(d, skull);
        assertTrue(onMonster(d, ehther), "Invoqué par Sacrifice : " + zone(d, ehther));
    }

    @Test
    void erebusShufflesAnOpponentCardAndRecoversFromTheGraveyard() {
        RealDuel d = main();
        CardInstance skull = tributeSkull(d), erebus = d.hand(EREBUS, 0), a = d.deck(TENACITY, 0), b = d.deck(PANTHEISM, 0);
        CardInstance foe = d.monster(BEAVER, 1);
        emptyHand(d, 1);
        normal(d, 0, erebus, skull);
        fire(d, erebus);
        resolveAll(d, a, b, foe);
        assertTrue(p(d, 1).monsters().isEmpty(), "mélangée dans le Deck");
        d.e.state().moveCard(now(d, erebus), ZoneType.GRAVEYARD, 0, -1);
        CardInstance cost = d.hand(TENACITY, 0);
        assertTrue(offered(d, 0, now(d, erebus), "grave_erebus"));
        d.activate(0, now(d, erebus), "grave_erebus", now(d, erebus));
        resolveAll(d, cost);
        assertEquals(ZoneType.HAND, zone(d, erebus), "il peut se cibler lui-même");
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    // ------------------------------------------------------------------ Écuyers

    @Test
    void eidosGivesAnExtraTributeSummonAndRevivesFromTheGraveyard() {
        RealDuel d = main();
        CardInstance eidos = d.hand(EIDOS, 0);
        normal(d, 0, eidos);
        resolveAll(d);
        CardInstance skull = d.hand(SKULL, 0);
        assertTrue(d.submit(0, new Action.NormalSummon(skull.uid, List.of(eidos.uid))).accepted(), "Sacrifice en plus");
        resolveAll(d);
        CardInstance edea = d.grave(EDEA, 0), self = d.grave(EIDOS, 0), self2 = d.grave(EIDOS, 0);
        assertTrue(offered(d, 0, self, "grave_eidos"));
        d.activate(0, self, "grave_eidos", edea);
        resolveAll(d);
        assertEquals(ZoneType.BANISHED, zone(d, self));
        assertTrue(onMonster(d, edea));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, edea).position());
        assertFalse(offered(d, 0, self2, "grave_eidos"), "une fois par tour");
        assertTrue(blocked(d, extra(d, "Flame Swordsman", 0), 0), "pas d'Extra Deck pour le reste du tour");
    }

    @Test
    void edeaSummonsAnotherSquireAndRecoversABanishedMonarch() {
        RealDuel d = main();
        CardInstance edea = d.hand(EDEA, 0), eidos = d.deck(EIDOS, 0), other = d.deck(EDEA, 0);
        normal(d, 0, edea);
        fire(d, edea);
        resolveAll(d, other, eidos);
        assertTrue(onMonster(d, eidos), "Eidos, pas un autre Edea");
        assertEquals(ZoneType.DECK, zone(d, other));
        CardInstance gone = d.banished(TENACITY, 0);
        assertTrue(blocked(d, extra(d, "Flame Swordsman", 0), 0), "Extra Deck interdit après l'Invocation");
        CardInstance dark = d.hand("Dark Hole", 0);
        d.activate(0, dark);
        d.passAll();
        fire(d, edea, gone);
        resolveAll(d);
        assertEquals(ZoneType.HAND, zone(d, gone));
    }

    // ------------------------------------------------------------------ Vassaux

    @Test
    void luciusSummonsItselfAndLooksAtSetCardsWhenTributed() {
        RealDuel d = main();
        CardInstance lucius = d.hand(LUCIUS, 0);
        assertFalse(offered(d, 0, lucius, "lucius_rise"), "aucun Niveau 5+ au Cimetière");
        CardInstance big = d.grave(SKULL, 0);
        d.activate(0, lucius, "lucius_rise");
        resolveAll(d, big);
        assertTrue(onMonster(d, lucius));
        assertEquals(ZoneType.BANISHED, zone(d, big));
        CardInstance set = d.setCard("Mirror Force", 1), skull = d.hand(SKULL, 0);
        normal(d, 0, skull, lucius);
        d.toTrigger(lucius);
        fire(d, lucius);
        d.passAll();
        assertFalse(offered(d, 1, set, "activate"), "aucune réponse possible à Lucius");
        assertTrue(d.decision() instanceof PendingDecision.SelectCards s && s.player() == 0 && s.candidates().contains(set.uid),
                "la carte Posée adverse est montrée");
        resolveAll(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, set));
    }

    @Test
    void mithraGivesTheOpponentATokenThenAnExtraTributeSummon() {
        RealDuel d = main();
        CardInstance mithra = d.hand(MITHRA, 0);
        d.activate(0, mithra, "mithra_rise");
        resolveAll(d);
        assertTrue(onMonster(d, mithra));
        CardInstance token = named(d, 1, "Vassal Token");
        assertNotNull(token);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, token.position());
        normal(d, 0, d.hand(BEAVER, 0));
        resolveAll(d);
        CardInstance skull = d.hand(SKULL, 0);
        assertFalse(d.submit(0, new Action.NormalSummon(skull.uid, List.of(mithra.uid))).accepted(), "déjà Invoqué Normalement");
        assertTrue(blocked(d, extra(d, "Flame Swordsman", 0), 0));
    }

    @Test
    void mithraTributedGivesAnExtraTributeSummon() {
        RealDuel d = main();
        CardInstance mithra = d.monster(MITHRA, 0), food = d.monster(BEAVER, 0);
        CardInstance first = d.hand(SKULL, 0), second = d.hand(SKULL, 0);
        normal(d, 0, first, mithra);
        fire(d, mithra);
        resolveAll(d);
        normal(d, 0, second, food);
        resolveAll(d);
        assertTrue(onMonster(d, second), "2e Invocation par Sacrifice du tour");
    }

    @Test
    void landrobeFlipsAnOpponentMonsterAndRecoversWhenTributed() {
        RealDuel d = main();
        CardInstance land = d.hand(LANDROBE, 0), foe = d.monster(BEAVER, 1);
        d.activate(0, land, "landrobe_rise", foe);
        resolveAll(d);
        assertTrue(onMonster(d, land));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, foe).position());
        CardInstance lucius = d.grave(LUCIUS, 0), skull = d.hand(SKULL, 0);
        d.grave(LANDROBE, 0);
        normal(d, 0, skull, land);
        fire(d, land, lucius);
        resolveAll(d);
        assertEquals(ZoneType.HAND, zone(d, lucius));
    }

    @Test
    void berlinethDiscardsToComeAndBanishesFromHandUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance fire = d.hand(BERLINETH, 0);
        assertFalse(offered(d, 0, fire, "berlineth_rise"), "rien à défausser");
        CardInstance junk = d.hand(BEAVER, 0), theirs = d.hand(SKULL, 1);
        d.activate(0, fire, "berlineth_rise");
        resolveAll(d, junk);
        assertTrue(onMonster(d, fire));
        normal(d, 0, d.hand(SKULL, 0), fire);
        fire(d, fire);
        resolveAll(d, theirs);
        assertEquals(ZoneType.BANISHED, zone(d, theirs));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, theirs), "revient à l'End Phase");
    }

    @Test
    void garumReturnsATributeSummonedMonsterAndSearchesWhenTributed() {
        RealDuel d = main();
        CardInstance garum = d.hand(GARUM, 0), plain = d.monster(BEAVER, 0);
        assertFalse(offered(d, 0, garum, "garum_rise"), "aucun monstre Invoqué par Sacrifice : " + plain);
        CardInstance skull = tributeSkull(d);
        d.activate(0, garum, "garum_rise");
        resolveAll(d, skull);
        assertEquals(ZoneType.HAND, zone(d, skull));
        assertTrue(onMonster(d, garum));
        CardInstance found = d.deck(EIDOS, 0), self = d.deck(GARUM, 0);
        normal(d, 0, skull, garum);
        fire(d, garum);
        resolveAll(d, self, found);
        assertEquals(ZoneType.HAND, zone(d, found));
        assertEquals(ZoneType.DECK, zone(d, self));
    }

    // ------------------------------------------------------------------ Magies et Pièges Monarques

    @Test
    void pantheismDrawsTwoThenRevealsThreeForTheOpponentToPick() {
        RealDuel d = main();
        CardInstance pan = d.hand(PANTHEISM, 0);
        assertFalse(offered(d, 0, pan, "activate"), "aucune Magie/Piège Monarch à envoyer");
        CardInstance fodder = d.hand(TENACITY, 0);
        int deck = p(d, 0).deck().size();
        d.activate(0, pan);
        resolveAll(d, fodder);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(deck - 2, p(d, 0).deck().size());
        CardInstance a = d.deck(TENACITY, 0), b = d.deck(PRIME, 0), c = d.deck(DOMAIN, 0);
        d.activate(0, pan, "grave_pantheism");
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        if (q.player() == 0) { d.ok(0, new Action.Select(List.of(a.uid, b.uid, c.uid))); q = (PendingDecision.SelectCards) d.decision(); }
        assertEquals(1, q.player(), "c'est l'adversaire qui choisit");
        d.ok(1, new Action.Select(List.of(b.uid)));
        resolveAll(d);
        assertEquals(ZoneType.HAND, zone(d, b));
        assertEquals(ZoneType.DECK, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, pan));
    }

    @Test
    void domainBlocksTheOpponentsExtraDeckAndBoostsAndLowersLevels() {
        RealDuel d = main();
        CardInstance domain = d.hand(DOMAIN, 0);
        d.activate(0, domain);
        resolveAll(d);
        CardInstance skull = tributeSkull(d), theirs = extra(d, "Flame Swordsman", 1);
        assertTrue(blocked(d, theirs, 1), "Extra Deck adverse interdit");
        extra(d, "Flame Swordsman", 0);
        assertFalse(blocked(d, theirs, 1), "j'ai une carte dans l'Extra Deck");
        CardInstance ehther = d.hand(EHTHER, 0);
        d.activate(0, domain, "domain_level");
        resolveAll(d, ehther);
        assertEquals(6, d.e.effectiveLevel(now(d, ehther)));
        normal(d, 0, ehther, skull);
        resolveAll(d);
        assertEquals(6, d.e.effectiveLevel(now(d, ehther)), "même après l'Invocation");
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.advanceTo(5, Phase.MAIN1);
        int lp = d.lp(1);
        attack(d, now(d, ehther), foe);
        resolveAll(d);
        assertEquals(lp - (2800 + 800 - 1900), d.lp(1), "bonus 800 au calcul des dommages");
        assertEquals(2800, d.atk(now(d, ehther)), "seulement pendant le calcul");
    }

    @Test
    void superPolymerizationMayTakeMyTributeSummonedMonsterDespiteTheDomain() {
        RealDuel d = main();
        d.activate(0, d.hand(DOMAIN, 0));
        resolveAll(d);
        CardInstance skull = tributeSkull(d), ehther = d.hand(EHTHER, 0);
        normal(d, 0, ehther, skull);
        resolveAll(d);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance shining = extra(d, "Elemental HERO The Shining", 1), hero = d.monster("Elemental HERO Avian", 1);
        assertTrue(blocked(d, shining, 1), "verrou actif");
        CardInstance poly = d.hand("Super Polymerization", 1), cost = d.hand(BEAVER, 1);
        d.activate(1, poly);
        resolveAll(d, cost, shining, hero, ehther);
        assertTrue(onMonster(d, shining), "Fusion avec mon monstre Invoqué par Sacrifice : " + zone(d, shining));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ehther));
    }

    static boolean blocked(RealDuel d, CardInstance c, int player) {
        try {
            var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod("summonBlocked", CardInstance.class, int.class);
            m.setAccessible(true);
            return (boolean) m.invoke(d.e, c, player);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @Test
    void primeMonarchRecyclesAndComesBackAsANormalMonster() {
        RealDuel d = main();
        CardInstance prime = field(d, PRIME, 0), a = d.grave(TENACITY, 0), b = d.grave(PANTHEISM, 0);
        int deck = p(d, 0).deck().size();
        d.activate(0, prime, "prime_recycle", a, b);
        resolveAll(d);
        assertTrue(p(d, 0).graveyard().isEmpty(), "les 2 cartes ont quitté le Cimetière");
        assertEquals(deck + 1, p(d, 0).deck().size(), "2 mélangées, 1 piochée");
        assertFalse(offered(d, 0, prime, "prime_recycle"), "une fois par tour");
        CardInstance self = d.grave(PRIME, 0);
        assertFalse(offered(d, 0, self, "grave_prime"), "rien d'autre à bannir");
        CardInstance fuel = d.grave(TENACITY, 0);
        d.activate(0, self, "grave_prime");
        resolveAll(d, fuel);
        assertTrue(onMonster(d, self));
        assertEquals(1000, d.atk(now(d, self)));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, self).position());
    }

    // ------------------------------------------------------------------ Autres

    @Test
    void neptabyssSearchesByMillingAndRevivesWhenSentForAWaterCost() {
        RealDuel d = main();
        CardInstance nepta = d.monster(NEPTA, 0);
        assertFalse(offered(d, 0, nepta, "nepta_call"), "Deck vide d'Atlantes");
        CardInstance milled = d.deck(DRAGOONS, 0), add = d.deck("Atlantean Heavy Infantry", 0), self = d.deck(NEPTA, 0);
        d.activate(0, nepta, "nepta_call");
        resolveAll(d, milled, add);
        assertEquals(ZoneType.GRAVEYARD, zone(d, milled));
        assertEquals(ZoneType.HAND, zone(d, add));
        assertEquals(ZoneType.DECK, zone(d, self));
        assertFalse(offered(d, 0, nepta, "nepta_call"), "une fois par tour");
    }

    @Test
    void neptabyssRevivesAnAtlanteanWhenDiscardedForAWaterEffect() {
        RealDuel d = main();
        CardInstance megalo = d.hand("Mermail Abyssmegalo", 0), nepta = d.hand(NEPTA, 0), water = d.hand("7 Colored Fish", 0);
        CardInstance dead = d.grave(DRAGOONS, 0);
        d.activate(0, megalo);
        resolveAll(d, nepta, water);
        assertTrue(onMonster(d, dead), "Atlante ramené du Cimetière : " + zone(d, dead));
    }

    @Test
    void followWingDestroysItselfWhenTheSynchroLeavesButNotAfterBeingTurnedFaceDown() {
        RealDuel d = main();
        CardInstance synchro = d.monster("Junk Warrior", 0), wing = d.setCard(WING, 0);
        d.activate(0, wing, synchro);
        resolveAll(d);
        d.activate(0, d.hand("Book of Moon", 0), synchro);
        resolveAll(d);
        CardInstance trib = d.hand(SKULL, 0);
        normal(d, 0, trib, synchro);
        resolveAll(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, wing), "face verso : lien perdu");

        CardInstance other = d.monster("Junk Warrior", 0), wing2 = d.setCard(WING, 0);
        d.activate(0, wing2, other);
        resolveAll(d);
        CardInstance brk = d.setCard("Raigeki Break", 0), pay = d.hand(BEAVER, 0);
        d.activate(0, brk, other);
        resolveAll(d, pay);
        assertEquals(ZoneType.GRAVEYARD, zone(d, wing2));
    }

    @Test
    void dragonpulseNeedsAnotherMagicianScaleAndDestroys() {
        RealDuel d = main();
        CardInstance pulse = d.hand(PULSE, 0), foe = d.monster(BEAVER, 1);
        d.ok(0, new Action.Activate(pulse.uid, com.ygocraft.engine.DuelEngine.SCALE_KEY, List.of()));
        resolveAll(d);
        assertFalse(offered(d, 0, pulse, "pend_dragonpulse"), "pas de 2e Magicien");
        CardInstance other = d.hand(PULSE, 0), fodder = d.hand("Stargazer Magician", 0);
        d.ok(0, new Action.Activate(other.uid, com.ygocraft.engine.DuelEngine.SCALE_KEY, List.of()));
        resolveAll(d);
        d.activate(0, pulse, "pend_dragonpulse", foe);
        resolveAll(d, fodder);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void followWingProtectsDestroysBigOpponentsAndGainsTheirAttack() {
        RealDuel d = main();
        CardInstance synchro = d.monster("Junk Warrior", 0), wing = d.setCard(WING, 0), foe = d.monster(SKULL, 1);
        d.activate(0, wing, synchro);
        resolveAll(d);
        d.advanceTo(3, Phase.MAIN1);
        attack(d, synchro, foe);
        d.toTrigger(wing);
        fire(d, wing);
        resolveAll(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(2300 + 2500, d.atk(now(d, synchro)));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2300, d.atk(now(d, synchro)), "le gain s'arrête à la fin du tour");
        d.activate(1, d.hand("Dark Hole", 1));
        resolveAll(d);
        assertTrue(onMonster(d, synchro), "indestructible par les effets adverses");
        CardInstance giant = d.hand("Giant Trunade", 1);
        d.activate(1, giant);
        resolveAll(d);
        assertEquals(ZoneType.HAND, zone(d, wing), "Follow Wing elle-même peut être renvoyée");
    }

    @Test
    void doriadoStacksFourAttributesAndItsScaleBoostsThem() {
        RealDuel d = main();
        CardInstance dor = d.hand(DORIADO, 0);
        CardInstance e = d.deck("Mystic Horseman", 0), w = d.deck("7 Colored Fish", 0), f = d.deck("Flame Cerebrus", 0), a = d.deck("Harpie Lady", 0);
        normal(d, 0, dor);
        fire(d, dor);
        d.passAll();
        for (CardInstance c : List.of(e, w, f, a)) pick(d, c);
        d.passAll();
        d.ok(0, new Action.Select(List.of(a.uid, f.uid, w.uid, e.uid)));
        resolveAll(d);
        assertEquals(a.uid, p(d, 0).deck().getFirst().uid, "1re choisie au-dessus");
        CardInstance scale = d.hand(DORIADO, 0), beaver = d.monster(BEAVER, 0);
        d.ok(0, new Action.Activate(scale.uid, com.ygocraft.engine.DuelEngine.SCALE_KEY, List.of()));
        resolveAll(d);
        assertEquals(1200 + 200 * 2, d.atk(beaver), "TERRE et TÉNÈBRES (Doriado) : 2 Attributs");
    }

    @Test
    void darkRenewalSendsBothAndSummonsADarkSpellcaster() {
        RealDuel d = main();
        CardInstance renewal = d.setCard(RENEWAL, 0), caster = d.monster("Dark Magician", 0), found = d.deck("Dark Magician", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance theirs = d.hand(BEAVER, 1);
        normal(d, 1, theirs);
        d.untilOffered(0, renewal);
        d.activate(0, renewal, theirs, caster);
        resolveAll(d, found);
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, caster));
        assertTrue(onMonster(d, found));
    }

    @Test
    void providenceAlsoNegatesAMonsterEffectWithAMonster() {
        RealDuel d = main();
        CardInstance trap = d.setCard(PROVIDENCE, 1), lucius = d.hand(LUCIUS, 0), fodder = d.hand(BEAVER, 1);
        CardInstance big = d.grave(SKULL, 0);
        d.activate(0, lucius, "lucius_rise");
        var q = (PendingDecision.SelectCards) (d.decision() instanceof PendingDecision.SelectCards x ? x : null);
        if (q != null) d.ok(0, new Action.Select(List.of(big.uid)));
        assertTrue(offered(d, 1, trap, "activate"));
        d.activate(1, trap);
        resolveAll(d, fodder);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.GRAVEYARD, zone(d, lucius), "annulé et détruit");
    }

    @Test
    void providenceTreatsAPendulumScaleAsASpellAndIgnoresItsPendulumEffect() {
        RealDuel d = main();
        CardInstance trap = d.setCard(PROVIDENCE, 1), monster = d.hand(BEAVER, 1), pulse = d.hand(PULSE, 0);
        d.ok(0, new Action.Activate(pulse.uid, com.ygocraft.engine.DuelEngine.SCALE_KEY, List.of()));
        assertFalse(offered(d, 1, trap, "activate"), "échelle = Magie, pas " + monster.data.name());
        resolveAll(d);
    }

    @Test
    void providenceNegatesByDiscardingTheSameType() {
        RealDuel d = main();
        CardInstance trap = d.setCard(PROVIDENCE, 1), spell = d.hand("Pot of Greed", 0);
        CardInstance monster = d.hand(BEAVER, 1);
        d.activate(0, spell);
        assertFalse(offered(d, 1, trap, "activate"), "il faut une Magie en main, pas " + monster.data.name());
        resolveAll(d);
        CardInstance spell2 = d.hand("Pot of Greed", 0), fodder = d.hand("Dark Hole", 1);
        d.activate(0, spell2);
        assertTrue(offered(d, 1, trap, "activate"));
        int hand = p(d, 0).hand().size();
        d.activate(1, trap);
        resolveAll(d, fodder);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(hand, p(d, 0).hand().size(), "pioche annulée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell2));
    }

    @Test
    void boobyTrapSetsAContinuousTrapThatMayActivateThisTurn() {
        RealDuel d = main();
        CardInstance booby = d.setCard(BOOBY, 0), junk = d.hand(BEAVER, 0);
        assertFalse(offered(d, 0, booby, "activate"), "aucun Piège Continu");
        CardInstance trap = d.grave("Skill Drain", 0);
        d.activate(0, booby);
        resolveAll(d, junk, trap);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        assertFalse(now(d, trap).isFaceUp());
        assertTrue(offered(d, 0, now(d, trap), "activate"), "activable ce tour");
    }

    @Test
    void boobyTrapMayDiscardTheContinuousTrapItself() {
        RealDuel d = main();
        CardInstance booby = d.setCard(BOOBY, 0), only = d.hand("Skill Drain", 0);
        d.activate(0, booby);
        resolveAll(d, only);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, only));
    }

    @Test
    void reLevelChangesLevelAndAttackUntilTheEndOfTheTurn() {
        RealDuel d = main();
        CardInstance card = d.hand(RELEVEL, 0), synchro = d.monster("Junk Warrior", 0);
        assertFalse(offered(d, 0, card, "activate"), "rien à bannir");
        CardInstance speed = d.grave("Speedroid Terrortop", 0);
        d.activate(0, card);
        resolveAll(d, speed, synchro);
        assertEquals(ZoneType.BANISHED, zone(d, speed));
        assertEquals(3, d.e.effectiveLevel(now(d, synchro)));
        assertEquals(2300 + 1500, d.atk(now(d, synchro)));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(5, d.e.effectiveLevel(now(d, synchro)));
        assertEquals(2300, d.atk(now(d, synchro)));
    }
}
