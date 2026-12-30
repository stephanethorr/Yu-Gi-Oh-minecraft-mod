package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Duelist Alliance, lot B : un test par carte et les cas limites. */
class DueaBTest {

    // ------------------------------------------------------------------ aides

    /** Pose {@code name} face verso chez le joueur 0, puis l'Invoque par Flip : l'effet FLIP est proposé. */
    private static CardInstance setMonster(RealDuel d, String name, int p) {
        return d.monster(name, p, BattlePosition.FACE_DOWN_DEFENSE);
    }

    private static void flip(RealDuel d, CardInstance c) { d.ok(0, new Action.FlipSummon(c.uid)); }

    /** Envoie la carte de la main/du Deck au Cimetière avec l'effet d'une carte (Foolish Burial). */
    private static void mill(RealDuel d, CardInstance inDeck) {
        var burial = d.hand("Foolish Burial", 0);
        d.activate(0, burial);
        d.passThenPick(inDeck);
    }

    private static void trigger(RealDuel d, CardInstance c, CardInstance... targets) {
        d.toTrigger(c);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(t.player(), new Action.Activate(c.uid, t.trigger().effectKey(), java.util.Arrays.stream(targets).map(x -> x.uid).toList()));
    }

    private static int counters(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals("shown_counter")).mapToInt(m -> m.value()).sum();
    }

    /** Comme {@code passThenPick}, mais répond « 1re option » aux questions à options (position de la Fusion). */
    private static void resolve(RealDuel d, CardInstance... picks) {
        d.passAll();
        var wanted = new java.util.ArrayList<>(java.util.Arrays.stream(picks).map(x -> x.uid).toList());
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.SelectCards q; i++) {
            var chosen = q.optionKeys().isEmpty() ? wanted.stream().filter(q.candidates()::contains).limit(q.max()).toList() : List.of(0);
            if (q.optionKeys().isEmpty()) wanted.removeAll(chosen);
            d.ok(q.player(), new Action.Select(chosen));
            d.passAll();
        }
        assertTrue(wanted.isEmpty(), () -> "jamais demandé : " + wanted);
    }

    private static List<CardInstance> tokens(RealDuel d, int p) {
        return d.where(p, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Hippo Token"));
    }

    // ------------------------------------------------------------------ monstres FLIP / Cimetière

    @Test void falcoFlipSetsAnotherShaddollAndSharesItsLimit() {
        var d = new RealDuel();
        var falco = setMonster(d, "Shaddoll Falco", 0);
        var beast = d.grave("Shaddoll Beast", 0);
        var other = d.grave("Shaddoll Falco", 0);
        flip(d, falco);
        d.toTrigger(falco);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(beast.uid), t.trigger().targetCandidates(), "pas un autre Falco");
        d.ok(0, new Action.Activate(falco.uid, t.trigger().effectKey(), List.of(beast.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, beast.zone());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, beast.position());
        // le même tour, l'effet « envoyée au Cimetière » d'un Falco n'est plus proposé
        mill(d, d.deck("Shaddoll Falco", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, other.zone());
        assertTrue(d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Shaddoll Falco")).size() == 1);
    }

    @Test void falcoSentByCardEffectComesBackFaceDownButNotByBattle() {
        var d = new RealDuel();
        var falco = d.deck("Shaddoll Falco", 0);
        mill(d, falco);
        trigger(d, falco);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, falco.zone());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, falco.position());

        var b = new RealDuel();
        var weak = b.monster("Shaddoll Falco", 1);
        var atk = b.monster("Blue-Eyes White Dragon", 0);
        b.toBattle(3);
        b.ok(0, new Action.DeclareAttack(atk.uid, weak.uid));
        b.settle();
        assertEquals(ZoneType.GRAVEYARD, weak.zone(), "détruit au combat : pas un effet de carte");
    }

    @Test void hedgehogSearchesSpellTrapOnFlipAndMonsterWhenSent() {
        var d = new RealDuel();
        var hedgehog = setMonster(d, "Shaddoll Hedgehog", 0);
        var games = d.deck("Shaddoll Fusion", 0);
        d.deck("Shaddoll Dragon", 0);
        flip(d, hedgehog);
        trigger(d, hedgehog);
        d.passThenPick(games);
        assertEquals(ZoneType.HAND, games.zone());

        var s = new RealDuel();
        var sent = s.deck("Shaddoll Hedgehog", 0);
        s.deck("Shaddoll Hedgehog", 0);
        var dragon = s.deck("Shaddoll Dragon", 0);
        mill(s, sent);
        trigger(s, sent);
        s.passThenPick(dragon);
        assertEquals(ZoneType.HAND, dragon.zone());
    }

    @Test void squamataDestroysOnFlipAndSendsFromDeckWhenSent() {
        var d = new RealDuel();
        var squamata = setMonster(d, "Shaddoll Squamata", 0);
        var foe = d.monster("Beaver Warrior", 1);
        flip(d, squamata);
        trigger(d, squamata, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());

        var s = new RealDuel();
        var sent = s.deck("Shaddoll Squamata", 0);
        var beast = s.deck("Shaddoll Beast", 0);
        s.deck("Shaddoll Squamata", 0);
        mill(s, sent);
        trigger(s, sent);
        s.passThenPick(beast);
        assertEquals(ZoneType.GRAVEYARD, beast.zone());
    }

    @Test void dragonBouncesOnFlipAndDestroysSpellWhenSent() {
        var d = new RealDuel();
        var dragon = setMonster(d, "Shaddoll Dragon", 0);
        var foe = d.monster("Beaver Warrior", 1);
        flip(d, dragon);
        trigger(d, dragon, foe);
        d.settle();
        assertEquals(ZoneType.HAND, foe.zone());

        var s = new RealDuel();
        var sent = s.deck("Shaddoll Dragon", 0);
        var trap = s.setCard("Mirror Force", 1);
        mill(s, sent);
        trigger(s, sent, trap);
        s.settle();
        assertEquals(ZoneType.GRAVEYARD, trap.zone());
    }

    @Test void beastDrawsTwoDiscardsOneAndDrawsWhenSent() {
        var d = new RealDuel();
        var beast = setMonster(d, "Shaddoll Beast", 0);
        var keep = d.hand("Beaver Warrior", 0);
        int hand = d.handSize(0);
        flip(d, beast);
        trigger(d, beast);
        d.passThenPick(keep);
        assertEquals(hand + 1, d.handSize(0));
        assertEquals(ZoneType.GRAVEYARD, keep.zone());

        var s = new RealDuel();
        var sent = s.deck("Shaddoll Beast", 0);
        mill(s, sent);
        int before = s.handSize(0);
        trigger(s, sent);
        s.settle();
        assertEquals(before + 1, s.handSize(0));
    }

    @Test void houndAddsFromGraveAndFlipsOnlyShaddollFlipEffects() {
        var d = new RealDuel();
        var hound = setMonster(d, "Shaddoll Hound", 0);
        var fusion = d.grave("Shaddoll Fusion", 0);
        flip(d, hound);
        trigger(d, hound, fusion);
        d.settle();
        assertEquals(ZoneType.HAND, fusion.zone());

        // Sangan n'est pas FLIP : on prend Man-Eater Bug, dont l'effet FLIP ne doit PAS s'activer
        var s = new RealDuel();
        var sent = s.deck("Shaddoll Hound", 0);
        var bug = s.monster("Man-Eater Bug", 1, BattlePosition.FACE_DOWN_DEFENSE);
        mill(s, sent);
        trigger(s, sent, bug);
        s.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, bug.position());
        assertEquals(ZoneType.MONSTER_ZONE, bug.zone());

        var t = new RealDuel();
        var sent2 = t.deck("Shaddoll Hound", 0);
        var squamata = t.monster("Shaddoll Squamata", 0, BattlePosition.FACE_DOWN_DEFENSE);
        var victim = t.monster("Beaver Warrior", 1);
        mill(t, sent2);
        trigger(t, sent2, squamata);
        trigger(t, squamata, victim);
        t.settle();
        assertEquals(ZoneType.GRAVEYARD, victim.zone(), "l'effet FLIP d'un Shaddoll s'active");
    }

    // ------------------------------------------------------------------ Fusion et El Shaddoll

    private static CardInstance extra(RealDuel d, String name, int p) {
        return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK);
    }

    @Test void shaddollFusionFromHandAndFieldSendsMaterialsByEffect() {
        var d = new RealDuel();
        var winda = extra(d, "El Shaddoll Winda", 0);
        var falco = d.monster("Shaddoll Falco", 0);
        var beast = d.hand("Shaddoll Beast", 0);
        var spell = d.hand("Shaddoll Fusion", 0);
        d.activate(0, spell);
        resolve(d, winda, falco, beast);
        assertEquals(ZoneType.MONSTER_ZONE, winda.zone());
        assertEquals(ZoneType.GRAVEYARD, falco.zone());
        d.settle();   // effets « envoyée au Cimetière » refusés
        // « 1 per turn »
        var second = d.hand("Shaddoll Fusion", 0);
        d.monster("Shaddoll Hound", 0);
        assertFalse(d.canUse(0, second));
    }

    @Test void shaddollFusionUnderChainMaterialBanishesFromDeckAndGrave() {
        var d = new RealDuel();
        var winda = extra(d, "El Shaddoll Winda", 0);
        var material = d.setCard("Chain Material", 0);
        var falco = d.deck("Shaddoll Falco", 0);
        var beast = d.grave("Shaddoll Beast", 0);
        var spell = d.hand("Shaddoll Fusion", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, material);
        d.settle();
        d.activate(0, spell);
        resolve(d, winda, falco, beast);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, winda.zone());
        assertEquals(ZoneType.BANISHED, falco.zone());
        assertEquals(ZoneType.BANISHED, beast.zone());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, winda.zone(), "détruite à l'End Phase");
    }

    @Test void shaddollFusionUsesDeckOnlyAgainstExtraDeckSummon() {
        var d = new RealDuel();
        extra(d, "El Shaddoll Winda", 0);
        d.deck("Shaddoll Beast", 0);
        d.deck("Shaddoll Falco", 0);
        var spell = d.hand("Shaddoll Fusion", 0);
        d.summonedMonster("Blue-Eyes White Dragon", 1);
        assertFalse(d.canUse(0, spell), "pas de monstre de l'Extra Deck en face : le Deck ne compte pas");

        var s = new RealDuel();
        var construct = extra(s, "El Shaddoll Construct", 0);
        var beast = s.deck("Shaddoll Beast", 0);
        var light = s.deck("Shining Angel", 0);
        var spell2 = s.hand("Shaddoll Fusion", 0);
        var theirs = extra(s, "Gaia the Dragon Champion", 1);
        var mat1 = s.hand("Gaia The Fierce Knight", 1);
        var mat2 = s.hand("Curse of Dragon", 1);
        var poly = s.hand("Polymerization", 1);
        s.advanceTo(2, Phase.MAIN1);
        s.activate(1, poly);
        resolve(s, theirs, mat1, mat2);
        assertEquals(ZoneType.MONSTER_ZONE, theirs.zone());
        s.advanceTo(3, Phase.MAIN1);
        s.activate(0, spell2);
        resolve(s, construct, beast, light);
        assertEquals(ZoneType.MONSTER_ZONE, construct.zone(), "Matériels pris dans le Deck");
        assertEquals(ZoneType.GRAVEYARD, beast.zone());
        assertEquals(ZoneType.GRAVEYARD, light.zone());
    }

    @Test void windaLimitsSpecialSummonsAndCannotBeDestroyedByOpponent() {
        var d = new RealDuel();
        var winda = d.summonedMonster("El Shaddoll Winda", 0);
        var call = d.hand("Monster Reborn", 0);
        var a = d.grave("Beaver Warrior", 0);
        d.activate(0, call, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, a.zone());
        var call2 = d.hand("Monster Reborn", 0);
        var b = d.grave("Beaver Warrior", 0);
        assertFalse(d.canUse(0, call2), "une seule Invocation Spéciale par tour");
        assertEquals(ZoneType.GRAVEYARD, b.zone());
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, winda.zone(), "son propre contrôleur peut la détruire");

        var s = new RealDuel();
        var w = s.summonedMonster("El Shaddoll Winda", 1);
        var dh = s.hand("Dark Hole", 0);
        s.activate(0, dh);
        s.settle();
        assertEquals(ZoneType.MONSTER_ZONE, w.zone());
    }

    @Test void windaSentToGraveRecoversShaddollSpellTrap() {
        var d = new RealDuel();
        var winda = d.summonedMonster("El Shaddoll Winda", 0);
        var games = d.grave("Shaddoll Fusion", 0);
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        trigger(d, winda, games);
        d.settle();
        assertEquals(ZoneType.HAND, games.zone());
    }

    @Test void constructSendsOnSummonAndDestroysSpecialSummonedBattler() {
        var d = new RealDuel();
        var construct = extra(d, "El Shaddoll Construct", 0);
        var hound = d.monster("Shaddoll Hound", 0);
        var light = d.hand("Shining Angel", 0);
        var beast = d.deck("Shaddoll Beast", 0);
        d.deck("Shaddoll Dragon", 0);
        var spell = d.hand("Shaddoll Fusion", 0);
        d.activate(0, spell);
        resolve(d, construct, hound, light);
        assertEquals(ZoneType.MONSTER_ZONE, construct.zone());
        trigger(d, construct);
        d.ok(0, new Action.Pass());   // le Chien, envoyé par la même Fusion, propose aussi son effet : refusé
        d.passThenPick(beast);
        assertEquals(ZoneType.GRAVEYARD, beast.zone());

        var s = new RealDuel();
        var mine = s.summonedMonster("El Shaddoll Construct", 0);
        var games = s.grave("Shaddoll Fusion", 0);
        var foe = s.grave("Blue-Eyes White Dragon", 1);
        var reborn = s.hand("Monster Reborn", 1);
        s.advanceTo(2, Phase.MAIN1);
        s.activate(1, reborn, foe);
        s.settle();
        s.toBattle(3);
        s.ok(0, new Action.DeclareAttack(mine.uid, foe.uid));
        s.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone(), "détruit au début de la Damage Step (3000 ATK)");
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone());
        assertNotNull(games);
    }

    // ------------------------------------------------------------------ autres

    @Test void curseCountsShaddollsAndWeakensOpponentOnTheirTurn() {
        var d = new RealDuel();
        var curse = d.hand("Curse of the Shadow Prison", 0);
        d.activate(0, curse);
        d.settle();
        mill(d, d.deck("Shaddoll Beast", 0));
        d.settle();
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        assertEquals(3000, d.atk(foe), "à mon tour : rien");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2900, d.atk(foe));
    }

    @Test void curseLendsAnOpponentMonsterToAShaddollFusion() {
        var d = new RealDuel();
        var curse = d.hand("Curse of the Shadow Prison", 0);
        d.activate(0, curse);
        d.settle();
        for (int i = 0; i < 3; i++) { mill(d, d.deck("Shaddoll Beast", 0)); d.settle(); }
        var winda = extra(d, "El Shaddoll Winda", 0);
        var mine = d.hand("Shaddoll Falco", 0);
        var foe = d.monster("Dark Magician", 1);
        var spell = d.hand("Shaddoll Fusion", 0);
        d.activate(0, spell);
        resolve(d, winda, mine, foe);
        assertEquals(ZoneType.MONSTER_ZONE, winda.zone());
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        d.settle();
        assertEquals(1, counters(d, curse), "3 retirés, le Faucon envoyé par la Fusion en remet 1");
    }

    @Test void sinisterShadowGamesSendsThenFlipsFaceDownShaddolls() {
        var d = new RealDuel();
        var games = d.setCard("Sinister Shadow Games", 0);
        var squamata = setMonster(d, "Shaddoll Squamata", 0);
        var foe = d.monster("Beaver Warrior", 1);
        var beast = d.deck("Shaddoll Beast", 0);
        d.activate(0, games);
        d.passAll();
        d.choose(beast);
        d.choose(squamata);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, squamata.position());
        assertEquals(ZoneType.GRAVEYARD, beast.zone());
        assertNotNull(foe);
    }

    @Test void coreBecomesAMonsterAndSubstitutesAnAttribute() {
        var d = new RealDuel();
        var core = d.setCard("Shaddoll Core", 0);
        var construct = extra(d, "El Shaddoll Construct", 0);
        var hound = d.hand("Shaddoll Hound", 0);
        d.activate(0, core);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, core.zone());
        assertEquals(9, d.e.effectiveLevel(core));
        var spell = d.hand("Shaddoll Fusion", 0);
        d.activate(0, spell);
        resolve(d, construct, hound, core);
        assertEquals(ZoneType.MONSTER_ZONE, construct.zone(), "le Noyau tient lieu de monstre LUMIÈRE");
        assertEquals(ZoneType.GRAVEYARD, core.zone());
    }

    @Test void coreSentByEffectRecoversOtherShaddollSpellTrap() {
        var d = new RealDuel();
        var core = d.deck("Shaddoll Core", 0);
        var games = d.grave("Shaddoll Fusion", 0);
        mill(d, d.deck("Beaver Warrior", 0));
        d.settle();
        var burial = d.setCard("Shaddoll Core", 0);
        var dust = d.hand("Heavy Storm", 0);
        d.activate(0, dust);
        d.passAll();
        trigger(d, burial, games);
        d.settle();
        assertEquals(ZoneType.HAND, games.zone());
        assertNotNull(core);
    }

    @Test void hippoCarnivalTokensBlockExtraDeckAndTributes() {
        var d = new RealDuel();
        var carnival = d.hand("Hippo Carnival", 0);
        var winda = extra(d, "El Shaddoll Winda", 0);
        d.hand("Shaddoll Beast", 0);
        d.hand("Shaddoll Falco", 0);
        var fusion = d.hand("Shaddoll Fusion", 0);
        assertTrue(d.canUse(0, fusion));
        d.activate(0, carnival);
        d.settle();
        assertEquals(3, tokens(d, 0).size());
        assertFalse(d.canUse(0, fusion), "plus d'Invocation depuis l'Extra Deck");
        var skull = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(skull.uid, List.of(tokens(d, 0).getFirst().uid), 4)).accepted(), "Jetons non sacrifiables");
        assertEquals(ZoneType.EXTRA_DECK, winda.zone());
    }

    @Test void hotRedDragonArchfiendWipesAttackPositionMonsters() {
        var d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        var dragon = d.summonedMonster("Hot Red Dragon Archfiend", 0);
        var ally = d.monster("Beaver Warrior", 0, BattlePosition.FACE_UP_DEFENSE);
        var friend = d.monster("Beaver Warrior", 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, dragon);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(ZoneType.GRAVEYARD, friend.zone());
        assertEquals(ZoneType.MONSTER_ZONE, ally.zone(), "en Défense : épargné");
        assertFalse(d.canUse(0, dragon), "une fois par tour");
    }

    @Test void swampMirrorerDeclaresTypeAndAttribute() {
        var d = new RealDuel();
        var swamp = d.setCard("Swamp Mirrorer", 0);
        d.activate(0, swamp);
        d.ok(0, new Action.Select(List.of(MonsterRace.DRAGON.ordinal())));
        d.ok(0, new Action.Select(List.of(Attribute.LIGHT.ordinal())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, swamp.zone());
        assertEquals(MonsterRace.DRAGON, swamp.data.monster().race());
        assertEquals(Attribute.LIGHT, swamp.data.monster().attribute());
        assertEquals(1800, d.atk(swamp));
    }

    @Test void sorcerousSpellWallBoostsAtkOnMyTurnAndDefOnTheirs() {
        var d = new RealDuel();
        var mine = d.monster("Beaver Warrior", 0);
        var wall = d.hand("Sorcerous Spell Wall", 0);
        d.activate(0, wall);
        d.settle();
        assertEquals(1500, d.atk(mine));
        assertEquals(1500, d.e.effectiveDef(mine));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1200, d.atk(mine));
        assertEquals(1800, d.e.effectiveDef(mine));
    }

    // ------------------------------------------------------------------ cas limites

    @Test void squamataTargetGoneBeforeResolutionDoesNothing() {
        var d = new RealDuel();
        var squamata = setMonster(d, "Shaddoll Squamata", 0);
        var foe = d.monster("Beaver Warrior", 1);
        var book = d.setCard("Compulsory Evacuation Device", 1);
        flip(d, squamata);
        trigger(d, squamata, foe);
        d.windowFor(1);
        d.activate(1, book, foe);
        d.settle();
        assertEquals(ZoneType.HAND, foe.zone());
    }

    @Test void falcoFlipNeedsRoomAndATarget() {
        var d = new RealDuel();
        var falco = setMonster(d, "Shaddoll Falco", 0);
        d.grave("Shaddoll Falco", 0);
        d.grave("Beaver Warrior", 0);
        flip(d, falco);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size());
    }

    @Test void stolenShaddollSentByEffectTriggersForItsOwner() {
        var d = new RealDuel();
        var beast = d.monster("Shaddoll Beast", 0);
        var steal = d.hand("Snatch Steal", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, steal, beast);
        d.settle();
        var hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.passAll();
        d.toTrigger(beast);
        assertEquals(0, ((PendingDecision.PlaceTrigger) d.decision()).player(), "au propriétaire");
    }

    @Test void costSendIsNotACardEffect() {
        var d = new RealDuel();
        var falco = d.hand("Shaddoll Falco", 0);
        var drop = d.hand("Lightning Vortex", 0);
        d.monster("Beaver Warrior", 1);
        d.activate(0, drop);
        d.passThenPick(falco);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, falco.zone(), "défausse comme coût : pas d'effet");
    }

    @Test void hippoTokensAreTheOnlyAttackTargetsThisTurn() {
        var d = new RealDuel();
        var mine = d.monster("Beaver Warrior", 0);
        var carnival = d.setCard("Hippo Carnival", 0);
        var atk = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(atk.uid, mine.uid));
        d.windowFor(0);
        d.activate(0, carnival);
        d.settle();
        assertEquals(3, tokens(d, 0).size());
        assertFalse(d.submit(1, new Action.DeclareAttack(atk.uid, mine.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(atk.uid, -1)).accepted(), "pas d'attaque directe non plus");
        assertTrue(d.submit(1, new Action.DeclareAttack(atk.uid, tokens(d, 0).getFirst().uid)).accepted());
    }

    @Test void negatedCurseLendsNothing() {
        var d = new RealDuel();
        var curse = d.hand("Curse of the Shadow Prison", 0);
        d.activate(0, curse);
        d.settle();
        for (int i = 0; i < 3; i++) { mill(d, d.deck("Shaddoll Beast", 0)); d.settle(); }
        extra(d, "El Shaddoll Winda", 0);
        d.hand("Shaddoll Falco", 0);
        d.monster("Dark Magician", 1);
        var spell = d.hand("Shaddoll Fusion", 0);
        var poly = d.hand("Polymerization", 0);
        assertTrue(d.canUse(0, spell));
        assertTrue(d.canUse(0, poly), "Polymérisation emprunte aussi le monstre adverse");
        d.monster("Jinzo", 1);
        d.e.state().moveCard(curse, ZoneType.GRAVEYARD, 0, -1);
        assertFalse(d.canUse(0, spell));
        assertFalse(d.canUse(0, poly));
    }

    @Test void delayedDestructionByEffectAlsoCountsAsCardEffect() {
        var d = new RealDuel();
        var beast = d.monster("Shaddoll Beast", 0);
        var scorpion = d.monster("Steel Scorpion", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(beast.uid, scorpion.uid));
        d.toTrigger(beast);
        assertEquals(ZoneType.GRAVEYARD, beast.zone(), "détruit 2 tours adverses plus tard");
        assertTrue(d.e.state().turnNumber() > 3);
    }

    // ------------------------------------------------------------------ Prison de l'Ombre : toute Invocation Fusion

    /** Prison de l'Ombre à 3 compteurs, Winda à l'Extra Deck, Faucon à moi, Magicien Sombre adverse. */
    private static CardInstance[] prisonSetup(RealDuel d, int mineZone) {
        var curse = d.hand("Curse of the Shadow Prison", 0);
        d.activate(0, curse);
        d.settle();
        for (int i = 0; i < 3; i++) { mill(d, d.deck("Shaddoll Beast", 0)); d.settle(); }
        var winda = extra(d, "El Shaddoll Winda", 0);
        var mine = mineZone == 0 ? d.hand("Shaddoll Falco", 0) : d.monster("Shaddoll Falco", 0);
        return new CardInstance[]{curse, winda, mine, d.monster("Dark Magician", 1)};
    }

    @Test void prisonLendsThroughFusionGateAndMaterialsAreBanished() {
        var d = new RealDuel();
        var c = prisonSetup(d, 0);
        var gate = d.hand("Fusion Gate", 0);
        d.activate(0, gate);   // remplace le Terrain : la Prison part, plus d'emprunt
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, c[0].zone());
        var other = new RealDuel();
        var p = prisonSetup(other, 0);
        var theirGate = other.hand("Fusion Gate", 1);
        other.advanceTo(2, Phase.MAIN1);
        other.activate(1, theirGate);
        other.settle();
        other.advanceTo(3, Phase.MAIN1);
        other.activate(0, theirGate);
        resolve(other, p[1], p[2], p[3]);
        assertEquals(ZoneType.MONSTER_ZONE, p[1].zone());
        assertEquals(ZoneType.BANISHED, p[3].zone());
        assertEquals(0, counters(other, p[0]));
    }

    @Test void prisonLendsThroughFlashFusion() {
        var d = new RealDuel();
        var c = prisonSetup(d, 1);
        var flash = d.hand("Flash Fusion", 0);
        d.activate(0, flash);
        resolve(d, c[1], c[2], c[3]);
        assertEquals(ZoneType.MONSTER_ZONE, c[1].zone());
        assertEquals(ZoneType.GRAVEYARD, c[3].zone());
    }

    // ------------------------------------------------------------------ « Must first be Fusion Summoned »

    @Test void magicalScientistAndMetamorphosisCannotSummonShaddollFusions() {
        var d = new RealDuel();
        var scientist = d.monster("Magical Scientist", 0);
        extra(d, "El Shaddoll Winda", 0);
        extra(d, "El Shaddoll Construct", 0);
        assertFalse(d.canUse(0, scientist));
        var meta = d.hand("Metamorphosis", 0);
        d.monster("Shaddoll Beast", 0);
        assertFalse(d.canUse(0, meta), "Winda (Niveau 5) n'est pas proposée");
    }
}
