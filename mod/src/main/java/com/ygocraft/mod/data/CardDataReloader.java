package com.ygocraft.mod.data;

import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.duel.DuelManager;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.reloader.SimpleReloadListener;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.Reader;
import java.util.Map;

/**
 * Charge toutes les cartes et extensions des datapacks ({@code data/<ns>/ygocraft/sets|cards/*.json}).
 * La lecture/le parsing se font sur l'exécuteur de préparation (hors thread serveur) ; seule la
 * publication du nouveau catalogue (une affectation) a lieu sur le thread serveur.
 * Une erreur dans un fichier est journalisée et le fichier ignoré : un datapack cassé ne bloque pas le serveur.
 */
public final class CardDataReloader extends SimpleReloadListener<InMemoryCardCatalog> {
    private static volatile InMemoryCardCatalog catalog = InMemoryCardCatalog.builder().build();

    public static InMemoryCardCatalog catalog() { return catalog; }

    public static void register() {
        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(
                Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "cards"), new CardDataReloader());
    }

    @Override
    protected InMemoryCardCatalog prepare(PreparableReloadListener.SharedState state) {
        ResourceManager rm = state.resourceManager();
        InMemoryCardCatalog.Builder b = InMemoryCardCatalog.builder();
        int files = 0;
        for (Map.Entry<Identifier, Resource> e : rm.listResources("ygocraft/sets", id -> id.getPath().endsWith(".json")).entrySet()) {
            try (Reader r = e.getValue().openAsReader()) {
                b.set(CardJsonParser.parseSet(r, e.getKey().toString()));
                files++;
            } catch (Exception ex) {
                YgoCraftMod.LOG.error("Invalid set file {}: {}", e.getKey(), ex.getMessage());
            }
        }
        for (Map.Entry<Identifier, Resource> e : rm.listResources("ygocraft/cards", id -> id.getPath().endsWith(".json")).entrySet()) {
            try (Reader r = e.getValue().openAsReader()) {
                var parsed = CardJsonParser.parseCards(r, e.getKey().toString());
                parsed.cards().forEach(b::card);
                parsed.printings().forEach(b::printing);
                files++;
            } catch (Exception ex) {
                YgoCraftMod.LOG.error("Invalid card file {}: {}", e.getKey(), ex.getMessage());
            }
        }
        InMemoryCardCatalog built = b.build();
        YgoCraftMod.LOG.info("YGOCraft: loaded {} cards in {} sets from {} files", built.size(), built.sets().size(), files);
        return built;
    }

    @Override
    protected void apply(InMemoryCardCatalog prepared, PreparableReloadListener.SharedState state) {
        catalog = prepared;
        DuelManager.get().setCardRepository(prepared);
    }
}
