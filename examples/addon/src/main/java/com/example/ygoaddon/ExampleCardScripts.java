package com.example.ygoaddon;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.mod.api.CardScriptProvider;

/** Le comportement des cartes du datapack de l'add-on (entrypoint {@code ygocraft:card_scripts}). */
public final class ExampleCardScripts implements CardScriptProvider {
    @Override
    public void registerScripts(CardScriptRegistry registry) {
        // Petite Aubaine : piochez 1 carte.
        registry.register(SimpleScript.of(990000001L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()).drawsCards("activate"));
    }
}
