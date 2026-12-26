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
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Été 2004 : Exclusive Pack, World Championship 2004, Movie Pack, Collectible Tins 2004. */
final class SpecialScriptsJ {
    private static final CardData INSECT_TOKEN = CardData.monster(91512836L, "Insect Monster Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.INSECT, 1, 100, 100), "");

    private SpecialScriptsJ() {}

    static void register(CardScriptRegistry r) {
        // --- EP1 -------------------------------------------------------------------------------
        r.register(sphinx(15013468L, v -> v.data.monster().atk()));      // Andro Sphinx : moitié de l'ATK
        r.register(sphinx(51402177L, v -> v.data.monster().def()));      // Sphinx Teleia : moitié de la DEF
        // Theinen the Great Sphinx — les deux Sphinx détruits en même temps : payez 500, Invocation depuis la main ou le Deck ;
        // à son Invocation Spéciale : payez 500, +3000 ATK jusqu'à la fin du tour.
        r.register(new SimpleScript(87997872L, List.of(
                cannotNormalSummon(), onlyProperly(),
                rule("deck", RestrictionKind.TRIGGERS_FROM_DECK, (ctx, c) -> false),
                EffectDefinition.builder("rise", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> inHandOrDeck(ctx.source()) && bothSphinxesDestroyed(ctx, e))
                        .condition(SpecialScriptsJ::hasZone)
                        .cost(Cost.payLp(500))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (!inHandOrDeck(me) || !hasZone(ctx)) return;
                            boolean fromDeck = me.zone() == ZoneType.DECK;
                            ctx.specialSummonProperly(me, ctx.controller(), ctx.choosePosition(me));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build(),
                EffectDefinition.builder("might", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .cost(Cost.payLp(500))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 3000, 0, EffectContext.Until.END_OF_TURN); }).build())));
        // Familiar Knight — détruit au combat et envoyé au Cimetière : chaque joueur peut Invoquer 1 monstre de Niveau 4 de sa main.
        r.register(SimpleScript.of(89731911L, EffectDefinition.builder("squires", TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    List<CardInstance> chosen = new ArrayList<>();
                    for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                        PlayerState side = ctx.state().player(p);
                        List<CardInstance> options = side.hand().stream()
                                .filter(c -> c.data.isMonster() && ctx.level(c) == 4 && ctx.canBeSpecialSummoned(c)).toList();
                        if (side.freeMonsterZone() >= 0 && !options.isEmpty())
                            chosen.addAll(ctx.select(p, "ygocraft.select.special_summon", options, 0, 1));
                    }
                    List<BattlePosition> pos = chosen.stream().map(c -> ctx.choosePosition(c.controller(), c)).toList();
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), chosen.get(i).controller(), pos.get(i));
                }).build()));
        // Inferno Tempest — 3000 dommages de combat ou plus en 1 attaque : bannit tous les monstres des Decks et Cimetières.
        r.register(SimpleScript.of(14391920L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.BattleDamage b
                        && b.player() == ctx.controller() && b.amount() >= 3000) && !deckAndGraveMonsters(ctx).isEmpty())
                .resolve(ctx -> deckAndGraveMonsters(ctx).forEach(ctx::banish)).build()));
        // Peten the Dark Clown — envoyé au Cimetière : bannissez-le ; Invoquez 1 « Peten the Dark Clown » de la main ou du Deck.
        r.register(SimpleScript.of(52624755L, EffectDefinition.builder("encore", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                .condition(ctx -> hasZone(ctx) && !petens(ctx).isEmpty())
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    List<CardInstance> found = petens(ctx);
                    if (found.isEmpty() || !hasZone(ctx)) return;
                    CardInstance next = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    boolean fromDeck = next.zone() == ZoneType.DECK;
                    ctx.specialSummon(next, ctx.controller(), ctx.choosePosition(next));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));
        // Rare Metal Dragon — ni Invocation Normale ni Pose (n'importe quel effet peut l'Invoquer Spécialement).
        r.register(new SimpleScript(25236056L, List.of(cannotNormalSummon(),
                rule("free", RestrictionKind.FREELY_SPECIAL_SUMMONABLE, (ctx, c) -> false))));
        // Return from the Different Dimension — payez la moitié de vos LP : Invoquez vos monstres bannis ; rebannis à l'End Phase.
        r.register(SimpleScript.of(27174286L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> hasZone(ctx) && !banished(ctx).isEmpty())
                .cost(Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.payLifePoints(me(ctx).lifePoints() / 2)))
                .resolve(ctx -> {
                    List<CardInstance> options = banished(ctx);
                    int n = Math.min(options.size(), (int) IntStream.range(0, 5).filter(me(ctx)::monsterZoneUsable).count());
                    if (n == 0) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", options, n, n);
                    List<BattlePosition> pos = chosen.stream().map(ctx::choosePosition).toList();
                    List<Integer> back = new ArrayList<>();                 // incarnations revenues
                    for (int i = 0; i < n; i++) {
                        ctx.specialSummon(chosen.get(i), ctx.controller(), pos.get(i));
                        back.add(chosen.get(i).incarnation());
                    }
                    ctx.atEndPhase(end -> {
                        for (int i = 0; i < n; i++)
                            if (chosen.get(i).zone() == ZoneType.MONSTER_ZONE && chosen.get(i).incarnation() == back.get(i)) end.banish(chosen.get(i));
                    });
                }).build()));

        // --- WCS -------------------------------------------------------------------------------
        r.register(prize(501000000L, MonsterRace.WINGED_BEAST));         // Ulevo
        r.register(prize(501000001L, MonsterRace.BEAST_WARRIOR));        // Meteo the Matchless

        // --- MOV -------------------------------------------------------------------------------
        // Blue-Eyes Shining Dragon — Sacrifiez 1 « Blue-Eyes Ultimate Dragon » ; +300 ATK par Dragon de votre Cimetière ;
        // annule l'effet d'une carte qui le cible.
        r.register(new SimpleScript(53347303L, List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 1
                        && Filters.hasName(mats.getFirst(), "Blue-Eyes Ultimate Dragon")).build(),
                onlyProperly(),
                EffectDefinition.builder("shine", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * (int) me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON).count(), ctx -> 0).build(),
                EffectDefinition.builder("refuse", EffectType.QUICK)
                        .condition(ctx -> faceUp(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().targetUids().contains(ctx.source().uid))
                        .resolve(ctx -> ctx.negateEffect(ctx.respondingTo())).build())));
        // Pyramid of Light — quitte votre Terrain face recto : détruit et bannit vos « Andro Sphinx » et « Sphinx Teleia ».
        r.register(new SimpleScript(53569894L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("collapse", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when(EffectParts.TriggerWhen.by((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from().isOnField() && !m.to().isOnField() && ctx.wasFaceUpWhenItLeftTheField(ctx.source()),
                                (ctx, e) -> ctx.controllerWhenItLeftTheField(ctx.source())))
                        .condition(ctx -> !sphinxes(ctx).isEmpty())
                        .resolve(ctx -> sphinxes(ctx).forEach(ctx::destroyAndBanish)).build())));
        // Sorcerer of Dark Magic — Sacrifiez 2 Magiciens de Niveau 6 ou plus ; annule l'activation d'une Carte Piège et la détruit.
        r.register(new SimpleScript(88619463L, List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 2
                        && mats.stream().allMatch(m -> ctx.race(m) == MonsterRace.SPELLCASTER && ctx.level(m) >= 6)).build(),
                onlyProperly(),
                EffectDefinition.builder("dispel", EffectType.QUICK).allowedInDamageStep()
                        .condition(ctx -> faceUp(ctx.source()) && ctx.respondingTo() != null
                                && ctx.respondingTo().effect().type() == CARD_ACTIVATION && ctx.respondingTo().source().data.isTrap())
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.negateActivation(ctx.respondingTo()); }).build())));
        // Watapon — ajouté du Deck à la main par un effet (recherche ou pioche, comme EDOPro) : Invocation Spéciale.
        r.register(SimpleScript.of(87774234L, EffectDefinition.builder("puff", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND
                        && (e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && s.from() == ZoneType.DECK
                        || e instanceof DuelEvent.CardDrawn d && d.uid() == ctx.source().uid && ctx.drawnByEffect(d)))
                .condition(ctx -> hasZone(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.HAND && hasZone(ctx))
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }).build()));

        // --- CT1 -------------------------------------------------------------------------------
        // Blade Knight — +400 ATK avec 1 carte ou moins en main ; seul monstre : annule les effets Flip de ses victimes.
        r.register(new SimpleScript(39507162L, List.of(
                EffectDefinition.builder("blade", CONTINUOUS).scalingAura(Filters.self(), ctx -> me(ctx).hand().size() <= 1 ? 400 : 0, ctx -> 0).build(),
                rule("no_flip", RestrictionKind.NEGATE_FLIP_BATTLE_VICTIMS, (ctx, c) -> c == ctx.source() && me(ctx).monsters().size() == 1))));
        // Command Knight — vos Guerriers +400 ATK ; avec un autre monstre, il ne peut pas être attaqué.
        r.register(new SimpleScript(10375182L, List.of(
                EffectDefinition.builder("command", CONTINUOUS).scalingAura((ctx, c) -> faceUp(c) && c.controller() == ctx.controller()
                        && ctx.race(c) == MonsterRace.WARRIOR, ctx -> 400, ctx -> 0).build(),
                rule("guarded", RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c == ctx.source() && me(ctx).monsters().size() > 1))));
        // Insect Queen — +200 ATK par Insecte ; Sacrifice pour attaquer ; Jeton à l'End Phase si elle a détruit un monstre au combat.
        r.register(new SimpleScript(91512835L, List.of(
                EffectDefinition.builder("swarm", CONTINUOUS).scalingAura(Filters.self(), ctx -> 200 * (int) ctx.state().monstersOnField().stream()
                        .filter(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.INSECT).count(), ctx -> 0).build(),
                EffectDefinition.builder("feed", CONTINUOUS).attackTribute().build(),
                EffectDefinition.builder("brood", TRIGGER).oncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && faceUp(ctx.source())
                                && !ctx.destroyedByBattleThisTurn(ctx.source()).isEmpty())
                        .resolve(ctx -> ctx.specialSummonToken(INSECT_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK)).build())));
        // Obnoxious Celtic Guard — pas détruit au combat par un monstre de 1900 ATK ou plus.
        r.register(SimpleScript.of(52077741L, rule("dodge", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
            CardInstance foe = ctx.attacker() == c ? ctx.attackTarget() : ctx.attackTarget() == c ? ctx.attacker() : null;
            return c == ctx.source() && foe != null && ctx.effectiveAtk(foe) >= 1900;
        })));
        // Swift Gaia the Fierce Knight — seule carte de votre main : Invocation Normale sans Sacrifice.
        r.register(SimpleScript.of(16589042L, rule("swift", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                (ctx, c) -> c.zone() == ZoneType.HAND && me(ctx).hand().size() == 1)));
        // Total Defense Shogun — passe en Défense à son Invocation Normale ou Flip ; attaque en Défense avec son ATK.
        r.register(new SimpleScript(75372290L, List.of(
                EffectDefinition.builder("guard", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && !s.type().isSpecial())
                        .resolve(ctx -> {
                            if (faceUp(ctx.source()) && ctx.source().position().isAttack()) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                rule("bulwark", RestrictionKind.CAN_ATTACK_IN_DEFENSE, Filters.self()))));
    }

    /**
     * Cartes de prix : jamais Invoquées Spécialement, 3 Sacrifices de {@code race}. « Wins the Match » : un duel du mod se joue
     * seul, sans Match ; mettre les LP adverses à 0 le gagne déjà.
     */
    static SimpleScript prize(long id, MonsterRace race) {
        return SimpleScript.of(id, rule("never_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("offering", RestrictionKind.MUST_TRIBUTE_THREE, (ctx, c) -> c.controller() == ctx.controller() && ctx.race(c) == race));
    }

    /** Andro Sphinx / Sphinx Teleia : 500 LP avec « Pyramid of Light », pas d'attaque ce tour, dommages = moitié de {@code stat}. */
    private static SimpleScript sphinx(long id, ToIntFunction<CardInstance> stat) {
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).handSpecialSummonPaying(500, ctx -> ctx.state().allCards().stream()
                        .anyMatch(c -> c.zone().isOnField() && c.isFaceUp() && Filters.hasName(c, "Pyramid of Light"))).build(),
                rule("no_revival", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_GRAVEYARD, Filters.self()),
                EffectDefinition.builder("rest", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                }).build(),
                EffectDefinition.builder("crush", TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && defenseVictim(ctx, ctx.state().card(d.uid())))
                        .resolve(ctx -> ctx.recentEvents().stream()
                                .filter(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() != ctx.source().uid)
                                .map(e -> ctx.state().card(((DuelEvent.CardDestroyed) e).uid())).filter(java.util.Objects::nonNull).findFirst()    // un Jeton détruit n'existe plus
                                .ifPresent(v -> ctx.inflictDamage(ctx.opponent(), stat.applyAsInt(v) / 2))).build()));
    }

    private static boolean defenseVictim(EffectContext ctx, CardInstance v) {
        BattlePosition pos = v == null ? null : ctx.battleDestructionPosition(v);
        return pos != null && pos.isDefense() && ctx.destroyedByBattleThisTurn(ctx.source()).contains(v);
    }

    /** {@code e} détruit l'un des deux Sphinx de ce joueur, l'autre venant de l'être par le même effet (aucun maillon résolu entre les deux). */
    private static boolean bothSphinxesDestroyed(EffectContext ctx, DuelEvent e) {
        String name = mySphinx(ctx, e);
        if (name == null) return false;
        List<DuelEvent> all = ctx.triggerEvents();
        for (int i = all.indexOf(e) - 1; i >= 0 && !(all.get(i) instanceof DuelEvent.ChainLinkResolved); i--) {
            String other = mySphinx(ctx, all.get(i));
            if (other != null && !other.equals(name)) return true;
        }
        return false;
    }

    private static String mySphinx(EffectContext ctx, DuelEvent e) {
        CardInstance c = e instanceof DuelEvent.CardDestroyed d ? ctx.state().card(d.uid()) : null;
        return c != null && isSphinx(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller() ? c.data.name() : null;
    }

    private static boolean isSphinx(CardInstance c) { return Filters.hasName(c, "Andro Sphinx") || Filters.hasName(c, "Sphinx Teleia"); }

    private static List<CardInstance> sphinxes(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && isSphinx(c)).toList();
    }

    private static List<CardInstance> petens(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(me(ctx).hand());
        out.addAll(me(ctx).deck());
        out.removeIf(c -> !Filters.hasName(c, "Peten the Dark Clown") || !ctx.canBeSpecialSummoned(c));
        return out;
    }

    private static List<CardInstance> banished(EffectContext ctx) {
        return me(ctx).banished().stream().filter(c -> c.data.isMonster() && c.isFaceUp() && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> deckAndGraveMonsters(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (int p = 0; p < 2; p++) {
            ctx.state().player(p).deck().stream().filter(c -> c.data.isMonster()).forEach(out::add);
            if (ctx.canBanishFromGraveyard()) out.addAll(ctx.banishableGraveyardMonstersOf(p, (ctx2, c) -> true));
        }
        return out;
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean hasZone(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean inHandOrDeck(CardInstance c) { return c.zone() == ZoneType.HAND || c.zone() == ZoneType.DECK; }

    static EffectDefinition rule(String key, RestrictionKind kind, EffectParts.CardFilter affected) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, affected).build();
    }

    static EffectDefinition cannotNormalSummon() { return EffectDefinition.builder("procedure", CONTINUOUS).cannotNormalSummon().build(); }

    static EffectDefinition onlyProperly() { return rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false); }
}
