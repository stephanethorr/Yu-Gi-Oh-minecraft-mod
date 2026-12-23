package com.ygocraft.cards.eoj;

import com.ygocraft.cards.crv.CrvScriptsE;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.eoj.EojScripts.add;
import static com.ygocraft.cards.eoj.EojScriptsA.*;
import static com.ygocraft.cards.sod.SodScriptsA.faceUp;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** EOJ, lot C : cartes à mécanique propre (Clock Tower Prison, Victory Viper, Diamond Dude…). */
final class EojScriptsC {
    private EojScriptsC() {}

    /** Jeton de Victory Viper XX03 : copie en continu son monstre (compteur {@link DuelEngine#MIRROR_KEY}). */
    static final long OPTION_TOKEN = 93130022L;

    private static final String ATK = "ygocraft.option.viper_atk", DESTROY = "ygocraft.option.viper_destroy", TOKEN = "ygocraft.option.viper_token";

    private static List<CardInstance> faceUpSpellTraps(EffectContext ctx) { return spellTraps(ctx).stream().filter(CardInstance::isFaceUp).toList(); }

    /** Effets de Victory Viper XX03 possibles maintenant. */
    private static List<String> viperOptions(EffectContext ctx) {
        List<String> out = new ArrayList<>(List.of(ATK));
        if (!faceUpSpellTraps(ctx).isEmpty()) out.add(DESTROY);
        if (room(ctx)) out.add(TOKEN);
        return out;
    }

    /** Applique cet effet de Victory Viper XX03 pour {@code viper} (elle-même, ou la cible de Power Capsule). */
    private static void viperEffect(EffectContext ctx, String effect, CardInstance viper) {
        switch (effect) {
            case DESTROY -> {
                if (!faceUpSpellTraps(ctx).isEmpty())
                    ctx.select("ygocraft.select.destroy_spell_trap", faceUpSpellTraps(ctx), 1, 1).forEach(ctx::destroy);
            }
            case TOKEN -> { if (faceUp(viper) && room(ctx)) optionToken(ctx, viper); }
            default -> { if (faceUp(viper)) ctx.modifyStats(viper, 400, 0); }
        }
    }

    private static void optionToken(EffectContext ctx, CardInstance viper) {
        CardData data = CardData.monster(OPTION_TOKEN, "Option Token", new MonsterData(MonsterFrame.NORMAL, Set.of(), ctx.attribute(viper), ctx.race(viper),
                ctx.level(viper), ctx.effectiveAtk(viper), ctx.effectiveDef(viper)), "");
        BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
        if (!ctx.specialSummonToken(data, ctx.controller(), pos)) return;
        CardInstance token = me(ctx).monsters().stream().filter(m -> m.isToken() && m.data.id() == OPTION_TOKEN)
                .max(Comparator.comparingInt(m -> m.uid)).orElseThrow();
        ctx.setCardCounter(token, DuelEngine.MIRROR_KEY, viper.uid + 1);
        int life = viper.incarnation();
        ctx.watchEvents(Integer.MAX_VALUE, (c2, e) -> {
            if (token.zone() != ZoneType.MONSTER_ZONE) return true;
            if (faceUp(viper) && viper.incarnation() == life) return false;
            c2.destroy(token);
            return true;
        });
    }

    private static boolean ownCounterTrapResolved(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.ChainLinkResolved r) || r.fizzled()) return false;
        CardInstance c = ctx.state().card(r.uid());
        return c != null && c.data.trapType() == TrapType.COUNTER && c.controller() == ctx.controller();
    }

    /** « Tribute all monsters you control » ; retient le nombre de Fées Sacrifiées. */
    private static final Cost TRIBUTE_ALL = new Cost() {
        public boolean canPay(EffectContext ctx) { return !me(ctx).monsters().isEmpty() && me(ctx).monsters().stream().allMatch(ctx::canBeTributed); }
        public void pay(EffectContext ctx) {
            List<CardInstance> all = List.copyOf(me(ctx).monsters());
            ctx.setCostValue((int) all.stream().filter(c -> ctx.race(c) == MonsterRace.FAIRY).count());
            all.forEach(ctx::tribute);
        }
        public boolean tributes() { return true; }
    };

    private static List<CardInstance> banishedFairies(EffectContext ctx) {
        return me(ctx).banished().stream().filter(c -> c.isFaceUp() && c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY).toList();
    }

    private static boolean destiny(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, DHERO); }

    private static List<CardInstance> dreadmasters(EffectContext ctx) { return handOrDeck(ctx, c -> Filters.hasName(c, "Destiny HERO - Dreadmaster")); }

    private static int destinyAtk(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c != ctx.source() && c.isFaceUp() && destiny(c)).mapToInt(c -> Math.max(0, ctx.originalAtk(c))).sum();
    }

    private static boolean faceUpAttack(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_ATTACK; }

    private static String fallen(CardInstance c) { return "fallen_" + c.uid; }

    // ------------------------------------------------------------------ cartes

    static void register(CardScriptRegistry r) {
        // Clock Tower Prison — Once per turn, during your opponent's Standby Phase: Place 1 Clock Counter on this card. While there
        // are 4 or more, you do not take any battle damage. If this card with 4 or more Clock Counters is destroyed and sent to the
        // GY: Special Summon 1 "Destiny HERO - Dreadmaster" from your hand or Deck.
        add(r, SimpleScript.of(75041269L, act().build(),
                EffectDefinition.builder("clock", TRIGGER).when((ctx, e) -> faceUpOnField(ctx.source()) && phaseOf(ctx, e, Phase.STANDBY, ctx.opponent()))
                        .resolve(ctx -> {
                            if (faceUpOnField(ctx.source()))
                                ctx.setCardCounter(ctx.source(), CrvScriptsE.COUNTER, ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER) + 1);
                        }).build(),
                rule("prison", RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, (ctx, c) -> ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER) >= 4),
                EffectDefinition.builder("dread", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), CrvScriptsE.COUNTER) >= 4)
                        .resolve(ctx -> {
                            CardInstance m = summonOne(ctx, dreadmasters(ctx));
                            if (m != null) ctx.setCardCounter(m, "by_prison", 1);
                        }).build()));

        // Destiny HERO - Dreadmaster — If Special Summoned by "Clock Tower Prison": Destroy all monsters you control, except "Destiny
        // HERO" monsters, also, after that, you can Special Summon up to 2 "Destiny HERO" monsters from your GY. After this card is
        // Special Summoned, for the rest of this turn, "Destiny HERO" monsters you control cannot be destroyed, also you take no
        // battle damage when they battle. ATK/DEF = combined original ATK of all other "Destiny HERO" monsters you control.
        // (un 2e Dreadmaster compte pour 0 : son ATK d'origine est « ? », comme EDOPro)
        CardFilter mine = (ctx, c) -> faceUp(c) && c.controller() == ctx.controller() && destiny(c);
        add(r, SimpleScript.of(40591390L, EffectDefinition.builder("dreadmaster", TRIGGER).specialSummons().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.cardCounter(ctx.source(), "by_prison") == 1)
                        .resolve(ctx -> {
                            ctx.destroyAll(me(ctx).monsters().stream().filter(c -> !c.isFaceUp() || !destiny(c)).toList());
                            ctx.andThen(c2 -> {
                                List<CardInstance> dead = me(c2).graveyard().stream().filter(c -> destiny(c) && c2.canBeSpecialSummoned(c)).toList();
                                int max = Math.min(2, PlayerState.MONSTER_ZONES - me(c2).monsters().size());
                                if (dead.isEmpty() || max <= 0 || !room(c2)) return;
                                List<CardInstance> chosen = c2.select("ygocraft.select.special_summon_graveyard", dead, 0, Math.min(max, dead.size()));
                                List<BattlePosition> positions = chosen.stream().map(c2::choosePosition).toList();
                                for (int i = 0; i < chosen.size(); i++) c2.specialSummon(chosen.get(i), c2.controller(), positions.get(i));
                            });
                        }).build(),
                EffectDefinition.builder("shelter", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || !s.type().isSpecial()) return;
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, mine);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, mine);
                    ctx.restrictThisTurn(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, mine);
                }).build(),
                EffectDefinition.builder("dread_atk", CONTINUOUS).scalingAura(Filters.self(), EojScriptsC::destinyAtk, EojScriptsC::destinyAtk).build()));

        // Destiny HERO - Doom Lord — Once per turn: You can target 1 monster your opponent controls; banish that target. You cannot
        // declare an attack the turn you activate this effect. You must control this face-up Attack Position card to activate and to
        // resolve this effect. The banished monster returns to the opponent's side of the field, in the same battle position, during
        // your 2nd Standby Phase after activation.
        add(r, SimpleScript.of(41613948L, EffectDefinition.builder("doom", IGNITION).oncePerTurn().condition(ctx -> faceUpAttack(ctx.source()))
                .cost(noAttacksThisTurn()).target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !faceUpAttack(ctx.source()) || ctx.source().controller() != ctx.controller()) return;
                    BattlePosition pos = t.position();
                    int side = ctx.opponent();
                    if (pos.isFaceUp()) ctx.banish(t); else ctx.banishFaceDown(t);
                    if (t.zone() != ZoneType.BANISHED) return;
                    int life = t.incarnation();
                    int[] standbys = {0};
                    ctx.watchEvents(Integer.MAX_VALUE, (c2, e) -> {
                        if (!phaseOf(c2, e, Phase.STANDBY, c2.controller()) || ++standbys[0] < 2) return false;
                        if (t.zone() == ZoneType.BANISHED && t.incarnation() == life) c2.returnToField(t, side, pos);
                        return true;
                    });
                }).build()));

        // Destiny HERO - Captain Tenacious — Once per turn, during your Standby Phase: You can target 1 "Destiny HERO" monster in your
        // Graveyard that was destroyed by battle since your last Standby Phase, if you controlled this face-up card when the target
        // was destroyed; Special Summon that target.
        add(r, SimpleScript.of(77608643L, EffectDefinition.builder("witness", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance self = ctx.source();
                    if (e instanceof DuelEvent.CardDestroyed d && d.byBattle()) {
                        CardInstance c = ctx.state().card(d.uid());
                        if (c != null && c.zone() == ZoneType.GRAVEYARD && destiny(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller())
                            ctx.setCardCounter(self, fallen(c), c.incarnation() + 1);
                    } else if (phaseOf(ctx, e, Phase.MAIN1, ctx.controller()) || e instanceof DuelEvent.ControlChanged k && k.uid() == self.uid) {
                        ctx.state().allCards().stream().filter(c -> ctx.cardCounter(self, fallen(c)) > 0).forEach(c -> ctx.setCardCounter(self, fallen(c), 0));
                    }
                }).build(),
                EffectDefinition.builder("tenacious", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && phaseOf(ctx, e, Phase.STANDBY, ctx.controller()) && room(ctx))
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> ctx.cardCounter(ctx.source(), fallen(c)) == c.incarnation() + 1 && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));

        // Destiny HERO - Diamond Dude — Once per turn: You can excavate the top card of your Deck, and if it is a Normal Spell, send it
        // to the GY, otherwise place it on the bottom of your Deck. During the Main Phase of your next turn, you can activate the
        // effect of that Spell in your GY (even if you no longer control this face-up card).
        add(r, SimpleScript.of(13093792L, EffectDefinition.builder("dude", IGNITION).oncePerTurn().condition(ctx -> !me(ctx).deck().isEmpty())
                .resolve(ctx -> {
                    if (me(ctx).deck().isEmpty()) return;
                    CardInstance top = ctx.excavate(ctx.controller(), 1).getFirst();
                    if (top.data.spellType() != SpellType.NORMAL) { ctx.sendToDeckBottom(top); return; }
                    ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                    if (top.zone() == ZoneType.GRAVEYARD) ctx.setCardCounter(top, DuelEngine.USABLE_FROM_GRAVE_KEY, ctx.state().turnNumber());
                }).build()));

        // Layard the Liberator — Each time a Counter Trap Card is activated, immediately after it resolves, add 2 of your banished
        // Fairy monsters to your hand.
        add(r, SimpleScript.of(67468948L, EojScriptsB.afterEachCounterTrapResolves(ctx -> ctx.applyOutsideChain(c2 -> {
            if (banishedFairies(c2).size() >= 2) c2.select("ygocraft.select.return_to_hand", banishedFairies(c2), 2, 2).forEach(c2::returnToHand);
        }))));

        // Voltanis the Adjudicator — After 1 of your Counter Trap Cards has been activated and has resolved, you can Tribute all
        // monsters you control to Special Summon this card. If this card is Special Summoned in this way, you can destroy cards your
        // opponent controls up to the number of Fairy-Type monsters you Tributed.
        add(r, SimpleScript.of(20951752L, EffectDefinition.builder("voltanis", TRIGGER).optional().fromHand().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && ownCounterTrapResolved(ctx, e) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(TRIBUTE_ALL)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.HAND && room(ctx) && ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)))
                                ctx.setCardCounter(self, "judged", ctx.costValue());
                        }).build(),
                EffectDefinition.builder("judge", TRIGGER).optional().threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.cardCounter(ctx.source(), "judged") > 0
                                && !foeCards(ctx).isEmpty())
                        .resolve(ctx -> {
                            int max = Math.min(ctx.cardCounter(ctx.source(), "judged"), foeCards(ctx).size());
                            if (max > 0) ctx.destroyAll(ctx.select("ygocraft.select.destroy", foeCards(ctx), 1, max));
                        }).build()));

        // Victory Viper XX03 — If this card destroys an opponent's monster by battle: Activate 1 of these effects. ● This card gains
        // 400 ATK. ● Target 1 face-up Spell/Trap Card on the field; destroy that target. ● Special Summon 1 "Option Token". Its Type,
        // Attribute, Level, ATK and DEF are always the same as this card, but it leaves the field if this card is no longer face-up.
        // (effet choisi à l'activation ; Magie / Piège choisi à la résolution, comme EDOPro)
        add(r, SimpleScript.of(93130021L, EffectDefinition.builder("viper", TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() != ctx.source().uid && faceUp(ctx.source())
                        && ctx.foughtInLastBattle(ctx.source()) && ctx.foughtInLastBattle(ctx.state().card(d.uid())))
                .cost(Cost.declaring(Cost.of(ctx -> true, ctx -> ctx.setCardCounter(ctx.source(), "viper_effect",
                        List.of(ATK, DESTROY, TOKEN).indexOf(viperOptions(ctx).get(ctx.costValue())))), "ygocraft.select.viper_effect", EojScriptsC::viperOptions))
                .resolve(ctx -> viperEffect(ctx, List.of(ATK, DESTROY, TOKEN).get(ctx.cardCounter(ctx.source(), "viper_effect")), ctx.source())).build()));

        // Power Capsule — Select 1 face-up "Victory Viper XX03" you control to activate this card. Select 1 effect of "Victory Viper
        // XX03", and apply it as this card's effect.
        add(r, SimpleScript.of(54289683L, act().specialSummons().destroysSpellTraps(ctx -> true)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()).and((ctx, c) -> Filters.hasName(c, "Victory Viper XX03"))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !faceUp(t)) return;
                    List<String> options = viperOptions(ctx);
                    viperEffect(ctx, options.get(ctx.chooseOption(ctx.controller(), "ygocraft.select.viper_effect", options)), t);
                }).build()));
    }

    private static List<CardInstance> foeCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList();
    }
}
