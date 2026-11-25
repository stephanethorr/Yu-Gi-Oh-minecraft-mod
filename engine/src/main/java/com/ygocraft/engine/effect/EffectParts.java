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

    /** Restriction continue (tant que la carte source est face recto sur le Terrain). */
    public enum RestrictionKind {
        /** les monstres concernés ne peuvent pas déclarer d'attaque (ex. Swords of Revealing Light) */
        CANNOT_ATTACK,
        /** les monstres concernés passent en position de défense et ne peuvent pas changer de position (ex. Dragon Capture Jar) */
        FORCED_DEFENSE,
        /** capacité (et non interdiction) : le monstre concerné peut attaquer directement même si l'adversaire a des monstres */
        CAN_ATTACK_DIRECTLY
    }

    public record Restriction(RestrictionKind kind, CardFilter affected) {}

    /**
     * Condition de victoire spéciale, vérifiée en permanence pour la carte qui la porte (ex. Exodia en main).
     * {@code ctx.source()} = la carte, {@code ctx.controller()} = son propriétaire (qui gagnerait).
     */
    public interface WinCondition { boolean test(EffectContext ctx); }

    /**
     * Événement qui déclenche un effet de type TRIGGER (« Quand… », « Si… ») : {@code ctx.source()} = la carte qui porte
     * l'effet (là où elle est : Terrain, Cimetière…), {@code e} = un événement qui vient de se produire.
     */
    public interface TriggerWhen { boolean test(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e); }
}
