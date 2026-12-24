package com.ygocraft.cards.crms;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.potd.PotdScriptsB;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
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

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectContext.A_COUNTER;
import static com.ygocraft.engine.effect.EffectType.*;

/** Crimson Crisis, lot D : Aliens (Compteurs A), Psychiques, Puppet King, Bone Crusher, Totem Dragon, Royal Swamp Eel. */
final class CrmsScriptsD {
    /** « Eva Token » (Zeta Reticulant). */
    static final CardData EVA_TOKEN = CardData.monster(64382840L, "Eva Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            com.ygocraft.engine.card.Attribute.DARK, MonsterRace.FIEND, 2, 500, 500), "");

    private CrmsScriptsD() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean psychic(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC; }

    private static void placeCounter(EffectContext ctx, CardInstance c) {
        if (c != null && monsterUp(c)) ctx.setCardCounter(c, A_COUNTER, ctx.cardCounter(c, A_COUNTER) + 1);
    }

    private static boolean reviveFromGrave(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && ctx.canBeSpecialSummoned(c);
    }

    static void register(CardScriptRegistry r) {
        // Lifeforce Harmonizer — défaussé : annule et détruit un effet adverse qui inflige des dommages.
        add(r, 76214441L, on("harmonize", QUICK).fromHand().allowedInDamageStep()
                .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.NEGATED_MONSTER).destroysSpellTraps(ctx -> true)
.threatensMonsters(MonsterThreat.NEGATED_MONSTER)
.threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.respondingTo() != null
                        && ctx.respondingTo().controller() == ctx.opponent()
                        && (ctx.wouldInflictDamage(ctx.respondingTo(), 0) || ctx.wouldInflictDamage(ctx.respondingTo(), 1)))
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link != null && ctx.negateActivationOnly(link)) ctx.destroyAnywhere(link.source());
                }));

        // Alien Overlord — Invocation en retirant 2 Compteurs A ; 1 Compteur A sur chaque monstre adverse ; 1 seul sous contrôle.
        add(r, 63253763L,
                on("procedure", CONTINUOUS).selectingProcedure(CrmsScriptsD::countersFrom),
                rule("counters", RestrictionKind.PROCEDURE_REMOVES_2_A_COUNTERS, (ctx, c) -> false),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("mark", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && foe(ctx).monsters().stream().anyMatch(CardInstance::isFaceUp))
                        .resolve(ctx -> foe(ctx).monsters().forEach(c -> placeCounter(ctx, c))));

        // Alien Ammonite
        add(r, 652362L, on("revive", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && s.type() == com.ygocraft.engine.summon.SummonType.NORMAL)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> reviveFromGrave(ctx, c) && Filters.isArchetype(c, "Alien")
                        && c.data.monster().level() <= 4))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.canBeSpecialSummoned(t) && ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                        ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnNumber());
                }));

        // Alien Kid — 1 Compteur A sur chaque monstre Invoqué Spécialement chez l'adversaire.
        add(r, 64160836L, on("kid", CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.player() == ctx.opponent())
                placeCounter(ctx, ctx.state().card(s.uid()));
        }));

        // Zeta Reticulant — Sacrifiez 1 Eva Token ; au Cimetière, un monstre adverse banni donne 1 Eva Token.
        add(r, 64382839L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1
                        && mats.getFirst().controller() == ctx.controller() && Filters.hasName(mats.getFirst(), "Eva Token")),
                on("token", TRIGGER).specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.MONSTER_ZONE || m.to() != ZoneType.BANISHED
                                    || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                            CardInstance gone = ctx.state().card(m.uid());
                            return gone != null && ctx.controllerWhenItLeftTheField(gone) == ctx.opponent();
                        })
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD || me(ctx).freeMonsterZone() < 0) return;
                            ctx.specialSummonToken(EVA_TOKEN, ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Planet Pollutant Virus — Sacrifiez 1 « Alien » ; détruit les monstres adverses sans Compteur A ; marque leurs Invocations.
        add(r, 39163598L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .cost(Cost.choose("ygocraft.select.tribute",
                        ctx -> me(ctx).monsters().stream().filter(c -> Filters.isArchetype(c, "Alien")).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    ctx.destroyAll(foe(ctx).monsters().stream()
                            .filter(c -> c.isFaceUp() && ctx.cardCounter(c, A_COUNTER) == 0).toList());
                    int turn = ctx.state().turnNumber(), foePlayer = ctx.opponent();
                    int last = turn + (ctx.state().turnPlayer() == foePlayer ? 6 : 5);       // 3e tour adverse après l'activation
                    ctx.watchEvents(last, (c2, e) -> {
                        if (e instanceof DuelEvent.Summoned s && s.player() == foePlayer) placeCounter(c2, c2.state().card(s.uid()));
                        return false;
                    });
                }));

        // Psychic Sword
        CardFilter psy = Filters.faceUpMonster().and(CrmsScriptsD::psychic);
        r.register(SimpleScript.of(92346415L, MrdScripts.equipActivation(psy, 0, 0), LobScripts.equipOnlyTo(CrmsScriptsD::psychic),
                on("edge", CONTINUOUS).scalingAura((ctx, c) -> ctx.equippedMonster(ctx.source()) == c,
                        CrmsScriptsD::swordBonus, ctx -> 0).build()));

        // Telekinetic Power Well
        add(r, 28741524L, on("activate", CARD_ACTIVATION).specialSummons().inflictsDamage(DamageThreat.CONTROLLER)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !wellTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> from = wellTargets(ctx);
                    int free = (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
                    if (from.isEmpty() || free == 0) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", from, 1, Math.min(free, from.size()));
                    List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
                    int levels = 0;
                    for (int i = 0; i < chosen.size(); i++)
                        if (ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i))) levels += ctx.level(chosen.get(i));
                    ctx.inflictDamage(ctx.controller(), levels * 300);
                }));

        // Psychic Tuning — réanime un Psychique en Attaque, traité comme Syntoniseur ; liés ; dommages quand elle va au Cimetière.
        r.register(SimpleScript.of(3891471L, on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> reviveFromGrave(ctx, c) && psychic(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.source().isFaceUp() || !ctx.source().zone().isOnField()
                                    || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                            PotdScriptsB.link(ctx, t);
                            ctx.setCardCounter(ctx.source(), "tuned_level", ctx.level(t));
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.TREATED_AS_TUNER,
                                    (c2, c) -> c.uid == uid && c.incarnation() == life, Integer.MAX_VALUE);
                        }).build(),
                PotdScriptsB.leftDestroysLinked(),
                on("monster_left", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE && !m.to().isOnField()
                                && ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && ctx.cardCounter(ctx.source(), "linked") == m.uid() + 1)
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source()); }).build(),
                on("backlash", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.previousCardCounter(ctx.source(), "tuned_level") > 0)
                        .resolve(ctx -> ctx.inflictDamage(ctx.controller(), ctx.previousCardCounter(ctx.source(), "tuned_level") * 400))
                        .build()));

        // Supernatural Regeneration — End Phase seulement : 1000 LP par Psychique envoyé au Cimetière ce tour.
        add(r, 49980185L, on("activate", CARD_ACTIVATION).recoversLp(DamageThreat.CONTROLLER)
                .condition(ctx -> ctx.state().phase() == Phase.END)
                .resolve(ctx -> {
                    long n = java.util.stream.IntStream.range(0, 2)
                            .mapToObj(ctx::monstersSentToGraveyardThisTurn).flatMap(List::stream)
                            .filter(c -> psychic(ctx, c)).count();
                    if (n > 0) ctx.gainLifePoints(ctx.controller(), (int) n * 1000);
                }));

        // Puppet King — l'adversaire ajoute un monstre à sa main autrement qu'en piochant ; détruit à votre prochaine End Phase.
        add(r, 3167573L, on("strings", TRIGGER).optional().fromHand().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardMoved m) || m.to() != ZoneType.HAND || ctx.source().zone() != ZoneType.HAND) return false;
                    CardInstance c = ctx.state().card(m.uid());
                    return c != null && c.zone() == ZoneType.HAND && c.controller() == ctx.opponent() && c.data.isMonster();
                })
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.HAND || !ctx.canBeSpecialSummoned(self) || me(ctx).freeMonsterZone() < 0) return;
                    if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)))
                        ctx.destroyAtEndPhaseOfTurn(self, ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 2 : 1));
                }));

        // Bone Crusher — Invoqué du Cimetière par un Zombie : détruit 1 Magie/Piège adverse ; détruit à l'End Phase de son Invocation.
        add(r, 37675138L,
                on("crush", TRIGGER).optional().destroysTargets().allowedInDamageStep()
                        .destroysSpellTraps(ctx -> !ctx.targets().isEmpty())
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid
                                    || ctx.arrivedFrom(ctx.source()) != ZoneType.GRAVEYARD || ctx.source().owner != ctx.controller()) return false;
                            CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
                            return by != null && by.data.isMonster() && by.data.monster().race() == MonsterRace.ZOMBIE;
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                                && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                on("crumble", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && monsterUp(ctx.source())
                                && ctx.summonedThisTurn(ctx.source()) && ctx.wasSpecialSummoned(ctx.source()))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.destroy(ctx.source()); }));

        // Totem Dragon — 2 Sacrifices pour un Dragon ; revient en Standby Phase puis est banni en quittant le Terrain.
        add(r, 564541L,
                rule("double", RestrictionKind.DOUBLE_TRIBUTE, (ctx, c) -> ctx.race(c) == MonsterRace.DRAGON),
                on("grave_return", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> totemMayReturn(ctx))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.GRAVEYARD || !totemMayReturn(ctx)
                                    || !ctx.specialSummon(self, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                            int uid = self.uid, life = self.incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.BANISHED_WHEN_IT_LEAVES,
                                    (c2, x) -> x.uid == uid && x.incarnation() == life, Integer.MAX_VALUE);
                        }));

        // Royal Swamp Eel — « les autres Matériels Synchro doivent être Poissons » : lu par MaterialRules.synchro.
        r.register(SimpleScript.of(37953640L));
    }

    private static boolean countersFrom(EffectContext ctx, List<CardInstance> mats) {
        if (mats.size() == 1) return ctx.cardCounter(mats.getFirst(), A_COUNTER) >= 2;
        return mats.size() == 2 && mats.stream().allMatch(c -> ctx.cardCounter(c, A_COUNTER) >= 1);
    }

    private static int swordBonus(EffectContext ctx) {
        int diff = ctx.state().player(ctx.opponent()).lifePoints() - me(ctx).lifePoints();
        return Math.max(0, Math.min(2000, diff));
    }

    private static List<CardInstance> wellTargets(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> psychic(ctx, c) && c.data.monster().level() <= 2 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean totemMayReturn(EffectContext ctx) {
        return me(ctx).monsters().isEmpty() && ctx.canBeSpecialSummoned(ctx.source())
                && me(ctx).graveyard().stream().allMatch(c -> !c.data.isMonster() || ctx.race(c) == MonsterRace.DRAGON);
    }
}
