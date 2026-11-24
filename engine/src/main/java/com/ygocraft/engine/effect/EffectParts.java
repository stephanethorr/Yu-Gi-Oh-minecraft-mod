package com.ygocraft.engine.effect;

import com.ygocraft.engine.state.CardInstance;

import java.util.List;

/**
 * Briques fonctionnelles d'un effet, alignées sur la ponctuation PSCT :
 * <pre>
 *   [Condition] : [Coût] ; [Cible] ; [Résolution]
 *   ^ avant « : »  ^------ avant « ; » ------^  ^ après « ; »
 * </pre>
 */
public final class EffectParts {
    private EffectParts() {}

    /** Condition d'activation / déclencheur (texte avant « : »). */
    @FunctionalInterface
    public interface Condition {
        Condition ALWAYS = ctx -> true;
        boolean test(EffectContext ctx);
        default Condition and(Condition o) { return ctx -> test(ctx) && o.test(ctx); }
    }

    /** Coût payé à l'activation (texte avant « ; »). Un coût n'est jamais « annulé ». */
    public interface Cost {
        Cost NONE = new Cost() {
            public boolean canPay(EffectContext ctx) { return true; }
            public void pay(EffectContext ctx) {}
        };
        boolean canPay(EffectContext ctx);
        void pay(EffectContext ctx);
    }

    /** Filtre de carte (cibles, effets de zone, auras). */
    @FunctionalInterface
    public interface CardFilter {
        boolean test(EffectContext ctx, CardInstance c);
        default CardFilter and(CardFilter o) { return (ctx, c) -> test(ctx, c) && o.test(ctx, c); }
        default CardFilter or(CardFilter o) { return (ctx, c) -> test(ctx, c) || o.test(ctx, c); }
    }

    /** Ciblage (« Target 1 monster… ; »). Les cibles sont choisies à l'activation. */
    public record Targeting(int min, int max, CardFilter filter) {
        public static final Targeting NONE = new Targeting(0, 0, (ctx, c) -> false);

        public static Targeting exactly(int n, CardFilter f) { return new Targeting(n, n, f); }
        public static Targeting upTo(int n, CardFilter f) { return new Targeting(1, n, f); }

        public boolean required() { return max > 0; }

        public List<CardInstance> candidates(EffectContext ctx) {
            return ctx.state().allCards().stream().filter(c -> filter.test(ctx, c)).toList();
        }

        public boolean isSatisfiable(EffectContext ctx) {
            return !required() || candidates(ctx).size() >= min;
        }
    }

    /** Résolution (texte après le dernier « ; »). */
    @FunctionalInterface
    public interface Resolution {
        Resolution NOTHING = ctx -> {};
        void resolve(EffectContext ctx);
    }

    /** Effet continu modifiant ATK/DEF (Magies de Terrain, auras). */
    public record StatAura(CardFilter affected, int atk, int def) {}
}
