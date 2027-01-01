package com.ygocraft.engine.effect;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.Resolution;
import com.ygocraft.engine.effect.EffectParts.Restriction;
import com.ygocraft.engine.effect.EffectParts.WinCondition;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;

import java.util.Objects;

/**
 * Définition immuable d'un effet, construite par un {@link CardScript}.
 *
 * @param key                  identifiant unique dans la carte (ex. "activate", "flip")
 * @param speedOverride        {@code null} = vitesse déduite (voir {@link #speedFor(CardData)})
 * @param oncePerTurn          « Once per turn » (OPT souple, par exemplaire)
 * @param hardOncePerTurn      « You can only use this effect of "X" once per turn » (OPT dur, par nom)
 * @param optional             « you can » → le joueur peut refuser un déclencheur
 * @param canMissTiming        « When … , you can » optionnel → peut manquer le timing
 * @param allowedInDamageStep  activable pendant la Damage Step (modifie ATK/DEF, Contre-Piège…)
 * @param specialSummons       effet qui Invoque Spécialement à sa résolution (Royal Oppression peut l'annuler) ; vérifié
 *                             par le fuzz (tout maillon qui Invoque Spécialement doit le déclarer)
 * @param damageThreat         effet qui inflige des dommages (à qui) : Barrel Behind the Door, Trap of Board Eraser ;
 *                             vérifié par le fuzz
 * @param destroysTargets      effet qui détruit ses cibles (Curse of Royal : « l'effet de détruire 1 Magie/Piège »)
 * @param recoveryThreat       effet qui fait gagner des LP (à qui) : sous Bad Reaction to Simochi, il inflige des dommages
 *                             (Barrel Behind the Door, Trap of Board Eraser) ; vérifié par le fuzz
 * @param listener             effet continu qui OBSERVE les événements sans chaîne (cette carte face recto sur le Terrain,
 *                             non annulée) : compteurs de Great Dezard, de Mucus Yolk…
 * @param makesDiscard         effet qui fait défausser (un joueur, à la résolution) : Gravekeeper's Watcher peut l'annuler ;
 *                             vérifié par le fuzz
 * @param monsterThreat        effet qui détruirait un monstre du Terrain (null = jamais) : My Body as a Shield peut l'annuler ;
 *                             vérifié par le fuzz
 * @param destroysSpellTraps   Magie dont l'activation détruirait une Magie / un Piège du Terrain (Mystical Space Typhoon,
 *                             Heavy Storm…), évalué avec ses cibles (null = jamais) : Judgment of Anubis peut l'annuler
 * @param drawsCards           effet qui fait piocher à sa résolution : Muko peut y répondre ; vérifié par le fuzz
 */
public record EffectDefinition(String key, EffectType type, SpellSpeed speedOverride,
                               Condition condition, Cost cost, Targeting targeting,
                               Resolution resolution, StatAura aura, Restriction restriction, WinCondition winCondition,
                               EffectParts.TriggerWhen triggerWhen, boolean activateFromHand, EffectParts.ScalingAura scalingAura,
                               boolean oncePerTurn, boolean hardOncePerTurn, boolean optional,
                               boolean canMissTiming, boolean allowedInDamageStep, EffectParts.SummonProcedure summonProcedure,
                               com.ygocraft.engine.phase.Phase ignitionPhase, EffectParts.AttackCost attackCost,
                               EffectParts.TrapThreat trapThreat, EffectParts.AfterBeingAttacked afterBeingAttacked,
                               EffectParts.AttackTax attackTax, EffectParts.BattleSubstitute battleSubstitute, int handTax,
                               boolean eitherPlayer, boolean specialSummons, EffectParts.DamageThreat damageThreat,
                               boolean destroysTargets, EffectParts.DamageThreat recoveryThreat,
                               EffectParts.EventListener listener, boolean makesDiscard, EffectParts.MonsterThreat monsterThreat,
                               Condition destroysSpellTraps, boolean drawsCards) {

    public EffectDefinition {
        Objects.requireNonNull(key);
        Objects.requireNonNull(type);
    }

    /** Vitesse de sort effective de cet effet sur cette carte. */
    public SpellSpeed speedFor(CardData card) {
        if (speedOverride != null) return speedOverride;
        return switch (type) {
            case CARD_ACTIVATION -> card.activationSpeed();
            case QUICK -> SpellSpeed.TWO;
            case IGNITION, CONTINUOUS -> SpellSpeed.ONE;
            case TRIGGER, FLIP -> card.isMonster() ? SpellSpeed.ONE : SpellSpeed.TWO;
        };
    }

    public static Builder builder(String key, EffectType type) { return new Builder(key, type); }

    /** Le même effet, déclaré comme « effet qui inflige des dommages » à {@code who}. */
    public EffectDefinition withDamageThreat(EffectParts.DamageThreat who) {
        return new EffectDefinition(key, type, speedOverride, condition, cost, targeting, resolution, aura, restriction, winCondition,
                triggerWhen, activateFromHand, scalingAura, oncePerTurn, hardOncePerTurn, optional, canMissTiming, allowedInDamageStep,
                summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked, attackTax, battleSubstitute, handTax,
                eitherPlayer, specialSummons, who, destroysTargets, recoveryThreat, listener, makesDiscard, monsterThreat, destroysSpellTraps, drawsCards);
    }

    /** Le même effet, déclaré comme « effet qui détruit ses cibles ». */
    public EffectDefinition withDestroysTargets() {
        return new EffectDefinition(key, type, speedOverride, condition, cost, targeting, resolution, aura, restriction, winCondition,
                triggerWhen, activateFromHand, scalingAura, oncePerTurn, hardOncePerTurn, optional, canMissTiming, allowedInDamageStep,
                summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked, attackTax, battleSubstitute, handTax,
                eitherPlayer, specialSummons, damageThreat, true, recoveryThreat, listener, makesDiscard, monsterThreat, destroysSpellTraps, drawsCards);
    }

    /** Le même effet, déclaré comme « effet qui fait gagner des LP » à {@code who}. */
    public EffectDefinition withRecoveryThreat(EffectParts.DamageThreat who) {
        return new EffectDefinition(key, type, speedOverride, condition, cost, targeting, resolution, aura, restriction, winCondition,
                triggerWhen, activateFromHand, scalingAura, oncePerTurn, hardOncePerTurn, optional, canMissTiming, allowedInDamageStep,
                summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked, attackTax, battleSubstitute, handTax,
                eitherPlayer, specialSummons, damageThreat, destroysTargets, who, listener, makesDiscard, monsterThreat, destroysSpellTraps, drawsCards);
    }

    /** L'effet de cette Magie activé depuis le Cimetière, une fois, sans payer son coût ; ses déclarations restent (Diamond Dude). */
    public EffectDefinition fromGraveyard() {
        return new EffectDefinition("grave_" + key, EffectType.IGNITION, SpellSpeed.ONE, condition, Cost.free(cost), targeting, resolution, aura, restriction, winCondition,
                triggerWhen, false, scalingAura, true, hardOncePerTurn, optional, canMissTiming, allowedInDamageStep,
                summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked, attackTax, battleSubstitute, handTax,
                eitherPlayer, specialSummons, damageThreat, destroysTargets, recoveryThreat, listener, makesDiscard, monsterThreat, destroysSpellTraps, drawsCards);
    }

    public EffectDefinition withAllowedInDamageStep() {
        return new EffectDefinition(key, type, speedOverride, condition, cost, targeting, resolution, aura, restriction, winCondition,
                triggerWhen, activateFromHand, scalingAura, oncePerTurn, hardOncePerTurn, optional, canMissTiming, true,
                summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked, attackTax, battleSubstitute, handTax,
                eitherPlayer, specialSummons, damageThreat, destroysTargets, recoveryThreat, listener, makesDiscard, monsterThreat, destroysSpellTraps, drawsCards);
    }

    /** Le même effet sous une autre clé (effets empruntés à une autre carte). */
    public EffectDefinition withKey(String k) {
        return new EffectDefinition(k, type, speedOverride, condition, cost, targeting, resolution, aura, restriction, winCondition,
                triggerWhen, activateFromHand, scalingAura, oncePerTurn, hardOncePerTurn, optional, canMissTiming, allowedInDamageStep,
                summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked, attackTax, battleSubstitute, handTax,
                eitherPlayer, specialSummons, damageThreat, destroysTargets, recoveryThreat, listener, makesDiscard, monsterThreat, destroysSpellTraps, drawsCards);
    }

    /** Le même effet, déclaré comme « effet qui fait défausser ». */
    public EffectDefinition withMakesDiscard() {
        return new EffectDefinition(key, type, speedOverride, condition, cost, targeting, resolution, aura, restriction, winCondition,
                triggerWhen, activateFromHand, scalingAura, oncePerTurn, hardOncePerTurn, optional, canMissTiming, allowedInDamageStep,
                summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked, attackTax, battleSubstitute, handTax,
                eitherPlayer, specialSummons, damageThreat, destroysTargets, recoveryThreat, listener, true, monsterThreat, destroysSpellTraps, drawsCards);
    }

    /** Le même effet, déclaré comme « effet qui détruirait un monstre du Terrain » (quand {@code t} est vrai). */
    /** Le même effet, déclaré comme « détruirait une Magie / un Piège du Terrain » (Judgment of Anubis). */
    public EffectDefinition withDestroysSpellTraps(Condition when) {
        return new EffectDefinition(key, type, speedOverride, condition, cost, targeting, resolution, aura, restriction, winCondition,
                triggerWhen, activateFromHand, scalingAura, oncePerTurn, hardOncePerTurn, optional, canMissTiming, allowedInDamageStep,
                summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked, attackTax, battleSubstitute, handTax,
                eitherPlayer, specialSummons, damageThreat, destroysTargets, recoveryThreat, listener, makesDiscard, monsterThreat, when, drawsCards);
    }

    public EffectDefinition withMonsterThreat(EffectParts.MonsterThreat t) {
        return new EffectDefinition(key, type, speedOverride, condition, cost, targeting, resolution, aura, restriction, winCondition,
                triggerWhen, activateFromHand, scalingAura, oncePerTurn, hardOncePerTurn, optional, canMissTiming, allowedInDamageStep,
                summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked, attackTax, battleSubstitute, handTax,
                eitherPlayer, specialSummons, damageThreat, destroysTargets, recoveryThreat, listener, makesDiscard, t, destroysSpellTraps, drawsCards);
    }

    /** Le même effet, déclaré comme « effet qui Invoque Spécialement ». */
    public EffectDefinition withSpecialSummons() {
        return new EffectDefinition(key, type, speedOverride, condition, cost, targeting, resolution, aura, restriction, winCondition,
                triggerWhen, activateFromHand, scalingAura, oncePerTurn, hardOncePerTurn, optional, canMissTiming, allowedInDamageStep,
                summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked, attackTax, battleSubstitute, handTax,
                eitherPlayer, true, damageThreat, destroysTargets, recoveryThreat, listener, makesDiscard, monsterThreat, destroysSpellTraps, drawsCards);
    }

    /** Le même effet, déclaré comme « effet qui fait piocher » (Muko). */
    public EffectDefinition withDrawsCards() {
        return new EffectDefinition(key, type, speedOverride, condition, cost, targeting, resolution, aura, restriction, winCondition,
                triggerWhen, activateFromHand, scalingAura, oncePerTurn, hardOncePerTurn, optional, canMissTiming, allowedInDamageStep,
                summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked, attackTax, battleSubstitute, handTax,
                eitherPlayer, specialSummons, damageThreat, destroysTargets, recoveryThreat, listener, makesDiscard, monsterThreat, destroysSpellTraps, true);
    }

    public static final class Builder {
        private final String key;
        private final EffectType type;
        private SpellSpeed speed;
        private Condition condition = Condition.ALWAYS;
        private Cost cost = Cost.NONE;
        private Targeting targeting = Targeting.NONE;
        private Resolution resolution = Resolution.NOTHING;
        private StatAura aura;
        private Restriction restriction;
        private boolean eitherPlayer, specialSummons;
        /** Effet qui Invoque Spécialement à sa résolution (voir {@link EffectDefinition#specialSummons()}). */
        public Builder specialSummons() { this.specialSummons = true; return this; }
        private EffectParts.DamageThreat damageThreat;
        private boolean destroysTargets;
        private EffectParts.DamageThreat recoveryThreat;
        /** Effet qui fait gagner des LP aux joueurs désignés (voir {@link EffectDefinition#recoveryThreat()}). */
        public Builder recoversLp(EffectParts.DamageThreat who) { this.recoveryThreat = who; return this; }
        /** Effet qui inflige des dommages aux joueurs désignés (voir {@link EffectDefinition#damageThreat()}). */
        public Builder inflictsDamage(EffectParts.DamageThreat who) { this.damageThreat = who; return this; }
        /** Effet qui détruit ses cibles (voir {@link EffectDefinition#destroysTargets()}). */
        public Builder destroysTargets() { this.destroysTargets = true; return this; }
        private WinCondition winCondition;
        private EffectParts.TriggerWhen triggerWhen;
        private boolean fromHand;
        private EffectParts.ScalingAura scalingAura;
        private boolean opt, hopt, optional, missTiming, damageStep;
        private EffectParts.SummonProcedure summonProcedure;
        private com.ygocraft.engine.phase.Phase ignitionPhase;
        private EffectParts.AttackCost attackCost;
        private EffectParts.AttackTax attackTax;
        private EffectParts.BattleSubstitute battleSubstitute;
        private int handTax;

        /** Détruit au combat : une autre carte est détruite à la place (ex. Relinquished et le monstre qu'il équipe). */
        public Builder battleSubstitute(EffectParts.BattleSubstitute s) { this.battleSubstitute = s; return this; }

        /** Carte face recto : chaque joueur paie {@code lp} LP par carte qu'il Invoque, Pose ou active depuis sa main (Chain Energy). */
        public Builder handTax(int lp) { this.handTax = lp; return this; }

        /** Carte continue : tout monstre {@code affected} doit payer pour déclarer une attaque (ex. Toll, Gravekeeper's Servant). */
        public Builder attackTax(EffectParts.CardFilter affected, EffectParts.Condition canPay, java.util.function.Consumer<EffectContext> pay) {
            this.attackTax = new EffectParts.AttackTax(affected, canPay, pay); return this;
        }
        private EffectParts.TrapThreat trapThreat;
        private EffectParts.AfterBeingAttacked afterBeingAttacked;

        /** Cet effet détruirait-il un Piège contrôlé par ce joueur ? (pour Fake Trap) — évalué avec les cibles du maillon. */
        public Builder threatensTraps(EffectParts.TrapThreat t) { this.trapThreat = t; return this; }

        /** Appliqué juste après le calcul des dommages quand CETTE carte a été attaquée (pas de chaîne), même détruite. */
        public Builder afterBeingAttacked(EffectParts.AfterBeingAttacked a) { this.afterBeingAttacked = a; return this; }

        /** Effet d'Ignition activable seulement pendant cette phase de VOTRE tour (ex. Blast Juggler : Standby Phase). */
        public Builder ignitionDuring(com.ygocraft.engine.phase.Phase phase) { this.ignitionPhase = phase; return this; }

        /** Coût à payer pour que CETTE carte déclare une attaque (ex. Dark Elf : 1000 LP), payé à la déclaration. */
        public Builder attackCost(EffectParts.Condition canPay, java.util.function.Consumer<EffectContext> pay) {
            this.attackCost = new EffectParts.AttackCost(canPay, pay, null); return this;
        }

        /** Coût d'attaque avec une carte au choix, lue par {@code pay} dans {@code ctx.target(0)} (Mist Valley Falcon). */
        public Builder attackCost(java.util.function.Function<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> choices,
                                  java.util.function.Consumer<EffectContext> pay, String prompt) {
            this.attackCost = new EffectParts.AttackCost(ctx -> !choices.apply(ctx).isEmpty(), pay, choices, prompt); return this;
        }

        /** « Cannot declare an attack unless you Tribute 1 monster » : un autre monstre au choix, Sacrifié à la déclaration (Insect Queen). */
        public Builder attackTribute() {
            java.util.function.Function<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> others = ctx ->
                    ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m != ctx.source() && ctx.canBeTributed(m)).toList();
            this.attackCost = new EffectParts.AttackCost(ctx -> ctx.tributesAllowed() && !others.apply(ctx).isEmpty(),
                    ctx -> ctx.tribute(ctx.target(0)), others);
            return this;
        }

        /** Comme {@link #attackTribute()}, parmi les monstres du filtre (Hydra Viper : un monstre Aqua). */
        public Builder attackTribute(EffectParts.CardFilter filter) {
            java.util.function.Function<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> others = ctx ->
                    ctx.state().player(ctx.controller()).monsters().stream()
                            .filter(m -> m != ctx.source() && ctx.canBeTributed(m) && filter.test(ctx, m)).toList();
            this.attackCost = new EffectParts.AttackCost(ctx -> ctx.tributesAllowed() && !others.apply(ctx).isEmpty(),
                    ctx -> ctx.tribute(ctx.target(0)), others);
            return this;
        }

        /** « Cannot be Normal Summoned/Set » ; Invocation Spéciale depuis la main par sacrifice si {@code materials} != null. */
        public Builder summonProcedure(java.util.function.BiPredicate<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> materials) {
            this.summonProcedure = new EffectParts.SummonProcedure(materials); return this;
        }

        /**
         * « You can Special Summon this card (from your hand) » si {@code materials} est satisfait (souvent sans matériel,
         * ex. The Fiend Megacyber) : Invocation Spéciale intrinsèque (sans chaîne), le monstre reste Invocable Normalement.
         */
        /** « Cannot be Normal Summoned/Set » ; Invocation Spéciale depuis la main en CHOISISSANT des monstres qui restent (Gradius' Option). */
        public Builder selectingProcedure(java.util.function.BiPredicate<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> materials) {
            this.summonProcedure = EffectParts.SummonProcedure.selecting(materials); return this;
        }

        /** « Must be Special Summoned (from your hand) to your opponent's field by Tributing … » (Lava Golem). */
        public Builder opponentFieldProcedure(java.util.function.BiPredicate<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> materials) {
            this.summonProcedure = EffectParts.SummonProcedure.toOpponentField(materials); return this;
        }

        /** Comme {@link #opponentFieldProcedure}, mais le monstre reste Invocable Normalement (Alien Skull). */
        public Builder opponentFieldSpecialSummon(java.util.function.BiPredicate<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> materials) {
            this.summonProcedure = new EffectParts.SummonProcedure(materials, true, 0, null, false, true); return this;
        }

        /** Procédure des Kaiju, voir {@link EffectParts.SummonProcedure#kaiju}. */
        public Builder kaijuProcedure(EffectParts.Condition own) {
            this.summonProcedure = EffectParts.SummonProcedure.kaiju(own); return this;
        }

        /** Sans matériel : « Special Summon this card (from your hand) when … ». */
        public Builder handSpecialSummon(EffectParts.Condition when) { return handSpecialSummon(new EffectParts.NoMaterials(when)); }

        public Builder handSpecialSummon(java.util.function.BiPredicate<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> materials) {
            this.summonProcedure = new EffectParts.SummonProcedure(materials, true); return this;
        }

        /** « Cannot be Normal Summoned/Set. Must be Special Summoned by banishing N … from your GY » (sans chaîne). */
        /** « …by banishing 1 X and 1 Y from your GY » : un monstre par filtre. */
        public Builder banishingEachProcedure(EffectParts.CardFilter... filters) {
            this.summonProcedure = EffectParts.SummonProcedure.banishingEach(filters); return this;
        }
        /** « …by sending 1 X and 1 Y to the GY » (Terrain ou main) : une carte par filtre ; N cartes pareilles : N fois le filtre. */
        public Builder discardingProcedure(EffectParts.CardFilter... filters) {
            this.summonProcedure = EffectParts.SummonProcedure.discardingEach(filters); return this;
        }
        public Builder sendingContactProcedure(java.util.function.BiPredicate<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> materials) {
            this.summonProcedure = new EffectParts.SummonProcedure(materials, false, 0, null, false, false, java.util.List.of(), false, true, false);
            return this;
        }
        public Builder sendingEachProcedure(EffectParts.CardFilter... filters) {
            this.summonProcedure = EffectParts.SummonProcedure.sendingEach(filters); return this;
        }
        /** Comme {@link #sendingEachProcedure}, mais le monstre reste Invocable Normalement (Hardened Armed Dragon). */
        public Builder alsoSendingProcedure(EffectParts.CardFilter... filters) {
            var p = EffectParts.SummonProcedure.sendingEach(filters);
            this.summonProcedure = new EffectParts.SummonProcedure(p.materials(), true, p.banishCount(), p.banishFilter(), false, false,
                    p.banishEach(), false, true, false);
            return this;
        }
        /** Comme {@link #handSpecialSummon} sans matériel, mais toujours en Attaque face recto (Ancient Gear). */
        public Builder handSpecialSummonInAttack(EffectParts.Condition condition) {
            this.summonProcedure = new EffectParts.SummonProcedure(new EffectParts.NoMaterials(condition), true, 0, null, false, false,
                    java.util.List.of(), false, false, true);
            return this;
        }
        /** Comme {@link #handSpecialSummon} sans matériel, en payant {@code lp} LP (Andro Sphinx). */
        public Builder handSpecialSummonPaying(int lp, EffectParts.Condition condition) {
            this.summonProcedure = EffectParts.SummonProcedure.payingLp(lp, condition); return this;
        }
        public Builder banishingAtLeastProcedure(int min, EffectParts.CardFilter filter) {
            this.summonProcedure = EffectParts.SummonProcedure.banishingAtLeast(min, filter); return this;
        }
        /** « You can Special Summon this card (from your hand) by banishing … » : reste Invocable Normalement. */
        public Builder alsoBanishingProcedure(int count, EffectParts.CardFilter filter) {
            var p = EffectParts.SummonProcedure.banishing(count, filter);
            this.summonProcedure = new EffectParts.SummonProcedure(p.materials(), true, count, filter, false); return this;
        }
        /** Comme {@link #banishingEachProcedure}, mais le monstre reste Invocable Normalement. */
        public Builder alsoBanishingEachProcedure(EffectParts.CardFilter... filters) {
            var p = EffectParts.SummonProcedure.banishingEach(filters);
            this.summonProcedure = new EffectParts.SummonProcedure(p.materials(), true, p.banishCount(), p.banishFilter(), false, false,
                    p.banishEach(), false, false, false);
            return this;
        }
        public Builder banishingProcedure(int count, EffectParts.CardFilter filter) {
            this.summonProcedure = EffectParts.SummonProcedure.banishing(count, filter); return this;
        }

        /** « You can Special Summon this card by … » : la procédure déjà déclarée laisse l'Invocation Normale (Dark Grepher). */
        public Builder alsoNormalSummonable() {
            var p = summonProcedure;
            this.summonProcedure = new EffectParts.SummonProcedure(p.materials(), true, p.banishCount(), p.banishFilter(), p.selectsMaterials(),
                    p.toOpponentField(), p.banishEach(), p.banishMore(), p.sends(), p.attackOnly(), p.lpCost());
            return this;
        }

        /** Procédure d'Invocation déjà construite (Card Breaker, Machina Fortress). */
        public Builder procedure(EffectParts.SummonProcedure p) { this.summonProcedure = p; return this; }

        /** « Cannot be Normal Summoned/Set », Invocable seulement par un effet (ex. Harpie Lady Sisters). */
        public Builder cannotNormalSummon() { this.summonProcedure = EffectParts.SummonProcedure.NONE; return this; }

        private Builder(String key, EffectType type) { this.key = key; this.type = type; }

        public Builder speed(SpellSpeed s) { this.speed = s; return this; }
        public Builder condition(Condition c) { this.condition = c; return this; }
        public Builder cost(Cost c) { this.cost = c; return this; }
        public Builder target(Targeting t) { this.targeting = t; return this; }
        public Builder resolve(Resolution r) { this.resolution = r; return this; }
        public Builder aura(StatAura a) { this.aura = a; return this; }
        public Builder restriction(EffectParts.RestrictionKind k, EffectParts.CardFilter affected) { this.restriction = new Restriction(k, affected); return this; }
        public Builder winCondition(WinCondition w) { this.winCondition = w; return this; }
        /** Pour un effet TRIGGER : l'événement qui le déclenche. */
        public Builder when(EffectParts.TriggerWhen w) { this.triggerWhen = w; return this; }
        /** Effet de monstre activé depuis la main (« Vous pouvez défausser cette carte ; … »). */
        public Builder fromHand() { this.fromHand = true; return this; }
        /** ATK et DEF modifiées selon CHAQUE monstre affecté (« lose ATK and DEF equal to their own Level x 300 »). */
        public Builder perCardAura(java.util.function.ToIntBiFunction<EffectContext, com.ygocraft.engine.state.CardInstance> delta) {
            this.scalingAura = new EffectParts.ScalingAura((ctx, c) -> true, ctx -> 0, ctx -> 0, false, delta);
            return this;
        }

        public Builder scalingAura(EffectParts.CardFilter affected, java.util.function.ToIntFunction<EffectContext> atk,
                                   java.util.function.ToIntFunction<EffectContext> def) {
            this.scalingAura = new EffectParts.ScalingAura(affected, atk, def, false);
            return this;
        }
        /** « The original ATK/DEF of this card is … » (continu, cette carte seulement) ; {@code null} = stat imprimée (EDOPro : SET_BASE_ATTACK). */
        public Builder originalStats(java.util.function.ToIntFunction<EffectContext> atk, java.util.function.ToIntFunction<EffectContext> def) {
            this.scalingAura = new EffectParts.ScalingAura((ctx, c) -> c == ctx.source(), atk, def, true);   // jamais ajoutée comme bonus
            return this;
        }
        /** « While this card is equipped to a monster, that monster's original ATK/DEF becomes … » (Inzektor Giga-Mantis). */
        public Builder equippedOriginalStats(java.util.function.ToIntFunction<EffectContext> atk, java.util.function.ToIntFunction<EffectContext> def) {
            this.scalingAura = new EffectParts.ScalingAura((ctx, c) -> ctx.equippedMonster(ctx.source()) == c, atk, def, true);
            return this;
        }
        /** « The turn player can … » : utilisable aussi par l'adversaire du contrôleur (Fusion Gate). */
        public Builder eitherPlayer() { this.eitherPlayer = true; return this; }
        public Builder oncePerTurn() { this.opt = true; return this; }
        public Builder hardOncePerTurn() { this.hopt = true; return this; }
        public Builder optional() { this.optional = true; return this; }
        public Builder canMissTiming() { this.missTiming = true; return this; }
        public Builder allowedInDamageStep() { this.damageStep = true; return this; }
        private EffectParts.EventListener listener;
        /** Observe chaque événement sans chaîne tant que la carte est face recto sur le Terrain (effet CONTINUOUS). */
        public Builder onEvent(EffectParts.EventListener l) { this.listener = l; return this; }
        private boolean makesDiscard;
        /** Effet qui fait défausser à sa résolution (voir {@link EffectDefinition#makesDiscard()}). */
        public Builder makesDiscard() { this.makesDiscard = true; return this; }
        private EffectParts.MonsterThreat monsterThreat;
        /** Effet qui détruirait un monstre du Terrain (voir {@link EffectDefinition#monsterThreat()}) : s'il y en a un. */
        public Builder threatensMonsters() { return threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER); }
        public Builder threatensMonsters(EffectParts.MonsterThreat t) { this.monsterThreat = t; return this; }
        private Condition destroysSpellTraps;
        /** Magie qui détruirait une Magie / un Piège du Terrain, si {@code c} (voir {@link EffectDefinition#destroysSpellTraps()}). */
        public Builder destroysSpellTraps(Condition c) { this.destroysSpellTraps = c; return this; }
        private boolean drawsCards;
        /** Effet qui fait piocher à sa résolution (voir {@link EffectDefinition#drawsCards()}). */
        public Builder drawsCards() { this.drawsCards = true; return this; }

        public EffectDefinition build() {
            return new EffectDefinition(key, type, speed, condition, cost, targeting, resolution, aura, restriction, winCondition,
                    triggerWhen, fromHand, scalingAura,
                    opt, hopt, optional, missTiming, damageStep, summonProcedure, ignitionPhase, attackCost, trapThreat, afterBeingAttacked,
                    attackTax, battleSubstitute, handTax, eitherPlayer, specialSummons, damageThreat, destroysTargets, recoveryThreat, listener, makesDiscard,
                    monsterThreat, destroysSpellTraps, drawsCards);
        }
    }
}
