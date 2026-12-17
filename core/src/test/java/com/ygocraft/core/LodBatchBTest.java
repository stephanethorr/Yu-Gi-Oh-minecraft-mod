package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LOD, lot B (Pièges) — joués avec les vraies données et les vrais scripts, uniquement via ce que l'interface propose
 * ({@link RealDuel}). Un test par interaction particulière.
 */
class LodBatchBTest {

    /** Active ce Piège Posé (effet « activate ») et résout la chaîne. */
    static void flipUp(RealDuel d, int p, String name) {
        d.activate(p, d.setCard(name, p));
        d.settle();
    }

    /** Règle tout (comme {@link RealDuel#settle}) mais s'arrête dès que ce déclencheur optionnel est proposé. */
    static PendingDecision.PlaceTrigger untilOptionalTrigger(RealDuel d, CardInstance c, String key, int turn) {
        for (int i = 0; i < 400; i++) {
            PendingDecision x = d.decision();
            if (d.e.state().turnNumber() > turn) return null;
            if (x instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == c.uid && t.trigger().effectKey().equals(key)) return t;
            switch (x) {
                case PendingDecision.OpenGameState o -> d.ok(o.player(), new Action.NextPhase());
                case PendingDecision.RespondWindow w -> d.ok(w.player(), new Action.Pass());
                case PendingDecision.PlaceTrigger t -> {
                    if (t.optional()) d.ok(t.player(), new Action.Pass());
                    else d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(),
                            t.trigger().targetCandidates().subList(0, t.trigger().minTargets())));
                }
                case PendingDecision.SelectCards s -> d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
                case PendingDecision.DiscardExcess s -> d.ok(s.player(), new Action.Discard(s.handUids().subList(0, s.count())));
                default -> fail("inattendu : " + x);
            }
        }
        return null;
    }

    static PendingDecision.SelectCards question(RealDuel d) {
        return assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
    }

    /** Passe les fenêtres jusqu'à ce que {@code p} ait la priorité dans cette étape du Damage Step (ou échoue). */
    static void priorityInDamageStep(RealDuel d, int p) {
        for (int i = 0; i < 20; i++) {
            if (d.e.state().battleStep() == BattleStep.DAMAGE && d.decision() instanceof PendingDecision.RespondWindow w && w.player() == p) return;
            assertInstanceOf(PendingDecision.RespondWindow.class, d.decision(), "fenêtre attendue");
            d.ok(d.decision().player(), new Action.Pass());
        }
        fail("pas de priorité pour " + p + " pendant le Damage Step");
    }

    // ------------------------------------------------------------------ Fatal Abacus

    @Test
    void fatalAbacusCharges500PerMonsterToEachOwnerOnce() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Fatal Abacus");
        d.monster("Celtic Guardian", 0);
        d.monster("Beaver Warrior", 1);
        d.monster("Blue-Eyes White Dragon", 1);
        int before = d.events(DuelEvent.EffectDamage.class).size();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(7500, d.lp(0), "1 monstre du joueur 0");
        assertEquals(7000, d.lp(1), "2 monstres du joueur 1");
        assertEquals(2, d.events(DuelEvent.EffectDamage.class).size() - before, "une fois par joueur, pas une fois par monstre");
    }

    @Test
    void fatalAbacusIgnoresSpellsAndCountsBattle() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Fatal Abacus");
        CardInstance set = d.setCard("Trap Hole", 1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, set.zone());
        assertEquals(8000, d.lp(1), "une Magie/un Piège détruit ne compte pas");
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 0);
        d.monster("Celtic Guardian", 1);
        d.toBattle(3);
        CardInstance celtic = d.where(1, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Celtic Guardian")).getFirst();
        d.ok(0, new Action.DeclareAttack(blue.uid, celtic.uid));
        d.settle();
        assertEquals(8000 - 1600 - 500, d.lp(1), "dommages de combat + 500 pour le monstre détruit au combat");
    }

    @Test
    void aSetFatalAbacusDoesNothing() {
        RealDuel d = new RealDuel();
        d.setCard("Fatal Abacus", 0);
        d.monster("Beaver Warrior", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    // ------------------------------------------------------------------ Life Absorbing Machine / Soul Demolition

    @Test
    void lifeAbsorbingMachineGivesBackHalfOfWhatYouPaidDuringYourLastTurnOnly() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Life Absorbing Machine");
        CardInstance demolition = d.setCard("Soul Demolition", 0);
        d.activate(0, demolition);
        d.settle();
        d.monster("Summoned Skull", 0);                                   // Démon : Soul Demolition utilisable
        d.grave("Celtic Guardian", 0);
        d.grave("Celtic Guardian", 0);
        d.grave("Beaver Warrior", 1);
        d.activate(0, demolition, "demolish");                            // tour 1 (le vôtre) : 500 LP payés
        d.settle();
        assertEquals(7500, d.lp(0));
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(d.hand("Beaver Warrior", 1).uid, List.of()));
        assertInstanceOf(PendingDecision.RespondWindow.class, d.decision());
        d.activate(0, demolition, "demolish");                            // tour 2 (adverse) : ne compte pas
        d.settle();
        assertEquals(7000, d.lp(0));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(7000 + 250, d.lp(0), "moitié des 500 LP payés pendant le tour 1");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(7250, d.lp(0), "rien payé pendant le tour 3 : rien gagné");
    }

    @Test
    void soulDemolitionEachPlayerBanishesFromTheirOwnGraveyardTurnPlayerFirst() {
        RealDuel d = new RealDuel();
        CardInstance demolition = d.setCard("Soul Demolition", 0);
        d.activate(0, demolition);
        d.settle();
        d.monster("Summoned Skull", 0);
        CardInstance mine = d.grave("Celtic Guardian", 0);
        CardInstance theirs = d.grave("Blue-Eyes White Dragon", 1);
        d.grave("Pot of Greed", 1);                                       // pas un monstre
        d.activate(0, demolition, "demolish");
        d.passAll();
        PendingDecision.SelectCards first = question(d);
        assertEquals("ygocraft.select.soul_demolition", first.promptKey());
        assertEquals(0, first.player(), "le joueur du tour choisit d'abord");
        assertEquals(List.of(mine.uid), first.candidates());
        d.ok(0, new Action.Select(List.of(mine.uid)));
        PendingDecision.SelectCards second = question(d);
        assertEquals(1, second.player());
        assertEquals(List.of(theirs.uid), second.candidates(), "seulement les monstres de SON Cimetière");
        d.ok(1, new Action.Select(List.of(theirs.uid)));
        d.settle();
        assertEquals(ZoneType.BANISHED, mine.zone());
        assertEquals(ZoneType.BANISHED, theirs.zone());
        assertEquals(7500, d.lp(0));
    }

    @Test
    void soulDemolitionNeedsAFaceUpFiendAndAMonsterInAGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance demolition = d.setCard("Soul Demolition", 0);
        d.activate(0, demolition);
        d.settle();
        d.grave("Celtic Guardian", 1);
        d.monster("Summoned Skull", 0, BattlePosition.FACE_DOWN_DEFENSE);
        assertTrue(d.offer(0, demolition, "demolish").isEmpty(), "Démon face verso : son Type n'est pas connu");
        d.monster("Feral Imp", 0);
        assertTrue(d.offer(0, demolition, "demolish").isPresent());
        d.activate(0, demolition, "demolish");
        d.settle();                                                       // seul l'adversaire a un monstre à bannir
        assertTrue(d.where(1, ZoneType.GRAVEYARD, c -> true).isEmpty());
        assertTrue(d.offer(0, demolition, "demolish").isEmpty(), "plus aucun monstre dans les Cimetières");
    }

    // ------------------------------------------------------------------ The Dragon's Bead

    @Test
    void dragonsBeadNegatesATrapThatTargetsADragon() {
        RealDuel d = new RealDuel();
        CardInstance bead = d.setCard("The Dragon's Bead", 0);
        d.activate(0, bead);
        d.settle();
        CardInstance trapHole = d.setCard("Trap Hole", 1);
        CardInstance dragon = d.hand("Blackland Fire Dragon", 0);
        CardInstance fodder = d.hand("Beaver Warrior", 0);
        d.ok(0, new Action.NormalSummon(dragon.uid, List.of()));
        d.activate(1, trapHole, dragon);
        d.activate(0, bead, "bead");
        PendingDecision.SelectCards cost = question(d);
        assertEquals("ygocraft.select.discard_cost", cost.promptKey());
        d.ok(0, new Action.Select(List.of(fodder.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, dragon.zone(), "Trap Hole annulé");
        assertEquals(ZoneType.GRAVEYARD, trapHole.zone(), "et détruit");
        assertEquals(ZoneType.GRAVEYARD, fodder.zone(), "coût : 1 carte défaussée");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, bead.zone(), "Piège Continu : reste sur le Terrain");
    }

    @Test
    void dragonsBeadIsNotOfferedForANonDragonOrASpell() {
        RealDuel d = new RealDuel();
        CardInstance bead = d.setCard("The Dragon's Bead", 0);
        d.activate(0, bead);
        d.settle();
        CardInstance trapHole = d.setCard("Trap Hole", 1);
        CardInstance celtic = d.hand("Celtic Guardian", 0);
        d.ok(0, new Action.NormalSummon(celtic.uid, List.of()));
        d.activate(1, trapHole, celtic);
        assertTrue(d.offer(0, bead, "bead").isEmpty(), "Trap Hole cible un Guerrier");
        d.settle();
        CardInstance dragon = d.monster("Blackland Fire Dragon", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Change of Heart", 1), dragon);                 // une Magie qui cible un Dragon
        assertTrue(d.offer(0, bead, "bead").isEmpty(), "seulement les Pièges");
    }

    // ------------------------------------------------------------------ Dragon's Rage

    @Test
    void dragonsRageGivesPiercingDamageToDragonsOnly() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Dragon's Rage");
        CardInstance dragon = d.monster("Blackland Fire Dragon", 0);
        CardInstance warrior = d.monster("Gemini Elf", 0);
        CardInstance wall1 = d.monster("Kagemusha of the Blue Flame", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance wall2 = d.monster("Kagemusha of the Blue Flame", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(dragon.uid, wall1.uid));
        d.settle();
        assertEquals(8000 - (1500 - 400), d.lp(1), "le Dragon perce la défense");
        d.ok(0, new Action.DeclareAttack(warrior.uid, wall2.uid));
        d.settle();
        assertEquals(8000 - 1100, d.lp(1), "pas un Dragon : pas de dommages");
    }

    // ------------------------------------------------------------------ Bad Reaction to Simochi

    @Test
    void simochiTurnsTheOpponentsGainsIntoDamageButNotYours() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Bad Reaction to Simochi");
        d.activate(0, d.hand("Red Medicine", 0));
        d.settle();
        assertEquals(8500, d.lp(0), "vos propres gains ne changent pas");
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Goblin's Secret Remedy", 1));
        d.settle();
        assertEquals(8000 - 600, d.lp(1), "le gain adverse devient des dommages");
        assertTrue(d.events(DuelEvent.EffectDamage.class).stream().anyMatch(x -> x.player() == 1 && x.amount() == 600));
    }

    @Test
    void simochiAlsoReversesSnatchStealsGift() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Bad Reaction to Simochi");
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, d.hand("Snatch Steal", 0), foe);
        d.settle();
        assertEquals(0, foe.controller());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(8000 - 1000, d.lp(1), "Snatch Steal : « your opponent gains 1000 LP » devient 1000 dommages");
    }

    // ------------------------------------------------------------------ Ominous Fortunetelling

    @Test
    void ominousFortunetellingRightCallInflicts700AndShowsTheCard() {
        RealDuel d = new RealDuel();
        CardInstance fortune = d.setCard("Ominous Fortunetelling", 0);
        d.activate(0, fortune);
        d.settle();
        PendingDecision.PlaceTrigger t = untilOptionalTrigger(d, fortune, "fortune", 3);
        assertNotNull(t, "proposé pendant votre Standby Phase");
        assertFalse(t.optional(), "obligatoire (EDOPro : TRIGGER_F)");
        assertEquals(Phase.STANDBY, d.e.state().phase());
        assertEquals(3, d.e.state().turnNumber());
        int revealed = d.events(DuelEvent.CardRevealed.class).size();
        d.ok(0, new Action.Activate(fortune.uid, "fortune", List.of()));
        d.passAll();
        PendingDecision.SelectCards call = question(d);
        assertEquals("ygocraft.select.call_card_type", call.promptKey());
        assertEquals(List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap"), call.optionKeys());
        d.ok(0, new Action.Select(List.of(0)));                            // la main adverse n'a que des monstres
        d.settle();
        assertEquals(8000 - 700, d.lp(1));
        assertEquals(revealed + 1, d.events(DuelEvent.CardRevealed.class).size(), "la carte est montrée");
    }

    @Test
    void ominousFortunetellingWrongCallDoesNothingAndIsNotOfferedOnTheOpponentsTurn() {
        RealDuel d = new RealDuel();
        CardInstance fortune = d.setCard("Ominous Fortunetelling", 0);
        d.activate(0, fortune);
        d.settle();
        assertNull(untilOptionalTrigger(d, fortune, "fortune", 2), "pas pendant la Standby Phase adverse");
        PendingDecision.PlaceTrigger t = untilOptionalTrigger(d, fortune, "fortune", 3);
        assertNotNull(t);
        d.ok(0, new Action.Activate(fortune.uid, "fortune", List.of()));
        d.passAll();
        d.ok(0, new Action.Select(List.of(2)));                            // Piège : faux
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    // ------------------------------------------------------------------ Bark of Dark Ruler

    @Test
    void barkOfDarkRulerPaysAChosenAmountAndWeakensTheAttacker() {
        RealDuel d = new RealDuel();
        CardInstance bark = d.setCard("Bark of Dark Ruler", 0);
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(blue.uid, skull.uid));
        assertTrue(d.offer(0, bark).isEmpty(), "pas encore le Damage Step");
        priorityInDamageStep(d, 0);
        d.activate(0, bark, blue);
        d.passAll();
        PendingDecision.SelectCards amount = question(d);
        assertEquals("ygocraft.select.bark_amount", amount.promptKey());
        assertEquals(30, amount.optionKeys().size(), "100 à 3000 : plafonné par la plus haute des ATK/DEF de la cible");
        assertEquals("number:600", amount.optionKeys().get(5));
        d.ok(0, new Action.Select(List.of(5)));
        d.settle();
        assertEquals(8000 - 600, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, blue.zone(), "2400 contre 2500");
        assertEquals(8000 - 100, d.lp(1));
    }

    @Test
    void barkOfDarkRulerNeedsAFiendAndIsCappedByYourLifePoints() {
        RealDuel d = new RealDuel();
        CardInstance bark = d.setCard("Bark of Dark Ruler", 0);
        CardInstance elf = d.monster("Gemini Elf", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.e.state().setLifePoints(0, 750);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(blue.uid, elf.uid));
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertTrue(d.offer(0, bark).isEmpty(), "le monstre attaqué n'est pas un Démon");
            d.ok(w.player(), new Action.Pass());
        }
        assertEquals(ZoneType.GRAVEYARD, elf.zone());
        CardInstance second = d.monster("Blue-Eyes White Dragon", 1);
        d.ok(1, new Action.DeclareAttack(second.uid, skull.uid));
        priorityInDamageStep(d, 0);
        d.activate(0, bark, second);
        d.passAll();
        assertEquals(7, question(d).optionKeys().size(), "100 à 700 : plafonné par vos 750 LP");
    }

    // ------------------------------------------------------------------ Ready for Intercepting

    @Test
    void readyForInterceptingTurnsTheAttackerFaceDownAndStopsTheAttack() {
        RealDuel d = new RealDuel();
        CardInstance ready = d.setCard("Ready for Intercepting", 0);
        CardInstance elf = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT));
        d.activate(0, ready, elf);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, elf.position());
        assertEquals(8000, d.lp(0), "l'attaque s'arrête");
        d.advanceTo(2, Phase.MAIN2);
        d.ok(1, new Action.FlipSummon(elf.uid));                           // pas Posé ce tour-ci : Invocation Flip permise
        assertEquals(BattlePosition.FACE_UP_ATTACK, elf.position());
    }

    @Test
    void readyForInterceptingRemovesBonusesAndDestroysEquips() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance sword = d.hand("Legendary Sword", 0);
        d.activate(0, sword, celtic);
        d.settle();
        assertEquals(1700, d.e.effectiveAtk(celtic));
        d.activate(0, d.setCard("Ready for Intercepting", 0), celtic);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, celtic.position());
        assertEquals(ZoneType.GRAVEYARD, sword.zone(), "Équipement détruit (monstre face verso)");
        d.ok(0, new Action.FlipSummon(celtic.uid));
        assertEquals(1400, d.e.effectiveAtk(celtic), "le bonus n'est pas revenu");
        assertEquals(1200, d.e.effectiveDef(celtic));
    }

    @Test
    void readyForInterceptingOnlyTargetsFaceUpWarriorsAndSpellcasters() {
        RealDuel d = new RealDuel();
        CardInstance ready = d.setCard("Ready for Intercepting", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        d.monster("Celtic Guardian", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertTrue(d.offer(0, ready).isEmpty());
        CardInstance mage = d.monster("Dark Magician", 1);
        assertEquals(List.of(mage.uid), d.offer(0, ready).orElseThrow().targetCandidates());
    }

    // ------------------------------------------------------------------ A Feint Plan

    @Test
    void aFeintPlanForbidsAttackingFaceDownMonstersAndDirectlyThisTurnOnly() {
        RealDuel d = new RealDuel();
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance hidden = d.monster("Celtic Guardian", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.setCard("A Feint Plan", 0));
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(blue.uid, hidden.uid)).accepted(), "monstre face verso");
        assertFalse(d.submit(0, new Action.DeclareAttack(blue.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "l'adversaire a un monstre : pas d'attaque directe pour autant");
        CardInstance shown = d.monster("Beaver Warrior", 1);
        d.ok(0, new Action.DeclareAttack(blue.uid, shown.uid));             // face recto : permis
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, shown.zone());
        CardInstance mineHidden = d.monster("Celtic Guardian", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance attacker = d.monster("Gemini Elf", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(attacker.uid, mineHidden.uid));     // tour suivant : terminé
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, mineHidden.zone());
    }

    // ------------------------------------------------------------------ Burst Breath

    @Test
    void burstBreathUsesTheTributedDragonsAtkAgainstFaceUpDef() {
        RealDuel d = new RealDuel();
        CardInstance tri = d.monster("Tri-Horned Dragon", 0);              // 2850 ATK
        CardInstance own = d.monster("Celtic Guardian", 0);                 // DEF 1200
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);         // DEF 2500
        CardInstance wall = d.monster("Labyrinth Wall", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 3000
        CardInstance hidden = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance burst = d.setCard("Burst Breath", 0);
        d.activate(0, burst);
        PendingDecision.SelectCards cost = question(d);
        assertEquals("ygocraft.select.tribute", cost.promptKey());
        assertEquals(List.of(tri.uid), cost.candidates(), "seul Dragon");
        d.ok(0, new Action.Select(List.of(tri.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, tri.zone());
        assertEquals(ZoneType.GRAVEYARD, blue.zone());
        assertEquals(ZoneType.GRAVEYARD, own.zone(), "les deux camps");
        assertEquals(ZoneType.MONSTER_ZONE, wall.zone(), "DEF plus haute");
        assertEquals(ZoneType.MONSTER_ZONE, hidden.zone(), "face verso : non concerné");
    }

    @Test
    void burstBreathNeedsADragonThatWouldDestroySomething() {
        RealDuel d = new RealDuel();
        CardInstance burst = d.setCard("Burst Breath", 0);
        d.monster("Celtic Guardian", 0);
        d.monster("Labyrinth Wall", 1, BattlePosition.FACE_UP_DEFENSE);
        assertTrue(d.offer(0, burst).isEmpty(), "aucun Dragon");
        d.monster("Petit Dragon", 0);                                       // 600 ATK : DEF 1200 et 3000 trop hautes
        assertTrue(d.offer(0, burst).isEmpty(), "ce Dragon ne détruirait rien");
        d.monster("Kagemusha of the Blue Flame", 1);                         // DEF 400
        assertTrue(d.offer(0, burst).isPresent());
    }

    // ------------------------------------------------------------------ Blast with Chain

    @Test
    void blastWithChainStaysEquippedAndDestroysACardWhenDestroyedByAnEffect() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance blast = d.setCard("Blast with Chain", 0);
        assertEquals(List.of(celtic.uid), d.offer(0, blast).orElseThrow().targetCandidates(), "un de vos monstres");
        d.activate(0, blast, celtic);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, blast.zone(), "Piège Normal équipé : reste sur le Terrain");
        assertEquals(1900, d.e.effectiveAtk(celtic));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), blast);
        d.passAll();
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        assertEquals(blast.uid, t.trigger().uid());
        assertFalse(t.optional(), "obligatoire");
        d.ok(0, new Action.Activate(blast.uid, "blast", List.of(foe.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(1400, d.e.effectiveAtk(celtic));
    }

    @Test
    void blastWithChainDestroyedByTheRulesDoesNothing() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance blast = d.setCard("Blast with Chain", 0);
        d.activate(0, blast, celtic);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));                                // détruit le monstre équipé
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, celtic.zone());
        assertEquals(ZoneType.GRAVEYARD, blast.zone());
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone(), "détruite par la règle, pas par un effet : pas d'effet");
    }

    // ------------------------------------------------------------------ Disappear

    @Test
    void disappearBanishesOneCardOfTheOpponentsGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance pot = d.grave("Pot of Greed", 1);
        CardInstance mine = d.grave("Celtic Guardian", 0);
        CardInstance disappear = d.setCard("Disappear", 0);
        assertEquals(List.of(pot.uid), d.offer(0, disappear).orElseThrow().targetCandidates());
        d.activate(0, disappear, pot);
        d.settle();
        assertEquals(ZoneType.BANISHED, pot.zone());
        assertEquals(ZoneType.GRAVEYARD, mine.zone());
    }

    // ------------------------------------------------------------------ Bubble Crash

    @Test
    void bubbleCrashBothPlayersGoDownToFiveYouChooseFirst() {
        RealDuel d = new RealDuel();
        CardInstance bubble = d.setCard("Bubble Crash", 0);
        int mine = d.e.state().player(0).hand().size() + 1;                // main + Bubble Crash
        d.monster("Celtic Guardian", 1);
        d.monster("Beaver Warrior", 1);
        d.setCard("Trap Hole", 1);
        int theirs = d.e.state().player(1).hand().size() + 3;
        assertTrue(mine >= 6 && theirs >= 6, mine + " / " + theirs);
        d.activate(0, bubble);
        d.passAll();
        PendingDecision.SelectCards first = question(d);
        assertEquals(0, first.player());
        assertEquals(mine - 5, first.min());
        assertFalse(first.candidates().contains(bubble.uid), "Bubble Crash elle-même ne peut pas être choisie");
        d.ok(0, new Action.Select(first.candidates().subList(0, first.min())));
        PendingDecision.SelectCards second = question(d);
        assertEquals(1, second.player());
        assertEquals(theirs - 5, second.min());
        d.ok(1, new Action.Select(second.candidates().subList(0, second.min())));
        d.settle();
        long left1 = d.e.state().allCards().stream().filter(c -> c.controller() == 1
                && (c.zone() == ZoneType.HAND || c.zone().isOnField())).count();
        assertEquals(5, left1);
        long left0 = d.e.state().allCards().stream().filter(c -> c.controller() == 0
                && (c.zone() == ZoneType.HAND || c.zone().isOnField())).count();
        assertEquals(4, left0, "5 avec Bubble Crash, qui part ensuite au Cimetière");
    }

    @Test
    void bubbleCrashNeedsSixCardsSomewhere() {
        RealDuel d = new RealDuel();
        for (CardInstance c : d.e.state().player(0).hand()) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        CardInstance bubble = d.setCard("Bubble Crash", 0);
        assertTrue(d.offer(0, bubble).isEmpty(), "1 carte d'un côté, 5 de l'autre");
        d.hand("Beaver Warrior", 1);
        assertTrue(d.offer(0, bubble).isPresent(), "6 cartes chez l'adversaire");
    }

    // ------------------------------------------------------------------ Bottomless Trap Hole

    @Test
    void bottomlessTrapHoleBanishesANormalSummonedMonsterWith1500OrMore() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.setCard("Bottomless Trap Hole", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance celtic = d.hand("Celtic Guardian", 1);
        d.ok(1, new Action.NormalSummon(celtic.uid, List.of()));
        assertTrue(d.offer(0, hole).isEmpty(), "1400 ATK");
        d.settle();
        CardInstance elf = d.hand("Gemini Elf", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(elf.uid, List.of()));
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, elf.zone());
        assertTrue(d.events(DuelEvent.CardDestroyed.class).stream().anyMatch(x -> x.uid() == elf.uid), "détruit, puis banni");
    }

    @Test
    void bottomlessTrapHoleAnswersSpecialSummonsButNotYourOwn() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.setCard("Bottomless Trap Hole", 0);
        CardInstance elf = d.hand("Gemini Elf", 0);
        d.ok(0, new Action.NormalSummon(elf.uid, List.of()));
        assertTrue(d.offer(0, hole).isEmpty(), "votre propre Invocation");
        d.settle();
        CardInstance blue = d.grave("Blue-Eyes White Dragon", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Monster Reborn", 1), blue);
        d.passAll();
        assertEquals("ygocraft.select.position", question(d).promptKey());
        d.ok(1, new Action.Select(List.of(0)));                            // Attaque
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, blue.zone());
    }

    // ------------------------------------------------------------------ Nutrient Z

    @Test
    void nutrientZGains4000BeforeABigHit() {
        RealDuel d = new RealDuel();
        CardInstance z = d.setCard("Nutrient Z", 0);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(blue.uid, Action.DeclareAttack.DIRECT));
        assertTrue(d.offer(0, z).isEmpty(), "pas avant le calcul des dommages");
        for (int i = 0; i < 10 && d.offer(0, z).isEmpty(); i++) d.ok(d.decision().player(), new Action.Pass());
        assertEquals(com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION, d.e.state().damageTiming());
        d.activate(0, z);
        d.settle();
        assertEquals(8000 + 4000 - 3000, d.lp(0));
    }

    @Test
    void nutrientZIsNotOfferedBelow2000() {
        RealDuel d = new RealDuel();
        CardInstance z = d.setCard("Nutrient Z", 0);
        CardInstance celtic = d.monster("Celtic Guardian", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(celtic.uid, Action.DeclareAttack.DIRECT));
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertTrue(d.offer(0, z).isEmpty());
            d.ok(w.player(), new Action.Pass());
        }
        assertEquals(8000 - 1400, d.lp(0));
    }

    @Test
    void nutrientZUnderTheOpponentsSimochiHurts() {
        RealDuel d = new RealDuel();
        CardInstance z = d.setCard("Nutrient Z", 0);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(2, Phase.MAIN1);
        flipUp(d, 1, "Bad Reaction to Simochi");
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.ok(1, new Action.DeclareAttack(blue.uid, Action.DeclareAttack.DIRECT));
        for (int i = 0; i < 10 && d.offer(0, z).isEmpty(); i++) d.ok(d.decision().player(), new Action.Pass());
        d.activate(0, z);
        d.settle();
        assertEquals(8000 - 4000 - 3000, d.lp(0));
    }

    // ------------------------------------------------------------------ Drop Off

    @Test
    void dropOffDiscardsTheCardJustDrawn() {
        RealDuel d = new RealDuel();
        CardInstance drop = d.setCard("Drop Off", 0);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 40 && !(d.e.state().turnNumber() == 2 && d.offer(0, drop).isPresent()); i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.OpenGameState o) d.ok(o.player(), new Action.NextPhase());
            else d.ok(x.player(), new Action.Pass());
        }
        assertEquals(Phase.DRAW, d.e.state().phase());
        int hand = d.e.state().player(1).hand().size();
        CardInstance drawn = d.e.state().card(d.events(DuelEvent.CardDrawn.class).getLast().uid());
        assertEquals(1, drawn.controller());
        d.activate(0, drop);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, drawn.zone(), "la carte piochée");
        assertEquals(hand - 1, d.e.state().player(1).hand().size());
    }

    @Test
    void dropOffIsNotOfferedForAnEffectDraw() {
        RealDuel d = new RealDuel();
        CardInstance drop = d.setCard("Drop Off", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.passAll();
        assertTrue(d.offer(0, drop).isEmpty());
    }

    // ------------------------------------------------------------------ Fiend Comedian

    @Test
    void fiendComedianBothOutcomes() {
        boolean right = false, wrong = false;
        for (long seed = 1; seed <= 12 && !(right && wrong); seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance comedian = d.setCard("Fiend Comedian", 0);
            List<CardInstance> grave = List.of(d.grave("Celtic Guardian", 1), d.grave("Pot of Greed", 1), d.grave("Trap Hole", 1));
            int deck = d.e.state().player(0).deck().size();
            d.activate(0, comedian);
            d.passAll();
            PendingDecision.SelectCards call = question(d);
            assertEquals("ygocraft.select.coin_call", call.promptKey());
            d.ok(0, new Action.Select(List.of(0)));                         // Pile
            d.settle();
            boolean heads = d.events(DuelEvent.CoinTossed.class).getLast().heads();
            if (heads) {
                right = true;
                grave.forEach(c -> assertEquals(ZoneType.BANISHED, c.zone(), "tout le Cimetière adverse, monstres ou non"));
                assertEquals(deck, d.e.state().player(0).deck().size());
            } else {
                wrong = true;
                grave.forEach(c -> assertEquals(ZoneType.GRAVEYARD, c.zone()));
                assertEquals(deck - 3, d.e.state().player(0).deck().size(), "3 cartes de votre Deck au Cimetière");
                assertEquals(4, d.e.state().player(0).graveyard().size(), "les 3 + Fiend Comedian");
            }
        }
        assertTrue(right && wrong, "les deux résultats ont été vus");
    }

    @Test
    void fiendComedianNeedsCardsInTheOpponentsGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance comedian = d.setCard("Fiend Comedian", 0);
        assertTrue(d.offer(0, comedian).isEmpty());
        d.grave("Pot of Greed", 1);
        assertTrue(d.offer(0, comedian).isPresent());
    }

    // ------------------------------------------------------------------ Royal Oppression

    @Test
    void royalOppressionNegatesAnEffectThatSpecialSummonsUsableByEitherPlayer() {
        RealDuel d = new RealDuel();
        CardInstance oppression = d.setCard("Royal Oppression", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, oppression, "activate");
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance blue = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, blue);
        assertTrue(d.offer(0, oppression, "oppress").isEmpty(), "le joueur qui vient d'activer n'a pas la priorité");
        d.activate(1, oppression, "oppress");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, blue.zone(), "Invocation annulée");
        assertEquals(ZoneType.GRAVEYARD, reborn.zone());
        assertEquals(8000 - 800, d.lp(1));
        // l'adversaire du contrôleur peut aussi l'utiliser
        d.advanceTo(4, Phase.MAIN1);
        CardInstance reborn2 = d.hand("Monster Reborn", 1);
        d.activate(1, reborn2, blue);
        d.activate(0, oppression, "oppress");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, blue.zone());
        assertEquals(8000 - 800, d.lp(0), "payé par le joueur qui l'utilise");
    }

    @Test
    void royalOppressionIgnoresEffectsThatDoNotSpecialSummon() {
        RealDuel d = new RealDuel();
        CardInstance oppression = d.setCard("Royal Oppression", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, oppression, "activate");
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Pot of Greed", 0));
        assertTrue(d.offer(1, oppression, "oppress").isEmpty());
    }

    @Test
    void royalOppressionNegatesASpecialSummonByProcedureAndCanBeActivatedForIt() {
        RealDuel d = new RealDuel();
        for (int i = 0; i < 3; i++) d.grave("Summoned Skull", 0);
        CardInstance oppression = d.setCard("Royal Oppression", 1);
        CardInstance necro = d.hand("Dark Necrofear", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.ProcedureSummon(necro.uid, List.of(), Action.ANY_ZONE));
        while (d.decision() instanceof PendingDecision.SelectCards q && q.player() == 0)
            d.ok(0, new Action.Select(q.candidates().subList(0, q.min())));
        assertTrue(d.offer(1, oppression, "activate").isPresent());
        d.activate(1, oppression, "stop");                                  // activée directement en réponse
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, necro.zone());
        assertEquals(8000 - 800, d.lp(1));
        CardInstance normal = d.hand("Gemini Elf", 0);
        d.ok(0, new Action.NormalSummon(normal.uid, List.of()));
        assertTrue(d.offer(1, oppression, "oppress").isEmpty(), "une Invocation Normale n'est pas concernée");
    }

    // ------------------------------------------------------------------ Last Turn

    /** Le joueur 0 (1000 LP) active Last Turn pendant le tour 2, en réponse à une Invocation du joueur 1. */
    static RealDuel lastTurn(String keptName, String challengerName) {
        RealDuel d = new RealDuel();
        CardInstance last = d.setCard("Last Turn", 0);
        d.monster(keptName, 0);
        d.monster("Celtic Guardian", 0);
        d.setCard("Trap Hole", 0);
        d.monster("Beaver Warrior", 1);
        if (challengerName != null) d.deck(challengerName, 1);
        d.e.state().setLifePoints(0, 1000);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(d.hand("Beaver Warrior", 1).uid, List.of()));
        d.activate(0, last);
        d.passAll();
        PendingDecision.SelectCards keep = question(d);
        assertEquals("ygocraft.select.last_turn_keep", keep.promptKey());
        CardInstance kept = d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals(keptName)).getFirst();
        d.ok(0, new Action.Select(List.of(kept.uid)));
        PendingDecision.SelectCards pick = question(d);
        assertEquals(1, pick.player());
        assertEquals("ygocraft.select.last_turn_challenger", pick.promptKey());
        assertTrue(d.e.state().player(1).hand().isEmpty(), "choisi APRÈS l'envoi au Cimetière (EDOPro)");
        int choice = pick.candidates().getFirst();
        if (challengerName != null)
            choice = pick.candidates().stream().filter(u -> d.e.state().card(u).data.name().equals(challengerName)).findFirst().orElseThrow();
        d.ok(1, new Action.Select(List.of(choice)));
        d.settle();
        return d;
    }

    @Test
    void lastTurnClearsEverythingAndTheKeptMonsterWinsItsBattle() {
        RealDuel d = lastTurn("Blue-Eyes White Dragon", null);              // Beaver Warrior (1200) contre 3000
        assertEquals(1, d.e.state().player(0).monsters().size());
        assertTrue(d.e.state().player(1).monsters().isEmpty(), "le monstre du Deck est détruit au combat");
        assertTrue(d.e.state().player(0).hand().isEmpty() && d.e.state().player(1).hand().isEmpty(), "mains vidées");
        assertEquals(1000, d.lp(0), "pas de dommages de combat");
        assertEquals(8000, d.lp(1));
        assertFalse(d.e.state().isOver());
        for (int i = 0; i < 50 && !d.e.state().isOver(); i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.OpenGameState o) d.ok(o.player(), new Action.NextPhase()); else d.settle();
        }
        assertEquals(2, d.e.state().turnNumber());
        assertEquals(0, d.e.state().winner());
        assertEquals("last_turn", d.e.state().endReason());
    }

    @Test
    void lastTurnTheOpponentsChallengerCanWin() {
        RealDuel d = lastTurn("Celtic Guardian", "Tri-Horned Dragon");
        assertTrue(d.e.state().player(0).monsters().isEmpty());
        for (int i = 0; i < 50 && !d.e.state().isOver(); i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.OpenGameState o) d.ok(o.player(), new Action.NextPhase()); else d.settle();
        }
        assertEquals(1, d.e.state().winner());
        assertEquals(2, d.e.state().turnNumber(), "à l'End Phase de CE tour");
    }

    @Test
    void lastTurnEqualMonstersMeanADraw() {
        RealDuel d = lastTurn("Beaver Warrior", null);                       // 1200 contre 1200 : les deux détruits
        assertTrue(d.e.state().player(0).monsters().isEmpty() && d.e.state().player(1).monsters().isEmpty());
        for (int i = 0; i < 50 && !d.e.state().isOver(); i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.OpenGameState o) d.ok(o.player(), new Action.NextPhase()); else d.settle();
        }
        assertEquals(2, d.e.state().winner());
        assertEquals("last_turn_draw", d.e.state().endReason());
    }

    @Test
    void lastTurnOnlyOnTheOpponentsTurnAt1000OrLess() {
        RealDuel d = new RealDuel();
        CardInstance last = d.setCard("Last Turn", 0);
        d.monster("Celtic Guardian", 0);
        d.e.state().setLifePoints(0, 1000);
        assertTrue(d.offer(0, last).isEmpty(), "votre propre tour");
        d.e.state().setLifePoints(0, 1100);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(d.hand("Beaver Warrior", 1).uid, List.of()));
        assertTrue(d.offer(0, last).isEmpty(), "plus de 1000 LP");
    }
}
