package com.ygocraft.cards.crv;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.event.DuelEvent;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.crv.CrvScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** CRV, lot C : Fusion (Power Bond, Miracle Fusion, Dragon's Mirror, Fusion Recovery…) et cartes HERO/Kuriboh. */
public final class CrvScriptsC {
    private CrvScriptsC() {}

    /** Matériels possibles : main (sauf la carte source) + Terrain, ou ({@code fieldOrGrave}) Terrain + votre Cimetière. */
    private static List<CardInstance> materialPool(EffectContext ctx, boolean fieldOrGrave) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> pool = new ArrayList<>(me.monsters());
        if (fieldOrGrave) {
            if (ctx.canBanishFromGraveyard(ctx.controller())) for (CardInstance c : me.graveyard()) if (c.data.isMonster()) pool.add(c);
        } else for (CardInstance c : me.hand()) if (c.data.isMonster() && c != ctx.source()) pool.add(c);
        if (ctx.chainMaterial()) com.ygocraft.cards.lob.LobScripts.addChainMaterials(ctx, pool);
        return pool;
    }

    /** Monstres Fusion de l'Extra Deck du filtre {@code kind} dont les Matériels nommés sont disponibles. */
    private static List<CardInstance> fusionOptions(EffectContext ctx, CardFilter kind, boolean fieldOrGrave) {
        if (ctx.isRuleActive(RestrictionKind.NO_FUSION_SUMMONS)) return List.of();                 // Non-Fusion Area
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(f -> f.data.monster().frame() == MonsterFrame.FUSION && kind.test(ctx, f) && !ctx.specialSummonBlocked(f) && MaterialRules.fusionPossible(f.data,
                        com.ygocraft.cards.lob.LobScripts.supportPool(ctx, f, materialPool(ctx, fieldOrGrave)).stream().map(ctx::materialData).toList())).toList();
    }

    public static boolean canFuse(EffectContext ctx, CardFilter kind, boolean fieldOrGrave) {
        return !fusionOptions(ctx, kind, fieldOrGrave).isEmpty();
    }

    /**
     * « Fusion Summon 1 &lt;kind&gt; Fusion Monster » : Matériels de la main + Terrain envoyés au Cimetière (Power Bond), ou
     * ({@code fieldOrGrave}) du Terrain + Cimetière bannis (Miracle Fusion). Renvoie le monstre Invoqué, sinon null.
     */
    public static CardInstance fuse(EffectContext ctx, CardFilter kind, boolean fieldOrGrave) {
        List<CardInstance> options = fusionOptions(ctx, kind, fieldOrGrave);
        if (options.isEmpty()) return null;
        CardInstance fusion = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
        List<CardInstance> pool = com.ygocraft.cards.lob.LobScripts.supportPool(ctx, fusion, materialPool(ctx, fieldOrGrave)).stream()
                .filter(c -> MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c))).toList();
        List<CardInstance> mats = ctx.select("ygocraft.select.fusion_materials", pool, MaterialRules.fusionCount(fusion.data), MaterialRules.fusionCount(fusion.data));
        BattlePosition pos = ctx.choosePosition(fusion);             // choisi avant toute modification
        boolean chain = com.ygocraft.cards.lob.LobScripts.useChain(ctx, fusion, mats, fieldOrGrave
                ? java.util.Set.of(ZoneType.MONSTER_ZONE, ZoneType.GRAVEYARD) : com.ygocraft.cards.lob.LobScripts.HAND_AND_FIELD);
        boolean support = !chain && com.ygocraft.cards.lob.LobScripts.supportBanishes(ctx, fusion, mats);
        boolean ok = chain || support ? ctx.fusionSummonBanishing(fusion, mats)
                : fieldOrGrave ? ctx.fusionSummonBanishingFromFieldOrGraveyard(fusion, mats) : ctx.fusionSummon(fusion, mats);
        if (!ok) return null;
        if (chain) com.ygocraft.cards.lob.LobScripts.chainMaterialPrice(ctx, fusion);
        else if (support && ctx.chainMaterial()) ctx.consumeMachineFusionSupport();
        ctx.summonedInPosition(fusion, pos);
        return fusion;
    }

    private static SimpleScript fusionSpell(long id, CardFilter kind, boolean fieldOrGrave) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !fusionOptions(ctx, kind, fieldOrGrave).isEmpty())
                .resolve(ctx -> fuse(ctx, kind, fieldOrGrave)).build());
    }

    private static final CardFilter MY_GRAVE = Filters.cardInGraveyard().and(Filters.ownedByYou());
    private static final CardFilter POLY_IN_GRAVE = MY_GRAVE.and((ctx, c) -> Filters.hasName(c, "Polymerization"));
    private static final CardFilter HERO = (ctx, c) -> Filters.isArchetype(c, "Elemental HERO");

    private static void targetsToHand(EffectContext ctx) {
        for (int i = 0; i < 2; i++) if (ctx.isStillValidTarget(ctx.target(i))) ctx.returnToHand(ctx.target(i));
    }

    private static boolean faceUpAttack(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_ATTACK; }

    static void register(CardScriptRegistry r) {
        // Power Bond — Fusion Summon 1 Machine Fusion Monster from your Extra Deck, using monsters from your hand or field as
        // Fusion Material, and it gains ATK equal to its original ATK. During the End Phase of the turn this card is activated,
        // you take damage equal to the amount of ATK gained from this effect at the time of the Summon.
        CardFilter machine = Filters.race(MonsterRace.MACHINE);
        add(r, SimpleScript.of(37630732L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .inflictsDamage(DamageThreat.CONTROLLER)
                .condition(ctx -> !fusionOptions(ctx, machine, false).isEmpty())
                .resolve(ctx -> {
                    CardInstance f = fuse(ctx, machine, false);
                    if (f == null) return;
                    int gain = Math.max(0, ctx.originalAtk(f));
                    ctx.modifyStats(f, gain, 0);
                    ctx.atEndPhase(c2 -> c2.inflictDamage(c2.controller(), gain));
                }).build()));

        // Miracle Fusion — Fusion Summon 1 "Elemental HERO" Fusion Monster from your Extra Deck, by banishing Fusion Materials
        // listed on it from your field or your GY.
        add(r, fusionSpell(45906428L, HERO, true));
        // Dragon's Mirror — Fusion Summon 1 Dragon Fusion Monster from your Extra Deck, by banishing Fusion Materials listed
        // on it from your field or GY.
        add(r, fusionSpell(71490127L, Filters.race(MonsterRace.DRAGON), true));

        // Fusion Recovery — Target 1 "Polymerization" in your GY, and 1 monster in your GY that was used as material for a
        // Fusion Summon; add them to your hand.
        add(r, SimpleScript.of(18511384L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.oneEach(POLY_IN_GRAVE, MY_GRAVE.and((ctx, c) -> ctx.fusionMaterialsInGraveyard().contains(c))))
                .resolve(CrvScriptsC::targetsToHand).build()));

        // Wroughtweiler — When this card is destroyed by battle and sent to the Graveyard: Target 1 "Elemental HERO" card and
        // 1 "Polymerization" in your Graveyard; add both those targets to your hand.
        add(r, SimpleScript.of(6480253L, EffectDefinition.builder("recover", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .target(Targeting.oneEach(MY_GRAVE.and(HERO), POLY_IN_GRAVE))
                .resolve(CrvScriptsC::targetsToHand).build()));

        // Bubble Shuffle — Target 1 face-up Attack Position "Elemental HERO Bubbleman" you control and 1 face-up Attack
        // Position monster your opponent controls; change both those targets to Defense Position, then Tribute that "Elemental
        // HERO Bubbleman", then Special Summon 1 "Elemental HERO" monster from your hand.
        CardFilter bubbleman = Filters.controlledByYou().and((ctx, c) -> faceUpAttack(c) && Filters.hasName(c, "Elemental HERO Bubbleman"));
        add(r, SimpleScript.of(61968753L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !heroesInHand(ctx).isEmpty())
                .target(Targeting.oneEach(bubbleman, Filters.controlledByOpponent().and((ctx, c) -> faceUpAttack(c))))
                .resolve(ctx -> {
                    List<CardInstance> t = List.of(ctx.target(0), ctx.target(1));
                    if (!t.stream().allMatch(c -> ctx.isStillValidTarget(c) && faceUpAttack(c))) return;
                    CardInstance bubble = t.stream().filter(c -> c.controller() == ctx.controller()).findFirst().orElseThrow();
                    List<CardInstance> heroes = heroesInHand(ctx);
                    boolean summon = !heroes.isEmpty() && ctx.canBeTributed(bubble);
                    CardInstance hero = summon ? ctx.select("ygocraft.select.special_summon", heroes, 1, 1).getFirst() : null;
                    BattlePosition pos = summon ? ctx.choosePosition(hero) : null;   // questions avant toute modification
                    for (CardInstance c : t) ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE);
                    if (!summon) return;
                    ctx.then();
                    ctx.tribute(bubble);
                    ctx.then();
                    if (hero.zone() == ZoneType.HAND) ctx.specialSummon(hero, ctx.controller(), pos);
                }).build()));

        // Transcendent Wings — Send 1 face-up or face-down "Winged Kuriboh" you control and 2 cards from your hand to the GY;
        // Special Summon 1 "Winged Kuriboh LV10" from your hand or Deck.
        add(r, SimpleScript.of(25573054L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .cost(Cost.sending(Cost.chooseSet("ygocraft.select.send_to_graveyard", ctx -> {
                            List<CardInstance> c = new ArrayList<>(wingedKuribohs(ctx));
                            for (CardInstance h : ctx.state().player(ctx.controller()).hand()) if (h != ctx.source()) c.add(h);
                            return c;
                        }, 3, CrvScriptsC::wingsPayable,
                        (ctx, chosen) -> chosen.stream().filter(c -> c.zone().isOnField()).count() == 1
                                && lv10s(ctx).stream().anyMatch(l -> !chosen.contains(l)),
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> {
                    List<CardInstance> lv10 = lv10s(ctx);
                    if (lv10.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance k = ctx.select("ygocraft.select.special_summon", lv10, 1, 1).getFirst();
                    ctx.specialSummonProperly(k, ctx.controller(), ctx.choosePosition(k));
                }).build()));

        // Winged Kuriboh LV10 — Cannot be Normal Summoned/Set. Must be Special Summoned with "Transcendent Wings". During your
        // opponent's Battle Phase (Quick Effect): You can Tribute this face-up card; destroy as many Attack Position monsters your
        // opponent controls as possible, and if you do, inflict damage to your opponent equal to the combined original ATK of
        // those destroyed monster(s).
        add(r, new SimpleScript(98585345L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("wipe", EffectType.QUICK).cost(Cost.tributeSelf())
                        .inflictsDamage(DamageThreat.OPPONENT).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.state().phase() == Phase.BATTLE
                                && !attackPositionOpponents(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> targets = attackPositionOpponents(ctx);
                            List<Integer> atk = targets.stream().map(c -> Math.max(0, ctx.originalAtk(c))).toList();
                            ctx.destroyAll(targets);
                            int damage = 0;
                            List<CardInstance> still = ctx.state().player(ctx.opponent()).monsters();
                            for (int i = 0; i < targets.size(); i++) if (!still.contains(targets.get(i))) damage += atk.get(i);
                            if (damage > 0) ctx.inflictDamage(ctx.opponent(), damage);
                        }).build())));

        // Spark Blaster — Equip only to "Elemental HERO Sparkman". During your Main Phase: You can target 1 face-up monster;
        // change the battle position of that target. After you use this effect 3 times, destroy this card.
        // Le compte continue si la carte change de monstre équipé sans quitter le Terrain (EDOPro).
        CardFilter sparkman = (ctx, c) -> Filters.hasName(c, "Elemental HERO Sparkman");
        add(r, new SimpleScript(97362768L, List.of(MrdScripts.equipActivation(Filters.faceUpMonster().and(sparkman), 0, 0),
                LobScripts.equipOnlyTo(sparkman),
                EffectDefinition.builder("blast", EffectType.IGNITION)
                        .condition(ctx -> ctx.equippedMonster(ctx.source()) != null)
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance s = ctx.source(), t = ctx.target(0);
                            if (!s.zone().isOnField() || !s.isFaceUp()) return;
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changePosition(t, t.position() == BattlePosition.FACE_UP_ATTACK
                                    ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                            int used = ctx.cardCounter(s, "spark_blaster") + 1;
                            ctx.setCardCounter(s, "spark_blaster", used);
                            if (used >= 3) ctx.destroy(s);
                        }).build())));
    }

    private static List<CardInstance> heroesInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Elemental HERO") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> wingedKuribohs(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> Filters.hasName(c, "Winged Kuriboh")).toList();
    }

    /** 1 Winged Kuriboh + 2 autres cartes en main, et il reste un LV10 (Deck, ou main hors des 2 envoyées). */
    private static boolean wingsPayable(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        long others = me.hand().stream().filter(h -> h != ctx.source()).count();
        boolean inDeck = me.deck().stream().anyMatch(c -> Filters.hasName(c, "Winged Kuriboh LV10"));
        return !wingedKuribohs(ctx).isEmpty() && !lv10s(ctx).isEmpty() && others >= (inDeck ? 2 : 3);
    }

    private static List<CardInstance> lv10s(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : me.hand()) if (Filters.hasName(c, "Winged Kuriboh LV10")) out.add(c);
        for (CardInstance c : me.deck()) if (Filters.hasName(c, "Winged Kuriboh LV10")) out.add(c);
        return out;
    }

    private static List<CardInstance> attackPositionOpponents(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.position() == BattlePosition.FACE_UP_ATTACK).toList();
    }
}
