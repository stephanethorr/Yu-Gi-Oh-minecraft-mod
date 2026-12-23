package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.PotdBatchATest.answer;
import static com.ygocraft.core.PotdBatchATest.procedure;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** Force of the Breaker : un test par carte (Ruby Carbuncle et Crystal Beacon : déjà testées avec les promos HL05). */
class FotbBatchTest {

    private static CardInstance at(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    private static CardInstance stored(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.SPELL_TRAP_ZONE, p, d.e.state().player(p).freeSpellTrapZone());
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    /** Magie/Piège Continu(e) déjà face recto. */
    private static CardInstance active(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    private static CardInstance field(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.FIELD_ZONE, p, 0);
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    private static boolean summon(RealDuel d, int p, CardInstance c, CardInstance... tributes) {
        return d.submit(p, new Action.NormalSummon(c.uid, java.util.Arrays.stream(tributes).map(t -> t.uid).toList(), Action.ANY_ZONE)).accepted();
    }

    /** Invocation Normale (tour 1) puis tout se règle, déclencheurs obligatoires compris. */
    private static void play(RealDuel d, CardInstance c, CardInstance... tributes) {
        assertTrue(summon(d, 0, c, tributes), "Invocation refusée");
        d.settle();
    }

    private static void toEnd(RealDuel d, int turn) {
        d.advanceTo(turn, Phase.END);
        d.settle();
    }

    // ------------------------------------------------------------------ Crystal Beasts

    @Test
    void amethystCatAttacksDirectlyForHalfAndBecomesASpell() {
        RealDuel d = new RealDuel();
        CardInstance cat = d.monster("Crystal Beast Amethyst Cat", 0);
        d.monster("Summoned Skull", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.toBattle(3);
        attack(d, 0, cat, null);
        d.settle();
        assertEquals(8000 - 600, d.lp(1));
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cat));
    }

    @Test
    void emeraldTortoiseTurnsAnAttackerToDefense() {
        RealDuel d = new RealDuel();
        CardInstance tortoise = d.monster("Crystal Beast Emerald Tortoise", 0), beaver = d.monster("Beaver Warrior", 0);
        d.toBattle(3);
        attack(d, 0, beaver, null);
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, tortoise, beaver);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, at(d, beaver).position());
    }

    @Test
    void topazTigerGains400WhenAttackingAMonster() {
        RealDuel d = new RealDuel();
        CardInstance tiger = d.monster("Crystal Beast Topaz Tiger", 0), foe = d.monster("La Jinn the Mystical Genie of the Lamp", 1);
        d.toBattle(3);
        attack(d, 0, tiger, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));      // 1600 + 400 > 1800
        assertEquals(8000 - 200, d.lp(1));
    }

    @Test
    void amberMammothTakesTheAttack() {
        RealDuel d = new RealDuel();
        CardInstance mammoth = d.monster("Crystal Beast Amber Mammoth", 0), cat = d.monster("Crystal Beast Amethyst Cat", 0);
        CardInstance atk = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, 1, atk, cat);
        fire(d, mammoth, "mammoth");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cat));
        assertEquals(ZoneType.GRAVEYARD, zone(d, atk));
    }

    @Test
    void cobaltEaglePutsACrystalBeastOnTop() {
        RealDuel d = new RealDuel();
        CardInstance eagle = d.monster("Crystal Beast Cobalt Eagle", 0), cat = stored(d, "Crystal Beast Amethyst Cat", 0);
        d.activate(0, eagle, cat);
        d.settle();
        assertEquals("Crystal Beast Amethyst Cat", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void sapphirePegasusStoresACrystalBeast() {
        RealDuel d = new RealDuel();
        CardInstance pegasus = d.hand("Crystal Beast Sapphire Pegasus", 0), cat = d.grave("Crystal Beast Amethyst Cat", 0);
        assertTrue(summon(d, 0, pegasus));
        fire(d, pegasus, "pegasus");
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cat));
        assertTrue(at(d, cat).isFaceUp());
    }

    @Test
    void rareValueSendsOneAndDrawsTwo() {
        RealDuel d = new RealDuel();
        CardInstance rare = d.hand("Rare Value", 0);
        stored(d, "Crystal Beast Amethyst Cat", 0);
        stored(d, "Crystal Beast Amber Mammoth", 0);
        int hand = d.handSize(0);
        d.activate(0, rare);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertEquals(2, d.graveSize(0));      // la Magie et le Crystal Beast
    }

    @Test
    void crystalBlessingStoresTwoFromTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance bless = d.hand("Crystal Blessing", 0), a = d.grave("Crystal Beast Amethyst Cat", 0), b = d.grave("Crystal Beast Amber Mammoth", 0);
        d.activate(0, bless, a, b);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, a));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, b));
    }

    @Test
    void crystalAbundanceWipesTheFieldAndRevives() {
        RealDuel d = new RealDuel();
        CardInstance abundance = d.hand("Crystal Abundance", 0), foe = d.monster("Summoned Skull", 1);
        for (String n : List.of("Amethyst Cat", "Amber Mammoth", "Topaz Tiger", "Cobalt Eagle")) stored(d, "Crystal Beast " + n, 0);
        d.activate(0, abundance);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(1, d.e.state().player(0).monsters().size(), "autant que de cartes adverses envoyées");
    }

    @Test
    void crystalPromiseRevivesAStoredBeast() {
        RealDuel d = new RealDuel();
        CardInstance promise = d.hand("Crystal Promise", 0), cat = stored(d, "Crystal Beast Amethyst Cat", 0);
        d.activate(0, promise, cat);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cat));
    }

    @Test
    void crystalRaigekiDestroysACard() {
        RealDuel d = new RealDuel();
        CardInstance raigeki = d.setCard("Crystal Raigeki", 0), cat = stored(d, "Crystal Beast Amethyst Cat", 0), foe = d.monster("Summoned Skull", 1);
        d.activate(0, raigeki, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cat));
    }

    @Test
    void lastResortActivatesRainbowRuins() {
        RealDuel d = new RealDuel();
        CardInstance resort = d.setCard("Last Resort", 0), ruins = d.deck("Ancient City - Rainbow Ruins", 0), atk = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, 1, atk, null);
        d.activate(0, resort);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, ruins));
    }

    @Test
    void rainbowRuinsDrawsAndRevivesWithFiveCrystals() {
        RealDuel d = new RealDuel();
        CardInstance ruins = field(d, "Ancient City - Rainbow Ruins", 0), cat = stored(d, "Crystal Beast Amethyst Cat", 0);
        for (String n : List.of("Amber Mammoth", "Topaz Tiger", "Cobalt Eagle", "Emerald Tortoise")) stored(d, "Crystal Beast " + n, 0);
        int hand = d.handSize(0);
        d.activate(0, ruins, "ruins_draw");
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        d.activate(0, ruins, "ruins_call", cat);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cat));
    }

    @Test
    void rainbowRuinsHalvesDamage() {
        RealDuel d = new RealDuel();
        CardInstance ruins = field(d, "Ancient City - Rainbow Ruins", 0), atk = d.monster("Summoned Skull", 1);
        stored(d, "Crystal Beast Amethyst Cat", 0);
        stored(d, "Crystal Beast Amber Mammoth", 0);
        d.toBattle(2);
        attack(d, 1, atk, null);
        d.activate(0, ruins, "halve");
        d.settle();
        assertEquals(8000 - 1250, d.lp(0));
    }

    // ------------------------------------------------------------------ Volcanic

    @Test
    void volcanicRocketFetchesAnAccelerator() {
        RealDuel d = new RealDuel();
        CardInstance rocket = d.hand("Volcanic Rocket", 0), acc = d.deck("Blaze Accelerator", 0);
        assertTrue(summon(d, 0, rocket));
        fire(d, rocket, "rocket");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, acc));
    }

    @Test
    void doomfireSummonsThroughTriBlazeAndSweeps() {
        RealDuel d = new RealDuel();
        CardInstance doom = d.hand("Volcanic Doomfire", 0), tri = active(d, "Tri-Blaze Accelerator", 0);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(procedure(d, 0, doom, tri).accepted() || d.decision() instanceof PendingDecision.SelectCards);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, doom));
        d.toBattle(3);
        attack(d, 0, doom, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(8000 - 1800 - 500, d.lp(1));
    }

    @Test
    void volcanicShellFetchesItsTwin() {
        RealDuel d = new RealDuel();
        CardInstance shell = d.grave("Volcanic Shell", 0), twin = d.deck("Volcanic Shell", 0);
        d.activate(0, shell);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, twin));
        assertEquals(7500, d.lp(0));
    }

    @Test
    void scattershotSweepsWhenFiredByAnAccelerator() {
        RealDuel d = new RealDuel();
        CardInstance acc = active(d, "Blaze Accelerator", 0), shot = d.hand("Volcanic Scattershot", 0);
        d.deck("Volcanic Scattershot", 0);
        d.deck("Volcanic Scattershot", 0);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Summoned Skull", 1);
        d.activate(0, acc, a);
        d.settleOneForTest();
        d.passAll();
        answer(d, "ygocraft.select.send_to_graveyard", shot.uid);
        fire(d, shot, "blazed");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(8000 - 1500, d.lp(1), "500 pour chacun des trois Scattershot");
    }

    @Test
    void volcanicBlasterStacksAVolcanic() {
        RealDuel d = new RealDuel();
        CardInstance blaster = d.monster("Volcanic Blaster", 0), atk = d.monster("Summoned Skull", 1);
        d.deck("Volcanic Slicer", 0);
        d.toBattle(2);
        attack(d, 1, atk, blaster);
        fire(d, blaster, "blaster");
        d.settle();
        assertEquals("Volcanic Slicer", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void volcanicSlicerBurnsThenCannotAttack() {
        RealDuel d = new RealDuel();
        CardInstance slicer = d.monster("Volcanic Slicer", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, slicer);
        d.settle();
        assertEquals(7500, d.lp(1));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(slicer.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void volcanicHammererBurnsPerVolcanic() {
        RealDuel d = new RealDuel();
        CardInstance hammer = d.monster("Volcanic Hammerer", 0);
        d.grave("Volcanic Slicer", 0);
        d.grave("Volcanic Shell", 0);
        d.activate(0, hammer);
        d.settle();
        assertEquals(8000 - 400, d.lp(1));
    }

    @Test
    void soulOfFireBurnsHalfTheBanishedPyro() {
        RealDuel d = new RealDuel();
        CardInstance soul = d.hand("Soul of Fire", 0), pyro = d.deck("Volcanic Hammerer", 0);
        int foe = d.handSize(1);
        d.activate(0, soul);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, pyro));
        assertEquals(8000 - 1200, d.lp(1));
        assertEquals(foe + 1, d.handSize(1));
    }

    @Test
    void blazeAcceleratorDestroysAndForbidsAttacks() {
        RealDuel d = new RealDuel();
        CardInstance acc = active(d, "Blaze Accelerator", 0), shell = d.hand("Volcanic Shell", 0), me = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, acc, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, shell));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(me.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void triBlazeNeedsABlazeAndBurns500() {
        RealDuel d = new RealDuel();
        CardInstance tri = d.hand("Tri-Blaze Accelerator", 0);
        assertFalse(d.canUse(0, tri));
        CardInstance acc = active(d, "Blaze Accelerator", 0);
        d.hand("Volcanic Hammerer", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, tri);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, acc));
        d.activate(0, tri, "tri_blaze", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(7500, d.lp(1));
    }

    @Test
    void wildFireClearsTheBoardAndLeavesAToken() {
        RealDuel d = new RealDuel();
        CardInstance fire = d.hand("Wild Fire", 0), acc = active(d, "Blaze Accelerator", 0), foe = d.monster("Summoned Skull", 1);
        d.activate(0, fire);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, acc));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertNotNull(d.onField(0, "Wild Fire Token"));
        assertEquals(7500, d.lp(0));
    }

    @Test
    void firewallStopsADirectAttack() {
        RealDuel d = new RealDuel();
        CardInstance wall = active(d, "Firewall", 0), pyro = d.grave("Volcanic Shell", 0), atk = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, atk, null);
        d.activate(0, wall, "firewall");
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, pyro));
    }

    @Test
    void volcanicRechargeShufflesBack() {
        RealDuel d = new RealDuel();
        CardInstance recharge = d.setCard("Volcanic Recharge", 0);
        d.grave("Volcanic Shell", 0);
        d.grave("Volcanic Slicer", 0);
        d.activate(0, recharge);
        answer(d, "ygocraft.select.return_to_deck", d.e.state().player(0).graveyard().stream().mapToInt(c -> c.uid).boxed().toArray(Integer[]::new));
        d.settle();
        assertEquals(1, d.graveSize(0));
    }

    // ------------------------------------------------------------------ hérauts

    private static void herald(String card, String field) {
        RealDuel d = new RealDuel();
        CardInstance c = d.hand(card, 0), f = d.deck(field, 0);
        d.activate(0, c);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        assertEquals(ZoneType.HAND, zone(d, f));
    }

    private static void boundToField(String card) {
        RealDuel d = new RealDuel();
        CardInstance c = d.hand(card, 0);
        play(d, c);
        assertEquals(ZoneType.GRAVEYARD, zone(d, c), "détruite sans son Terrain");
    }

    @Test void captainGold() { herald("Elemental HERO Captain Gold", "Skyscraper"); boundToField("Elemental HERO Captain Gold"); }
    @Test void gravekeepersCommandant() { herald("Gravekeeper's Commandant", "Necrovalley"); }
    @Test void warriorOfAtlantis() { herald("Warrior of Atlantis", "A Legendary Ocean"); }
    @Test void destroyersaurus() { herald("Destroyersaurus", "Jurassic World"); }
    @Test void zeradias() { herald("Zeradias, Herald of Heaven", "The Sanctuary in the Sky"); boundToField("Zeradias, Herald of Heaven"); }
    @Test void archfiendGeneral() { herald("Archfiend General", "Pandemonium"); boundToField("Archfiend General"); }
    @Test void harpieQueen() {
        herald("Harpie Queen", "Harpies' Hunting Ground");
        RealDuel d = new RealDuel();
        CardInstance q = d.monster("Harpie Queen", 0);
        assertTrue(com.ygocraft.engine.effect.Filters.hasName(q, "Harpie Lady"));
    }

    // ------------------------------------------------------------------ Sky Scourges et autres monstres

    @Test
    void enriseBanishesFourThenAMonster() {
        RealDuel d = new RealDuel();
        CardInstance enrise = d.hand("Sky Scourge Enrise", 0), foe = d.monster("Summoned Skull", 1);
        for (int i = 0; i < 3; i++) d.grave("Shining Angel", 0);
        d.grave("Archfiend General", 0);
        assertTrue(procedure(d, 0, enrise).accepted());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, enrise));
        d.activate(0, enrise);
        answer(d, "ygocraft.select.banish_field", foe.uid);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
    }

    @Test
    void norlerasSendsEverythingThenDraws() {
        RealDuel d = new RealDuel();
        CardInstance norleras = d.hand("Sky Scourge Norleras", 0), foe = d.monster("Summoned Skull", 1);
        d.grave("Shining Angel", 0);
        for (int i = 0; i < 3; i++) d.grave("Archfiend General", 0);
        assertTrue(procedure(d, 0, norleras).accepted());
        d.settle();
        d.activate(0, norleras);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, norleras));
        assertEquals(1, d.handSize(0));
        assertEquals(0, d.handSize(1));
        assertEquals(7000, d.lp(0));
    }

    @Test
    void invicilNegatesSpellsAfterALightFairyTribute() {
        RealDuel d = new RealDuel();
        CardInstance invicil = d.hand("Sky Scourge Invicil", 0), angel = d.monster("Shining Angel", 0), hole = d.hand("Dark Hole", 0);
        play(d, invicil, angel);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, invicil), "Magie annulée");
    }

    @Test
    void goeGoeMakesAFullHandDiscardTwo() {
        RealDuel d = new RealDuel();
        CardInstance goe = d.monster("Goe Goe the Gallant Ninja", 0);
        for (int i = 0; i < 5; i++) d.hand("Beaver Warrior", 1);
        d.toBattle(3);
        int hand = d.handSize(1);
        attack(d, 0, goe, null);
        d.settle();
        assertEquals(hand - 2, d.handSize(1));
    }

    @Test
    void meiKouDestroysAContinuousCard() {
        RealDuel d = new RealDuel();
        CardInstance mei = d.monster("Mei-Kou, Master of Barriers", 0), target = active(d, "Field Barrier", 1);
        d.activate(0, mei, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
    }

    @Test
    void raizaPutsACardOnTopOfTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance raiza = d.hand("Raiza the Storm Monarch", 0), fodder = d.monster("Beaver Warrior", 0), foe = d.monster("Summoned Skull", 1);
        assertTrue(summon(d, 0, raiza, fodder));
        fire(d, raiza, "raiza", foe);
        d.settle();
        assertEquals("Summoned Skull", d.e.state().player(1).deck().getFirst().data.name());
    }

    @Test
    void diabolosControlsTheOpposingDraw() {
        RealDuel d = new RealDuel();
        d.monster("Diabolos, King of the Abyss", 0);
        CardInstance top = d.hand("Summoned Skull", 1);
        d.e.state().moveCard(top, ZoneType.DECK, 1, 0);
        d.ok(0, new Action.NextPhase());
        d.e.state();
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.top_or_bottom")); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
        PendingDecision.SelectCards q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(List.of(1)));
        d.settle();
        assertEquals("Summoned Skull", d.e.state().player(1).deck().getLast().data.name());
    }

    @Test
    void lichLordReturnsWhenTributedByAnEffect() {
        RealDuel d = new RealDuel();
        CardInstance lich = d.monster("Lich Lord, King of the Underworld", 0), virus = d.setCard("Eradicator Epidemic Virus", 0);
        CardInstance fodder = d.hand("Lich Lord, King of the Underworld", 0);
        assertFalse(summon(d, 0, fodder, d.monster("Beaver Warrior", 0)), "Sacrifice DARK seulement");
        d.monster("Beaver Warrior", 1);
        CardInstance share = d.hand("Share the Pain", 0);
        d.activate(0, share);
        answer(d, "ygocraft.select.tribute", lich.uid);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, lich));
        assertNotNull(virus);
    }

    @Test
    void prometheusGrowsFromBanishedDarks() {
        RealDuel d = new RealDuel();
        CardInstance p = d.hand("Prometheus, King of the Shadows", 0);
        d.grave("Summoned Skull", 0);
        d.grave("Summoned Skull", 0);
        assertTrue(summon(d, 0, p));
        answer(d, "ygocraft.select.banish_graveyard", d.e.state().player(0).graveyard().stream().mapToInt(c -> c.uid).boxed().toArray(Integer[]::new));
        d.settle();
        assertEquals(2000, d.atk(p));
    }

    @Test
    void mistArchfiendSummonsFreeThenDies() {
        RealDuel d = new RealDuel();
        CardInstance mist = d.hand("Mist Archfiend", 0);
        assertTrue(summon(d, 0, mist));
        d.settle();
        toEnd(d, 1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mist));
        assertEquals(7000, d.lp(0));
    }

    @Test
    void plagueWolfDoublesThenDies() {
        RealDuel d = new RealDuel();
        CardInstance wolf = d.monster("Plague Wolf", 0);
        d.activate(0, wolf);
        d.settle();
        assertEquals(2000, d.atk(wolf));
        toEnd(d, 1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
    }

    @Test
    void recurringNightmareGetsTwoZeroDefDarks() {
        RealDuel d = new RealDuel();
        CardInstance n = d.hand("Recurring Nightmare", 0), a = d.grave("Mist Archfiend", 0), b = d.grave("Mist Archfiend", 0);
        d.activate(0, n, a, b);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    @Test
    void swordOfDarkRitesReturnsWhenItsHostIsTributed() {
        RealDuel d = new RealDuel();
        CardInstance host = d.monster("Summoned Skull", 0), sword = d.hand("Sword of Dark Rites", 0), monarch = d.hand("Raiza the Storm Monarch", 0);
        d.activate(0, sword, host);
        d.settle();
        assertEquals(2900, d.atk(host));
        assertTrue(summon(d, 0, monarch, host));
        fire(d, monarch, "raiza", monarch);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, sword));
    }

    @Test
    void eradicatorVirusDestroysTheDeclaredType() {
        RealDuel d = new RealDuel();
        CardInstance virus = d.setCard("Eradicator Epidemic Virus", 0), dark = d.monster("Dark Magician", 0);
        CardInstance spell = d.hand("Dark Hole", 1), trap = d.setCard("Trap Hole", 1);
        d.ok(0, new Action.Activate(virus.uid, "activate", List.of()));
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards s; i++)
            d.ok(s.player(), new Action.Select(s.optionKeys().isEmpty() ? List.of(dark.uid) : List.of(0)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
    }

    @Test
    void rockLizardNeedsOnePhantomBeastAndBurns() {
        RealDuel d = new RealDuel();
        CardInstance lizard = d.hand("Phantom Beast Rock-Lizard", 0), gazelle = d.monster("Gazelle the King of Mythical Beasts", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        play(d, lizard, gazelle);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lizard));
        d.toBattle(3);
        attack(d, 0, lizard, foe);
        d.settle();
        assertEquals(8000 - 1000 - 500, d.lp(1));
    }

    @Test
    void wingedRhynosEscapesATrap() {
        RealDuel d = new RealDuel();
        CardInstance rhynos = d.monster("Winged Rhynos", 0), trap = d.setCard("Jar of Greed", 1);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 10 && !d.canUse(1, trap); i++) d.settleOneForTest();
        d.activate(1, trap);
        d.activate(0, rhynos);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, rhynos));
    }

    // ------------------------------------------------------------------ Magies et Pièges Continus

    @Test
    void seismicCrasherTwicePerTurn() {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster("Seismic Crasher", 0);
        for (int i = 0; i < 3; i++) active(d, "Firewall", 0);
        for (int i = 0; i < 2; i++) {
            d.activate(0, s);
            d.settle();
        }
        assertEquals(7000, d.lp(1));
        assertFalse(d.canUse(0, s));
    }

    @Test
    void dwellerGrowsWithContinuousSpells() {
        RealDuel d = new RealDuel();
        CardInstance dw = d.monster("Dweller in the Depths", 0);
        active(d, "Field Barrier", 0);
        stored(d, "Crystal Beast Amethyst Cat", 0);
        assertEquals(2100, d.atk(dw));
    }

    @Test
    void magnaSlashDestroysASpellTrap() {
        RealDuel d = new RealDuel();
        CardInstance magna = d.monster("Magna-Slash Dragon", 0), fuel = active(d, "Field Barrier", 0), target = d.setCard("Trap Hole", 1);
        d.activate(0, magna);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fuel));
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
    }

    @Test
    void graviCrushDestroysAMonster() {
        RealDuel d = new RealDuel();
        CardInstance gravi = d.monster("Gravi-Crush Dragon", 0), fuel = active(d, "Field Barrier", 0), foe = d.monster("Summoned Skull", 1);
        d.activate(0, gravi, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fuel));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void luckyIronAxeDrawsWhenTheOpponentDestroysIt() {
        RealDuel d = new RealDuel();
        CardInstance axe = d.hand("Lucky Iron Axe", 0), me = d.monster("Beaver Warrior", 0), mst = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, axe, me);
        d.settle();
        assertEquals(1700, d.atk(me));
        int hand = d.handSize(0);
        d.ok(0, new Action.NextPhase());
        d.untilOffered(1, mst);
        d.activate(1, mst, axe);
        d.settle();
        assertTrue(d.handSize(0) > hand);
    }

    @Test
    void tornadoNeedsThreeSpellTraps() {
        RealDuel d = new RealDuel();
        CardInstance tornado = d.hand("Tornado", 0), a = d.setCard("Trap Hole", 1);
        d.setCard("Trap Hole", 1);
        assertFalse(d.canUse(0, tornado));
        d.setCard("Trap Hole", 1);
        d.activate(0, tornado, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void fieldBarrierLocksFieldSpells() {
        RealDuel d = new RealDuel();
        CardInstance umi = field(d, "Umi", 0), barrier = d.hand("Field Barrier", 0), other = d.hand("Skyscraper", 0), mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, barrier);
        d.settle();
        assertFalse(d.canUse(0, other));
        d.activate(0, mst, umi);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, umi));
    }

    @Test
    void aCellDeviceAddsACounterEachStandby() {
        RealDuel d = new RealDuel();
        active(d, "\"A\" Cell Breeding Device", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1, d.e.viewFor(0).markersOf(foe.uid).stream().filter(m -> m.key().equals(EffectContext.A_COUNTER)).mapToInt(m -> m.value()).sum());
    }

    @Test
    void aZoneWeakensMonstersFightingAliens() {
        RealDuel d = new RealDuel();
        field(d, "Otherworld - The \"A\" Zone", 0);
        CardInstance alien = d.monster("Alien Hunter", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, 0, alien, foe);
        d.settle();
        assertEquals(8000 - (1600 - 900), d.lp(1), "Beaver Warrior 1200 − 300");
    }

    @Test
    void triggeredSummonLetsBothPlayersSummon() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Triggered Summon", 0), mine = d.hand("Beaver Warrior", 0), his = d.hand("Beaver Warrior", 1);
        CardInstance special = d.hand("Cyber Dragon", 1);
        d.monster("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(procedure(d, 1, special).accepted());
        d.untilOffered(0, trap);
        d.activate(0, trap);
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s && s.optionKeys().isEmpty())
                d.ok(s.player(), new Action.Select(s.candidates().subList(0, 1)));
            else d.settleOneForTest();
        }
        assertEquals(2, d.e.state().player(0).monsters().size());
        assertEquals(2, d.e.state().player(1).monsters().size());
    }

    @Test
    void terribleDealPunishesASpell() {
        RealDuel d = new RealDuel();
        CardInstance deal = d.setCard("Terrible Deal", 0), pot = d.hand("Pot of Greed", 1);
        d.hand("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        int hand = d.handSize(1);
        d.activate(1, pot);
        d.activate(0, deal);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(hand - 1 - 1 + 2, d.handSize(1));
    }

    // ------------------------------------------------------------------ Six Samurai et Pièges

    @Test
    void breakthroughOpensDirectAttacks() {
        RealDuel d = new RealDuel();
        CardInstance card = d.setCard("Breakthrough!", 0), first = d.monster("The Six Samurai - Zanji", 0), second = d.monster("The Six Samurai - Zanji", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, card, first);
        d.settle();
        d.toBattle(3);
        attack(d, 0, first, foe);
        d.settle();
        attack(d, 0, second, null);
        d.settle();
        assertEquals(8000 - 600 - 1800, d.lp(1));
    }

    @Test
    void backsToTheWallRevivesDifferentSamurai() {
        RealDuel d = new RealDuel();
        CardInstance wall = d.setCard("Backs to the Wall", 0);
        d.grave("The Six Samurai - Zanji", 0);
        d.grave("The Six Samurai - Zanji", 0);
        d.activate(0, wall);
        d.settle();
        assertEquals(100, d.lp(0));
        assertEquals(1, d.e.state().player(0).monsters().size(), "noms différents");
    }

    @Test
    void introductionToGallantryNeedsFiveCards() {
        RealDuel d = new RealDuel();
        CardInstance card = d.setCard("Introduction to Gallantry", 0);
        for (int i = 0; i < 5; i++) d.hand("Beaver Warrior", 1);
        int hand = d.handSize(1);
        d.activate(0, card);
        d.settle();
        assertEquals(hand - 1, d.handSize(1));
    }

    @Test
    void secretsOfTheGallantDiscardsOnDamage() {
        RealDuel d = new RealDuel();
        CardInstance card = d.setCard("Secrets of the Gallant", 0), me = d.monster("Beaver Warrior", 0);
        for (int i = 0; i < 3; i++) d.hand("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, card, me);
        d.settle();
        d.toBattle(3);
        int hand = d.handSize(1);
        attack(d, 0, me, null);
        d.settle();
        assertEquals(hand - 2, d.handSize(1));
    }

    @Test
    void radiantMirrorForceSweepsThreeAttackers() {
        RealDuel d = new RealDuel();
        CardInstance force = d.setCard("Radiant Mirror Force", 0);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Beaver Warrior", 1), c = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, 1, a, null);
        d.activate(0, force);
        d.settle();
        for (CardInstance m : List.of(a, b, c)) assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }

    @Test
    void hardSellinGoblinBouncesASpellTrap() {
        RealDuel d = new RealDuel();
        active(d, "Hard-sellin' Goblin", 0);
        CardInstance me = d.monster("Beaver Warrior", 0), set = d.setCard("Trap Hole", 1);
        d.toBattle(3);
        attack(d, 0, me, null);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, set));
    }

    @Test
    void hardSellinZombieBuriesAGraveCard() {
        RealDuel d = new RealDuel();
        active(d, "Hard-sellin' Zombie", 0);
        CardInstance me = d.monster("Beaver Warrior", 0), dead = d.grave("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, 0, me, null);
        d.settle();
        assertTrue(d.e.state().player(1).graveyard().isEmpty());
        assertEquals("Summoned Skull", d.e.state().player(1).deck().getLast().data.name());
    }

    @Test
    void massHypnosisBorrowsMarkedMonsters() {
        RealDuel d = new RealDuel();
        CardInstance hypno = d.setCard("Mass Hypnosis", 0), foe = d.monster("Summoned Skull", 1);
        d.monster("Alien Grey", 0);
        active(d, "\"A\" Cell Breeding Device", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, hypno, foe);
        d.settle();
        assertEquals(0, at(d, foe).controller());
        toEnd(d, 3);
        assertEquals(ZoneType.GRAVEYARD, zone(d, hypno));
    }

    @Test
    void gemFlashBurnsPerContinuousSpell() {
        RealDuel d = new RealDuel();
        active(d, "Gem Flash Energy", 0);
        active(d, "Field Barrier", 0);
        stored(d, "Crystal Beast Amethyst Cat", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(8000 - 600, d.lp(1));
    }
}
