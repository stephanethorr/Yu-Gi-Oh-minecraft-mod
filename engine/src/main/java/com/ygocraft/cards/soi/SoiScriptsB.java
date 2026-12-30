package com.ygocraft.cards.soi;

import com.ygocraft.cards.ioc.IocScriptsB;
import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.ToIntFunction;

import static com.ygocraft.cards.sod.SodScriptsA.faceUp;
import static com.ygocraft.cards.soi.SoiScripts.add;
import static com.ygocraft.cards.soi.SoiScriptsA.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** SOI, lot B : cartes qui ont demandé une primitive (Bêtes Sacrées, Rouages Ancients, activations annulées sans destruction…). */
public final class SoiScriptsB {
    private SoiScriptsB() {}

    public static final CardData PHANTASM_TOKEN = token(69890968L, "Phantasm Token", 1000);
    public static final CardData MARTYR_TOKEN = token(93224849L, "Phantasmal Martyr Token", 0);

    /** Compteur affiché aux joueurs. */
    private static final String COUNTER = "shown_counter";
    private static final String GEAR = "Ancient Gear";

    private static CardData token(long id, String name, int stats) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK, MonsterRace.FIEND, 1, stats, stats), "");
    }

    private static CardInstance summonToken(EffectContext ctx, CardData token, BattlePosition pos) {
        List<CardInstance> before = me(ctx).monsters();
        if (!ctx.specialSummonToken(token, ctx.controller(), pos)) return null;
        return me(ctx).monsters().stream().filter(c -> !before.contains(c)).findFirst().orElse(null);
    }

    private static int freeMonsterZones(PlayerState p) {
        int n = 0;
        for (int i = 0; i < PlayerState.MONSTER_ZONES; i++) if (p.monsterZoneUsable(i)) n++;
        return n;
    }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter affected) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, affected).build();
    }

    private static EffectDefinition sending(CardFilter... filters) {
        return EffectDefinition.builder("procedure", CONTINUOUS).sendingEachProcedure(filters).build();
    }

    private static boolean summoned(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && (types.length == 0 || List.of(types).contains(s.type()));
    }

    private static boolean isSpellTrap(CardInstance c) { return c.data.isSpell() || c.data.isTrap(); }

    private static List<CardInstance> spellTraps(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && isSpellTrap(c)).toList();
    }

    private static List<CardInstance> gearsToBanish(EffectContext ctx) {
        return ctx.banishableGraveyardMonsters((x, c) -> Filters.isArchetype(c, GEAR) && c.data.monster().hasLevel());
    }

    /** Un sous-ensemble de ces monstres a-t-il exactement ce total de Niveaux ? */
    private static boolean levelsReach(EffectContext ctx, List<CardInstance> cards, int total) {
        boolean[] ok = new boolean[total + 1];
        ok[0] = true;
        for (CardInstance c : cards) for (int s = total; s >= ctx.level(c); s--) ok[s] |= ok[s - ctx.level(c)];
        return ok[total];
    }

    private static List<CardInstance> revealable(EffectContext ctx) {
        List<CardInstance> gears = gearsToBanish(ctx);
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, GEAR) && ctx.level(c) >= 5
                && levelsReach(ctx, gears, 2 * ctx.level(c))).toList();
    }

    private static List<CardInstance> settable(EffectContext ctx) {
        boolean room = me(ctx).freeSpellTrapZone() >= 0;
        return me(ctx).deck().stream().filter(c -> c.data.isSpell() && (room || c.data.spellType() == SpellType.FIELD)).toList();
    }

    private static List<CardInstance> lowest(List<CardInstance> cards, ToIntFunction<CardInstance> stat) {
        int min = cards.stream().mapToInt(stat).min().orElse(0);
        return cards.stream().filter(c -> stat.applyAsInt(c) == min).toList();
    }

    private static List<CardInstance> defenders(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.position() == BattlePosition.FACE_UP_DEFENSE).toList();
    }

    private static boolean opponentAttacks(EffectContext ctx) {
        return ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared);
    }

    private static boolean boomerangLost(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || d.uid() != ctx.source().uid || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
        int holder = ctx.previousCardCounter(ctx.source(), "boomerang") - 1;
        CardInstance m = holder < 0 ? null : ctx.state().card(holder);
        return m != null && m.zone() == ZoneType.GRAVEYARD && ctx.recentEvents().stream()
                .anyMatch(ev -> ev instanceof DuelEvent.CardDestroyed md && md.uid() == holder && !md.byBattle());
    }

    private static boolean discipleHits(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        if (!faceUp(ctx.source()) || ctx.attacker() != ctx.source() || t == null || !t.isFaceUp()) return false;
        int mask = ctx.cardCounter(ctx.source(), "shown_declared");
        for (Attribute a : Attribute.values()) if ((mask & 1 << a.ordinal()) != 0 && ctx.hasAttribute(t, a)) return true;
        return false;
    }

    private static boolean has(EffectContext ctx, String key) { return ctx.cardCounter(ctx.source(), key) > 0; }

    static void register(CardScriptRegistry r) {
        // ------------------------------------------------------------------ Bêtes Sacrées

        // Uria, Lord of Searing Flames — Cannot be Normal Summoned/Set. Must be Special Summoned (from your hand) by sending 3
        // face-up Traps you control to the GY. Gains 1000 ATK for each Continuous Trap in your GY. Once per turn: You can target
        // 1 Set Spell/Trap your opponent controls; destroy that target. Neither player can activate Spell/Trap Cards in
        // response to this effect's activation.
        CardFilter trap = (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.data.isTrap();
        add(r, SimpleScript.of(6007213L, onlyProperly(), sending(trap, trap, trap),
                selfAtk(ctx -> 1000 * (int) me(ctx).graveyard().stream().filter(c -> c.data.isTrap() && c.data.trapType() == TrapType.CONTINUOUS).count()),
                rule("no_response", RestrictionKind.NO_CARD_ACTIVATIONS_IN_RESPONSE, (ctx, c) -> false),
                EffectDefinition.builder("uria", IGNITION).oncePerTurn().destroysTargets()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE
                                && c.controller() == ctx.opponent() && !c.isFaceUp()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && !ctx.target(0).isFaceUp()) ctx.destroy(ctx.target(0)); })
                        .build()));

        // Hamon, Lord of Striking Thunder — Cannot be Normal Summoned/Set. Must be Special Summoned (from your hand) by sending
        // 3 face-up Continuous Spell Cards you control to the Graveyard, and cannot be Special Summoned by other ways. If this
        // card destroys an opponent's monster by battle and sends it to the Graveyard: Inflict 1000 damage to your opponent.
        // While this card is in face-up Defense Position, monsters your opponent controls cannot target monsters for attacks,
        // except this one.
        CardFilter continuousSpell = (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.data.isSpell() && c.data.spellType() == SpellType.CONTINUOUS;
        add(r, SimpleScript.of(32491822L, onlyProperly(), sending(continuousSpell, continuousSpell, continuousSpell),
                EffectDefinition.builder("hamon", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).when(SoiScriptsA::killed)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build(),
                rule("guard", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE
                        && c.controller() == ctx.controller() && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE)));

        // Raviel, Lord of Phantasms — Cannot be Normal Summoned/Set. Must be Special Summoned (from your hand) by Tributing 3
        // Fiend-Type monsters, and cannot be Special Summoned by other ways. If your opponent Normal Summons a monster(s):
        // Special Summon 1 "Phantasm Token" (Fiend-Type/DARK/Level 1/ATK 1000/DEF 1000) for each monster Summoned, but it cannot
        // declare an attack. Once per turn: You can Tribute 1 monster; this card gains ATK equal to the original ATK of the
        // Tributed monster until the end of this turn.
        add(r, SimpleScript.of(69890967L, onlyProperly(),
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 3
                        && mats.stream().allMatch(c -> ctx.race(c) == MonsterRace.FIEND)).build(),
                EffectDefinition.builder("phantasm", TRIGGER).specialSummons()
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .resolve(ctx -> {
                            if (me(ctx).freeMonsterZone() < 0) return;
                            boolean attack = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                                    List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 0;
                            CardInstance t = summonToken(ctx, PHANTASM_TOKEN, attack ? BattlePosition.FACE_UP_ATTACK : BattlePosition.FACE_UP_DEFENSE);
                            if (t != null) ctx.forbidAttackUntilTurn(t, Integer.MAX_VALUE);
                        }).build(),
                EffectDefinition.builder("raviel", IGNITION).oncePerTurn()
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c != ctx.source() && ctx.originalAtk(c) > 0).toList(), 1, (ctx, chosen) -> {
                            ctx.setCostValue(ctx.originalAtk(chosen.getFirst()));
                            ctx.tribute(chosen.getFirst());
                        }))
                        .resolve(ctx -> {
                            if (faceUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                        }).build()));

        // Phantasmal Martyrs — Activate only while you have 2 or more cards in your hand, and control a face-up "Uria, Lord of
        // Searing Flames" or "Hamon, Lord of Striking Thunder". Send your entire hand to the Graveyard to Special Summon 3
        // "Phantasmal Martyr Tokens" (Fiend-Type/DARK/Level 1/ATK 0/DEF 0) in Attack Position.
        add(r, SimpleScript.of(93224848L, act().specialSummons()
                .condition(ctx -> freeMonsterZones(me(ctx)) >= 3 && ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.isFaceUp()
                        && c.controller() == ctx.controller() && (Filters.hasName(c, "Uria, Lord of Searing Flames")
                        || Filters.hasName(c, "Hamon, Lord of Striking Thunder"))))
                .cost(Cost.sending(Cost.of(ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).count() >= 2,
                        ctx -> List.copyOf(me(ctx).hand()).forEach(ctx::sendToGraveyard)), ctx -> me(ctx).hand()))
                .resolve(ctx -> {
                    if (freeMonsterZones(me(ctx)) < 3) return;
                    for (int i = 0; i < 3; i++) ctx.specialSummonToken(MARTYR_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }).build()));

        // ------------------------------------------------------------------ Rouages Ancients

        // Ancient Gear — If you control an "Ancient Gear", you can Special Summon this card (from your hand) in face-up Attack
        // Position.
        add(r, SimpleScript.of(31557782L, EffectDefinition.builder("procedure", CONTINUOUS)
                .handSpecialSummonInAttack(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.hasName(c, GEAR))).build()));

        // Ancient Gear Cannon — You can Tribute this card; inflict 500 damage to your opponent, and if you do, neither player
        // can activate Trap Cards during the Battle Phase of this turn.
        add(r, SimpleScript.of(80045583L, EffectDefinition.builder("cannon", IGNITION).cost(Cost.tributeSelf())
                .inflictsDamage(DamageThreat.OPPONENT)
                .resolve(ctx -> {
                    int before = foe(ctx).lifePoints();
                    ctx.inflictDamage(ctx.opponent(), 500);
                    if (foe(ctx).lifePoints() < before) ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED,
                            (x, c) -> c.data.isTrap() && x.state().phase() == Phase.BATTLE);
                }).build()));

        // Ancient Gear Castle — All "Ancient Gear" monsters gain 300 ATK. Each time a monster is Normal Summoned/Set, place 1
        // counter on this card. If you Tribute Summon an "Ancient Gear" monster face-up, you can Tribute this card instead, if
        // the number of its counters is equal to or greater than the number of required Tribute(s).
        add(r, SimpleScript.of(92001300L, act().build(),
                EffectDefinition.builder("aura", CONTINUOUS).aura(new EffectParts.StatAura(
                        Filters.faceUpMonster().and((ctx, c) -> Filters.isArchetype(c, GEAR)), 300, 0)).build(),
                EffectDefinition.builder("castle", CONTINUOUS).onEvent((ctx, e) -> {
                    if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && (e instanceof DuelEvent.MonsterSet
                            || e instanceof DuelEvent.Summoned s && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE)))
                        ctx.setCardCounter(ctx.source(), COUNTER, ctx.cardCounter(ctx.source(), COUNTER) + 1);
                }).build(),
                rule("instead", RestrictionKind.TRIBUTED_INSTEAD, (ctx, c) -> Filters.isArchetype(c, GEAR)
                        && ctx.cardCounter(ctx.source(), COUNTER) >= SummonRules.tributesRequired(ctx.level(c)))));

        // Ancient Gear Factory — Reveal 1 Level 5 or higher "Ancient Gear" monster from your hand, then banish a number of
        // "Ancient Gear" monsters from your Graveyard, whose combined Levels are double the revealed monster's, and if you do,
        // if you Normal Summon the revealed monster this turn, you must Normal Summon it without Tributing.
        add(r, SimpleScript.of(30435145L, act().condition(ctx -> !revealable(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> hand = revealable(ctx);
                    if (hand.isEmpty()) return;
                    CardInstance shown = ctx.select("ygocraft.select.reveal_gear", hand, 1, 1).getFirst();
                    List<CardInstance> left = new ArrayList<>(gearsToBanish(ctx)), chosen = new ArrayList<>();
                    for (int total = 2 * ctx.level(shown); total > 0; ) {      // un par un : le total reste toujours atteignable
                        int t = total;
                        List<CardInstance> options = left.stream().filter(c -> ctx.levelAtMost(c, t) && levelsReach(ctx,
                                left.stream().filter(o -> o != c).toList(), t - ctx.level(c))).toList();
                        CardInstance c = ctx.select("ygocraft.select.banish_levels", options, 1, 1).getFirst();
                        left.remove(c);
                        chosen.add(c);
                        total -= ctx.level(c);
                    }
                    ctx.reveal(shown);
                    chosen.forEach(ctx::banish);
                    if (chosen.stream().allMatch(c -> c.zone() == ZoneType.BANISHED))
                        ctx.restrictThisTurn(RestrictionKind.NORMAL_SUMMONED_WITHOUT_TRIBUTES, (x, c) -> c == shown);
                }).build()));

        // Ancient Gear Drill — If you control an "Ancient Gear" monster: Discard 1 card; Set 1 Spell Card directly from your
        // Deck. This turn, that Spell Card cannot be activated.
        add(r, SimpleScript.of(67829249L, act()
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, GEAR)) && !settable(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    List<CardInstance> options = settable(ctx);
                    if (options.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck", options, 1, 1).getFirst();
                    if (ctx.setFromHand(c)) ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, (x, o) -> o == c);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // ------------------------------------------------------------------ monstres

        // Elemental HERO Neo Bubbleman — This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except
        // by sending an "Elemental Hero Bubbleman" you control and "Metamorphosis" in your hand to the Graveyard. This card's
        // name is treated as "Elemental Hero Bubbleman" while it is face-up on the field (Filters.nameOf). Destroy an
        // opponent's monster that battles this card at the end of the Damage Step.
        List<EffectDefinition> neo = new ArrayList<>(List.of(onlyProperly(), sending(
                (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && Filters.hasName(c, "Elemental HERO Bubbleman"),
                (ctx, c) -> c.zone() == ZoneType.HAND && Filters.hasName(c, "Metamorphosis"))));
        neo.addAll(IocScriptsB.afterBattle(5285665L, "bubble", (ctx, foe) -> true, (ctx, foe) -> ctx.destroy(foe)).effects());
        add(r, new SimpleScript(5285665L, neo));

        // Proto-Cyber Dragon — This card's name is treated as "Cyber Dragon" while it is face-up on the field (Filters.nameOf).
        add(r, SimpleScript.of(26439287L));

        // Cyber Barrier Dragon — This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except with
        // "Attack Reflector Unit". Once per turn, while this card is in Attack Position, your opponent's next attack is negated.
        add(r, SimpleScript.of(68774379L, cannotNormalSummon(), onlyProperly(),
                rule("barrier", RestrictionKind.NEGATES_NEXT_ATTACK, (ctx, c) -> c.position() == BattlePosition.FACE_UP_ATTACK)));

        // Attack Reflector Unit — Tribute 1 "Cyber Dragon". Special Summon 1 "Cyber Barrier Dragon" from your hand or Deck.
        add(r, SimpleScript.of(91989718L, summonsProperly(act().cost(tributeCyberDragons(1)), "Cyber Barrier Dragon", false).build()));

        // Adhesive Explosive — Before damage calculation, if this card was attacked by an opponent's monster and was in face-down
        // Defense Position at the start of the Damage Step: Equip this card to the attacking monster. Then, during your
        // opponent's next Standby Phase, destroy the monster this card is equipped to. (Sans zone Magie/Piège libre, elle est
        // détruite : référence EDOPro.)
        add(r, SimpleScript.of(53828396L,
                EffectDefinition.builder("adhesive", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                                && p.from() == BattlePosition.FACE_DOWN_DEFENSE && ctx.attackTarget() == ctx.source()
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                                && ctx.state().battleStep() == BattleStep.DAMAGE)
                        .resolve(ctx -> {
                            if (faceUp(ctx.source()) && ctx.attacker() != null && !ctx.equipSelfTo(ctx.attacker())) ctx.destroy(ctx.source());
                        }).build(),
                EffectDefinition.builder("explosive", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent()) && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE
                                && ctx.equippedMonster(ctx.source()) != null)
                        .resolve(ctx -> {
                            CardInstance m = ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE ? ctx.equippedMonster(ctx.source()) : null;
                            if (m != null && !ctx.destroy(m)) ctx.destroy(ctx.source());
                        }).build()));

        // B.E.S. Covered Core — When this card is Normal Summoned, put 2 counters on it. This card cannot be destroyed by battle.
        // If this card attacks or is attacked, at the end of the Damage Step toss a coin and call it. If you call it wrong,
        // remove 1 counter. If this card battles without a counter, destroy it at the end of the Damage Step.
        EffectParts.TriggerWhen battled = (ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                && faceUp(ctx.source()) && ctx.foughtInLastBattle(ctx.source());
        add(r, SimpleScript.of(15317640L,
                EffectDefinition.builder("core_charge", TRIGGER).when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.setCardCounter(ctx.source(), COUNTER, 2); }).build(),
                rule("core_shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                EffectDefinition.builder("core_toss", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> battled.test(ctx, e) && has(ctx, COUNTER))
                        .resolve(ctx -> {
                            if (!ctx.callCoin() && has(ctx, COUNTER))
                                ctx.setCardCounter(ctx.source(), COUNTER, ctx.cardCounter(ctx.source(), COUNTER) - 1);
                        }).build(),
                EffectDefinition.builder("core_destroy", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> battled.test(ctx, e) && !has(ctx, COUNTER))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.destroy(ctx.source()); }).build()));

        // D.D. Guide — When this card is Normal Summoned, give control of it to your opponent. During each player's End Phase,
        // your opponent selects 1 card from the Graveyard of this card's controller and removes it from play.
        add(r, SimpleScript.of(52702748L,
                EffectDefinition.builder("guide", TRIGGER).when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.giveControl(ctx.source(), ctx.opponent()); }).build(),
                EffectDefinition.builder("dd", TRIGGER)          // ciblée à l'activation par l'adversaire de son contrôleur
                        .when(com.ygocraft.engine.effect.EffectParts.TriggerWhen.by(
                                (ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END,
                                (ctx, e) -> 1 - ctx.source().controller()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && ctx.canBanishFromGraveyard()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }).build()));

        // Chain Thrasher — This card can attack 1 additional time during the same Battle Phase for each "Chain Thrasher" in your
        // Graveyard.
        add(r, SimpleScript.of(88190453L, rule("chain", RestrictionKind.EXTRA_ATTACK_PER_COPY_IN_GRAVEYARD, Filters.self())));

        // Disciple of the Forbidden Spell — When this card is Summoned, declare different Monster Card Attributes equal to the
        // number of "Disciple of the Forbidden Spell"(s) in your Graveyard. If this card attacks a monster that has a declared
        // Attribute, destroy the monster with this card's effect without applying damage calculation. (Monstre face recto.)
        add(r, SimpleScript.of(15595052L,
                EffectDefinition.builder("declare", TRIGGER).when((ctx, e) -> summoned(ctx, e))
                        .resolve(ctx -> {
                            List<Attribute> left = new ArrayList<>(List.of(Attribute.values()));
                            int mask = 0;
                            for (int n = faceUp(ctx.source()) ? Math.min(named(me(ctx).graveyard(), "Disciple of the Forbidden Spell"), left.size()) : 0; n > 0; n--)
                                mask |= 1 << left.remove(ctx.chooseOption(ctx.controller(), "ygocraft.select.declare_attribute", left.stream()
                                        .map(a -> "ygocraft.attribute." + a.name().toLowerCase(Locale.ROOT)).toList())).ordinal();
                            ctx.setCardCounter(ctx.source(), "shown_declared", mask);
                        }).build(),
                EffectDefinition.builder("disciple", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && discipleHits(ctx))
                        .resolve(ctx -> { if (discipleHits(ctx)) ctx.destroy(ctx.attackTarget()); }).build()));

        // Tenkabito Shien — This card is unaffected by the effects of Trap Cards.
        add(r, SimpleScript.of(41589166L, rule("shien", RestrictionKind.UNAFFECTED_BY_TRAPS, Filters.self())));

        // Silent Insect — This card is changed to Defense Position when it is Normal Summoned or Flip Summoned. Negate the effects
        // of all Continuous Spell Cards and Continuous Trap Cards.
        add(r, SimpleScript.of(40867519L,
                EffectDefinition.builder("silent", TRIGGER).when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE, SummonType.FLIP))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                                ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                rule("negate", RestrictionKind.NEGATE_CONTINUOUS_SPELLS_TRAPS, (ctx, c) -> false)));

        // Anteatereatingant — This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except by sending 2
        // Spell or Trap Cards you control to the Graveyard. You can destroy 1 Spell or Trap Card your opponent controls. If you
        // activate this effect, this card cannot attack during this turn.
        CardFilter spellTrap = (ctx, c) -> c.zone().isOnField() && isSpellTrap(c);
        add(r, SimpleScript.of(13250922L, onlyProperly(), sending(spellTrap, spellTrap),
                EffectDefinition.builder("eating", IGNITION).destroysTargets()
                        .cost(Cost.of(ctx -> ctx.source().attacksThisTurn() == 0,
                                ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber())))
                        .target(Targeting.exactly(1, spellTrap.and(Filters.controlledByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Sand Moth — When this face-down Defense Position card is destroyed and sent to the Graveyard, except by battle, switch
        // the original ATK and DEF of this card and Special Summon it.
        add(r, SimpleScript.of(73648243L, EffectDefinition.builder("moth", TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source())
                        && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance c = ctx.source();
                    if (c.zone() != ZoneType.GRAVEYARD || me(ctx).freeMonsterZone() < 0 || !ctx.canBeSpecialSummoned(c)) return;
                    int atk = c.data.monster().atk(), def = c.data.monster().def();
                    if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                    ctx.setOriginalAtk(c, def, null);
                    ctx.setOriginalDef(c, atk);
                }).build()));

        // Divine Dragon - Excelion — When this card is Normal Summoned, it gets 1 of the following effects for each "Divine Dragon
        // - Excelion" in your Graveyard when this effect resolves (your choice). These effects cannot accumulate. ● This card
        // gains 1000 ATK. ● If this card destroys an opponent's monster by battle, it can attack once again in a row. ● When
        // this card destroys a monster by battle and sends it to the Graveyard, inflict damage to your opponent equal to the
        // ATK of the destroyed monster.
        add(r, SimpleScript.of(10032958L,
                EffectDefinition.builder("excelion", TRIGGER).when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                        .resolve(ctx -> {
                            List<String> left = new ArrayList<>(List.of("excelion_atk", "excelion_again", "excelion_burn")), chosen = new ArrayList<>();
                            for (int n = faceUp(ctx.source()) ? Math.min(3, named(me(ctx).graveyard(), "Divine Dragon - Excelion")) : 0; n > 0; n--)
                                chosen.add(left.remove(left.size() == 1 ? 0 : ctx.chooseOption(ctx.controller(), "ygocraft.select.excelion",
                                        left.stream().map(k -> "ygocraft.option." + k).toList())));
                            chosen.forEach(k -> ctx.setCardCounter(ctx.source(), k, 1));
                        }).build(),
                selfAtk(ctx -> has(ctx, "excelion_atk") ? 1000 : 0),
                EffectDefinition.builder("excelion_again", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> has(ctx, "excelion_again") && killed(ctx, e) && ctx.state().turnPlayer() == ctx.controller()
                                && !ctx.usedThisTurn("excelion_again"))
                        .resolve(ctx -> {
                            if (!faceUp(ctx.source())) return;
                            ctx.markUsedThisTurn("excelion_again");
                            ctx.allowAttackAgain(ctx.source());
                        }).build(),
                EffectDefinition.builder("excelion_burn", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> has(ctx, "excelion_burn") && killed(ctx, e))
                        .resolve(ctx -> ctx.destroyedByBattleThisTurn(ctx.source()).reversed().stream().findFirst()
                                .ifPresent(c -> ctx.inflictDamage(ctx.opponent(), Math.max(0, c.data.monster().atk())))).build()));

        // ------------------------------------------------------------------ Magies et Pièges

        // Samsara — Monster Cards Tributed for a Ritual Summon are returned to the owner's Deck instead of being sent to the
        // Graveyard.
        add(r, SimpleScript.of(44182827L, act().build(), rule("samsara", RestrictionKind.RITUAL_TRIBUTES_TO_DECK, (ctx, c) -> false)));

        // Cyclone Boomerang — Equip only to "Elemental HERO Wildheart". It gains 500 ATK. When the equipped monster is destroyed by
        // a card effect and sent to the Graveyard: Destroy all Spell and Trap Cards on the field, then inflict 100 damage to
        // your opponent for each Spell/Trap Card destroyed by this effect.
        CardFilter wildheart = Filters.faceUpMonster().and((ctx, c) -> Filters.hasName(c, "Elemental HERO Wildheart"));
        add(r, SimpleScript.of(29612557L, MrdScripts.equipActivation(wildheart, 500, 0), LobScripts.equipOnlyTo(wildheart),
                EffectDefinition.builder("boomerang_track", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Equipped q && q.equipUid() == ctx.source().uid) ctx.setCardCounter(ctx.source(), "boomerang", q.monsterUid() + 1);
                    if (e instanceof DuelEvent.EquipMoved m && m.equipUid() == ctx.source().uid) ctx.setCardCounter(ctx.source(), "boomerang", m.toUid() + 1);
                }).build(),
                EffectDefinition.builder("boomerang", TRIGGER).destroysSpellTraps(ctx -> true).inflictsDamage(DamageThreat.OPPONENT)
                        .threatensTraps((ctx, p) -> spellTraps(ctx).stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                        .when(SoiScriptsB::boomerangLost)
                        .resolve(ctx -> {
                            List<CardInstance> all = spellTraps(ctx);
                            ctx.destroyAll(all);
                            int n = (int) all.stream().filter(c -> !c.zone().isOnField()).count();
                            if (n > 0) { ctx.then(); ctx.inflictDamage(ctx.opponent(), 100 * n); }
                        }).build()));

        // Goblin Out of the Frying Pan — Pay 500 Life Points. Negate the activation of a Spell Card and return it to the owner's hand.
        add(r, SimpleScript.of(69632396L, act().cost(Cost.payLp(500)).condition(ctx -> MrdScripts.cardActivationBelow(ctx, true, false))
                .resolve(ctx -> {
                    CardInstance c = ctx.respondingTo().source();
                    if (ctx.negateActivationOnly(ctx.respondingTo()) && c.zone().isOnField()) ctx.returnToHand(c);
                }).build()));

        // Malfunction — Pay 500 Life Points. Negate the activation of a Trap Card and return it to its original position.
        add(r, SimpleScript.of(6137095L, act().cost(Cost.payLp(500)).condition(ctx -> MrdScripts.cardActivationBelow(ctx, false, true))
                .resolve(ctx -> {
                    CardInstance c = ctx.respondingTo().source();
                    if (!ctx.negateActivationOnly(ctx.respondingTo()) || !c.zone().isOnField()) return;
                    if (ctx.activatedFromHand(ctx.respondingTo())) ctx.returnToHand(c); else ctx.setFaceDownAgain(c);
                }).build()));

        // Super Junior Confrontation — Activate only when an opponent's monster declares an attack. Negate the battle, and 1
        // monster with the lowest ATK in face-up Attack Position your opponent controls battles against 1 monster with the
        // lowest DEF in face-up Defense Position you control. After that battle, end the Battle Phase.
        add(r, SimpleScript.of(29590905L, act().condition(ctx -> opponentAttacks(ctx) && !defenders(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> attackers = lowest(foe(ctx).monsters().stream().filter(c -> c.position() == BattlePosition.FACE_UP_ATTACK).toList(),
                            ctx::effectiveAtk), targets = lowest(defenders(ctx), ctx::effectiveDef);
                    if (attackers.isEmpty() || targets.isEmpty()) return;
                    CardInstance a = attackers.size() == 1 ? attackers.getFirst()
                            : ctx.select("ygocraft.select.junior_attacker", attackers, 1, 1).getFirst();
                    CardInstance d = targets.size() == 1 ? targets.getFirst()
                            : ctx.select("ygocraft.select.junior_defender", targets, 1, 1).getFirst();
                    if (!ctx.battleInsteadThenEndBattlePhase(a, d)) ctx.negateAttack();
                }).build()));
    }
}
