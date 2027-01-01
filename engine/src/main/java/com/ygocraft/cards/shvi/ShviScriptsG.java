package com.ygocraft.cards.shvi;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.lon.LonScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Shining Victories, lot G (avec SR02, PGL3 et MIL1). */
final class ShviScriptsG {
    private ShviScriptsG() {}

    private static final CardData DRAGON_LORD_TOKEN = CardData.monster(69868556L, "Dragon Lord Token", new MonsterData(MonsterFrame.NORMAL,
            java.util.Set.of(), Attribute.LIGHT, MonsterRace.DRAGON, 1, 0, 0), "");

    static void register(CardScriptRegistry r) {
        felgrand(r);
        monsters(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean spellRoom(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0; }

    private static List<CardInstance> monsters(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP
                && (types.length == 0 || Arrays.asList(types).contains(s.type()));
    }

    /** « Level 7 or 8 Dragon monster » : Niveau actuel sur le Terrain, Niveau imprimé ailleurs. */
    private static boolean lord(EffectContext ctx, CardInstance c) {
        if (!c.data.isMonster() || c.data.monster().isXyz()) return false;
        if (c.zone() == ZoneType.MONSTER_ZONE) return c.isFaceUp() && ctx.race(c) == MonsterRace.DRAGON && (ctx.level(c) == 7 || ctx.level(c) == 8);
        return c.data.monster().race() == MonsterRace.DRAGON && (c.data.monster().level() == 7 || c.data.monster().level() == 8);
    }

    private static List<CardInstance> in(List<CardInstance> from, EffectContext ctx, CardFilter f) {
        return from.stream().filter(c -> f.test(ctx, c)).toList();
    }

    private static void searchAndShow(EffectContext ctx, List<CardInstance> found, boolean fromDeck) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.reveal(c);
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    // ------------------------------------------------------------------ Structure Deck Rise of the Dragon Lords

    private static void felgrand(CardScriptRegistry r) {
        // Divine Dragon Lord Felgrand
        CardFilter banishable = (ctx, c) -> c.data.isMonster() && ctx.canBanish()
                && (c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                || c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent());
        card(r, 60681103L,
                on("felgrand_banish", TRIGGER).optional()
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SPECIAL) && ctx.arrivedFrom(ctx.source()) == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, banishable))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int level = t.data.monster().isXyz() ? t.data.monster().rank() : t.data.monster().level();
                            ZoneType from = t.zone();
                            ctx.banish(t);
                            if (t.zone() != from && up(ctx.source())) ctx.modifyStats(ctx.source(), level * 100, level * 100);
                        }),
                on("felgrand_call", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                                        && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()))
                        .condition(ShviScriptsG::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && lord(ctx, c)
                                && !c.data.name().equals("Divine Dragon Lord Felgrand") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ShviScriptsG::summonTarget));

        // Paladin of Felgrand : équipe depuis la main ou le Deck
        CardFilter fromHandOrDeck = (ctx, c) -> (c.zone() == ZoneType.HAND || c.zone() == ZoneType.DECK) && c.owner == ctx.controller() && lord(ctx, c);
        card(r, 6075801L,
                on("paladin_arm", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> summonedSelf(ctx, e))
                        .condition(ctx -> up(ctx.source()) && spellRoom(ctx)
                                && (hand(ctx).stream().anyMatch(c -> lord(ctx, c)) || deck(ctx).stream().anyMatch(c -> lord(ctx, c))))
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || !spellRoom(ctx)) return;
                            List<CardInstance> found = new ArrayList<>(in(hand(ctx), ctx, fromHandOrDeck));
                            found.addAll(in(deck(ctx), ctx, fromHandOrDeck));
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.equip_from", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.equipMonster(c, ctx.source());
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }),
                rule("paladin_ward", RestrictionKind.UNAFFECTED_BY_OTHER_MONSTER_EFFECTS, (ctx, c) -> c == ctx.source()
                        && ctx.state().allCards().stream().anyMatch(e -> e.zone() == ZoneType.SPELL_TRAP_ZONE && e.isFaceUp()
                                && ctx.equippedMonster(e) == c)),
                felgrandCall("paladin_call"));

        // Guardian of Felgrand : équipe depuis la main ou le Cimetière, gagne la moitié des statistiques
        CardFilter fromHandOrGrave = (ctx, c) -> (c.zone() == ZoneType.HAND || c.zone() == ZoneType.GRAVEYARD) && c.owner == ctx.controller() && lord(ctx, c);
        card(r, 33460840L,
                on("guardian_arm", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> summonedSelf(ctx, e))
                        .condition(ctx -> up(ctx.source()) && spellRoom(ctx)
                                && (hand(ctx).stream().anyMatch(c -> lord(ctx, c)) || grave(ctx).stream().anyMatch(c -> lord(ctx, c))))
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || !spellRoom(ctx)) return;
                            List<CardInstance> found = new ArrayList<>(in(hand(ctx), ctx, fromHandOrGrave));
                            found.addAll(in(grave(ctx), ctx, fromHandOrGrave));
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.equip_from", found, 1, 1).getFirst();
                            if (ctx.equipMonster(c, ctx.source()))
                                ctx.adjustEquipBonus(c, Math.max(0, c.data.monster().atk()) / 2, Math.max(0, c.data.monster().def()) / 2);
                        }),
                felgrandCall("guardian_call"));

        // Ruins of the Divine Dragon Lords
        CardFilter upOther = (ctx, c) -> c != ctx.source() && c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.controller();
        CardFilter fodder = (ctx, c) -> (c.zone() == ZoneType.HAND && c.owner == ctx.controller()
                || c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()) && lord(ctx, c);
        card(r, 69868555L,
                on("activate", CARD_ACTIVATION),
                on("ruins_negate", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && ruinsHits(ctx, s))
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE || ctx.source().zone() == ZoneType.FIELD_ZONE)
                        .cost(Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.triggerEvents().stream()
                                .filter(e -> e instanceof DuelEvent.Summoned s && ruinsHits(ctx, s))
                                .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                                .forEach(c -> ctx.setCardCounter(ctx.source(), "ruin_" + c.uid, c.incarnation() + 1))))
                        .resolve(ctx -> {
                            for (CardInstance c : ctx.state().allCards()) {
                                if (ctx.cardCounter(ctx.source(), "ruin_" + c.uid) != c.incarnation() + 1) continue;
                                ctx.setCardCounter(ctx.source(), "ruin_" + c.uid, 0);
                                if (!up(c)) continue;
                                int uid = c.uid, life = c.incarnation();
                                ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, x) -> x.uid == uid && x.incarnation() == life);
                            }
                        }),
                on("ruins_token", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().isFaceUp() && ctx.source().zone().isOnField()
                                && ctx.state().allCards().stream().anyMatch(c -> upOther.test(ctx, c)))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost",
                                ctx -> ctx.state().allCards().stream().filter(c -> upOther.test(ctx, c)
                                        && (room(ctx) || c.zone() == ZoneType.MONSTER_ZONE)).toList(), 1,
                                (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .resolve(ctx -> {
                            if (ctx.source().zone().isOnField() && ctx.source().isFaceUp() && room(ctx))
                                ctx.specialSummonToken(DRAGON_LORD_TOKEN, ctx.controller(), ctx.chooseOption(ctx.controller(),
                                        "ygocraft.select.position", List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1
                                        ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }),
                on("grave_ruins", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost", ctx -> {
                            List<CardInstance> all = new ArrayList<>(in(hand(ctx), ctx, fodder));
                            all.addAll(in(monsters(ctx), ctx, fodder));
                            return all;
                        }, 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD) return;
                            ctx.returnToHand(ctx.source());
                            ctx.reveal(ctx.source());
                        }));

        // Return of the Dragon Lords
        card(r, 6853254L,
                on("activate", CARD_ACTIVATION).specialSummons().condition(ShviScriptsG::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && lord(ctx, c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ShviScriptsG::summonTarget),
                rule("guard", RestrictionKind.BANISH_FROM_GRAVE_TO_GUARD, (ctx, c) -> c.controller() == ctx.controller() && up(c)
                        && ctx.race(c) == MonsterRace.DRAGON));
    }

    private static void summonTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t) && room(ctx) && ctx.canBeSpecialSummoned(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
    }

    private static boolean ruinsHits(EffectContext ctx, DuelEvent.Summoned s) {
        if (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP) return false;
        CardInstance c = ctx.state().card(s.uid());
        if (!up(c) || ctx.arrivedFrom(c) == ZoneType.GRAVEYARD) return false;
        java.util.Set<Integer> summoned = ctx.triggerEvents().stream().filter(e -> e instanceof DuelEvent.Summoned)
                .map(e -> ((DuelEvent.Summoned) e).uid()).collect(java.util.stream.Collectors.toSet());
        return monsters(ctx).stream().anyMatch(m -> !summoned.contains(m.uid) && lord(ctx, m));
    }

    /** « You can Tribute 1 monster and this card, then target 1 Level 7 or 8 Dragon monster in your GY; Special Summon it. » */
    private static EffectDefinition.Builder felgrandCall(String key) {
        return on(key, IGNITION).specialSummons()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.tributing(Cost.choose("ygocraft.select.tribute_cost",
                        ctx -> monsters(ctx).stream().filter(c -> c != ctx.source()).toList(), 1,
                        (ctx, l) -> { ctx.tribute(l.getFirst()); ctx.tribute(ctx.source()); })))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c != ctx.source() && lord(ctx, c) && ctx.canBeSpecialSummoned(c)))
                .resolve(ShviScriptsG::summonTarget);
    }

    // ------------------------------------------------------------------ monstres

    private static void monsters(CardScriptRegistry r) {
        // Number 77: The Seven Sins
        CardFilter sinners = (ctx, c) -> up(c) ? c.controller() == ctx.opponent() && ctx.wasSpecialSummoned(c)
                : c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && ctx.wasSpecialSummoned(c);
        card(r, 62541668L,
                on("sins_purge", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.canBanish()
                                && ctx.cardCounter(ctx.source(), EffectContext.XYZ_ON_TOP) != ctx.state().turnNumber()
                                && ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(c -> sinners.test(ctx, c)))
                        .cost(Cost.detach(2))
                        .resolve(ctx -> {
                            List<CardInstance> found = in(List.copyOf(ctx.state().player(ctx.opponent()).monsters()), ctx, sinners);
                            found.forEach(ctx::banish);
                            List<CardInstance> gone = found.stream().filter(c -> c.zone() == ZoneType.BANISHED && !c.isToken()).toList();
                            if (gone.isEmpty() || !up(ctx.source())) return;
                            ctx.attachMaterial(ctx.select("ygocraft.select.attach_material", gone, 1, 1).getFirst(), ctx.source());
                        }),
                rule("sins_guard", RestrictionKind.MAY_DETACH_INSTEAD, Filters.self()));

        // The Winged Dragon of Ra - Immortal Phoenix
        card(r, 10000090L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).cannotNormalSummon(),
                on("grave_phoenix", TRIGGER).specialSummons().allowedInDamageStep()
                        .restriction(RestrictionKind.NO_RESPONSE_TO_THIS_EFFECT, (ctx, c) -> false)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD && raLeft(ctx, m)
                                && ctx.triggerEvents().stream().noneMatch(x -> x instanceof DuelEvent.CardMoved o
                                        && o.uid() == ctx.source().uid && o.to() == ZoneType.GRAVEYARD))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                                ctx.specialSummonIgnoringConditions(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                rule("untouched", RestrictionKind.UNAFFECTED_BY_ALL_OTHER_CARDS_IF, (ctx, c) -> true),
                on("phoenix_burn", IGNITION)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.payLp(1000))
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().monstersOnField();
                            if (!all.isEmpty()) ctx.sendToGraveyard(ctx.select("ygocraft.select.send", all, 1, 1).getFirst());
                        }),
                on("phoenix_egg", TRIGGER).oncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null && up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.sendToGraveyard(ctx.source());
                            if (ctx.source().zone() != ZoneType.GRAVEYARD || !room(ctx)) return;
                            CardFilter sphere = (x, c) -> c.data.name().equals("The Winged Dragon of Ra - Sphere Mode");
                            List<CardInstance> found = new ArrayList<>(in(hand(ctx), ctx, sphere));
                            found.addAll(in(deck(ctx), ctx, sphere));
                            found.addAll(in(grave(ctx), ctx, sphere));
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.specialSummonIgnoringConditions(c, ctx.controller(), ctx.choosePosition(c));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }));

        // Stardust Sifr Divine Dragon
        CardFilter lowStardust = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c != ctx.source()
                && c.data.isMonster() && Filters.isArchetype(c, "Stardust") && !c.data.monster().isXyz()
                && c.data.monster().levelAtMost(8) && ctx.canBeSpecialSummoned(c);
        card(r, 26268488L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                rule("aegis", RestrictionKind.ONCE_PER_TURN_INDESTRUCTIBLE, (ctx, c) -> c.controller() == ctx.controller() && c.zone().isOnField()),
                on("sifr_negate", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return up(ctx.source()) && link != null && link.controller() == ctx.opponent() && link.source().data.isMonster()
                                    && link.effect().type() != CARD_ACTIVATION;
                        })
                        .resolve(ctx -> {
                            if (!ctx.negateEffect(ctx.respondingTo())) return;
                            List<CardInstance> all = ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
                            if (!all.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", all, 1, 1).getFirst());
                        }),
                on("grave_sifr", IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanish() && room(ctx))
                        .cost(Cost.banishing(Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, lowStardust))
                        .resolve(ShviScriptsG::summonTarget));

        // Assault Blackwing - Chidori the Rain Sprinkling
        CardFilter steadfast = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && c.data.monster().frame() == MonsterFrame.SYNCHRO && c.data.monster().race() == MonsterRace.WINGED_BEAST
                && !c.data.name().equals("Assault Blackwing - Chidori the Rain Sprinkling") && ctx.canBeSpecialSummoned(c);
        card(r, 23338098L,
                on("chidori_tuner", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (!summonedSelf(ctx, e, SummonType.SYNCHRO) || ctx.synchroMaterialCards(ctx.source()).stream()
                            .noneMatch(c -> Filters.isArchetype(c, "Blackwing"))) return;
                    int uid = ctx.source().uid, life = ctx.source().incarnation();
                    ctx.restrictUntilEndOfTurn(RestrictionKind.TREATED_AS_TUNER, (c2, x) -> x.uid == uid && x.incarnation() == life,
                            Integer.MAX_VALUE);
                })),
                on("chidori_wings", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 300 * (int) grave(ctx).stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Blackwing")).count(),
                        ctx -> 0),
                on("chidori_call", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ShviScriptsG::room)
                        .target(Targeting.exactly(1, steadfast))
                        .resolve(ShviScriptsG::summonTarget));

        // Number 35: Ravenous Tarantula
        card(r, 90162951L,
                on("web", CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.controller() == ctx.controller(),
                        ShviScriptsG::lifeGap, ShviScriptsG::lifeGap),
                on("bite", CONTINUOUS).onEvent(EffectParts.EventListener.batch((ctx, events) -> {
                    if (ctx.overlayCount(ctx.source()) > 0 && events.stream().anyMatch(e -> e instanceof DuelEvent.Summoned s
                            && s.player() == ctx.opponent() && s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE
                            && s.type() != SummonType.FLIP)) ctx.inflictDamage(ctx.opponent(), 600);
                })),
                on("tarantula_wipe", IGNITION).oncePerTurn().threatensMonsters()
                        .condition(ctx -> up(ctx.source()) && !prey(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroyAll(prey(ctx)); }));

        // Sky Galloping Gaia the Dragon Champion (le nom vient du texte)
        CardFilter spiral = (ctx, c) -> c.data.name().equals("Spiral Spear Strike") && ctx.addable(c);
        card(r, 2519690L,
                on("gaia_spear", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> summonedSelf(ctx, e) && e instanceof DuelEvent.Summoned s && s.type() != SummonType.NORMAL
                                && s.type() != SummonType.TRIBUTE)
                        .condition(ctx -> deck(ctx).stream().anyMatch(c -> spiral.test(ctx, c))
                                || grave(ctx).stream().anyMatch(c -> c.data.name().equals("Spiral Spear Strike")))
                        .resolve(ctx -> {
                            List<CardInstance> found = new ArrayList<>(in(deck(ctx), ctx, spiral));
                            found.addAll(grave(ctx).stream().filter(c -> c.data.name().equals("Spiral Spear Strike")).toList());
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }),
                on("gaia_lance", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && ctx.attacker() == ctx.source()
                                && ctx.attackTarget() != null && ctx.attackTarget().controller() == ctx.opponent())
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (t == null || t.zone() != ZoneType.MONSTER_ZONE || t.controller() != ctx.opponent()) return;
                            ctx.changePosition(t, t.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }));

        // Stardust Charge Warrior
        card(r, 64880894L,
                on("charge_draw", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().drawsCards()
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)),
                rule("charge_sweep", RestrictionKind.ATTACKS_ALL_SPECIAL_SUMMONED, Filters.self()));

        // Curse of Dragonfire
        card(r, 7241272L,
                on("curse_burn", TRIGGER).optional().allowedInDamageStep().destroysTargets().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> summonedSelf(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.FIELD_ZONE))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                on("curse_fuse", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && !LobScripts.fusionsIncluding(ctx, ctx.source()).isEmpty())
                        .resolve(ctx -> { if (up(ctx.source())) LobScripts.fuseIncluding(ctx, ctx.source()); }));

        // Dwarf Star Dragon Planeter
        CardFilter seventh = (ctx, c) -> c.data.isMonster() && !c.data.monster().isXyz() && c.data.monster().level() == 7
                && (c.data.monster().attribute() == Attribute.LIGHT || c.data.monster().attribute() == Attribute.DARK) && ctx.addable(c);
        card(r, 67310848L,
                on("planeter_mark", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                        ctx.setCardCounter(ctx.source(), "normal_turn", ctx.state().turnNumber());
                })),
                on("planeter_seek", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "normal_turn") == ctx.state().turnNumber())
                        .condition(ctx -> deck(ctx).stream().anyMatch(c -> seventh.test(ctx, c)))
                        .resolve(ctx -> searchAndShow(ctx, in(deck(ctx), ctx, seventh), true)));

        // Magical Cavalry of Cxulub
        card(r, 23220863L, rule("cavalry_ward", RestrictionKind.UNAFFECTED_BY_ACTIVATED_NON_PENDULUM_MONSTERS, Filters.self()));
    }

    private static int lifeGap(EffectContext ctx) {
        return Math.abs(ctx.state().player(0).lifePoints() - ctx.state().player(1).lifePoints());
    }

    private static List<CardInstance> prey(EffectContext ctx) {
        int atk = ctx.effectiveAtk(ctx.source());
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.isFaceUp() && ctx.effectiveAtk(c) <= atk).toList();
    }

    private static boolean raLeft(EffectContext ctx, DuelEvent.CardMoved m) {
        CardInstance c = ctx.state().card(m.uid());
        return c != null && c.owner == ctx.controller() && c.data.name().equals("The Winged Dragon of Ra");
    }

    // ------------------------------------------------------------------ Magies et Pièges

    private static void others(CardScriptRegistry r) {
        // Fire King Island
        CardFilter prey = (ctx, c) -> c.data.isMonster() && (c.zone() == ZoneType.HAND && c.owner == ctx.controller()
                || c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller());
        CardFilter king = (ctx, c) -> c.data.isMonster() && Filters.isArchetype(c, "Fire King") && ctx.addable(c);
        CardFilter bird = (ctx, c) -> c.data.isMonster() && c.data.monster().race() == MonsterRace.WINGED_BEAST
                && c.data.monster().attribute() == Attribute.FIRE && ctx.canBeSpecialSummoned(c);
        card(r, 57554544L,
                on("activate", CARD_ACTIVATION),
                on("island#seek", IGNITION).hardOncePerTurn().threatensMonsters()
                        .condition(ctx -> ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.FIELD_ZONE
                                && (hand(ctx).stream().anyMatch(c -> prey.test(ctx, c)) || !monsters(ctx).isEmpty())
                                && deck(ctx).stream().anyMatch(c -> king.test(ctx, c)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE) return;
                            List<CardInstance> all = new ArrayList<>(in(hand(ctx), ctx, prey));
                            all.addAll(monsters(ctx));
                            if (all.isEmpty() || !ctx.destroyAnywhere(ctx.select("ygocraft.select.destroy", all, 1, 1).getFirst())) return;
                            searchAndShow(ctx, in(deck(ctx), ctx, king), true);
                        }),
                on("island#nest", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.FIELD_ZONE && monsters(ctx).isEmpty()
                                && hand(ctx).stream().anyMatch(c -> bird.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = in(hand(ctx), ctx, bird);
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE || found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }),
                on("island_fall", TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.FIELD_ZONE
                                && (m.to() == ZoneType.GRAVEYARD || m.to() == ZoneType.BANISHED)
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> ctx.destroyAll(List.copyOf(monsters(ctx)))));

        // Cattle Call
        card(r, 50619462L, on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> monsters(ctx).stream().anyMatch(c -> cattle(ctx, c)))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost", ctx -> monsters(ctx).stream().filter(c -> cattle(ctx, c)).toList(), 1,
                        (ctx, l) -> { ctx.setCostValue(l.getFirst().data.monster().race().ordinal()); ctx.sendToGraveyard(l.getFirst()); })))
                .resolve(ctx -> {
                    List<CardInstance> found = herd(ctx, MonsterRace.values()[ctx.costValue()]);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummonFromExtraDeck(c, ctx.controller(), ctx.choosePosition(c))) return;
                    ctx.forbidAttackUntilTurn(c, Integer.MAX_VALUE);
                    ctx.negateEffects(c);
                    ctx.destroyAtEndPhaseOfTurn(c, ctx.state().turnNumber());
                }));

        // Trap Hole of Spikes
        card(r, 75902998L, on("activate", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.OPPONENT).threatensMonsters()
                .condition(ctx -> LonScripts.opponentDeclaredAttack(ctx) && ctx.normalOrSpecialSummonedThisTurn(ctx.attacker()))
                .cost(Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.setCostValue(ctx.attacker().uid)))
                .resolve(ctx -> {
                    CardInstance a = ctx.attacker();
                    if (a == null || a.uid != ctx.costValue() || a.zone() != ZoneType.MONSTER_ZONE) return;
                    int damage = Math.max(0, a.data.monster().atk()) / 2;
                    if (ctx.destroy(a) && damage > 0) ctx.inflictDamage(ctx.opponent(), damage);
                }));

        // Finite Cards
        card(r, 48310593L,
                on("activate", CARD_ACTIVATION).resolve(EffectContext::stampHandRule),
                rule("finite", RestrictionKind.EVERY_HAND_LIMIT_THREE, (ctx, c) -> false));
    }

    private static boolean cattle(EffectContext ctx, CardInstance c) {
        if (!up(c) || c.data.monster() == null) return false;
        MonsterRace race = c.data.monster().race();
        return (race == MonsterRace.BEAST || race == MonsterRace.BEAST_WARRIOR || race == MonsterRace.WINGED_BEAST) && !herd(ctx, race).isEmpty();
    }

    private static List<CardInstance> herd(EffectContext ctx, MonsterRace race) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.data.monster().race() == race && ctx.canBeSpecialSummonedFromExtraDeck(c)).toList();
    }
}
