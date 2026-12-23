package com.ygocraft.cards.taev;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.taev.TaevScripts.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.FLIP;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** TAEV, lot D : les autres monstres, Magies et Pièges. */
final class TaevScriptsD {
    private TaevScriptsD() {}

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean isMonsterOf(CardInstance c, int player) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == player && c.data.isMonster();
    }

    private static List<CardInstance> fieldCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
    }

    private static boolean crystal(CardInstance c) { return c.data.isMonster() && c.data.name().contains("Crystal Beast"); }

    private static List<CardInstance> crystals(EffectContext ctx) {
        return Stream.concat(fieldCards(ctx).stream().filter(c -> c.controller() == ctx.controller() && c.isFaceUp()),
                me(ctx).graveyard().stream()).filter(TaevScriptsD::crystal).distinct().toList();
    }

    private static boolean sevenCrystals(EffectContext ctx) {
        return crystals(ctx).stream().map(c -> c.data.name()).distinct().count() >= 7;
    }

    private static boolean notThisTurn(EffectContext ctx) { return up(ctx.source()) && !ctx.summonedThisTurn(ctx.source()); }

    private static CardFilter attributeInGrave(Attribute a) {
        return (ctx, c) -> isMonsterOf(c, ctx.controller()) && ctx.hasAttribute(c, a);
    }

    private static EffectDefinition nomi(CardFilter... materials) {
        return EffectDefinition.builder("procedure", CONTINUOUS).cannotNormalSummon().banishingEachProcedure(materials).build();
    }

    private static EffectDefinition dragon(String key, CardFilter target) {
        return EffectDefinition.builder(key, IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.source())).cost(com.ygocraft.cards.mfc.MfcScripts.discardOne())
                .target(Targeting.exactly(1, target))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build();
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.shuffleDeck(ctx.controller());
    }

    private static List<CardInstance> named(EffectContext ctx, String... names) {
        return me(ctx).deck().stream().filter(c -> Stream.of(names).anyMatch(n -> Filters.hasName(c, n))).toList();
    }

    private static List<CardInstance> flints(EffectContext ctx) {
        return fieldCards(ctx).stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.controller() == ctx.controller()
                && Filters.hasName(c, "Flint")).toList();
    }

    private static boolean holdsFlint(EffectContext ctx, CardInstance monster) { return ctx.isEquippedWith(monster, "Flint"); }

    private static List<CardInstance> zombies(EffectContext ctx) {
        return Stream.of(me(ctx).graveyard(), foe(ctx).graveyard()).flatMap(List::stream)
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.ZOMBIE && ctx.level(c) <= 4 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> chargeCards(EffectContext ctx) { return me(ctx).hand().stream().filter(c -> c.data.isNormalMonster()).toList(); }

    /** La carte source vient d'activer une Magie / un Piège (Récupération : revient en main au lieu d'aller au Cimetière). */
    private static EffectDefinition reclamation(boolean spell) {
        return act().condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.controller() == ctx.controller() && link.effect().type() == EffectType.CARD_ACTIVATION
                            && (spell ? link.source().data.isSpell() : link.source().data.isTrap())
                            && !me(ctx).hand().isEmpty();
                })
                .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null) return;
                    CardInstance card = link.source();
                    int life = card.incarnation(), owner = card.owner;
                    ctx.watchEvents(ctx.state().turnNumber() + 100, (c2, e) -> {
                        if (card.incarnation() == life) return false;          // toujours sur le Terrain
                        if (card.zone() == ZoneType.GRAVEYARD && card.owner == owner) c2.returnToHand(card);
                        return true;
                    });
                }).build();
    }

    static void register(CardScriptRegistry r) {
        // Necro Gardna : bannie du Cimetière au tour adverse, annule sa prochaine attaque.
        add(r, 4906301L, EffectDefinition.builder("grave_gardna", QUICK)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.opponent())
                .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                .resolve(ctx -> {
                    if (ctx.attacker() != null) ctx.negateAttack();           // activée sur l'attaque : c'est celle-là
                    else ctx.negateNextAttackThisTurn();
                }).build());
        // Rainbow Dragon : 7 « Crystal Beast » de noms différents ; pas d'effet le tour de l'Invocation.
        add(r, 79856792L, EffectDefinition.builder("procedure", CONTINUOUS)
                        .handSpecialSummon((ctx, mats) -> mats.isEmpty() && sevenCrystals(ctx)).build(),
                rule("no_normal", RestrictionKind.NO_NORMAL_SUMMON, Filters.self()),
                rule("hand_only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                EffectDefinition.builder("rainbow", QUICK).allowedInDamageStep().condition(ctx -> notThisTurn(ctx)
                                && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && crystal(c)))
                        .resolve(ctx -> {
                            List<CardInstance> sent = me(ctx).monsters().stream().filter(c -> c.isFaceUp() && crystal(c)).toList();
                            sent.forEach(ctx::sendToGraveyard);
                            if (up(ctx.source())) ctx.modifyStats(ctx.source(), 1000 * sent.size(), 0);
                        }).build(),
                EffectDefinition.builder("sweep", IGNITION).condition(ctx -> notThisTurn(ctx) && me(ctx).graveyard().stream().anyMatch(TaevScriptsD::crystal)
                                && ctx.canBanishFromGraveyard())
                        .cost(Cost.of(ctx -> true, ctx -> me(ctx).graveyard().stream().filter(TaevScriptsD::crystal).toList().forEach(ctx::banish)))
                        .resolve(ctx -> fieldCards(ctx).forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))).build());
        // Frost and Flame Dragon / Desert Twister : bannissez 3 monstres du Cimetière ; défaussez pour détruire.
        add(r, 55589254L, nomi(attributeInGrave(Attribute.FIRE), attributeInGrave(Attribute.WATER), attributeInGrave(Attribute.WATER)),
                rule("hand_only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                dragon("frost", Filters.monsterOnField()));
        add(r, 81977953L, nomi(attributeInGrave(Attribute.WIND), attributeInGrave(Attribute.WIND), attributeInGrave(Attribute.EARTH)),
                rule("hand_only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                dragon("twister", Filters.spellTrapOnField()));
        // Gravitic Orb (FLIP) : les monstres adverses face recto changent de position.
        add(r, 29216198L, EffectDefinition.builder("flip", FLIP).resolve(ctx -> foe(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList()
                .forEach(m -> ctx.changePosition(m, m.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK))).build());
        // Phantom Cricket (FLIP) : un monstre face verso revient sur le Deck.
        add(r, 56605802L, EffectDefinition.builder("flip", FLIP)
                .target(Targeting.exactly(1, Filters.monsterOnField().and((ctx, c) -> !c.isFaceUp())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }).build());
        // Crystal Seer (FLIP) : 2 cartes du dessus, 1 en main, l'autre sous le Deck.
        add(r, 82099401L, EffectDefinition.builder("flip", FLIP).resolve(ctx -> {
            List<CardInstance> top = List.copyOf(me(ctx).deck().stream().limit(2).toList());
            if (top.isEmpty()) return;
            CardInstance keep = top.size() == 1 ? top.getFirst() : ctx.selectRevealed("ygocraft.select.add_to_hand", top, 1, 1).getFirst();
            ctx.excavate(ctx.controller(), top.size());
            top.stream().filter(c -> c != keep).toList().forEach(ctx::sendToDeckBottom);
            ctx.returnToHand(keep);
        }).build());
        // Ritual Raven : tous les Sacrifices d'un Monstre Rituel TÉNÈBRES.
        add(r, 34334692L, rule("whole", RestrictionKind.RITUAL_WHOLE_TRIBUTE, (ctx, c) -> ctx.hasAttribute(c, Attribute.DARK)));
        // Light / Dark Effigy : 2 Sacrifices pour un Monstre Normal LUMIÈRE / TÉNÈBRES.
        add(r, 54766667L, rule("double", RestrictionKind.DOUBLE_TRIBUTE, (ctx, c) -> c.data.isNormalMonster() && ctx.hasAttribute(c, Attribute.LIGHT)));
        add(r, 81755371L, rule("double", RestrictionKind.DOUBLE_TRIBUTE, (ctx, c) -> c.data.isNormalMonster() && ctx.hasAttribute(c, Attribute.DARK)));
        // Zombie Master : 1 monstre de la main au Cimetière, un Zombie de Niveau 4 ou moins de l'un des Cimetières.
        add(r, 17259470L, EffectDefinition.builder("master", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && room(ctx))
                .cost(Cost.choose("ygocraft.select.send_cost", ctx -> me(ctx).hand().stream().filter(c -> c.data.isMonster()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .target(Targeting.exactly(1, (ctx, c) -> zombies(ctx).contains(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (up(ctx.source()) && ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build());
        // Flint Lock : s'équipe de « Flint », la déplace, et ne peut alors pas être détruite au combat.
        add(r, 83812099L, rule("armored", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && holdsFlint(ctx, c)),
                EffectDefinition.builder("grab", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !holdsFlint(ctx, ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> flints(ctx).contains(c)))
                        .resolve(ctx -> {
                            CardInstance f = ctx.target(0);
                            if (!up(ctx.source()) || !ctx.isStillValidTarget(f) || holdsFlint(ctx, ctx.source())) return;
                            if (f.isFaceUp() && f.equippedToUid() != null) ctx.moveEquip(f, ctx.source());
                            else ctx.equipWithoutActivating(f, ctx.source());
                        }).build(),
                EffectDefinition.builder("hand_over", IGNITION)
                        .condition(ctx -> up(ctx.source()) && holdsFlint(ctx, ctx.source()))
                        .target(Targeting.oneEach((ctx, c) -> flints(ctx).contains(c) && ctx.equippedMonster(c) == ctx.source(),
                                Filters.faceUpMonster().and(Filters.notSelf())))
                        .resolve(ctx -> {
                            CardInstance f = ctx.target(0), m = ctx.target(1);
                            if (ctx.isStillValidTarget(f) && ctx.isStillValidTarget(m) && m.isFaceUp()) ctx.moveEquip(f, m);
                        }).build());
        // Flint Missile : détruit un monstre équipé de « Flint » ; peut revenir dans le Deck.
        add(r, 16437822L, act().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> holdsFlint(ctx, c))))
                .resolve(ctx -> {
                    boolean back = ctx.chooseOption(ctx.controller(), "ygocraft.select.return_to_deck",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0;
                    if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                    if (back) { ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner); }
                }).build());

        // Double Summon.
        add(r, 43422537L, act().resolve(EffectContext::allowSecondNormalSummon).build());
        // Summoner's Art : un Monstre Normal de Niveau 5 ou plus du Deck.
        add(r, 79816536L, act().condition(ctx -> !arts(ctx).isEmpty()).resolve(ctx -> search(ctx, arts(ctx))).build());
        // Creature Seizure : chacun donne 1 monstre (au choix de son contrôleur) ; il faut un Monstre Normal face recto.
        add(r, 15305240L, act().condition(ctx -> !me(ctx).monsters().isEmpty() && !foe(ctx).monsters().isEmpty() && ctx.controlCanChange()
                        && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && c.data.isNormalMonster() || c.isDormantGemini() && c.isFaceUp()))
                .resolve(ctx -> {
                    List<CardInstance> mine = me(ctx).monsters(), theirs = foe(ctx).monsters();
                    if (mine.isEmpty() || theirs.isEmpty()) return;
                    CardInstance a = ctx.select(ctx.controller(), "ygocraft.select.give_control", mine, 1, 1).getFirst();
                    CardInstance b = ctx.select(ctx.opponent(), "ygocraft.select.give_control", theirs, 1, 1).getFirst();
                    ctx.giveControl(a, ctx.opponent());
                    ctx.giveControl(b, ctx.controller());
                }).build());
        // Phalanx Pike : +900 par carte du même nom dans les Cimetières.
        add(r, 42709949L, MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                EffectDefinition.builder("pike", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), ctx -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null ? 0 : 900 * (int) Stream.concat(ctx.state().player(0).graveyard().stream(), ctx.state().player(1).graveyard().stream())
                            .filter(g -> g.data.name().equals(Filters.nameOf(m))).count();
                }, ctx -> 0).build());
        // Symbols of Duty : un Monstre Normal au Cimetière pour ramener un monstre équipé.
        add(r, 78794994L, act().specialSummons()
                .condition(ctx -> !me(ctx).monsters().isEmpty())
                .cost(Cost.choose("ygocraft.select.send_cost", ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && c.isNormalMonster()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    if (up(ctx.source())) ctx.equip(ctx.source(), t, 0, 0);
                }).build(),
                EffectDefinition.builder("symbols_leave", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Equipped q && q.equipUid() == ctx.source().uid) {
                        CardInstance self = ctx.source(), m = ctx.state().card(q.monsterUid());
                        int life = self.incarnation(), mlife = m.incarnation();
                        ctx.watchEvents(Integer.MAX_VALUE, (c2, ev) -> {
                            if (m.incarnation() != mlife) return true;
                            if (self.incarnation() == life) return false;
                            c2.destroy(m);
                            return true;
                        });
                    }
                }).build());
        // Amulet of Ambition : Monstre Normal ; +500 par Niveau d'écart pendant le calcul ; revient sur le Deck.
        add(r, 5183693L, MrdScripts.equipActivation(Filters.faceUpMonster().and((ctx, c) -> c.isNormalMonster()), 0, 0),
                EffectDefinition.builder("amulet", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source())
                                && ctx.state().damageTiming() == com.ygocraft.engine.phase.DamageStepTiming.CALCULATION && gap(ctx, c) > 0,
                        ctx -> 500 * gap(ctx, ctx.equippedMonster(ctx.source())), ctx -> 0).build(),
                EffectDefinition.builder("amulet_back", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.sendToDeckTop(ctx.source()); }).build());
        // Broken Bamboo Sword : +0.
        add(r, 41587307L, MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0));

        // Gift Card / The Gift of Greed.
        add(r, 39526584L, act().recoversLp(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                .resolve(ctx -> ctx.gainLifePoints(ctx.opponent(), 3000)).build());
        add(r, 5915629L, act().drawsCards().resolve(ctx -> ctx.draw(ctx.opponent(), 2)).build());
        // Common Charity : piochez 2, bannissez 1 Monstre Normal de la main, sinon toute la main au Cimetière.
        add(r, 40465719L, act().drawsCards().resolve(ctx -> {
            ctx.draw(ctx.controller(), 2);
            ctx.andThen(next -> {
                List<CardInstance> normals = chargeCards(next);
                if (normals.isEmpty()) List.copyOf(me(next).hand()).forEach(next::sendToGraveyard);
                else next.banish(next.select("ygocraft.select.banish_cost", normals, 1, 1).getFirst());
            });
        }).build());
        // Destructive Draw : pioche en plus main vide ; 700 LP à votre End Phase ; 3000 quand elle part.
        add(r, 77859858L, act().build(),
                EffectDefinition.builder("extra", TRIGGER).optional().drawsCards()
                        .when((ctx, e) -> phaseOf(ctx, e, Phase.DRAW, ctx.state().turnPlayer()) && up(ctx.source())
                                && ctx.state().player(ctx.state().turnPlayer()).hand().isEmpty())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.draw(ctx.state().turnPlayer(), 1); }).build(),
                EffectDefinition.builder("toll", TRIGGER)
                        .when((ctx, e) -> phaseOf(ctx, e, Phase.END, ctx.controller()) && up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            if (me(ctx).lifePoints() < 700) ctx.setLifePoints(ctx.controller(), 0);
                            else ctx.payLifePoints(700);
                        }).build(),
                EffectDefinition.builder("linger_boom", TRIGGER).inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField()
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controllerWhenItLeftTheField(ctx.source()), 3000)).build());
        // Shield Spear : +400 ATK/DEF ce tour.
        add(r, 3244563L, act().allowedInDamageStep().target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, 400, 400, EffectContext.Until.END_OF_TURN);
                }).build());
        // Strike Slash : votre attaquant gagne 700 ATK et le perçant jusqu'à la End Phase.
        add(r, 30643162L, act().allowedInDamageStep()
                .condition(ctx -> ctx.attacker() != null && ctx.attacker().controller() == ctx.controller())
                .resolve(ctx -> {
                    CardInstance a = ctx.attacker();
                    if (a == null) return;
                    int life = a.incarnation();
                    ctx.modifyStatsUntil(a, 700, 0, EffectContext.Until.END_OF_TURN);
                    ctx.restrictThisTurn(RestrictionKind.PIERCING, (c2, c) -> c == a && c.incarnation() == life);
                }).build());
        // Spell / Trap Reclamation : la carte que vous venez d'activer reviendra en main.
        add(r, 76137276L, reclamation(true));
        add(r, 2122975L, reclamation(false));
        // Counter Counter : annule un Contre-Piège.
        add(r, 42309337L, act().destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().effect().type() == EffectType.CARD_ACTIVATION
                        && ctx.respondingTo().source().data.trapType() == com.ygocraft.engine.card.TrapType.COUNTER)
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build());

        // Ocean's Keeper : dégâts perçants contre une DEF plus basse ; détruit au combat, va chercher un poisson.
        add(r, 45045866L, rule("pierce", RestrictionKind.PIERCING, Filters.self()),
                EffectDefinition.builder("fetch", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                        .condition(ctx -> !named(ctx, "Thousand-Eyes Jellyfish", "Cranium Fish").isEmpty())
                        .resolve(ctx -> search(ctx, named(ctx, "Thousand-Eyes Jellyfish", "Cranium Fish"))).build());
        // Thousand-Eyes Jellyfish : seulement en Sacrifiant Ocean's Keeper ; la main adverse est révélée.
        add(r, 81434470L, keeperProcedure(), rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                rule("reveal", RestrictionKind.HANDS_REVEALED, (ctx, c) -> c.controller() == ctx.opponent()));
        // Cranium Fish : aussi par Sacrifice d'Ocean's Keeper ; défaussez une carte EAU pour détruire une carte face verso.
        add(r, 18828179L, EffectDefinition.builder("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1
                        && Filters.hasName(mats.getFirst(), "Ocean's Keeper") && mats.getFirst().zone() == ZoneType.MONSTER_ZONE).build(),
                EffectDefinition.builder("bite", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream()
                                .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());
        // Abyssal Kingshark : 1 fois par tour, résiste à une destruction par un effet qui ne le cible pas.
        add(r, 44223284L, EffectDefinition.builder("kingshark", CONTINUOUS)
                .restriction(RestrictionKind.ONCE_PER_TURN_UNTARGETED_INDESTRUCTIBLE, Filters.self()).build());
        // Mormolith : Sacrifiez un TERRE pour détruire les monstres de DEF au plus égale à son ATK.
        add(r, 71717923L, EffectDefinition.builder("mormolith", IGNITION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream()
                        .filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.EARTH)).toList(), 1, (ctx, chosen) -> {
                    ctx.setCostValue(ctx.effectiveAtk(chosen.getFirst()));
                    ctx.tribute(chosen.getFirst());
                }))
                .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream()
                        .filter(m -> m.isFaceUp() && ctx.effectiveDef(m) <= ctx.costValue()).toList())).build());
        // Fossil Tusker : 400 dommages après une victoire au combat.
        add(r, 17706537L, EffectDefinition.builder("tusk", TRIGGER).allowedInDamageStep()
                .inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                .when(TaevScripts::killedOne).resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 400)).build());
    }

    private static EffectDefinition keeperProcedure() {
        return EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 1
                && Filters.hasName(mats.getFirst(), "Ocean's Keeper") && mats.getFirst().zone() == ZoneType.MONSTER_ZONE).build();
    }

    private static List<CardInstance> arts(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isNormalMonster() && c.data.monster().level() >= 5).toList();
    }

    private static int gap(EffectContext ctx, CardInstance mine) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (mine == null || a == null || t == null || mine != a && mine != t) return 0;
        return Math.max(0, ctx.level(mine == a ? t : a) - ctx.level(mine));
    }
}
