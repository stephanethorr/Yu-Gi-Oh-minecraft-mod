package com.ygocraft.cards.special;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** SDZW (Zombie World), DLG1, GX06, YAP1, CP08 : 12 cartes. */
final class SpecialScriptsLot11 {
    private SpecialScriptsLot11() {}

    static final long GORZ_TOKEN = 44330099L;

    static void register(CardScriptRegistry r) {
        zombies(r);
        others(r);
    }

    private static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static EffectDefinition rule(String key, RestrictionKind kind) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, Filters.self()).build();
    }

    private static boolean endPhase(DuelEvent e) { return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END; }

    private static boolean onlyZombie(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().noneMatch(m -> m != ctx.source() && m.isFaceUp() && ctx.race(m) == MonsterRace.ZOMBIE);
    }

    private static void zombies(CardScriptRegistry r) {
        // Red-Eyes Zombie Dragon — You can Tribute Summon this card in Attack Position by Tributing 1 Zombie monster. When this
        // card destroys a Zombie monster by battle and sends it to the GY: You can Special Summon that Zombie monster.
        r.register(new SimpleScript(5186893L, List.of(
                EffectDefinition.builder("one_zombie", CONTINUOUS)
                        .restriction(RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ctx.race(c) == MonsterRace.ZOMBIE).build(),
                EffectDefinition.builder("raise", TRIGGER).allowedInDamageStep().optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && victim(ctx, e) != null)
                        .resolve(ctx -> {
                            CardInstance v = ctx.recentEvents().stream().map(e -> victim(ctx, e)).filter(c -> c != null).findFirst().orElse(null);
                            if (v != null && ctx.canBeSpecialSummoned(v)) ctx.specialSummon(v, ctx.controller(), ctx.choosePosition(v));
                        }).build())));

        // Malevolent Mech - Goku En — You can Normal Summon this card without Tributing. Once per turn, during the End Phase, if
        // this card was Summoned this way: Send it to the GY, then take damage equal to its original ATK in the GY. This card
        // must be the only Zombie monster on the field to activate and to resolve this effect.
        r.register(new SimpleScript(31571902L, List.of(
                rule("free", RestrictionKind.MAY_SUMMON_WITHOUT_TRIBUTES),
                rule("free_summon_only", RestrictionKind.FEWER_TRIBUTES_NOT_FOR_SET),
                EffectDefinition.builder("rust", TRIGGER).oncePerTurn().inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> endPhase(e) && faceUpOnField(ctx.source())
                                && ctx.cardCounter(ctx.source(), "no_tribute") == 1 && onlyZombie(ctx))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!faceUpOnField(self) || !onlyZombie(ctx)) return;
                            int atk = self.data.monster().atk();
                            ctx.sendToGraveyard(self);
                            if (self.zone() != ZoneType.GRAVEYARD) return;
                            ctx.then();
                            ctx.inflictDamage(ctx.controller(), atk);
                        }).build())));

        // Paladin of the Cursed Dragon — Once per turn: You can target 1 Level 4 or lower Zombie monster in your opponent's GY,
        // that was destroyed by battle; Special Summon that target.
        r.register(SimpleScript.of(68670547L, EffectDefinition.builder("curse", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> faceUpOnField(ctx.source()) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()
                        && c.data.isMonster() && ctx.levelAtMost(c, 4) && ctx.race(c) == MonsterRace.ZOMBIE
                        && ctx.cardCounter(c, "destroyed_by_battle") == 1 && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.canBeSpecialSummoned(t))
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));

        // Zombie World — All monsters on the field and in the GYs become Zombie monsters. Neither player can Tribute Summon
        // monsters, except Zombie monsters.
        r.register(new SimpleScript(4064256L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                rule("world", RestrictionKind.MONSTERS_BECOME_ZOMBIE))));

        // Spell Shattering Arrow — Destroy as many face-up Spells your opponent controls as possible, and if you do, inflict
        // 500 damage to your opponent for each.
        r.register(SimpleScript.of(93260132L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .destroysSpellTraps(ctx -> true).inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> !enemySpells(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> spells = enemySpells(ctx);
                    ctx.destroyAll(spells);
                    int n = (int) spells.stream().filter(c -> !c.zone().isOnField()).count();
                    if (n > 0) ctx.inflictDamage(ctx.opponent(), 500 * n);
                }).build()));

        // Imperial Iron Wall — Neither player can banish cards.
        r.register(new SimpleScript(30459350L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                rule("wall", RestrictionKind.NO_BANISHING))));
    }

    private static List<CardInstance> enemySpells(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps().stream()
                .filter(c -> c != ctx.source() && c.isFaceUp() && ctx.isSpellCard(c)).toList();
    }

    /** Monstre Zombie que la source vient de détruire au combat et qui est au Cimetière, sinon null. */
    private static CardInstance victim(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return null;
        CardInstance v = ctx.state().card(d.uid());
        return v != null && v.zone() == ZoneType.GRAVEYARD && ctx.race(v) == MonsterRace.ZOMBIE
                && ctx.destroyedByBattleThisTurn(ctx.source()).contains(v) ? v : null;
    }

    private static void others(CardScriptRegistry r) {
        // Gorz the Emissary of Darkness — When you take damage from a card in your opponent's possession: You can Special Summon
        // this card from your hand. You must control no cards to activate and to resolve this effect. If Summoned this way:
        // Battle damage: Special Summon 1 "Emissary of Darkness Token" (ATK/DEF = the damage). Effect damage: inflict it back.
        // shortcut: le Jeton prend la position choisie pour Gorz.
        r.register(SimpleScript.of(44330098L, EffectDefinition.builder("gorz", TRIGGER).allowedInDamageStep().optional().canMissTiming()
                .specialSummons().inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && hurtByOpponent(ctx, e) > 0 && controlsNothing(ctx)
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.HAND || !controlsNothing(ctx) || !ctx.canBeSpecialSummoned(self)) return;
                    DuelEvent hit = ctx.recentEvents().stream().filter(e -> hurtByOpponent(ctx, e) > 0).reduce((a, b) -> b).orElse(null);
                    BattlePosition pos = ctx.choosePosition(self);
                    ctx.specialSummon(self, ctx.controller(), pos);
                    if (self.zone() != ZoneType.MONSTER_ZONE || hit == null) return;
                    int amount = hurtByOpponent(ctx, hit);
                    ctx.then();
                    if (hit instanceof DuelEvent.BattleDamage)
                        ctx.specialSummonToken(CardData.monster(GORZ_TOKEN, "Emissary of Darkness Token",
                                new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT, MonsterRace.FAIRY, 7, amount, amount), ""),
                                ctx.controller(), pos);
                    else ctx.inflictDamage(ctx.opponent(), amount);
                }).build()));

        // Gallis the Star Beast — You can reveal this card in your hand; send the top card of your Deck to the Graveyard, then,
        // if it was a monster, inflict damage to your opponent equal to its Level x 200 and Special Summon this card from your
        // hand, otherwise destroy this card.
        r.register(SimpleScript.of(30915572L, EffectDefinition.builder("reveal", IGNITION).fromHand().specialSummons()
                .inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.state().player(ctx.controller()).deck().isEmpty()
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.HAND || deck.isEmpty()) return;
                    CardInstance top = deck.getFirst();
                    BattlePosition pos = top.data.isMonster() ? ctx.choosePosition(self) : null;
                    ctx.sendToGraveyard(top);
                    ctx.then();
                    if (!top.data.isMonster()) { ctx.sendToGraveyard(self); return; }
                    if (top.data.monster().hasLevel()) ctx.inflictDamage(ctx.opponent(), top.data.monster().level() * 200);
                    if (ctx.canBeSpecialSummoned(self)) ctx.specialSummon(self, ctx.controller(), pos);
                }).build()));

        // Red-Eyes Wyvern — During your End Phase, if you did not Normal Summon/Set a monster this turn: You can banish this card
        // from your Graveyard; Special Summon 1 "Red-Eyes" monster from your Graveyard, except "Red-Eyes B. Chick".
        r.register(SimpleScript.of(67300516L, EffectDefinition.builder("grave_wyvern", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> endPhase(e) && ctx.source().zone() == ZoneType.GRAVEYARD
                        && ctx.state().turnPlayer() == ctx.controller()
                        && !ctx.state().player(ctx.controller()).normalSummonUsed() && !redEyes(ctx).isEmpty())
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                        ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    List<CardInstance> options = redEyes(ctx);
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build()));

        // Darkness Destroyer — Cannot be Special Summoned. This card can attack twice during each Battle Phase. If this card
        // attacks a Defense Position monster, inflict piercing Battle Damage to your opponent.
        r.register(new SimpleScript(93709215L, List.of(
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED),
                rule("twice", RestrictionKind.SECOND_ATTACK),
                rule("pierce", RestrictionKind.PIERCING))));

        // Shiba-Warrior Taro — This card cannot be destroyed by battle. When a card on the field is destroyed by battle or by a
        // card effect, return this face-up card to its owner's hand.
        r.register(new SimpleScript(27416701L, List.of(
                rule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE),
                EffectDefinition.builder("flee", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed && faceUpOnField(ctx.source()))
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.returnToHand(ctx.source()); }).build())));

        // Gravity Behemoth — If it is not the first turn of the Duel and there are no cards on the field, you can Normal Summon
        // this card without Tributing. You can destroy all Field Spell Cards on the field. This card cannot attack the turn you
        // activate this effect.
        r.register(new SimpleScript(56931015L, List.of(
                EffectDefinition.builder("empty_field", CONTINUOUS)
                        .restriction(RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> ctx.state().turnNumber() > 1
                                && ctx.state().monstersOnField().isEmpty()
                                && ctx.state().player(0).spellTraps().isEmpty() && ctx.state().player(1).spellTraps().isEmpty()).build(),
                EffectDefinition.builder("gravity", IGNITION).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> faceUpOnField(ctx.source()) && ctx.source().attacksThisTurn() == 0 && !fields(ctx).isEmpty())
                        .cost(Cost.of(ctx -> true, ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber())))
                        .resolve(ctx -> ctx.destroyAll(fields(ctx))).build())));
    }

    private static List<CardInstance> fields(EffectContext ctx) {
        return java.util.stream.IntStream.range(0, 2).mapToObj(p -> ctx.state().player(p).fieldZone())
                .filter(c -> c != null).toList();
    }

    private static boolean controlsNothing(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return me.monsters().isEmpty() && me.spellTraps().isEmpty();
    }

    /** Dommages subis par le contrôleur à cause d'une carte adverse (0 sinon). */
    private static int hurtByOpponent(EffectContext ctx, DuelEvent e) {
        int player, amount, source;
        if (e instanceof DuelEvent.BattleDamage d) { player = d.player(); amount = d.amount(); source = d.sourceUid(); }
        else if (e instanceof DuelEvent.EffectDamage d) { player = d.player(); amount = d.amount(); source = d.sourceUid(); }
        else return 0;
        CardInstance s = source < 0 ? null : ctx.state().card(source);
        return player == ctx.controller() && s != null && s.controller() == ctx.opponent() ? amount : 0;
    }

    private static List<CardInstance> redEyes(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c != ctx.source() && c.data.isMonster() && Filters.isArchetype(c, "Red-Eyes")
                        && !c.data.name().equals("Black Dragon's Chick") && ctx.canBeSpecialSummoned(c)).toList();
    }
}
