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

        /** Ce coût Sacrifie une carte (impayable sous Mask of Restrict). */
        default boolean tributes() { return false; }

        /** Coût sans choix qui bannit une carte : impayable si le joueur ne peut pas bannir (Chaos Hunter, Imperial Iron Wall). */
        static Cost banishing(Cost inner) {
            return guarded(inner, new Guard() {
                public boolean canPay(EffectContext ctx) { return ctx.canBanish(); }
                public CostChoice choice(EffectContext ctx) { return inner.choice(ctx); }
            });
        }

        /**
         * Coût « envoyez … au Cimetière » : une carte qui serait bannie à la place (Macro Cosmos, Dimensional Fissure) ou un Jeton
         * ne peut pas le payer (EDOPro {@code IsAbleToGraveAsCost}). Avec un choix, les candidats sont filtrés (les Matériels Xyz
         * se détachent toujours) ; sans choix, c'est la source qui est envoyée.
         */
        static Cost sending(Cost inner) {
            return sending(inner, ctx -> inner.choice(ctx) == null ? java.util.List.of(ctx.source()) : java.util.List.of());
        }

        /** {@link #sending(Cost)} : {@code sent} donne les cartes que le paiement envoie sans les faire choisir. */
        static Cost sending(Cost inner, java.util.function.Function<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> sent) {
            java.util.function.BiPredicate<EffectContext, com.ygocraft.engine.state.CardInstance> ok = (ctx, c) ->
                    c.zone() == com.ygocraft.engine.state.ZoneType.OVERLAY || !c.isToken() && ctx.canReachGraveyard(c);
            return guarded(inner, new Guard() {
                public boolean canPay(EffectContext ctx) {
                    CostChoice choice = inner.choice(ctx);
                    if (!sent.apply(ctx).stream().allMatch(c -> c != null && ok.test(ctx, c))) return false;
                    return choice == null || choice.candidates().stream().filter(c -> ok.test(ctx, c)).count() >= choice.min();
                }
                public CostChoice choice(EffectContext ctx) {
                    CostChoice choice = inner.choice(ctx);
                    if (choice == null) return null;
                    var cards = choice.candidates().stream().filter(c -> ok.test(ctx, c)).toList();
                    return new CostChoice(choice.promptKey(), cards, choice.min(), Math.min(choice.max(), cards.size()));
                }
            });
        }

        /** Coût « envoyez les {@code count} cartes du dessus du Deck au Cimetière » : voir {@link EffectContext#canSendDeckToGraveyard}. */
        static Cost milling(int count, Cost inner) {
            return guarded(inner, new Guard() {
                public boolean canPay(EffectContext ctx) { return ctx.canSendDeckToGraveyard(count); }
                public CostChoice choice(EffectContext ctx) { return inner.choice(ctx); }
            });
        }

        private static Cost guarded(Cost inner, Guard guard) {
            return new Cost() {
                public boolean canPay(EffectContext ctx) { return inner.canPay(ctx) && guard.canPay(ctx); }
                public void pay(EffectContext ctx) { inner.pay(ctx); }
                public boolean tributes() { return inner.tributes(); }
                public CostChoice choice(EffectContext ctx) { return guard.choice(ctx); }
                public boolean chosenAllowed(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) { return inner.chosenAllowed(ctx, chosen); }
                public void pay(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) { inner.pay(ctx, chosen); }
                public Declaration declaration(EffectContext ctx) { return inner.declaration(ctx); }
                public java.util.List<Declaration> declarations(EffectContext ctx) { return inner.declarations(ctx); }
                public boolean keepsCostValue() { return inner.keepsCostValue(); }
            };
        }

        /** Coût sans choix qui Sacrifie une carte (« Tribute this card ») : impayable si la carte ne peut pas être Sacrifiée. */
        static Cost tributing(Cost inner) {
            return new Cost() {
                public boolean canPay(EffectContext ctx) { return inner.canPay(ctx) && ctx.canBeTributed(ctx.source()); }
                public void pay(EffectContext ctx) { inner.pay(ctx); }
                public boolean tributes() { return true; }
            };
        }

        /** Coût avec un choix (« Sacrifiez 1 monstre », « Défaussez 1 carte ») : demandé AVANT toute modification du duel. */
        default CostChoice choice(EffectContext ctx) { return null; }

        /** Règle sur l'ensemble choisi pour un coût avec {@link #choice} (« Tribute 1 each of … ») ; refusé sinon. */
        default boolean chosenAllowed(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) { return true; }
        /** Paiement avec les cartes choisies (pour un coût avec {@link #choice}). */
        default void pay(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) { pay(ctx); }

        /** Déclaration demandée à l'activation, après le choix du coût (null = aucune). Voir {@link #declaring}. */
        default Declaration declaration(EffectContext ctx) { return null; }

        /** La valeur de coût posée par {@link #pay} remplace l'index de la déclaration à la résolution (Gravekeeper's Oracle). */
        default boolean keepsCostValue() { return false; }

        /** Toutes les déclarations, dans l'ordre (plusieurs {@link #declaring} imbriqués : Abyssal Designator). */
        default java.util.List<Declaration> declarations(EffectContext ctx) {
            Declaration d = declaration(ctx);
            return d == null ? java.util.List.of() : java.util.List.of(d);
        }

        /**
         * « …, then declare 1 Type / 1 card name ; … » : le joueur déclare à l'activation (l'adversaire le voit avant de
         * répondre) ; la résolution lit l'index choisi avec {@link EffectContext#costValue}.
         */
        static Cost declaring(String promptKey, java.util.function.Function<EffectContext, java.util.List<String>> options) {
            return declaring(of(Condition.ALWAYS, ctx -> { }), promptKey, options);   // déclaration seule, rien à payer
        }

        /** Déclaration dont {@code encode} traduit l'index choisi en la valeur lue à la résolution. */
        static Cost declaringEncoded(String promptKey, java.util.function.Function<EffectContext, java.util.List<String>> options,
                                     java.util.function.ToIntBiFunction<EffectContext, Integer> encode) {
            Cost plain = declaring(promptKey, options);
            return new Cost() {
                public boolean canPay(EffectContext ctx) { return true; }
                public void pay(EffectContext ctx) { ctx.setCostValue(encode.applyAsInt(ctx, ctx.costValue())); }
                public Declaration declaration(EffectContext ctx) { return plain.declaration(ctx); }
                public boolean keepsCostValue() { return true; }
            };
        }

        static Cost declaring(Cost inner, String promptKey, java.util.function.Function<EffectContext, java.util.List<String>> options) {
            return new Cost() {
                public boolean canPay(EffectContext ctx) { return inner.canPay(ctx); }
                public void pay(EffectContext ctx) { inner.pay(ctx); }
                public boolean tributes() { return inner.tributes(); }
                public CostChoice choice(EffectContext ctx) { return inner.choice(ctx); }
                public void pay(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) { inner.pay(ctx, chosen); }
                public Declaration declaration(EffectContext ctx) { return new Declaration(promptKey, options.apply(ctx)); }
                public java.util.List<Declaration> declarations(EffectContext ctx) {
                    java.util.List<Declaration> all = new java.util.ArrayList<>(inner.declarations(ctx));
                    all.add(declaration(ctx));
                    return all;
                }
            };
        }

        /** Rien à payer, mais les mêmes déclarations que {@code inner} (Magie utilisée sans payer son coût : Diamond Dude). */
        static Cost free(Cost inner) {
            return new Cost() {
                public boolean canPay(EffectContext ctx) { return true; }
                public void pay(EffectContext ctx) {}
                public java.util.List<Declaration> declarations(EffectContext ctx) { return inner.declarations(ctx); }
            };
        }

        /**
         * Coût « choisir N cartes parmi … puis payer avec elles ». {@code payWith} peut appeler
         * {@link EffectContext#setCostValue} (ex. ATK du monstre sacrifié pour Catapult Turtle).
         */
        static Cost choose(String promptKey,
                           java.util.function.Function<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> candidates,
                           int count,
                           java.util.function.BiConsumer<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> payWith) {
            boolean discarding = promptKey.equals("ygocraft.select.discard_cost");
            boolean banishing = promptKey.startsWith("ygocraft.select.banish");     // par convention, les coûts qui bannissent
            boolean tributing = promptKey.startsWith("ygocraft.select.tribute");   // par convention, tous les choix de Sacrifice
            boolean sending = promptKey.equals("ygocraft.select.send_cost");     // « envoyer au Cimetière » : pas si la carte serait bannie
            java.util.function.Function<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> cards = sending
                    ? ctx -> candidates.apply(ctx).stream().filter(ctx::canReachGraveyard).toList() : !tributing
                    ? !banishing ? candidates : ctx -> ctx.canBanish() ? candidates.apply(ctx)
                            : candidates.apply(ctx).stream().filter(com.ygocraft.engine.state.CardInstance::isToken).toList()
                    : ctx -> tributable(ctx, candidates, count);
            return new Cost() {
                public boolean canPay(EffectContext ctx) {
                    if (discarding && ctx.activationCostsWaived()) return true;   // Guiding Ariadne : rien à défausser
                    if (discarding && ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS)) return false;   // Goblin of Greed
                    return cards.apply(ctx).size() >= count;
                }
                public boolean chosenAllowed(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) {
                    var lent = tributing ? ctx.borrowedTribute() : null;
                    return lent == null || chosen.contains(lent) || !cards.apply(ctx).contains(lent);
                }
                public void pay(EffectContext ctx) {
                    if (!(discarding && ctx.activationCostsWaived())) throw new IllegalStateException("choice cost paid without a choice");
                }
                public boolean tributes() { return tributing; }
                public CostChoice choice(EffectContext ctx) {
                    return discarding && ctx.activationCostsWaived() ? null : new CostChoice(promptKey, cards.apply(ctx), count, count);
                }
                public void pay(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) { payWith.accept(ctx, chosen); }
            };
        }

        /** Sacrifices possibles pour un coût ; Soul Exchange : le monstre adverse compte comme le vôtre et passe avant les autres. */
        private static java.util.List<com.ygocraft.engine.state.CardInstance> tributable(EffectContext ctx,
                java.util.function.Function<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> candidates, int count) {
            var lent = ctx.borrowedTribute();
            var all = new java.util.ArrayList<>(ctx.countingBorrowedTribute(() -> candidates.apply(ctx)).stream().filter(ctx::canBeTributed).toList());
            if (lent == null || !all.remove(lent)) return all;
            if (count == 1) return java.util.List.of(lent);
            all.addFirst(lent);
            return all;
        }

        /** Comme {@link #choose}, avec une règle sur l'ensemble choisi (Elemental Burst) ; {@code canPay} : un ensemble valide existe. */
        static Cost chooseSet(String promptKey,
                              java.util.function.Function<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> candidates,
                              int count, Condition canPay,
                              java.util.function.BiPredicate<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> rule,
                              java.util.function.BiConsumer<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> payWith) {
            Cost inner = choose(promptKey, candidates, count, payWith);
            return new Cost() {
                public boolean canPay(EffectContext ctx) { return inner.canPay(ctx) && canPay.test(ctx); }
                public void pay(EffectContext ctx) { inner.pay(ctx); }
                public boolean tributes() { return inner.tributes(); }
                public CostChoice choice(EffectContext ctx) { return inner.choice(ctx); }
                public boolean chosenAllowed(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) { return inner.chosenAllowed(ctx, chosen) && rule.test(ctx, chosen); }
                public void pay(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) { inner.pay(ctx, chosen); }
            };
        }
        /** Comme {@link #choose}, mais le nombre dépend de l'état (Dark Catapulter : autant que de compteurs) ; impayable à 0. */
        static Cost chooseCount(String promptKey,
                                java.util.function.Function<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> candidates,
                                java.util.function.ToIntFunction<EffectContext> count,
                                java.util.function.BiConsumer<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> payWith) {
            return new Cost() {
                Cost now(EffectContext ctx) { return choose(promptKey, candidates, count.applyAsInt(ctx), payWith); }
                public boolean canPay(EffectContext ctx) { return count.applyAsInt(ctx) > 0 && now(ctx).canPay(ctx); }
                public void pay(EffectContext ctx) { now(ctx).pay(ctx); }
                public CostChoice choice(EffectContext ctx) { return now(ctx).choice(ctx); }
                public void pay(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) { payWith.accept(ctx, chosen); }
            };
        }

        /** Comme {@link #choose}, avec un nombre de cartes variable ; {@code max} est limité aux cartes disponibles. */
        static Cost chooseUpTo(String promptKey,
                               java.util.function.Function<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> candidates,
                               int max, java.util.function.BiConsumer<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> payWith) {
            return chooseUpTo(promptKey, candidates, (java.util.function.ToIntFunction<EffectContext>) ctx -> max, payWith);
        }

        /** Idem, avec un maximum calculé au moment de payer (Red Ogre : pas plus de cartes que de cibles possibles). */
        static Cost chooseUpTo(String promptKey,
                               java.util.function.Function<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> candidates,
                               java.util.function.ToIntFunction<EffectContext> max,
                               java.util.function.BiConsumer<EffectContext, java.util.List<com.ygocraft.engine.state.CardInstance>> payWith) {
            Cost one = choose(promptKey, candidates, 1, payWith);
            return new Cost() {
                public boolean canPay(EffectContext ctx) { return one.canPay(ctx); }
                public void pay(EffectContext ctx) { one.pay(ctx); }
                public boolean tributes() { return one.tributes(); }
                public CostChoice choice(EffectContext ctx) {
                    var cards = one.choice(ctx).candidates();
                    return new CostChoice(promptKey, cards, 1, Math.min(max.applyAsInt(ctx), cards.size()));
                }
                public void pay(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) { payWith.accept(ctx, chosen); }
            };
        }

        /** Coût simple (sans choix). */
        static Cost of(Condition canPay, java.util.function.Consumer<EffectContext> pay) {
            return new Cost() {
                public boolean canPay(EffectContext ctx) { return canPay.test(ctx); }
                public void pay(EffectContext ctx) { pay.accept(ctx); }
            };
        }

        /** « Tribute this card » (monstre face recto sur le Terrain, Sacrifiable), à réutiliser au lieu d'une aide privée. */
        /** « Detach {@code n} Xyz Material(s) from this card » : le joueur choisit lesquels. */
        static Cost detach(int n) {
            Cost base = choose("ygocraft.select.detach", Cost::detachable, n, (ctx, chosen) -> {
                chosen.stream().map(c -> lender(ctx, c)).filter(java.util.Objects::nonNull).findFirst()
                        .ifPresent(f -> ctx.setCardCounter(f, LENT_TURN, ctx.state().turnNumber()));
                chosen.forEach(c -> {
                    if (c.zone() == com.ygocraft.engine.state.ZoneType.OVERLAY) ctx.detachMaterial(c);
                    else if (c.zone() == com.ygocraft.engine.state.ZoneType.HAND) {                  // Xyz Override
                        overrides(ctx).findFirst().ifPresent(o -> ctx.setCardCounter(o, OVERRIDE_TURN + ctx.controller(), ctx.state().turnNumber()));
                        ctx.banishFaceDown(c);
                    } else ctx.sendToGraveyard(c);
                });
            });
            return new Cost() {
                public boolean canPay(EffectContext ctx) {
                    var all = detachable(ctx);
                    long own = all.stream().filter(c -> lender(ctx, c) == null && c.zone() != com.ygocraft.engine.state.ZoneType.HAND).count();
                    return own + (all.stream().anyMatch(c -> lender(ctx, c) != null) ? 1 : 0)
                            + (all.stream().anyMatch(c -> c.zone() == com.ygocraft.engine.state.ZoneType.HAND) ? 1 : 0) >= n;
                }
                public boolean chosenAllowed(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) {
                    return chosen.stream().filter(c -> lender(ctx, c) != null).count() <= 1       // Freezadon : 1 seul Matériel remplacé
                            && chosen.stream().filter(c -> c.zone() == com.ygocraft.engine.state.ZoneType.HAND).count() <= 1;   // Xyz Override : idem
                }
                public void pay(EffectContext ctx) { base.pay(ctx); }
                public CostChoice choice(EffectContext ctx) {
                    CostChoice c = base.choice(ctx);          // Xyz Override : la question le dit quand la main est proposée
                    return c.candidates().stream().anyMatch(x -> x.zone() == com.ygocraft.engine.state.ZoneType.HAND)
                            ? new CostChoice("ygocraft.select.detach_or_hand", c.candidates(), c.min(), c.max()) : c;
                }
                public void pay(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) { base.pay(ctx, chosen); }
            };
        }

        /** Compteur d'un Number 19: Freezadon : tour où il a déjà prêté un Matériel. */
        String LENT_TURN = "freezadon_turn";

        /** Compteur d'Xyz Override (+ n° du joueur) : tour où ce joueur a déjà payé avec une carte de sa main. */
        String OVERRIDE_TURN = "xyz_override_turn";

        /** Les Xyz Override face recto et non annulés. */
        private static java.util.stream.Stream<com.ygocraft.engine.state.CardInstance> overrides(EffectContext ctx) {
            return java.util.stream.IntStream.range(0, 2).mapToObj(p -> ctx.state().player(p).fieldZone())
                    .filter(f -> f != null && f.isFaceUp() && f.data.text().contains("banish 1 card from their hand face-down instead of detaching")
                            && !ctx.effectsNegated(f));
        }

        /** Le Freezadon dont {@code unit} est un Matériel prêté à la source (un autre Xyz), sinon null. */
        private static com.ygocraft.engine.state.CardInstance lender(EffectContext ctx, com.ygocraft.engine.state.CardInstance unit) {
            var xyz = ctx.source();
            return ctx.state().allCards().stream().filter(f -> f != xyz && f.overlayUnits().contains(unit) && lends(ctx, f)).findFirst().orElse(null);
        }

        private static boolean lends(EffectContext ctx, com.ygocraft.engine.state.CardInstance f) {
            return f.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && f.isFaceUp() && f.controller() == ctx.source().controller()
                    && f.data.text().contains("you can detach 1 Xyz Material from this card instead of 1 of those Xyz Materials")
                    && !ctx.effectsNegated(f) && ctx.cardCounter(f, LENT_TURN) != ctx.state().turnNumber();
        }

        /** {@link #detach} puis (avant le détachement) un autre paiement. */
        static Cost detachAnd(int n, Condition canPay, java.util.function.Consumer<EffectContext> also) {
            Cost inner = detach(n);
            return new Cost() {
                public boolean canPay(EffectContext ctx) { return inner.canPay(ctx) && canPay.test(ctx); }
                public boolean chosenAllowed(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) {
                    return inner.chosenAllowed(ctx, chosen);
                }
                public void pay(EffectContext ctx) { inner.pay(ctx); }
                public CostChoice choice(EffectContext ctx) { return inner.choice(ctx); }
                public void pay(EffectContext ctx, java.util.List<com.ygocraft.engine.state.CardInstance> chosen) {
                    also.accept(ctx);
                    inner.pay(ctx, chosen);
                }
            };
        }

        /** Matériels de la source, plus les Équipements qui comptent comme tels (« detach this card as 1 of the Xyz Materials » : Xyz Unit). */
        private static java.util.List<com.ygocraft.engine.state.CardInstance> detachable(EffectContext ctx) {
            var xyz = ctx.source();
            if (xyz.zone() != com.ygocraft.engine.state.ZoneType.MONSTER_ZONE) return java.util.List.of();
            var all = new java.util.ArrayList<>(xyz.overlayUnits());
            ctx.state().allCards().stream().filter(c -> Integer.valueOf(xyz.uid).equals(c.equippedToUid()) && c.isFaceUp() && c.controller() == xyz.controller()
                    && c.data.text().contains("as 1 of the Xyz Materials") && !ctx.effectsNegated(c)).forEach(all::add);
            if (xyz.data.monster().isXyz())                                                 // Number 19: Freezadon
                ctx.state().allCards().stream().filter(f -> f != xyz && lends(ctx, f)).forEach(f -> all.addAll(f.overlayUnits()));
            if (xyz.data.monster().isXyz() && overrides(ctx).findAny().isPresent()
                    && overrides(ctx).noneMatch(o -> ctx.cardCounter(o, OVERRIDE_TURN + xyz.controller()) == ctx.state().turnNumber()))
                all.addAll(ctx.state().player(xyz.controller()).hand());                     // Xyz Override : remplace 1 Matériel
            return all;
        }

        static Cost tributeSelf() {
            return tributing(of(ctx -> ctx.source().zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && ctx.source().isFaceUp(),
                    ctx -> ctx.tribute(ctx.source())));
        }

        /** « You can Tribute this card from your hand or face-up from your side of the field » (Zefrasaber). */
        static Cost tributeSelfFromHandOrField() {
            return tributing(of(ctx -> (ctx.source().zone() == com.ygocraft.engine.state.ZoneType.HAND
                    || ctx.source().zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                    && ctx.canBeTributed(ctx.source()), ctx -> ctx.tribute(ctx.source())));
        }

        /** « Pay N Life Points » (on peut payer jusqu’à 0 : règle officielle, comme EDOPro), à réutiliser au lieu d'un payLp privé par extension. */
        static Cost payLp(int amount) {
            return of(ctx -> ctx.activationCostsWaived() || ctx.state().player(ctx.controller()).lifePoints() >= amount, ctx -> ctx.payLifePoints(amount));
        }
    }

    private interface Guard {
        boolean canPay(EffectContext ctx);
        CostChoice choice(EffectContext ctx);
    }

    public record CostChoice(String promptKey, java.util.List<com.ygocraft.engine.state.CardInstance> candidates, int min, int max) {}

    /** Déclaration à l'activation : une option parmi {@code optionKeys} (clés de traduction ou « card:ID »). */
    public record Declaration(String promptKey, java.util.List<String> optionKeys) {}

    /** Voir {@link Targeting#eachPlayer}. */
    public record PerPlayer(java.util.function.BiFunction<EffectContext, Integer, java.util.List<com.ygocraft.engine.state.CardInstance>> choices,
                            int min) implements CardFilter {
        @Override public boolean test(EffectContext ctx, com.ygocraft.engine.state.CardInstance c) {
            return choices.apply(ctx, 0).contains(c) || choices.apply(ctx, 1).contains(c);
        }
    }

    /** Filtre de carte (cibles, effets de zone, auras). */
    @FunctionalInterface
    public interface CardFilter {
        /** Aucune condition sur la carte (ex. « bannissez des monstres de votre Cimetière » sans autre précision). */
        CardFilter ANY = (ctx, c) -> true;

        boolean test(EffectContext ctx, CardInstance c);
        default CardFilter and(CardFilter o) { return (ctx, c) -> test(ctx, c) && o.test(ctx, c); }
        default CardFilter or(CardFilter o) { return (ctx, c) -> test(ctx, c) || o.test(ctx, c); }
    }

    /** Ciblage (« Target 1 monster… ; »). Les cibles sont choisies à l'activation. */
    public record Targeting(int min, int max, CardFilter filter, java.util.function.BiPredicate<EffectContext, List<CardInstance>> setRule,
                            boolean afterCost, java.util.function.Function<EffectContext, Targeting> source,
                            boolean costCard) {
        public static final Targeting NONE = new Targeting(0, 0, (ctx, c) -> false);

        public Targeting(int min, int max, CardFilter filter, java.util.function.BiPredicate<EffectContext, List<CardInstance>> setRule,
                         boolean afterCost, java.util.function.Function<EffectContext, Targeting> source) {
            this(min, max, filter, setRule, afterCost, source, false);
        }

        public Targeting(int min, int max, CardFilter filter) { this(min, max, filter, null, false, null); }
        public Targeting(int min, int max, CardFilter filter, java.util.function.BiPredicate<EffectContext, List<CardInstance>> setRule) {
            this(min, max, filter, setRule, false, null);
        }

        /** Règle sur l'ensemble des cibles (ex. Two-Pronged Attack : 2 à vous + 1 adverse). */
        public Targeting withSetRule(java.util.function.BiPredicate<EffectContext, List<CardInstance>> rule) {
            return new Targeting(min, max, filter, rule, afterCost, source, costCard);
        }

        /**
         * Cibles choisies APRÈS le paiement du coût (EDOPro : le coût passe avant {@code SelectTarget}) : une carte envoyée
         * par le coût peut être ciblée (Spell Reproduction). L'activation n'est possible que s'il y a déjà assez de cibles.
         */
        public Targeting chosenAfterCost() { return new Targeting(min, max, filter, setRule, true, source, costCard); }

        /** Mêmes cibles qu'un autre effet, connu seulement à l'activation (Serial Spell) ; choisies après le coût. */
        public static Targeting copying(java.util.function.Function<EffectContext, Targeting> source) {
            return new Targeting(0, 0, NONE.filter, null, true, source);
        }

        /** La carte désignée par le coût ({@code costValue} = uid) compte aussi comme cible, ajoutée en dernier (Spellbook of the Master). */
        public Targeting alsoTargetingCostCard() { return new Targeting(min, max, filter, setRule, afterCost, source, true); }

        /** Le ciblage à appliquer maintenant : celui-ci, ou celui de l'effet copié. */
        public Targeting now(EffectContext ctx) { return source == null ? this : source.apply(ctx); }

        public boolean setAllowed(EffectContext ctx, List<CardInstance> chosen) { return setRule == null || setRule.test(ctx, chosen); }

        /**
         * « Each player targets 1 … » : chacun choisit la sienne à l'activation (après le coût), le joueur du tour d'abord ; un
         * joueur sans candidate est sauté (exiger les deux = à mettre dans la condition). Cibles lues à la résolution.
         */
        public static Targeting eachPlayer(java.util.function.BiFunction<EffectContext, Integer, List<CardInstance>> choices) {
            return new Targeting(0, 0, new PerPlayer(choices, 1), null, true, null);
        }

        /** « Your opponent can target 1 … » : l'adversaire choisit 0 ou 1 cible à l'activation (Dynatherium). */
        public static Targeting opponentMayTarget(java.util.function.Function<EffectContext, List<CardInstance>> choices) {
            return new Targeting(0, 0, new PerPlayer((ctx, p) -> p == ctx.controller() ? List.of() : choices.apply(ctx), 0), null, true, null);
        }

        public static Targeting exactly(int n, CardFilter f) { return new Targeting(n, n, f); }
        public static Targeting upTo(int n, CardFilter f) { return new Targeting(1, n, f); }
        /** « Target 1 X and 1 Y » (Fusion Recovery, Wroughtweiler, Bubble Shuffle) : 2 cibles, une par filtre. */
        public static Targeting oneEach(CardFilter a, CardFilter b) {
            return exactly(2, a.or(b)).withSetRule((ctx, s) -> s.size() == 2
                    && (a.test(ctx, s.get(0)) && b.test(ctx, s.get(1)) || a.test(ctx, s.get(1)) && b.test(ctx, s.get(0))));
        }

        public boolean required() { return max > 0; }

        public List<CardInstance> candidates(EffectContext ctx) {
            return ctx.state().allCards().stream().filter(c -> filter.test(ctx, c) && ctx.canBeTargeted(c)).toList();
        }

        public boolean isSatisfiable(EffectContext ctx) {
            if (source != null) return now(ctx).isSatisfiable(ctx);
            if (!required()) return true;
            List<CardInstance> cands = candidates(ctx);
            if (cands.size() < min) return false;
            if (setRule == null) return true;
            for (int size = min; size <= Math.min(max, cands.size()); size++)     // Dark Catapulter : exactement N cibles, N > min
                if (someSetAllowed(ctx, cands, size, 0, new java.util.ArrayList<>())) return true;
            return false;
        }

        /** Existe-t-il un ensemble de {@code size} cibles qui respecte la règle d'ensemble (Dark Cat : 1 à vous + 2 adverses) ? */
        private boolean someSetAllowed(EffectContext ctx, List<CardInstance> cands, int size, int from, List<CardInstance> chosen) {
            if (chosen.size() == size) return setAllowed(ctx, chosen);
            for (int i = from; i < cands.size(); i++) {
                chosen.add(cands.get(i));
                boolean ok = someSetAllowed(ctx, cands, size, i + 1, chosen);
                chosen.removeLast();
                if (ok) return true;
            }
            return false;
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

    /** Aura dont le montant dépend de l'état du duel (ex. +500 par « Lava Battleguard » contrôlé). */
    public record ScalingAura(CardFilter affected, java.util.function.ToIntFunction<EffectContext> atk,
                              java.util.function.ToIntFunction<EffectContext> def, boolean original,
                              java.util.function.ToIntBiFunction<EffectContext, com.ygocraft.engine.state.CardInstance> each) {
        public ScalingAura(CardFilter affected, java.util.function.ToIntFunction<EffectContext> atk,
                           java.util.function.ToIntFunction<EffectContext> def, boolean original) {
            this(affected, atk, def, original, null);
        }
    }

    /** Restriction continue (tant que la carte source est face recto sur le Terrain). */
    public enum RestrictionKind {
        /** « draw 2 cards instead of 1 for your normal draw » (Guarded Treasure) ; filtre non utilisé */
        NORMAL_DRAW_TWO,
        /** « A Synchro or Xyz Summon … using this card as a Material cannot be negated, also your opponent cannot activate … » (Eachtar) ; filtre : le monstre Invoqué */
        MATERIAL_PROTECTS_SUMMON,
        /** Carte face recto : annule à la résolution le 1er effet dont la source passe son filtre, puis part au Cimetière (Abyss-scale). */
        NEGATES_RESOLVING_THEN_SENT,
        /**
         * Échelle Dinomist : « Once, while this card is in your Pendulum Zone, you can negate an activated card effect that
         * targets another card you control, then destroy this card » (filtre : la cible protégée).
         */
        OPTIONAL_NEGATES_TARGETING_THEN_DESTROYED,
        /** Échelle : « If another card you control would be destroyed by battle or an opponent's card effect, you can destroy this card instead ». */
        SCALE_SAVES_FIELD_FROM_OPPONENT,
        /** L'activation et les effets (sur le Terrain) des cartes concernées ne peuvent pas être annulés (Majespecter Supercell). */
        ACTIVATIONS_AND_EFFECTS_CANNOT_BE_NEGATED,
        /** les monstres concernés ne peuvent pas être Invoqués par Flip (Photon Sanctuary) */
        NO_FLIP_SUMMON,
        /** la source ne peut pas être choisie comme cible d'attaque par les attaquants concernés (Geomancer of the Ice Barrier) */
        CANNOT_BE_ATTACKED_BY,
        /** le joueur contrôlant les cartes concernées n'active qu'une carte Magie/Piège par tour (Medium of the Ice Barrier) */
        ONE_SPELL_TRAP_ACTIVATION_PER_TURN,
        /** les monstres concernés ne peuvent pas être Invoqués Spécialement (Statues-Barrières : filtre sur le monstre Invoqué) */
        SPECIAL_SUMMON_BLOCKED,
        /** l'adversaire du contrôleur de la source ne peut pas Invoquer Spécialement les monstres concernés (Vanity's Ruler) */
        OPPONENT_SPECIAL_SUMMON_BLOCKED,
        /** aucun joueur ne peut Invoquer Spécialement depuis la main ou le Cimetière par un effet de Magie / Piège (Anoyatyllis) ; filtre non utilisé */
        NO_HAND_GRAVE_SUMMON_BY_SPELL_TRAP,
        /** seulement via restrictThisTurn : 1 Invocation Fusion Machine peut bannir main / Terrain / Cimetière (Cybernetic Fusion Support) */
        CYBERNETIC_FUSION_SUPPORT,
        /** l'adversaire du contrôleur de la source ne peut pas Invoquer Normalement (Pose permise) ; filtre testé sur la source (Rhongomyniad) */
        OPPONENT_CANNOT_NORMAL_SUMMON,
        /** une carte Monstre concernée qui devrait revenir du Terrain en main est bannie à la place (Degenerate Circuit) */
        BANISH_INSTEAD_OF_HAND,
        /** un monstre concerné qui devrait revenir du Terrain en main par un effet de carte est mélangé dans le Deck (Dizzying Winds) */
        SHUFFLED_INSTEAD_OF_HAND,
        /** les monstres à Compteur A, sauf « Alien Mars », ont leurs effets annulés */
        NEGATE_A_COUNTER_MONSTERS,
        /** tant que l'adversaire a un monstre face recto, l'attaquant concerné ne peut attaquer que celui de plus haute ATK */
        ONLY_ATTACKS_HIGHEST_ATK,
        /** les monstres concernés ne peuvent pas déclarer d'attaque (ex. Swords of Revealing Light) */
        CANNOT_ATTACK,
        /** les monstres concernés passent en position de défense et ne peuvent pas changer de position (ex. Dragon Capture Jar) */
        FORCED_DEFENSE,
        /** capacité (et non interdiction) : le monstre concerné peut attaquer directement même si l'adversaire a des monstres */
        CAN_ATTACK_DIRECTLY,
        /** si un monstre adverse attaque, il doit attaquer un des monstres concernés (ex. Ring of Magnetism) */
        MUST_BE_ATTACKED,
        /**
         * monstre Toon : peut attaquer directement, sauf si l'adversaire contrôle un monstre Toon face recto — il doit
         * alors attaquer un monstre Toon
         */
        TOON,
        /** « It is treated as a Toon monster » (Comic Hand) : le monstre concerné compte comme un monstre Toon, sans les règles d'attaque des anciens Toons */
        TREATED_AS_TOON,
        /** « If you can Pendulum Summon Level 7, you can Pendulum Summon this face-up card in your Extra Deck » ; filtre non utilisé */
        PENDULUM_SUMMONS_AS_LEVEL_7,
        /** les monstres concernés ne peuvent pas changer de position (par le joueur ; les effets le peuvent) */
        CANNOT_CHANGE_POSITION,
        /** toute carte concernée qui irait au Cimetière est bannie à la place (ex. Banisher of the Light) */
        BANISH_INSTEAD,
        /** … y compris un Monstre Pendule en Zone Pendule, qui irait sinon dans l'Extra Deck (Amorphage Goliath) */
        BANISH_SCALES_INSTEAD,
        /** « si cette carte face recto devait quitter le Terrain, bannissez-la à la place » (cette carte, où qu'elle aille ; jamais annulé) */
        BANISHED_WHEN_IT_LEAVES,
        /** la procédure d'Invocation depuis la main mélange tous les monstres de votre Cimetière dans le Deck (Exodius) */
        PROCEDURE_SHUFFLES_GRAVEYARD_MONSTERS,
        /** la main des joueurs dont une carte passe le filtre est révélée (Ceremonial Bell : les deux, Respect Play, The Eye of Truth) */
        HANDS_REVEALED,
        /** capacité : le monstre concerné inflige des dommages perçants quand il attaque un monstre en Défense */
        PIERCING,
        /** capacité : le monstre concerné peut attaquer deux fois pendant chaque Battle Phase (ex. Hayabusa Knight) */
        SECOND_ATTACK,
        /** le monstre concerné a 1 attaque de plus par Carte d'Équipement face recto qui l'équipe (Armed Samurai - Ben Kei) */
        EXTRA_ATTACK_PER_EQUIP,
        /** le monstre concerné n'est pas affecté par les effets de Magie (ex. Deepsea Warrior avec Umi) */
        UNAFFECTED_BY_SPELLS,
        /**
         * le monstre concerné n'est pas affecté par les effets des Magies contrôlées par l'adversaire de son contrôleur
         * (ex. monstre équipé de Metallizing Parasite - Lunatite) ; ses propres Magies l'affectent normalement
         */
        UNAFFECTED_BY_OPPONENT_SPELLS,
        /** insensibles à tous les effets (Magie, Piège, monstre) des cartes de l'adversaire de leur contrôleur (Stellarknight Alpha) */
        UNAFFECTED_BY_OPPONENT_CARDS,
        /** le monstre concerné n'est pas affecté par les effets des monstres de l'adversaire de son contrôleur (Lone Wolf) */
        UNAFFECTED_BY_OPPONENT_MONSTER_EFFECTS, /** « unaffected by other monster effects » (Evilswarm Thanatos). */ UNAFFECTED_BY_OTHER_MONSTER_EFFECTS,
        /** « No Summon of a [filtre] monster can be negated » (Spell Wall), flottante */
        SUMMONS_CANNOT_BE_NEGATED,
        /** « When a [filtre] monster is Summoned, your opponent cannot activate cards or effects » (Spell Wall), flottante */
        OPPONENT_CANNOT_ANSWER_SUMMON,
        /** « Special Summon this card (from your hand) by removing 4 Ice Counters from anywhere on the field » */
        PROCEDURE_REMOVES_4_ICE_COUNTERS,
        /** à la fin de chaque Damage Step, le monstre qui a combattu un monstre concerné est détruit, sans chaîne (Kaminote Blow) */
        DESTROYS_BATTLE_OPPONENTS,
        /** le monstre concerné ne peut pas être choisi comme cible d'une attaque (seul : l'attaque directe reste possible) */
        CANNOT_BE_ATTACKED,
        /** les cartes concernées ne peuvent pas être CIBLÉES par des effets (un effet qui ne cible pas les touche quand même) */
        CANNOT_BE_TARGETED,
        /** … ne peuvent pas être ciblées par les effets de l'adversaire de leur contrôleur */
        CANNOT_BE_TARGETED_BY_OPPONENT,
        /** … ne peuvent pas être DÉTRUITES par des effets (les envoyer au Cimetière, sacrifier ou bannir reste possible) */
        CANNOT_BE_DESTROYED_BY_EFFECT,
        /** … ne peuvent pas être DÉTRUITES au combat (les dommages de combat sont quand même infligés) */
        CANNOT_BE_DESTROYED_BY_BATTLE,
        /** … ne sont pas détruites au combat une fois par tour (Gyroid) */
        ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE,
        /** … une seule fois par tour, au combat OU par un effet de carte (Clock Resonator) */
        ONCE_PER_TURN_INDESTRUCTIBLE,
        /** son contrôleur peut activer des Pièges de sa main quand le monstre concerné (face recto) est la cible d'une attaque adverse, dans la chaîne qui y répond (Jetroid) */
        TRAPS_FROM_HAND_WHEN_ATTACKED,
        /** les cartes concernées (monstres en main ou sur le Terrain) gagnent 1 Niveau (Synchro Boost) */
        /** « This card's Level is increased by the total Levels of … you control » : filtre = les monstres additionnés (Mecha Phantom Beast). */
        LEVEL_PLUS_LEVELS_OF,
        LEVEL_PLUS_ONE,
        /** « This card's Level becomes 7 » tant que la condition tient (Harpie Channeler). */
        LEVEL_BECOMES_SEVEN,
        /** « become Level 1 » (Void Imagination) */
        LEVEL_BECOMES_ONE,
        /** les cartes concernées (monstres en main ou sur le Terrain) perdent 1 Niveau, minimum 1 (A Legendary Ocean) */
        LEVEL_MINUS_ONE,
        /** les deux Decks sont retournés : la carte du dessus est visible et on pioche par l'autre bout (Convulsion of Nature) ; filtre non utilisé */
        DECKS_TURNED_OVER,
        /** son contrôleur peut faire relancer ses propres lancers de pièce, une fois par tour (Second Coin Toss) ; filtre non utilisé */
        MAY_REDO_COIN_TOSSES,
        /** … ne peuvent pas être détruites par un effet qui les CIBLE (Heart of Clear Water) ; un effet qui ne cible pas les détruit */
        CANNOT_BE_DESTROYED_BY_TARGETING_EFFECT,
        /** … ne peuvent pas être détruites par un effet de Magie/Piège qui NE les cible PAS (Different Dimension Dragon) */
        CANNOT_BE_DESTROYED_BY_UNTARGETED_SPELL_TRAP,
        /** … ne peuvent pas être détruites par un effet de Magie ou de Piège, ciblé ou non (Exodia Necross) */
        CANNOT_BE_DESTROYED_BY_SPELL_TRAP,
        /** … ne peuvent pas être détruites par un effet de carte contrôlée par l'adversaire de leur contrôleur (Pandemonium Watchbear) */
        CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT,
        /** Archfiends : le contrôleur lance un dé quand un effet adverse cible la carte ; sur le résultat 3 l'effet est annulé et sa carte détruite */
        DICE_NEGATES_3,
        /** That Six : à chaque dé lancé, le contrôleur peut changer le résultat ; filtre non utilisé */
        DIE_RESULT_MAY_BE_CHANGED,
        /** … sur 2 ou 5 (Infernalqueen, Terrorking) */
        DICE_NEGATES_2_5,
        /** … sur 1, 3 ou 6 (Darkbishop, Skull Archfiend of Lightning) */
        DICE_NEGATES_1_3_6,
        /** aucun joueur ne peut activer d'effet en défaussant de sa main (Goblin of Greed) ; filtre non utilisé */
        NO_DISCARD_COSTS,
        /** Le contrôleur ne paie ni LP ni défausse pour ACTIVER les cartes désignées (Guiding Ariadne : ses Contre-Pièges). */
        ACTIVATION_COSTS_WAIVED,
        /** l'ATK des monstres concernés est divisée par 2, une fois par carte source (Mirror Wall) */
        HALVE_ATK,
        /** les monstres ne peuvent être ni Posés ni retournés face verso (Light of Intervention) ; filtre non utilisé */
        NO_FACE_DOWN_MONSTERS,
        /** hors du Terrain, les cartes concernées et leurs effets ne peuvent pas être utilisés (Prohibition) */
        PROHIBITED,
        /** les monstres face recto concernés ont le Type déclaré par la carte source (DNA Surgery, voir declareType) */
        BECOMES_DECLARED_TYPE,
        /** les monstres concernés ne peuvent pas attaquer directement (Zombyra the Dark) */
        CANNOT_ATTACK_DIRECTLY,
        /** l'activation et l'effet de la carte elle-même ne peuvent pas être annulés (Spiritualism) ; filtre non utilisé */
        CANNOT_BE_NEGATED,
        /** la carte source est détruite dès que son filtre (testé sur elle-même) devient faux (Tornado Wall, Mask of Dispel) */
        DESTROYED_UNLESS,
        /** … est envoyée au Cimetière, sans être détruite (Destiny Board et ses messages) */
        SENT_TO_GRAVEYARD_UNLESS,
        /** ne peut être ni activée ni Posée : seul un effet la place sur le Terrain (Spirit Message) ; filtre non utilisé */
        PLACED_ONLY_BY_EFFECT,
        /** les attaquants concernés n'infligent pas de dommages de combat à l'adversaire de leur contrôleur (Tornado Wall) */
        NO_BATTLE_DAMAGE_FROM,
        /** les monstres face recto concernés ont l'Attribut déclaré par la carte source (Scroll of Bewitchment) */
        BECOMES_DECLARED_ATTRIBUTE,
        /** les monstres face recto concernés ont aussi les Attributs VENT, EAU, FEU et TERRE (Elemental Mistress Doriado) */
        ALSO_BASIC_ATTRIBUTES,
        /** cette carte FACE VERSO ciblée seule par l'activation d'une Magie : activation annulée, carte retournée en Défense face recto (Mid Shield Gardna) */
        FACE_DOWN_NEGATES_TARGETING_SPELL,
        /** le contrôleur de la carte ne peut Invoquer aucun monstre, sauf les Jetons qu'elle crée (Jam Breeding Machine) */
        CONTROLLER_CANNOT_SUMMON,
        /** le contrôleur ne peut pas Invoquer Normalement ; Pose, Flip et Spéciale restent (Guardian Dreadscythe) ; filtre non utilisé */
        CONTROLLER_CANNOT_NORMAL_SUMMON,
        /** une carte concernée qui devrait revenir du Terrain en main par l'effet d'une carte acceptée est bannie (Nopenguin) */
        BANISHED_INSTEAD_OF_HAND_BY,
        /** aucune Invocation Spéciale (Jowgen the Spiritualist) ; filtre non utilisé */
        NO_SPECIAL_SUMMONS,
        /** aucune Invocation du tout, la Pose reste possible (The Last Warrior) ; filtre non utilisé */
        NO_SUMMONS,
        /** l'adversaire du contrôleur ne peut bannir de cartes d'aucun Cimetière (Kycoo) ; filtre non utilisé */
        OPPONENT_CANNOT_BANISH_FROM_GRAVEYARD,
        /** l'adversaire du contrôleur ne peut bannir aucune carte (Chaos Hunter) ; filtre non utilisé */
        OPPONENT_CANNOT_BANISH,
        /** posé sur UN effet (pas la carte) : ni carte ni effet ne peut être activé en réponse à son maillon (Laevateinn, Odin's Eye) */
        NO_RESPONSE_TO_THIS_EFFECT,
        /** posé sur UN effet : l'ADVERSAIRE de son contrôleur ne peut rien activer en réponse à son maillon (Fairy Knight Ingunar) */
        OPPONENT_CANNOT_RESPOND_TO_THIS_EFFECT,
        /** l'adversaire ne peut activer ni carte ni effet en réponse à l'activation d'un effet d'un monstre concerné (Zektarrow) */
        OPPONENT_CANNOT_RESPOND_TO_EFFECTS,
        /** pas de limite de main (Infinite Cards) ; filtre non utilisé */
        NO_HAND_LIMIT,
        /** Necrovalley : les effets ne peuvent ni cibler, ni déplacer, ni bannir une carte du Cimetière (règle globale). */
        NECROVALLEY,
        /** aucun joueur ne peut Sacrifier (Mask of Restrict) ; filtre non utilisé */
        NO_TRIBUTES,
        /** Royal Decree : les effets des autres Pièges sont annulés ; filtre non utilisé */
        NEGATE_OTHER_TRAPS,
        /** Anti-Spell Fragrance : les Magies se Posent d'abord et ne s'activent qu'à partir de votre tour suivant ; filtre non utilisé */
        SPELLS_MUST_BE_SET,
        /** Piège : effets des monstres FLIP annulés et non activables (Royal Command) ; filtre non utilisé */
        NEGATE_FLIP_MONSTERS,
        /**
         * Skill Drain : les effets des monstres face recto sur le Terrain sont annulés tant qu'ils y restent face recto ;
         * ils peuvent quand même être activés (l'effet est annulé à la résolution si le monstre y est encore).
         */
        NEGATE_MONSTER_EFFECTS,
        /** Piège : effets des Cartes d'Équipement annulés (The Emperor's Holiday) ; filtre non utilisé */
        NEGATE_EQUIPS,
        /** les Pièges ne peuvent pas être activés et leurs effets sur le Terrain sont annulés (Jinzo) ; filtre non utilisé */
        NEGATE_TRAPS,
        /** les dommages de combat que subit l'attaquant d'un monstre concerné qu'il attaque sont doublés (Stone Statue of the Aztecs) */
        DOUBLE_DAMAGE_IN_MONSTER_BATTLES, DOUBLE_DAMAGE_WHEN_ATTACKED,
        /** les dommages de combat qu'inflige le monstre concerné par une attaque directe sont doublés (Piranha Army) */
        DOUBLE_DIRECT_ATTACK_DAMAGE,
        /** les effets des Magies sur le Terrain sont annulés (Imperial Order) ; filtre non utilisé */
        NEGATE_SPELLS,
        /** les Magies ne peuvent pas être activées et leurs effets sur le Terrain sont annulés (Spell Canceller) ; filtre non utilisé */
        NO_SPELLS,
        /** « Spell/Trap Cards, and their effects, cannot be activated » (Anti-Magic Arrows) : les deux joueurs ; par restrictThisTurn, filtre testé sur la carte qui active */
        NO_SPELL_TRAP_ACTIVATIONS,
        /** son contrôleur ne subit aucun dommage de combat des combats où se trouve le monstre concerné (Amazoness Fighter) */
        NO_BATTLE_DAMAGE_IN_ITS_BATTLES,
        /** aucun joueur ne subit de dommages de combat des combats où se trouve le monstre concerné (Dragon Shield) */
        NO_BATTLE_DAMAGE_EITHER_PLAYER_IN_ITS_BATTLES,
        /** tant que la carte est dans VOTRE Cimetière : aucun dommage d'effet infligé par les cartes filtrées (Sargasso Lighthouse) */
        NO_EFFECT_DAMAGE_FROM_WHILE_IN_GRAVEYARD,
        /** les dommages de combat que subirait son contrôleur dans les combats du monstre concerné vont à l'adversaire (Amazoness Swords Woman) */
        REFLECT_BATTLE_DAMAGE,
        /** les dommages de combat que subit son contrôleur dans les combats du monstre concerné sont AUSSI infligés à l'adversaire */
        SHARED_BATTLE_DAMAGE,
        /** « Both players take any battle damage involving this card » : tout dommage d'un combat du monstre concerné va aux DEUX joueurs. */
        BOTH_TAKE_BATTLE_DAMAGE,
        /** carte face recto : à la résolution d'un effet adverse, 2 pièces ; 2 Face = effet annulé, 1 fois par tour et par joueur (Ms. Judge). */
        COIN_NEGATES_OPPONENT_EFFECT,
        /** l'effet d'un monstre qui cible seulement le monstre concerné est annulé (Chaos Command Magician) */
        NEGATE_TARGETING_MONSTER_EFFECTS,
        /** « negate » : tout effet de monstre qui a ciblé une carte concernée (à l'activation) est annulé à sa résolution (Skill Prisoner) */
        NEGATE_MONSTER_EFFECTS_THAT_TARGETED,
        /** pendant le tour de son adversaire, l'ATK d'origine du monstre qui combat le monstre concerné vaut 200 pendant le Damage Step (Cat's Ear Tribe) */
        BATTLER_ORIGINAL_ATK_200,
        /**
         * les monstres concernés ne peuvent pas être choisis comme cible d'une attaque (A Feint Plan) ; contrairement à
         * {@link #CANNOT_BE_ATTACKED}, ils empêchent quand même l'attaque directe
         */
        CANNOT_BE_ATTACK_TARGET,
        /** tout gain de LP de l'ADVERSAIRE du contrôleur devient des dommages du même montant (Bad Reaction to Simochi) ; filtre non utilisé */
        REVERSE_RECOVERY,
        /** aucun joueur ne peut conduire sa Battle Phase tant que le filtre (évalué avec la carte source) est vrai (D.D. Borderline) */
        NO_BATTLE_PHASE,
        /** les deux joueurs sautent leur Main Phase 2 (Terminal World) ; filtre non utilisé */
        NO_MAIN_PHASE_2,
        /** chaque joueur a au plus 5 cartes (monstres + Magies/Pièges) sur le Terrain (Spatial Collapse) */
        MAX_FIVE_CARDS_ON_FIELD,
        /** règle de la carte elle-même : elle ne peut pas être Invoquée Spécialement (monstres Spirit) */
        CANNOT_BE_SPECIAL_SUMMONED,
        /**
         * règle de la carte elle-même : Invocation Normale, Flip ou Spéciale seulement si le filtre est vrai pour elle (avec
         * le joueur qui l'Invoque comme contrôleur) ; la Pose reste permise (Guardians, référence EDOPro)
         */
        SUMMON_REQUIRES,
        /** règle de la carte elle-même : comme SUMMON_REQUIRES mais seulement pour l'Invocation Normale ou Flip (Terrorking Archfiend) */
        NORMAL_OR_FLIP_SUMMON_REQUIRES,
        /** règle de la carte elle-même : tant qu'elle est face recto sur le Terrain, son contrôle ne peut pas changer (Blindly Loyal Goblin) */
        CONTROL_LOCKED,
        /** chaque joueur paie 1000 LP pour Invoquer (Normalement ou Spécialement) depuis sa main un monstre concerné (Queen of Thorns) */
        HAND_SUMMON_COSTS_1000,
        /** règle de la carte elle-même : elle ne peut pas être Invoquée Spécialement depuis le Cimetière (Dark Ruler Ha Des) */
        CANNOT_BE_SPECIAL_SUMMONED_FROM_GRAVEYARD,
        /** règle de la carte : pas d'Invocation Spéciale depuis le Cimetière le tour où elle y est envoyée (Disk Commander) */
        NOT_REVIVED_THE_TURN_SENT,
        /** règle de la carte : son Invocation par bannissement prend des cartes de tout type du Cimetière, pas des monstres (Spell Striker) */
        PROCEDURE_BANISHES_ANY_CARD,
        /** règle de la carte elle-même : Invoquée Spécialement depuis le Cimetière, il faut Sacrifier 1 Dragon (Tyrant Dragon) */
        SPECIAL_SUMMON_FROM_GRAVEYARD_TRIBUTES_DRAGON,
        /** règle de la carte elle-même : pas d'Invocation (ni de Pose) Normale si son joueur contrôle un monstre (Cave Dragon) */
        NORMAL_SUMMON_ONLY_WITHOUT_MONSTERS,
        /** les monstres Spirit ne retournent pas en main à l'End Phase (Spiritual Energy Settle Machine) ; filtre non utilisé */
        SPIRITS_STAY,
        /** les effets des monstres détruits au combat PAR un monstre concerné sont annulés (Dark Ruler Ha Des) */
        NEGATE_BATTLE_VICTIMS,
        /** … seulement ceux des monstres FLIP (Twin-Headed Wolf) */
        NEGATE_FLIP_BATTLE_VICTIMS,
        /** les monstres détruits au combat par un monstre concerné sont bannis (Lesser Fiend) */
        BANISH_BATTLE_VICTIMS,
        /** l'effet d'une Magie qui cible une carte concernée est annulé et la Magie détruite (Freed, Frontier Wiseman) */
        NEGATE_TARGETING_SPELLS,
        /** l'effet d'un Piège qui cible une carte concernée est annulé et le Piège détruit (Tyrant Dragon) */
        NEGATE_TARGETING_TRAPS,
        /** … d'une Magie ou d'un Piège de l'adversaire du contrôleur de la carte ciblée (Gora Turtle of Illusion) */
        NEGATE_TARGETING_OPPONENT_SPELL_TRAPS,
        /** l'effet d'une Magie qui cible une carte concernée est annulé SANS détruire la Magie ; chaque carte qui protège reçoit
         *  +1 au compteur « spell_negated » (« Once » : Rare Metalmorph) ; la Magie = {@code ctx.resolvingLink()} (Silent Swordsman LV3) */
        NEGATE_TARGETING_SPELLS_KEEP,
        /** un monstre concerné qui a attaqué passe en défense à la fin du Damage Step (Spear Dragon) */
        DEFENSE_AFTER_ATTACKING,
        /** le contrôleur choisit les cibles des attaques de son adversaire (Patrician of Darkness) ; filtre non utilisé */
        CHOOSES_OPPONENTS_ATTACK_TARGETS,
        /** un monstre concerné peut attaquer chaque monstre adverse une fois (Asura Priest) */
        ATTACKS_ALL_MONSTERS,
        /** … chaque monstre LUMIÈRE face recto adverse une fois (Ally of Justice Thousand Arms) */
        ATTACKS_ALL_LIGHT_MONSTERS,
        /** peut attaquer tous les monstres Invoqués Spécialement adverses, une fois chacun (Performapal Kaleidoscorp) */
        ATTACKS_ALL_SPECIAL_SUMMONED,
        /** la 1re destruction, chaque tour, d'une carte de votre zone Pendule par un effet adverse est empêchée (Timegazer Magician) */
        PENDULUM_ZONE_SHIELD,
        /** « Negate all card effects in your opponent's Pendulum Zones » (Vector Pendulum) ; filtre non utilisé, lu en Zone Pendule */
        NEGATE_OPPONENT_PENDULUM_ZONES,
        /** une fois par tour, réduire à 0 les dommages de combat d'une attaque avec un Pendule à vous : question sans chaîne (Odd-Eyes Pendulum Dragon) */
        MAY_ZERO_PENDULUM_BATTLE_DAMAGE,
        /** les dommages de combat infligés par un monstre concerné sont divisés par 2 (Susa Soldier) */
        HALVE_BATTLE_DAMAGE_DEALT,
        /** règle de la carte elle-même : son activation et son effet ne sont pas affectés par Necrovalley (Rite of Spirit) */
        UNAFFECTED_BY_NECROVALLEY,
        /**
         * Narrow Pass : un joueur ne peut plus Invoquer Normalement les monstres concernés (filtre testé sur le monstre à
         * Invoquer, encore dans la main) ; la Pose reste possible
         */
        NO_NORMAL_SUMMON,
        /** le Terrain est traité comme « Umi » tant qu'aucune Magie de Terrain n'est face recto (Maiden of the Aqua) ; filtre non utilisé */
        FIELD_TREATED_AS_UMI,
        /** règle de la carte elle-même : elle peut être Invoquée par Sacrifice en Sacrifiant 3 monstres (Moisture Creature) */
        MAY_TRIBUTE_THREE,
        /** règle de la carte elle-même : un monstre à 2 Sacrifices peut être Invoqué / Posé Normalement avec 1 seul (Behemoth) */
        MAY_TRIBUTE_ONE,
        /** Invocation Normale (pas la Pose) avec 1 seul Sacrifice s'il est accepté par le filtre (Cosmic Horror Gangi'el) */
        MAY_TRIBUTE_ONE_IF,
        /** règle propre : ce monstre peut être Invoqué / Posé Normalement sans Sacrifice ; compteur « no_tribute » = 1 (Fusilier Dragon) */
        MAY_SUMMON_WITHOUT_TRIBUTES,
        /** règle de la carte elle-même : « Must be Special Summoned by … » — seulement par sa procédure, jamais ressuscitée (Fushioh Richie) */
        SPECIAL_SUMMONED_ONLY_PROPERLY,
        /** règle de la carte : Invocable Spécialement seulement par les cartes qui passent le filtre (White Dragon Ninja : « Ninjitsu Art ») */
        SPECIAL_SUMMONED_ONLY_BY,
        /** le monstre concerné ne peut attaquer que des monstres en Défense face verso (Reverse Buster) */
        ONLY_ATTACKS_FACE_DOWN,
        /** règle de la carte : elle ne peut attaquer que les monstres que le filtre accepte (Galaxy Dragon : les Dragons) */
        ONLY_ATTACKS_MATCHING,
        /** règle de l'Équipement : « cannot be equipped by other ways » que sa propre activation (Train Connection) ; filtre non utilisé */
        EQUIPPED_ONLY_BY_ITSELF,
        /** la DEF des monstres concernés est divisée par 2, arrondie au supérieur (The Wicked Dreadroot) */
        HALVE_DEF,
        /** les monstres concernés perdent autant de DEF que leur DEF d'origine (Night Dragolich) */
        LOSES_ORIGINAL_DEF,
        /** les monstres concernés ne sont pas détruits par les cartes Magie, les Pièges restant sans limite (Evil HERO Infernal Sniper) */
        CANNOT_BE_DESTROYED_BY_SPELLS,
        /** … ne sont pas détruits par les effets de Piège (Jade Knight) */
        CANNOT_BE_DESTROYED_BY_TRAPS,
        /** les dommages de combat infligés par un monstre concerné sont traités comme des dommages d'effet (Gravekeeper's Vassal) */
        BATTLE_DAMAGE_IS_EFFECT_DAMAGE,
        /** règle de la carte elle-même : détruite après la résolution d'un effet qui la cible face recto (Spirit Reaper) */
        DESTROYED_AFTER_TARGETED,
        /** règle de la carte elle-même : son contrôleur ne peut contrôler qu'un seul exemplaire face recto (Gravekeeper's Chief) */
        UNIQUE_FACE_UP,
        /** le Cimetière du contrôleur de la carte n'est pas affecté par Necrovalley (Gravekeeper's Chief) ; filtre non utilisé */
        OWN_GRAVEYARD_UNAFFECTED_BY_NECROVALLEY,
        /** règle de la carte elle-même : pas d'Invocation (ni de Pose) Normale le tour où on l'Invoque Spécialement (Lava Golem) */
        NO_NORMAL_SUMMON_THE_TURN_SUMMONED,
        /** les monstres concernés (main ou Terrain, face recto) perdent 2 Niveaux, minimum 1 (Demotion) */
        LEVEL_MINUS_TWO,
        /**
         * les monstres concernés (Terrain, Cimetière, bannis face recto) ne peuvent pas être ciblés par les effets de
         * l'ADVERSAIRE DU CONTRÔLEUR DE LA CARTE SOURCE, quel que soit leur propre contrôleur (Metalsilver Armor)
         */
        CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT,
        /**
         * à la fin du Damage Step, un monstre de l'adversaire du contrôleur qui a attaqué un monstre concerné en Défense
         * dont la DEF est supérieure à son ATK est détruit, sans chaîne (Continuous Destruction Punch)
         */
        DESTROYS_WEAKER_ATTACKERS,
        /**
         * si le contrôleur de la carte a au moins 1 monstre, son adversaire ne peut pas placer de monstre au-delà de ce
         * nombre ; les monstres déjà là restent, prendre le contrôle n'est pas limité (Kaiser Colosseum) ; filtre non utilisé
         */
        LIMITS_OPPONENT_MONSTERS,
        /** le monstre concerné doit attaquer : la Battle Phase ne se termine pas tant qu'il a une cible (Diffusion Wave-Motion) */
        MUST_ATTACK,
        /**
         * chaque joueur ne peut contrôler qu'1 Type de monstre face recto : Invocations face recto d'un autre Type refusées,
         * monstres face recto en trop envoyés au Cimetière sans chaîne, Type gardé choisi s'il y en a plusieurs (Rivalry of
         * Warlords) ; filtre non utilisé
         */
        ONE_TYPE_PER_PLAYER,
        /** même règle que {@link #ONE_TYPE_PER_PLAYER} avec l'Attribut (Gozen Match) ; filtre non utilisé */
        ONE_ATTRIBUTE_PER_PLAYER,
        /**
         * le contrôle de tous les monstres revient à leurs propriétaires et ne peut plus changer ; il repart à qui l'avait
         * quand la carte disparaît, si l'effet de contrôle s'applique encore (Remove Brainwashing) ; filtre non utilisé
         */
        CONTROL_TO_OWNERS,
        /**
         * Carte d'Équipement (monstre Union) : si le monstre {@code affected} qu'elle équipe serait détruit AU COMBAT, elle
         * est détruite à sa place (sans chaîne)
         */
        DESTROYED_INSTEAD_IN_BATTLE,
        /** Même chose pour une destruction au combat OU par un effet de carte (Y-Dragon Head, Z-Metal Tank) */
        DESTROYED_INSTEAD,
        /** « If a monster equipped with this card would be destroyed by a card effect, destroy this card instead » (ZW - Lightning Blade) */
        DESTROYED_INSTEAD_BY_EFFECT,
        /** les monstres concernés ne peuvent pas servir de Matériel Xyz (Mystical Fairy Elfuria) ; seulement via restrictUntilEndOfTurn */
        CANNOT_BE_XYZ_MATERIAL,
        /** règle propre : Matériel Xyz seulement pour les Xyz que le filtre accepte (Gimmick Puppet Dreary Doll ; non annulable) */
        XYZ_MATERIAL_ONLY_FOR,
        /** « cannot be used as material for an Xyz Summon, except for an Xyz Summon that uses 3 or more monsters » ; filtre non utilisé */
        XYZ_MATERIAL_NEEDS_THREE,
        /** les monstres concernés ne peuvent pas être Matériel de Fusion (Magicalized Duston Mop) */
        CANNOT_BE_FUSION_MATERIAL,
        /** règle propre d'un Gémeau éveillé : « This card becomes EARTH Dinosaur-Type » (Skelesaurus) ; filtre non utilisé */
        BECOMES_EARTH_DINOSAUR,
        /**
         * Monstre Union de l'ancienne règle : « 1 monster can only be equipped with 1 Union Monster at a time » (il ne
         * s'équipe pas à un monstre qui a déjà une Union, et aucune autre Union ne s'équipe au sien) ; filtre non utilisé
         */
        ONE_UNION_PER_MONSTER,
        /** la carte concernée ne peut pas être activée (Fairy of the Spring : l'Équipement repris, ce tour-ci) */
        CANNOT_BE_ACTIVATED,
        /** la CARTE concernée ne peut pas être activée ; les effets d'une carte déjà face recto restent permis (Eagle Eye, Pitch-Black Warwolf) */
        CARD_CANNOT_BE_ACTIVATED,
        /** les dommages de combat qu'un monstre concerné inflige à l'adversaire de son contrôleur valent 1000 (Rod of the Mind's Eye) */
        BATTLE_DAMAGE_DEALT_IS_1000,
        /** les dommages de combat d'une attaque directe d'un monstre concerné valent 400 (Dark Scorpion Combination) */
        DIRECT_ATTACK_DAMAGE_IS_400,
        /** les dommages de combat d'une attaque directe d'un monstre concerné valent son ATK d'origine (Submarineroid) */
        DIRECT_ATTACK_DAMAGE_IS_ORIGINAL_ATK,
        /** les cartes concernées ne peuvent pas être bannies par un effet (Miracle Jurassic Egg) */
        CANNOT_BE_BANISHED,
        /** tant que la carte est face recto, aucun joueur ne peut bannir de cartes (les Jetons quittent le Terrain normalement) */
        NO_BANISHING,
        /** tant que la carte est face recto, les monstres du Terrain et des Cimetières sont Zombie, et seuls les Zombie s'Invoquent par Sacrifice */
        MONSTERS_BECOME_ZOMBIE,
        /** les effets des monstres concernés ne peuvent pas être annulés ; seulement via restrictUntilEndOfTurn (Vehicroid Connection Zone) */
        EFFECTS_CANNOT_BE_NEGATED,
        /** monstres concernés face recto mis en Attaque et gardés en Attaque (Final Attack Orders) ; FORCED_DEFENSE l'emporte */
        FORCED_ATTACK,
        /** les monstres concernés ne sont pas affectés par les Magies de l'ADVERSAIRE DU CONTRÔLEUR DE LA CARTE SOURCE, quel que soit leur contrôleur (Dust Barrier) */
        UNAFFECTED_BY_SOURCE_OPPONENT_SPELLS,
        /** son contrôleur ne paie pas de Life Points pour ACTIVER une Magie (Spell Economics) ; filtre non utilisé */
        SPELLS_FREE_OF_LP_COST,
        /** l'adversaire du contrôleur ne pioche que pendant les Draw Phases (Protector of the Sanctuary) ; filtre non utilisé */
        OPPONENT_DRAWS_ONLY_IN_DRAW_PHASE,
        /** les monstres concernés détruits au combat sont mélangés dans le Deck de leur propriétaire au lieu d'aller au Cimetière (Grave Protector) */
        BATTLE_VICTIMS_SHUFFLED_INTO_DECK,
        /** une fois par tour, son contrôleur peut envoyer 1 carte de son Deck (qui passe le filtre) à la place d'un monstre détruit au combat (Catapult Zone) */
        SEND_FROM_DECK_INSTEAD_IN_BATTLE,
        /** « If [filtre] would be destroyed by battle or card effect, you can banish 1 card from the top of your Deck, face-down, for each … instead » (Toon Kingdom) */
        MAY_BANISH_DECK_TOP_INSTEAD,
        /** les monstres adverses détruits au combat par les monstres concernés peuvent aller au-dessus du Deck de leur propriétaire (Storm Caller) */
        BATTLE_VICTIMS_MAY_GO_TO_DECK_TOP,
        /** les effets activés depuis le Cimetière, ou qui ciblent une carte du Cimetière, sont annulés à leur résolution (The End of Anubis) ; filtre non utilisé */
        NEGATE_GRAVEYARD_EFFECTS,
        /** règle du monstre porteur : il compte comme 2 Sacrifices pour l'Invocation par Sacrifice d'un monstre concerné (filtre testé sur ce monstre) (Double Coston) */
        DOUBLE_TRIBUTE,
        /** « cannot be Special Summoned by another Effect Monster's effect » (Vennominon) */
        NOT_SPECIAL_SUMMONED_BY_MONSTER_EFFECTS,
        /** une fois par tour, non détruit par un effet qui ne le cible pas (Abyssal Kingshark) */
        ONCE_PER_TURN_UNTARGETED_INDESTRUCTIBLE,
        /** « Once per turn, this card cannot be destroyed by Spell/Trap effects » (Blackwing - Kris). */
        ONCE_PER_TURN_SPELL_TRAP_INDESTRUCTIBLE,
        /** règle du Sacrifice (filtre testé sur le Monstre Rituel) : il peut à lui seul payer tout le Rituel (Ritual Raven) */
        RITUAL_WHOLE_TRIBUTE,
        /** les monstres concernés perdent 500 ATK par Compteur Venin (Venom Swamp) */
        VENOM_SAPS,
        /** le monstre concerné (Jinzo) n'annule pas les Pièges de son contrôleur (Amplifier) ; filtre testé sur le monstre qui annule */
        DOES_NOT_NEGATE_OWN_TRAPS,
        /** l'adversaire du contrôleur a une limite de main de 5 (Enervating Mist) ; filtre non utilisé */
        OPPONENT_HAND_LIMIT_FIVE,
        /** « The hand size limit of this card's controller becomes 3 » (Silent Wobby) ; filtre non utilisé */
        CONTROLLER_HAND_LIMIT_THREE,
        /** la carte concernée ignore les effets des monstres Xyz (Xyz Avenger) */
        UNAFFECTED_BY_XYZ_MONSTERS,
        /** le contrôleur ne subit pas les dommages de combat infligés par une carte concernée (Spirit Barrier) ; filtre testé sur la carte qui inflige */
        CONTROLLER_TAKES_NO_BATTLE_DAMAGE,
        /** « You never take damage if the amount is less than or equal to this card's ATK » (Trapeze Magician) ; filtre non utilisé */
        CONTROLLER_TAKES_NO_DAMAGE_UP_TO_ATK,
        /** le contrôleur ne subit aucun dommage (combat ou effet) infligé par une carte concernée (Hallowed Life Barrier) ; filtre testé sur la carte qui inflige */
        CONTROLLER_TAKES_NO_DAMAGE_FROM,
        /** le contrôleur ne subit aucun dommage d'EFFET infligé par une carte concernée (Pikeru's Circle of Enchantment) ; filtre testé sur la carte qui inflige */
        CONTROLLER_TAKES_NO_EFFECT_DAMAGE,
        /** effets des monstres concernés (face recto sur le Terrain) annulés comme par Skill Drain ; seulement via restrictThisTurn (Gorgon's Eye) */
        NEGATE_EFFECTS_THIS_TURN,
        /** ce qui s'ajoute à l'ATK / DEF des monstres se soustrait, et inversement ; seulement via restrictThisTurn, filtre non utilisé (Reverse Trap) */
        STAT_CHANGES_REVERSED,
        /** les effets de monstre des cartes concernées ne peuvent pas être activés (Level Modulation) */
        MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
        /** règle du monstre porteur : face recto, il n'est pas affecté par les effets des Pièges (Elemental HERO Wildheart) */
        UNAFFECTED_BY_TRAPS,
        /** « unaffected by your opponent's Trap effects » (Rose Lover), donné ce tour par restrictThisTurn. */
        UNAFFECTED_BY_OPPONENT_TRAPS,
        /** les cartes et effets activés par l'adversaire sont annulés à leur résolution et ces cartes détruites (The Fabled Unicore) */
        NEGATE_AND_DESTROY_OPPONENT_ACTIVATIONS,
        /** les monstres concernés ne peuvent pas être ciblés par les effets des monstres de l'adversaire (Secret Guards of the Ice Barrier) */
        CANNOT_BE_TARGETED_BY_OPPONENT_MONSTERS,
        /** face recto : l'adversaire défausse 1 carte ou l'effet de son monstre du Terrain est annulé (General Raiho) ; filtre non utilisé */
        OPPONENT_MONSTER_EFFECTS_TAXED,
        /** « Your opponent must pay 500 LP to activate card effects » (Odd-Eyes Gravity Dragon) ; filtre non utilisé. */
        OPPONENT_ACTIVATIONS_COST_500,
        /** Sa propre carte : Matériel Synchro, elle va au-dessous du Deck sauf si TOUS les autres passent le filtre (Nobledragon Magician). */
        SYNCHRO_MATERIAL_TO_BOTTOM_UNLESS,
        /** Chacun de ses monstres filtrés face recto évite, 1 fois par tour, sa destruction par un effet adverse (Timebreaker). */
        FIRST_OPPONENT_EFFECT_DESTRUCTION_SAVED,
        /** Sur un Équipement : le monstre équipé peut attaquer autant de fois qu'il y a de cartes du Cimetière passant le filtre. */
        EQUIPPED_ATTACKS_PER_GRAVE_MATCH,
        /** l'ATK des monstres concernés devient 0 (Water Dragon) */
        ATK_BECOMES_ZERO,
        /** l'ATK et la DEF des monstres concernés deviennent 100 (Darkworld Shackles) */
        STATS_BECOME_100,
        /** règle du Matériel : le Synchro qui l'a utilisé inflige les dommages perforants (Needle Soldier) */
        SYNCHRO_PIERCING,
        /** l'ATK des monstres concernés est doublée (Cyber Blader) */
        DOUBLE_ATK,
        /** ATK et DEF des monstres concernés +500 par effet, « ce tour » (Spiritual Beast Apelio), aussi ceux arrivés ensuite */
        STATS_PLUS_500,
        /** 2 (ou 3) attaques par Battle Phase, les supplémentaires sur des monstres seulement (Rune-Eyes Pendulum Dragon) */
        TWO_ATTACKS_ON_MONSTERS,
        THREE_ATTACKS_ON_MONSTERS,
        /** aucune Invocation Fusion ; les Fusions « sans Polymerization » restent permises (Non-Fusion Area) ; filtre non utilisé */
        NO_FUSION_SUMMONS,
        /** le contrôleur de la carte ne peut ni Invoquer Normalement ni Poser de monstre (Boss Rush) ; filtre non utilisé */
        CONTROLLER_CANNOT_NORMAL_SUMMON_OR_SET,
        /** les effets activés par l'adversaire sont annulés à leur résolution tant que le filtre, testé sur la carte source, est vrai (Cyber Blader) */
        NEGATE_OPPONENT_ACTIVATIONS,
        /** le monstre concerné peut attaquer en Défense face recto, avec son ATK (Rampart Blaster, Total Defense Shogun) */
        CAN_ATTACK_IN_DEFENSE,
        /** Attaque en Défense face recto avec sa DEF pour le calcul des dommages (Superheavy Samurai Big Benkei). */
        ATTACKS_WITH_DEF,
        /** « Its Level becomes 5 » tant que la carte source l'affecte (Superheavy Samurai Soulfire Suit). */
        LEVEL_BECOMES_FIVE,
        /** Les monstres détruits au combat par la carte visée retournent en main (Battleguard Rage). */
        BATTLE_VICTIMS_TO_HAND,
        /** un monstre concerné détruit au combat ou par un effet retourne en main au lieu d'aller au Cimetière (Last Minute Cancel) */
        DESTROYED_TO_HAND,
        /** règle propre : Invocation / Pose Normale seulement en défaussant le reste de la main (1+) et en Sacrifiant 1 monstre de 2000+ ATK (Infernal Incinerator) */
        NORMAL_SUMMON_DISCARDS_HAND,
        /** règle propre : la procédure ENVOIE ses matériels (pas un Sacrifice) et marche depuis la main ou le Deck (Familiar-Possessed) */
        PROCEDURE_ALSO_FROM_DECK,
        /** « Special Summoned (from your Deck) by Tributing … » : procédure d'Invocation depuis le Deck seulement (Metalzoa). */
        PROCEDURE_ONLY_FROM_DECK,
        /** Détruit dès qu'il est Invoqué par Flip, sans Chaîne, et ses effets ne s'activent pas à ce moment (Goblin Fan). */
        DESTROYED_WHEN_FLIP_SUMMONED,
        /** règle propre : la procédure « by banishing … you control » prend les monstres de son Terrain, pas du Cimetière (Vampire Genesis) */
        PROCEDURE_BANISHES_FROM_FIELD,
        /** la procédure par bannissement d'un monstre concerné peut AUSSI bannir les monstres concernés de votre Terrain (Void Expansion) */
        PROCEDURE_ALSO_BANISHES_OWN_FIELD,
        /** Fusion contact : les matériels sont mélangés au Deck au lieu d'être bannis (Neos) ; filtre non utilisé */
        CONTACT_MATERIALS_TO_DECK,
        /** 1 attaque de plus par exemplaire de cette carte dans le Cimetière de son contrôleur (Chain Thrasher) */
        EXTRA_ATTACK_PER_COPY_IN_GRAVEYARD,
        /** Attaque les monstres adverses autant de fois que ses Matériels Fusion ; une attaque directe est la seule (Chimeratech Overdragon) */
        ATTACKS_MONSTERS_PER_FUSION_MATERIAL,
        /** « can attack a number of times each Battle Phase, up to the number of Fusion Materials used » (Frightfur Wolf) : directes comprises */
        ATTACKS_PER_FUSION_MATERIAL,
        /** les effets de toutes les Magies Continues et de tous les Pièges Continus face recto sont annulés (Silent Insect) ; filtre non utilisé */
        NEGATE_CONTINUOUS_SPELLS_TRAPS,
        /** cette Magie / ce Piège face recto peut être sacrifié à la place des Sacrifices requis pour Invoquer face recto le monstre concerné (Ancient Gear Castle) */
        TRIBUTED_INSTEAD,
        /** les monstres sacrifiés pour une Invocation Rituelle sont mélangés dans le Deck de leur propriétaire (Samsara) ; filtre non utilisé */
        RITUAL_TRIBUTES_TO_DECK,
        /** une fois par tour, l'attaque suivante de l'adversaire est annulée, sans chaîne (Cyber Barrier Dragon) ; filtre testé sur la carte porteuse */
        NEGATES_NEXT_ATTACK,
        /** ce monstre de la main, s'il est Invoqué Normalement, l'est sans Sacrifice ; seulement via restrictThisTurn (Ancient Gear Factory) */
        NORMAL_SUMMONED_WITHOUT_TRIBUTES,
        /** comme NORMAL_SUMMONED_WITHOUT_TRIBUTES, mais pour une seule Invocation ce tour (Vampire Sorcerer) */
        ONE_SUMMON_WITHOUT_TRIBUTES,
        /** depuis le Cimetière, une seule fois : les monstres concernés en main s'Invoquent Normalement sans Sacrifice (Necroshade) */
        GRAVEYARD_WAIVES_TRIBUTES,
        /** Au Cimetière, le tour où elle y est envoyée : 1 Invocation Normale du monstre du filtre avec 1 Sacrifice de moins (Constellar Sombre). */
        GRAVEYARD_ONE_FEWER_TRIBUTE_THE_TURN_SENT,
        /** le monstre équipé par la carte source ne peut pas être attaqué par les monstres concernés (Hero Ring) */
        EQUIPPED_CANNOT_BE_ATTACKED_BY,
        /** règle de la carte elle-même : si le filtre est vrai, son Invocation Normale (pas sa Pose) peut se faire sans Sacrifice (Swift Gaia) */
        MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
        /** règle de la carte elle-même : ni Posée, ni Invoquée sans Sacrifier exactement 3 de vos monstres du filtre (Ulevo, Meteo the Matchless) */
        MUST_TRIBUTE_THREE,
        /** règle de la carte elle-même : ni Invoquée Normalement ni Posée, mais Invocable Spécialement par n'importe quel effet (Rare Metal Dragon) */
        FREELY_SPECIAL_SUMMONABLE,
        /** règle de la carte elle-même : ses déclencheurs s'activent aussi depuis le Deck (Theinen the Great Sphinx) ; filtre non utilisé */
        TRIGGERS_FROM_DECK,
        /** « Cards and effects cannot be activated in response to this card's activation » (Xing Zhen Hu) : porté par la carte elle-même. */
        NO_RESPONSE_TO_ITS_ACTIVATION,
        /** aucun joueur ne peut activer de Carte Magie / Piège en réponse à l'activation d'un effet de cette carte (Uria) ; filtre non utilisé */
        NO_CARD_ACTIVATIONS_IN_RESPONSE,
        /** l'effet d'un Piège qui cible une carte concernée est annulé SANS détruire le Piège (pendant de NEGATE_TARGETING_SPELLS_KEEP : Cyber Phoenix) */
        NEGATE_TARGETING_TRAPS_KEEP,
        /** l'adversaire ne peut pas Invoquer Spécialement ; seulement via restrictThisTurn, filtre non utilisé (Guard Dog) */
        OPPONENT_CANNOT_SPECIAL_SUMMON,
        /** règle de la carte elle-même : insensible aux effets de toutes les autres cartes tant que le filtre (évalué avec elle) est vrai (Gravekeeper's Heretic) */
        UNAFFECTED_BY_ALL_OTHER_CARDS_IF,
        /** « unaffected by card effects, except "X" cards » (Great Magnus) : la condition active l'immunité, le filtre désigne les cartes exemptées. */
        UNAFFECTED_BY_OTHER_CARDS_EXCEPT,
        /** « Your opponent cannot add cards from the Deck to the hand by card effects » (Great Magnus) : recherche et pioche. */
        OPPONENT_CANNOT_ADD_FROM_DECK,
        /** les effets des monstres concernés activés depuis le Cimetière sont annulés (Gravekeeper's Shaman) */
        NEGATE_GRAVEYARD_MONSTER_EFFECTS,
        /** les cartes concernées ne sont pas détruites par les effets de l'adversaire du contrôleur de la carte source */
        CANNOT_BE_DESTROYED_BY_SOURCE_OPPONENT_EFFECT,
        /** l'adversaire ne peut ni Poser de carte ni retourner un monstre face verso ; seulement via restrictThisTurn, filtre non utilisé (Searchlightman) */
        OPPONENT_CANNOT_SET,
        /** le joueur ne peut rien Poser ; restrictThisTurn (Absorbing Jar) ou rule() (Rocket Arrow Express), filtre non utilisé */
        CONTROLLER_CANNOT_SET,
        /** l'adversaire ne peut pas activer la carte ciblée en réponse à cette activation (Night Beam) ; filtre non utilisé */
        TARGETS_CANNOT_RESPOND,
        /** l'adversaire ne peut ni Invoquer ni Poser de monstre ; seulement via restrictThisTurn, filtre non utilisé (Judgment of the Pharaoh) */
        OPPONENT_CANNOT_SUMMON_OR_SET_MONSTERS,
        /** l'adversaire ne peut pas Poser de Magie/Piège ; seulement via restrictThisTurn, filtre non utilisé (Judgment of the Pharaoh) */
        OPPONENT_CANNOT_SET_SPELL_TRAPS,
        /** le joueur ne peut Poser ni Magie ni Piège ; seulement via restrictThisTurn, filtre non utilisé (Cold Feet) */
        CONTROLLER_CANNOT_SET_SPELL_TRAPS,
        /** aucun joueur ne peut Poser de Magie/Piège tant que le filtre (testé sur la carte source) est vrai (Denko Sekka) */
        NOBODY_CAN_SET_SPELL_TRAPS,
        /** règle propre : MAY_SUMMON_WITHOUT_TRIBUTES / MAY_TRIBUTE_ONE ne valent que pour l'Invocation, pas pour la Pose (Majestic Mech) */
        FEWER_TRIBUTES_NOT_FOR_SET,
        /** règle propre : chaque monstre Sacrifié pour l'Invoquer (pas pour la Pose) doit passer le filtre (Simorgh, Bird of Divinity) */
        TRIBUTES_MUST_MATCH,
        /** les monstres concernés ne peuvent pas être ciblés par les Magies/Pièges de l'adversaire de leur contrôleur (Belial) */
        CANNOT_BE_TARGETED_BY_OPPONENT_SPELLS_TRAPS,
        /** les monstres concernés ne peuvent pas être ciblés par des effets de Magie/Piège, des deux joueurs (Augmented Heraldry) */
        CANNOT_BE_TARGETED_BY_SPELLS_TRAPS,
        /** règle de la carte elle-même : les cartes bannies par sa procédure d'Invocation ont des noms différents (Rainbow Dark Dragon) */
        PROCEDURE_DISTINCT_NAMES,
        /** règle propre : ne peut être Sacrifié pour une Invocation Sacrifice que d'un monstre qui passe le filtre (Jetons Doomsday) */
        TRIBUTABLE_ONLY_FOR,
        /** règle propre : ne peut pas être utilisé comme Matériel Synchro tant qu'il est face recto (Steelswarm Cell, Scout) */
        CANNOT_BE_SYNCHRO_MATERIAL,
        /** Lady of the Lake : Matériel seulement pour les Synchros que le filtre accepte (non annulable). */
        SYNCHRO_MATERIAL_ONLY_FOR,
        /** Lady of the Lake : utilisée pour une Invocation Synchro, elle est bannie. */
        BANISHED_AS_SYNCHRO_MATERIAL,
        /** règle de la carte : détruite au combat, ou envoyée par un effet de la main/du Deck au Cimetière, elle est bannie à la place */
        DEPARTED_BANISH,
        /** les dommages d'EFFET rendent des LP du même montant à la place (Prime Material Dragon) ; filtre non utilisé */
        /** « Any effect that would inflict damage to you makes you gain that much LP, instead » (D/D/D Oracle King d'Arc). */
        EFFECT_DAMAGE_TO_RECOVERY_FOR_CONTROLLER,
        EFFECT_DAMAGE_TO_RECOVERY,
        /** règle propre : détruite à la place d'un monstre au combat, cette carte retourne en main au lieu d'être détruite (Vicious Claw) */
        RETURNS_TO_HAND_AS_SUBSTITUTE,
        /** ce tour, les dommages que subirait ce joueur (« restrictThisTurn ») lui rendent des LP à la place (Rainbow Life) */
        DAMAGE_BECOMES_LP,
        /** toute carte qui irait du Cimetière au Deck est bannie à la place (Transmigration Break) ; filtre non utilisé */
        GRAVEYARD_TO_DECK_BANISHED,
        /** « neither player can activate Spell Cards or their effects » (Amorphage Lechery) : filtre = cartes concernées (condition comprise) */
        SPELL_ACTIVATIONS_FORBIDDEN,
        /** … Pièges et leurs effets (Amorphage Greed) */
        TRAP_ACTIVATIONS_FORBIDDEN,
        /** aucun joueur n'active de carte ni d'effet en Maillon 2 ou plus (Amorphage Envy) ; filtre = condition « while… » */
        NO_CHAIN_LINK_TWO,
        /** aucun joueur ne subit de dommage d'effet (Amorphage Pride) ; filtre = condition */
        NO_EFFECT_DAMAGE_AT_ALL,
        /** aucun joueur n'ajoute de carte de son Deck à sa main sauf en piochant (Amorphage Sloth) ; filtre = condition */
        NO_DECK_ADDS,
        /** ce tour (« restrictThisTurn »), ce joueur peut fusionner avec des monstres du Deck et du Cimetière (Chain Material) */
        CHAIN_MATERIAL,
        /** au Cimetière, les effets continus (auras de stats) de cette carte s'appliquent aussi (Phantom Beast Cross-Wing) */
        AURA_FROM_GRAVEYARD,
        /** « si cette carte devait être détruite » : un monstre qui passe le filtre est détruit à sa place (The Six Samurai - Zanji) */
        DESTROYS_INSTEAD_OF_SELF,
        /** « If a [filtre] monster you control would be destroyed, you can destroy this card instead » (Desert Protector) : demandé. */
        OPTIONAL_DESTROYED_INSTEAD,
        /** « if that target would be destroyed …, you can destroy this card instead » : Magie/Piège liée à un monstre de l'un ou l'autre côté, son contrôleur choisit (Phantom Knights' Sword) */
        OPTIONAL_LINKED_DESTROYED_INSTEAD,
        /**
         * « you can detach 1 Xyz Material from this card instead of destroying 1 of those monsters » (Lead Yoke) : les monstres
         * concernés (la source comprise) sont sauvés par un Matériel de la source, un seul par destruction simultanée.
         */
        GUARDS_BY_DETACHING,
        /** « If this face-up card would be destroyed, you can detach 1 Xyz Material from this card instead » : demandé. */
        /** les monstres concernés peuvent détacher 1 de LEURS Matériels à la place d'une destruction, règle donnée par une autre carte (Maestroke) */
        GRANTS_DETACH_INSTEAD,
        /** l'activation d'un effet de monstre LUMIÈRE ne peut pas être annulée (Constellar Belt) ; filtre non utilisé */
        LIGHT_ACTIVATIONS_CANNOT_BE_NEGATED,
        /** le monstre concerné ignore les effets des Pièges Normaux « Hole » (Traptrix) */
        UNAFFECTED_BY_HOLE_TRAPS,
        /** les Pièges Normaux concernés peuvent être activés depuis la main (Traptrix Atrax) */
        TRAPS_ACTIVATE_FROM_HAND,
        /** activation et effet des Pièges Normaux concernés impossibles à annuler (Traptrix Atrax) */
        NORMAL_TRAPS_CANNOT_BE_NEGATED,
        /** le monstre concerné ignore les effets de monstre qui le ciblent (Confronting the "C") */
        UNAFFECTED_BY_TARGETING_MONSTER_EFFECTS,
        /** les Invocations Spéciales hors de l'Extra Deck sont interdites, sauf par l'effet de la carte source (Masked Chameleon) */
        CONTROLLER_CANNOT_SPECIAL_SUMMON_NON_EXTRA,
        /** règle de la carte elle-même : Invocation Normale seulement si le filtre est vrai (Pose et Flip permis ; Masked Chameleon) */
        NORMAL_SUMMON_REQUIRES,
        /** Carte face recto : « you can detach 1 Xyz Material from a monster you control instead » (Xyz Territory). */
        MAY_DETACH_ANY_INSTEAD,
        MAY_DETACH_INSTEAD,
        /** « If this card would be destroyed, you can detach ALL of its Xyz Materials instead ; dommages de combat du tour divisés par deux » (Star Seraph Sentry). */
        MAY_DETACH_ALL_INSTEAD,
        /** « If this card would be destroyed, you can detach 2 Xyz Materials from this card instead » (Number C102: Archfiend Seraph). */
        MAY_DETACH_TWO_INSTEAD,
        /** « you can send one of its targets to the GY instead » (Master Key Beetle) : le filtre désigne les cartes visées. */
        MAY_SEND_TARGET_INSTEAD,
        /** « If this card would be destroyed BY BATTLE, you can detach 1 Xyz Material instead » (Comics Hero King Arthur). */
        MAY_DETACH_INSTEAD_IN_BATTLE,
        /** « if this card would be destroyed, you can send 1 [filtre] card from your hand to the GY instead » (Lady of D.) : sans défausse */
        MAY_SEND_INSTEAD,
        /** les effets des monstres face recto concernés sont annulés tant que la carte est face recto (Brain Golem) */
        NEGATES_EFFECTS,
        /** les cartes sur le Terrain ne peuvent pas retourner dans le Deck ni l'Extra Deck (G.B. Hunter) ; filtre non utilisé */
        CANNOT_RETURN_TO_DECK,
        /** règle de la carte : la procédure « by sending … » prend aussi des cartes de l'adversaire (Trap Eater) */
        PROCEDURE_SENDS_OPPONENT_CARDS,
        /** « If a [filtre] monster(s) on the field would be destroyed, you can pay 500 LP and destroy this card instead » (Telekinetic Shocker). */
        GUARDS_PAYING_500,
        /** Les monstres désignés n'ont rien à payer en LP pour activer leurs effets (Telekinetic Charging Cell). */
        NO_LP_COSTS,
        /** « Treated as a Tuner while face-up » (Lightwave Tuning). */
        TREATED_AS_TUNER,
        /** « you can treat it as a non-Tuner monster » pour une Invocation Synchro (Phantom King Hydride). Règle propre. */
        MAY_BE_NON_TUNER,
        /** « You can only Special Summon "X"(s) once per turn » : une Invocation Spéciale d'une carte de ce nom par joueur et par tour. */
        SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME,
        /** Plus d'Invocation Spéciale ce tour, sauf Synchro avec la carte acceptée par le filtre comme Matériel (Phonon Pulse Dragon). */
        NO_SPECIAL_SUMMON_EXCEPT_SYNCHRO_USING,
        /** Les monstres concernés ne peuvent pas servir de Matériel Synchro (Kagetokage). */
        /** Ne peut pas être Sacrifié (Grapple Blocker). */
        CANNOT_BE_TRIBUTED,
        /** « You can Set this card from your hand to your Spell &amp; Trap Zone as a Spell » (Toy Magician). */
        MAY_BE_SET_AS_SPELL,
        /** la Magie Jeu-Rapide concernée s'active depuis la main pendant le tour adverse, 1 fois par Duel (Condemned Maiden) */
        QUICK_PLAY_FROM_HAND,
        /** Procédure « … by banishing N cards from your hand » (Izanagi). */
        PROCEDURE_BANISHES_FROM_HAND,
        /** Procédure « … by discarding N cards » : les cartes sont défaussées (The Tricky). */
        PROCEDURE_DISCARDS,
        /** détruit face recto en Zone Monstre : posé face recto dans la Zone Magie/Piège au lieu d'aller au Cimetière (Ruby Carbuncle) */
        /** « Cannot be Tributed by card effects » (Diabolos, King of the Abyss). */
        CANNOT_BE_TRIBUTED_BY_EFFECTS,
        PLACED_AS_SPELL_WHEN_DESTROYED,
        /** comme le précédent, mais le joueur choisit (Pumprincess) : demandé au combat et pendant une résolution, avant toute modification */
        MAY_BE_PLACED_AS_SPELL_WHEN_DESTROYED,
        /** les monstres Gemini du Terrain comptent comme Monstres à Effet et ont leurs effets (Superalloy Beast Raptinus) ; filtre non utilisé */
        GEMINI_MONSTERS_HAVE_EFFECTS,
        /** les effets ACTIVÉS (Terrain ou Cimetière) des monstres concernés sont annulés (Light/Shadow-Imprisoning Mirror) */
        NEGATE_ACTIVATED_MONSTER_EFFECTS,
        /** cette carte face recto gagne 1 Compteur A à chaque retrait de Compteur A par un effet (« A » Cell Incubator) ; filtre non utilisé */
        GAINS_A_COUNTER_ON_REMOVAL,
        /** détruite par un effet : une copie de même nom est défaussée à la place (Colosseum) ; filtre non utilisé */
        DISCARD_COPY_TO_SURVIVE,
        /** son Invocation par Sacrifice accepte des Sacrifices en plus, tant qu'ils passent le filtre (Cloudian - Nimbusman) */
        MAY_TRIBUTE_ANY_NUMBER_OF,
        /** Wicked Gods : Invocation Normale ou Pose seulement avec 3 Sacrifices. */
        NEEDS_THREE_TRIBUTES,
        /** Felgrand Dragon : Invocation Spéciale seulement si le filtre (testé sur la carte elle-même) est vrai. */
        SPECIAL_SUMMON_REQUIRES,
        /** The Wicked Avatar : son ATK/DEF « d'origine » calculée écrase toute autre modification. */
        STATS_FIXED,
        /** Destiny HERO - Plasma : effets des monstres face recto adverses annulés. */
        NEGATES_OPPONENT_MONSTERS,
        /** règle de la carte elle-même : face recto, elle est aussi d'Attribut TÉNÈBRES (Light and Darkness Dragon) */
        ALSO_DARK,
        /** les monstres concernés (Terrain face recto et Cimetières) deviennent TÉNÈBRES (Advanced Dark) */
        BECOMES_DARK,
        /** règle de la carte elle-même : son effet Rapide est OBLIGATOIRE, il s'active tout seul dès qu'une carte ou un effet est activé */
        MANDATORY_CHAIN_RESPONSE,
        /** règle de la carte elle-même : détruite au combat, elle retire 1 de ses compteurs à la place (Des Mosquito) */
        COUNTER_INSTEAD_OF_BATTLE_DESTRUCTION,
        /** … même chose pour une destruction par un effet de carte (Metal Shooter) */
        COUNTER_INSTEAD_OF_EFFECT_DESTRUCTION,
        /** « If this card would be destroyed by battle or card effect, you can remove 1 counter from this card instead » (BOXer) : demandé. */
        MAY_REMOVE_COUNTER_INSTEAD,
        /** « Requires 3 Tributes from either side of the field to Normal Summon to that side (cannot be Normal Set) » (Ra Sphere Mode). */
        TRIBUTE_SUMMON_EITHER_SIDE,
        /** « you can Tribute Summon 1 [filtre] monster in face-up Attack Position, in addition to your Normal Summon » (Legion the Fiend Jester) */
        EXTRA_TRIBUTE_SUMMON,
        /** les dommages de combat de SON joueur impliquant le monstre concerné sont divisés par 2 (Half Unbreak) */
        HALVE_OWN_BATTLE_DAMAGE_WITH,
        /** l'effet de VOS cartes qui cible la carte concernée est annulé et sa carte détruite (Arcana Force 0, Face) */
        NEGATE_OWN_EFFECTS_TARGETING,
        /** l'effet des cartes de l'ADVERSAIRE qui cible la carte concernée est annulé et sa carte détruite (Arcana Force 0, Pile) */
        NEGATE_OPPONENT_EFFECTS_TARGETING,
        /** le contrôleur ne peut pas Invoquer par Sacrifice les monstres concernés (Arcana Force VI, Pile) */
        CONTROLLER_CANNOT_TRIBUTE_SUMMON,
        /** les monstres concernés demandent 1 Sacrifice de moins à l'Invocation par Sacrifice, pour les deux joueurs (Simorgh) */
        ONE_FEWER_TRIBUTE,
        /** 1 Sacrifice de moins pour l'Invocation Normale seulement (pas la Pose) ; les sources se cumulent (Hazy Pillar + Hazy Glory) */
        ONE_FEWER_TRIBUTE_SUMMON,
        /** « ce tour » : le joueur ne peut pas Invoquer Spécialement les monstres du filtre (Brotherhood of the Fire Fist - Horse Prince) */
        CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
        /** « You cannot Pendulum Summon monsters, except … » (Zefra) : son contrôleur seulement, pour l'Invocation Pendule */
        CONTROLLER_CANNOT_PENDULUM_SUMMON_MATCHING,
        /** « ce tour » : le joueur ne peut Invoquer Spécialement que par Pendule (Pot of Riches) */
        CONTROLLER_CANNOT_SPECIAL_SUMMON_EXCEPT_PENDULUM,
        /** « ce tour » : le joueur ne peut pas Invoquer Normalement (Pose permise) les monstres du filtre (Lion Emperor) */
        CONTROLLER_CANNOT_NORMAL_SUMMON_MATCHING,
        /** « ce tour » : le joueur ne peut ni Invoquer Normalement ni Poser les monstres du filtre (Fusion Conscription) */
        CONTROLLER_CANNOT_NORMAL_SUMMON_OR_SET_MATCHING,
        /** chaque joueur Invoque au plus 2 fois par tour (Summon Limit) ; filtre non utilisé */
        SUMMON_LIMIT_TWO,
        /** les cartes ne vont en main depuis le Deck que par la pioche, aucune Invocation Spéciale depuis le Deck (Deck Lockdown) ; filtre non utilisé */
        DECK_LOCKED,
        /** règle de la carte elle-même : détruite par un effet, elle perd 2 Compteurs « shine » à la place (Realm of Light) */
        SHINE_COUNTERS_INSTEAD,
        /** les cartes « Lightsworn » du contrôleur détruites par un effet : retirez 2 Compteurs Éclat à la place (Sanctuary) */
        SHINE_COUNTERS_SAVE_LIGHTSWORN,
        /** l'adversaire du contrôleur de la source ne place pas de Compteurs sur les cartes du Terrain (Gate Blocker) */
        OPPONENT_CANNOT_PLACE_COUNTERS,
        /** les monstres concernés ne sont pas affectés par les Pièges, protection donnée par une autre carte (The Lady in Wight) */
        UNAFFECTED_BY_TRAPS_AURA,
        /** cartes concernées : les monstres {@link #LURED} qui attaquent doivent viser l'un d'eux (Terra Firma Gravity) */
        LURE,
        /** les attaquants concernés ne peuvent attaquer qu'un monstre {@link #LURE}, s'il y en a un (Terra Firma Gravity) */
        LURED,
        /** règle propre : la procédure bannit TOUS les monstres acceptés de son Terrain ET de son Cimetière (Evil Dragon Ananta) */
        PROCEDURE_BANISHES_ALL_FIELD_AND_GRAVEYARD,
        /** peut être traité comme un monstre de Niveau 2 pour une Invocation Synchro (Tuningware) */
        MAY_BE_LEVEL_2_FOR_SYNCHRO,
        /** ne peut pas être ciblée par les effets de monstres de Niveau 6 ou moins (Turbo Warrior) ; filtre : cette carte */
        CANNOT_BE_TARGETED_BY_LEVEL_6_OR_LOWER_MONSTERS,
        /** Fusion contact : matériels de l'un ou l'autre Terrain, envoyés au Cimetière (Chimeratech Fortress Dragon) ; filtre non utilisé */
        CONTACT_SENDS_FROM_EITHER_FIELD,
        /** règle de la carte : la procédure de contact Sacrifie ses Matériels (au lieu de les bannir) ; filtre non utilisé */
        CONTACT_MATERIALS_TRIBUTED,
        /** règle de la carte : « Must be either Fusion Summoned, or … » ; aucune autre Invocation Spéciale, même depuis le Cimetière */
        FUSION_OR_PROCEDURE_ONLY,
        /** règle de la carte : un seul exemplaire face recto sur tout le Terrain (Rai-Jin) ; filtre non utilisé */
        UNIQUE_ON_FIELD,
        /** « if this card would be destroyed, the … equipped to it is destroyed instead » (obligatoire) ; filtre : la carte équipée */
        EQUIPPED_DESTROYED_INSTEAD,
        /** « If the equipped monster would be destroyed by a card effect, you can destroy this card instead » (Gwenhwyfar) : sur la carte équipée */
        OPTIONAL_DESTROYED_INSTEAD_BY_EFFECT,
        /** « If this card is an Xyz Material and would be sent to the Graveyard, banish it instead » (Gimmick Puppet Shadow Feeler) */
        BANISHED_INSTEAD_AS_MATERIAL,
        /** « You can Tribute Summon this card by Tributing 1 [filtre] » : la Pose face verso aussi (Monarques Méga) */
        MAY_SET_WITH_ONE_TRIBUTE_TOO,
        /** « You cannot Special Summon …, except by the effect of "X" » : tout exemplaire du même nom que la source (Rank-Up-Magic Astral Force) */
        CONTROLLER_CANNOT_SPECIAL_SUMMON_EXCEPT_SAME_NAME,
        /** « There can only be 1 "X" monster on the field » : le filtre reconnaît les autres monstres X (Earthbound Immortal) */
        UNIQUE_ARCHETYPE_ON_FIELD,
        /** « You can only control 1 "X" monster » : par joueur (Kaiju) ; l'excédent est envoyé au Cimetière. Filtre : les « X ». */
        UNIQUE_ARCHETYPE_ON_FIELD_PER_PLAYER,
        /** les ATK et DEF d'origine des monstres concernés sont échangées (Ojama Country) */
        SWAP_ORIGINAL_STATS,
        /** « Switch the ATK and DEF » des monstres visés (valeurs actuelles ; Super Crashbug). */
        SWAP_STATS,
        /** règle de la carte : comme Matériel Synchro, son Niveau baisse de 2 pour les Synchros que le filtre accepte (Road Synchron) */
        SYNCHRO_LEVEL_MINUS_TWO,
        /** aucun joueur n'ajoute de carte de son Deck à sa main, sauf en piochant (Thunder King Rai-Oh) ; filtre non utilisé */
        NO_SEARCH,
        /** l'adversaire du contrôleur ne reçoit aucun dommage de combat des combats du monstre concerné (Machine Lord Ur) */
        OPPONENT_TAKES_NO_DAMAGE_FROM,
        /** « Your opponent takes no damage » (Ghostrick Parade) : ni combat ni effet, tant que la carte est face recto. */
        OPPONENT_TAKES_NO_DAMAGE,
        /** règle de la carte elle-même : face recto, elle est aussi d'Attribut LUMIÈRE (Sphere of Chaos) */
        ALSO_LIGHT,
        /** Sa destruction est remplacée par le retrait d'1 de ses Compteurs Magie (Citadelle d'Endymion). */
        SPELL_COUNTER_INSTEAD_OF_DESTRUCTION,
        /** Une fois par tour : 1 Compteur Magie de votre Terrain par Magicien qui allait être détruit (Defender). */
        SPELLCASTERS_SAVED_BY_SPELL_COUNTERS,
        /** La procédure retire 6 Compteurs Magie d'une carte à vous acceptée par le filtre (Endymion). */
        PROCEDURE_REMOVES_SIX_SPELL_COUNTERS,
        /** La procédure depuis la main vaut aussi depuis le Cimetière. */
        PROCEDURE_ALSO_FROM_GRAVEYARD,
        /** Les cartes acceptées peuvent être activées le tour où elles sont Posées (Night Wing Sorceress). */
        ACTIVATES_THE_TURN_SET,
        /** Invocation Normale ou Pose sans Sacrifice si le filtre accepte la carte (Sirocco). */
        MAY_SUMMON_OR_SET_WITHOUT_TRIBUTES_IF,
        /** quand ce monstre combat, l'adversaire n'active ni carte ni effet jusqu'à la fin de la Damage Step (Frightfur Sheep) */
        MUTES_OPPONENT_WHILE_BATTLING,
        /** aucune carte ne peut être envoyée du Deck au Cimetière (Dimension Fortress Weapon) ; filtre non utilisé */
        NO_DECK_TO_GRAVEYARD,
        /** Stellarknight Constellar Diamond : toute carte revenant du Cimetière à la main est bannie (tant que {@code affected} accepte sa source). */
        GRAVEYARD_TO_HAND_BANISHED,
        /** le monstre concerné peut attaquer 3 fois pendant chaque Battle Phase (Hydra Viper) */
        THIRD_ATTACK,
        /**
         * « Si cette carte devrait être détruite, vous pouvez détruire / envoyer &lt;carte&gt; à la place » : le filtre désigne les
         * cartes de SON contrôleur qui peuvent partir à sa place ; le joueur peut refuser (Slingen, Power Tool Dragon)
         */
        MAY_DESTROY_INSTEAD,
        /** « If this card would be destroyed by a card effect, you can pay 500 LP instead » (Archfiend Giant), une fois tant que face recto : le filtre porte les conditions. */
        MAY_PAY_500_INSTEAD_OF_EFFECT,
        /** « You can only Special Summon "X" once per turn this way » : marqué dès la procédure (une Invocation annulée compte) ; lu par usedOncePerDuel("procedure:id:tour") */
        PROCEDURE_ONCE_PER_TURN,
        /** Les effets (activés ou continus) des monstres face recto concernés sont annulés (Koa'ki Meiru Powerhand). */
        NEGATE_FIELD_EFFECTS_OF,
        /** Les effets activés des monstres concernés sont annulés, d'où qu'ils soient activés (Koa'ki Meiru Doom). */
        NEGATE_ACTIVATIONS_ANYWHERE,
        /** Procédure depuis la main qui retire 2 Compteurs A des monstres choisis, des deux Terrains (Alien Overlord). */
        PROCEDURE_REMOVES_2_A_COUNTERS,
        /** les monstres face recto concernés sont de Type Plante (Ivy Shackles) */
        TREATED_AS_PLANT,
        /** « if this card would be destroyed, destroy the monster equipped to it instead » : le filtre désigne la carte équipée sacrifiée (Mermaid Archer) */
        /** « If this face-up card is destroyed while in the Monster Zone, you can equip it to [filtre] instead » : demandé (Dragunity Javelin). */
        MAY_EQUIP_SELF_INSTEAD,
        DESTROYS_EQUIP_INSTEAD,
        /** idem, au combat seulement et « you can » : demandé (Underground Arachnid) */
        OPTIONAL_DESTROYS_EQUIP_INSTEAD_IN_BATTLE,
        /** « You can Normal Summon 1 [filtre] monster in addition to your Normal Summon/Set » (Brain Research Lab), pour son contrôleur */
        EXTRA_NORMAL_SUMMON,
        /** activer un effet d'un monstre concerné : un Compteur sur la source peut remplacer le paiement de LP (Brain Research Lab) */
        COUNTER_INSTEAD_OF_LP,
        /** activer une Magie concernée coûte 500 LP (Clear World, VENT) */
        SPELL_ACTIVATION_COSTS_500,
        /** détruit au combat : un monstre concerné peut être Sacrifié à la place, l'adversaire perd la moitié de ses LP (Cusillu) */
        TRIBUTE_INSTEAD_IN_BATTLE,
        /** « if this face-up card would be destroyed, you can Tribute 1 [filtre] monster instead » (Hieratic Dragon of Asar) */
        MAY_TRIBUTE_INSTEAD,
        /** procédure « … by banishing … from your hand, field, and/or Graveyard » (Beast Machine King Barbaros Ür) */
        PROCEDURE_BANISHES_HAND_FIELD_GRAVEYARD,
        /** chaque joueur ne peut Invoquer Spécialement qu'une fois par tour, des monstres simultanés comptant pour une fois (Scary Moth) ; filtre non utilisé */
        SPECIAL_SUMMON_ONCE_PER_TURN,
        /** chaque tour, le premier monstre concerné qui serait détruit au combat ne l'est pas, une seule fois par carte source (Spiritual Forest) */
        ONE_BATTLE_SHIELD_PER_TURN,
        /** le monstre concerné (face recto) est aussi d'Attribut VENT (Dark Simorgh) */
        ALSO_WIND,
        /** pendant chaque tour de l'adversaire, le premier monstre concerné qui serait détruit au combat ne l'est pas (Silverwind) */
        FIRST_BATTLE_VICTIM_SAVED_PER_OPPONENT_TURN,
        /** comme TRIBUTES_MUST_MATCH, Pose comprise, et exactement 1 Sacrifice exigé (Flamvell Commando) */
        ONLY_WITH_ONE_MATCHING_TRIBUTE,
        /** règle de la carte : pas d'Invocation Spéciale depuis le Deck (Sauropod Brachion) */
        CANNOT_BE_SPECIAL_SUMMONED_FROM_DECK,
        /** règle de la carte : face recto, elle va au-dessus du Deck au lieu d'aller du Terrain au Cimetière (Archlord Kristya) */
        DECK_TOP_INSTEAD_OF_GRAVEYARD,
        /** Carte d'Équipement : le monstre équipé n'est pas détruit au combat 1 fois par tour (Molting Escape) */
        EQUIP_SAVES_ONCE,
        /** Carte d'Équipement : le monstre équipé n'est pas détruit 1 fois par tour, au combat ou par un effet (Noble Arms of Destiny) */
        EQUIP_SAVES_ONCE_ALSO_EFFECTS,
        /** Carte d'Équipement : chaque tour, la 1re destruction du monstre équipé par un effet de carte est empêchée (Soulbeads) */
        EQUIP_SAVES_ONCE_FROM_EFFECTS,
        /** … 2 fois par tour (Silver Wing) */
        EQUIP_SAVES_TWICE,
        /** Carte d'Équipement : le Gemini équipé est un Monstre à Effet et a ses effets (Supervise) */
        AWAKENS_EQUIPPED_GEMINI,
        /** règle de la carte : bannissable depuis le Cimetière comme Sacrifice d'un Rituel ; l'adversaire ne peut alors pas Invoquer Spécialement (Djinn) */
        RITUAL_TRIBUTE_FROM_GRAVEYARD,
        /** règle de la carte, avec {@code RITUAL_TRIBUTE_FROM_GRAVEYARD} : le monstre Invoqué Rituellement avec elle ne peut pas être ciblé par les effets de l'autre joueur (Djinn Demolisher) */
        RITUAL_SHIELD_FROM_OTHER_PLAYER,
        /** tant que le filtre (évalué avec la carte) est vrai, l'adversaire ne peut rien activer quand son contrôleur Invoque Normalement ou Spécialement (Stellarknight Delteros) */
        OPPONENT_CANNOT_ACTIVATE_ON_OWN_SUMMON,
        /** « If a [filtre] monster you control would be destroyed, banish 1 [filtre] monster from your GY instead » (Ghoulungulate) */
        GRAVE_BANISH_SUBSTITUTE,
        /** « If [filtre] card(s) you control would be destroyed by battle or card effect while this card is in your GY, you can banish this card instead » : un seul bannissement sauve tout le groupe (Performapal Thunderhino) */
        BANISH_FROM_GRAVE_TO_GUARD,
        /** même chose, mais seulement contre un combat ou un effet de carte de l'ADVERSAIRE (Phantom Knights' Spear) */
        BANISH_FROM_GRAVE_TO_GUARD_VS_OPPONENT,
        /** « If this card would be destroyed by a card effect, you can banish 1 … from your GY instead » : jamais au combat (Laval the Greater) */
        GRAVE_BANISH_SUBSTITUTE_VS_EFFECT,
        /** « if [filtre] monster(s) you control would be destroyed by a card effect, you can banish THIS card from your GY instead » (Void Seer) */
        BANISH_SELF_INSTEAD_OF_EFFECT,
        /** « if this card would be destroyed by your opponent's card effect, you can discard 1 card instead » (Clear Vice Dragon) */
        DISCARD_INSTEAD_OF_OPPONENT_EFFECT,
        /**
         * au Cimetière : peut être banni comme 1 des monstres d'une Invocation Rituelle (Djinn) ; son effet de clé
         * « ritual_used » est alors appliqué, avec le Monstre Rituel en cible
         */
        RITUAL_FROM_GRAVEYARD,
        /** son contrôleur n'est pas affecté par les effets de « Clear World » (lu par la carte Clear World) ; filtre : cette carte */
        IGNORES_CLEAR_WORLD,
        /** « You can only Synchro Summon "X" once per turn » : une Invocation Synchro d'une carte de ce nom par joueur et par tour. */
        SYNCHRO_SUMMON_ONCE_PER_TURN_BY_NAME,
        /** Aucun joueur ne peut Invoquer par Synchro (Discord). */
        NO_SYNCHRO_SUMMONS,
        /** les dommages d'effet que son contrôleur subirait deviennent 1 Compteur sur ce monstre (Black-Winged Dragon) */
        EFFECT_DAMAGE_BECOMES_COUNTER,
        /** les monstres concernés ne peuvent pas être ciblés par des effets de monstre (Ritual Cage) */
        CANNOT_BE_TARGETED_BY_MONSTERS,
        /** les monstres concernés ne peuvent pas être détruits par des effets de monstre (Ritual Cage) */
        CANNOT_BE_DESTROYED_BY_MONSTERS,
        /** les monstres détruits au combat PAR un monstre concerné vont au-dessus du Deck de leur propriétaire (Ritual of Destruction) */
        BATTLE_VICTIMS_TO_DECK_TOP,
        /** un monstre Sacrifié accepté par le filtre compte pour 2 quand on Invoque un Niveau 7 ou plus (Advance Force) */
        DOUBLE_TRIBUTE_FOR_HIGH,
        /** Saqlifice : le monstre équipé par cette carte compte pour 2 Sacrifices pour les monstres acceptés par le filtre */
        EQUIP_DOUBLE_TRIBUTE,
        /** Qliphort Invoqué sans Sacrifice ou Spécialement : son Niveau devient 4 */
        LEVEL_BECOMES_FOUR,
        /** « If this card is Normal Summoned without Tributing, its Level becomes 4 » (Performapal Drummerilla) : comme LEVEL_BECOMES_FOUR, mais l'écran propose toujours l'Invocation sans Sacrifice */
        LEVEL_BECOMES_FOUR_IF_FREE,
        /** Laser Qlip : les Invocations Normales des monstres acceptés par le filtre ne peuvent pas être annulées */
        NORMAL_SUMMONS_OF_CANNOT_BE_NEGATED,
        /**
         * Qliphort : insensible aux effets ACTIVÉS des monstres dont le Niveau/Rang d'origine est inférieur au Niveau actuel
         * de la carte (le filtre dit quand : Invoquée Normalement / Posée)
         */
        UNAFFECTED_BY_LOWER_LEVEL_ACTIVATIONS,
        /** règle de la carte : pas d'Invocation Spéciale depuis la main (The Big Saturn) */
        CANNOT_BE_SPECIAL_SUMMONED_FROM_HAND,
        /** règle de la carte : la procédure « by banishing … from your Deck » (Malefic Blue-Eyes White Dragon) */
        PROCEDURE_BANISHES_FROM_DECK,
        /** règle de la carte : la procédure RENVOIE ses matériels en main (Mist Condor) ; compteur « returned » = 1 */
        PROCEDURE_RETURNS_TO_HAND,
        /** règle du Monstre Rituel : Invocable par Rituel seulement par une carte acceptée par le filtre (Garlandolf) */
        RITUAL_ONLY_BY,
        /** règle de la carte : à son Invocation Normale, aucune carte ni effet ne peut être activé (Obelisk) */
        NO_ACTIVATION_ON_NORMAL_SUMMON,
        /** Sans Magie de Terrain face recto, le Terrain est traité comme « Necrovalley » : le nom seul, pas ses effets (Gravekeeper's Priestess). */
        FIELD_TREATED_AS_NECROVALLEY,
        /** Les monstres visés deviennent de Type Reptile (Reptilianne Rage). */
        TREATED_AS_REPTILE,
        /** Les monstres visés deviennent de Type Dragon (Buster Dragon). */
        TREATED_AS_DRAGON,
        /** « If this face-up card would be destroyed, you can discard 1 … instead » : filtre des cartes de la main (Gravekeeper's Visionary). */
        MAY_DISCARD_INSTEAD,
        /** La procédure de la main Sacrifie des monstres des deux Terrains (Reptilianne Vaskii). */
        PROCEDURE_TRIBUTES_EITHER_FIELD,
        /** règle de la carte comme Matériel : le Synchro obtenu gagne 300 ATK (Flare Resonator) */
        SYNCHRO_BONUS_ATK_300,
        /** règle du Matériel : 1 fois par tour le Synchro n'est pas détruit au combat, puis perd 400 ATK/DEF (Trust Guardian) */
        SYNCHRO_GUARD,
        /** règle du Matériel : l'autre Matériel est 1 monstre de la main ; le Synchro est annulé et banni en partant (Eccentric Boy) */
        SYNCHRO_HAND_PARTNER,
        /** règle du Matériel : à l'Invocation du Synchro, l'adversaire n'active ni carte ni effet (Kogarashi) */
        SYNCHRO_SILENCES,
        /** règle du Matériel : l'Invocation Synchro qui l'utilise ne peut pas être annulée (Junk Giant) */
        SYNCHRO_UNNEGATABLE,
        /** face recto : l'adversaire ne peut attaquer qu'avec 1 seul monstre par Battle Phase (Masked HERO Divine Wind) ; filtre non utilisé */
        OPPONENT_ONE_ATTACKER,
        /** Matériel de Synchro : le monstre Synchro gagne 500 ATK/DEF (Suanni) */
        SYNCHRO_BONUS_500,
        /** Matériel de Synchro : le monstre Synchro ne peut pas être détruit au combat (Bi'an) */
        SYNCHRO_BATTLE_GUARD,
        /** Matériel de Synchro : le monstre Synchro n'est pas affecté par les Pièges (Bixi) */
        SYNCHRO_TRAP_IMMUNE,
        /** Matériel de Synchro : le monstre Synchro n'est pas affecté par les Magies (Pulao) */
        SYNCHRO_SPELL_IMMUNE,
        /** « Possession of a Synchro Monster … that used this card as a Synchro Material cannot switch » (Taotie) */
        SYNCHRO_CONTROL_LOCKED,
        /** « If [filtre] would be destroyed, you can send this card to the GY instead » : un envoi sauve toute la destruction simultanée (Yang Zing Prana) */
        SENT_INSTEAD_OF_DESTRUCTION_GROUP,
        /** l'adversaire du contrôleur de la source ne peut pas Poser de monstre ; filtre non utilisé (Yang Zing Prana) */
        OPPONENT_CANNOT_SET_MONSTERS,
        // ---- TSHD / 2010, lot F ----
        /** règle de la carte elle-même : deux fois par tour non détruite au combat (Shield Wing) */
        TWICE_PER_TURN_BATTLE_INDESTRUCTIBLE,
        /** les monstres concernés : deux fois par tour non détruits, au combat OU par un effet, même décompte (Gagagashield) */
        TWICE_PER_TURN_INDESTRUCTIBLE,
        /** règle de la carte : les cartes choisies pour sa procédure doivent satisfaire {@code materials}, et elle-même peut en être (Machina Fortress) */
        PROCEDURE_CHECKS_CHOSEN,
        /** règle de la carte : avant la résolution d'un effet de monstre adverse qui la cible, regarder la main adverse et en défausser 1 (Machina Fortress) */
        LOOKS_AT_HAND_WHEN_TARGETED,
        /** « the other Synchro Material is 1 … in your hand » : filtre du partenaire (Malefic Parallel Gear) */
        SYNCHRO_PARTNER_FROM_HAND,
        /** ce monstre Matériel permet, sans l'imposer, qu'UN autre Matériel soit un monstre de la main (filtre : ce monstre) (Tatsunoko) */
        SYNCHRO_OPTIONAL_HAND_PARTNER,
        /** règle de la carte : le joueur qui a le moins de LP ne subit aucun dommage (Chicken Game) ; filtre non utilisé */
        LOWEST_LP_TAKES_NO_DAMAGE,
        /** carte d'Équipement : annule le premier effet adverse de chaque Battle Phase, puis l'équipé peut attaquer deux fois (Goddess Bow) */
        NEGATES_FIRST_OPPONENT_ACTIVATION_IN_BATTLE,
        /** ce Syntoniseur permet de prendre les non-Syntoniseurs dans la main (filtre : le Synchro ET la carte en main) (T.G. Cyber Magician) */
        SYNCHRO_NON_TUNERS_FROM_HAND,
        /** au lieu d'être détruite, on peut bannir 1 Magie d'Équipement de son Cimetière (Life Stream Dragon) ; filtre non utilisé */
        EQUIP_GRAVE_BANISH_SUBSTITUTE,
        /** règle de la carte : au lieu de détruire un Monstre Rituel de son joueur, la bannir depuis le Cimetière (Hymn of Light) */
        GRAVE_SAVES_RITUALS,
        /** règle de la carte : aucune de ses Invocations ne peut être annulée (Sophia) ; filtre non utilisé */
        SUMMON_CANNOT_BE_NEGATED,
        /** règle de la carte : seule son Invocation PAR PENDULE ne peut pas être annulée (Mayosenju Daibak) ; filtre non utilisé */
        PENDULUM_SUMMON_CANNOT_BE_NEGATED,
        /** règle de la carte : « Cannot be Special Summoned, except by Pendulum Summon » ; filtre non utilisé */
        SPECIAL_SUMMONED_ONLY_BY_PENDULUM,
        /** règle de la carte : sa procédure bannit dans la main et/ou le Cimetière de son joueur (Infernoid) ; filtre non utilisé */
        PROCEDURE_BANISHES_HAND_OR_GRAVEYARD,
        /** les monstres concernés ne peuvent pas être détruits par les effets des monstres de l'adversaire (Soltite) */
        CANNOT_BE_DESTROYED_BY_OPPONENT_MONSTERS,
        /** l'adversaire ne peut rien activer en réponse à l'activation d'une carte concernée (Dance Princess of the Nekroz) */
        OPPONENT_CANNOT_RESPOND_TO_THIS_ACTIVATION,
        /** règle de la carte : comme Matériel Xyz, peut aussi compter comme Niveau 5 (Star Drawing) ; filtre non utilisé */
        MAY_BE_LEVEL_5_FOR_XYZ,
        /** Satellarknight Capella (« ce tour ») : les monstres acceptés peuvent compter Niveau 5 pour un Xyz à 3 Matériels ou plus. */
        LEVEL_5_FOR_XYZ_OF_THREE,
        /** ce tour, le joueur ne peut Invoquer Spécialement que par Invocation Xyz (Message in a Bottle) ; filtre non utilisé */
        CONTROLLER_SPECIAL_SUMMONS_ONLY_XYZ,
        /** règle de la carte : quittant le Terrain face recto, son contrôleur passe la Battle Phase de son prochain tour (Seigneurs Élémentaires) */
        SKIPS_NEXT_BATTLE_PHASE_WHEN_IT_LEAVES,
        /** procédure depuis la main en détachant des Matériels Xyz de vos monstres (Xyz Remora) ; filtre non utilisé */
        PROCEDURE_DETACHES,
        /** procédure qui bannit des monstres face recto de l'un ou l'autre Terrain (Sophia) ; filtre non utilisé */
        PROCEDURE_BANISHES_EITHER_FIELD,
        /** règle de la carte : son Invocation Normale ne peut pas être annulée (Dodger Dragon) */
        NORMAL_SUMMON_CANNOT_BE_NEGATED,
        /** l'adversaire du contrôleur n'active une Magie qu'en envoyant aussi 1 Magie de son Deck au Cimetière (Tyrant's Tantrum) */
        OPPONENT_SPELLS_SEND_DECK_SPELL,
        /** « the other Synchro Materials must be 2 … monsters in your hand » : filtre des deux partenaires (Mara of the Nordic Alfar) */
        TWO_SYNCHRO_PARTNERS_FROM_HAND,
        /** pendant que ce monstre attaque, son adversaire n'active aucune carte Magie / Piège (Frozen Fitzgerald) */
        LOCKS_SPELL_TRAPS_WHILE_ATTACKING,
        /** un monstre concerné, seul à devoir être détruit, peut l'être « à la place » en bannissant un du Cimetière (Archfiend Empress) */
        LONE_GRAVE_BANISH_SUBSTITUTE,
        /** un Piège-Monstre concerné, détruit par l'adversaire, est Posé à la place (Tiki Soul) */
        SET_INSTEAD_OF_DESTRUCTION,
        /** « All effect damage is halved » (Ghostrick Mansion) : les deux joueurs, une fois par exemplaire ; filtre non utilisé */
        HALVE_EFFECT_DAMAGE,
        /** « Each turn, 1 [filtre] monster you Normal Summon can be Summoned without Tributing » : une fois par tour et par exemplaire en S/T Zone */
        WAIVES_ONE_TRIBUTE_SUMMON_EACH_TURN,
        /** « If exactly 1 [filtre] monster (and no other cards) would be destroyed, you can send this card to the GY instead » : des deux côtés */
        SENT_INSTEAD_OF_ONE_DESTRUCTION,
        /** les cartes concernées ne sont pas détruites par leur propre effet (Earthbound Linewalker) */
        CONTROLLER_CANNOT_SPECIAL_SUMMON,
        /** Cette carte est bannie au lieu de quitter le Terrain à cause d'un effet adverse (Mine Mole). */
        BANISHED_WHEN_REMOVED_BY_OPPONENT,
        NOT_DESTROYED_BY_OWN_EFFECT,
        /** Magie/Piège face recto : si le monstre concerné est seul détruit, elle peut être envoyée au Cimetière à sa place (Pyramid of Wonders) */
        SENT_INSTEAD_OF_LONE_MONSTER,
        /** les monstres concernés ne peuvent pas être ciblés par des effets de Piège (Jurrac Titano) */
        CANNOT_BE_TARGETED_BY_TRAPS,
        /** les monstres concernés ne peuvent pas être ciblés par les Pièges de l'adversaire de leur contrôleur (Vylon Segment) */
        CANNOT_BE_TARGETED_BY_OPPONENT_TRAPS,
        /** … ne peuvent pas être ciblés par les effets des monstres Synchro (Meklord Fortress) */
        CANNOT_BE_TARGETED_BY_SYNCHRO,
        /** face recto en Attaque : l'adversaire subit les dommages d'effet de SES cartes que le contrôleur aurait subis (Draco-Equiste) */
        REFLECTS_EFFECT_DAMAGE,
        /** « Your opponent takes any effect damage you would have taken from their card effects, instead » (Number 14). */
        REFLECTS_OPPONENT_EFFECT_DAMAGE,
        /** les monstres détruits au combat PAR un monstre concerné vont au-dessous du Deck de leur propriétaire (Amazoness Trainee) */
        BATTLE_VICTIMS_TO_DECK_BOTTOM,
        /** règle de la carte : la procédure « by banishing … from your Extra Deck » (Malefic Stardust Dragon) */
        PROCEDURE_BANISHES_FROM_EXTRA,
        /** « You can Special Summon this card from your hand in face-up Defense Position » (Boost Warrior) */
        PROCEDURE_IN_DEFENSE,
        /** Une fois par tour, annule l'effet d'un Piège activé sur le Terrain adverse quand il se résout (ZW - Eagle Claw). */
        NEGATE_ONE_OPPONENT_TRAP_PER_TURN,
        NO_SPELL_TRAP_RESPONSE_TO_THIS_EFFECT,
        /** posé sur UN effet : l'adversaire ne peut activer aucune CARTE Magie/Piège en réponse ; les effets déjà face recto, si */
        OPPONENT_NO_SPELL_TRAP_CARD_RESPONSE,
        /** Flying "C". */
        CONTROLLER_CANNOT_XYZ_SUMMON,
        /** ce tour (« restrictThisTurn »), ce joueur ne peut Xyz Invoquer que par l'effet d'une Magie « Rank-Up-Magic » (Raidraptor - Necro Vulture) */
        CANNOT_XYZ_SUMMON_EXCEPT_RANK_UP,
        /** « When Synchro Summoned, cards and effects cannot be activated » (Star Eater). */
        NO_ACTIVATIONS_ON_ITS_SYNCHRO_SUMMON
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
    public interface TriggerWhen {
        boolean test(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e);

        /** Joueur qui active ce déclencheur (son maillon, ses cibles) : par défaut le contrôleur de la carte. */
        default int player(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) { return ctx.controller(); }

        /**
         * Déclencheur activé par un autre joueur que le contrôleur (EDOPro : EFFECT_FLAG_BOTH_SIDE / EVENT_PLAYER) :
         * Harpies' Hunting Ground (le joueur qui a Invoqué), Two-Man Cell Battle (le joueur du tour).
         */
        static TriggerWhen by(TriggerWhen when, java.util.function.ToIntBiFunction<EffectContext, com.ygocraft.engine.event.DuelEvent> who) {
            return new TriggerWhen() {
                public boolean test(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) { return when.test(ctx, e); }
                public int player(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) { return who.applyAsInt(ctx, e); }
            };
        }
    }

    /**
     * Coût d'attaque d'une carte (« This card requires a cost of … to attack ») : payé à la déclaration, sans chaîne.
     * {@code choices} (null = aucun choix) : cartes parmi lesquelles le joueur en choisit 1, lue par {@code pay} avec {@code target(0)}.
     */
    public record AttackCost(Condition canPay, java.util.function.Consumer<EffectContext> pay,
                             java.util.function.Function<EffectContext, List<CardInstance>> choices, String prompt) {
        public AttackCost(Condition canPay, java.util.function.Consumer<EffectContext> pay,
                          java.util.function.Function<EffectContext, List<CardInstance>> choices) {
            this(canPay, pay, choices, "ygocraft.select.tribute");
        }
    }

    /**
     * Taxe d'attaque d'une carte face recto sur le Terrain : {@code affected} est testé avec le contrôleur de cette carte ;
     * {@code canPay} / {@code pay} avec le joueur qui attaque comme « contrôleur » (c'est lui qui paie).
     */
    public record AttackTax(CardFilter affected, Condition canPay, java.util.function.Consumer<EffectContext> pay) {}

    /** « If this card would be destroyed by battle, destroy &lt;cette carte&gt; instead » : la carte à détruire à la place (null = aucune). */
    public interface BattleSubstitute {
        com.ygocraft.engine.state.CardInstance pick(EffectContext ctx);
        /** Toutes les cartes détruites à la place (Koa'ki Meiru War Arms) : par défaut aucune autre que {@link #pick}. */
        default List<com.ygocraft.engine.state.CardInstance> others(EffectContext ctx) { return List.of(); }
    }

    /** {@code ctx} = contexte du maillon (source, contrôleur, cibles) ; vrai si l'effet détruirait un Piège de {@code player}. */
    public interface TrapThreat { boolean test(EffectContext ctx, int player); }

    /**
     * « Effet qui détruirait un monstre du Terrain » (My Body as a Shield). {@code ctx} = contexte du maillon (source,
     * contrôleur, cibles) ; {@code below} = le maillon auquel il répond (null s'il n'y en a pas).
     */
    public interface MonsterThreat {
        boolean test(EffectContext ctx, com.ygocraft.engine.chain.ChainLink below);

        /** Détruit des monstres non ciblés (Dark Hole, Mirror Force…) : il y a au moins un monstre sur le Terrain. */
        MonsterThreat ANY_MONSTER = (ctx, below) -> !ctx.state().monstersOnField().isEmpty();
        /** Détruit ses cibles : l'une d'elles est un monstre du Terrain (Raigeki Break, Blast with Chain…). */
        MonsterThreat TARGETED_MONSTER = (ctx, below) -> ctx.targets().stream()
                .anyMatch(c -> c != null && c.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE);
        /**
         * Annule puis détruit : l'activation annulée est un effet de monstre sur le Terrain, ou (sans maillon en dessous)
         * l'Invocation annulée est celle d'un monstre (Solemn Judgment, Horn of Heaven, Gravekeeper's Watcher…).
         */
        MonsterThreat NEGATED_MONSTER = (ctx, below) -> below != null
                ? below.source().zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE : !ctx.beingSummoned().isEmpty();
    }

    /**
     * « Effet qui inflige des dommages » (catégorie de l'effet, connue dès son activation) : {@code ctx} = contexte du
     * maillon (source, contrôleur, cibles) ; vrai si la résolution infligerait des dommages à {@code player}. Sert à
     * Barrel Behind the Door et Trap of Board Eraser ; vérifié par le fuzz (tout maillon qui inflige des dommages le déclare).
     */
    public interface DamageThreat {
        DamageThreat OPPONENT = (ctx, p) -> p == ctx.opponent();
        DamageThreat CONTROLLER = (ctx, p) -> p == ctx.controller();
        DamageThreat BOTH = (ctx, p) -> true;
        boolean test(EffectContext ctx, int player);
    }

    /**
     * Observateur sans chaîne : appelé pour chaque événement pendant que {@code ctx.source()} est face recto sur le Terrain
     * et que ses effets ne sont pas annulés (compteurs : Great Dezard, Mucus Yolk). Ne doit rien demander aux joueurs.
     */
    /**
     * Entretien obligatoire « durant chaque End Phase, … » : fait au début de la End Phase SANS maillon (on ne peut pas y
     * répondre), questions comprises, et même si les effets de la carte sont annulés (EDOPro : REASON_RULE, CANNOT_DISABLE).
     */
    public record EndPhaseDuty(Resolution duty) implements EventListener {
        @Override public void on(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) { }
    }

    /** Entretien « once per turn, during your Standby Phase » : comme {@link EndPhaseDuty}, sans maillon et même annulé. */
    public record StandbyDuty(Resolution duty) implements EventListener {
        @Override public void on(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) { }
    }

    public interface EventListener {
        void on(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e);

        /** Appelé une fois par lot d'événements arrivés ensemble ; par défaut, {@link #on} pour chacun. */
        default void onAll(EffectContext ctx, List<com.ygocraft.engine.event.DuelEvent> events) {
            for (com.ygocraft.engine.event.DuelEvent e : events) on(ctx, e);
        }

        /** Observateur qui réagit une seule fois à tout un lot (envois ou Invocations simultanés : Fatal Abacus, Kotodama). */
        static EventListener batch(java.util.function.BiConsumer<EffectContext, List<com.ygocraft.engine.event.DuelEvent>> f) {
            return new EventListener() {
                public void on(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) { f.accept(ctx, List.of(e)); }
                public void onAll(EffectContext ctx, List<com.ygocraft.engine.event.DuelEvent> events) { f.accept(ctx, events); }
            };
        }

        /** Observateur qui agit même quand les effets de la carte sont annulés (compte de tours, EDOPro : CANNOT_DISABLE). */
        default boolean evenIfNegated() { return false; }

        static EventListener evenIfNegated(EventListener l) {
            return new EventListener() {
                public void on(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) { l.on(ctx, e); }
                public void onAll(EffectContext ctx, List<com.ygocraft.engine.event.DuelEvent> events) { l.onAll(ctx, events); }
                public boolean evenIfNegated() { return true; }
            };
        }

        /** Comme {@link #alsoJustSentToGraveyard}, mais aussi depuis la main (Hysteric Sign : « sent there from the hand or field »). */
        default boolean alsoSentFromHand() { return false; }

        static EventListener alsoSentFromHandOrField(EventListener l) {
            return new EventListener() {
                public void on(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) { l.on(ctx, e); }
                public boolean alsoJustSentToGraveyard() { return true; }
                public boolean alsoSentFromHand() { return true; }
            };
        }

        /** Appelé aussi pour le lot où la carte vient de quitter le Terrain, où qu'elle aille (EDOPro : EVENT_LEAVE_FIELD continu). */
        default boolean alsoJustLeftField() { return false; }

        static EventListener alsoJustLeftField(EventListener l) {
            return new EventListener() {
                public void on(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) { l.on(ctx, e); }
                public boolean alsoJustLeftField() { return true; }
            };
        }

        /** Appelé aussi pour le lot où la carte vient d'aller du Terrain au Cimetière (EDOPro : EVENT_TO_GRAVE continu). */
        default boolean alsoJustSentToGraveyard() { return false; }

        static EventListener alsoJustSentToGraveyard(EventListener l) {
            return new EventListener() {
                public void on(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) { l.on(ctx, e); }
                public void onAll(EffectContext ctx, List<com.ygocraft.engine.event.DuelEvent> events) { l.onAll(ctx, events); }
                public boolean alsoJustSentToGraveyard() { return true; }
            };
        }
    }

    /** Effet appliqué après un combat où cette carte ({@code ctx.source()}) a été attaquée par {@code attacker}. */
    public interface AfterBeingAttacked { void apply(EffectContext ctx, CardInstance attacker); }

    /**
     * Monstre « Cannot be Normal Summoned/Set » : il ne peut pas être Invoqué Normalement ni Posé. Si {@code materials}
     * n'est pas null, il peut être Invoqué Spécialement depuis la main en sacrifiant des monstres que vous contrôlez qui
     * le satisfont (ex. Gate Guardian) — {@code ctx.source()} = le monstre à Invoquer.
     */
    /** Procédure « sans matériel » : la condition seule. L'écran ne demande alors aucun monstre (marqueur {@code PROCEDURE} à {@code PICK_NOTHING}). */
    public record NoMaterials(Condition when) implements java.util.function.BiPredicate<EffectContext, List<CardInstance>> {
        @Override public boolean test(EffectContext ctx, List<CardInstance> mats) { return mats.isEmpty() && when.test(ctx); }
    }

    /** Matériels d'un Kaiju : aucun (condition {@code own}) ou 1 monstre adverse. */
    public record OwnFieldOrTribute(Condition own) implements java.util.function.BiPredicate<EffectContext, List<CardInstance>> {
        @Override public boolean test(EffectContext ctx, List<CardInstance> mats) {
            return mats.isEmpty() ? own.test(ctx) : mats.size() == 1;
        }
    }

    public record SummonProcedure(java.util.function.BiPredicate<EffectContext, List<CardInstance>> materials, boolean alsoNormalSummonable,
                                  int banishCount, CardFilter banishFilter, boolean selectsMaterials, boolean toOpponentField,
                                  List<CardFilter> banishEach, boolean banishMore, boolean sends, boolean attackOnly, int lpCost) {
        /** Sans coût en LP. */
        public SummonProcedure(java.util.function.BiPredicate<EffectContext, List<CardInstance>> materials, boolean alsoNormalSummonable,
                               int banishCount, CardFilter banishFilter, boolean selectsMaterials, boolean toOpponentField,
                               List<CardFilter> banishEach, boolean banishMore, boolean sends, boolean attackOnly) {
            this(materials, alsoNormalSummonable, banishCount, banishFilter, selectsMaterials, toOpponentField, banishEach, banishMore, sends, attackOnly, 0);
        }

        /** « You can pay N LP to Special Summon this card (from your hand) when … », sans matériel (Andro Sphinx). */
        public static SummonProcedure payingLp(int lp, Condition condition) {
            return new SummonProcedure(new NoMaterials(condition.and(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= lp)),
                    true, 0, null, false, false, List.of(), false, false, false, lp);
        }

        public SummonProcedure(java.util.function.BiPredicate<EffectContext, List<CardInstance>> materials, boolean alsoNormalSummonable,
                               int banishCount, CardFilter banishFilter, boolean selectsMaterials, boolean toOpponentField,
                               List<CardFilter> banishEach, boolean banishMore) {
            this(materials, alsoNormalSummonable, banishCount, banishFilter, selectsMaterials, toOpponentField, banishEach, banishMore, false, false);
        }

        /** « …by sending A and B (you control / in your hand) to the GY » : une carte de son Terrain ou de sa main par filtre (Uria, Hamon). */
        public static SummonProcedure sendingEach(CardFilter... filters) {
            SummonProcedure p = banishingEach(filters);
            return new SummonProcedure(p.materials, false, p.banishCount, p.banishFilter, false, false, p.banishEach, false, true, false);
        }

        /** « …by discarding N cards » : une carte de la main par filtre, avec la règle PROCEDURE_DISCARDS (The Tricky) ; Invocation Normale permise. */
        public static SummonProcedure discardingEach(CardFilter... filters) {
            SummonProcedure p = banishingEach(filters);
            return new SummonProcedure(p.materials, true, p.banishCount, p.banishFilter, false, false, p.banishEach, false, true, false);
        }

        /** Sans exigence « un de chaque » ({@code banishEach} vide). */
        public SummonProcedure(java.util.function.BiPredicate<EffectContext, List<CardInstance>> materials, boolean alsoNormalSummonable,
                               int banishCount, CardFilter banishFilter, boolean selectsMaterials, boolean toOpponentField) {
            this(materials, alsoNormalSummonable, banishCount, banishFilter, selectsMaterials, toOpponentField, List.of(), false);
        }

        /**
         * « …by banishing 1 LIGHT and 1 DARK monster from your GY » : un monstre par filtre, tous différents (Chaos Emperor
         * Dragon, Black Luster Soldier…). Les cartes sont demandées ensuite, la sélection est validée par {@link #eachMatched}.
         */
        public static SummonProcedure banishingEach(CardFilter... filters) {
            CardFilter any = (ctx, c) -> { for (CardFilter f : filters) if (f.test(ctx, c)) return true; return false; };
            return new SummonProcedure((ctx, mats) -> mats.isEmpty(), false, filters.length, any, false, false, List.of(filters), false);
        }

        /** Les cartes {@code chosen} peuvent-elles remplir chacune un filtre {@code banishEach} (un par carte) ? */
        public boolean eachMatched(EffectContext ctx, List<CardInstance> chosen) {
            return banishEach.isEmpty() || assign(ctx, chosen, 0, new boolean[chosen.size()]);
        }

        private boolean assign(EffectContext ctx, List<CardInstance> chosen, int i, boolean[] used) {
            if (i == banishEach.size()) return true;
            for (int k = 0; k < chosen.size(); k++)
                if (!used[k] && banishEach.get(i).test(ctx, chosen.get(k))) {
                    used[k] = true;
                    if (assign(ctx, chosen, i + 1, used)) return true;
                    used[k] = false;
                }
            return false;
        }

        public SummonProcedure(java.util.function.BiPredicate<EffectContext, List<CardInstance>> materials, boolean alsoNormalSummonable,
                               int banishCount, CardFilter banishFilter, boolean selectsMaterials) {
            this(materials, alsoNormalSummonable, banishCount, banishFilter, selectsMaterials, false);
        }

        public SummonProcedure(java.util.function.BiPredicate<EffectContext, List<CardInstance>> materials, boolean alsoNormalSummonable) {
            this(materials, alsoNormalSummonable, 0, null, false);
        }

        /** « Must be Special Summoned (from your hand) to your opponent's field by Tributing … they control » (Lava Golem). */
        public static SummonProcedure toOpponentField(java.util.function.BiPredicate<EffectContext, List<CardInstance>> materials) {
            return new SummonProcedure(materials, false, 0, null, false, true);
        }

        /**
         * « You can Special Summon this card (from your hand) to your opponent's field in Attack Position, by Tributing 1
         * monster they control. If your opponent controls a … monster, you can Special Summon this card (from your hand) in
         * Attack Position » (Kaiju) : aucun Matériel = sur son propre Terrain ({@code own}), 1 = Sacrifice chez l'adversaire.
         */
        public static SummonProcedure kaiju(Condition own) {
            return new SummonProcedure(new OwnFieldOrTribute(own), true, 0, null, false, true, List.of(), false, false, true);
        }

        /** « Special Summoned by selecting 1 face-up … » : le monstre choisi reste sur le Terrain (Gradius' Option). */
        public static SummonProcedure selecting(java.util.function.BiPredicate<EffectContext, List<CardInstance>> materials) {
            return new SummonProcedure(materials, false, 0, null, true);
        }

        /** « …by banishing any number of X from your GY » : {@code min} ou plus (nombre lu par {@code banishedForSummon}, Megarock Dragon). */
        public static SummonProcedure sendingAtLeast(int min, CardFilter filter) {
            return new SummonProcedure((ctx, mats) -> mats.isEmpty(), false, min, filter, false, false, List.of(), true, true, false);
        }

        /** « … by banishing N or more … » : au moins {@code min}. */
        public static SummonProcedure banishingAtLeast(int min, CardFilter filter) {
            return new SummonProcedure((ctx, mats) -> mats.isEmpty(), false, min, filter, false, false, List.of(), true);
        }

        /** « Must be Special Summoned (from your hand) by banishing N … from your GY » : les cartes sont demandées ensuite. */
        public static SummonProcedure banishing(int count, CardFilter filter) {
            return new SummonProcedure((ctx, mats) -> mats.isEmpty(), false, count, filter, false);
        }

        /**
         * « You can discard monster(s) whose total Levels equal N or more » (Machina Fortress) : cartes de la main (la carte
         * elle-même comprise), sans carte superflue. Avec les règles PROCEDURE_DISCARDS et PROCEDURE_CHECKS_CHOSEN.
         */
        public static SummonProcedure discardingLevels(int total, CardFilter filter) {
            return new SummonProcedure((ctx, mats) -> mats.stream().mapToInt(ctx::level).sum() >= total, true, 1,
                    (ctx, c) -> c.zone() == com.ygocraft.engine.state.ZoneType.HAND && filter.test(ctx, c), false, false, List.of(), true, true, false);
        }

        public static final SummonProcedure NONE = new SummonProcedure(null);

        public SummonProcedure(java.util.function.BiPredicate<EffectContext, List<CardInstance>> materials) { this(materials, false); }
    }
}
