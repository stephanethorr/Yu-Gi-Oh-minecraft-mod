package com.ygocraft.cards.fet;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.fet.FetScripts.add;
import static com.ygocraft.cards.fet.FetScriptsB.faceUp;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** FET, lot E : Sacrifices et Invocations (doubles Sacrifices, Behemoth, Nephthys, Rescue Cat, Centrifugal Field, Hex-Sealed). */
final class FetScriptsE {
    private FetScriptsE() {}

    private static int freeZones(EffectContext ctx) {
        var ps = ctx.state().player(ctx.controller());
        return (int) java.util.stream.IntStream.range(0, 5).filter(ps::monsterZoneUsable).count();
    }

    /** « You can Tribute Fusion Material Monsters on the field, including this face-up card; Special Summon 1 corresponding
     *  &lt;attribute&gt; Fusion Monster from your Extra Deck. » (shortcut: Sacrifices faits à la résolution, pas en coût ; s'il y a
     *  plusieurs jeux de matériels possibles, le premier trouvé est pris) */
    static SimpleScript hexSealed(long id, Attribute attribute) {
        return SimpleScript.of(id, EffectDefinition.builder("hex", EffectType.IGNITION).specialSummons()
                .condition(ctx -> faceUp(ctx.source()) && ctx.tributesAllowed() && ctx.canBeTributed(ctx.source())
                        && !hexOptions(ctx, attribute).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = hexOptions(ctx, attribute);
                    if (options.isEmpty() || !faceUp(ctx.source())) return;
                    CardInstance fusion = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    BattlePosition pos = ctx.choosePosition(fusion);
                    List<CardInstance> mats = hexMaterials(ctx, fusion.data);
                    if (mats == null) return;
                    mats.forEach(ctx::tribute);
                    ctx.specialSummonFromExtra(fusion, pos);
                }).build());
    }

    private static List<CardInstance> hexOptions(EffectContext ctx, Attribute attribute) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(f -> f.data.isMonster() && f.data.monster().frame() == MonsterFrame.FUSION && ctx.hasAttribute(f, attribute)
                        && hexMaterials(ctx, f.data) != null).toList();   // Invocation hors procédure : specialSummonFromExtra vérifie le reste
    }

    /** Monstres de votre Terrain, cette carte comprise, qui forment exactement les matériels de {@code fusion} (null sinon). */
    private static List<CardInstance> hexMaterials(EffectContext ctx, CardData fusion) {
        int n = fusion.monster().namedMaterials().size();
        List<CardInstance> others = ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m != ctx.source() && ctx.canBeTributed(m)).toList();
        if (n < 2 || n - 1 > others.size()) return null;
        for (int mask = 0; mask < 1 << others.size(); mask++) {
            if (Integer.bitCount(mask) != n - 1) continue;
            List<CardInstance> set = new ArrayList<>(List.of(ctx.source()));
            for (int i = 0; i < others.size(); i++) if ((mask & 1 << i) != 0) set.add(others.get(i));
            if (MaterialRules.fusion(fusion, set.stream().map(c -> c.data).toList())) return set;
        }
        return null;
    }

    static void register(CardScriptRegistry r) {
        // Whirlwind Prodigy — When Tribute Summoning a WIND monster, you can treat this 1 monster as 2 Tributes.
        add(r, SimpleScript.of(15090429L, EffectDefinition.builder("double", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.DOUBLE_TRIBUTE, (ctx, summoned) -> ctx.hasAttribute(summoned, Attribute.WIND)).build()));

        // Flame Ruler — This card can be treated as 2 Tributes for the Tribute Summon of a FIRE monster.
        add(r, SimpleScript.of(41089128L, EffectDefinition.builder("double", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.DOUBLE_TRIBUTE, (ctx, summoned) -> ctx.hasAttribute(summoned, Attribute.FIRE)).build()));

        // Behemoth the King of All Animals — This card can be Normal Summoned or Set with 1 Tribute. In that case, the original
        // ATK of this card becomes 2000. When this card is Tribute Summoned, you can return from your Graveyard to the owner's
        // hand a number of Beast-Type monsters equal to the number of Tributed monsters.
        // (shortcut: ATK d'origine 2000 par une aura, comme Fusilier Dragon ; monstres choisis à la résolution, sans ciblage)
        add(r, new SimpleScript(22996376L, List.of(
                EffectDefinition.builder("one", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_TRIBUTE_ONE, (ctx, c) -> false).build(),
                EffectDefinition.builder("weaker", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> ctx.tributesForSummon(ctx.source()) == 1 ? 2000 - ctx.source().data.monster().atk() : 0, ctx -> 0).build(),
                EffectDefinition.builder("return", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                        .condition(ctx -> graveBeasts(ctx).size() >= ctx.tributesOf(ctx.source()).size() && !ctx.tributesOf(ctx.source()).isEmpty())
                        .resolve(ctx -> {
                            int n = ctx.tributesOf(ctx.source()).size();
                            List<CardInstance> beasts = graveBeasts(ctx);
                            if (n == 0 || beasts.size() < n) return;
                            ctx.select("ygocraft.select.return_to_hand", beasts, n, n).forEach(ctx::returnToHand);
                        }).build())));

        // Hand of Nephthys — You can Tribute this card and 1 other monster; Special Summon 1 "Sacred Phoenix of Nephthys" from
        // your hand or Deck.
        add(r, SimpleScript.of(98446407L, EffectDefinition.builder("call", EffectType.IGNITION).specialSummons()
                .condition(ctx -> faceUp(ctx.source()) && ctx.canBeTributed(ctx.source()) && !phoenixes(ctx).isEmpty())
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(m -> m != ctx.source()).toList(), 1, (ctx, chosen) -> { chosen.forEach(ctx::tribute); ctx.tribute(ctx.source()); }))
                .resolve(ctx -> {
                    List<CardInstance> options = phoenixes(ctx);
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    boolean fromDeck = m.zone() == ZoneType.DECK;
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Sacred Phoenix of Nephthys — Once per turn, during your next Standby Phase after this card was destroyed by a card
        // effect and sent to the GY: Special Summon this card from the GY. If you do: Destroy all Spells and Traps on the field.
        add(r, new SimpleScript(61441708L, List.of(
                EffectDefinition.builder("track", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    if (e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && !d.byBattle()
                            && ctx.state().card(d.uid()).zone() == ZoneType.GRAVEYARD)
                        ctx.setCardCounter(ctx.state().card(d.uid()), "phoenix", ctx.state().turnNumber() + 1);
                })).build(),
                EffectDefinition.builder("rebirth", TRIGGER).oncePerTurn().specialSummons()
                        .destroysSpellTraps(ctx -> true).threatensTraps((ctx, p) -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.cardCounter(ctx.source(), "phoenix") > 0
                                && ctx.state().turnNumber() >= ctx.cardCounter(ctx.source(), "phoenix"))
                        .resolve(ctx -> {
                            CardInstance phoenix = ctx.source();
                            boolean can = phoenix.zone() == ZoneType.GRAVEYARD && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                                    && ctx.canBeSpecialSummoned(phoenix);
                            BattlePosition pos = can ? ctx.choosePosition(phoenix) : null;
                            ctx.setCardCounter(phoenix, "phoenix", 0);    // seulement la prochaine Standby Phase
                            if (!can || !ctx.specialSummon(phoenix, ctx.controller(), pos)) return;
                            ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                                    .toList().forEach(ctx::destroy);
                        }).build())));

        // Rescue Cat — You can send this card to the GY; Special Summon 2 Level 3 or lower Beast monsters from your Deck, but
        // their effects are negated, also they are destroyed during the End Phase. You can only use this effect of "Rescue Cat"
        // once per turn.
        add(r, SimpleScript.of(14878871L, EffectDefinition.builder("rescue", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> faceUp(ctx.source()) && rescuable(ctx).size() >= 2 && freeZones(ctx) + 1 >= 2)
                .cost(EffectParts.Cost.of(ctx -> faceUp(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source())))
                .resolve(ctx -> {
                    List<CardInstance> options = rescuable(ctx);
                    if (options.size() < 2 || freeZones(ctx) < 2) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", options, 2, 2);
                    List<BattlePosition> pos = chosen.stream().map(ctx::choosePosition).toList();
                    List<int[]> summoned = new ArrayList<>();
                    for (int i = 0; i < 2; i++) {
                        CardInstance c = chosen.get(i);
                        if (!ctx.specialSummon(c, ctx.controller(), pos.get(i))) continue;
                        CardInstance now = ctx.state().card(c.uid);
                        summoned.add(new int[]{now.uid, now.incarnation()});
                        ctx.destroyAtEndPhaseOfTurn(now, ctx.state().turnNumber());
                    }
                    ctx.shuffleDeck(ctx.controller());
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                            (c2, c) -> summoned.stream().anyMatch(s -> s[0] == c.uid && s[1] == c.incarnation()));
                }).build()));

        // Centrifugal Field — When a Fusion Monster(s) is destroyed by a card effect and sent to the Graveyard: Its owner targets
        // 1 Fusion Material Monster in their Graveyard that is listed on that Fusion Monster; that player Special Summons that target.
        // (shortcut: le propriétaire choisit à la résolution, sans ciblage, en Attaque face recto)
        add(r, new SimpleScript(1801154L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("spin", TRIGGER).specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp()
                                && e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && spun(ctx, d.uid()) != null)
                        .resolve(ctx -> {
                            for (DuelEvent e : ctx.recentEvents()) {
                                if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle()) continue;
                                CardInstance fusion = spun(ctx, d.uid());
                                if (fusion == null) continue;
                                int owner = fusion.owner;
                                List<CardInstance> mats = listedMaterials(ctx, fusion);
                                if (mats.isEmpty() || ctx.state().player(owner).freeMonsterZone() < 0) continue;
                                CardInstance m = ctx.select(owner, "ygocraft.select.special_summon", mats, 1, 1).getFirst();
                                ctx.specialSummon(m, owner, BattlePosition.FACE_UP_ATTACK);
                            }
                        }).build())));

        // The Light / Dark / Earth - Hex-Sealed Fusion — substitut (MaterialRules.substitute, d'après le texte) ; Sacrifice des
        // matériels du Terrain, cette carte comprise : Invoque 1 monstre Fusion LIGHT / DARK / EARTH correspondant.
        add(r, hexSealed(15717011L, Attribute.LIGHT));
        add(r, hexSealed(52101615L, Attribute.DARK));
        add(r, hexSealed(88696724L, Attribute.EARTH));
    }

    private static List<CardInstance> graveBeasts(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.BEAST).toList();
    }

    private static List<CardInstance> phoenixes(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : me.hand()) if (c.data.name().equals("Sacred Phoenix of Nephthys") && ctx.canBeSpecialSummoned(c)) out.add(c);
        for (CardInstance c : me.deck()) if (c.data.name().equals("Sacred Phoenix of Nephthys") && ctx.canBeSpecialSummoned(c)) out.add(c);
        return out;
    }

    private static List<CardInstance> rescuable(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().race() == MonsterRace.BEAST && c.data.monster().level() <= 3 && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Monstre Fusion détruit par un effet et envoyé au Cimetière (uid de l'événement), sinon null. */
    private static CardInstance spun(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION ? c : null;
    }

    private static List<CardInstance> listedMaterials(EffectContext ctx, CardInstance fusion) {
        List<Long> named = fusion.data.monster().namedMaterials();
        return ctx.state().player(fusion.owner).graveyard().stream()
                .filter(c -> named.contains(c.data.id()) && ctx.canBeSpecialSummoned(c)).toList();
    }
}
