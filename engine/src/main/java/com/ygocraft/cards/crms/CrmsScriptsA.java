package com.ygocraft.cards.crms;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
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
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectContext.A_COUNTER;
import static com.ygocraft.engine.effect.EffectType.*;

/** Crimson Crisis, lot A : Assault Mode, les « /Assault Mode » et leurs Synchros. */
public final class CrmsScriptsA {
    private CrmsScriptsA() {}

    private static final String ASSAULT = "/Assault Mode", ACTIVATE = "Assault Mode Activate", SPELL = "shown_spell";

    static void register(CardScriptRegistry r) {
        assaultMonsters(r);
        assaultSupport(r);
        synchros(r);
    }

    // ------------------------------------------------------------------ les « /Assault Mode »

    /** « Cannot be Normal Summoned/Set. Cannot be Special Summoned except with "Assault Mode Activate". » */
    public static List<EffectDefinition> assaultOnly() {
        return List.of(
                EffectDefinition.builder("sealed", CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build());
    }

    /** « When this card on the field is destroyed, you can Special Summon 1 "name" from your Graveyard. » */
    private static EffectDefinition revive(String name) {
        return EffectDefinition.builder("revive", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> destroyedOnField(ctx, e) && !inGrave(ctx, name).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = inGrave(ctx, name);
                    if (list.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = list.size() == 1 ? list.getFirst() : ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build();
    }

    public static boolean destroyedOnField(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.destroyedOnFieldThisTurn(ctx.source());
    }

    private static List<CardInstance> inGrave(EffectContext ctx, String name) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> Filters.hasName(c, name) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void assault(CardScriptRegistry r, long id, String base, EffectDefinition... more) {
        List<EffectDefinition> all = new ArrayList<>(assaultOnly());
        all.add(revive(base));
        all.addAll(Arrays.asList(more));
        r.register(new SimpleScript(id, all));
    }

    static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && faceUp(ctx.source());
    }

    static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static void assaultMonsters(CardScriptRegistry r) {
        // Red Dragon Archfiend/Assault Mode — s'il attaque : tous les autres monstres sont détruits après le calcul.
        assault(r, 77336644L, "Red Dragon Archfiend",
                EffectDefinition.builder("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "attacked", a.attackerUid() == ctx.source().uid ? 1 : 0);
                }).build(),
                EffectDefinition.builder("burst", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && faceUp(ctx.source()) && ctx.cardCounter(ctx.source(), "attacked") == 1
                                && ctx.foughtInLastBattle(ctx.source()))
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), "attacked", 0);
                            ctx.destroyAll(ctx.state().monstersOnField().stream().filter(c -> c != ctx.source()).toList());
                        }).build());

        // Doomkaiser Dragon/Assault Mode — Invoqué : les Zombies des deux Cimetières chez vous, annulés, détruits à la End Phase.
        assault(r, 1764972L, "Doomkaiser Dragon",
                EffectDefinition.builder("horde", TRIGGER).specialSummons()
                        .when((ctx, e) -> summonedSelf(ctx, e) && !zombies(ctx).isEmpty())
                        .resolve(ctx -> {
                            int room = (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
                            List<CardInstance> list = zombies(ctx);
                            if (room == 0 || list.isEmpty()) return;
                            List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", list, 0, Math.min(room, list.size()));
                            List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < chosen.size(); i++) {
                                CardInstance z = chosen.get(i);
                                if (!ctx.specialSummon(z, ctx.controller(), positions.get(i))) continue;
                                ctx.negateEffects(z);
                                ctx.destroyAtEndPhaseOfTurn(z, ctx.state().turnNumber());
                            }
                        }).build());

        // Hyper Psychic Blaster/Assault Mode — fin du Damage Step : dommages = DEF du monstre combattu, soin = son ATK.
        assault(r, 37169670L, "Hyper Psychic Blaster",
                EffectDefinition.builder("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    int self = ctx.source().uid;
                    int foe = a.attackerUid() == self ? a.targetUid() : a.targetUid() == self ? a.attackerUid() : 0;
                    ctx.setCardCounter(ctx.source(), "foe", Math.max(0, foe));
                }).build(),
                EffectDefinition.builder("drain", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> endOfDamageStep(e) && faceUp(ctx.source()) && foughtStats(ctx) != null)
                        .resolve(ctx -> {
                            int[] s = foughtStats(ctx);
                            if (s == null) return;
                            ctx.setCardCounter(ctx.source(), "foe", 0);
                            ctx.inflictDamage(ctx.opponent(), s[1]);
                            ctx.gainLifePoints(ctx.controller(), s[0]);
                        }).build());

        // Arcanite Magician/Assault Mode — 2 compteurs de Magie ; +1000 ATK par compteur ; 2 compteurs : tout l'adversaire détruit.
        assault(r, 14553285L, "Arcanite Magician",
                charge((ctx, e) -> summonedSelf(ctx, e)),
                arcaneAura(),
                EffectDefinition.builder("sweep", IGNITION).destroysSpellTraps(ctx -> true).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> faceUp(ctx.source()) && !foeCards(ctx).isEmpty())
                        .cost(MfcScripts.removeOwnCounters(2))
                        .resolve(ctx -> ctx.destroyAll(foeCards(ctx))).build());
    }

    private static List<CardInstance> zombies(EffectContext ctx) {
        return Stream.of(0, 1).flatMap(p -> ctx.state().player(p).graveyard().stream())
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.ZOMBIE && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean endOfDamageStep(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END;
    }

    private static int[] foughtStats(EffectContext ctx) {
        int foe = ctx.cardCounter(ctx.source(), "foe");
        return foe > 0 && ctx.foughtInLastBattle(ctx.source()) ? ctx.battleStats(foe) : null;
    }

    private static EffectDefinition charge(EffectParts.TriggerWhen when) {
        return EffectDefinition.builder("charge", TRIGGER).when(when)
                .resolve(ctx -> {
                    MfcScripts.placeSpellCounter(ctx, ctx.source());
                    MfcScripts.placeSpellCounter(ctx, ctx.source());
                }).build();
    }

    private static EffectDefinition arcaneAura() {
        return EffectDefinition.builder("arcane", CONTINUOUS)
                .scalingAura((ctx, c) -> c == ctx.source(), ctx -> 1000 * MfcScripts.spellCounters(ctx, ctx.source()), ctx -> 0).build();
    }

    private static List<CardInstance> foeCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList();
    }

    // ------------------------------------------------------------------ soutien

    private static boolean isAssault(CardInstance c) { return c.data.isMonster() && c.data.name().contains(ASSAULT); }

    private static boolean controlsAssault(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && isAssault(c));
    }

    private static List<CardInstance> from(List<CardInstance> zone, java.util.function.Predicate<CardInstance> f) {
        return zone.stream().filter(f).toList();
    }

    /** Les « /Assault Mode » du Deck qu'« Assault Mode Activate » peut Invoquer en Sacrifiant ce Synchro. */
    private static List<CardInstance> upgrades(EffectContext ctx, CardInstance synchro) {
        return from(ctx.state().player(ctx.controller()).deck(), c -> isAssault(c) && c.data.name().contains(synchro.data.name())
                && ctx.canBeSpecialSummonedProperly(c));
    }

    private static List<CardInstance> upgradable(EffectContext ctx) {
        return from(ctx.state().player(ctx.controller()).monsters(),
                c -> c.data.monster().frame() == MonsterFrame.SYNCHRO && !upgrades(ctx, c).isEmpty());
    }

    private static void assaultSupport(CardScriptRegistry r) {
        // Assault Mode Activate — Sacrifiez 1 Synchro : sa forme /Assault Mode depuis le Deck, en Attaque.
        r.register(SimpleScript.of(80280737L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .cost(Cost.choose("ygocraft.select.tribute", CrmsScriptsA::upgradable, 1, (ctx, chosen) -> {
                    ctx.setCostValue(chosen.getFirst().uid);
                    ctx.tribute(chosen.getFirst());
                }))
                .resolve(ctx -> {
                    CardInstance gone = ctx.state().card(ctx.costValue());
                    if (gone == null || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    List<CardInstance> list = upgrades(ctx, gone);
                    if (list.isEmpty()) return;
                    CardInstance c = list.size() == 1 ? list.getFirst() : ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                    ctx.specialSummonProperly(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Assault Overload — Sacrifiez 1 /Assault Mode : Niveau x 200 dommages aux deux joueurs.
        r.register(SimpleScript.of(93469007L, EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(DamageThreat.BOTH)
                .cost(Cost.choose("ygocraft.select.tribute",
                        ctx -> from(ctx.state().player(ctx.controller()).monsters(), CrmsScriptsA::isAssault), 1, (ctx, chosen) -> {
                            ctx.setCostValue(ctx.level(chosen.getFirst()));
                            ctx.tribute(chosen.getFirst());
                        }))
                .resolve(ctx -> {
                    ctx.inflictDamage(ctx.opponent(), 200 * ctx.costValue());
                    ctx.inflictDamage(ctx.controller(), 200 * ctx.costValue());
                }).build()));

        // Assault Teleport — 1 /Assault Mode de la main au Deck (coût) : piochez 2.
        r.register(SimpleScript.of(29863101L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                .cost(Cost.choose("ygocraft.select.return_to_deck",
                        ctx -> from(ctx.state().player(ctx.controller()).hand(), CrmsScriptsA::isAssault), 1, (ctx, chosen) -> {
                            ctx.reveal(chosen.getFirst());
                            ctx.shuffleIntoDeckOf(chosen.getFirst(), ctx.controller());
                        }))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));

        // Assault Revival — bannissez 1 « Assault Mode Activate » du Cimetière : détruisez vos monstres, ramenez 1 /Assault Mode.
        r.register(SimpleScript.of(56252810L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !revivable(ctx).isEmpty()
                        || ctx.state().player(ctx.controller()).monsters().stream().anyMatch(CrmsScriptsA::isAssault))
                .cost(Cost.choose("ygocraft.select.banish_cost",
                        ctx -> from(ctx.state().player(ctx.controller()).graveyard(), c -> Filters.hasName(c, ACTIVATE)), 1,
                        (ctx, chosen) -> ctx.banish(chosen.getFirst())))
                .resolve(ctx -> {
                    ctx.destroyAll(List.copyOf(ctx.state().player(ctx.controller()).monsters()));
                    ctx.andThen(next -> {
                        List<CardInstance> list = revivable(next);
                        if (list.isEmpty() || next.state().player(next.controller()).freeMonsterZone() < 0) return;
                        CardInstance c = next.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                        BattlePosition pos = next.choosePosition(c);
                        if (!next.specialSummonProperly(c, next.controller(), pos)) return;
                        next.negateEffects(c);
                        next.forbidTribute(c, false);
                        next.setCardCounter(c, EffectContext.BANISH_ON_LEAVE, 1);
                    });
                }).build()));

        // Assault Slash — avec un /Assault Mode : détruit tous les monstres face recto.
        r.register(SimpleScript.of(40012727L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(CrmsScriptsA::controlsAssault)
                .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList())).build()));

        // Assault Counter — Contre-Piège : annule l'activation d'une Magie, d'un Piège ou d'un effet de monstre et détruit la carte.
        r.register(SimpleScript.of(76407432L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> controlsAssault(ctx) && negatable(ctx))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }).build()));

        // Assault Armor — à un Guerrier qui est votre seul monstre : +300 ; envoyez-la : il attaque deux fois.
        EffectParts.CardFilter lone = (ctx, c) -> faceUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.WARRIOR
                && ctx.state().player(c.controller()).monsters().size() == 1;
        r.register(new SimpleScript(88190790L, List.of(MrdScripts.equipActivation(lone, 300, 0), LobScripts.equipOnlyTo(lone),
                EffectDefinition.builder("twice", IGNITION)
                        .condition(ctx -> ctx.state().phase() == Phase.MAIN1 && ctx.state().turnPlayer() == ctx.controller()
                                && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(ctx.source()) != null)
                        .cost(Cost.sending(Cost.of(ctx -> ctx.equippedMonster(ctx.source()) != null, ctx -> {
                            ctx.setCostValue(ctx.equippedMonster(ctx.source()).uid);
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue());
                            if (m != null && faceUp(m)) ctx.allowAttacks(m, 2);
                        }).build())));

        // Assault Mercenary — 1/tour : « Assault Mode Activate » (main/Cimetière) au Deck : détruit 1 Magie/Piège adverse.
        r.register(SimpleScript.of(77036039L, EffectDefinition.builder("strike", IGNITION).oncePerTurn().destroysTargets()
                .condition(ctx -> faceUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.return_to_deck",
                        ctx -> Stream.concat(ctx.state().player(ctx.controller()).hand().stream(),
                                ctx.state().player(ctx.controller()).graveyard().stream()).filter(c -> Filters.hasName(c, ACTIVATE)).toList(), 1,
                        (ctx, chosen) -> ctx.shuffleIntoDeckOf(chosen.getFirst(), ctx.controller())))
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Assault Beast — défaussez-la : « Assault Mode Activate » du Deck à la main.
        r.register(SimpleScript.of(3431737L, EffectDefinition.builder("fetch", IGNITION).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && !activators(ctx).isEmpty())
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> {
                    List<CardInstance> list = activators(ctx);
                    if (list.isEmpty()) return;
                    ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", list, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static List<CardInstance> activators(EffectContext ctx) {
        return from(ctx.state().player(ctx.controller()).deck(), c -> Filters.hasName(c, ACTIVATE));
    }

    private static List<CardInstance> revivable(EffectContext ctx) {
        return from(ctx.state().player(ctx.controller()).graveyard(), c -> isAssault(c) && ctx.canBeSpecialSummonedProperly(c));
    }

    private static boolean negatable(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.source() == null) return false;
        return link.effect().type() == CARD_ACTIVATION || link.source().data.isMonster();
    }

    // ------------------------------------------------------------------ Synchros

    private static void synchros(CardScriptRegistry r) {
        // Arcanite Magician — Invoqué par Synchro : 2 compteurs ; +1000 ATK chacun ; retirez 1 de votre Terrain : détruit 1 carte adverse.
        r.register(new SimpleScript(31924889L, List.of(
                charge((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.SYNCHRO),
                arcaneAura(),
                EffectDefinition.builder("zap", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> faceUp(ctx.source()))
                        .cost(MfcScripts.removeOwnSpellCounters(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        // Hyper Psychic Blaster — perce-défense ; fin du Damage Step : LP = ATK - DEF du Défenseur attaqué.
        r.register(new SimpleScript(95526884L, List.of(
                EffectDefinition.builder("pierce", CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()).build(),
                EffectDefinition.builder("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    CardInstance t = a.attackerUid() == ctx.source().uid && a.targetUid() > 0 ? ctx.state().card(a.targetUid()) : null;
                    ctx.setCardCounter(ctx.source(), "foe", t != null && !t.position().isAttack() ? t.uid : 0);
                }).build(),
                EffectDefinition.builder("surplus", TRIGGER).allowedInDamageStep().recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> endOfDamageStep(e) && faceUp(ctx.source()) && surplus(ctx) > 0)
                        .resolve(ctx -> {
                            int gain = surplus(ctx);
                            ctx.setCardCounter(ctx.source(), "foe", 0);
                            if (gain > 0) ctx.gainLifePoints(ctx.controller(), gain);
                        }).build())));

        // Dark Strike Fighter — MP1, 1/tour : Sacrifiez 1 monstre, dommages = Niveau x 200.
        r.register(SimpleScript.of(32646477L, EffectDefinition.builder("barrage", IGNITION).hardOncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> ctx.state().phase() == Phase.MAIN1 && faceUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters(), 1, (ctx, chosen) -> {
                    ctx.setCostValue(ctx.level(chosen.getFirst()));
                    ctx.tribute(chosen.getFirst());
                }))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 200 * ctx.costValue())).build()));

        // Cosmic Fortress Gol'gar — renvoie des Magies/Pièges face recto et répartit autant de Compteurs A ; ou 2 Compteurs A :
        // détruit 1 carte adverse.
        r.register(new SimpleScript(68319538L, List.of(
                EffectDefinition.builder("recall", IGNITION).oncePerTurn()
                        .condition(ctx -> faceUp(ctx.source()))
                        .target(Targeting.upTo(12, Filters.spellTrapOnField().and((ctx, c) -> c.isFaceUp())))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && c.isFaceUp()).toList();
                            List<CardInstance> marks = ctx.state().monstersOnField().stream()
                                    .filter(c -> c.isFaceUp() && !back.contains(c)).toList();
                            Map<CardInstance, Integer> counts = new LinkedHashMap<>();
                            for (int i = 0; i < back.size() && !marks.isEmpty(); i++)
                                counts.merge(ctx.select("ygocraft.select.a_counter", marks, 1, 1).getFirst(), 1, Integer::sum);
                            back.forEach(ctx::returnToHand);
                            counts.forEach((m, n) -> ctx.setCardCounter(m, A_COUNTER, ctx.cardCounter(m, A_COUNTER) + n));
                        }).build(),
                EffectDefinition.builder("purge", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> faceUp(ctx.source()))
                        .cost(removeACounters(2))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));
    }

    private static int surplus(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "foe");
        CardInstance t = uid > 0 ? ctx.state().card(uid) : null;
        if (t == null || !ctx.foughtInLastBattle(ctx.source())) return 0;
        int def = t.zone() == ZoneType.MONSTER_ZONE ? ctx.effectiveDef(t) : ctx.originalDef(t);
        return ctx.effectiveAtk(ctx.source()) - def;
    }

    private static List<CardInstance> aHolders(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp() && ctx.cardCounter(c, A_COUNTER) > 0).toList();
    }

    /** Coût « remove N A-Counters from anywhere » : le joueur choisit les cartes à vider d'abord. */
    private static Cost removeACounters(int n) {
        return new Cost() {
            public boolean canPay(EffectContext ctx) {
                return aHolders(ctx).stream().mapToInt(c -> ctx.cardCounter(c, A_COUNTER)).sum() >= n;
            }
            public EffectParts.CostChoice choice(EffectContext ctx) {
                List<CardInstance> h = aHolders(ctx);
                return h.size() <= 1 ? null : new EffectParts.CostChoice("ygocraft.select.a_counter", h, 1, Math.min(n, h.size()));
            }
            public void pay(EffectContext ctx) { pay(ctx, List.of()); }
            public void pay(EffectContext ctx, List<CardInstance> chosen) {
                List<CardInstance> order = new ArrayList<>(chosen);
                for (CardInstance c : aHolders(ctx)) if (!order.contains(c)) order.add(c);
                int left = n;
                for (CardInstance c : order) {
                    int take = Math.min(left, ctx.cardCounter(c, A_COUNTER));
                    if (take > 0) ctx.setCardCounter(c, A_COUNTER, ctx.cardCounter(c, A_COUNTER) - take);
                    left -= take;
                }
            }
        };
    }
}
