package com.ygocraft.cards.crms;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.engine.effect.EffectContext.LEVEL_COUNTER;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Crimson Crisis, lot G : monstres génériques et leurs Magies. */
final class CrmsScriptsG {
    private CrmsScriptsG() {}

    private static EffectDefinition.Builder on(String key, com.ygocraft.engine.effect.EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean insect(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.INSECT;
    }

    private static List<CardInstance> fieldCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
    }

    private static final java.util.regex.Pattern KILLS_SPELL_TRAP =
            java.util.regex.Pattern.compile("(?i)destroy[^.;]*(spell|trap|all cards)");

    /** « An Effect Monster's effect to destroy a Spell or Trap Card(s) on the field » : déclaré, ou lu dans son texte. */
    private static boolean destroysSpellTrap(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || !link.source().data.isMonster()) return false;
        if (ctx.destroysSpellTrapsOf(link)) return true;
        // shortcut: les effets de monstre ne déclarent pas tous destroysSpellTraps ; à déclarer si une carte est mal reconnue
        String text = link.source().data.text();
        boolean aimsAtSpellTrap = link.targetUids().stream().map(ctx.state()::card).anyMatch(c -> c != null
                && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE));
        return aimsAtSpellTrap && text.toLowerCase().contains("destroy")
                || link.targetUids().isEmpty() && KILLS_SPELL_TRAP.matcher(text).find();
    }

    static void register(CardScriptRegistry r) {
        // Turret Warrior : Sacrifiez 1 Guerrier pour l'Invoquer ; il gagne l'ATK d'origine du Sacrifié.
        r.register(SimpleScript.of(88559132L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1 && ctx.canBeTributed(mats.getFirst())
                        && ctx.race(mats.getFirst()) == MonsterRace.WARRIOR).build(),
                on("armed", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL
                            && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.modifyStats(ctx.source(), ctx.tributesOf(ctx.source()).stream().mapToInt(ctx::originalAtk).sum(), 0);
                }).build()));

        // Debris Dragon : Invoqué Normalement, ramène un monstre de 500 ATK ou moins, effets annulés (matériel : MaterialRules).
        r.register(SimpleScript.of(14943837L, on("salvage", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && c.data.monster().atk() <= 500 && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) ctx.negateEffects(t);
                }).build()));

        // Trap Eater : seulement en envoyant un Piège face recto adverse au Cimetière.
        r.register(SimpleScript.of(13821299L,
                on("procedure", CONTINUOUS).sendingEachProcedure((ctx, c) -> c.zone().isOnField() && c.isFaceUp()
                        && c.controller() == ctx.opponent() && c.data.isTrap()).build(),
                rule("eats", RestrictionKind.PROCEDURE_SENDS_OPPONENT_CARDS, Filters.self()),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false)));

        // Twin-Sword Marauder : perce-défense ; une fois par Battle Phase, 2e attaque après un monstre en Défense.
        r.register(SimpleScript.of(40225398L,
                rule("pierce", RestrictionKind.PIERCING, Filters.self()),
                // shortcut: la 2e attaque n'est pas forcée « à la suite » ; « par Battle Phase » est compté par tour
                on("twice", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != ctx.source().uid) return;
                    CardInstance t = ctx.state().card(a.targetUid());
                    if (t == null || t.zone() != ZoneType.MONSTER_ZONE || !t.position().isDefense() || ctx.usedThisTurn("twice")) return;
                    ctx.markUsedThisTurn("twice");
                    ctx.allowAttackAgain(ctx.source());
                }).build()));

        // Dark Tinker : envoyé du Terrain au Cimetière, regardez la carte du dessus : dessus ou dessous.
        r.register(SimpleScript.of(76614003L, on("peek", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller())
                .resolve(ctx -> {
                    if (me(ctx).deck().isEmpty()) return;
                    CardInstance top = me(ctx).deck().getFirst();
                    ctx.selectRevealed("ygocraft.select.look", List.of(top), 1, 1);
                    if (ctx.chooseOption(ctx.controller(), "ygocraft.select.deck_position",
                            List.of("ygocraft.option.deck_top", "ygocraft.option.deck_bottom")) == 1) ctx.sendToDeckBottom(top);
                }).build()));

        // Desert Protector : +300 DEF par Magie/Piège ; peut être détruit à la place d'un de vos Insectes.
        r.register(SimpleScript.of(38981606L,
                on("walls", CONTINUOUS).scalingAura(Filters.self(), ctx -> 0, ctx -> 300 * (int) fieldCards(ctx).stream()
                        .filter(c -> c.zone() != ZoneType.MONSTER_ZONE).count()).build(),
                rule("instead", RestrictionKind.OPTIONAL_DESTROYED_INSTEAD, (ctx, c) -> c != ctx.source() && insect(ctx, c))));

        // Cross-Sword Beetle : avec un autre Insecte, vos Insectes percent.
        r.register(SimpleScript.of(74976215L, rule("pierce", RestrictionKind.PIERCING, (ctx, c) -> insect(ctx, c)
                && me(ctx).monsters().stream().anyMatch(o -> o != ctx.source() && insect(ctx, o)))));

        // Bee List Soldier : Sacrifiez-le avec un autre Insecte : piochez 2.
        r.register(SimpleScript.of(1474910L, on("draw", IGNITION).drawsCards()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream().filter(m -> m != ctx.source()
                        && insect(ctx, m) && !Filters.hasName(m, "Bee List Soldier") && ctx.canBeTributed(ctx.source())).toList(), 1,
                        (ctx, one) -> { ctx.tribute(ctx.source()); one.forEach(ctx::tribute); }))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));

        // Dark Voltanis : après votre Contre-Piège, Sacrifiez 1 TÉNÈBRES pour l'Invoquer, puis détruisez 1 carte.
        r.register(SimpleScript.of(65282484L,
                on("rise", TRIGGER).optional().fromHand().specialSummons()
                        .when((ctx, e) -> {
                            if (ctx.source().zone() != ZoneType.HAND || !(e instanceof DuelEvent.ChainLinkResolved res) || res.fizzled()) return false;
                            CardInstance c = ctx.state().card(res.uid());
                            return c != null && c.data.trapType() == com.ygocraft.engine.card.TrapType.COUNTER
                                    && c.controller() == ctx.controller() && ctx.canBeSpecialSummoned(ctx.source());
                        })
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(m -> ctx.hasAttribute(m, Attribute.DARK)).toList(), 1, (ctx, one) -> one.forEach(ctx::tribute)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0
                                    && ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)))
                                ctx.setCardCounter(self, "voltanis", 1);
                        }).build(),
                on("strike", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.cardCounter(ctx.source(), "voltanis") == 1)
                        .resolve(ctx -> {
                            List<CardInstance> all = fieldCards(ctx);
                            if (!all.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", all, 1, 1).getFirst());
                        }).build()));

        // Prime Material Falcon : envoyez 1 carte de la main : annule et détruit le monstre qui allait détruire une Magie/un Piège.
        r.register(SimpleScript.of(1287123L, on("negate", QUICK).speed(com.ygocraft.engine.card.SpellSpeed.TWO)
                .allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> monsterUp(ctx.source()) && destroysSpellTrap(ctx))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).hand(), 1, (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }).build()));

        // Greed Quasar : ATK/DEF d'origine = Niveau x 300 ; prend le Niveau des monstres qu'il détruit au combat.
        r.register(SimpleScript.of(50263751L,
                on("size", CONTINUOUS).originalStats(ctx -> 300 * ctx.level(ctx.source()), ctx -> 300 * ctx.level(ctx.source())).build(),
                on("feast", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == ctx.source().uid) return;
                    CardInstance victim = ctx.state().card(d.uid());
                    // shortcut: Niveau imprimé de la victime (un Niveau modifié avant le combat est ignoré)
                    if (victim == null || !ctx.foughtInLastBattle(ctx.source()) || !ctx.foughtInLastBattle(victim)
                            || !victim.data.monster().hasLevel()) return;
                    ctx.setCardCounter(ctx.source(), LEVEL_COUNTER, ctx.cardCounter(ctx.source(), LEVEL_COUNTER) + victim.data.monster().level());
                }).build()));

        // Vengeful Servant : quand le contrôle du monstre équipé change, son nouveau contrôleur subit son ATK d'origine.
        r.register(new SimpleScript(21702241L, List.of(
                com.ygocraft.cards.mrd.MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                on("revenge", TRIGGER).inflictsDamage(DamageThreat.BOTH).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.ControlChanged k && ctx.equippedMonster(ctx.source()) != null
                                && ctx.equippedMonster(ctx.source()).uid == k.uid())
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m != null) ctx.inflictDamage(m.controller(), ctx.originalAtk(m));
                        }).build())));

        // Prevention Star : un de vos monstres passé en Défense ce tour ; un monstre adverse figé, banni si le porteur est détruit.
        r.register(new SimpleScript(94303232L, List.of(
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.oneEach((ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                                        && c.position().isDefense() && c.turnedToDefenseThisTurn(),
                                (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance own = ctx.targets().stream().filter(c -> c.controller() == ctx.controller()).findFirst().orElse(null);
                            CardInstance other = ctx.targets().stream().filter(c -> c.controller() == ctx.opponent()).findFirst().orElse(null);
                            if (own == null || !ctx.isStillValidTarget(own) || !monsterUp(own)) return;
                            ctx.equip(ctx.source(), own, 0, 0);
                            ctx.setCardCounter(ctx.source(), "star_host", own.uid + 1);
                            if (other != null && ctx.isStillValidTarget(other)) {
                                ctx.setCardCounter(ctx.source(), "star", other.uid + 1);
                                ctx.setCardCounter(ctx.source(), "star_life", other.incarnation());
                            }
                        }).build(),
                rule("no_attack", RestrictionKind.CANNOT_ATTACK, CrmsScriptsG::starred),
                rule("no_change", RestrictionKind.CANNOT_CHANGE_POSITION, CrmsScriptsG::starred),
                on("vanish", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> {
                            int host = ctx.previousCardCounter(ctx.source(), "star_host") - 1;
                            return host >= 0 && e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                    && ctx.triggerEvents().stream().anyMatch(x -> x instanceof DuelEvent.CardDestroyed d && d.uid() == host);
                        })
                        .resolve(ctx -> {
                            CardInstance t = ctx.state().card(ctx.previousCardCounter(ctx.source(), "star") - 1);
                            if (t != null && t.zone() == ZoneType.MONSTER_ZONE
                                    && t.incarnation() == ctx.previousCardCounter(ctx.source(), "star_life")) ctx.banish(t);
                        }).build())));

        // Six Scrolls of the Samurai : Sacrifiez 2 « Six Samurai » : Great Shogun Shien du Deck.
        r.register(SimpleScript.of(54913680L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !shien(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(m -> m.isFaceUp() && Filters.isArchetype(m, "Six Samurai")).toList(), 2, (ctx, two) -> two.forEach(ctx::tribute)))
                .resolve(ctx -> summonOne(ctx, shien(ctx))).build()));
    }

    private static List<CardInstance> shien(EffectContext ctx) {
        return summonable(ctx, me(ctx).deck(), c -> Filters.hasName(c, "Great Shogun Shien"));
    }

    private static boolean starred(EffectContext ctx, CardInstance c) {
        return ctx.equippedMonster(ctx.source()) != null && ctx.cardCounter(ctx.source(), "star") == c.uid + 1
                && ctx.cardCounter(ctx.source(), "star_life") == c.incarnation();
    }
}
