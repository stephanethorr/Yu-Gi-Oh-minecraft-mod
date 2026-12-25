package com.ygocraft.mod.client.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Données de cartes pour l'affichage côté client (noms et textes traduits).
 * Sources : fichiers embarqués dans le .jar du mod, puis fichiers envoyés par le serveur (extensions de datapacks),
 * gardés dans un cache disque par empreinte (voir CardSyncClient).
 */
public final class ClientCardData {
    private ClientCardData() {}

    /** Infos affichables d'une carte, dans la langue du joueur (repli sur l'anglais). {@code level} = Niveau, Rang ou Note Lien. */
    public record CardInfo(long id, String name, String text, String kind, String subtype, String attribute,
                           String race, int level, int atk, int def, String rarity, boolean pendulum) {
        public boolean isMonster() { return "monster".equals(kind); }
        public boolean isPendulum() { return pendulum; }
        public boolean gemini() { return isMonster() && ability(id, "gemini"); }
        public boolean tuner() { return isMonster() && ability(id, "tuner"); }
        /** Monstre qui ne peut pas être Invoqué Normalement (Extra Deck, Rituel). */
        public boolean needsSpecialProcedure() {
            return isMonster() && java.util.Set.of("fusion", "synchro", "xyz", "link", "ritual").contains(subtype);
        }
    }

    private static synchronized boolean ability(long id, String name) {
        if (raw == null) load();
        JsonObject c = raw.get(id);
        return c != null && c.has("abilities") && c.getAsJsonArray("abilities").contains(new com.google.gson.JsonPrimitive(name));
    }

    private static Map<Long, JsonObject> raw;
    private static final Map<Long, CardInfo> cache = new HashMap<>();
    private static String cachedLang = "";

    public static synchronized CardInfo get(long id, String languageCode) {
        if (raw == null) load();
        String lang = languageCode.toLowerCase(Locale.ROOT).split("_")[0];
        if (!lang.equals(cachedLang)) { cache.clear(); cachedLang = lang; }
        return cache.computeIfAbsent(id, k -> {
            JsonObject c = raw.get(k);
            return c == null ? null : toInfo(c, lang);
        });
    }

    /** Cartes dont le nom (ou l'identifiant) contient {@code query}, pour les listes de {@code /ygo config}. */
    public static synchronized java.util.List<CardInfo> search(String query, String languageCode, int limit) {
        if (raw == null) load();
        String q = query.toLowerCase(Locale.ROOT).trim();
        if (q.isEmpty()) return java.util.List.of();
        return raw.keySet().stream().map(id -> get(id, languageCode))
                .filter(c -> c != null && (c.name().toLowerCase(Locale.ROOT).contains(q) || String.valueOf(c.id()).startsWith(q)))
                .sorted(java.util.Comparator.comparing(CardInfo::name)).limit(limit).toList();
    }

    /** Advance Force : un monstre de Niveau 5+ compte pour 2 quand on Invoque un Niveau 7+ (le serveur le revérifie). */
    public static synchronized boolean doublesHighTributes(long id) {
        return englishText(id).contains("You can Tribute 1 Level 5 or higher monster to Tribute Summon");
    }

    /** Monstre « Cannot be Normal Summoned/Set » (d'après le texte anglais) : affichage des bons boutons seulement. */
    public static synchronized boolean cannotNormalSummon(long id) {
        String en = englishText(id);
        return en.contains("cannot be Normal Summoned") || en.contains("Cannot be Normal Summoned");
    }

    /** « Cannot be Normal Summoned (but can be Normal Set) » (Mystic Swordsman LV4) : seule la Pose est proposée. */
    public static synchronized boolean normalSetOnly(long id) { return englishText(id).contains("can be Normal Set"); }

    /** Fusion « Special Summoned (from your Extra Deck) by banishing the above cards you control » (canons X-Y-Z), sans Polymerization. */
    public static synchronized boolean contactFusion(long id) {
        return englishText(id).contains("by banishing the above cards you control") || contactEitherField(id)
                || englishText(id).contains("by shuffling the above cards you control into the Deck")                       // Neos
                || englishText(id).contains("by returning the above cards you control to the Deck");                        // Gaiodiaz
    }

    public static synchronized boolean handSynchroPartner(long id) {
        return englishText(id).contains("the other Synchro Material Monster is 1 monster in your hand");
    }

    /** … avec des matériels des deux Terrains envoyés au Cimetière (Chimeratech Fortress Dragon). */
    public static synchronized boolean contactEitherField(long id) {
        return englishText(id).contains("by sending the above cards from either field");
    }

    /** … et qui s'Invoque Spécialement depuis la main en sacrifiant des monstres (Gate Guardian, Larvae Moth…). */
    public static synchronized boolean tributeProcedure(long id) {
        String en = englishText(id);                       // Toon Mermaid : « Special Summoned (from your hand) », sans Sacrifice
        // Fushioh Richie (« … from your hand or your Deck by Tributing 1 "Great Dezard" ») : Invoqué par l'effet de Dezard
        return cannotNormalSummon(id) && (en.contains("by Tributing") || en.contains("Special Summoned (from your hand)"))
                && !en.contains("your Deck by Tributing") || banishingProcedure(id);
    }

    /** Lava Golem : Invoqué depuis la main sur le Terrain adverse en Sacrifiant des monstres de l'adversaire. */
    public static synchronized boolean opponentFieldProcedure(long id) {
        return englishText(id).contains("to your opponent's field by Tributing")
                || englishText(id).contains("to Special Summon this card to your opponent's side of the field");               // Alien Skull
    }

    /** Moisture Creature : peut être Invoqué par Sacrifice avec 3 monstres au lieu de 2 (le serveur le revérifie). */
    public static synchronized boolean mayTributeThree(long id) {
        return englishText(id).contains("by Tributing 3 monsters") || englishText(id).contains("You can Tribute 3 monsters to Tribute Summon");   // Gilford
    }

    /** Cloudian - Nimbusman : autant de Sacrifices EAU que voulu (le serveur le revérifie). */
    public static synchronized boolean mayTributeAnyNumber(long id) {
        return englishText(id).contains("Tribute any number of WATER monsters");
    }

    /** Ulevo, Meteo the Matchless, Xexex, Eternia : Invoqués seulement avec 3 Sacrifices, jamais Posés (le serveur le revérifie). */
    public static synchronized boolean mustTributeThree(long id) {
        return englishText(id).contains("must be Tribute Summoned by offering 3") || englishText(id).contains("must be Tribute Summoned by Tributing 3")
                || englishText(id).matches("(?s).*Requires 3 (\"[^\"]+\" )?Tributes to Normal Summon.*");      // Obelisk, Hercules
    }

    /** {@code material} vaut 2 Sacrifices pour {@code summoned} (par Attribut, ou par archétype : Génome Colonie de Chrome). Le serveur le revérifie. */
    public static synchronized boolean countsAsTwo(long material, CardInfo summoned) {
        var m = java.util.regex.Pattern.compile("Tribute Summon(?:ing| of) an? \"?([\\w-]+)\"? monster").matcher(englishText(material));
        if (!englishText(material).contains("as 2 Tributes") || !m.find()) return false;
        JsonObject c = raw.get(summoned.id());
        return summoned.attribute().equalsIgnoreCase(m.group(1)) || c != null && c.getAsJsonObject("name").get("en").getAsString().contains(m.group(1));
    }

    /** Behemoth the King of All Animals : peut être Invoqué / Posé Normalement avec 1 Sacrifice (le serveur le revérifie). */
    public static synchronized boolean mayTributeOne(long id) {
        return englishText(id).contains("Normal Summoned or Set with 1 Tribute")
                || englishText(id).contains("can be Normal Summoned with 1 Tribute")                                           // Gangi'el
                || englishText(id).contains("Tribute Summon this card by Tributing 1 monster")   // The Tyrant Neptune
                || englishText(id).contains("Tribute Summon this card by Tributing 1 Fairy-Type");   // Darklord Desire
    }

    /** … mais pas pour une Pose (Majestic Mech - Ohka, Goryu). */
    public static synchronized boolean fewerTributesToSummon(long id, int tributes) {
        return englishText(id).contains("You can Normal Summon this card without Tributing") && tributes == 0
                || tributes == 1 && (englishText(id).contains("You can Tribute Summon (but not Set) this card with 1 Tribute")
                || englishText(id).contains("You can Normal Summon this card with 1 Tribute")           // Emissary from Pandemonium
                || englishText(id).contains("Tribute Summon this card face-up by Tributing 1 ")        // Sauropod Brachion
                || englishText(id).contains("Tribute Summon this card by Tributing 1 \""));            // Koa'ki Meiru Rooklord
    }

    /** Ancient Gear Castle ({@code id}) : peut être sacrifiée à la place, pour Invoquer face recto {@code summoned} (compteurs vérifiés à part). */
    public static synchronized boolean tributedInstead(long id, long summoned) {
        var m = java.util.regex.Pattern.compile("Tribute Summon an \"([^\"]+)\" monster face-up, you can Tribute this card instead").matcher(englishText(id));
        if (!m.find()) return false;
        JsonObject c = raw.get(summoned);
        return c != null && c.getAsJsonObject("name").get("en").getAsString().contains(m.group(1));
    }

    /** Fusilier Dragon : peut être Invoqué / Posé Normalement sans Sacrifice (le serveur le revérifie). */
    public static synchronized boolean maySummonWithoutTributes(long id) {
        return englishText(id).contains("Normal Summon/Set this card without Tributing");
    }

    /** … ou en bannissant des cartes de son Cimetière (esprits de LON, Dark Necrofear) : le serveur demande lesquelles. */
    public static synchronized boolean banishingProcedure(long id) {
        String en = englishText(id);
        return cannotNormalSummon(id) && (en.contains("(from your hand) by banishing") || en.contains("Special Summoned by removing from play")
                || en.contains("Special Summoned except by removing from play")                       // Yamato-no-Kami
                || en.contains("(from your hand) by sending") || en.contains("Special Summoned except by sending")   // Uria, Neo Bubbleman
                || en.contains("(from your hand) while") || en.contains("(from your hand) by having")   // Lightray Sorcerer, Diabolos
                || en.contains("in face-up Attack Position, by sending"));                             // Card Breaker
    }

    /** « Remove 2 A-Counters from anywhere on the field … » (Alien Overlord) : les monstres se choisissent des deux côtés. */
    public static synchronized boolean removesACounters(long id) {
        return englishText(id).contains("remove 2 A-Counters from anywhere on the field to Special Summon");
    }

    /** Reptilianne Vaskii : la procédure de la main Sacrifie des monstres des deux Terrains. */
    public static synchronized boolean tributesEitherField(long id) {
        return englishText(id).contains("face-up monsters with 0 ATK from anywhere on the field");
    }

    /** « You can Special Summon this card (from your hand) » sans être « Cannot be Normal Summoned » (The Fiend Megacyber). */
    public static synchronized boolean selfSpecialFromHand(long id) {
        String en = englishText(id);
        if (en.contains("Must first be Special Summoned (from your hand) while you control no monsters")) return true;   // Photon Thrasher
        return !cannotNormalSummon(id) && (en.contains("Special Summon this card (from your hand)")
                || graveProcedure(id)
                || en.contains("to Special Summon this card when")                    // Andro Sphinx, Sphinx Teleia
                || en.contains("Special Summon this card from your hand by removing from play")   // Izanagi
                || en.contains("Special Summon this card from your hand by returning")            // Mist Condor
                || en.contains("Normal Summoned a monster this turn, you can Special Summon this card")   // Turbo Booster
                || opponentFieldProcedure(id)
                || possessed(id)                                                      // Familiar-Possessed : le serveur demande les matériels
                || en.contains("to Special Summon this card from your hand.") && (en.contains("\"Eva Token\"") || removesACounters(id))
                || en.contains("Special Summon it (from your hand)")                  // Guardian Grarl
                || en.contains("Special Summon this card by removing from play")       // Gaia Plate the Earth Giant
                || en.contains("and Special Summon this card from your hand"));        // Mother Spider
    }

    /** Xyz aussi Invocable avec 1 seul monstre nommé comme Matériel (Number C39: Utopia Ray). */
    public static synchronized boolean xyzOnTop(long id) { return englishText(id).contains("You can also Xyz Summon this card by using"); }

    /** Endymion : la procédure de la main vaut aussi depuis le Cimetière. */
    public static synchronized boolean graveProcedure(long id) {
        String en = englishText(id);
        return en.contains("You can Special Summon this card (from your hand or GY) by removing")
                || en.contains("then Special Summon this card (from your hand or GY)");             // Machina Fortress
    }

    /** Ice Master : « (from your hand) by Tributing » dont le joueur choisit les Sacrifices. */
    public static synchronized boolean picksTributes(long id) { return englishText(id).contains("by Tributing 2 WATER monsters")
            || englishText(id).contains("from your hand by returning 1 face-up")                       // Mist Condor
            || englishText(id).contains("(from your hand) by Tributing")                          // Hieratic Nebthet / Su
            || englishText(id).contains("(from your hand) by returning 1 "); }                         // Fallen Angel of Roses

    /** « … by using a Rank 5 or 6 Xyz Monster you control as material » (Gaia Dragon) : un seul monstre suffit. */
    public static synchronized boolean xyzOnXyz(long id) { return englishText(id).contains("Xyz Monster you control as material"); }

    /** Toy Magician : peut être Posé depuis la main comme une Magie. */
    public static synchronized boolean settableAsSpell(long id) { return englishText(id).contains("to your Spell & Trap Zone as a Spell"); }

    /** Familiar-Possessed : s'Invoque depuis la main ou le Deck. */
    private static boolean possessed(long id) { return englishText(id).contains("Special Summon this card (from your hand or Deck)"); }

    /** Matériel d'un monstre Invoqué depuis le Deck : Charmers (Familiar-Possessed), Red-Eyes / Zoa (formes métal) ; le serveur revérifie. */
    public static synchronized boolean charmer(long id) {
        if (raw == null) load();
        JsonObject c = raw.get(id);
        return c != null && c.getAsJsonObject("name").get("en").getAsString().matches("(Aussa|Eria|Hiita|Wynn|Dharc|Lyna) the \\w+ Charmer|Red-Eyes Black Dragon|Zoa");
    }

    /** Carte d'origine d'une illustration alternative (la banlist s'écrit sur elle). */
    public static synchronized long ruleId(long id) {
        if (raw == null) load();
        JsonObject c = raw.get(id);
        return c != null && c.has("alias") ? c.get("alias").getAsLong() : id;
    }

    private static String englishText(long id) {
        if (raw == null) load();
        JsonObject c = raw.get(id);
        if (c == null || !c.has("text")) return "";
        JsonElement en = c.getAsJsonObject("text").get("en");
        return en == null || en.isJsonNull() ? "" : en.getAsString();
    }

    private static CardInfo toInfo(JsonObject c, String lang) {
        String kind = c.get("kind").getAsString();
        boolean monster = "monster".equals(kind);
        String subtype = monster ? c.get("frame").getAsString()
                : c.has("spell_type") ? c.get("spell_type").getAsString() : c.get("trap_type").getAsString();
        int stars = !monster ? 0 : c.has("rank") ? c.get("rank").getAsInt() : c.has("link_rating") ? c.get("link_rating").getAsInt()
                : c.has("level") ? c.get("level").getAsInt() : 0;
        boolean pendulum = monster && ("pendulum".equals(subtype) || (c.has("abilities")
                && c.getAsJsonArray("abilities").toString().toLowerCase(Locale.ROOT).contains("pendulum")));
        return new CardInfo(c.get("id").getAsLong(), localized(c, "name", lang), localized(c, "text", lang), kind, subtype,
                monster ? c.get("attribute").getAsString() : "", monster ? c.get("race").getAsString() : "",
                stars, monster ? c.get("atk").getAsInt() : 0,
                monster && c.has("def") ? c.get("def").getAsInt() : 0, c.has("rarity") ? c.get("rarity").getAsString() : "common",
                pendulum);
    }

    private static String localized(JsonObject c, String field, String lang) {
        JsonObject o = c.getAsJsonObject(field);
        JsonElement v = o.get(lang);
        if (v == null || v.isJsonNull()) v = o.get("en");
        return v == null || v.isJsonNull() ? "?" : v.getAsString();
    }

    /** Empreintes SHA-256 des fichiers de cartes déjà chargés (embarqués ou reçus du serveur). */
    private static final java.util.Set<String> knownHashes = new java.util.HashSet<>();

    /** Jetons : jamais dans une extension, mais affichés en duel. */
    private static final String SLIME_TOKEN = """
            {"id":21770261,"name":{"en":"Slime Token","fr":"Jeton Slime"},"kind":"monster","frame":"normal","attribute":"WATER",
             "race":"aqua","level":1,"atk":500,"def":500,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Jam Breeding Machine\\".","fr":"Invoqué Spécialement par l'effet de la carte « Machine à Gelée »."}}""";
    private static final String WICKED_PLANT_TOKEN = """
            {"id":12965762,"name":{"en":"Wicked Plant Token","fr":"Jeton Plante Maléfique"},"kind":"monster","frame":"normal","attribute":"EARTH",
             "race":"plant","level":1,"atk":800,"def":800,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Des Dendle\\".","fr":"Invoqué Spécialement par l'effet de la carte « Dendle Des »."}}""";

    private static final String PHANTASM_TOKEN = """
            {"id":69890968,"name":{"en":"Phantasm Token","fr":"Jeton Fantasme"},"kind":"monster","frame":"normal","attribute":"DARK",
             "race":"fiend","level":1,"atk":1000,"def":1000,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Raviel, Lord of Phantasms\\".","fr":"Invoqué Spécialement par l'effet de la carte « Raviel, Seigneur des Fantasmes »."}}""";
    private static final String MARTYR_TOKEN = """
            {"id":93224849,"name":{"en":"Phantasmal Martyr Token","fr":"Jeton Martyr Fantasme"},"kind":"monster","frame":"normal","attribute":"DARK",
             "race":"fiend","level":1,"atk":0,"def":0,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Phantasmal Martyrs\\".","fr":"Invoqué Spécialement par l'effet de la carte « Martyrs Fantasmes »."}}""";

    private static final String OYSTER_TOKEN = """
            {"id":83239740,"name":{"en":"Oyster Token","fr":"Jeton Huître"},"kind":"monster","frame":"normal","attribute":"WATER",
             "race":"fish","level":1,"atk":0,"def":0,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Oyster Meister\\".","fr":"Invoqué Spécialement par l'effet de la carte « Maître Huître »."}}""";

    private static final String TRICKY_TOKEN = """
            {"id":14778251,"name":{"en":"Tricky Token","fr":"Jeton Roublard"},"kind":"monster","frame":"normal","attribute":"WIND",
             "race":"spellcaster","level":5,"atk":2000,"def":1200,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Tricky Spell 4\\".","fr":"Invoqué Spécialement par l'effet de la carte « Magie Roublarde 4 »."}}""";

    private static final String ENGINE_TOKEN = """
            {"id":82556059,"name":{"en":"Engine Token","fr":"Jeton Moteur"},"kind":"monster","frame":"normal","attribute":"EARTH",
             "race":"machine","level":1,"atk":200,"def":200,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Fiendish Engine Omega\\".","fr":"Invoqué Spécialement par l'effet de la carte « Moteur Diabolique Oméga »."}}""";

    private static final String DOPPEL_TOKEN = """
            {"id":53855410,"name":{"en":"Doppel Token","fr":"Jeton Doppel"},"kind":"monster","frame":"normal","attribute":"DARK",
             "race":"warrior","level":1,"atk":400,"def":400,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Doppelwarrior\\".","fr":"Invoqué Spécialement par l'effet de la carte « Doppelguerrier »."}}""";

    private static final String MALUS_TOKEN = """
            {"id":42671152,"name":{"en":"Malus Token","fr":"Jeton Malus"},"kind":"monster","frame":"normal","attribute":"DARK",
             "race":"fiend","level":1,"atk":0,"def":0,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"The Golden Apples\\".","fr":"Invoqué Spécialement par l'effet de la carte « Les Pommes d'Or »."}}""";

    private static final String MAIZE_TOKEN = """
            {"id":74983882,"name":{"en":"Maize Token","fr":"Jeton Maïs"},"kind":"monster","frame":"normal","attribute":"EARTH",
             "race":"plant","level":1,"atk":0,"def":0,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Sweet Corn\\".","fr":"Invoqué Spécialement par l'effet de la carte « Maïs Doux »."}}""";

    private static final String WALTZ_TOKEN = """
            {"id":15629802,"name":{"en":"Waltz Token","fr":"Jeton Valse"},"kind":"monster","frame":"normal","attribute":"LIGHT",
             "race":"warrior","level":1,"atk":0,"def":0,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Battle Waltz\\".","fr":"Invoqué Spécialement par l'effet de la carte « Valse de Combat »."}}""";

    private static final String FIREBALL_TOKEN = """
            {"id":23116809,"name":{"en":"Fireball Token","fr":"Jeton Boule de Feu"},"kind":"monster","frame":"normal","attribute":"FIRE",
             "race":"pyro","level":1,"atk":100,"def":100,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Goka, the Pyre of Malice\\".","fr":"Invoqué Spécialement par l'effet de la carte « Goka, le Bûcher de Malice »."}}""";

    private static final String MOON_TOKEN = """
            {"id":97452818,"name":{"en":"Moon Token","fr":"Jeton Lune"},"kind":"monster","frame":"normal","attribute":"LIGHT",
             "race":"fairy","level":1,"atk":0,"def":0,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Arcana Force XVIII - The Moon\\".","fr":"Invoqué Spécialement par l'effet de la carte « Force Arcana XVIII - La Lune »."}}""";

    private static final String FLUFF_TOKEN = """
            {"id":15341822,"name":{"en":"Fluff Token","fr":"Jeton Fluffy"},"kind":"monster","frame":"normal","attribute":"WIND",
             "race":"plant","level":1,"atk":0,"def":0,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Dandylion\\".","fr":"Invoqué Spécialement par l'effet de la carte « Dandelion »."}}""";

    /** Mirage Token (Physical Double) : Niveau, Type, Attribut, ATK et DEF copiés, envoyés par le serveur ({@code CardView}). */
    private static final String MIRAGE_TOKEN = """
            {"id":63442605,"name":{"en":"Mirage Token","fr":"Jeton Mirage"},"kind":"monster","frame":"normal","attribute":"",
             "race":"","level":0,"atk":0,"def":0,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Physical Double\\".","fr":"Invoqué Spécialement par l'effet de la carte « Clone Éphémère »."}}""";

    /** Clone Token (Cloning) : valeurs envoyées par le serveur, comme Mirage Token. */
    private static final String CLONE_TOKEN = """
            {"id":86871615,"name":{"en":"Clone Token","fr":"Jeton Clone"},"kind":"monster","frame":"normal","attribute":"",
             "race":"","level":0,"atk":0,"def":0,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Physical Double\\".","fr":"Invoqué Spécialement par l'effet de la carte « Clone Éphémère »."}}""";

    /** Option Token (Victory Viper XX03) : valeurs envoyées par le serveur, comme Mirage Token. */
    private static final String OPTION_TOKEN = """
            {"id":93130022,"name":{"en":"Option Token","fr":"Jeton Option"},"kind":"monster","frame":"normal","attribute":"",
             "race":"","level":0,"atk":0,"def":0,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Victory Viper XX03\\".","fr":"Invoqué Spécialement par l'effet de la carte « Victory Viper XX03 »."}}""";

    private static final String INSECT_TOKEN = """
            {"id":91512836,"name":{"en":"Insect Monster Token","fr":"Jeton Monstre Insecte"},"kind":"monster","frame":"normal","attribute":"EARTH",
             "race":"insect","level":1,"atk":100,"def":100,"rarity":"common",
             "text":{"en":"Special Summoned by the effect of \\"Insect Queen\\".","fr":"Invoqué Spécialement par l'effet de la carte « Reine Insecte »."}}""";

    private static void token(long id, String en, String fr, String attribute, String race, int level, int atk, int def) {
        JsonObject source = raw.get(id - 1);
        JsonObject c = JsonParser.parseString("{\"kind\":\"monster\",\"frame\":\"normal\",\"rarity\":\"common\",\"name\":{},\"text\":{}}").getAsJsonObject();
        c.addProperty("id", id);
        c.addProperty("attribute", attribute);
        c.addProperty("race", race);
        c.addProperty("level", level);
        c.addProperty("atk", atk);
        c.addProperty("def", def);
        c.getAsJsonObject("name").addProperty("en", en);
        c.getAsJsonObject("name").addProperty("fr", fr);
        if (source != null) {
            c.getAsJsonObject("text").addProperty("en", "Special Summoned by the effect of \"" + localized(source, "name", "en") + "\".");
            c.getAsJsonObject("text").addProperty("fr", "Invoqué Spécialement par l'effet de la carte « " + localized(source, "name", "fr") + " ».");
        }
        raw.put(id, c);
    }

    private static void load() {
        raw = new HashMap<>();
        raw.put(21770261L, com.google.gson.JsonParser.parseString(SLIME_TOKEN).getAsJsonObject());
        raw.put(12965762L, com.google.gson.JsonParser.parseString(WICKED_PLANT_TOKEN).getAsJsonObject());
        raw.put(69890968L, com.google.gson.JsonParser.parseString(PHANTASM_TOKEN).getAsJsonObject());
        raw.put(93224849L, com.google.gson.JsonParser.parseString(MARTYR_TOKEN).getAsJsonObject());
        raw.put(91512836L, com.google.gson.JsonParser.parseString(INSECT_TOKEN).getAsJsonObject());
        raw.put(63442605L, com.google.gson.JsonParser.parseString(MIRAGE_TOKEN).getAsJsonObject());
        raw.put(86871615L, com.google.gson.JsonParser.parseString(CLONE_TOKEN).getAsJsonObject());
        raw.put(97452818L, com.google.gson.JsonParser.parseString(MOON_TOKEN).getAsJsonObject());
        raw.put(53855410L, com.google.gson.JsonParser.parseString(DOPPEL_TOKEN).getAsJsonObject());
        raw.put(42671152L, com.google.gson.JsonParser.parseString(MALUS_TOKEN).getAsJsonObject());
        raw.put(74983882L, com.google.gson.JsonParser.parseString(MAIZE_TOKEN).getAsJsonObject());
        raw.put(15629802L, com.google.gson.JsonParser.parseString(WALTZ_TOKEN).getAsJsonObject());
        raw.put(23116809L, com.google.gson.JsonParser.parseString(FIREBALL_TOKEN).getAsJsonObject());
        raw.put(93130022L, com.google.gson.JsonParser.parseString(OPTION_TOKEN).getAsJsonObject());
        raw.put(83239740L, com.google.gson.JsonParser.parseString(OYSTER_TOKEN).getAsJsonObject());
        raw.put(14778251L, com.google.gson.JsonParser.parseString(TRICKY_TOKEN).getAsJsonObject());
        raw.put(82556059L, com.google.gson.JsonParser.parseString(ENGINE_TOKEN).getAsJsonObject());
        raw.put(15341822L, com.google.gson.JsonParser.parseString(FLUFF_TOKEN).getAsJsonObject());
        FabricLoader.getInstance().getModContainer("ygocraft")
                .flatMap(m -> m.findPath("data/ygocraft/ygocraft/cards"))
                .ifPresent(dir -> {
                    try (Stream<Path> files = Files.list(dir)) {
                        for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) mergeLocked(Files.readAllBytes(f));
                    } catch (Exception e) {
                        com.ygocraft.mod.YgoCraftMod.LOG.error("Could not read built-in card data", e);
                    }
                });
        // Après les fichiers de cartes : le texte cite la carte qui crée le Jeton (identifiant du Jeton - 1).
        token(47658965L, "Laval Token", "Jeton Laval", "FIRE", "pyro", 1, 0, 0);
        token(30069399L, "Ivy Token", "Jeton Lierre", "EARTH", "plant", 1, 0, 0);
        token(38041941L, "Seed Token", "Jeton Graine", "EARTH", "plant", 1, 0, 0);
        token(74440056L, "Needle Token", "Jeton Aiguille", "EARTH", "plant", 1, 500, 500);
        token(29843092L, "Ojama Token", "Jeton Ojama", "LIGHT", "beast", 2, 0, 1000);
        token(51987572L, "Rockstone Token", "Jeton Guerrier de Pierre", "EARTH", "rock", 1, 0, 0);
        token(73915052L, "Sheep Token", "Jeton Mouton", "EARTH", "beast", 1, 0, 0);
        token(48115278L, "Block Token", "Jeton Bloc", "EARTH", "rock", 4, 1000, 1500);
        token(56597273L, "Cloudian Token", "Jeton Nubien", "WATER", "fairy", 1, 0, 0);
        token(44330099L, "Emissary of Darkness Token", "Jeton Émissaire des Ténèbres", "LIGHT", "fairy", 7, 0, 0);
        token(17418745L, "Photon Token", "Jeton Photon", "LIGHT", "thunder", 4, 2000, 0);
        token(28355719L, "Double Dude Token", "Jeton Double Mec", "DARK", "warrior", 4, 1000, 1000);
        token(68815402L, "Wild Fire Token", "Jeton Feu Sauvage", "FIRE", "pyro", 3, 1000, 1000);
        token(16946850L, "Synthetic Seraphim Token", "Jeton Séraphin Synthétique", "LIGHT", "fairy", 1, 300, 300);
        token(62543394L, "Lekunga Token", "Jeton Lekunga", "WATER", "plant", 2, 700, 700);
        token(60764582L, "Lamb Token", "Jeton Agneau", "EARTH", "beast", 1, 0, 0);
        token(22493812L, "Army Ant Token", "Jeton Fourmi Soldat", "EARTH", "insect", 4, 500, 1200);
        token(86801872L, "Poisonous Snake Token", "Jeton Serpent Venimeux", "EARTH", "reptile", 3, 1200, 1200);
        token(65810490L, "Wicked Token", "Jeton Malveillant", "DARK", "fiend", 4, 1000, 1000);
        token(24874631L, "Metal Fiend Token", "Jeton Démon Métallique", "DARK", "fiend", 1, 0, 0);
        token(75732623L, "Grinder Token", "Jeton Broyeur", "DARK", "fiend", 1, 0, 0);
        token(12958920L, "Skyblaster Token", "Jeton Artificier Céleste", "DARK", "fiend", 4, 500, 500);
        token(31986289L, "Regenerating Rose Token", "Jeton Rose Régénératrice", "DARK", "plant", 3, 1200, 1200);
        token(49808197L, "Metabo Token", "Jeton Métabo", "DARK", "fiend", 1, 0, 0);
        token(14089429L, "Thunder Option Token", "Jeton Option Tonnerre", "LIGHT", "machine", 4, 1500, 1500);
        token(60406592L, "Sinister Seed Token", "Jeton Graine Sinistre", "DARK", "plant", 1, 100, 100);
        token(75524093L, "Evil Token", "Jeton Maléfique", "DARK", "fiend", 7, 2500, 2500);
        token(46173680L, "Doomsday Token", "Jeton Apocalypse", "DARK", "fiend", 1, 0, 0);
        token(64382840L, "Eva Token", "Jeton Eva", "DARK", "fiend", 2, 500, 500);
        token(93912846L, "Gift Fiend Token", "Jeton Cadeau Démoniaque", "DARK", "fiend", 3, 1500, 1500);
        token(82994510L, "Horseytail Token", "Jeton Prêle des Champs", "WIND", "plant", 1, 0, 0);
        token(35514097L, "Multi Token", "Jeton Multi", "LIGHT", "machine", 4, 1200, 1200);
        token(82340057L, "Ceremonial Token", "Jeton Cérémonial", "EARTH", "rock", 1, 0, 0);
        token(71645243L, "Rose Token", "Jeton Rose", "DARK", "plant", 2, 800, 800);
        token(40703223L, "Kuriboh Token", "Jeton Kuriboh", "DARK", "fiend", 1, 300, 200);
        token(42956964L, "Nightmare Archfiend Token", "Jeton Archdémon du Cauchemar", "DARK", "fiend", 6, 2000, 2000);
        token(28062326L, "Plant Token", "Jeton Plante", "EARTH", "plant", 1, 800, 500);
        token(43140792L, "Worm Token", "Jeton Ver", "EARTH", "insect", 1, 0, 0);
        token(21179144L, "Reptilianne Token", "Jeton Reptilia", "EARTH", "reptile", 1, 0, 0);
        token(176393L, "Koa'ki Meiru Token", "Jeton Koa'ki Meiru", "EARTH", "rock", 4, 1800, 1800);
        token(56051649L, "Spider Token", "Jeton Araignée", "EARTH", "insect", 1, 100, 100);
        token(82324106L, "Soul Token", "Jeton Âme", "DARK", "fiend", 1, 0, 0);
        token(35268888L, "Ghost Token", "Jeton Fantôme", "DARK", "fiend", 1, 0, 0);
        token(66661679L, "Ice Coffin Token", "Jeton Cercueil de Glace", "WATER", "aqua", 1, 1000, 0);
        token(27450401L, "Compass Token", "Jeton Compas", "EARTH", "machine", 1, 0, 0);
        token(44689689L, "Spinos Token", "Jeton Spinos", "FIRE", "dinosaur", 1, 300, 0);
        token(48411997L, "Jurrac Token", "Jeton Jurrac", "FIRE", "dinosaur", 1, 0, 0);
        token(85771020L, "Asmo Token", "Jeton Asmo", "DARK", "fairy", 5, 1800, 1300);
        token(85771021L, "Deus Token", "Jeton Dée", "DARK", "fairy", 3, 1200, 1200);
        token(15394084L, "Nordic Beast Token", "Jeton Bête Nordique", "EARTH", "beast", 3, 0, 0);
        token(40844553L, "Einherjar Token", "Jeton Einherjar", "EARTH", "warrior", 4, 1000, 1000);
        token(70391589L, "Siphon Token", "Jeton Siphon", "DARK", "spellcaster", 1, 0, 0);
    }

    /** Empreintes des fichiers connus (pour ne demander au serveur que ce qui manque). */
    public static synchronized java.util.Set<String> knownHashes() {
        if (raw == null) load();
        return java.util.Set.copyOf(knownHashes);
    }

    /** Ajoute (ou remplace) les cartes d'un fichier reçu du serveur ou lu dans le cache disque. */
    public static synchronized void merge(byte[] file) {
        if (raw == null) load();
        mergeLocked(file);
        cache.clear();
    }

    private static void mergeLocked(byte[] file) {
        String hash = com.ygocraft.core.sync.CardFileSync.sha256(file);
        if (!knownHashes.add(hash)) return;
        try (Reader r = new java.io.StringReader(new String(file, java.nio.charset.StandardCharsets.UTF_8))) {
            for (JsonElement el : JsonParser.parseReader(r).getAsJsonObject().getAsJsonArray("cards")) {
                JsonObject c = el.getAsJsonObject();
                raw.put(c.get("id").getAsLong(), c);
            }
        } catch (Exception e) {
            knownHashes.remove(hash);
            com.ygocraft.mod.YgoCraftMod.LOG.error("Invalid card data file ({}): {}", hash, e.toString());
        }
    }
}
