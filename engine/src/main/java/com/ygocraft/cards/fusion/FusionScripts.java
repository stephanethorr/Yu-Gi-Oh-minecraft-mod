package com.ygocraft.cards.fusion;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/**
 * Fusions à effet de toutes les extensions déjà importées (case 23 : elles avaient été oubliées, les tests de couverture
 * excluaient les Fusions). Branchées avec {@code r.register} : pas dans les SCRIPTED des extensions, qui fournissent les
 * Decks principaux du fuzz.
 */
public final class FusionScripts {
    private FusionScripts() {}

    static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    /** Effet rapide « When a [kind] is activated: You can pay 1000 LP; negate that effect » (cette carte face recto). */
    static EffectDefinition negateEffectFor1000(String key, Predicate<CardInstance> kind) {
        return EffectDefinition.builder(key, EffectType.QUICK)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return faceUp(ctx.source()) && link != null && link.effect().type() == CARD_ACTIVATION && kind.test(link.source());
                })
                .cost(EffectParts.Cost.payLp(1000))
                .resolve(ctx -> { if (faceUp(ctx.source())) ctx.negateEffect(ctx.respondingTo()); }).build();
    }

    private static boolean normalSpell(CardInstance c) { return c.data.isSpell() && c.data.spellType() == SpellType.NORMAL; }
    private static boolean normalTrap(CardInstance c) { return c.data.isTrap() && c.data.trapType() == TrapType.NORMAL; }

    private static Stream<CardInstance> dragonsOnFieldAndInGraveyards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.data.isMonster()
                && (faceUp(c) || c.zone() == ZoneType.GRAVEYARD) && ctx.race(c) == MonsterRace.DRAGON);
    }

    public static void register(CardScriptRegistry r) {
        registerSummonRules(r);
        // Reaper on the Nightmare — Not destroyed by battle. Destroyed when targeted by an effect. Can attack directly.
        // If it attacks directly successfully, your opponent discards 1 card randomly. (Comme Spirit Reaper.)
        r.register(new SimpleScript(85684223L, List.of(
                EffectDefinition.builder("ghost", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()).build(),
                EffectDefinition.builder("fragile", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_AFTER_TARGETED, (ctx, c) -> false).build(),
                EffectDefinition.builder("direct", EffectType.CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build(),
                EffectDefinition.builder("reap", TRIGGER).makesDiscard()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                                && b.player() == ctx.opponent() && b.victimUid() < 0)
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build())));

        // Fiend Skull Dragon — Negate the effects of Flip Effect Monsters. Negate any Trap effects that target this card on
        // the field, and if you do, destroy that Trap Card.
        r.register(new SimpleScript(66235877L, List.of(
                EffectDefinition.builder("flip", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_FLIP_MONSTERS, (ctx, c) -> false).build(),
                EffectDefinition.builder("traps", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_TARGETING_TRAPS, Filters.self()).build())));

        // Ryu Senshi — When a Normal Trap Card is activated (Quick Effect): You can pay 1000 LP; negate that effect. Negate
        // the effects of any Spell Card that targets this card and destroy it.
        r.register(new SimpleScript(49868263L, List.of(
                negateEffectFor1000("senshi", FusionScripts::normalTrap),
                EffectDefinition.builder("spells", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_TARGETING_SPELLS, Filters.self()).build())));

        // Dark Balter the Terrible — When a Normal Spell Card is activated, negate the effect by paying 1000 Life Points.
        // The effect of an Effect Monster that this monster destroys as a result of battle is negated.
        r.register(new SimpleScript(80071763L, List.of(
                negateEffectFor1000("balter", FusionScripts::normalSpell),
                EffectDefinition.builder("victims", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_BATTLE_VICTIMS, Filters.self()).build())));

        // Gatling Dragon — Once per turn: You can toss a coin 3 times and destroy as many monsters on the field as possible,
        // but not more than the number of heads.
        r.register(SimpleScript.of(87751584L, EffectDefinition.builder("gatling", EffectType.IGNITION).oncePerTurn()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .resolve(ctx -> {
                    int heads = (int) ctx.tossCoins(3).stream().filter(h -> h).count();
                    ctx.andThen(c2 -> {                                  // question après le lancer : étape suivante
                        List<CardInstance> field = c2.state().allCards().stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).toList();
                        int n = Math.min(heads, field.size());
                        if (n > 0) c2.destroyAll(c2.select("ygocraft.select.destroy", field, n, n));
                    });
                }).build()));

        // Mokey Mokey King — When this card is removed from the field, you can Special Summon as many "Mokey Mokey" as
        // possible from your Graveyard.
        r.register(SimpleScript.of(13803864L, EffectDefinition.builder("mokeys", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                        && !m.to().isOnField() && !mokeys(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> mokeys = mokeys(ctx);
                    int room = (int) java.util.stream.IntStream.range(0, 5).filter(i -> ctx.state().player(ctx.controller()).monsterZoneUsable(i)).count();
                    List<CardInstance> chosen = mokeys.size() > room ? ctx.select("ygocraft.select.special_summon", mokeys, room, room) : mokeys;
                    var positions = chosen.stream().map(ctx::choosePosition).toList();   // questions avant toute modification
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                }).build()));

        // Dark Blade the Dragon Knight — Each time this card inflicts Battle Damage to your opponent, you can select up to 3
        // Monster Cards from your opponent's Graveyard and remove them from play.
        r.register(SimpleScript.of(86805855L, EffectDefinition.builder("banish", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent()
                        && !opponentGraveMonsters(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> grave = opponentGraveMonsters(ctx);
                    if (!grave.isEmpty()) ctx.select("ygocraft.select.banish_opponent_graveyard", grave, 1, Math.min(3, grave.size())).forEach(ctx::banish);
                }).build()));

        // Elemental HERO Thunder Giant — Must be Fusion Summoned. Once per turn: You can discard 1 card to target 1 face-up
        // monster on the field with original ATK less than the ATK of this card; destroy that target.
        r.register(new SimpleScript(61204971L, List.of(
                EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("vapor_spark", EffectType.IGNITION).oncePerTurn().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .cost(com.ygocraft.cards.mfc.MfcScripts.discardOne())
                        .target(Targeting.exactly(1, (ctx, c) -> faceUp(c) && ctx.originalAtk(c) < ctx.effectiveAtk(ctx.source())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                        }).build())));

        // Elemental HERO Flame Wingman — Must be Fusion Summoned. When this card destroys a monster by battle and sends it to
        // the Graveyard: Inflict damage to your opponent equal to the ATK of the destroyed monster in the Graveyard.
        r.register(new SimpleScript(35809262L, List.of(
                EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                skydive())));

        // King Dragun — Your opponent cannot target Dragon monsters with card effects. Once per turn: You can Special Summon 1
        // Dragon monster from your hand.
        r.register(new SimpleScript(13756293L, List.of(
                EffectDefinition.builder("shield", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT,
                        (ctx, c) -> c.controller() == ctx.controller() && faceUp(c) && ctx.race(c) == MonsterRace.DRAGON).build(),
                EffectDefinition.builder("call", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> !handDragons(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            List<CardInstance> dragons = handDragons(ctx);
                            if (dragons.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance d = ctx.select("ygocraft.select.special_summon", dragons, 1, 1).getFirst();
                            ctx.specialSummon(d, ctx.controller(), ctx.choosePosition(d));
                        }).build())));

        // Dark Paladin — Must be Fusion Summoned. When a Spell Card is activated (Quick Effect): You can discard 1 card; negate
        // the activation, and if you do, destroy it. This card must be face-up on the field to activate and to resolve this
        // effect. Gains 500 ATK for each Dragon monster on the field and in the GY.
        r.register(new SimpleScript(98502113L, List.of(
                EffectDefinition.builder("negate", EffectType.QUICK)
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return faceUp(ctx.source()) && link != null && link.effect().type() == CARD_ACTIVATION && link.source().data.isSpell();
                        })
                        .cost(com.ygocraft.cards.mfc.MfcScripts.discardOne())
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.negateActivation(ctx.respondingTo()); }).build(),
                EffectDefinition.builder("dragons", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> 500 * (int) dragonsOnFieldAndInGraveyards(ctx).count(), ctx -> 0).build())));
    }

    /** « When this card destroys a monster by battle and sends it to the Graveyard: Inflict damage to your opponent equal to the ATK of the destroyed monster in the Graveyard. » */
    public static EffectDefinition skydive() {
        return EffectDefinition.builder("skydive", TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUp(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                                && ctx.state().card(c.uid) != null && ctx.state().card(c.uid).zone() == ZoneType.GRAVEYARD))
                .resolve(ctx -> ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                        .map(c -> ctx.state().card(c.uid)).filter(c -> c != null && c.zone() == ZoneType.GRAVEYARD)
                        .reduce((a, b) -> b)                                    // le dernier détruit
                        .ifPresent(c -> ctx.inflictDamage(ctx.opponent(), Math.max(0, c.data.monster().atk())))).build();
    }

    static void registerSummonRules(CardScriptRegistry r) {
        // Ojama King — Select up to 3 of your opponent's Monster Card Zones. The selected zones cannot be used. (Choisies
        // quand il est Invoqué ; bloquées tant qu'il reste face recto, comme Ground Collapse.)
        r.register(SimpleScript.of(90140980L, EffectDefinition.builder("crown", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && !opponentFreeZones(ctx).isEmpty())
                .resolve(ctx -> {
                    List<Integer> free = new java.util.ArrayList<>(opponentFreeZones(ctx));
                    List<Integer> chosen = new java.util.ArrayList<>();
                    for (int n = Math.min(3, free.size()); n > 0 && (chosen.isEmpty() || ctx.chooseOption(ctx.controller(),
                            "ygocraft.select.block_another_zone", List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0); n--)
                        chosen.add(free.remove(ctx.chooseOption(ctx.controller(), "ygocraft.select.block_zone",
                                free.stream().map(z -> "ygocraft.option.zone.theirs." + (z % 5 + 1)).toList())));
                    if (faceUp(ctx.source())) ctx.blockMonsterZones(ctx.source(), chosen);
                }).build()));

        // UFOroid Fighter — The original ATK and DEF of this card become equal to the combined original ATK of the 2 Fusion
        // Material Monsters you used for the Fusion Summon of this card.
        // Canons X-Y-Z (MFC) : voir cannon().
        String X = "X-Head Cannon", Y = "Y-Dragon Head", Z = "Z-Metal Tank";
        EffectParts.CardFilter faceUpSpellTrap = (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp();
        EffectParts.CardFilter faceDownSpellTrap = (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && !c.isFaceUp();
        r.register(cannon(2111707L, List.of(X, Y), faceUpSpellTrap, false, true));                             // XY-Dragon Cannon
        r.register(cannon(25119460L, List.of(Y, Z), (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp(), true, false));   // YZ-Tank Dragon
        r.register(cannon(99724761L, List.of(X, Z), faceDownSpellTrap, false, true));                         // XZ-Tank Cannon
        r.register(cannon(91998119L, List.of(X, Y, Z), (ctx, c) -> true, true, true));                         // XYZ-Dragon Cannon

        // Thousand-Eyes Restrict — Other monsters on the field cannot change their battle positions or attack. Once per turn:
        // You can target 1 monster your opponent controls; equip that target to this card (max. 1). This card's ATK/DEF become
        // equal to that equipped monster's. If this card would be destroyed by battle, destroy that equipped monster instead.
        r.register(new SimpleScript(63519819L, List.of(
                EffectDefinition.builder("freeze", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c != ctx.source()).build(),
                EffectDefinition.builder("lock", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_CHANGE_POSITION, (ctx, c) -> c != ctx.source()).build(),
                com.ygocraft.cards.mrl.MrlScripts.absorb(), com.ygocraft.cards.mrl.MrlScripts.copyEquipped())));

        // Super Roboyarou — You can Special Summon "Super Robolady" by returning this card from the field to the Extra Deck
        // (not the turn it was Special Summoned). ATK +1000 during the Damage Step when it battles a monster.
        r.register(new SimpleScript(1412158L, List.of(swapTo("Super Robolady"),
                EffectDefinition.builder("boost", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.state().battleStep() == com.ygocraft.engine.phase.BattleStep.DAMAGE
                        && (ctx.attacker() == ctx.source() && ctx.attackTarget() != null || ctx.attackTarget() == ctx.source() && ctx.attacker() != null) ? 1000 : 0, ctx -> 0).build())));

        // Super Robolady — … "Super Roboyarou" … ATK +1000 during the Damage Step when it inflicts Direct Damage.
        r.register(new SimpleScript(75923050L, List.of(swapTo("Super Roboyarou"),
                EffectDefinition.builder("boost", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.state().battleStep() == com.ygocraft.engine.phase.BattleStep.DAMAGE
                        && ctx.attacker() == ctx.source() && ctx.attackTarget() == null ? 1000 : 0, ctx -> 0).build())));

        // (EDOPro : sans chaîne, dès l'Invocation Fusion)
        java.util.function.ToIntFunction<EffectContext> combined = ctx -> ctx.fusionMaterialsOf(ctx.source()).stream()
                .mapToInt(m -> Math.max(0, m.data.monster().atk())).sum();
        r.register(SimpleScript.of(32752319L, com.ygocraft.cards.rds.RdsScriptsE.originalStatsSetBySummon("combine",
                ctx -> !ctx.fusionMaterialsOf(ctx.source()).isEmpty(), combined, combined)));
    }

    /** Super Robolady / Super Roboyarou : se renvoie dans l'Extra Deck pour Invoquer Spécialement l'autre (pas le tour où il a été Invoqué Spécialement). */
    static EffectDefinition swapTo(String other) {
        return EffectDefinition.builder("swap", EffectType.IGNITION).specialSummons()
                .condition(ctx -> faceUp(ctx.source()) && !ctx.summonedThisTurn(ctx.source()) && extraNamed(ctx, other) != null)
                .resolve(ctx -> {
                    CardInstance o = extraNamed(ctx, other);
                    if (!faceUp(ctx.source()) || o == null) return;
                    var pos = ctx.choosePosition(o);                     // question avant toute modification
                    ctx.returnToHand(ctx.source());                      // une Fusion renvoyée en main va dans l'Extra Deck
                    CardInstance me = ctx.state().card(ctx.source().uid);
                    if (me == null || me.zone() != ZoneType.MONSTER_ZONE) ctx.specialSummonFromExtra(o, pos);
                }).build();
    }

    private static CardInstance extraNamed(EffectContext ctx, String name) {
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(c -> Filters.hasName(c, name)).findFirst().orElse(null);
    }

    /**
     * Canons X-Y-Z : « Must first be Special Summoned (from your Extra Deck) by banishing the above cards you control. (You do
     * not use "Polymerization".) Cannot be Special Summoned from the GY. You can discard 1 card, then target 1 [what] your
     * opponent controls; destroy that target. »
     */
    static SimpleScript cannon(long id, List<String> materials, EffectParts.CardFilter what, boolean threatensMonsters, boolean threatensSpellTraps) {
        var fire = EffectDefinition.builder("fire", EffectType.IGNITION).destroysTargets()
                .cost(com.ygocraft.cards.mfc.MfcScripts.discardOne())
                .target(Targeting.exactly(1, what.and(Filters.controlledByOpponent()).and((ctx, c) -> c.zone().isOnField())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); });
        if (threatensMonsters) fire.threatensMonsters(MonsterThreat.TARGETED_MONSTER);
        if (threatensSpellTraps) fire.threatensTraps((ctx, p) -> p == ctx.opponent())
                .destroysSpellTraps(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty());
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == materials.size()
                        && materials.stream().allMatch(n -> mats.stream().anyMatch(c -> Filters.hasName(c, n)))).build(),
                EffectDefinition.builder("no_revival", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_GRAVEYARD, Filters.self()).build(),
                fire.build()));
    }

    private static List<Integer> opponentFreeZones(EffectContext ctx) {
        return ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.opponent()).toList();
    }

    private static List<CardInstance> mokeys(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> Filters.hasName(c, "Mokey Mokey") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> opponentGraveMonsters(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).graveyard().stream().filter(c -> c.data.isMonster()).toList();
    }

    private static List<CardInstance> handDragons(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON && ctx.canBeSpecialSummoned(c)).toList();
    }
}
