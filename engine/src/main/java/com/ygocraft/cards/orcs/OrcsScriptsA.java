package com.ygocraft.cards.orcs;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Order of Chaos, lot A : les Inzektor (avec Order of Chaos Special Edition et Premium Collection), aussi utilisé par GaovScriptsA. */
public final class OrcsScriptsA {
    private OrcsScriptsA() {}

    // ------------------------------------------------------------------ aides Inzektor (partagées avec GaovScriptsA)

    public static boolean inzektor(CardInstance c) { return c != null && Filters.isArchetype(c, "Inzektor"); }

    public static boolean monsterUp(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    /** Le monstre qu'équipe la source (null si elle n'équipe rien). */
    public static CardInstance holder(EffectContext ctx) {
        return ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE ? ctx.equippedMonster(ctx.source()) : null;
    }

    public static final CardFilter HOLDER = (ctx, c) -> holder(ctx) == c;

    /** « Inzektor » face recto que vous contrôlez. */
    public static final CardFilter MY_INZEKTOR = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && inzektor(c);

    public static boolean spellTrapRoom(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0; }

    public static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static List<CardInstance> handAndGraveMonsters(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> all = new ArrayList<>(me.hand());
        all.addAll(me.graveyard());
        all.removeIf(c -> c == ctx.source() || !c.data.isMonster() || !inzektor(c));
        return all;
    }

    /** « Once per turn: You can equip 1 "Inzektor" monster from your hand or Graveyard to this card. » */
    public static EffectDefinition equipInzektor() {
        return on("inz_equip", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && spellTrapRoom(ctx) && !handAndGraveMonsters(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = handAndGraveMonsters(ctx);
                    if (!monsterUp(ctx.source()) || !spellTrapRoom(ctx) || options.isEmpty()) return;
                    ctx.equipMonster(ctx.select("ygocraft.select.equip_from", options, 1, 1).getFirst(), ctx.source());
                }).build();
    }

    /** « While this card is equipped to a monster, that monster's Level is increased by n » (n règles de +1). */
    public static List<EffectDefinition> levelUp(int n) {
        List<EffectDefinition> out = new ArrayList<>();
        for (int i = 1; i <= n; i++) out.add(on("inz_level" + i, CONTINUOUS).restriction(RestrictionKind.LEVEL_PLUS_ONE, HOLDER).build());
        return out;
    }

    /** « … it gains ATK and DEF equal to this card's ATK and DEF. » */
    public static EffectDefinition ownStats() {
        return on("inz_stats", CONTINUOUS).scalingAura(HOLDER, ctx -> ctx.source().data.monster().atk(),
                ctx -> ctx.source().data.monster().def()).build();
    }

    public static List<EffectDefinition> effects(int levels, EffectDefinition... more) {
        List<EffectDefinition> out = new ArrayList<>(List.of(equipInzektor()));
        out.addAll(levelUp(levels));
        out.addAll(List.of(more));
        return out;
    }

    /** Cette carte, envoyée au Cimetière alors qu'elle équipait un monstre. */
    public static boolean sentWhileEquipped(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.SPELL_TRAP_ZONE
                && m.to() == ZoneType.GRAVEYARD && ctx.equipHolderWhenItLeftTheField(ctx.source()) >= 0;
    }

    /** « If an Equip Card(s) is sent to your Graveyard while equipped to this card (except during the Damage Step) ». */
    private static boolean lostAnEquip(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.SPELL_TRAP_ZONE && m.to() == ZoneType.GRAVEYARD)
                || !monsterUp(ctx.source()) || ctx.state().battleStep() == BattleStep.DAMAGE) return false;
        CardInstance gone = ctx.state().card(m.uid());
        return gone != null && gone.owner == ctx.controller() && ctx.equipHolderWhenItLeftTheField(gone) == ctx.source().uid;
    }

    /** « Equip only to an "Inzektor" monster. » + son activation. */
    public static List<EffectDefinition> equipSpell(int atk, int def, EffectDefinition... more) {
        CardFilter only = (ctx, c) -> inzektor(c);
        List<EffectDefinition> out = new ArrayList<>(List.of(MrdScripts.equipActivation(Filters.faceUpMonster().and(only), atk, def),
                LobScripts.equipOnlyTo(only)));
        out.addAll(List.of(more));
        return out;
    }

    /** Piège « Target 1 face-up "Inzektor" monster you control; equip this card to that target. » */
    public static EffectDefinition trapEquip(int atk, int def) {
        return on("activate", CARD_ACTIVATION).target(Targeting.exactly(1, MY_INZEKTOR)).resolve(ctx -> {
            CardInstance t = ctx.target(0);
            if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) ctx.equip(ctx.source(), t, atk, def);
        }).build();
    }

    /** « You can target 1 face-up "Inzektor" monster you control; equip this card from your hand to that target. » */
    private static EffectDefinition equipFromHand() {
        return on("inz_from_hand", IGNITION).fromHand()
                .condition(OrcsScriptsA::spellTrapRoom)
                .target(Targeting.exactly(1, MY_INZEKTOR))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.source().zone() == ZoneType.HAND && ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equipMonster(ctx.source(), t);
                }).build();
    }

    private static EffectDefinition reviveWhenSent(CardFilter which) {
        CardFilter target = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && inzektor(c)
                && which.test(ctx, c) && ctx.canBeSpecialSummoned(c);
        return on("inz_revive", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                .when(OrcsScriptsA::sentWhileEquipped)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, target))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build();
    }

    private static final CardFilter ON_FIELD_FACE_UP = (ctx, c) -> c.zone().isOnField() && c.isFaceUp();

    /** Monstres équipés par l'effet de l'Exa (compteur = uid de l'Exa + 1) : moitié de leurs ATK/DEF d'origine. */
    private static final String BY_EXA = "inz_exa";

    public static void exaEquip(EffectContext ctx, CardInstance monster) {
        if (ctx.equipMonster(monster, ctx.source())) ctx.setCardCounter(monster, BY_EXA, ctx.source().uid + 1);
    }

    public static EffectDefinition exaStats() {
        return on("exa_stats", CONTINUOUS).scalingAura(Filters.self(), ctx -> exaBonus(ctx, true), ctx -> exaBonus(ctx, false)).build();
    }

    private static int exaBonus(EffectContext ctx, boolean atk) {
        int sum = 0;
        for (CardInstance c : ctx.state().allCards())
            if (c.zone() == ZoneType.SPELL_TRAP_ZONE && ctx.cardCounter(c, BY_EXA) == ctx.source().uid + 1
                    && ctx.equippedMonster(c) == ctx.source())
                sum += Math.max(0, atk ? c.data.monster().atk() : c.data.monster().def()) / 2;
        return sum;
    }

    private static List<CardInstance> deck(EffectContext ctx, CardFilter f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> f.test(ctx, c)).toList();
    }

    // ------------------------------------------------------------------ cartes

    static void register(CardScriptRegistry r) {
        // Inzektor Axe - Zektahawk
        r.register(new SimpleScript(87973893L, equipSpell(1000, 0,
                on("axe", CONTINUOUS).restriction(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> {
                    CardInstance m = holder(ctx);
                    return m != null && ctx.attacker() == m && c.controller() == ctx.opponent() && (c.data.isSpell() || c.data.isTrap());
                }).build())));

        // Inzektor Sword - Zektkaliber
        CardFilter myGraveInzektor = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && inzektor(c);
        r.register(new SimpleScript(16550875L, equipSpell(800, 800,
                on("recover", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .target(Targeting.exactly(1, myGraveInzektor))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                        }).build())));

        // Inzektor Hornet
        r.register(new SimpleScript(69207766L, effects(3, ownStats(),
                on("inz_destroy", IGNITION).destroysTargets().threatensMonsters()
                        .condition(ctx -> holder(ctx) != null)
                        .cost(Cost.sending(Cost.of(ctx -> holder(ctx) != null, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()).chosenAfterCost())
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }).build())));

        // Inzektor Ant
        r.register(new SimpleScript(95395761L, effects(3, ownStats(),
                on("inz_instead", CONTINUOUS).restriction(RestrictionKind.OPTIONAL_DESTROYED_INSTEAD, HOLDER).build())));

        // Inzektor Centipede
        CardFilter anyInzektor = (ctx, c) -> inzektor(c);
        r.register(new SimpleScript(21790410L, effects(3,
                on("inz_search", TRIGGER).optional().when(OrcsScriptsA::lostAnEquip)
                        .condition(ctx -> !deck(ctx, anyInzektor).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, anyInzektor);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // Inzektor Dragonfly
        CardFilter otherInzektor = (ctx, c) -> c.data.isMonster() && inzektor(c) && !Filters.hasName(c, "Inzektor Dragonfly")
                && ctx.canBeSpecialSummoned(c);
        r.register(new SimpleScript(68184115L, effects(3,
                on("inz_recruit", TRIGGER).optional().specialSummons().when(OrcsScriptsA::lostAnEquip)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !deck(ctx, otherInzektor).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, otherInzektor);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // Inzektor Giga-Mantis
        r.register(SimpleScript.of(94573223L, equipFromHand(),
                on("inz_original", CONTINUOUS).equippedOriginalStats(ctx -> 2400, null).build(),
                reviveWhenSent((ctx, c) -> !Filters.hasName(c, "Inzektor Giga-Mantis"))));

        // Inzektor Giga-Weevil
        r.register(SimpleScript.of(21977828L, equipFromHand(),
                on("inz_original", CONTINUOUS).equippedOriginalStats(null, ctx -> 2600).build(),
                reviveWhenSent((ctx, c) -> true)));

        // Inzektor Exa-Beetle
        CardFilter graveMonster = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster();
        CardFilter mine = ON_FIELD_FACE_UP.and(Filters.controlledByYou()), theirs = ON_FIELD_FACE_UP.and(Filters.controlledByOpponent());
        r.register(SimpleScript.of(44505297L, exaStats(),
                on("exa_summon", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .condition(OrcsScriptsA::spellTrapRoom)
                        .target(Targeting.exactly(1, graveMonster))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source()) && ctx.isStillValidTarget(ctx.target(0))) exaEquip(ctx, ctx.target(0));
                        }).build(),
                on("exa_send", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.oneEach(mine, theirs))
                        .resolve(ctx -> {
                            for (CardInstance t : ctx.targets()) if (ctx.isStillValidTarget(t)) ctx.sendToGraveyard(t);
                        }).build()));

        // Armor Blast
        CardFilter myCard = mine.and((ctx, c) -> inzektor(c));
        r.register(SimpleScript.of(79155167L, on("activate", CARD_ACTIVATION).destroysTargets().threatensMonsters()
                .destroysSpellTraps(Condition.ALWAYS)
                .target(Targeting.exactly(3, myCard.or(theirs)).withSetRule((ctx, s) ->
                        s.stream().filter(c -> myCard.test(ctx, c)).count() == 1 && s.stream().filter(c -> theirs.test(ctx, c)).count() == 2))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())).build()));

        // Inzektor Orb
        CardFilter guarded = MY_INZEKTOR;
        r.register(SimpleScript.of(38643567L, trapEquip(500, 500),
                on("orb_negate", QUICK)
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return holder(ctx) != null && link != null && link.targetUids().stream()
                                    .map(u -> ctx.state().card(u)).filter(c -> c != null && guarded.test(ctx, c)).count() == 1;
                        })
                        .cost(Cost.sending(Cost.of(ctx -> holder(ctx) != null, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> {
                            if (ctx.respondingTo() != null) ctx.negateEffect(ctx.respondingTo());
                        }).build()));

        // Variable Form
        CardFilter equippedInzektor = (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.controller() == ctx.controller()
                && c.data.isMonster() && inzektor(c) && ctx.equippedMonster(c) != null && ctx.canBeSpecialSummoned(c);
        Cost once = Cost.of(ctx -> !ctx.usedThisTurn("variable_form"), ctx -> ctx.markUsedThisTurn("variable_form"));
        r.register(SimpleScript.of(64038662L, on("activate", CARD_ACTIVATION).build(),
                on("form_equip", QUICK).cost(once)
                        .condition(OrcsScriptsA::spellTrapRoom)
                        .target(Targeting.exactly(2, MY_INZEKTOR))
                        .resolve(ctx -> {
                            List<CardInstance> two = ctx.targets().stream().filter(t -> ctx.isStillValidTarget(t) && monsterUp(t)).toList();
                            if (two.size() < 2 || !spellTrapRoom(ctx)) return;
                            CardInstance worn = ctx.select("ygocraft.select.equip_from", two, 1, 1).getFirst();
                            ctx.equipMonster(worn, two.get(0) == worn ? two.get(1) : two.get(0));
                        }).build(),
                on("form_summon", QUICK).cost(once).specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, equippedInzektor))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.unequipAndSummon(ctx.target(0), BattlePosition.FACE_UP_DEFENSE);
                        }).build()));

        // Inzektor Hopper
        r.register(new SimpleScript(52601736L, effects(4,
                on("inz_direct", IGNITION)
                        .condition(ctx -> {
                            CardInstance m = holder(ctx);
                            return m != null && (!ctx.hasAttackedThisTurn(ctx.controller()) || m.attacksThisTurn() > 0)
                                    && ctx.state().player(ctx.controller()).monsters().stream().noneMatch(o -> o != m && o.attacksThisTurn() > 0);
                        })
                        .cost(Cost.sending(Cost.of(ctx -> holder(ctx) != null, ctx -> {
                            int uid = holder(ctx).uid, me = ctx.controller();
                            ctx.setCostValue(uid);
                            ctx.sendToGraveyard(ctx.source());
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == me && c.uid != uid);
                        })))
                        .resolve(ctx -> {
                            int uid = ctx.costValue();
                            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c.uid == uid);
                        }).build())));

        // Dicephoon
        r.register(SimpleScript.of(3493058L, on("activate", CARD_ACTIVATION).destroysSpellTraps(Condition.ALWAYS)
                .inflictsDamage(DamageThreat.CONTROLLER)
                .condition(ctx -> !otherSpellTraps(ctx).isEmpty())
                .resolve(ctx -> {
                    int die = ctx.rollDie();
                    if (die == 1 || die == 6) {
                        ctx.inflictDamage(ctx.controller(), 1000);
                        return;
                    }
                    int n = die == 5 ? 2 : 1;
                    ctx.andThen(next -> {
                        List<CardInstance> all = otherSpellTraps(next);
                        if (all.size() >= n) next.destroyAll(next.select("ygocraft.select.destroy_spell_trap", all, n, n));
                    });
                }).build()));

        // Sealing Ceremony of Katon
        CardFilter fireInMine = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.FIRE);
        CardFilter theirGrave = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent();
        r.register(SimpleScript.of(52971944L, on("activate", CARD_ACTIVATION).build(),
                on("katon", QUICK).oncePerTurn()
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.canBanishFromGraveyard() ? ctx.state().player(ctx.controller()).graveyard().stream()
                                        .filter(c -> fireInMine.test(ctx, c)).toList() : List.of(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, theirGrave))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0));
                        }).build()));

        // Fiend's Mirror : seul « Beastly Mirror Ritual » l'Invoque (règle des Monstres Rituels), rien à scripter.
        r.register(new SimpleScript(31890399L, List.of()));
    }

    private static List<CardInstance> otherSpellTraps(EffectContext ctx) {
        return ctx.state().allCards().stream()
                .filter(c -> c != ctx.source() && Filters.spellTrapOnField().test(ctx, c)).toList();
    }
}
