package com.ygocraft.cards.ptdn;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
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
import com.ygocraft.engine.summon.MaterialRules;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.ptdn.PtdnScripts.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** PTDN, lot C : Magies. */
final class PtdnScriptsC {
    private PtdnScriptsC() {}

    static final CardData EVIL_TOKEN = token(75524093L, "Evil Token", Attribute.DARK, MonsterRace.FIEND, 7, 2500, 2500);
    static final CardData DOOMSDAY_TOKEN = token(46173680L, "Doomsday Token", Attribute.DARK, MonsterRace.FIEND, 1, 0, 0);

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean gladiator(CardInstance c) { return c.data.isMonster() && c.data.name().contains("Gladiator Beast"); }

    private static boolean neosFusion(CardInstance c) {
        return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION && c.data.text().contains("\"Elemental HERO Neos\"");
    }

    static void register(CardScriptRegistry r) {
        // Rainbow Veil : en Battle Phase, le monstre qui combat le monstre équipé voit ses effets annulés.
        add(r, SimpleScript.of(12735388L, MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                EffectDefinition.builder("negate", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || !up(ctx.source())) return;
                    CardInstance holder = ctx.equippedMonster(ctx.source());
                    if (holder == null) return;
                    int foeUid = a.attackerUid() == holder.uid ? a.targetUid() : a.targetUid() == holder.uid ? a.attackerUid() : -1;
                    CardInstance foeCard = foeUid < 0 ? null : ctx.state().card(foeUid);
                    if (foeCard == null || foeCard.controller() == holder.controller()) return;
                    int uid = foeCard.uid, life = foeCard.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c.uid == uid && c.incarnation() == life
                            && c2.state().phase() == Phase.BATTLE);
                }).build()));

        // Super Polymerization : défaussez 1 ; Fusion avec des monstres de l'un ou l'autre Terrain ; aucune réponse.
        add(r, SimpleScript.of(48130397L,
                rule("no_response", RestrictionKind.NO_CARD_ACTIVATIONS_IN_RESPONSE, (ctx, c) -> false),
                act().speed(SpellSpeed.TWO).specialSummons()
                        .condition(ctx -> !fieldFusions(ctx).isEmpty() || !com.ygocraft.cards.lob.LobScripts.supportOptions(ctx).isEmpty())
                        .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                        .resolve(ctx -> {
                            List<CardInstance> normal = fieldFusions(ctx);
                            List<CardInstance> options = new java.util.ArrayList<>(normal);
                            com.ygocraft.cards.lob.LobScripts.supportOptions(ctx).stream().filter(c -> !options.contains(c)).forEach(options::add);
                            if (options.isEmpty()) return;
                            CardInstance f = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
                            if (com.ygocraft.cards.lob.LobScripts.useSupport(ctx, f, normal.contains(f))) {
                                com.ygocraft.cards.lob.LobScripts.supportFuse(ctx, f);
                                return;
                            }
                            List<CardInstance> pool = bothMonsters(ctx).filter(c -> c.isFaceUp() && MaterialRules.fusionMaterial(f.data, ctx.materialData(c))).toList();
                            int n = MaterialRules.fusionCount(f.data);
                            if (pool.size() < n) return;
                            List<CardInstance> mats = ctx.select("ygocraft.select.fusion_materials", pool, n, n);
                            BattlePosition pos = ctx.choosePosition(f);
                            if (ctx.fusionSummonFromEitherField(f, mats)) ctx.summonedInPosition(f, pos);
                        }).build()));

        // Vicious Claw
        add(r, SimpleScript.of(75524092L,
                EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.cardCounter(ctx.source(), "claw_turn") != ctx.state().turnNumber())
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.equip(ctx.source(), ctx.target(0), 300, 0); }).build(),
                rule("shield", RestrictionKind.DESTROYED_INSTEAD_IN_BATTLE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                rule("back", RestrictionKind.RETURNS_TO_HAND_AS_SUBSTITUTE, (ctx, c) -> false),
                EffectDefinition.builder("track", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    ctx.setCardCounter(ctx.source(), "claw_a", a.attackerUid() + 1);
                    ctx.setCardCounter(ctx.source(), "claw_t", a.targetUid() + 1);
                }).build(),
                EffectDefinition.builder("claw", TRIGGER).allowedInDamageStep().specialSummons().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.HAND && ctx.recentEvents().stream().anyMatch(x -> x instanceof DuelEvent.PhaseChanged pc
                                && pc.step() == com.ygocraft.engine.phase.BattleStep.DAMAGE))
                        .threatensMonsters()
                        .resolve(ctx -> {
                            int a = Math.max(ctx.cardCounter(ctx.source(), "claw_a"), ctx.previousCardCounter(ctx.source(), "claw_a")) - 1;
                            int t = Math.max(ctx.cardCounter(ctx.source(), "claw_t"), ctx.previousCardCounter(ctx.source(), "claw_t")) - 1;
                            CardInstance equipped = ctx.state().card(t);
                            // « sauf celui qui a combattu le monstre équipé »
                            int battler = equipped != null && equipped.controller() == ctx.controller() ? a : t;
                            List<CardInstance> victims = bothMonsters(ctx).filter(c -> c.uid != battler).toList();
                            if (!victims.isEmpty()) {
                                CardInstance v = ctx.select("ygocraft.select.destroy", victims, 1, 1).getFirst();
                                ctx.destroy(v);
                            }
                            ctx.setCardCounter(ctx.source(), "claw_turn", ctx.state().turnNumber());
                            ctx.inflictDamage(ctx.opponent(), 600);
                            if (foe(ctx).freeMonsterZone() >= 0) ctx.specialSummonToken(EVIL_TOKEN, ctx.opponent(), BattlePosition.FACE_UP_ATTACK);
                        }).build()));

        // Instant Neo Space
        add(r, SimpleScript.of(11913700L, MrdScripts.equipActivation(Filters.faceUpMonster().and((ctx, c) -> neosFusion(c)), 0, 0),
                LobScripts.equipOnlyTo((ctx, c) -> neosFusion(c)),
                EffectDefinition.builder("return_neos", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from().isOnField() && !m.to().isOnField()
                                && (m.uid() == ctx.cardCounter(ctx.source(), "neo_holder") - 1
                                || m.uid() == ctx.previousCardCounter(ctx.source(), "neo_holder") - 1))
                        .condition(ctx -> room(ctx) && !neosCards(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!room(ctx) || neosCards(ctx).isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", neosCards(ctx), 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build(),
                EffectDefinition.builder("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Equipped eq && eq.equipUid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), "neo_holder", eq.monsterUid() + 1);
                }).build()));

        // Mirage Tube
        add(r, SimpleScript.of(48017809L, act().speed(SpellSpeed.TWO).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.recentEvents().stream().anyMatch(e ->
                        e instanceof DuelEvent.AttackDeclared a && a.targetUid() >= 0 && ctx.state().card(a.targetUid()) != null
                                && ctx.state().card(a.targetUid()).controller() == ctx.controller() && ctx.state().card(a.targetUid()).isFaceUp()))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build()));

        // Spell Chronicle
        add(r, SimpleScript.of(74402414L,
                act().condition(ctx -> chroniclePool(ctx).size() >= 5 && !me(ctx).hand().stream().allMatch(c -> c == ctx.source()))
                        .cost(Cost.sending(Cost.of(ctx -> me(ctx).hand().stream().anyMatch(c -> c != ctx.source()),
                                ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).toList().forEach(ctx::sendToGraveyard)), ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).toList()))
                        .resolve(ctx -> {
                            List<CardInstance> pool = chroniclePool(ctx);
                            if (pool.size() < 5) return;
                            for (CardInstance c : ctx.select("ygocraft.select.banish_deck", pool, 5, 5)) {
                                ctx.banish(c);
                                ctx.setCardCounter(ctx.state().card(c.uid), "chronicle", ctx.source().uid + 1);
                            }
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                EffectDefinition.builder("count", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a)
                        ctx.setCardCounter(ctx.source(), "chron_link_" + a.number(), a.player() == ctx.opponent() && ctx.isSpellCardActivation(a) ? 1 : 0);
                    else if (e instanceof DuelEvent.ChainLinkResolved res && !res.fizzled() && up(ctx.source())
                            && ctx.cardCounter(ctx.source(), "chron_link_" + res.number()) == 1)
                        ctx.setCardCounter(ctx.source(), "shown_chronicle", ctx.cardCounter(ctx.source(), "shown_chronicle") + 1);
                }).build(),
                EffectDefinition.builder("recover", IGNITION)
                        .condition(ctx -> up(ctx.source()) && !chronicled(ctx).isEmpty())
                        .cost(Cost.of(ctx -> ctx.cardCounter(ctx.source(), "shown_chronicle") >= 2,
                                ctx -> ctx.setCardCounter(ctx.source(), "shown_chronicle", ctx.cardCounter(ctx.source(), "shown_chronicle") - 2)))
                        .resolve(ctx -> {
                            if (chronicled(ctx).isEmpty()) return;
                            ctx.returnToHand(ctx.select(ctx.opponent(), "ygocraft.select.banished_to_hand", chronicled(ctx), 1, 1).getFirst());
                        }).build(),
                EffectDefinition.builder("price", TRIGGER).inflictsDamage((ctx, p) -> p == ctx.controller())
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.SPELL_TRAP_ZONE
                                && !m.to().isOnField() && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controller(), 500 * chronicled(ctx).size())).build()));

        // Dimension Explosion
        add(r, SimpleScript.of(1896112L, act().speed(SpellSpeed.TWO).specialSummons()
                .condition(ctx -> !fusions(ctx).isEmpty())
                .resolve(ctx -> {
                    if (fusions(ctx).isEmpty()) return;
                    CardInstance fusion = ctx.select("ygocraft.select.return_fusion", fusions(ctx), 1, 1).getFirst();
                    java.util.Map<CardInstance, Integer> chosen = new java.util.LinkedHashMap<>();
                    for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                        var ps = ctx.state().player(p);
                        List<CardInstance> out = ps.banished().stream().filter(c -> c.isFaceUp() && c.data.isMonster() && ctx.canBeSpecialSummoned(c)).toList();
                        int max = Math.min(2, Math.min(out.size(), 5 - ps.monsters().size() + (p == ctx.controller() ? 1 : 0)));
                        if (max > 0) for (CardInstance c : ctx.select(p, "ygocraft.select.special_summon", out, 0, max)) chosen.put(c, p);
                    }
                    java.util.Map<CardInstance, BattlePosition> positions = new java.util.LinkedHashMap<>();
                    chosen.forEach((c, p) -> positions.put(c, ctx.choosePosition(p, c)));
                    ctx.returnToHand(fusion);                                   // Fusion : retour à l'Extra Deck
                    chosen.forEach((c, p) -> ctx.specialSummon(c, p, positions.get(c)));
                }).build()));

        // Cybernetic Zone
        add(r, SimpleScript.of(47295267L, act().speed(SpellSpeed.TWO)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                        && c.data.monster().frame() == MonsterFrame.FUSION && ctx.race(c) == MonsterRace.MACHINE))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int uid = t.uid, p = ctx.controller(), turn = ctx.state().turnNumber();
                    ctx.banish(t);
                    ctx.atEndPhaseOfTurn(turn, c2 -> {
                        CardInstance back = c2.state().card(uid);
                        if (back == null || back.zone() != ZoneType.BANISHED || !c2.returnToField(back, p, BattlePosition.FACE_UP_ATTACK)) return;
                        CardInstance now = c2.state().card(uid);
                        c2.modifyStats(now, c2.effectiveAtk(now), 0);
                        c2.watchEvents(turn + 2, (w, e) -> {
                            if (!(e instanceof DuelEvent.PhaseChanged ph) || ph.phase() != Phase.STANDBY || w.state().turnPlayer() != p
                                    || w.state().turnNumber() <= turn) return false;
                            CardInstance m = w.state().card(uid);
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) w.destroy(m);
                            return true;
                        });
                    });
                }).build()));

        // The Beginning of the End
        add(r, SimpleScript.of(73680966L, act().drawsCards().condition(ctx -> darkInGrave(ctx) >= 7 && ctx.canBanishFromGraveyard())
                .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> grave(ctx, c -> dark(ctx, c)), 5, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(ctx -> ctx.draw(ctx.controller(), 3)).build()));

        // Dark Eruption
        add(r, SimpleScript.of(674561L, act().target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && dark(ctx, c) && c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Fires of Doomsday (les Jetons ne sont Sacrifiables que pour un monstre TÉNÈBRES)
        r.register(SimpleScript.of(DOOMSDAY_TOKEN.id(), rule("dark", RestrictionKind.TRIBUTABLE_ONLY_FOR,
                (ctx, c) -> c.data.isMonster() && c.data.monster().attribute() == Attribute.DARK)));
        add(r, SimpleScript.of(46173679L, act().speed(SpellSpeed.TWO).specialSummons()
                .condition(ctx -> me(ctx).monsters().size() <= 3 && !ctx.hasSummonedThisTurn(ctx.controller()))
                .resolve(ctx -> {
                    if (me(ctx).monsters().size() > 3) return;
                    for (int i = 0; i < 2; i++) ctx.specialSummonToken(DOOMSDAY_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SUMMON, (c2, c) -> false);
                }).build()));

        // Chain Summoning
        add(r, SimpleScript.of(9952083L, act().speed(SpellSpeed.TWO)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().number() >= 2
                        && ctx.state().chain().links().stream().map(l -> l.source().data.name()).distinct().count() == ctx.state().chain().links().size())
                .resolve(ctx -> ctx.allowNormalSummonsThisTurn(3)).build()));

        // Acidic Downpour
        add(r, SimpleScript.of(35956022L, act().build(), EffectDefinition.builder("rain", CONTINUOUS)
                .aura(new com.ygocraft.engine.effect.EffectParts.StatAura(Filters.faceUpMonster().and(Filters.attribute(Attribute.EARTH)), -500, 400)).build()));

        // Six Samurai United
        add(r, SimpleScript.of(72345736L, act().build(),
                EffectDefinition.builder("bushido", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || !up(ctx.source())) return;
                    CardInstance m = ctx.state().card(s.uid());
                    if (m != null && m.data.name().contains("Six Samurai") && s.type() != com.ygocraft.engine.summon.SummonType.FLIP)
                        ctx.setCardCounter(ctx.source(), "shown_bushido", Math.min(2, ctx.cardCounter(ctx.source(), "shown_bushido") + 1));
                }).build(),
                EffectDefinition.builder("united", IGNITION).drawsCards()
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), "shown_bushido") > 0)
                        .cost(Cost.sending(Cost.of(ctx -> up(ctx.source()), ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), "shown_bushido"));
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> ctx.draw(ctx.controller(), ctx.costValue())).build()));

        // Gladiator Beast's Battle Archfiend Shield
        add(r, SimpleScript.of(8730435L, MrdScripts.equipActivation(Filters.faceUpMonster().and((ctx, c) -> gladiator(c)), 0, 0),
                LobScripts.equipOnlyTo((ctx, c) -> gladiator(c)),
                rule("shield", RestrictionKind.DESTROYED_INSTEAD, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                EffectDefinition.builder("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Equipped eq && eq.equipUid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), "holder", eq.monsterUid() + 1);
                }).build(),
                EffectDefinition.builder("home", TRIGGER).when(PtdnScripts::sentFromField)
                        .condition(ctx -> {
                            int uid = ctx.previousCardCounter(ctx.source(), "holder") - 1;
                            CardInstance m = uid < 0 ? null : ctx.state().card(uid);
                            return m != null && m.zone() == ZoneType.DECK && m.owner == ctx.controller();
                        })
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));

        // Gladiator Proving Ground
        add(r, SimpleScript.of(35224440L, act().condition(ctx -> !proving(ctx).isEmpty())
                .resolve(ctx -> search(ctx, proving(ctx))).build()));

        // Dark World Grimoire : monstre(s) défaussé(s) pour la limite de main en End Phase → 1 revient.
        add(r, SimpleScript.of(61623148L, act().build(),
                EffectDefinition.builder("grimoire", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDiscarded d && d.player() == ctx.controller()
                                && up(ctx.source()) && ctx.recentEvents().stream().anyMatch(x -> x instanceof DuelEvent.TurnStarted))   // limite de main
                        .condition(ctx -> room(ctx) && !discarded(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> discarded(ctx).contains(c)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.specialSummon(ctx.target(0), ctx.controller(), ctx.choosePosition(ctx.target(0)));
                        }).build(),
                EffectDefinition.builder("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.CardDiscarded d && d.player() == ctx.controller() && ctx.state().card(d.uid()) != null)
                        ctx.setCardCounter(ctx.state().card(d.uid()), "grimoire_turn", ctx.state().turnNumber());
                }).build()));

        // Allure of Darkness
        add(r, SimpleScript.of(1475311L, act().drawsCards().condition(ctx -> me(ctx).deck().size() >= 2)
                .resolve(ctx -> {
                    ctx.draw(ctx.controller(), 2);
                    ctx.then();
                    List<CardInstance> darks = me(ctx).hand().stream().filter(c -> dark(ctx, c)).toList();
                    if (darks.isEmpty()) me(ctx).hand().forEach(ctx::sendToGraveyard);
                    else ctx.andThen(next -> next.banish(next.select("ygocraft.select.banish_hand",
                            me(next).hand().stream().filter(c -> dark(next, c)).toList(), 1, 1).getFirst()));
                }).build()));
    }

    private static List<CardInstance> fieldFusions(EffectContext ctx) {
        if (ctx.isRuleActive(RestrictionKind.NO_FUSION_SUMMONS)) return List.of();
        List<CardData> pool = bothMonsters(ctx).filter(CardInstance::isFaceUp).map(ctx::materialData).toList();
        return me(ctx).extraDeck().stream().filter(f -> f.data.monster().frame() == MonsterFrame.FUSION && MaterialRules.fusionPossible(f.data, pool)).toList();
    }

    private static List<CardInstance> fusions(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && c.data.monster().frame() == MonsterFrame.FUSION).toList();
    }

    private static List<CardInstance> neosCards(EffectContext ctx) {
        return java.util.stream.Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard()).flatMap(List::stream)
                .filter(c -> Filters.hasName(c, "Elemental HERO Neos") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> chroniclePool(EffectContext ctx) { return deck(ctx, c -> !c.data.isMonster()); }

    private static List<CardInstance> chronicled(EffectContext ctx) {
        return me(ctx).banished().stream().filter(c -> ctx.cardCounter(c, "chronicle") == ctx.source().uid + 1).toList();
    }

    private static List<CardInstance> proving(EffectContext ctx) { return deck(ctx, c -> gladiator(c) && c.data.monster().levelAtMost(4)); }

    private static List<CardInstance> discarded(EffectContext ctx) {
        return grave(ctx, c -> c.data.isMonster() && ctx.cardCounter(c, "grimoire_turn") == ctx.state().turnNumber() && ctx.canBeSpecialSummoned(c));
    }
}
