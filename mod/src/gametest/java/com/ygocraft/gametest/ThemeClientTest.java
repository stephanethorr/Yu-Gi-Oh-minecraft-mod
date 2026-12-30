package com.ygocraft.gametest;

import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.profile.CollectionQuery;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.mod.client.ClientConfig;
import com.ygocraft.mod.client.challenge.ChallengeChoiceScreen;
import com.ygocraft.mod.client.challenge.ChallengeOfferScreen;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import com.ygocraft.mod.client.screen.BinderScreen;
import com.ygocraft.mod.client.screen.ConfigScreen;
import com.ygocraft.mod.client.screen.DiskScreen;
import com.ygocraft.mod.client.screen.DuelScreen;
import com.ygocraft.mod.client.screen.LobbyScreen;
import com.ygocraft.mod.client.screen.SettingsScreen;
import com.ygocraft.mod.client.screen.ShopScreen;
import com.ygocraft.mod.client.screen.TradeScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Habillage des interfaces à toutes les échelles (1 à 4, et la plus petite fenêtre permise), en français et en anglais,
 * fond égyptien et fond transparent : rien ne déborde des colonnes ni ne passe sur le terrain. Scènes fixes (aucun
 * message envoyé au serveur) ; captures « ui_… ».
 */
public final class ThemeClientTest implements FabricClientGameTest {
    /** Largeur, hauteur de la fenêtre, échelle d'interface. */
    /** Largeur, hauteur, échelle ; la CI ne garde que la plus petite fenêtre (là où tout se chevauche en premier). */
    private static final boolean CI = System.getenv("CI") != null;
    private static final int[][] SIZES = CI ? new int[][]{{640, 480, 2}}
            : new int[][]{{1280, 720, 3}, {1920, 1080, 1}, {1920, 1080, 2}, {1920, 1080, 4}, {640, 480, 2}};
    private static final int[][] MOUSE = CI ? new int[][]{{640, 480, 2}, {1920, 1080, 4}}
            : new int[][]{{640, 480, 2}, {1280, 720, 3}, {1920, 1080, 4}, {1920, 1080, 2}};
    private static final long MAGICIAN = 46986414L, DRAGON = 89631139L, ELF = 91152256L, POT = 55144522L, FANG = 90357090L, BEAVER = 32452818L;

    private static boolean images;                                               // miniatures déjà téléchargées

    @Override
    public void runTest(ClientGameTestContext ctx) {
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            ctx.runOnClient(mc -> ClientConfig.save(ClientConfig.current().withEffects(false)));      // tout montré d'un coup
            cards(world);
            for (int[] s : MOUSE) {
                window(ctx, s);
                binderByMouse(ctx, world, s[0] / s[2] + "x" + s[1] / s[2]);
            }
            for (String lang : new String[]{"fr_fr", "en_us"}) {
                language(ctx, lang);
                for (int[] s : SIZES) {
                    window(ctx, s);
                    String size = lang.substring(0, 2) + "_" + s[0] / s[2] + "x" + s[1] / s[2] + "_e" + s[2];
                    duel(ctx, size);
                    others(ctx, size);
                    config(ctx, size);
                }
            }
            // carrière et inventaire aussi en grande fenêtre (la CI ne fait que la petite)
            language(ctx, "fr_fr");
            window(ctx, new int[]{1280, 720, 2});
            show(ctx, "carriere", "fr_grand", () -> new com.ygocraft.mod.client.career.CareerScreen(new Message.CareerState(true, 7, 12)), mc -> {});
            ctx.waitTicks(40);                                                       // carte vedette
            ctx.takeScreenshot("ui_carriere_fr_grand_image");
            show(ctx, "inventaire", "fr_grand", () -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player), mc -> {});
            ctx.setScreen(() -> null);
            ctx.runOnClient(mc -> ClientConfig.save(ClientConfig.current().withEffects(true)));
            language(ctx, "en_us");
            window(ctx, new int[]{1280, 720, 0});
        }
    }

    private static void window(ClientGameTestContext ctx, int[] s) {
        ctx.getInput().resizeWindow(s[0], s[1]);
        ctx.runOnClient(mc -> mc.options.guiScale().set(s[2]));
        ctx.waitTicks(3);
    }

    private static void language(ClientGameTestContext ctx, String code) {
        var done = ctx.computeOnClient(mc -> {
            mc.getLanguageManager().setSelected(code);
            mc.options.languageCode = code;
            return mc.reloadResourcePacks();
        });
        for (int i = 0; i < 1200 && !done.isDone(); i++) ctx.waitTick();
        ctx.waitTicks(20);
    }

    // =========================================================================== duel

    private static void duel(ClientGameTestContext ctx, String size) {
        ctx.runOnClient(mc -> {
            open(false);
            mc.gui.setScreen(new DuelScreen());
        });
        ctx.waitTicks(images ? 5 : 60);                                          // miniatures
        images = true;
        ctx.runOnClient(mc -> screen(mc).testClickCard(101));
        ctx.waitTicks(15);
        check(ctx, "duel " + size);
        ctx.takeScreenshot("ui_duel_" + size);
        transparent(ctx, true);
        ctx.takeScreenshot("ui_duel_transparent_" + size);
        transparent(ctx, false);
        // réponse à une action, avec une chaîne
        ctx.runOnClient(mc -> {
            YgoClientNetworking.DUEL.apply(new Message.DuelSnapshot("ui", 2, view(false, List.of("1:204", "2:103")), List.of()));
            YgoClientNetworking.DUEL.apply(new Message.DuelPrompt("ui", 2, Message.PromptKind.RESPOND, 0, "summon:203", true,
                    List.of(new ActivatableEffect(104, "activate", 0, 0, List.of())), 25));
        });
        ctx.waitTicks(5);
        check(ctx, "réponse " + size);
        ctx.takeScreenshot("ui_reponse_" + size);
        // 2 contre 2 : main du partenaire et nombre de cartes du partenaire adverse, dans la colonne
        ctx.runOnClient(mc -> {
            open(true);
            mc.gui.setScreen(new DuelScreen());
        });
        ctx.waitTicks(5);
        check(ctx, "2 contre 2 " + size);
        ctx.takeScreenshot("ui_2v2_" + size);
        ctx.setScreen(() -> null);
    }

    private static DuelScreen screen(net.minecraft.client.Minecraft mc) { return (DuelScreen) mc.gui.screen(); }

    private static void transparent(ClientGameTestContext ctx, boolean on) {
        ctx.runOnClient(mc -> ClientConfig.save(ClientConfig.current().withTransparentDuel(on)));
        ctx.waitTicks(3);
    }

    private static void check(ClientGameTestContext ctx, String when) {
        List<String> problems = ctx.computeOnClient(mc -> switch (mc.gui.screen()) {
            case DuelScreen d -> d.testLayoutProblems();
            case DiskScreen d -> d.testLayoutProblems();
            case LobbyScreen l -> l.testLayoutProblems();
            case ChallengeOfferScreen o -> o.testLayoutProblems();
            case ChallengeChoiceScreen c -> c.testLayoutProblems();
            case BinderScreen b -> b.testLayoutProblems();
            case ShopScreen s -> s.testLayoutProblems();
            case TradeScreen t -> t.testLayoutProblems();
            case null, default -> List.<String>of();
        });
        System.out.println("[YGOCraft test] habillage (" + when + ") : " + (problems.isEmpty() ? "OK" : problems));
        if (!problems.isEmpty()) throw new AssertionError("Habillage (" + when + ") : " + problems);
    }

    // =========================================================================== classeur à la souris

    /** Trois exemplaires de 12 Monstres, 8 Magies et 6 Pièges débloqués. */
    private static void cards(TestSingleplayerContext world) {
        world.getServer().waitFor(s -> com.ygocraft.mod.profile.ProfileManager.get().online(s.getPlayerList().getPlayers().getFirst().getUUID()).isPresent(), 400);
        world.getServer().runOnServer(s -> {
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(s.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow();
            var catalog = com.ygocraft.mod.data.CardDataReloader.catalog();
            var unlock = com.ygocraft.mod.config.ServerConfigLoader.unlockPolicy();
            var pool = catalog.sets().stream().filter(unlock::isSetUnlocked).flatMap(set -> catalog.printingsInSet(set.code()).stream())
                    .map(com.ygocraft.core.catalog.CardPrinting::cardId).distinct().map(catalog::get).toList();
            profile.lock().lock();
            try {
                pool.stream().filter(c -> c.isNormalMonster()).limit(12).forEach(c -> profile.addCards(c.id(), 3));
                pool.stream().filter(c -> c.isSpell()).limit(8).forEach(c -> profile.addCards(c.id(), 3));
                pool.stream().filter(c -> c.isTrap()).limit(6).forEach(c -> profile.addCards(c.id(), 3));
            } finally { profile.lock().unlock(); }
        });
    }

    /** Filtres en listes déroulantes et éditeur de deck en images, avec de vrais clics et de vraies réponses du serveur. */
    private static void binderByMouse(ClientGameTestContext ctx, TestSingleplayerContext world, String size) {
        world.getServer().runOnServer(s -> com.ygocraft.mod.collection.CollectionService.openFor(s.getPlayerList().getPlayers().getFirst()));
        ctx.waitForScreen(BinderScreen.class);
        ctx.waitTicks(30);
        String f = "field:ygocraft.binder.filter.";
        int all = matching(ctx);
        press(ctx, "filters");
        ctx.takeScreenshot("souris_filtres_" + size);
        press(ctx, f + "attribute");
        ctx.takeScreenshot("souris_filtre_attribut_" + size);
        String attr = keys(ctx).stream().filter(k -> k.startsWith("attr:")).findFirst().orElseThrow();
        press(ctx, attr);
        that(matching(ctx) > 0 && matching(ctx) < all && shown(ctx, attr), "attribut choisi, liste encore ouverte");
        check(ctx, "liste ouverte " + size);
        press(ctx, attr);
        that(matching(ctx) == all, "attribut décoché");
        press(ctx, f + "level");                                                  // une autre liste, directement
        that(!shown(ctx, attr) && shown(ctx, "any:ygocraft.binder.filter.level"), "une seule liste ouverte à la fois");
        press(ctx, f + "level");
        that(!shown(ctx, "any:ygocraft.binder.filter.level"), "liste refermée par un second clic");
        press(ctx, f + "race");
        ctx.takeScreenshot("souris_filtre_type_" + size);
        press(ctx, f + "race");
        press(ctx, f + "atk_min");
        press(ctx, "atkmin:1500");
        that(matching(ctx) > 0 && matching(ctx) < all && !shown(ctx, "atkmin:1500"), "ATK min 1500, liste refermée");
        press(ctx, f + "atk_min");
        press(ctx, "any:ygocraft.binder.filter.atk_min");
        that(matching(ctx) == all, "« Tous » retire la borne");
        press(ctx, f + "rarity");
        press(ctx, keys(ctx).stream().filter(k -> k.startsWith("rarity:")).findFirst().orElseThrow());
        ctx.takeScreenshot("souris_filtre_actif_" + size);
        press(ctx, f + "rarity");
        press(ctx, "clear");
        that(matching(ctx) == all && filter(ctx).activeCriteria() == 0, "réinitialiser");
        press(ctx, f + "level");
        ctx.getInput().setCursorPos(3, 3);                                        // clic ailleurs : referme la liste, rien d'autre
        ctx.waitTick();
        ctx.getInput().pressMouse(0);
        ctx.waitTicks(3);
        that(!shown(ctx, "any:ygocraft.binder.filter.level") && shown(ctx, "clear"), "clic ailleurs");
        press(ctx, f + "copies");
        ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
        ctx.waitTicks(3);
        that(!shown(ctx, "copies:2") && shown(ctx, "clear"), "Échap referme la liste");
        ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
        ctx.waitTicks(3);
        that(!shown(ctx, "clear"), "Échap referme les filtres");

        press(ctx, "tab:decks");
        ctx.waitTicks(10);
        press(ctx, "deck:new");
        ctx.takeScreenshot("souris_deck_vide_" + size);
        for (String kind : new String[]{"TRAP", "SPELL", "MONSTER"}) {              // ajoutées à l'envers : le deck les range
            kind(ctx, kind);
            int cells = Math.min(5, ctx.computeOnClient(mc -> binder(mc).page().entries().size()));
            for (int i = 0; i < cells; i++) for (int n = 0; n < 1 + i % 3; n++) press(ctx, "cell:" + i);
            kind(ctx, kind);
        }
        var lines = ctx.computeOnClient(mc -> binder(mc).testDeckLines());
        that(lines.stream().filter(l -> l.startsWith("group:")).map(l -> l.split(":")[1]).toList().equals(List.of("MONSTERS", "SPELLS", "TRAPS")), "ordre du deck : " + lines);
        ctx.getInput().setCursorPos(3, 3);
        ctx.waitTicks(40);
        check(ctx, "éditeur " + size);
        ctx.takeScreenshot("souris_deck_" + size);
        String card = lines.stream().filter(l -> l.startsWith("row:MAIN:")).findFirst().orElseThrow();
        cursor(ctx, card);
        ctx.waitTicks(30);
        ctx.takeScreenshot("souris_deck_survol_" + size);
        int before = deck(ctx).main().size();
        press(ctx, card);
        that(deck(ctx).main().size() == before - 1, "clic sur une carte du deck : un exemplaire retiré");
        press(ctx, "deck:section");
        press(ctx, "cell:6");
        that(deck(ctx).side().size() == 1, "carte ajoutée au Side Deck");
        press(ctx, "deck:section");
        fill(ctx, world);
        check(ctx, "deck plein " + size);
        ctx.takeScreenshot("souris_deck_plein_" + size);
        press(ctx, "deck:active");
        that(deck(ctx).activeDeckId().equals(deck(ctx).selectedDeckId()), "deck actif");
        press(ctx, "deck:menu");
        ctx.takeScreenshot("souris_deck_actions_" + size);
        press(ctx, "deck:duplicate");
        that(deck(ctx).decks().size() == 2 && !shown(ctx, "deck:duplicate"), "dupliquer");
        press(ctx, "deck:menu");
        press(ctx, "deck:delete");
        that(deck(ctx).decks().size() == 2, "supprimer demande confirmation");
        press(ctx, "deck:delete");
        that(deck(ctx).decks().size() == 1, "supprimer");
        ctx.runOnClient(mc -> binder(mc).testDeckName("Tombeau"));
        ctx.waitTicks(2);
        press(ctx, "deck:rename");
        that(deck(ctx).selected().orElseThrow().name().equals("Tombeau"), "renommer");
        press(ctx, "deck:menu");
        press(ctx, "deck:export");
        press(ctx, "deck:menu");
        press(ctx, "deck:cover");
        String cover = keys(ctx).stream().filter(k -> k.startsWith("row:MAIN:")).findFirst().orElseThrow();
        ctx.takeScreenshot("souris_deck_couverture_" + size);
        press(ctx, cover);
        that(cover.endsWith(":" + deck(ctx).selected().orElseThrow().coverCardId()), "couverture");
        press(ctx, "deck:back");
        ctx.waitTicks(5);
        ctx.takeScreenshot("souris_galerie_" + size);
        press(ctx, "decktile:" + deck(ctx).selectedDeckId());
        press(ctx, "deck:menu");
        press(ctx, "deck:delete");
        press(ctx, "deck:delete");
        that(deck(ctx).decks().isEmpty(), "dernier deck supprimé");
        ctx.setScreen(() -> null);
    }

    /** Complète le deck affiché : 40 cartes au Main Deck, et trois Fusions. */
    private static void fill(ClientGameTestContext ctx, TestSingleplayerContext world) {
        String id = deck(ctx).selectedDeckId();
        world.getServer().runOnServer(s -> {
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(s.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow();
            var catalog = com.ygocraft.mod.data.CardDataReloader.catalog();
            var fusions = catalog.sets().stream().filter(com.ygocraft.mod.config.ServerConfigLoader.unlockPolicy()::isSetUnlocked)
                    .flatMap(set -> catalog.printingsInSet(set.code()).stream()).map(p -> p.cardId()).distinct()
                    .filter(c -> catalog.get(c).isMonster() && catalog.get(c).monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION).limit(3).toList();
            var editor = new com.ygocraft.core.deck.DeckEditor(catalog, com.ygocraft.mod.config.ServerConfigLoader.get().deckRules());
            profile.lock().lock();
            try {
                fusions.forEach(c -> profile.addCards(c, 1));
                fusions.forEach(c -> editor.addCard(profile, id, c, null));
            } finally { profile.lock().unlock(); }
            for (long c : List.copyOf(profile.collectionView().keySet()))
                for (int k = 0; k < 3 && !fusions.contains(c) && profile.decks().get(id).main().size() < 40; k++) editor.addCard(profile, id, c, null);
        });
        ctx.runOnClient(mc -> YgoClientNetworking.send(new Message.DeckEdit(Message.DeckOp.OPEN, id, "", 0, null)));
        ctx.waitTicks(40);
    }

    /** Type de carte : dans la barre, ou dans les filtres quand la fenêtre est trop petite. */
    private static void kind(ClientGameTestContext ctx, String kind) {
        boolean inBar = shown(ctx, "kind:" + kind);
        if (!inBar) { press(ctx, "filters"); press(ctx, "field:ygocraft.binder.filter.kind"); }
        press(ctx, "kind:" + kind);
        if (!inBar) press(ctx, "filters");
    }

    private static BinderScreen binder(net.minecraft.client.Minecraft mc) { return (BinderScreen) mc.gui.screen(); }
    private static Message.DeckState deck(ClientGameTestContext ctx) { return ctx.computeOnClient(mc -> binder(mc).deckState()); }
    private static CollectionQuery.Filter filter(ClientGameTestContext ctx) { return ctx.computeOnClient(mc -> binder(mc).testFilter()); }
    private static int matching(ClientGameTestContext ctx) { return ctx.computeOnClient(mc -> binder(mc).page().matching()); }
    private static List<String> keys(ClientGameTestContext ctx) { return ctx.computeOnClient(mc -> binder(mc).testButtonKeys()); }
    private static boolean shown(ClientGameTestContext ctx, String key) { return ctx.computeOnClient(mc -> binder(mc).testCenter(key) != null); }

    private static void that(boolean ok, String what) { if (!ok) throw new AssertionError("Classeur à la souris : " + what); }

    private static void cursor(ClientGameTestContext ctx, String key) {
        int[] at = ctx.computeOnClient(mc -> {
            int[] c = binder(mc).testCenter(key);
            int scale = (int) mc.getWindow().getGuiScale();
            return c == null ? null : new int[]{c[0] * scale, c[1] * scale};
        });
        if (at == null) throw new AssertionError("Classeur à la souris : « " + key + " » n'est pas cliquable ; visibles : " + keys(ctx));
        ctx.getInput().setCursorPos(at[0], at[1]);
        ctx.waitTicks(2);
    }

    /** Vrai clic de souris au centre du bouton, puis aller-retour serveur. */
    private static void press(ClientGameTestContext ctx, String key) {
        cursor(ctx, key);
        ctx.getInput().pressMouse(0);
        ctx.waitTicks(6);
    }

    /** {@code /ygo config} : onglets, liste ouverte, règle de banlist. */
    private static void config(ClientGameTestContext ctx, String size) {
        String json = com.ygocraft.mod.config.ServerConfigLoader.defaultJson().toString();
        show(ctx, "config", size, () -> new ConfigScreen(new Message.ConfigState(true, json, "v", List.of("lob", "mrd"), List.of("lob"), "", "")), mc -> {});
        act(ctx, "config_duels", size, mc -> ((ConfigScreen) mc.gui.screen()).testTab("duel"));
        act(ctx, "config_banlist", size, mc -> {
            ((ConfigScreen) mc.gui.screen()).testTab("banlist");
            ((ConfigScreen) mc.gui.screen()).testOpenList("banlist.forbidden", "");
        });
        ctx.runOnClient(mc -> ((ConfigScreen) mc.gui.screen()).testOpenList("banlist.ban_rules", ""));
        ctx.waitTicks(3);
        act(ctx, "config_regles", size, mc -> ((ConfigScreen) mc.gui.screen()).testScrollToBottom());
        ctx.setScreen(() -> null);
    }

    // =========================================================================== autres écrans

    private static void others(ClientGameTestContext ctx, String size) {
        var players = new ArrayList<Message.DiskPlayer>();
        for (int i = 1; i <= 9; i++) players.add(new Message.DiskPlayer("00000000-0000-0000-0000-00000000000" + i, "Duelliste_n" + i));
        var disk = new Message.DiskPlayers(15, players, List.of(new Message.DiskDuel("d1", List.of("Yugi_Mutou_2000", "Seto_Kaiba_Corp"), false, 4)));
        show(ctx, "disk", size, () -> new DiskScreen(disk), mc -> ((DiskScreen) mc.gui.screen()).toggle(players.get(1).playerUuid()));
        show(ctx, "salon", size, () -> new LobbyScreen(new Message.LobbyState(true, true, List.of(new Message.LobbyMember("Steve", 0, true),
                new Message.LobbyMember("Yugi_Mutou_2000", 1, false), new Message.LobbyMember("Seto_Kaiba_Corp", -1, false)), 0, "")), mc -> {});
        show(ctx, "defi", size, () -> new ChallengeOfferScreen(new Message.ChallengeOffer("Kaito_Tenjo_Galax", Message.ChallengeKind.TAG_DUEL, 30), null), mc -> {});
        show(ctx, "defi_choix", size, () -> new ChallengeChoiceScreen("Kaito_Tenjo_Galax", "00000000-0000-0000-0000-000000000001"), mc -> {});
        show(ctx, "carriere", size, () -> new com.ygocraft.mod.client.career.CareerScreen(new Message.CareerState(true, 5, 12)), mc -> {});
        show(ctx, "reglages", size, () -> new SettingsScreen(null), mc -> {});
        act(ctx, "reglages_bas", size, mc -> ((SettingsScreen) mc.gui.screen()).testScrollToBottom());

        long[] ids = {DRAGON, MAGICIAN, ELF, POT, FANG, BEAVER};
        var cards = new ArrayList<Message.CollectionEntry>();
        for (int i = 0; i < 40; i++) cards.add(new Message.CollectionEntry(ids[i % 6], 1 + i % 5));
        var offer = List.of(new Message.CollectionEntry(DRAGON, 1), new Message.CollectionEntry(POT, 2));
        show(ctx, "echange", size, () -> new TradeScreen(new Message.TradeState(true, "Seto_Kaiba_Corp", 12450, cards, offer, 100,
                List.of(new Message.CollectionEntry(MAGICIAN, 3)), 250, 1, 2, 0, "")), mc -> {});

        var odds = List.of(new Message.RarityOdds("common", 700), new Message.RarityOdds("rare", 200), new Message.RarityOdds("super_rare", 60),
                new Message.RarityOdds("ultra_rare", 30), new Message.RarityOdds("secret_rare", 10));
        var shop = new Message.ShopState(true, 560, List.of(new Message.ShopItem("lob", "Legend of Blue Eyes White Dragon", 100, DRAGON, 9, odds, "", "LOB"),
                new Message.ShopItem("mrd", "Metal Raiders", 100, ELF, 9, odds, "", "MRD"),
                new Message.ShopItem("psv", "Pharaoh's Servant", 100, POT, 9, odds, "", "PSV", true)), "");
        String[] rarities = {"secret_rare", "ultra_rare", "super_rare", "rare", "common", "common"};
        show(ctx, "boutique", size, () -> new ShopScreen(shop), mc -> {});
        act(ctx, "boutique_contenu", size, mc -> {
            var all = new ArrayList<Message.ContentCard>();
            for (int i = 0; i < 30; i++) all.add(new Message.ContentCard(ids[i % 6], rarities[i % 6], i % 3));
            ((ShopScreen) mc.gui.screen()).contents(new Message.BoosterContents("lob", all));
            ((ShopScreen) mc.gui.screen()).testFocusCard(DRAGON);
        });
        act(ctx, "boutique_ouverture", size, mc -> {
            var drawn = new ArrayList<Message.OpenedCard>();
            for (int i = 0; i < 9; i++) drawn.add(new Message.OpenedCard(ids[i % 6], rarities[i % 6]));
            ((ShopScreen) mc.gui.screen()).opened(new Message.BoosterOpened("lob", 460, drawn));
            ((ShopScreen) mc.gui.screen()).testFocusCard(DRAGON);
        });

        var page = new Message.CollectionPage(true, 0, 12, 452, 1240, 452, 12450, CollectionQuery.Filter.ALL, Set.of(Attribute.values()),
                Set.of(MonsterRace.values()), Set.of(1, 2, 3, 4, 5, 6, 7, 8), cards, Set.of("LOB", "MRD"), Set.of("common", "rare"), 14);
        show(ctx, "classeur", size, () -> new BinderScreen(page), mc -> ((BinderScreen) mc.gui.screen()).testClickCell(3));
        act(ctx, "classeur_filtres", size, mc -> ((BinderScreen) mc.gui.screen()).testClick("filters"));
        ctx.runOnClient(mc -> ((BinderScreen) mc.gui.screen()).testClick("tab:decks"));
        ctx.waitTicks(10);                                                       // réponse du serveur, remplacée par la scène
        var deck = new ArrayList<Long>();
        for (long id : ids) for (int i = 0; i < 3; i++) deck.add(id);
        var decks = new Message.DeckState(List.of(new Message.DeckSummary("a", "Magicien des Ténèbres", 40, 2, 5, true, MAGICIAN),
                new Message.DeckSummary("b", "Dragons Blancs", 18, 0, 0, false, DRAGON)), "a", "b", deck, List.of(), List.of(),
                List.of(new DeckProblem(DeckProblem.Code.MAIN_TOO_SMALL, 0, 40, 18), new DeckProblem(DeckProblem.Code.TOO_MANY_COPIES, POT, 1, 3)), null);
        act(ctx, "decks", size, mc -> ((BinderScreen) mc.gui.screen()).update(decks));
        ctx.runOnClient(mc -> ((BinderScreen) mc.gui.screen()).testClick("decktile:b"));
        ctx.waitTicks(10);
        act(ctx, "deck_editeur", size, mc -> ((BinderScreen) mc.gui.screen()).update(decks));

        // hors de l'écran de duel : mini-terrain, puis solde à côté de l'inventaire
        ctx.setScreen(() -> null);
        ctx.runOnClient(mc -> open(false));
        ctx.waitTicks(3);
        ctx.takeScreenshot("ui_mini_terrain_" + size);
        show(ctx, "inventaire", size, () -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player), mc -> {});
        ctx.setScreen(() -> null);
    }

    private static void show(ClientGameTestContext ctx, String name, String size, java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> screen,
                             java.util.function.Consumer<net.minecraft.client.Minecraft> then) {
        ctx.setScreen(screen);
        ctx.waitTicks(3);
        act(ctx, name, size, then);
    }

    private static void act(ClientGameTestContext ctx, String name, String size, java.util.function.Consumer<net.minecraft.client.Minecraft> action) {
        ctx.runOnClient(action::accept);
        ctx.waitTicks(3);
        check(ctx, name + " " + size);
        ctx.takeScreenshot("ui_" + name + "_" + size);
    }

    private static void open(boolean tag) {
        var duel = YgoClientNetworking.DUEL;
        duel.apply(tag ? new Message.DuelOpened("ui", 0, List.of("Steve", "Alex"), List.of("", ""), List.of("Steve_Constructeur", "Partenaire", "Seto_Kaiba_Corp", "Yugi_Mutou_2000"))
                : new Message.DuelOpened("ui", 0, List.of("Steve", "Bot"), List.of("", "ygocraft.bot.difficulty.expert"), List.of()));
        duel.apply(new Message.DuelSnapshot("ui", 1, view(tag, List.of()), List.of(new DuelEvent.TurnStarted(4, 1),
                new DuelEvent.CardDrawn(1, 0), new DuelEvent.Summoned(203, 1, com.ygocraft.engine.summon.SummonType.NORMAL),
                new DuelEvent.TurnStarted(5, 0), new DuelEvent.CardDrawn(0, 0))));
        duel.apply(new Message.DuelPrompt("ui", 1, Message.PromptKind.OPEN, 0, null, false,
                List.of(new ActivatableEffect(104, "activate", 0, 0, List.of()), new ActivatableEffect(111, "activate", 0, 0, List.of())), 142));
    }

    private static DuelView view(boolean tag, List<String> chain) {
        List<CardView> c = new ArrayList<>();
        long[] hand = {FANG, MAGICIAN, BEAVER, POT, ELF};
                for (int i = 0; i < 5; i++) c.add(card(101 + i, hand[i], 0, ZoneType.HAND, i, null, true, 0, 0));
        for (int i = 0; i < 5; i++) c.add(card(400 + i, 0, 1, ZoneType.HAND, i, null, false, 0, 0));
        c.add(card(111, ELF, 0, ZoneType.MONSTER_ZONE, 1, BattlePosition.FACE_UP_ATTACK, true, 1900, 1200));
        c.add(card(112, MAGICIAN, 0, ZoneType.MONSTER_ZONE, 2, BattlePosition.FACE_UP_DEFENSE, true, 2500, 2100));
        c.add(card(113, POT, 0, ZoneType.SPELL_TRAP_ZONE, 2, null, false, 0, 0));
        c.add(card(203, DRAGON, 1, ZoneType.MONSTER_ZONE, 2, BattlePosition.FACE_UP_ATTACK, true, 3000, 2500));
        c.add(card(204, 0, 1, ZoneType.SPELL_TRAP_ZONE, 3, null, false, 0, 0));
        c.add(card(205, POT, 1, ZoneType.GRAVEYARD, 0, null, true, 0, 0));
        c.add(card(206, BEAVER, 1, ZoneType.GRAVEYARD, 1, null, true, 0, 0));
        if (tag) for (int i = 0; i < 5; i++) c.add(card(300 + i, FANG, 0, ZoneType.HAND, CardView.PARTNER_HAND, null, true, 0, 0));
        return new DuelView(0, tag ? 12 : 5, 0, "MAIN1", List.of(5200, 8000), List.of(5, 5), List.of(29, 31), List.of(3, 0), c, chain, List.of(),
                tag ? List.of(0, 1) : List.of(), tag ? List.of(5, 5) : List.of());
    }

    private static CardView card(int uid, long id, int player, ZoneType zone, int seq, BattlePosition pos, boolean up, int atk, int def) {
        return new CardView(uid, id, player, zone, seq, pos, up, atk, def);
    }
}
