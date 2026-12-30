package com.ygocraft.mod.data;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterJsonParser;
import com.ygocraft.core.booster.RarityDefinition;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Charge cartes, extensions, raretés et boosters des datapacks ({@code data/<ns>/ygocraft/...}).
 * Lecture/parsing hors thread serveur ; seule la publication (une affectation) a lieu sur le thread serveur.
 * Un fichier invalide est journalisé et ignoré : un datapack cassé ne bloque jamais le serveur.
 */
public final class CardDataReloader extends SimpleReloadListener<CardDataReloader.GameData> {

    /**
     * Toutes les données de jeu issues des datapacks, publiées d'un bloc. {@code cardFiles} = contenu brut de chaque
     * fichier de cartes (identifiant → octets), envoyé aux clients qui ne l'ont pas (voir CardSyncServer).
     */
    public record GameData(InMemoryCardCatalog catalog, Map<String, RarityDefinition> rarities,
                           Map<String, BoosterDefinition> boosters, Map<String, byte[]> cardFiles,
                           com.ygocraft.core.rules.Banlist banlist) {}

    private static volatile GameData data = new GameData(InMemoryCardCatalog.builder().build(), Map.of(), Map.of(), Map.of(),
            com.ygocraft.core.rules.Banlist.NONE);

    public static GameData data() { return data; }

    /** Extensions dont une carte à effet n'a pas encore de script : verrouillées quelle que soit la date (version de test). */
    private static volatile java.util.Set<String> incompleteSets = java.util.Set.of();

    public static java.util.Set<String> incompleteSets() { return incompleteSets; }
    public static InMemoryCardCatalog catalog() { return data.catalog(); }

    public static void register() {
        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(
                Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "cards"), new CardDataReloader());
    }

    @Override
    protected GameData prepare(PreparableReloadListener.SharedState state) {
        ResourceManager rm = state.resourceManager();
        InMemoryCardCatalog.Builder b = InMemoryCardCatalog.builder();
        int files = 0;
        for (Map.Entry<Identifier, Resource> e : list(rm, "ygocraft/sets").entrySet()) {
            try (Reader r = e.getValue().openAsReader()) {
                b.set(CardJsonParser.parseSet(r, e.getKey().toString()));
                files++;
            } catch (Exception ex) {
                YgoCraftMod.LOG.error("Invalid set file {}: {}", e.getKey(), ex.getMessage());
            }
        }
        Map<String, byte[]> cardFiles = new LinkedHashMap<>();
        for (Map.Entry<Identifier, Resource> e : list(rm, "ygocraft/cards").entrySet()) {
            try (java.io.InputStream in = e.getValue().open()) {
                byte[] raw = in.readAllBytes();                       // gardé tel quel : envoyé aux clients qui ne l'ont pas
                var parsed = CardJsonParser.parseCards(new java.io.StringReader(new String(raw, java.nio.charset.StandardCharsets.UTF_8)),
                        e.getKey().toString());
                parsed.cards().forEach(b::card);
                parsed.printings().forEach(b::printing);
                parsed.names().forEach(b::names);
                parsed.texts().forEach(b::texts);
                cardFiles.put(e.getKey().toString(), raw);
                files++;
            } catch (Exception ex) {
                YgoCraftMod.LOG.error("Invalid card file {}: {}", e.getKey(), ex.getMessage());
            }
        }
        Map<String, RarityDefinition> rarities = new HashMap<>();
        for (Map.Entry<Identifier, Resource> e : list(rm, "ygocraft/rarities").entrySet()) {
            try (Reader r = e.getValue().openAsReader()) {
                rarities.putAll(BoosterJsonParser.parseRarities(r));
                files++;
            } catch (Exception ex) {
                YgoCraftMod.LOG.error("Invalid rarity file {}: {}", e.getKey(), ex.getMessage());
            }
        }
        Map<String, BoosterDefinition> boosters = new LinkedHashMap<>();
        for (Map.Entry<Identifier, Resource> e : list(rm, "ygocraft/boosters").entrySet()) {
            String id = idOf(e.getKey(), "ygocraft/boosters/");
            try (Reader r = e.getValue().openAsReader()) {
                boosters.put(id, BoosterJsonParser.parseBooster(id, r));
                files++;
            } catch (Exception ex) {
                YgoCraftMod.LOG.error("Invalid booster file {}: {}", e.getKey(), ex.getMessage());
            }
        }
        var banlist = com.ygocraft.core.rules.Banlist.NONE;
        for (Map.Entry<Identifier, Resource> e : list(rm, "ygocraft/banlists").entrySet()) {
            try (Reader r = e.getValue().openAsReader()) {
                java.util.List<String> warnings = new java.util.ArrayList<>();
                banlist = banlist.merge(com.ygocraft.core.config.ServerConfigParser.parseBanlist(r, warnings));
                warnings.forEach(w -> YgoCraftMod.LOG.warn("{}: {}", e.getKey(), w));
                files++;
            } catch (Exception ex) {
                YgoCraftMod.LOG.error("Invalid banlist file {}: {}", e.getKey(), ex.getMessage());
            }
        }
        InMemoryCardCatalog built = b.build();
        YgoCraftMod.LOG.info("YGOCraft: loaded {} cards in {} sets, {} rarities, {} boosters from {} files",
                built.size(), built.sets().size(), rarities.size(), boosters.size(), files);
        var missing = com.ygocraft.core.rules.SetCompleteness.missingScripts(built, YgoCraftMod.SCRIPTS::has);
        missing.forEach((set, n) -> YgoCraftMod.LOG.warn("YGOCraft: set {} is not finished ({} effect cards without script): locked", set, n));
        incompleteSets = java.util.Set.copyOf(missing.keySet());
        return new GameData(built, Map.copyOf(rarities), Map.copyOf(boosters), Map.copyOf(cardFiles), banlist);
    }

    @Override
    protected void apply(GameData prepared, PreparableReloadListener.SharedState state) {
        data = prepared;
        DuelManager.get().setCardRepository(prepared.catalog());
    }

    private static Map<Identifier, Resource> list(ResourceManager rm, String dir) {
        return rm.listResources(dir, id -> id.getPath().endsWith(".json"));
    }

    /** {@code ygocraft:ygocraft/boosters/lob_classic.json} → {@code ygocraft:lob_classic}. */
    private static String idOf(Identifier file, String prefix) {
        String path = file.getPath();
        return file.getNamespace() + ":" + path.substring(prefix.length(), path.length() - ".json".length());
    }
}
