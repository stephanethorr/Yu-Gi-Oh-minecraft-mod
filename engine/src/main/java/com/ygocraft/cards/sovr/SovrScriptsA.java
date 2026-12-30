package com.ygocraft.cards.sovr;

import com.ygocraft.cards.rgbt.RgbtScriptsF;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Stardust Overdrive (et cartes hors ANPR), lot A : Immortels liés à la terre, Magies de Terrain, Ancien Dragon Féerique. */
final class SovrScriptsA {
    private SovrScriptsA() {}

    static void register(CardScriptRegistry r) {
        immortals(r);
        fields(r);
        others(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, EffectType.CONTINUOUS).restriction(kind, f); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static void immortal(CardScriptRegistry r, long id, EffectDefinition.Builder more) {
        List<EffectDefinition> all = new ArrayList<>(RgbtScriptsF.immortal());
        all.add(more.build());
        r.register(new SimpleScript(id, all));
    }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean isImmortal(CardInstance c) { return Filters.isArchetype(c, "Earthbound Immortal"); }

    private static boolean controlsImmortal(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && isImmortal(m));
    }

    private static boolean fieldSpell(CardInstance c) { return c.data.isSpell() && c.data.spellType() == SpellType.FIELD; }

    private static List<CardInstance> fieldZones(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (int p = 0; p < 2; p++) if (ctx.state().player(p).fieldZone() != null) out.add(ctx.state().player(p).fieldZone());
        return out;
    }

    private static void immortals(CardScriptRegistry r) {
        // Earthbound Immortal Wiraqocha Rasca — … If this card is Normal Summoned: Target 1 to 3 cards you control, but not more
        // than your opponent has in their hand; shuffle them into the Deck, then discard the same number of random cards from your
        // opponent's hand (or as many as possible), and if you do, this card gains 1000 ATK for each card discarded by this effect.
        immortal(r, 41181774L, on("storm", EffectType.TRIGGER).makesDiscard()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .target(new Targeting(1, 3, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.controller())
                        .withSetRule((ctx, s) -> s.size() <= ctx.state().player(ctx.opponent()).hand().size()))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (back.isEmpty()) return;
                    CardInstance self = ctx.source();
                    back.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    for (int p : back.stream().mapToInt(c -> c.owner).distinct().toArray()) ctx.shuffleDeck(p);
                    ctx.then();
                    var hand = ctx.state().player(ctx.opponent()).hand();
                    int n = Math.min(back.size(), hand.size());
                    if (n == 0) return;
                    ctx.discardRandom(ctx.opponent(), n);
                    if (self.zone() == ZoneType.MONSTER_ZONE && self.isFaceUp()) ctx.modifyStats(self, 1000 * n, 0);
                }));

        // Earthbound Immortal Ccarayhua — … If this card is destroyed by a card effect, except by its own effect: Destroy all cards
        // on the field.
        immortal(r, 79798060L, on("wrath", EffectType.TRIGGER).destroysSpellTraps(ctx -> true).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                        && !ctx.leftByOwnRule(ctx.source()))
                .resolve(ctx -> {
                    List<CardInstance> all = new ArrayList<>(ctx.state().monstersOnField());
                    for (int p = 0; p < 2; p++)
                        for (CardInstance c : ctx.state().player(p).spellTraps()) if (!all.contains(c)) all.add(c);
                    fieldZones(ctx).forEach(c -> { if (!all.contains(c)) all.add(c); });
                    ctx.destroyAll(all);
                }));

        // Earthbound Immortal Uru — … Once per turn: You can Tribute 1 other monster, then target 1 face-up monster your opponent
        // controls; take control of that target, until the End Phase.
        immortal(r, 15187079L, on("web", EffectType.IGNITION).oncePerTurn()
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(m -> m != ctx.source()).toList(), 1, (ctx, cards) -> cards.forEach(ctx::tribute)))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.takeControl(t, EffectContext.Until.END_OF_TURN);
                }));

        // Earthbound Whirlwind — If you control an "Earthbound Immortal" monster: Destroy all Spell and Trap Cards your opponent controls.
        add(r, 96907086L, on("activate", EffectType.CARD_ACTIVATION).destroysSpellTraps(ctx -> true)
                .condition(ctx -> controlsImmortal(ctx) && !theirSpellTraps(ctx).isEmpty())
                .resolve(ctx -> ctx.destroyAll(theirSpellTraps(ctx))));

        // Earthbound Wave — When your opponent activates a Spell/Trap Card while you control a "Earthbound Immortal" monster: Negate
        // the activation, and if you do, destroy it.
        add(r, 29934351L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.effect().type() == EffectType.CARD_ACTIVATION && !link.source().data.isMonster()
                            && link.controller() == ctx.opponent() && controlsImmortal(ctx);
                })
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));

        // Roar of the Earthbound Immortal — Once per turn, if an opponent's monster declares an attack: Target the attacking
        // monster; destroy that target, and if you do, inflict damage to your opponent equal to half the destroyed monster's ATK.
        // You must control an "Earthbound Immortal" monster with ATK higher than the ATK of the attacking monster to activate and
        // to resolve this effect.
        CardFilter doomed = (ctx, c) -> c == ctx.attacker() && c.controller() == ctx.opponent() && overpowered(ctx, c);
        add(r, 56339050L,
                on("activate", EffectType.CARD_ACTIVATION),
                // activée pendant l'attaque : la carte et son effet en même temps
                on("activate_roar", EffectType.CARD_ACTIVATION).inflictsDamage(DamageThreat.OPPONENT).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && !ctx.usedThisTurn("roar"))
                        .target(Targeting.exactly(1, doomed))
                        .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.markUsedThisTurn("roar")))
                        .resolve(SovrScriptsA::roar),
                on("roar", EffectType.TRIGGER).inflictsDamage(DamageThreat.OPPONENT).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.AttackDeclared a && !ctx.usedThisTurn("roar")
                                && ctx.state().card(a.attackerUid()) != null && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                        .target(Targeting.exactly(1, doomed))
                        .cost(Cost.of(ctx -> !ctx.usedThisTurn("roar"), ctx -> ctx.markUsedThisTurn("roar")))
                        .resolve(SovrScriptsA::roar));

        // Earthbound Immortal Revival — Discard 1 card, then target 1 "Earthbound Immortal" monster and 1 Field Spell in your GY;
        // add those targets to your hand.
        CardFilter god = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller() && c.data.isMonster() && isImmortal(c);
        CardFilter land = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller() && fieldSpell(c);
        Targeting both = Targeting.oneEach(god, land);
        // shortcut: les deux cibles doivent déjà être au Cimetière avant la défausse (on ne défausse pas l'une d'elles « pour » la reprendre)
        add(r, 64187086L, on("activate", EffectType.CARD_ACTIVATION)
                .cost(com.ygocraft.cards.mfc.MfcScripts.discardOne())
                .target(new Targeting(2, 2, both.filter(), both.setRule(), true, null))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));
    }

    private static List<CardInstance> theirSpellTraps(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(ctx.opponent()).spellTraps());
        CardInstance f = ctx.state().player(ctx.opponent()).fieldZone();
        if (f != null && !out.contains(f)) out.add(f);
        return out;
    }

    private static boolean overpowered(EffectContext ctx, CardInstance attacker) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .anyMatch(m -> m.isFaceUp() && isImmortal(m) && ctx.effectiveAtk(m) > ctx.effectiveAtk(attacker));
    }

    private static void roar(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (!ctx.isStillValidTarget(t) || !overpowered(ctx, t)) return;
        int atk = t.isFaceUp() ? ctx.effectiveAtk(t) : 0;
        if (ctx.destroy(t)) ctx.inflictDamage(ctx.opponent(), atk / 2);
    }

    private static void fields(CardScriptRegistry r) {
        // Spider Web — If a monster declares an attack, it is changed to Defense Position at the end of the Damage Step. It cannot
        // change its battle position until the End Phase of its controller's next turn, while this card remains on the field.
        add(r, 69408987L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("catch", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance self = ctx.source();
                    String hit = "web_hit" + self.uid + "_" + self.incarnation();
                    if (e instanceof DuelEvent.AttackDeclared a) {
                        CardInstance m = ctx.state().card(a.attackerUid());
                        if (m != null) ctx.setCardCounter(m, hit, ctx.state().turnNumber());
                    } else if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END) {
                        for (CardInstance m : List.copyOf(ctx.state().monstersOnField())) {
                            if (ctx.cardCounter(m, hit) != ctx.state().turnNumber()) continue;
                            ctx.setCardCounter(m, hit, 0);
                            if (m.isFaceUp()) ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE);
                            ctx.setCardCounter(m, "web" + self.uid + "_" + self.incarnation(),
                                    ctx.state().turnNumber() + (m.controller() == ctx.state().turnPlayer() ? 2 : 1));
                        }
                    }
                }),
                rule("stuck", RestrictionKind.CANNOT_CHANGE_POSITION, (ctx, c) ->
                        ctx.cardCounter(c, "web" + ctx.source().uid + "_" + ctx.source().incarnation()) >= ctx.state().turnNumber()));

        // Savage Colosseum — If a monster attacks, at the end of the Damage Step: Its controller gains 300 LP. All monsters must
        // attack, if able. During each End Phase: Destroy all face-up Attack Position monsters the turn player controls, that did
        // not declare an attack.
        add(r, 32391631L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("memory", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    CardInstance m = ctx.state().card(a.attackerUid());
                    if (m != null) ctx.setCardCounter(ctx.source(), "crowd", m.controller() + 1);
                }),
                on("cheer", EffectType.TRIGGER).allowedInDamageStep().recoversLp(DamageThreat.BOTH)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && ctx.cardCounter(ctx.source(), "crowd") > 0)
                        .cost(Cost.of(Condition.ALWAYS, ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), "crowd") - 1);
                            ctx.setCardCounter(ctx.source(), "crowd", 0);
                        }))
                        .resolve(ctx -> ctx.gainLifePoints(ctx.costValue(), 300)),
                rule("fight", RestrictionKind.MUST_ATTACK, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE),
                on("cull", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && !cowards(ctx).isEmpty())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroyAll(cowards(ctx)); }));

        // Clear World — During each of your End Phases, pay 500 Life Points or destroy this card. Each player receives effects,
        // depending on the monster Attributes they control. LIGHT: Play with your hand revealed at all times. DARK: If you control 2
        // or more monsters, you cannot declare an attack. EARTH: During your Standby Phase: Target 1 face-up Defense Position monster
        // you control; destroy that target. WATER: During your End Phase: Discard 1 card. FIRE: During your End Phase: Take 1000
        // damage. WIND: You must pay 500 Life Points to activate a Spell Card.
        add(r, 33900648L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("upkeep", EffectType.TRIGGER)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            boolean pay = ctx.state().player(ctx.controller()).lifePoints() >= 500 && ctx.chooseOption(ctx.controller(),
                                    "ygocraft.select.upkeep", List.of("ygocraft.option.pay_500", "ygocraft.option.destroy_card")) == 0;
                            if (pay) ctx.payLifePoints(500);
                            else ctx.destroy(ctx.source());
                        }),
                rule("light", RestrictionKind.HANDS_REVEALED, (ctx, c) -> controls(ctx, c.controller(), Attribute.LIGHT)),
                rule("dark", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> controls(ctx, c.controller(), Attribute.DARK)
                        && ctx.state().player(c.controller()).monsters().size() >= 2),
                on("earth", EffectType.TRIGGER).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when(turnOf(Phase.STANDBY, Attribute.EARTH))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                                && c.isFaceUp() && c.position().isDefense()))
                        .resolve(ctx -> { if (up(ctx.source()) && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                on("water", EffectType.TRIGGER).makesDiscard().when(turnOf(Phase.END, Attribute.WATER))
                        .resolve(ctx -> {
                            var hand = ctx.state().player(ctx.controller()).hand();
                            if (up(ctx.source()) && !hand.isEmpty())
                                ctx.select("ygocraft.select.discard_cost", hand, 1, 1).forEach(ctx::discard);
                        }),
                on("fire", EffectType.TRIGGER).inflictsDamage(DamageThreat.CONTROLLER).when(turnOf(Phase.END, Attribute.FIRE))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.inflictDamage(ctx.controller(), 1000); }),
                rule("wind", RestrictionKind.SPELL_ACTIVATION_COSTS_500, (ctx, c) -> controls(ctx, c.controller(), Attribute.WIND)));
    }

    private static boolean controls(EffectContext ctx, int player, Attribute a) {
        var monsters = ctx.state().player(player).monsters();
        if (monsters.stream().anyMatch(m -> m.isFaceUp() && !ctx.effectsNegated(m) && Filters.hasName(m, "Clear Vice Dragon"))) return false;
        return monsters.stream().anyMatch(m -> m.isFaceUp() && ctx.hasAttribute(m, a));
    }

    /** « During your Standby/End Phase » d'un effet de Clear World : activé par le joueur du tour qui contrôle cet Attribut. */
    private static TriggerWhen turnOf(Phase phase, Attribute a) {
        return TriggerWhen.by((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == phase
                && controls(ctx, ctx.state().turnPlayer(), a), (ctx, e) -> ctx.state().turnPlayer());
    }

    private static List<CardInstance> cowards(EffectContext ctx) {
        return ctx.state().player(ctx.state().turnPlayer()).monsters().stream()
                .filter(m -> m.isFaceUp() && m.position().isAttack() && m.attacksThisTurn() == 0).toList();
    }

    private static void others(CardScriptRegistry r) {
        // Ancient Fairy Dragon — During your Main Phase: You can Special Summon 1 Level 4 or lower monster from your hand. You
        // cannot conduct your Battle Phase the turn you activate this effect. During your Main Phase: You can destroy as many cards
        // in the Field Zones as possible (min. 1), and if you do, gain 1000 LP, then you can add 1 Field Spell with a different name
        // than the destroyed card(s), from your Deck to your hand. You can only use each effect once per turn.
        CardFilter young = (ctx, c) -> c.data.isMonster() && c.data.monster().hasLevel() && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c);
        add(r, 25862681L,
                on("call", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.state().phase() == Phase.MAIN1 && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                                && ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> young.test(ctx, c)))
                        .cost(Cost.of(Condition.ALWAYS, EffectContext::noBattlePhaseThisTurn))
                        .resolve(ctx -> {
                            var me = ctx.state().player(ctx.controller());
                            List<CardInstance> found = me.hand().stream().filter(c -> young.test(ctx, c)).toList();
                            if (found.isEmpty() || me.freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }),
                on("cleanse", EffectType.IGNITION).destroysSpellTraps(ctx -> true).hardOncePerTurn().recoversLp(DamageThreat.CONTROLLER)
                        .condition(ctx -> !fieldZones(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> fields = fieldZones(ctx);
                            List<String> names = fields.stream().filter(CardInstance::isFaceUp).map(c -> c.data.name()).toList();
                            ctx.destroyAll(fields);
                            if (fields.stream().allMatch(c -> c.zone() == ZoneType.FIELD_ZONE)) return;
                            ctx.gainLifePoints(ctx.controller(), 1000);
                            List<String> destroyed = fields.stream().filter(c -> c.zone() != ZoneType.FIELD_ZONE).map(c -> c.data.name()).toList();
                            ctx.andThen(next -> {
                                List<CardInstance> found = next.state().player(next.controller()).deck().stream()
                                        .filter(c -> fieldSpell(c) && !destroyed.contains(c.data.name()) && !names.contains(c.data.name())).toList();
                                if (found.isEmpty()) return;
                                next.select("ygocraft.select.add_to_hand", found, 0, 1).forEach(c -> { next.reveal(c); next.returnToHand(c); });
                                next.shuffleDeck(next.controller());
                            });
                        }));

        // Regulus — Once per turn, you can select 1 Field Spell Card in your Graveyard. Return it to the Deck.
        add(r, 20210570L, on("return", EffectType.IGNITION).oncePerTurn()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller() && fieldSpell(c)))
                .resolve(ctx -> {
                    if (!ctx.isStillValidTarget(ctx.target(0))) return;
                    ctx.shuffleIntoDeckOf(ctx.target(0), ctx.controller());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Rinyan, Lightsworn Rogue — FLIP: Target 1 "Lightsworn" monster in your Graveyard; shuffle that target into your Deck, then
        // draw 1 card.
        add(r, 38815069L, on("flip", EffectType.FLIP).drawsCards()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                        && c.data.isMonster() && Filters.isArchetype(c, "Lightsworn")))
                .resolve(ctx -> {
                    if (!ctx.isStillValidTarget(ctx.target(0))) return;
                    ctx.shuffleIntoDeckOf(ctx.target(0), ctx.controller());
                    ctx.shuffleDeck(ctx.controller());
                    ctx.then();
                    ctx.draw(ctx.controller(), 1);
                }));

        // Shine Palace — Equip only to a LIGHT monster. It gains 700 ATK.
        CardFilter light = Filters.faceUpMonster().and(Filters.attribute(Attribute.LIGHT));
        r.register(new SimpleScript(82878489L, List.of(com.ygocraft.cards.mrd.MrdScripts.equipActivation(light, 700, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(Filters.attribute(Attribute.LIGHT)))));
    }
}
