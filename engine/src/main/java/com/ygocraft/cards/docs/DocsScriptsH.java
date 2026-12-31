package com.ygocraft.cards.docs;

import com.ygocraft.cards.core.CoreScriptsE;
import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Dimension of Chaos, lot H. */
final class DocsScriptsH {
    private DocsScriptsH() {}

    private static final String PAL = "Performapal", MAGE = "Performage", FRIGHT = "Frightfur", FLUFF = "Fluffal",
            ODD = "Odd-Eyes", BOT = "Deskbot", VENDOR = "Toy Vendor";

    static void register(CardScriptRegistry r) {
        performapals(r);
        frightfurs(r);
        oddEyes(r);
        others(r);
        extraDeck(r);
    }

    // =========================================================================== Performapal / Performage

    private static void performapals(CardScriptRegistry r) {
        // Performapal Secondonkey
        add(r, 15978426L, on("second_send", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep()
                .when((ctx, e) -> summonedSelf(ctx, e))
                .condition(ctx -> !donkeyCards(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = donkeyCards(ctx);
                    if (found.isEmpty()) return;
                    boolean hand = twoScales(ctx);
                    CardInstance c = ctx.select(hand ? "ygocraft.select.add_to_hand" : "ygocraft.select.send_to_grave", found, 1, 1).getFirst();
                    boolean toHand = hand && ctx.addable(c) && (!ctx.canReachGraveyard(c)
                            || ctx.chooseOption(ctx.controller(), "ygocraft.select.hand_or_grave",
                            List.of("ygocraft.option.add_to_hand", "ygocraft.option.send_to_grave")) == 0);
                    if (toHand) ctx.returnToHand(c);
                    else ctx.sendToGraveyard(c);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Performapal Splashmammoth
        add(r, 52963531L,
                on("pend_mammoth", EffectType.TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> inPendulum(ctx) && ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE
                                && e instanceof DuelEvent.Summoned s && s.player() == ctx.controller()
                                && isFusion(ctx.state().card(s.uid())))
                        .condition(ctx -> inPendulum(ctx) && !oddEyesInExtra(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!inPendulum(ctx)) return;
                            summonOne(ctx, oddEyesInExtra(ctx));
                        }),
                on("mammoth_fuse", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.usedOncePerDuel("mammoth")
                                && LobScripts.canFuse(ctx, DocsScriptsH::isDragon, true))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedOncePerDuel("mammoth")))
                        .resolve(ctx -> LobScripts.fuse(ctx, false, DocsScriptsH::isDragon, true)));

        // Performapal Helpprincess
        add(r, 88358139L, on("help", EffectType.TRIGGER).optional().canMissTiming().fromHand().specialSummons()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE
                        && e instanceof DuelEvent.Summoned s && s.player() == ctx.controller() && normalOrSpecial(s.type())
                        && helped(ctx.state().card(s.uid())))
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }));

        // Performage Plushfire
        add(r, 7563579L,
                on("pend_plush", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .inflictsDamage(DamageThreat.BOTH)
                        .when((ctx, e) -> inPendulum(ctx) && e instanceof DuelEvent.CardDestroyed d && performageFell(ctx, d))
                        .condition(ctx -> inPendulum(ctx) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (!inPendulum(ctx) || me(ctx).freeMonsterZone() < 0 || !ctx.canBeSpecialSummoned(ctx.source())) return;
                            if (!ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()))) return;
                            ctx.then();
                            ctx.inflictDamage(ctx.controller(), 500);
                        }),
                on("plush_call", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.zoneWhenItLeftTheField(ctx.source()).isOnField())
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !mages(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = mages(ctx);
                            if (me(ctx).freeMonsterZone() < 0 || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }));
    }

    // =========================================================================== Frightfur / Fluffal

    private static void frightfurs(CardScriptRegistry r) {
        // Fluffal Wings
        add(r, 72413000L, on("grave_wings", EffectType.IGNITION).hardOncePerTurn().drawsCards()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !vendors(ctx).isEmpty() && me(ctx).deck().size() > 0)
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                        ctx -> ctx.banish(ctx.source())))
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && Filters.isArchetype(c, FLUFF)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.banish(t);
                    if (t.zone() != ZoneType.BANISHED || me(ctx).deck().isEmpty()) return;
                    ctx.draw(ctx.controller(), 1);
                    List<CardInstance> toys = vendors(ctx).stream().filter(ctx::canReachGraveyard).toList();
                    if (toys.isEmpty() || me(ctx).deck().isEmpty()) return;
                    if (ctx.chooseOption(ctx.controller(), "ygocraft.select.send_vendor",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
                    ctx.then();
                    CardInstance toy = toys.getFirst();
                    ctx.sendToGraveyard(toy);
                    if (toy.zone() == ZoneType.GRAVEYARD) ctx.draw(ctx.controller(), 1);
                }));

        // Frightfur Sabre-Tooth
        add(r, 80889750L,
                on("sabre_revive", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FUSION)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && Filters.isArchetype(c, FRIGHT) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }),
                EffectDefinition.builder("sabre_boost", EffectType.CONTINUOUS)
                        .aura(new com.ygocraft.engine.effect.EffectParts.StatAura(
                                (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, FRIGHT), 400, 0)),
                rule("sabre_battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, DocsScriptsH::fusedWithThree),
                rule("sabre_effect", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, DocsScriptsH::fusedWithThree));

        // Frightfur March
        add(r, 74416026L, on("activate", EffectType.CARD_ACTIVATION).specialSummons().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.controller() != ctx.controller() && activation(link)
                            && !targetedFrights(ctx, link).isEmpty();
                })
                .resolve(DocsScriptsH::march));
    }

    private static boolean fusedWithThree(EffectContext ctx, CardInstance c) {
        return c == ctx.source() && ctx.fusionMaterialCount(c) >= 3;
    }

    private static boolean activation(com.ygocraft.engine.chain.ChainLink link) {
        return link.effect().type() == EffectType.CARD_ACTIVATION || link.source().data.isMonster();
    }

    private static List<CardInstance> targetedFrights(EffectContext ctx, com.ygocraft.engine.chain.ChainLink link) {
        List<CardInstance> out = new ArrayList<>();
        for (int uid : link.targetUids()) {
            CardInstance c = ctx.state().card(uid);
            if (c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                    && Filters.isArchetype(c, FRIGHT)) out.add(c);
        }
        return out;
    }

    private static void march(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null) return;
        List<CardInstance> mine = targetedFrights(ctx, link);
        if (!ctx.negateActivationOnly(link)) return;
        CardInstance bad = link.source();
        if (ctx.state().card(bad.uid) != bad || !bad.zone().isOnField() || !ctx.destroy(bad)) return;
        List<CardInstance> alive = mine.stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE && ctx.canReachGraveyard(c)).toList();
        List<CardInstance> fusions = marchFusions(ctx);
        if (alive.isEmpty() || fusions.isEmpty()) return;
        if (ctx.chooseOption(ctx.controller(), "ygocraft.select.march_summon",
                List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
        ctx.then();
        CardInstance sent = ctx.select("ygocraft.select.send_to_grave", alive, 1, 1).getFirst();
        ctx.sendToGraveyard(sent);
        if (sent.zone() != ZoneType.GRAVEYARD) return;
        List<CardInstance> now = marchFusions(ctx);
        if (now.isEmpty()) return;
        CardInstance f = ctx.select("ygocraft.select.special_summon", now, 1, 1).getFirst();
        if (!ctx.fusionSummonWithSent(f, List.of())) return;
        int life = f.incarnation(), turn = ctx.state().turnNumber();
        boolean own = ctx.state().turnPlayer() == ctx.controller();
        int when = own ? (ctx.state().phase() == Phase.END ? turn + 2 : turn) : turn + 1;
        ctx.atEndPhaseOfTurn(when, c2 -> {
            if (f.zone() == ZoneType.MONSTER_ZONE && f.incarnation() == life) c2.banish(f);
        });
    }

    private static List<CardInstance> marchFusions(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> isFusion(c) && c.data.monster().level() >= 8 && Filters.isArchetype(c, FRIGHT)
                && !ctx.controlsUniqueCopy(c) && !ctx.specialSummonBlocked(c)).toList();
    }

    // =========================================================================== Odd-Eyes

    private static void oddEyes(CardScriptRegistry r) {
        // Odd-Eyes Vortex Dragon
        add(r, 53262004L,
                on("vortex_bounce", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && specialType(s.type()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && c.position() == BattlePosition.FACE_UP_ATTACK))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                on("vortex_negate", EffectType.QUICK).hardOncePerTurn().allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().source() != ctx.source()
                                && activation(ctx.respondingTo()) && !extraPendulums(ctx).isEmpty())
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            List<CardInstance> found = extraPendulums(ctx);
                            if (link == null || found.isEmpty()) return;
                            CardInstance p = ctx.select("ygocraft.select.shuffle_into_deck", found, 1, 1).getFirst();
                            CardInstance moved = ctx.shuffleIntoDeckOf(p, p.owner);
                            if (moved == null) return;
                            ctx.shuffleDeck(p.owner);
                            ctx.negateActivation(link);
                        }));

        // Odd-Eyes Fusion
        add(r, 48144509L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !dragonFusions(ctx).isEmpty())
                .resolve(DocsScriptsH::oddEyesFusion));
    }

    /** « Odd-Eyes » de l'Extra Deck utilisables comme Matériels (2 au plus), seulement si vous n'avez aucun monstre et l'adversaire 2 ou plus. */
    private static List<CardInstance> extraOdd(EffectContext ctx, CardInstance fusion) {
        if (!me(ctx).monsters().isEmpty() || ctx.state().player(ctx.opponent()).monsters().size() < 2) return List.of();
        return me(ctx).extraDeck().stream().filter(c -> c != fusion && c.data.isMonster() && Filters.isArchetype(c, ODD)
                && MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c)) && ctx.canReachGraveyard(c)).toList();
    }

    private static List<CardInstance> handAndField(EffectContext ctx, CardInstance fusion) {
        List<CardInstance> pool = new ArrayList<>(me(ctx).hand().stream().filter(c -> c.data.isMonster()).toList());
        pool.addAll(me(ctx).monsters());
        return LobScripts.supportPool(ctx, fusion, pool).stream()
                .filter(c -> MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c))).toList();
    }

    private static boolean extraUsable(EffectContext ctx, CardInstance f) {
        List<CardInstance> extra = extraOdd(ctx, f), base = handAndField(ctx, f);
        if (extra.isEmpty()) return false;
        for (int i = 0; i < extra.size(); i++)
            for (int j = i; j < extra.size(); j++) {
                List<CardInstance> pool = new ArrayList<>(base);
                pool.add(extra.get(i));
                if (j != i) pool.add(extra.get(j));
                if (MaterialRules.fusionPossible(f.data, pool.stream().map(ctx::materialData).toList())) return true;
            }
        return false;
    }

    private static List<CardInstance> dragonFusions(EffectContext ctx) {
        if (ctx.isRuleActive(RestrictionKind.NO_FUSION_SUMMONS)) return List.of();
        return me(ctx).extraDeck().stream().filter(f -> isFusion(f) && isDragon(f) && !ctx.controlsUniqueCopy(f) && !ctx.specialSummonBlocked(f)
                && !f.data.text().contains("You do not use \"Polymerization\"")
                && (extraUsable(ctx, f) || MaterialRules.fusionPossible(f.data, handAndField(ctx, f).stream().map(ctx::materialData).toList()))).toList();
    }

    private static void oddEyesFusion(EffectContext ctx) {
        List<CardInstance> options = dragonFusions(ctx);
        if (options.isEmpty()) return;
        CardInstance fusion = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
        List<CardInstance> extra = extraOdd(ctx, fusion);
        List<CardInstance> pool = new ArrayList<>(handAndField(ctx, fusion));
        pool.addAll(extra);
        int n = MaterialRules.fusionCount(fusion.data);
        // un par un : chaque choix garde une suite valide avec 2 cartes de l'Extra Deck au plus
        List<CardInstance> mats = new ArrayList<>();
        while (mats.size() < n) {
            List<CardInstance> next = pool.stream().filter(c -> !mats.contains(c)).filter(c -> {
                List<CardInstance> with = new ArrayList<>(mats);
                with.add(c);
                return completes(ctx, fusion, pool, extra, with, n);
            }).toList();
            if (next.isEmpty()) return;
            mats.add(ctx.select("ygocraft.select.fusion_materials", next, 1, 1).getFirst());
        }
        BattlePosition pos = ctx.choosePosition(fusion);
        boolean fromExtra = mats.stream().anyMatch(extra::contains);
        boolean ok;
        if (fromExtra) {
            ctx.lendFusionMaterials(mats.stream().filter(extra::contains).toList());
            ok = ctx.fusionSummonExact(fusion, mats);
        } else ok = ctx.fusionSummon(fusion, mats);
        if (ok) ctx.summonedInPosition(fusion, pos);
    }

    private static boolean completes(EffectContext ctx, CardInstance fusion, List<CardInstance> pool, List<CardInstance> extra,
                                     List<CardInstance> chosen, int n) {
        if (chosen.stream().filter(extra::contains).count() > 2) return false;
        if (chosen.size() == n) return MaterialRules.fusion(fusion.data, chosen.stream().map(ctx::materialData).toList());
        for (CardInstance c : pool) {
            if (chosen.contains(c)) continue;
            List<CardInstance> with = new ArrayList<>(chosen);
            with.add(c);
            if (completes(ctx, fusion, pool, extra, with, n)) return true;
        }
        return false;
    }

    // =========================================================================== autres monstres, Pièges

    private static void others(CardScriptRegistry r) {
        // Deskbot 006
        add(r, 55106249L,
                on("pend_lock_unnegatable", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CONTROLLER_CANNOT_PENDULUM_SUMMON_MATCHING, (ctx, c) -> !Filters.isArchetype(c, BOT)),
                on("bot_turn", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> summonedSelf(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.changePosition(t, t.position() == BattlePosition.FACE_UP_ATTACK
                                    ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }),
                EffectDefinition.builder("bot_boost", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> 500 * (int) me(ctx).extraDeck().stream()
                                .filter(c -> c.isFaceUp() && Filters.isArchetype(c, BOT)).count(), ctx -> 0),
                on("bot_back", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.leftFromPendulumZone(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.isArchetype(c, BOT) && ctx.addable(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Igknight Cavalier (l'effet Pendule est celui des autres Igknight)
        CoreScriptsE.igknightScale(r, 67273917L);

        // Vector Pendulum, the Dracoverlord
        add(r, 69512157L, rule("pend_vector_mute", RestrictionKind.NEGATE_OPPONENT_PENDULUM_ZONES, (ctx, c) -> false));

        // Dr. Frankenderp
        add(r, 27995943L, on("derp_look", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> summonedSelf(ctx, e))
                .condition(ctx -> !me(ctx).deck().isEmpty())
                .cost(Cost.payLp(500))
                .resolve(ctx -> {
                    List<CardInstance> deck = me(ctx).deck();
                    if (deck.isEmpty()) return;
                    CardInstance top = deck.getFirst();
                    ctx.selectRevealed("ygocraft.select.derp_look", List.of(top), 1, 1);
                    boolean take = ctx.addable(top) && ctx.chooseOption(ctx.controller(), "ygocraft.select.derp_where",
                            List.of("ygocraft.option.deck_bottom", "ygocraft.option.add_to_hand")) == 1;
                    if (!take) { ctx.sendToDeckBottom(top); return; }
                    ctx.reveal(top);
                    ctx.returnToHand(top);
                    if (top.zone() == ZoneType.HAND) ctx.skipNextPhase(ctx.controller(), Phase.DRAW);
                }));

        // Grand Horn of Heaven
        add(r, 1637760L, on("activate", EffectType.CARD_ACTIVATION).drawsCards().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> ctx.respondingTo() == null && ctx.state().turnPlayer() == ctx.opponent()
                        && (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2)
                        && !hornVictims(ctx).isEmpty() && !ctx.state().player(ctx.opponent()).deck().isEmpty())
                .resolve(ctx -> {
                    hornVictims(ctx).forEach(ctx::negateSummon);
                    ctx.draw(ctx.opponent(), 1);
                    ctx.endMainPhaseNow();
                }));
    }

    private static List<CardInstance> hornVictims(EffectContext ctx) {
        return ctx.beingSummoned().stream().filter(c -> c.controller() == ctx.opponent()).toList();
    }

    // =========================================================================== Extra Deck

    private static void extraDeck(CardScriptRegistry r) {
        // Minerva, the Exalted Lightsworn
        add(r, 30100551L,
                on("minerva_mill", EffectType.IGNITION).hardOncePerTurn().drawsCards()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.milling(3, Cost.detach(1)))
                        .resolve(ctx -> {
                            int light = mill(ctx);
                            if (light == 0) return;
                            ctx.then();
                            ctx.draw(ctx.controller(), Math.min(light, me(ctx).deck().size()));
                        }),
                on("minerva_fall", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && (d.byBattle() || ctx.destroyedBy(ctx.source()) == 1 - ctx.source().owner
                                        && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner))
                        .condition(ctx -> ctx.canSendDeckToGraveyard(3))
                        .resolve(ctx -> {
                            int light = mill(ctx);
                            if (light == 0) return;
                            List<CardInstance> field = fieldCards(ctx);
                            if (field.isEmpty()) return;
                            if (ctx.chooseOption(ctx.controller(), "ygocraft.select.minerva_destroy",
                                    List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
                            ctx.then();
                            ctx.destroyAll(ctx.select("ygocraft.select.destroy", field, 1, Math.min(light, field.size())));
                        }));

        // Number 23: Lancelot, Dark Knight of the Underworld
        add(r, 66547759L,
                rule("lance_direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source() && !c.overlayUnits().isEmpty()),
                on("lance_strike", EffectType.TRIGGER).optional().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.opponent() && b.sourceUid() == ctx.source().uid)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                on("lance_must", EffectType.CONTINUOUS).restriction(RestrictionKind.MANDATORY_CHAIN_RESPONSE, Filters.self()),
                on("lance_negate", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.source().overlayUnits().isEmpty() && ctx.respondingTo() != null
                                && ctx.respondingTo().source() != ctx.source() && activation(ctx.respondingTo()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            var link = ctx.respondingTo();
                            if (!monsterUp(me) || me.overlayUnits().isEmpty() || link == null) return;
                            ctx.detachMaterial(ctx.select("ygocraft.select.detach", List.copyOf(me.overlayUnits()), 1, 1).getFirst());
                            ctx.negateActivationOnly(link);
                        }));

        // Majester Paladin, the Ascending Dracoslayer
        add(r, 88722973L,
                on("majester_fetch", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .resolve(ctx -> ctx.atEndPhase(c2 -> {
                            List<CardInstance> found = c2.state().player(c2.controller()).deck().stream()
                                    .filter(c -> isPendulum(c) && c2.addable(c)).toList();
                            if (found.isEmpty()) return;
                            c2.returnToHand(c2.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            c2.shuffleDeck(c2.controller());
                        })),
                on("majester_call", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && !slayers(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<CardInstance> found = slayers(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c)))
                                ctx.restrictXyzMaterialToRaces(c, java.util.Set.of());   // aucun Xyz ne l'accepte
                        }));

        // Elder Entity Norden
        add(r, 17412721L,
                on("norden_wake", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && specialType(s.type()))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && c.data.monster().hasLevel() && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0 || !ctx.canBeSpecialSummoned(t)) return;
                            if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            ctx.negateEffects(t);
                            if (!monsterUp(ctx.source())) return;
                            ctx.setCardCounter(ctx.source(), "norden", t.uid + 1);
                            ctx.setCardCounter(ctx.source(), "norden_life", t.incarnation() + 1);
                        }),
                on("norden_left", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField()
                                && ctx.previousCardCounter(ctx.source(), "norden") > 0)
                        .resolve(ctx -> {
                            CardInstance t = ctx.state().card(ctx.previousCardCounter(ctx.source(), "norden") - 1);
                            if (t != null && t.zone() == ZoneType.MONSTER_ZONE
                                    && t.incarnation() == ctx.previousCardCounter(ctx.source(), "norden_life") - 1) ctx.banish(t);
                        }));
    }

    /** Envoie les 3 cartes du dessus au Cimetière ; nombre de « Lightsworn » qui y sont arrivées. */
    private static int mill(EffectContext ctx) {
        List<CardInstance> top = List.copyOf(me(ctx).deck().subList(0, Math.min(3, me(ctx).deck().size())));
        ctx.sendTopOfDeckToGraveyard(ctx.controller(), 3);
        return (int) top.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD && Filters.isArchetype(c, "Lightsworn")).count();
    }

    // =========================================================================== aides

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean isFusion(CardInstance c) { return c != null && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION; }

    private static boolean isDragon(CardInstance c) { return c.data.isMonster() && c.data.monster().race() == MonsterRace.DRAGON; }

    private static boolean isPendulum(CardInstance c) { return c.data.isMonster() && c.data.monster().isPendulum(); }

    private static boolean inPendulum(EffectContext ctx) { return me(ctx).pendulumScales().contains(ctx.source()); }

    private static boolean twoScales(EffectContext ctx) { return me(ctx).pendulumScales().size() == 2; }

    private static boolean specialType(SummonType t) {
        return t != SummonType.NORMAL && t != SummonType.TRIBUTE && t != SummonType.FLIP && t != SummonType.SET;
    }

    private static boolean normalOrSpecial(SummonType t) { return t != SummonType.FLIP && t != SummonType.SET; }

    /** « When/If this card is Normal or Special Summoned » */
    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && normalOrSpecial(s.type());
    }

    private static boolean helped(CardInstance c) {
        return c != null && monsterUp(c) && Filters.isArchetype(c, PAL) && !Filters.hasName(c, "Performapal Helpprincess");
    }

    private static List<CardInstance> donkeyCards(EffectContext ctx) {
        boolean hand = twoScales(ctx);
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, PAL) && !Filters.hasName(c, "Performapal Secondonkey")
                && (ctx.canReachGraveyard(c) || hand && ctx.addable(c))).toList();
    }

    private static List<CardInstance> oddEyesInExtra(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> c.isFaceUp() && isPendulum(c) && Filters.isArchetype(c, ODD)
                && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static List<CardInstance> slayers(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> c.isFaceUp() && isPendulum(c) && Filters.isArchetype(c, "Dracoslayer")
                && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static List<CardInstance> extraPendulums(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> c.isFaceUp() && isPendulum(c)).toList();
    }

    private static void summonOne(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    private static boolean performageFell(EffectContext ctx, DuelEvent.CardDestroyed d) {
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c.data.isMonster() && Filters.isArchetype(c, MAGE) && ctx.wasFaceUpWhenItLeftTheField(c)
                && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    private static List<CardInstance> mages(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : me(ctx).hand()) if (mage(ctx, c)) out.add(c);
        for (CardInstance c : me(ctx).deck()) if (mage(ctx, c)) out.add(c);
        return out;
    }

    private static boolean mage(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, MAGE) && !Filters.hasName(c, "Performage Plushfire") && ctx.canBeSpecialSummoned(c);
    }

    private static List<CardInstance> vendors(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(me(ctx).spellTraps());
        if (me(ctx).fieldZone() != null) out.add(me(ctx).fieldZone());
        return out.stream().filter(c -> c.isFaceUp() && Filters.hasName(c, VENDOR)).toList();
    }

    private static List<CardInstance> fieldCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, affected);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
