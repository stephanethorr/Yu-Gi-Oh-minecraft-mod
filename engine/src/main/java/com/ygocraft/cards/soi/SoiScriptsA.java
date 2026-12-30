package com.ygocraft.cards.soi;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1;
import static com.ygocraft.cards.sod.SodScriptsA.faceUp;
import static com.ygocraft.cards.soi.SoiScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** SOI, lot A : cartes sur des primitives existantes (auras, recherches, Rituels, princesses, Cyber Laser Dragon, Pièges simples). */
final class SoiScriptsA {
    private SoiScriptsA() {}

    // ------------------------------------------------------------------ aides de l'extension

    static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    static int named(List<CardInstance> cards, String name) { return (int) cards.stream().filter(c -> Filters.hasName(c, name)).count(); }

    static boolean standbyOf(EffectContext ctx, DuelEvent e, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == player;
    }

    /** Cette carte vient d'infliger des dommages de combat à l'adversaire. */
    static boolean dealtDamage(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent() && b.amount() > 0;
    }

    /** Ce monstre vient de détruire au combat un monstre de l'adversaire (envoyé au Cimetière). */
    static boolean killed(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUp(ctx.source())
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent());
    }

    static EffectDefinition onlyProperly() {
        return EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build();
    }

    static EffectDefinition cannotNormalSummon() {
        return EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build();
    }

    static EffectDefinition selfAtk(java.util.function.ToIntFunction<EffectContext> atk) {
        return EffectDefinition.builder("atk", EffectType.CONTINUOUS).scalingAura(Filters.self(), atk, ctx -> 0).build();
    }

    /** « Special Summon 1 {@code name} from your hand, Deck (or GY) » d'un monstre qui ne vient que par cette carte. */
    static EffectDefinition.Builder summonsProperly(EffectDefinition.Builder b, String name, boolean graveyard) {
        return b.specialSummons().condition(ctx -> !found(ctx, name, graveyard).isEmpty()).resolve(ctx -> summonProperly(ctx, name, graveyard));
    }

    static List<CardInstance> found(EffectContext ctx, String name, boolean graveyard) {
        List<CardInstance> all = new ArrayList<>(me(ctx).hand());
        all.addAll(me(ctx).deck());
        if (graveyard && !ctx.graveyardLocked()) all.addAll(me(ctx).graveyard());
        return all.stream().filter(c -> Filters.hasName(c, name) && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    static void summonProperly(EffectContext ctx, String name, boolean graveyard) {
        List<CardInstance> options = found(ctx, name, graveyard);
        if (options.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
        CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        boolean fromDeck = m.zone() == ZoneType.DECK;
        ctx.specialSummonProperly(m, ctx.controller(), ctx.choosePosition(m));
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    /** « Tribute N "Cyber Dragon"(s) » */
    static EffectParts.Cost tributeCyberDragons(int n) {
        return EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                .filter(c -> Filters.hasName(c, "Cyber Dragon")).toList(), n, (ctx, chosen) -> chosen.forEach(ctx::tribute));
    }

    private static List<CardInstance> sameNameInDeck(EffectContext ctx, CardInstance c) {
        String name = Filters.nameOf(c);
        return me(ctx).deck().stream().filter(d -> Filters.hasName(d, name)).toList();
    }

    private static Targeting myMonsterWithACopyInDeck() {
        return Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()).and((ctx, c) -> !sameNameInDeck(ctx, c).isEmpty()));
    }

    private static List<CardInstance> otherCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()).toList();
    }

    private static boolean mayReturn(EffectContext ctx) {
        return ctx.state().allCards().stream().noneMatch(c -> c.controller() == ctx.controller() && c.zone().isOnField()
                && (c.zone() != ZoneType.MONSTER_ZONE || c.isFaceUp() && Filters.hasName(c, "Treeborn Frog")));
    }

    private static CardInstance lostInBattle(EffectContext ctx) {
        return ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle())
                .map(e -> ctx.state().card(((DuelEvent.CardDestroyed) e).uid()))
                .filter(c -> c != null && c.zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(c) == ctx.controller())
                .findFirst().orElse(null);
    }

    private static int damageTaken(EffectContext ctx) {
        return ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller())
                .mapToInt(e -> ((DuelEvent.BattleDamage) e).amount()).max().orElse(0);
    }

    private static List<CardInstance> condensed(EffectContext ctx) {
        int max = damageTaken(ctx);
        return max <= 0 ? List.of() : me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().atk() >= 0
                && c.data.monster().atk() <= max && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> smallMachines(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.levelAtMost(c, 2) && c.data.monster().hasLevel()
                && ctx.race(c) == MonsterRace.MACHINE && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> extraFusions(EffectContext ctx) {
        return foe(ctx).extraDeck().stream().filter(c -> c.data.monster().frame() == MonsterFrame.FUSION).toList();
    }

    private static List<CardInstance> threeOfAKind(EffectContext ctx) {
        List<CardInstance> grave = me(ctx).graveyard();
        return grave.stream().filter(c -> c.data.isMonster() && named(grave, c.data.name()) >= 3).toList();
    }

    static EffectDefinition.Builder act() { return EffectDefinition.builder("activate", CARD_ACTIVATION); }

    // ------------------------------------------------------------------ cartes

    static void register(CardScriptRegistry r) {
        // Beelze Frog — This card gains 300 ATK for each "T.A.D.P.O.L.E." in your Graveyard.
        add(r, SimpleScript.of(49522489L, selfAtk(ctx -> 300 * named(me(ctx).graveyard(), "T.A.D.P.O.L.E."))));

        // Grass Phantom — This card gains 500 ATK for each "Grass Phantom" in your Graveyard.
        add(r, SimpleScript.of(41249545L, selfAtk(ctx -> 500 * named(me(ctx).graveyard(), "Grass Phantom"))));

        // D.3.S. Frog — A Fusion Summon of this card can only be conducted with the above Fusion Material Monsters (données :
        // aucun substitut). This card gains 500 ATK for each "Treeborn Frog" in your Graveyard.
        r.register(SimpleScript.of(9910360L, selfAtk(ctx -> 500 * named(me(ctx).graveyard(), "Treeborn Frog"))));

        // Machine King Prototype — This card gains 100 ATK and DEF for each Machine-Type monster on the field, except this card.
        java.util.function.ToIntFunction<EffectContext> machines = ctx -> 100 * (int) ctx.state().monstersOnField().stream()
                .filter(c -> c != ctx.source() && c.isFaceUp() && ctx.race(c) == MonsterRace.MACHINE).count();
        add(r, SimpleScript.of(89222931L, EffectDefinition.builder("stats", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), machines, machines).build()));

        // Parasitic Ticky — The ATK and DEF of this card are each equal to the number of tokens on the field x 500.
        java.util.function.ToIntFunction<EffectContext> tokens = ctx -> 500 * (int) ctx.state().monstersOnField().stream()
                .filter(CardInstance::isToken).count();
        add(r, SimpleScript.of(87978805L, EffectDefinition.builder("stats", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), tokens, tokens).build()));

        // Saber Beetle — During battle between this attacking card and a Defense Position monster whose DEF is lower than the
        // ATK of this card, inflict the difference as Battle Damage to your opponent.
        add(r, SimpleScript.of(49645921L, EffectDefinition.builder("pierce", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.PIERCING, Filters.self()).build()));

        // Gokipon — When this card is destroyed by battle and sent to the GY: You can add 1 Insect monster with 1500 or less
        // ATK from your Deck to your hand.
        EffectParts.CardFilter smallInsect = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.INSECT
                && c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500;
        add(r, SimpleScript.of(14472500L, EffectDefinition.builder("gokipon", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle()
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> smallInsect.test(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> smallInsect.test(ctx, c)).toList();
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Hero Kid — When this card is Special Summoned: You can Special Summon any number of "Hero Kid"(s) from your Deck.
        java.util.function.Function<EffectContext, List<CardInstance>> kids = ctx -> me(ctx).deck().stream()
                .filter(c -> Filters.hasName(c, "Hero Kid") && ctx.canBeSpecialSummoned(c)).toList();
        add(r, SimpleScript.of(32679370L, EffectDefinition.builder("kids", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !kids.apply(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = kids.apply(ctx);
                    int room = (int) java.util.stream.IntStream.range(0, 5).filter(me(ctx)::monsterZoneUsable).count();
                    if (options.isEmpty() || room <= 0) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", options, 1, Math.min(room, options.size()));
                    List<BattlePosition> pos = chosen.stream().map(ctx::choosePosition).toList();   // une par copie, avant de rien modifier
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), pos.get(i));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Treeborn Frog — Once per turn, during your Standby Phase, if this card is in your Graveyard and you do not control
        // "Treeborn Frog": You can Special Summon this card. You must control no Spell/Trap Cards to activate and to resolve.
        add(r, SimpleScript.of(12538374L, EffectDefinition.builder("treeborn", TRIGGER).optional().oncePerTurn().specialSummons()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && standbyOf(ctx, e, ctx.controller()))
                .condition(ctx -> mayReturn(ctx) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.GRAVEYARD || !mayReturn(ctx) || me(ctx).freeMonsterZone() < 0
                            || !ctx.canBeSpecialSummoned(ctx.source())) return;
                    ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }).build()));

        // Doom Dozer — Cannot be Normal Summoned or Set. Must be Special Summoned (from your hand) by banishing 2 Insect-Type
        // monsters from your Graveyard, and cannot be Special Summoned by other ways. When this card inflicts Battle Damage to
        // your opponent: Send the top card of their Deck to the Graveyard.
        add(r, SimpleScript.of(76039636L, onlyProperly(),
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).banishingProcedure(2, Filters.race(MonsterRace.INSECT)).build(),
                EffectDefinition.builder("dozer", TRIGGER).when(SoiScriptsA::dealtDamage)
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 1)).build()));

        // Princess Pikeru — This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except with "Trial
        // of the Princesses". During your Standby Phase, gain 800 Life Points for each monster you control.
        add(r, SimpleScript.of(75917088L, cannotNormalSummon(), onlyProperly(),
                EffectDefinition.builder("pikeru", TRIGGER).recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> faceUp(ctx.source()) && standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 800 * me(ctx).monsters().size())).build()));

        // Princess Curran — (même règle d'Invocation Spéciale). During your Standby Phase, inflict 600 damage to your opponent
        // for each monster they control.
        add(r, SimpleScript.of(2316186L, cannotNormalSummon(), onlyProperly(),
                EffectDefinition.builder("curran", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> faceUp(ctx.source()) && standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 600 * foe(ctx).monsters().size())).build()));

        // Trial of the Princesses — Equip only to "White Magician Pikeru" or "Ebon Magician Curran"; it gains 800 ATK. During a
        // turn that the equipped monster destroyed a Level 5 or higher monster by battle, you can Tribute the equipped monster
        // and this card to Special Summon from your hand or Deck: 1 "Princess Pikeru" if you Tributed "White Magician Pikeru",
        // or 1 "Princess Curran" if you Tributed "Ebon Magician Curran".
        EffectParts.CardFilter apprentice = Filters.faceUpMonster().and((ctx, c) -> Filters.hasName(c, "White Magician Pikeru")
                || Filters.hasName(c, "Ebon Magician Curran"));
        java.util.function.Function<CardInstance, String> princess = c ->
                Filters.hasName(c, "White Magician Pikeru") ? "Princess Pikeru" : "Princess Curran";
        add(r, SimpleScript.of(72709014L, MrdScripts.equipActivation(apprentice, 800, 0), LobScripts.equipOnlyTo(apprentice),
                EffectDefinition.builder("princess", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && m.controller() == ctx.controller() && apprentice.test(ctx, m)
                                    && ctx.destroyedByBattleThisTurn(m).stream().anyMatch(v -> v.data.monster().level() >= 5)
                                    && !found(ctx, princess.apply(m), false).isEmpty();
                        })
                        .cost(EffectParts.Cost.sending(EffectParts.Cost.tributing(EffectParts.Cost.of(
                                ctx -> ctx.equippedMonster(ctx.source()) != null && ctx.canBeTributed(ctx.equippedMonster(ctx.source())),
                                ctx -> {
                                    CardInstance m = ctx.equippedMonster(ctx.source());
                                    ctx.setCostValue(princess.apply(m).equals("Princess Pikeru") ? 1 : 2);
                                    ctx.tribute(m);
                                    if (ctx.source().zone().isOnField()) ctx.sendToGraveyard(ctx.source());
                                }))))
                        .resolve(ctx -> summonProperly(ctx, ctx.costValue() == 1 ? "Princess Pikeru" : "Princess Curran", false)).build()));

        // Memory Crusher — If this card successfully attacks directly, inflict 100 damage to your opponent for each card in
        // their Extra Deck.
        add(r, SimpleScript.of(48700891L, EffectDefinition.builder("crusher", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> dealtDamage(ctx, e) && ((DuelEvent.BattleDamage) e).victimUid() == -1)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 100 * foe(ctx).extraDeck().size())).build()));

        // Malice Ascendant — During your opponent's Standby Phase, send 1 card from the top of their Deck to the Graveyard for
        // each "Malice Ascendant" in your Graveyard.
        add(r, SimpleScript.of(14255590L, EffectDefinition.builder("malice", TRIGGER)
                .when((ctx, e) -> faceUp(ctx.source()) && standbyOf(ctx, e, ctx.opponent()))
                .resolve(ctx -> {
                    if (faceUp(ctx.source())) ctx.sendTopOfDeckToGraveyard(ctx.opponent(), named(me(ctx).graveyard(), "Malice Ascendant"));
                }).build()));

        // Chainsaw Insect — At the end of the Damage Step, if this card attacked or was attacked: Your opponent draws 1 card.
        // (même détruite par ce combat, comme EDOPro)
        add(r, SimpleScript.of(77252217L, EffectDefinition.builder("chainsaw", TRIGGER).drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && ctx.foughtInLastBattle(ctx.source()))
                .resolve(ctx -> ctx.draw(ctx.opponent(), 1)).build()));

        // Cyber Laser Dragon — This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except with
        // "Photon Generator Unit". Once per turn, you can destroy 1 monster with ATK or DEF equal to or higher than the ATK of
        // this card. (cible un monstre face recto, elle comprise, comme EDOPro)
        EffectParts.CardFilter strong = Filters.faceUpMonster().and((ctx, c) -> Math.max(ctx.effectiveAtk(c), ctx.effectiveDef(c)) >= ctx.effectiveAtk(ctx.source()));
        add(r, SimpleScript.of(4162088L, cannotNormalSummon(), onlyProperly(),
                EffectDefinition.builder("laser", EffectType.IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> faceUp(ctx.source()))
                        .target(Targeting.exactly(1, strong))
                        .resolve(ctx -> {
                            if (faceUp(ctx.source()) && ctx.isStillValidTarget(ctx.target(0)) && strong.test(ctx, ctx.target(0))) ctx.destroy(ctx.target(0));
                        }).build()));

        // Photon Generator Unit (Jeu-Rapide) — Tribute 2 "Cyber Dragons". Special Summon 1 "Cyber Laser Dragon" from your hand,
        // Deck, or Graveyard.
        add(r, SimpleScript.of(66607691L, summonsProperly(act().cost(tributeCyberDragons(2)), "Cyber Laser Dragon", true).build()));

        // End of the World — This card is used to Ritual Summon "Ruin, Queen of Oblivion" or "Demise, King of Armageddon". You
        // must also Tribute monsters from your hand or field whose total Levels exactly equal the Level of the Ritual Monster.
        add(r, MrlScripts.ritualSpell(8198712L, d -> d.name().equals("Ruin, Queen of Oblivion") || d.name().equals("Demise, King of Armageddon"), true));

        // Ruin, Queen of Oblivion — When this attacking card destroys an opponent's monster by battle: You can activate this
        // effect; this card can make a second attack in a row.
        add(r, SimpleScript.of(46427957L, EffectDefinition.builder("ruin", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> killed(ctx, e) && ctx.state().turnPlayer() == ctx.controller() && !ctx.usedThisTurn("ruin"))
                .resolve(ctx -> {
                    if (!faceUp(ctx.source())) return;
                    ctx.markUsedThisTurn("ruin");
                    ctx.allowAttackAgain(ctx.source());
                }).build()));

        // Demise, King of Armageddon — You can pay 2000 LP; destroy all other cards on the field.
        add(r, SimpleScript.of(72426662L, EffectDefinition.builder("demise", EffectType.IGNITION).cost(EffectParts.Cost.payLp(2000))
                .condition(ctx -> faceUp(ctx.source()) && !otherCards(ctx).isEmpty())
                .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                .threatensTraps((ctx, p) -> otherCards(ctx).stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> ctx.destroyAll(otherCards(ctx))).build()));

        // Symbol of Heritage — Activate only while there are 3 Monster Cards with the same name in your Graveyard. Select 1 of
        // those monsters, Special Summon it, and equip it with this card. When this card is destroyed, destroy the equipped monster.
        add(r, SimpleScript.of(45305419L,
                act().specialSummons().condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && threeOfAKind(ctx).contains(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }).build(),
                EffectDefinition.builder("destroyed", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        .resolve(ctx -> {
                            int linked = ctx.previousCardCounter(ctx.source(), "linked");
                            CardInstance m = linked > 0 ? ctx.state().card(linked - 1) : null;
                            if (m != null && faceUp(m)) ctx.destroy(m);
                        }).build()));

        // Hero Heart — Target 1 face-up "Elemental HERO" monster you control; halve its ATK until the end of this turn, but it
        // can attack twice during this turn's Battle Phase.
        add(r, SimpleScript.of(67951831L, act()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()).and((ctx, c) -> Filters.isArchetype(c, "Elemental HERO"))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !faceUp(t)) return;
                    ctx.setFinalAtkThisTurn(t, (ctx.effectiveAtk(t) + 1) / 2);
                    int life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (c2, c) -> c == t && c.incarnation() == life);
                }).build()));

        // Magnet Circle LV2 — Special Summon 1 Level 2 or lower Machine-Type monster from your hand.
        add(r, SimpleScript.of(94940436L, act().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !smallMachines(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = smallMachines(ctx);
                    if (options.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).build()));

        // Miracle Kids — Target 1 monster your opponent controls; that target loses 400 ATK for each "Hero Kid" in your
        // Graveyard, until the End Phase.
        add(r, SimpleScript.of(55985014L, act().allowedInDamageStep()
                .condition(ctx -> named(me(ctx).graveyard(), "Hero Kid") > 0)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && faceUp(t))
                        ctx.modifyStatsUntil(t, -400 * named(me(ctx).graveyard(), "Hero Kid"), 0, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Damage Condenser — When you take battle damage: Discard 1 card; Special Summon 1 monster from your Deck with ATK less
        // than or equal to the battle damage you took, in face-up Attack Position.
        add(r, SimpleScript.of(28378427L, act().allowedInDamageStep().specialSummons().cost(DISCARD_1)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !condensed(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = condensed(ctx);
                    if (options.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    ctx.specialSummon(ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Karma Cut — Discard 1 card, then target 1 face-up monster your opponent controls; banish that target, then banish all
        // cards with the same name as that monster from your opponent's Graveyard.
        add(r, SimpleScript.of(71587526L, act().cost(DISCARD_1)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !faceUp(t)) return;
                    String name = Filters.nameOf(t);
                    ctx.banish(t);
                    if (t.zone() != ZoneType.BANISHED) return;
                    ctx.then();
                    ctx.banishableGraveyardMonstersOf(ctx.opponent(), (c2, c) -> Filters.hasName(c, name)).forEach(ctx::banish);
                }).build()));

        // Next to be Lost — Select 1 face-up monster you control. Send 1 card from your Deck to the Graveyard with the same name
        // as the selected card.
        add(r, SimpleScript.of(7076131L, act().target(myMonsterWithACopyInDeck())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    List<CardInstance> copies = sameNameInDeck(ctx, t);
                    if (!ctx.isStillValidTarget(t) || !faceUp(t) || copies.isEmpty()) return;
                    ctx.select("ygocraft.select.send_to_graveyard", copies, 1, 1).forEach(ctx::sendToGraveyard);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Generation Shift — Target 1 face-up monster you control; destroy that target, then add 1 card with the same name as the
        // destroyed card from your Deck to your hand.
        add(r, SimpleScript.of(34460239L, act().target(myMonsterWithACopyInDeck()).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !faceUp(t) || t.controller() != ctx.controller()) return;
                    List<CardInstance> copies = sameNameInDeck(ctx, t);
                    List<CardInstance> added = copies.isEmpty() ? List.of() : ctx.select("ygocraft.select.search_deck", copies, 1, 1);
                    if (!ctx.destroy(t)) return;
                    ctx.then();
                    added.forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Full Salvo — When this card resolves, send your entire hand to the Graveyard. Inflict 200 damage to your opponent for
        // each card you sent to the Graveyard by this effect.
        add(r, SimpleScript.of(70865988L, act().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> me(ctx).hand().stream().anyMatch(c -> c != ctx.source()))
                .resolve(ctx -> {
                    List<CardInstance> hand = List.copyOf(me(ctx).hand());
                    hand.forEach(ctx::sendToGraveyard);
                    int sent = (int) hand.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count();
                    if (sent > 0) ctx.inflictDamage(ctx.opponent(), 200 * sent);
                }).build()));

        // Success Probability 0% — Send 2 random Fusion Monsters from your opponent's Extra Deck to the Graveyard.
        add(r, SimpleScript.of(6859683L, act().condition(ctx -> extraFusions(ctx).size() >= 2)
                .resolve(ctx -> {
                    List<CardInstance> pool = new ArrayList<>(extraFusions(ctx));
                    if (pool.size() < 2) return;
                    for (int i = 0; i < 2; i++) ctx.sendToGraveyard(pool.remove(ctx.randomIndex(pool.size())));
                }).build()));

        // Option Hunter — Activate only when a monster you control is destroyed by battle and sent to the Graveyard. Gain Life
        // Points equal to the original ATK of the destroyed monster.
        add(r, SimpleScript.of(33248692L, act().allowedInDamageStep().recoversLp(DamageThreat.CONTROLLER)
                .condition(ctx -> lostInBattle(ctx) != null)
                .resolve(ctx -> {
                    CardInstance lost = lostInBattle(ctx);
                    if (lost != null && lost.data.isMonster()) ctx.gainLifePoints(ctx.controller(), Math.max(0, lost.data.monster().atk()));   // Piège-Monstre : plus de stats au Cimetière
                }).build()));
    }
}
