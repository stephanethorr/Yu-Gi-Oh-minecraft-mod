package com.ygocraft.cards.ptdn;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.potd.PotdScriptsC;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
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
import java.util.List;

import static com.ygocraft.cards.ptdn.PtdnScripts.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** PTDN, lot B : monstres des autres Attributs, Fusions et Gladiator Beasts. */
final class PtdnScriptsB {
    private PtdnScriptsB() {}

    static final CardData THUNDER_TOKEN = token(14089429L, "Thunder Option Token", Attribute.LIGHT, MonsterRace.MACHINE, 4, 1500, 1500);

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean fish(EffectContext ctx, CardInstance c) { return race(ctx, c, MonsterRace.FISH); }

    private static boolean gladiator(CardInstance c) { return c != null && c.data.isMonster() && c.data.name().contains("Gladiator Beast"); }

    private static Cost tributeOne(java.util.function.BiPredicate<EffectContext, CardInstance> f, int n) {
        return Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                .filter(c -> ctx.canBeTributed(c) && f.test(ctx, c)).toList(), n, (ctx, chosen) -> chosen.forEach(ctx::tribute));
    }

    /** « When this card inflicts… destroys by battle » : la victime vient d'être détruite par cette carte. */
    private static boolean destroyedOpponent(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() != ctx.source().uid
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent());
    }

    static void register(CardScriptRegistry r) {
        // Armored Cybern : s'équipe à un Cyber Dragon (ou une Fusion qui le cite) ; −1000 ATK pour détruire 1 monstre face recto.
        add(r, SimpleScript.of(67159705L,
                EffectDefinition.builder("equip", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp() && me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                                && c.controller() == ctx.controller() && (Filters.hasName(c, "Cyber Dragon")
                                || c.data.monster().frame() == MonsterFrame.FUSION && c.data.text().contains("\"Cyber Dragon\""))))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.equipSelfTo(ctx.target(0)); }).build(),
                EffectDefinition.builder("unequip", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.equippedMonster(ctx.source()) != null && room(ctx))
                        .resolve(ctx -> { if (ctx.equippedMonster(ctx.source()) != null) ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source())); }).build(),
                EffectDefinition.builder("laser", IGNITION).oncePerTurn().destroysTargets().threatensMonsters()
                        .condition(ctx -> { CardInstance m = ctx.equippedMonster(ctx.source()); return m != null && ctx.effectiveAtk(m) >= 1000; })
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source()), t = ctx.target(0);
                            if (m == null || !up(m) || ctx.effectiveAtk(m) < 1000) return;
                            ctx.modifyStats(m, -1000, 0);
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }).build(),
                rule("shield", RestrictionKind.DESTROYED_INSTEAD, (ctx, c) -> c == ctx.equippedMonster(ctx.source()))));

        // Cyber Valley : 3 effets.
        add(r, SimpleScript.of(3657444L,
                EffectDefinition.builder("valley#guard", TRIGGER).optional().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.banish(ctx.source());
                            ctx.draw(ctx.controller(), 1);
                            ctx.endBattlePhase();
                        }).build(),
                EffectDefinition.builder("valley_draw", IGNITION).drawsCards()
                        .condition(ctx -> up(ctx.source()) && ctx.canBanishFromGraveyard())
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || !ctx.isStillValidTarget(ctx.target(0))) return;
                            ctx.banish(ctx.target(0));
                            ctx.banish(ctx.source());
                            ctx.draw(ctx.controller(), 2);
                        }).build(),
                EffectDefinition.builder("valley_top", IGNITION)
                        .condition(ctx -> up(ctx.source()) && !me(ctx).hand().isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()))
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || me(ctx).hand().isEmpty() || !ctx.isStillValidTarget(ctx.target(0))) return;
                            CardInstance h = ctx.select("ygocraft.select.banish_hand", me(ctx).hand(), 1, 1).getFirst();
                            ctx.banish(h);
                            ctx.banish(ctx.source());
                            ctx.sendToDeckTop(ctx.target(0));
                        }).build()));

        // Cyber Ouroboros : bannie, on peut envoyer 1 carte de la main pour piocher 1.
        add(r, SimpleScript.of(30042158L, EffectDefinition.builder("ouroboros", TRIGGER).optional().drawsCards().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.BANISHED)
                .condition(ctx -> !me(ctx).hand().isEmpty())
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).hand(), 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // Volcanic Counter : au Cimetière, bannie quand vous subissez des dommages de combat.
        add(r, SimpleScript.of(66436257L, EffectDefinition.builder("counter", TRIGGER).allowedInDamageStep()
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller() && ctx.source().zone() == ZoneType.GRAVEYARD)
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream()
                        .filter(e -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller())
                        .mapToInt(e -> ((DuelEvent.BattleDamage) e).amount()).sum())))
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.GRAVEYARD || !ctx.canBanishFromGraveyard()) return;
                    ctx.banish(ctx.source());
                    if (grave(ctx, c -> c.data.isMonster() && c != ctx.source() && ctx.hasAttribute(c, Attribute.FIRE)
                            && !Filters.hasName(c, "Volcanic Counter")).isEmpty()) return;
                    ctx.inflictDamage(ctx.opponent(), ctx.costValue());
                }).build()));

        // Fire Trooper
        add(r, SimpleScript.of(53927679L, EffectDefinition.builder("trooper", TRIGGER).optional().inflictsDamage((ctx, p) -> p == ctx.opponent())
                .when((ctx, e) -> summoned(ctx, e))
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.sending(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build()));

        // Destiny HERO - Dunker
        add(r, SimpleScript.of(93431862L, EffectDefinition.builder("dunker", IGNITION).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).hand().stream()
                        .filter(c -> Filters.isArchetype(c, "Destiny HERO")).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));

        // Destiny HERO - Departed
        add(r, SimpleScript.of(39829561L, self("departed", RestrictionKind.DEPARTED_BANISH),
                EffectDefinition.builder("return", TRIGGER).specialSummons()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && foe(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(ctx.source(), ctx.opponent(), BattlePosition.FACE_UP_ATTACK);
                        }).build()));

        // Black Veloci : ±400 pendant la Damage Step.
        add(r, SimpleScript.of(52319752L, EffectDefinition.builder("veloci", CONTINUOUS).scalingAura(Filters.self(),
                ctx -> ctx.state().damageTiming() == null ? 0 : ctx.attacker() == ctx.source() && ctx.attackTarget() != null ? 400
                        : ctx.attackTarget() == ctx.source() ? -400 : 0, ctx -> 0).build()));

        // Superancient Deepsea King Coelacanth
        add(r, SimpleScript.of(88307361L,
                EffectDefinition.builder("school", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && !me(ctx).hand().isEmpty() && room(ctx) && !school(ctx).isEmpty())
                        .cost(MfcScripts.discardOne())
                        .resolve(ctx -> {
                            for (CardInstance c : school(ctx)) {
                                if (!room(ctx)) break;
                                if (!ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) continue;
                                int uid = c.uid, life = ctx.state().card(uid).incarnation();
                                ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_ATTACK, (c2, x) -> x.uid == uid && x.incarnation() == life, Integer.MAX_VALUE);
                                ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, x) -> x.uid == uid && x.incarnation() == life, Integer.MAX_VALUE);
                            }
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                EffectDefinition.builder("deny", QUICK).allowedInDamageStep().threatensMonsters()
                        .condition(ctx -> {
                            var l = ctx.respondingTo();
                            return up(ctx.source()) && l != null && l.targetUids().contains(ctx.source().uid);
                        })
                        .cost(tributeOne((ctx, c) -> c != ctx.source() && fish(ctx, c), 1))
                        .resolve(ctx -> {
                            var l = ctx.respondingTo();
                            if (l == null) return;
                            ctx.negateActivation(l);
                            if (l.source().zone().isOnField()) ctx.destroy(l.source());
                        }).build()));

        // Cannon Soldier MK-2
        add(r, SimpleScript.of(14702066L, EffectDefinition.builder("cannon", IGNITION).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> up(ctx.source())).cost(tributeOne((ctx, c) -> true, 2))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1500)).build()));

        // The Calculator
        add(r, SimpleScript.of(51196174L, EffectDefinition.builder("calculator", CONTINUOUS)
                .originalStats(ctx -> 300 * me(ctx).monsters().stream().filter(CardInstance::isFaceUp).mapToInt(ctx::level).sum(),
                        ctx -> 0).build()));

        // Sea Koala
        add(r, SimpleScript.of(87685879L, EffectDefinition.builder("koala", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && me(ctx).monsters().stream()
                        .anyMatch(c -> c != ctx.source() && c.isFaceUp() && race(ctx, c, MonsterRace.BEAST)))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.setFinalAtkThisTurn(t, 0);
                }).build()));

        // Blue Thunder T-45
        add(r, SimpleScript.of(14089428L, EffectDefinition.builder("option", TRIGGER).specialSummons().allowedInDamageStep()
                .when(PtdnScriptsB::destroyedOpponent)
                .condition(PtdnScriptsB::room)
                .resolve(ctx -> {
                    if (room(ctx) && ctx.specialSummonToken(THUNDER_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK))
                        me(ctx).monsters().stream().filter(c -> c.data.id() == THUNDER_TOKEN.id()).forEach(c -> ctx.forbidTribute(c, true));
                }).build()));

        // Magnetic Mosquito
        add(r, SimpleScript.of(50074522L, EffectDefinition.builder("flip", EffectType.FLIP).threatensMonsters()
                .resolve(ctx -> ctx.destroyAll(bothMonsters(ctx).filter(c -> c.isFaceUp() && race(ctx, c, MonsterRace.MACHINE)).toList())).build()));

        // Earth / Wind Effigy : 2 Sacrifices pour un monstre Normal de leur Attribut.
        add(r, SimpleScript.of(53461122L, effigy(Attribute.EARTH)));
        add(r, SimpleScript.of(99865167L, effigy(Attribute.WIND)));

        // Neo-Spacian Twinkle Moss
        add(r, SimpleScript.of(13857930L, onlyProperly(),
                EffectDefinition.builder("moss", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && up(ctx.source())
                                && (a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid))
                        .resolve(ctx -> {
                            int before = me(ctx).hand().size();
                            ctx.draw(ctx.controller(), 1);
                            if (me(ctx).hand().size() == before) return;
                            CardInstance drawn = me(ctx).hand().getLast();
                            ctx.reveal(drawn);
                            if (drawn.data.isMonster()) ctx.endBattlePhase();
                            else if (drawn.data.isTrap()) { if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE); }
                            else if (ctx.attacker() == ctx.source()
                                    && ctx.chooseOption(ctx.controller(), "ygocraft.option.moss_direct", List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0)
                                ctx.makeAttackDirect();
                        }).build()));

        // Elemental HERO Storm Neos
        add(r, SimpleScript.of(49352945L, onlyProperly(),
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 3
                        && mats.stream().anyMatch(c -> Filters.hasName(c, "Elemental HERO Neos"))
                        && mats.stream().anyMatch(c -> Filters.hasName(c, "Neo-Spacian Air Hummingbird"))
                        && mats.stream().anyMatch(c -> Filters.hasName(c, "Neo-Spacian Aqua Dolphin"))).build(),
                rule("to_deck", RestrictionKind.CONTACT_MATERIALS_TO_DECK, (ctx, c) -> false),
                EffectDefinition.builder("storm", IGNITION).oncePerTurn().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()) && !allSpellTraps(ctx).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(allSpellTraps(ctx))).build(),
                stormReturn("return", false).build(), stormReturn("may_return", true).optional().build()));

        // Rainbow Neos
        add(r, SimpleScript.of(86346643L, onlyProperly(),
                EffectDefinition.builder("neos_monsters", IGNITION).condition(ctx -> up(ctx.source()) && !rainbowUsed(ctx)
                                && !me(ctx).monsters().isEmpty() && !foe(ctx).monsters().isEmpty())
                        .resolve(ctx -> rainbow(ctx, me(ctx).monsters(), foe(ctx).monsters())).build(),
                EffectDefinition.builder("neos_spells", IGNITION).condition(ctx -> up(ctx.source()) && !rainbowUsed(ctx)
                                && !me(ctx).spellTraps().isEmpty() && !foe(ctx).spellTraps().isEmpty())
                        .resolve(ctx -> rainbow(ctx, me(ctx).spellTraps(), foe(ctx).spellTraps())).build(),
                EffectDefinition.builder("neos_grave", IGNITION).condition(ctx -> up(ctx.source()) && !rainbowUsed(ctx)
                                && !me(ctx).deck().isEmpty() && !foe(ctx).graveyard().isEmpty())
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || me(ctx).deck().isEmpty()) return;
                            ctx.markUsedThisTurn("rainbow");
                            ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                            for (CardInstance c : foe(ctx).graveyard()) ctx.shuffleIntoDeckOf(c, c.owner);
                        }).build()));

        // Darknight Parshath
        add(r, SimpleScript.of(76925842L,
                EffectDefinition.builder("power", CONTINUOUS).scalingAura(Filters.self(), ctx -> 100 * (int) darkInGrave(ctx), ctx -> 0).build(),
                EffectDefinition.builder("parshath", TRIGGER).optional().drawsCards().allowedInDamageStep()
                        .when(PtdnScriptsB::destroyedOpponent)
                        .condition(ctx -> ctx.canBanishFromGraveyard() && darkInGrave(ctx) > 0)
                        .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> grave(ctx, c -> dark(ctx, c)), 1, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // Deepsea Macrotrema
        add(r, SimpleScript.of(13314457L, EffectDefinition.builder("macrotrema", TRIGGER).allowedInDamageStep().when(PtdnScripts::sentFromField)
                .resolve(ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.WATER))
                        .forEach(c -> ctx.modifyStatsUntil(c, 500, 0, EffectContext.Until.END_OF_TURN))).build()));

        // Golden Flying Fish
        add(r, SimpleScript.of(76203291L, EffectDefinition.builder("fish", IGNITION).condition(ctx -> up(ctx.source()))
                .cost(tributeOne((ctx, c) -> c != ctx.source() && fish(ctx, c), 1))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()).chosenAfterCost())
                .threatensMonsters().destroysSpellTraps(ctx -> true)
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Prime Material Dragon
        add(r, SimpleScript.of(12298909L, rule("heal", RestrictionKind.EFFECT_DAMAGE_TO_RECOVERY, (ctx, c) -> false),
                EffectDefinition.builder("shield", QUICK).allowedInDamageStep().threatensMonsters()
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.threatensMonsters(ctx.respondingTo()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).hand(), 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> {
                            var l = ctx.respondingTo();
                            if (l == null) return;
                            ctx.negateActivation(l);
                            if (l.source().zone().isOnField()) ctx.destroy(l.source());
                        }).build()));

        // Lonefire Blossom
        add(r, SimpleScript.of(48686504L, EffectDefinition.builder("blossom", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && !plants(ctx).isEmpty())
                .cost(tributeOne((ctx, c) -> c.isFaceUp() && race(ctx, c, MonsterRace.PLANT), 1))
                .resolve(ctx -> {
                    List<CardInstance> found = plants(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Aztekipede
        add(r, SimpleScript.of(75081613L, self("only", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED),
                EffectDefinition.builder("procedure", CONTINUOUS).cannotNormalSummon().banishingProcedure(1, (ctx, c) -> race(ctx, c, MonsterRace.INSECT)).build(),
                EffectDefinition.builder("mill", TRIGGER).when(PtdnScripts::inflictsBattleDamage)
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 1)).build()));

        // Castle Gate
        add(r, SimpleScript.of(36931229L, self("proof", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE),
                EffectDefinition.builder("gate", IGNITION).oncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .condition(ctx -> up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> ctx.canBeTributed(c) && ctx.levelAtMost(c, 5)).toList(), 1, (ctx, chosen) -> {
                                    ctx.setCostValue(Math.max(0, ctx.originalAtk(chosen.getFirst())));
                                    chosen.forEach(ctx::tribute);
                                }))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())).build()));

        // Field-Commander Rahz
        add(r, SimpleScript.of(89529919L, EffectDefinition.builder("rahz", TRIGGER)
                .when((ctx, e) -> summoned(ctx, e) && ((DuelEvent.Summoned) e).type() != SummonType.FLIP)
                .condition(ctx -> !warriors(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = warriors(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                    ctx.shuffleDeck(ctx.controller());
                    ctx.sendToDeckTop(c);
                }).build()));

        // Gladiator Beast Darius
        add(r, SimpleScript.of(25924653L,
                EffectDefinition.builder("darius", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> summoned(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.SPECIAL
                                && ctx.recentEvents().stream().anyMatch(x -> x instanceof DuelEvent.ChainLinkResolved res
                                        && gladiator(ctx.state().card(res.uid()))))
                        .condition(PtdnScriptsB::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && gladiator(c)
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            CardInstance now = ctx.state().card(t.uid);
                            int uid = now.uid, life = now.incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, x) -> x.uid == uid && x.incarnation() == life, Integer.MAX_VALUE);
                            ctx.setCardCounter(now, com.ygocraft.engine.DuelEngine.SHUFFLE_ON_LEAVE, 1);
                        }).build(),
                EffectDefinition.builder("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && (a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid))
                        ctx.setCardCounter(ctx.source(), "fought_turn", ctx.state().turnNumber());
                }).build(),
                EffectDefinition.builder("tagout", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.step() == com.ygocraft.engine.phase.BattleStep.END && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "fought_turn") == ctx.state().turnNumber())
                        .condition(ctx -> !tagTargets(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || tagTargets(ctx).isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", tagTargets(ctx), 1, 1).getFirst();
                            BattlePosition pos = ctx.choosePosition(c);
                            ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner);
                            ctx.specialSummon(c, ctx.controller(), pos);
                        }).build()));

        // Mutant Mindmaster (édition spéciale)
        add(r, SimpleScript.of(11508758L, EffectDefinition.builder("mind", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid && a.targetUid() >= 0)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())
                        .and((ctx, c) -> c.position() == BattlePosition.FACE_UP_ATTACK && c != ctx.attackTarget())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.takeControl(t, EffectContext.Until.END_OF_BATTLE_PHASE)) return;
                    ctx.replaceAttacker(ctx.state().card(t.uid));
                    int uid = t.uid, back = ctx.opponent();
                    ctx.atEndOfBattlePhase(c2 -> {
                        CardInstance now = c2.state().card(uid);
                        if (now != null && now.zone() == ZoneType.MONSTER_ZONE) c2.giveControl(now, back);
                    });
                }).build()));

        // Hannibal Necromancer (édition spéciale)
        add(r, new SimpleScript(5640330L, List.of(
                EffectDefinition.builder("charge", TRIGGER).when((ctx, e) -> summoned(ctx, e) && ((DuelEvent.Summoned) e).type().usesNormalSummon())
                        .resolve(ctx -> { if (up(ctx.source())) MfcScripts.placeSpellCounter(ctx, ctx.source()); }).build(),
                EffectDefinition.builder("hannibal", IGNITION).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()))
                        .cost(MfcScripts.removeOwnCounters(1))
                        .target(Targeting.exactly(1, Filters.faceUpTrap()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));
    }

    private static EffectDefinition effigy(Attribute a) {
        return rule("effigy", RestrictionKind.DOUBLE_TRIBUTE, (ctx, c) -> c.data.monster().frame() == MonsterFrame.NORMAL && c.data.monster().attribute() == a);
    }

    private static EffectDefinition onlyProperly() { return PtdnScriptsA.onlyProperly(); }

    private static List<CardInstance> school(EffectContext ctx) {
        return deck(ctx, c -> fish(ctx, c) && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> plants(EffectContext ctx) {
        return deck(ctx, c -> race(ctx, c, MonsterRace.PLANT) && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> warriors(EffectContext ctx) {
        return deck(ctx, c -> race(ctx, c, MonsterRace.WARRIOR) && c.data.monster().levelAtMost(4) && !Filters.hasName(c, "Field-Commander Rahz"));
    }

    private static List<CardInstance> tagTargets(EffectContext ctx) {
        return deck(ctx, c -> gladiator(c) && !Filters.hasName(c, "Gladiator Beast Darius") && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> allSpellTraps(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(me(ctx).spellTraps());
        out.addAll(foe(ctx).spellTraps());
        return out;
    }

    private static boolean neoSpace(EffectContext ctx) {
        return PotdScriptsC.neoSpaceActive(ctx) || ctx.isEquippedWith(ctx.source(), "Instant Neo Space");
    }

    private static EffectDefinition.Builder stormReturn(String key, boolean underNeoSpace) {
        return EffectDefinition.builder(key, TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source()) && neoSpace(ctx) == underNeoSpace)
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    ctx.returnToHand(ctx.source());                                   // Fusion : retour à l'Extra Deck
                    if (ctx.state().card(ctx.source().uid).zone() != ZoneType.EXTRA_DECK) return;
                    List<CardInstance> all = new ArrayList<>(ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList());
                    for (CardInstance c : all) ctx.shuffleIntoDeckOf(c, c.owner);
                });
    }

    private static boolean rainbowUsed(EffectContext ctx) { return ctx.usedThisTurn("rainbow"); }

    private static void rainbow(EffectContext ctx, List<CardInstance> mine, List<CardInstance> theirs) {
        if (!up(ctx.source()) || mine.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.send_to_graveyard", mine, 1, 1).getFirst();
        List<CardInstance> out = new ArrayList<>(theirs);
        ctx.markUsedThisTurn("rainbow");
        ctx.sendToGraveyard(c);
        for (CardInstance t : out) ctx.shuffleIntoDeckOf(t, t.owner);
    }
}
