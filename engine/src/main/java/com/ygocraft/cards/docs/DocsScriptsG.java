package com.ygocraft.cards.docs;

import com.ygocraft.engine.effect.CardScript;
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
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Dimension of Chaos, lot G : Superheavy Samurai, Blazing Mirror Force, Urgent Ritual Art. */
final class DocsScriptsG {
    private DocsScriptsG() {}

    private static final String SAMURAI = "Superheavy Samurai";

    static void register(CardScriptRegistry r) {
        thief(r);
        transporter(r);
        drum(r);
        // Soulhorns : une deuxième attaque par Battle Phase.
        soul(r, 14624296L, on("horns_attack", CONTINUOUS).restriction(RestrictionKind.SECOND_ATTACK, worn()));
        // Soulclaw : +500 ATK/DEF et indestructible au combat.
        soul(r, 40028305L, on("claw_boost", CONTINUOUS).scalingAura(worn(), ctx -> 500, ctx -> 500),
                on("claw_guard", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, worn()));
        blazingMirrorForce(r);
        urgentRitualArt(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean samurai(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, SAMURAI); }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).roomForMonster(0); }

    private static boolean noSpellTrapInGrave(EffectContext ctx) { return grave(ctx).stream().noneMatch(c -> c.data.isSpell() || c.data.isTrap()); }

    /** « You can Special Summon this card (from your hand) ; after this, only Superheavy Samurai » . */
    private static EffectDefinition.Builder[] handProcedure() {
        return new EffectDefinition.Builder[]{
                on("procedure", CONTINUOUS).handSpecialSummon(DocsScriptsG::noSpellTrapInGrave),
                on("samurai_lock", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (x, c) -> !samurai(c));
                }))};
    }

    // ------------------------------------------------------------------ Superheavy Samurai Thief

    /** Cartes de la Zone Magie/Piège adverse, hors Zones Pendule. */
    private static List<CardInstance> opponentBackrow(EffectContext ctx) {
        var opp = ctx.state().player(ctx.opponent());
        List<CardInstance> scales = opp.pendulumScales();
        List<CardInstance> out = new ArrayList<>();
        for (int i = 0; i < 5; i++) if (opp.spellTrapZone(i) != null && !scales.contains(opp.spellTrapZone(i))) out.add(opp.spellTrapZone(i));
        return out;
    }

    private static List<CardInstance> opponentScales(EffectContext ctx) { return ctx.state().player(ctx.opponent()).pendulumScales(); }

    private static void thief(CardScriptRegistry r) {
        var lock = handProcedure();
        card(r, 14756848L, lock[0], lock[1],
                on("thief_backrow", IGNITION).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()) && !opponentBackrow(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = opponentBackrow(ctx);
                            if (found.isEmpty()) return;
                            CardInstance t = ctx.select("ygocraft.select.destroy_card", found, 1, 1).getFirst();
                            if (!ctx.destroy(t)) return;
                            boolean settable = (t.data.isSpell() || t.data.isTrap()) && !t.isToken()
                                    && (t.zone() == ZoneType.GRAVEYARD || t.zone() == ZoneType.BANISHED)
                                    && (t.data.isSpell() && t.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD
                                    || ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0);
                            if (settable && !ctx.select("ygocraft.select.set_card", List.of(t), 0, 1).isEmpty()) {
                                ctx.then();
                                ctx.setFromHandOnto(t, ctx.controller());
                            }
                        }),
                on("thief_pendulum", IGNITION)
                        .condition(ctx -> up(ctx.source()) && !opponentScales(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = opponentScales(ctx);
                            if (found.isEmpty()) return;
                            CardInstance t = ctx.select("ygocraft.select.destroy_card", found, 1, 1).getFirst();
                            if (!ctx.destroy(t)) return;
                            var me = ctx.state().player(ctx.controller());
                            if (t.zone() != ZoneType.HAND && t.zone() != ZoneType.DECK && me.pendulumScales().size() < 2
                                    && !ctx.select("ygocraft.select.place_destroyed_scale", List.of(t), 0, 1).isEmpty()) {
                                ctx.then();
                                ctx.placeInPendulumZone(t);
                            }
                        }));
    }

    // ------------------------------------------------------------------ Superheavy Samurai Transporter

    private static List<CardInstance> gifts(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)
                && ctx.canBeSpecialSummonedBy(c, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static void transporter(CardScriptRegistry r) {
        var lock = handProcedure();
        card(r, 41141943L, lock[0], lock[1],
                on("transport", IGNITION).hardOncePerTurn().specialSummons().drawsCards()
                        .condition(ctx -> up(ctx.source()) && noSpellTrapInGrave(ctx) && !gifts(ctx).isEmpty()
                                && ctx.state().player(ctx.opponent()).roomForMonster(0) && !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = gifts(ctx);
                            var opp = ctx.state().player(ctx.opponent());
                            int free = 0;
                            while (free < 2 && opp.roomForMonster(-free)) free++;
                            if (found.isEmpty() || free == 0) return;
                            int done = 0;
                            for (CardInstance c : ctx.select("ygocraft.select.special_summon", found, 1, Math.min(free, found.size())))
                                if (ctx.specialSummon(c, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE)) done++;
                            if (done > 0) {
                                ctx.then();
                                ctx.draw(ctx.controller(), done);
                            }
                        }));
    }

    // ------------------------------------------------------------------ Superheavy Samurai Drum

    private static void drum(CardScriptRegistry r) {
        CardFilter other = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && samurai(c)
                && !Filters.hasName(c, "Superheavy Samurai Drum") && ctx.canBeSpecialSummoned(c);
        card(r, 87535691L, on("ss_drum", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.zoneWhenItLeftTheField(ctx.source()) != null
                        && ctx.zoneWhenItLeftTheField(ctx.source()).isOnField())
                .condition(DocsScriptsG::room)
                .target(Targeting.exactly(1, other))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));
    }

    // ------------------------------------------------------------------ Soulhorns / Soulclaw

    /** Le monstre équipé par cette carte. */
    private static CardFilter worn() {
        return (ctx, c) -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                && Integer.valueOf(c.uid).equals(ctx.source().equippedToUid());
    }

    private static EffectDefinition.Builder equip(String key, ZoneType from) {
        return on(key, IGNITION)
                .condition(ctx -> ctx.source().zone() == from && (from == ZoneType.HAND || ctx.source().isFaceUp())
                        && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller() && samurai(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (self.zone() != from || from == ZoneType.MONSTER_ZONE && !self.isFaceUp()) return;
                    if (ctx.isStillValidTarget(t) && up(t) && t.controller() == ctx.controller() && ctx.equipMonster(self, t))
                        ctx.setCardCounter(self, "by_effect", 1);
                    else ctx.sendToGraveyard(self);
                });
    }

    private static void soul(CardScriptRegistry r, long id, EffectDefinition.Builder... bonus) {
        List<EffectDefinition.Builder> all = new ArrayList<>(List.of(equip("equip_hand", ZoneType.HAND).fromHand(),
                equip("equip_field", ZoneType.MONSTER_ZONE),
                on("soul_release", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().equippedToUid() != null
                                && ctx.cardCounter(ctx.source(), "by_effect") == 1 && room(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.SPELL_TRAP_ZONE && self.equippedToUid() != null && room(ctx))
                                ctx.unequipAndSummon(self, ctx.choosePosition(self));
                        })));
        all.addAll(List.of(bonus));
        card(r, id, all.toArray(EffectDefinition.Builder[]::new));
    }

    // ------------------------------------------------------------------ Blazing Mirror Force

    private static List<CardInstance> attackers(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.position().isAttack()).toList();
    }

    private static void blazingMirrorForce(CardScriptRegistry r) {
        card(r, 75249652L, on("blaze", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.BOTH)
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .condition(ctx -> com.ygocraft.cards.lon.LonScripts.opponentDeclaredAttack(ctx) && !attackers(ctx).isEmpty())
                .resolve(ctx -> {
                    int total = 0;
                    List<CardInstance> victims = attackers(ctx);
                    var atks = victims.stream().map(m -> Math.max(0, ctx.originalAtk(m))).toList();
                    ctx.destroyAll(victims);
                    for (int i = 0; i < victims.size(); i++) if (victims.get(i).zone() != ZoneType.MONSTER_ZONE) total += atks.get(i);
                    if (total / 2 <= 0) return;
                    var me = ctx.state().player(ctx.controller());
                    int before = me.lifePoints();
                    ctx.inflictDamage(ctx.controller(), total / 2);
                    int taken = before - me.lifePoints();
                    if (taken > 0 && me.lifePoints() > 0) {
                        ctx.then();
                        ctx.inflictDamage(ctx.opponent(), taken);
                    }
                }));
    }

    // ------------------------------------------------------------------ Urgent Ritual Art

    private static void urgentRitualArt(CardScriptRegistry r) {
        card(r, 38844957L, on("urgent", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> noRitualMonster(ctx) && ctx.canBanish() && !ritualSpells(r, ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ritualSpells(r, ctx), 1, (ctx, chosen) -> {
                    ctx.setCostValue(chosen.getFirst().uid);
                    ctx.banish(chosen.getFirst());
                }))
                .resolve(ctx -> {
                    CardInstance spell = ctx.state().card(ctx.costValue());
                    EffectDefinition e = spell == null ? null : activation(r, spell);
                    if (e != null && e.resolution() != null) e.resolution().resolve(ctx);
                }));
    }

    private static boolean noRitualMonster(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().noneMatch(c -> c.isFaceUp()
                && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL);
    }

    /** L'effet d'activation d'une Magie Rituelle qui Invoque un Monstre Rituel. */
    private static EffectDefinition activation(CardScriptRegistry r, CardInstance spell) {
        CardScript script = r.get(spell.data.id());
        if (script == null) return null;
        for (EffectDefinition e : script.effects()) if (e.type() == CARD_ACTIVATION && e.specialSummons()) return e;
        return null;
    }

    /** Magies Rituelles de la main et du Cimetière dont l'effet peut s'appliquer maintenant. */
    private static List<CardInstance> ritualSpells(CardScriptRegistry r, EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>(hand(ctx));
        all.addAll(grave(ctx));
        return all.stream().filter(c -> {
            if (!c.data.isSpell() || c.data.spellType() != com.ygocraft.engine.card.SpellType.RITUAL) return false;
            EffectDefinition e = activation(r, c);
            return e != null && (e.condition() == null || e.condition().test(ctx));
        }).toList();
    }
}
