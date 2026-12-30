package com.ygocraft.cards.abpf;

import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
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
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Absolute Powerforce, lot H : combat, Damage Step, dommages, Pièges divers. */
final class AbpfScriptsH {
    private AbpfScriptsH() {}

    static void register(CardScriptRegistry r) {
        monsters(r);
        spellsAndTraps(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Ogre of the Scarlet Sorrow
        r.register(SimpleScript.of(82670878L, trigger("sorrow").optional().fromHand().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> inHand(ctx) && ctx.state().turnPlayer() == ctx.opponent() && e instanceof DuelEvent.AttackDeclared a
                        && a.targetUid() == Action.DeclareAttack.DIRECT && ctx.directAttackersThisBattlePhase().size() == 2)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (!inHand(ctx) || !ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                    CardInstance ogre = ctx.state().card(self.uid);
                    List<CardInstance> direct = ctx.directAttackersThisBattlePhase();
                    CardInstance first = direct.isEmpty() ? null : direct.getFirst();
                    if (first != null && first.zone() == ZoneType.MONSTER_ZONE && first.isFaceUp()) {
                        int atk = ctx.effectiveAtk(first), def = ctx.effectiveDef(first);
                        ctx.setOriginalAtk(ogre, atk, null);
                        ctx.setOriginalDef(ogre, def);
                    }
                    int life = ogre.incarnation(), mine = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ATTACK_TARGET, (c2, c) -> c != ogre && c.controller() == mine
                            && ogre.zone() == ZoneType.MONSTER_ZONE && ogre.isFaceUp() && ogre.incarnation() == life);
                }).build()));

        // Battle Fader
        r.register(SimpleScript.of(19665973L, trigger("fader").optional().fromHand().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> inHand(ctx) && e instanceof DuelEvent.AttackDeclared a && a.targetUid() == Action.DeclareAttack.DIRECT
                        && ctx.state().turnPlayer() == ctx.opponent())
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (!inHand(ctx) || !ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                    CardInstance fader = ctx.state().card(self.uid);
                    int life = fader.incarnation();
                    ctx.restrictUntilEndOfTurn(RestrictionKind.BANISHED_WHEN_IT_LEAVES, (c2, c) -> c.uid == fader.uid && c.incarnation() == life,
                            Integer.MAX_VALUE);
                    ctx.then();
                    ctx.endBattlePhase();
                }).build()));

        // Power Supplier
        r.register(SimpleScript.of(55063681L, EffectDefinition.builder("supply", EffectType.IGNITION).oncePerTurn()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())
                        .and((ctx, c) -> ctx.cardCounter(c, supplied(ctx)) != c.incarnation() + 1)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || !faceUp(ctx.source())) return;
                    ctx.setCardCounter(t, supplied(ctx), t.incarnation() + 1);
                    ctx.boostWhileSourceFaceUp(t, 400, 0);
                }).build()));

        // Magic Hole Golem
        // « only the selected monster can attack » : serment posé à l'activation (même si l'effet est annulé), en Main Phase 1 (EDOPro)
        r.register(SimpleScript.of(82458280L, EffectDefinition.builder("hole", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> ctx.state().phase() == com.ygocraft.engine.phase.Phase.MAIN1)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> {
                    int mine = ctx.controller();
                    CardFilter chosen = same(ctx.target(0));
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == mine && !chosen.test(c2, c));
                }))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    ctx.modifyStatsUntil(t, -(ctx.effectiveAtk(t) / 2), 0, EffectContext.Until.END_OF_TURN);
                    ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, same(t));
                }).build()));

        // Power Invader
        r.register(SimpleScript.of(18842395L, continuous("free").restriction(RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                (ctx, c) -> c == ctx.source() && ctx.state().player(1 - c.controller()).monsters().size() >= 2).build()));

        // Sword Master
        r.register(SimpleScript.of(81336148L,
                trigger("follow").optional().fromHand().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> inHand(ctx) && e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && warriorFailed(ctx))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (inHand(ctx)) ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }).build(),
                continuous("pierce").restriction(RestrictionKind.PIERCING, Filters.self()).build()));

        // Black Potan
        r.register(SimpleScript.of(76218643L,
                continuous("sturdy").restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source()
                        && me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.isTuner(m))).build(),
                trigger("tuner_left").recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from().isOnField()
                                && !m.to().isOnField() && tunerLeft(ctx, ctx.state().card(m.uid())))
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 800)).build()));

        // Alchemist of Black Spells
        r.register(SimpleScript.of(78121572L, EffectDefinition.builder("alchemy", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> ctx.source().position() == BattlePosition.FACE_UP_ATTACK && !counterHolders(ctx).isEmpty())
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.MONSTER_ZONE || self.position() != BattlePosition.FACE_UP_ATTACK
                            || self.controller() != ctx.controller()) return;
                    List<CardInstance> holders = counterHolders(ctx);
                    CardInstance holder = holders.isEmpty() ? null : ctx.select("ygocraft.select.spell_counter_holder", holders, 1, 1).getFirst();
                    ctx.changePosition(self, BattlePosition.FACE_UP_DEFENSE);
                    if (holder != null) MfcScripts.placeSpellCounter(ctx, holder);
                }).build()));

        // Earthbound Linewalker
        r.register(SimpleScript.of(67987302L, continuous("anchor").restriction(RestrictionKind.NOT_DESTROYED_BY_OWN_EFFECT,
                (ctx, c) -> Filters.isArchetype(c, "Earthbound Immortal")).build()));

        // Viser Des
        r.register(SimpleScript.of(56043446L,
                trigger("vise").threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && !s.type().isSpecial()
                                && faceUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                        .resolve(AbpfScriptsH::vise).build(),
                continuous("held").restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                    if (c != ctx.source()) return false;
                    CardInstance t = ctx.state().card(ctx.cardCounter(c, "vise_uid") - 1);
                    return t != null && t.zone() == ZoneType.MONSTER_ZONE && t.incarnation() + 1 == ctx.cardCounter(c, "vise_inc");
                }).build()));

        // Skull Conductor
        r.register(SimpleScript.of(62782218L,
                trigger("burnout").threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE
                                && p.step() == BattleStep.END)
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.destroy(ctx.source()); }).build(),
                EffectDefinition.builder("conduct", EffectType.IGNITION).fromHand().specialSummons()
                        .condition(ctx -> inHand(ctx) && me(ctx).freeMonsterZone() >= 0 && !openers(ctx, ctx.source()).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(AbpfScriptsH::conduct).build()));
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Pot of Benevolence
        r.register(SimpleScript.of(51790181L, activation().hardOncePerTurn()
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    for (CardInstance c : back) ctx.shuffleIntoDeckOf(c, c.owner);
                    ctx.banish(ctx.source());
                }).build()));

        // Changing Destiny — le choix (avant toute modification) revient à l'adversaire de celui qui active
        r.register(SimpleScript.of(24673894L, activation().recoversLp(DamageThreat.OPPONENT).inflictsDamage(DamageThreat.CONTROLLER)
                .condition(MrdScripts::opponentJustAttacked)
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0);
                    if (!ctx.isStillValidTarget(a) || ctx.attacker() != a) return;
                    int choice = ctx.chooseOption(ctx.opponent(), "ygocraft.select.destiny",
                            List.of("ygocraft.option.destiny_gain", "ygocraft.option.destiny_damage"));
                    int half = ctx.effectiveAtk(a) / 2;
                    if (!ctx.negateAttack()) return;
                    ctx.changePosition(a, BattlePosition.FACE_UP_DEFENSE);
                    ctx.lockPositionUntilTurn(a, Integer.MAX_VALUE);
                    if (choice == 0) ctx.gainLifePoints(ctx.opponent(), half);
                    else ctx.inflictDamage(ctx.controller(), half);
                }).build()));

        // Fiendish Chain
        r.register(SimpleScript.of(50078509L,
                activation().target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> ctx.isEffectMonster(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || !faceUp(ctx.source())) return;
                            ctx.setCardCounter(ctx.source(), "chain_uid", t.uid + 1);
                            ctx.setCardCounter(ctx.source(), "chain_inc", t.incarnation() + 1);
                        }).build(),
                continuous("negate").restriction(RestrictionKind.NEGATES_EFFECTS, AbpfScriptsH::chained).build(),
                continuous("bind").restriction(RestrictionKind.CANNOT_ATTACK, AbpfScriptsH::chained).build(),
                trigger("broken").when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.CardDestroyed d
                                && ctx.cardCounter(ctx.source(), "chain_uid") == d.uid() + 1)
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.destroy(ctx.source()); }).build()));

        // Nature's Reflection — les maillons déjà posés et tous ceux de l'adversaire jusqu'à la fin du tour
        r.register(SimpleScript.of(83467607L, activation()
                .resolve(ctx -> {
                    int mine = ctx.controller(), turn = ctx.state().turnNumber();
                    for (var link : ctx.state().chain().links()) reflect(ctx, link.number(), mine);
                    ctx.watchEvents(turn, (c2, e) -> {
                        if (c2.state().turnNumber() != turn) return true;
                        if (e instanceof DuelEvent.ChainLinkAdded added) reflect(c2, added.number(), mine);
                        return false;
                    });
                }).build()));

        // Meteor Flare
        r.register(SimpleScript.of(56856951L,
                activation().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> ctx.state().player(ctx.opponent()).lifePoints() > 3000)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send",
                                ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).toList(), 2,
                                (ctx, l) -> l.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 2000)).build(),
                trigger("grave_flare").optional()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && e instanceof DuelEvent.PhaseChanged p
                                && p.phase() == Phase.DRAW && ctx.state().turnPlayer() == ctx.controller())
                        .cost(Cost.of(EffectContext::normalDrawPending, EffectContext::skipNormalDraw))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));

        // Destruct Potion
        r.register(SimpleScript.of(18739764L, activation().recoversLp(DamageThreat.CONTROLLER).threatensMonsters()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int atk = ctx.effectiveAtk(t);
                    if (ctx.destroy(t)) {
                        ctx.then();
                        ctx.gainLifePoints(ctx.controller(), atk);
                    }
                }).build()));

        // Widespread Dud
        r.register(SimpleScript.of(42167046L,
                activation().target(Targeting.exactly(2, Filters.faceUpMonster().and((ctx, c) -> c.position().isAttack())))
                        .resolve(ctx -> {
                            if (!faceUp(ctx.source())) return;
                            for (int i = 0; i < ctx.targets().size(); i++) {
                                CardInstance t = ctx.target(i);
                                if (ctx.isStillValidTarget(t)) ctx.setCardCounter(ctx.source(), "dud" + i, t.uid + 1);
                            }
                        }).build(),
                trigger("loose").when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from().isOnField()
                                && !m.to().isOnField() && (ctx.cardCounter(ctx.source(), "dud0") == m.uid() + 1
                                || ctx.cardCounter(ctx.source(), "dud1") == m.uid() + 1))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.destroy(ctx.source()); }).build(),
                trigger("boom").threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        .resolve(ctx -> {
                            List<CardInstance> doomed = new ArrayList<>();
                            for (int i = 0; i < 2; i++) {
                                CardInstance m = ctx.state().card(ctx.previousCardCounter(ctx.source(), "dud" + i) - 1);
                                if (m != null && m.zone() == ZoneType.MONSTER_ZONE) doomed.add(m);
                            }
                            ctx.destroyAll(doomed);
                        }).build()));

        // Inverse Universe
        r.register(SimpleScript.of(79161790L, activation()
                .condition(ctx -> !faceUpEffectMonsters(ctx).isEmpty())
                .resolve(ctx -> {
                    for (CardInstance m : faceUpEffectMonsters(ctx)) {
                        int atk = ctx.originalAtk(m), def = ctx.originalDef(m);
                        ctx.setOriginalAtk(m, def, null);
                        ctx.setOriginalDef(m, atk);
                    }
                }).build()));

        // Evil Blast
        r.register(SimpleScript.of(15684835L,
                activation()
                        .condition(ctx -> summonedByOpponent(ctx) != null)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(summonedByOpponent(ctx).uid)))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue());
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp() && faceUp(ctx.source()))
                                ctx.equip(ctx.source(), m, 500, 0);
                        }).build(),
                trigger("blast").inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> faceUp(ctx.source()) && ctx.equippedMonster(ctx.source()) != null
                                && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.opponent())
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.inflictDamage(ctx.opponent(), 500); }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static boolean inHand(EffectContext ctx) { return ctx.source().zone() == ZoneType.HAND; }

    private static boolean faceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static EffectDefinition.Builder trigger(String key) { return EffectDefinition.builder(key, EffectType.TRIGGER); }

    private static EffectDefinition.Builder continuous(String key) { return EffectDefinition.builder(key, EffectType.CONTINUOUS); }

    private static EffectDefinition.Builder activation() { return EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION); }

    private static String supplied(EffectContext ctx) { return "supplied" + ctx.source().uid; }

    private static boolean warriorFailed(EffectContext ctx) {
        int[] battle = ctx.lastBattle();
        if (battle == null || battle[1] < 0 || battle[2] != ctx.controller()) return false;
        CardInstance mine = ctx.state().card(battle[0]), foe = ctx.state().card(battle[1]);
        return mine != null && ctx.race(mine) == MonsterRace.WARRIOR && foe != null && foe.zone() == ZoneType.MONSTER_ZONE
                && foe.controller() == ctx.opponent();
    }

    private static boolean tunerLeft(EffectContext ctx, CardInstance c) {
        return c != null && c.data.isMonster() && ctx.wasTunerWhenItLeftTheField(c) && ctx.wasFaceUpWhenItLeftTheField(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    private static CardFilter same(CardInstance t) {
        int life = t.incarnation();
        return (c2, c) -> c == t && c.incarnation() == life;
    }

    private static List<CardInstance> counterHolders(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.controller() == ctx.controller() && c != ctx.source()
                && MfcScripts.canTakeSpellCounter(ctx, c)).toList();
    }

    /** 3e Standby Phase de son contrôleur après l'activation : le monstre visé (la même incarnation) est détruit. */
    private static void vise(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (!ctx.isStillValidTarget(t)) return;
        int mine = ctx.controller(), life = t.incarnation();
        if (ctx.source().zone() == ZoneType.MONSTER_ZONE) {
            ctx.setCardCounter(ctx.source(), "vise_uid", t.uid + 1);
            ctx.setCardCounter(ctx.source(), "vise_inc", life + 1);
        }
        String key = "vise" + ctx.source().uid + ":" + ctx.state().turnNumber();
        ctx.watchEvents(Integer.MAX_VALUE, (c2, e) -> {
            if (t.zone() != ZoneType.MONSTER_ZONE || t.incarnation() != life) return true;
            if (!(e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.timing() == null
                    && c2.state().turnPlayer() == mine)) return false;
            int n = c2.cardCounter(t, key) + 1;
            c2.setCardCounter(t, key, n);
            if (n < 3) return false;
            c2.destroy(t);
            return true;
        });
    }

    private static List<CardInstance> zombies(EffectContext ctx, CardInstance except) {
        return me(ctx).hand().stream().filter(c -> c != except && c.data.isMonster() && ctx.race(c) == MonsterRace.ZOMBIE
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Zombies qui peuvent commencer un ensemble de 1 ou 2 dont les ATK font exactement 2000. */
    private static List<CardInstance> openers(EffectContext ctx, CardInstance except) {
        List<CardInstance> z = zombies(ctx, except);
        return z.stream().filter(a -> atkOf(a) == 2000
                || me(ctx).monsters().size() < 4 && z.stream().anyMatch(b -> b != a && atkOf(a) + atkOf(b) == 2000)).toList();
    }

    private static int atkOf(CardInstance c) { return c.data.monster().atk(); }

    private static void conduct(EffectContext ctx) {
        int free = 5 - me(ctx).monsters().size();
        List<CardInstance> openers = openers(ctx, null);
        if (free <= 0 || openers.isEmpty()) return;
        CardInstance first = ctx.select("ygocraft.select.special_summon", openers, 1, 1).getFirst();
        List<CardInstance> picked = new ArrayList<>(List.of(first));
        if (free > 1) {
            List<CardInstance> partners = zombies(ctx, first).stream().filter(b -> atkOf(first) + atkOf(b) == 2000).toList();
            if (!partners.isEmpty())
                picked.addAll(ctx.select("ygocraft.select.special_summon", partners, atkOf(first) == 2000 ? 0 : 1, 1));
        }
        List<BattlePosition> positions = new ArrayList<>();
        for (CardInstance c : picked) positions.add(ctx.choosePosition(c));
        for (int i = 0; i < picked.size(); i++) ctx.specialSummon(picked.get(i), ctx.controller(), positions.get(i));
    }

    private static boolean chained(EffectContext ctx, CardInstance c) {
        return faceUp(ctx.source()) && c.zone() == ZoneType.MONSTER_ZONE && ctx.cardCounter(ctx.source(), "chain_uid") == c.uid + 1
                && ctx.cardCounter(ctx.source(), "chain_inc") == c.incarnation() + 1;
    }

    /** Nature's Reflection : un maillon adverse qui blesserait {@code mine} blesse son propre contrôleur. */
    private static void reflect(EffectContext ctx, int number, int mine) {
        ctx.state().chain().links().stream().filter(l -> l.number() == number && l.controller() != mine
                && ctx.wouldInflictDamage(l, mine)).forEach(l -> ctx.redirectDamage(l, mine));
    }

    private static List<CardInstance> faceUpEffectMonsters(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && ctx.isEffectMonster(c)).toList();
    }

    private static CardInstance summonedByOpponent(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.player() == ctx.opponent()) {
                CardInstance c = ctx.state().card(s.uid());
                if (c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.opponent()) return c;
            }
        return null;
    }
}
