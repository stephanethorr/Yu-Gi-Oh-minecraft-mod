package com.ygocraft.mod.api;

import com.ygocraft.engine.effect.CardScriptRegistry;

/**
 * Entrypoint Fabric {@code ygocraft:card_scripts} : permet à n'importe quel mod/addon de
 * fournir des scripts d'effets pour ses propres cartes (définies en datapack).
 *
 * <pre>
 * "entrypoints": { "ygocraft:card_scripts": ["com.example.MyCardScripts"] }
 * </pre>
 */
@FunctionalInterface
public interface CardScriptProvider {
    void registerScripts(CardScriptRegistry registry);
}
