package com.ygocraft.gametest;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import com.ygocraft.mod.client.screen.DuelScreen;
import com.ygocraft.mod.duel.DuelManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.List;

/**
 * Lance le VRAI client Minecraft (sur GitHub Actions, écran virtuel), démarre un duel contre le
 * bot et joue quelques actions en passant par le vrai code de l'écran. Des captures sont
 * enregistrées à chaque étape (artefact « screenshots » du build GitHub).
 */
public final class DuelScreenClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();

            // profil créé à la connexion + cadeau de bienvenue (3 boosters de 9 cartes, solde 500)
            world.getServer().waitFor(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                return com.ygocraft.mod.profile.ProfileManager.get().online(player.getUUID())
                        .map(p -> p.starterGranted()).orElse(false);
            }, 20 * 20);
            int[] stats = world.getServer().computeOnServer(server -> {
                var p = com.ygocraft.mod.profile.ProfileManager.get()
                        .online(server.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow();
                return new int[]{p.totalCards(), (int) p.wallet()};
            });
            if (stats[0] != 27 || stats[1] != 500)
                throw new AssertionError("Cadeau de bienvenue inattendu : " + stats[0] + " cartes, solde " + stats[1]);
            ctx.takeScreenshot("00_bienvenue");
            // handshake de version (phase de configuration) : le serveur intégré a envoyé son ServerHello, même protocole
            var hello = com.ygocraft.mod.client.network.HandshakeClient.lastServerHello();
            if (hello == null) throw new AssertionError("Aucun handshake de version reçu");
            if (hello.protocol() != com.ygocraft.mod.network.ModInfo.protocol() || hello.protocol() <= 0)
                throw new AssertionError("Protocole du handshake inattendu : " + hello.protocol());
            System.out.println("[YGOCraft test] handshake OK : protocole " + hello.protocol() + ", version " + hello.modVersion());
            // fichiers de cartes : le serveur a annoncé ses fichiers ; ceux du .jar sont déjà connus → rien à télécharger
            for (int i = 0; i < 100 && com.ygocraft.mod.client.data.CardSyncClient.lastRequested() < 0; i++) ctx.waitTick();
            int requested = com.ygocraft.mod.client.data.CardSyncClient.lastRequested();
            if (requested != 0) throw new AssertionError("Fichiers de cartes redemandés alors qu'ils sont embarqués : " + requested);

            // Classeur offert à la bienvenue → clic droit (simulé côté serveur) → écran de collection
            boolean hasBinder = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst()
                    .getInventory().contains((java.util.function.Predicate<net.minecraft.world.item.ItemStack>)
                            s -> s.getItem() == com.ygocraft.mod.item.YgoItems.BINDER));
            if (!hasBinder) throw new AssertionError("Le Classeur n'a pas été offert à la bienvenue");
            boolean hasDisk = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst()
                    .getInventory().contains((java.util.function.Predicate<net.minecraft.world.item.ItemStack>)
                            s -> s.getItem() == com.ygocraft.mod.item.YgoItems.DUEL_DISK));
            if (!hasDisk) throw new AssertionError("Le Duel Disk n'a pas été offert à la bienvenue");
            // livre de recettes : toutes les recettes YGOCraft débloquées dès l'arrivée (advancement recipes/all_ygocraft_recipes)
            world.getServer().waitFor(server -> {
                var book = server.getPlayerList().getPlayers().getFirst().getRecipeBook();
                for (String r : new String[]{"binder", "duel_disk", "duel_disk_red", "duel_table", "trade_table", "portable_shop"})
                    if (!book.contains(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                            net.minecraft.resources.Identifier.fromNamespaceAndPath("ygocraft", r)))) return false;
                return true;
            }, 20 * 10);
            world.getServer().runOnServer(server ->
                    com.ygocraft.mod.collection.CollectionService.openFor(server.getPlayerList().getPlayers().getFirst()));
            ctx.waitForScreen(com.ygocraft.mod.client.screen.BinderScreen.class);
            ctx.waitTicks(80);                                   // téléchargement des miniatures
            ctx.takeScreenshot("00b_classeur");
            pixelArtSection(ctx);
            int collected = ctx.computeOnClient(mc ->
                    ((com.ygocraft.mod.client.screen.BinderScreen) mc.gui.screen()).page().totalCards());
            if (collected != 27) throw new AssertionError("Le Classeur affiche " + collected + " cartes au lieu de 27");
            testBinderBanlistIcons(ctx, world);
            // réglages du joueur : bouton du Classeur → écran, bascule enregistrée dans config/ygocraft/client.json
            clickBinder(ctx, "tab:settings");
            ctx.waitForScreen(com.ygocraft.mod.client.screen.SettingsScreen.class);
            ctx.waitTicks(5);
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.SettingsScreen) mc.gui.screen()).testChooseSleeve("classic_purple"));
            ctx.waitTicks(5);
            if (!"classic_purple".equals(com.ygocraft.mod.client.ClientConfig.current().sleeve())) throw new AssertionError("Pochette non enregistrée");
            // image de dos perso depuis une URL https (visible par soi seul), puis retour aux pochettes
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.SettingsScreen) mc.gui.screen())
                    .testUseUrl("https://images.ygoprodeck.com/images/cards_small/89631139.jpg"));
            ctx.runOnClient(mc -> com.ygocraft.mod.client.image.ClientImages.cardBack());      // déclenche le chargement
            for (int i = 0; i < 40 && "loading".equals(com.ygocraft.mod.client.image.ClientImages.cardBackStatus()); i++) {
                ctx.runOnClient(mc -> com.ygocraft.mod.client.image.ClientImages.cardBack());
                ctx.waitTicks(10);
            }
            ctx.waitTicks(10);
            String backStatus = com.ygocraft.mod.client.image.ClientImages.cardBackStatus();
            if (!"url".equals(backStatus)) throw new AssertionError("Image de dos par URL : " + backStatus);
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.SettingsScreen) mc.gui.screen()).testScrollToBottom());
            ctx.waitTicks(3);
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.SettingsScreen) mc.gui.screen()).testScrollToBottom());
            ctx.waitTicks(5);
            ctx.takeScreenshot("00c2_reglages_image_perso");
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.SettingsScreen) mc.gui.screen()).testUseUrl(""));
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.SettingsScreen) mc.gui.screen()).testScrollToTop());
            ctx.waitTicks(3);
            ctx.takeScreenshot("00c_reglages");
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.SettingsScreen) mc.gui.screen()).testClickRow(1));
            ctx.waitTicks(10);
            if (com.ygocraft.mod.client.ClientConfig.current().highlightPlayable())
                throw new AssertionError("Le réglage « surbrillance » n'a pas basculé");
            String saved = ctx.computeOnClient(mc -> {
                try { return java.nio.file.Files.readString(com.ygocraft.mod.client.ClientConfig.file()); }
                catch (java.io.IOException e) { return ""; }
            });
            if (!saved.contains("\"highlight_playable\": false"))
                throw new AssertionError("client.json non enregistré : " + saved);
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.SettingsScreen) mc.gui.screen()).testClickRow(1));   // on remet
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.SettingsScreen) mc.gui.screen()).testDone());        // Terminé
            ctx.waitForScreen(com.ygocraft.mod.client.screen.BinderScreen.class);
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.BinderScreen) mc.gui.screen()).testSearch("a"));
            ctx.waitTicks(20);
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.BinderScreen) mc.gui.screen()).testSearch(""));
            ctx.waitTicks(10);
            testBinderSortAndFilters(ctx);
            java.util.Set<Long> deckIds = testDeckManager(ctx, world);
            // Écran d'échange (un seul joueur en test : on affiche un état d'échange avec la vraie collection)
            java.util.List<com.ygocraft.core.protocol.Message.CollectionEntry> mine = world.getServer().computeOnServer(server -> {
                var p = com.ygocraft.mod.profile.ProfileManager.get()
                        .online(server.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow();
                return p.collectionView().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey())
                        .map(e -> new com.ygocraft.core.protocol.Message.CollectionEntry(e.getKey(), e.getValue())).toList();
            });
            var tradeState = new com.ygocraft.core.protocol.Message.TradeState(true, "Rival", 500, mine,
                    java.util.List.of(mine.getFirst()), 50, java.util.List.of(mine.get(1), mine.get(2)), 0, 1, 0, 2000, null);
            ctx.runOnClient(mc -> mc.gui.setScreen(new com.ygocraft.mod.client.screen.TradeScreen(tradeState)));
            ctx.waitTicks(60);
            ctx.takeScreenshot("00d_echange");
            ctx.setScreen(() -> null);
            ctx.waitTicks(5);
            ctx.setScreen(() -> null);

            // API Java pour les autres mods : disponible, et l'événement DUEL_STARTED est déclenché
            java.util.concurrent.atomic.AtomicInteger duelsStarted = new java.util.concurrent.atomic.AtomicInteger();
            boolean apiCards = world.getServer().computeOnServer(server -> {
                com.ygocraft.mod.api.YgoEvents.DUEL_STARTED.register((id, a, b) -> duelsStarted.incrementAndGet());
                return com.ygocraft.mod.api.YgoApi.get().cards().find(89631139L).isPresent();
            });
            if (!apiCards) throw new AssertionError("YgoApi : Blue-Eyes White Dragon introuvable");
            // Table de duel offerte, posée devant le joueur ; Maj + clic droit seul → duel d'entraînement contre le bot
            boolean hasTable = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst()
                    .getInventory().contains((java.util.function.Predicate<net.minecraft.world.item.ItemStack>)
                            s -> s.getItem() == com.ygocraft.mod.block.YgoBlocks.DUEL_TABLE_ITEM));
            if (!hasTable) throw new AssertionError("La Table de duel n'a pas été offerte à la bienvenue");
            world.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().getFirst();
                var pos = pl.blockPosition().relative(pl.getDirection(), 2);
                pl.level().setBlockAndUpdate(pos, com.ygocraft.mod.block.YgoBlocks.DUEL_TABLE.defaultBlockState());
                pl.level().setBlockAndUpdate(pos.relative(pl.getDirection().getClockWise(), 2),
                        com.ygocraft.mod.block.YgoBlocks.TRADE_TABLE.defaultBlockState());
            });
            ctx.waitTicks(20);
            ctx.takeScreenshot("00c_table_de_duel");
            // ---------------------------------------------------------------- salon de la Table (1v1 / 2v2, équipes, Prêt)
            world.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().getFirst();
                var pos = pl.blockPosition().relative(pl.getDirection(), 2);
                com.ygocraft.mod.duel.TableManager.onUse(pl, com.ygocraft.mod.block.DuelTableBlock.key(pl.level(), pos),
                        net.minecraft.world.phys.Vec3.atCenterOf(pos), false);
            });
            ctx.waitForScreen(com.ygocraft.mod.client.screen.LobbyScreen.class);
            boolean lobby1v1 = ctx.computeOnClient(mc -> !((com.ygocraft.mod.client.screen.LobbyScreen) mc.gui.screen()).state().tag());
            if (!lobby1v1) throw new AssertionError("Le salon de la Table doit s'ouvrir en 1v1");
            ctx.takeScreenshot("00d_salon_1v1");
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.LobbyScreen) mc.gui.screen())
                    .testAct(com.ygocraft.core.protocol.Message.LobbyOp.MODE, 1));
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.LobbyScreen) mc.gui.screen())
                    .testAct(com.ygocraft.core.protocol.Message.LobbyOp.TEAM, 1));
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.LobbyScreen) mc.gui.screen())
                    .testAct(com.ygocraft.core.protocol.Message.LobbyOp.READY, 1));
            ctx.waitTicks(10);
            var lobbyState = ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.LobbyScreen) mc.gui.screen()).state());
            if (!lobbyState.tag() || lobbyState.members().size() != 1 || lobbyState.members().getFirst().team() != 1
                    || !lobbyState.members().getFirst().ready())
                throw new AssertionError("Salon 2v2 inattendu : " + lobbyState);
            ctx.takeScreenshot("00e_salon_2v2_equipe_pret");
            ctx.runOnClient(mc -> mc.gui.screen().onClose());                     // Quitter : le salon se vide
            ctx.waitTicks(10);
            boolean stillIn = world.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().getFirst();
                var pos = pl.blockPosition().relative(pl.getDirection(), 2);
                return com.ygocraft.mod.duel.TableManager.isSeated(com.ygocraft.mod.block.DuelTableBlock.key(pl.level(), pos), pl.getUUID());
            });
            if (stillIn) throw new AssertionError("Quitter l'écran doit quitter le salon");
            // ---------------------------------------------------------------- Duel Disk dans le vide : joueurs à portée
            world.getServer().runOnServer(server -> com.ygocraft.mod.duel.DiskLobbyManager.showPlayers(server.getPlayerList().getPlayers().getFirst()));
            ctx.waitForScreen(com.ygocraft.mod.client.screen.DiskScreen.class);
            int listed = ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.DiskScreen) mc.gui.screen()).players().players().size());
            if (listed != 0) throw new AssertionError("Duel Disk : personne d'autre n'est connecté, liste = " + listed);
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.DiskScreen) mc.gui.screen()).testSetTag(true));
            ctx.waitTicks(5);
            ctx.takeScreenshot("00f_duel_disk_liste_2v2");
            ctx.runOnClient(mc -> mc.gui.screen().onClose());
            ctx.waitTicks(5);
            duelDiskScreensLayoutSection(ctx);
            world.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().getFirst();
                var pos = pl.blockPosition().relative(pl.getDirection(), 2);
                com.ygocraft.mod.duel.TableManager.onUse(pl, com.ygocraft.mod.block.DuelTableBlock.key(pl.level(), pos),
                        net.minecraft.world.phys.Vec3.atCenterOf(pos), true);
            });
            ctx.waitForScreen(DuelScreen.class);
            ctx.waitTicks(20);
            ctx.takeScreenshot("01_duel_ouvert");
            if (duelsStarted.get() < 1) throw new AssertionError("Événement DUEL_STARTED non déclenché");
            // liste des duels en cours (/ygo duels) : notre duel contre le bot y figure
            var running = world.getServer().computeOnServer(server -> DuelManager.get().running());
            if (running.size() != 1 || !running.getFirst().names().contains("Bot"))
                throw new AssertionError("Liste des duels en cours inattendue : " + running);
            // le duel utilise le deck actif validé, pas un deck aléatoire
            int seatMe = YgoClientNetworking.DUEL.bottomPlayer();
            var myHand = YgoClientNetworking.DUEL.view().cards().stream()
                    .filter(c -> c.zone() == ZoneType.HAND && c.controller() == seatMe).toList();
            if (myHand.isEmpty()) throw new AssertionError("Main de départ vide");
            for (CardView c : myHand)
                if (!deckIds.contains(c.cardId()))
                    throw new AssertionError("Carte " + c.cardId() + " en main mais absente du deck actif " + deckIds);

            // attendre notre tour (le bot joue peut-être en premier) en cliquant « Passer » à chaque invite de réponse
            waitForOurTurn(ctx);
            ctx.waitTicks(100);          // laisser le temps aux illustrations de se télécharger
            ctx.takeScreenshot("02_notre_tour");

            // sélectionner un monstre de Niveau <= 4 de notre main, puis « Invoquer »
            int me = YgoClientNetworking.DUEL.bottomPlayer();
            List<CardView> hand = YgoClientNetworking.DUEL.view().cards().stream()
                    .filter(c -> c.zone() == ZoneType.HAND && c.controller() == me).toList();
            boolean summoned = false;
            for (CardView c : hand) {
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(c.uid()));
                ctx.waitTicks(2);
                boolean canSummon = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys()
                        .contains("ygocraft.ui.action.summon"));
                if (!canSummon) continue;
                ctx.takeScreenshot("03_carte_selectionnee");
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testScrollDetail(-10));   // molette vers le bas
                ctx.waitTicks(2);
                ctx.takeScreenshot("03b_detail_defile");
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickButton("ygocraft.ui.action.summon"));
                ctx.waitTicks(10);
                if (YgoClientNetworking.DUEL.view().cards().stream()
                        .anyMatch(v -> v.zone() == ZoneType.MONSTER_ZONE && v.controller() == me)) {
                    summoned = true;
                    break;
                }
                // Niveau 5+ sans sacrifice : le serveur refuse → on annule le mode sélection et on essaie la suivante
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickButton("ygocraft.ui.cancel"));
            }
            ctx.takeScreenshot("04_apres_invocation");
            realitySection(ctx, world);
            // main sans monstre de Niveau 4 ou moins (tirage aléatoire) : on invoquera à un tour suivant
            if (!summoned) System.out.println("[YGOCraft test] pas de monstre invocable dans la main de départ");

            // aller jusqu'à une Battle Phase où l'on a un attaquant (le 1er tour du 1er joueur n'en a pas)
            ctx.takeScreenshot("05_tour_suivant");
            goToBattlePhaseWithAttacker(ctx, me);
            ctx.takeScreenshot("06_battle_phase");

            List<CardView> attackers = myAttackers(me);
            if (attackers.isEmpty()) throw new AssertionError("Aucun monstre en position d'attaque pour tester l'attaque");
            int logBefore = YgoClientNetworking.DUEL.eventLog().size();
            int attacker = attackers.getFirst().uid();
            var target = YgoClientNetworking.DUEL.view().cards().stream()
                    .filter(c -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() != me).findFirst();
            // GLISSER-DÉPOSER : notre monstre lâché sur le monstre adverse (ou sur le terrain adverse = attaque directe)
            ctx.runOnClient(mc -> {
                DuelScreen s = (DuelScreen) mc.gui.screen();
                var r = target.isPresent() ? s.testCardRects().get(target.get().uid())
                        : s.testSlot(false, ZoneType.MONSTER_ZONE, 2);
                s.testDrag(attacker, r.x() + r.w() / 2.0, r.y() + r.h() / 2.0, false);
            });
            ctx.waitTicks(8);
            ctx.takeScreenshot("07_attaque_animee");
            ctx.waitTicks(40);
            ctx.takeScreenshot("08_apres_attaque");
            // panneau de l'Extra Deck : ne doit jamais planter, même vide (deck sans Extra Deck)
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testOpenExtraDeck());
            ctx.waitTicks(3);
            var log = YgoClientNetworking.DUEL.eventLog();
            boolean attacked = log.subList(Math.min(logBefore, log.size()), log.size()).stream().anyMatch(ev ->
                    ev instanceof com.ygocraft.engine.event.DuelEvent.AttackDeclared a && a.attackerUid() == attacker);
            boolean swords = YgoClientNetworking.DUEL.view().cards().stream().anyMatch(c -> c.cardId() == 72302403L   // Swords of Revealing Light
                    && c.controller() != me && c.faceUp() && c.zone() == ZoneType.SPELL_TRAP_ZONE);
            if (!attacked && swords && "ygocraft.duel.error.cannot_attack".equals(YgoClientNetworking.DUEL.lastErrorKey()))
                System.out.println("[YGOCraft test] attaque refusée à bon droit : Swords of Revealing Light adverse");
            else if (!attacked) throw new AssertionError("L'attaque par glisser-déposer n'a pas été déclarée (erreur : "
                    + YgoClientNetworking.DUEL.lastErrorKey() + ")");

            if (YgoClientNetworking.DUEL.lastErrorKey() != null)
                System.out.println("[YGOCraft test] dernière erreur affichée : " + YgoClientNetworking.DUEL.lastErrorKey());

            // ---------------------------------------------------------------- choix pendant la résolution (panneau)
            // invite SELECT simulée côté client (aucune carte du LOB scriptée ne demande encore de choix) :
            // 2 cartes de notre main visibles + 1 carte cachée (dos), choisir exactement 1
            var mineHand = YgoClientNetworking.DUEL.view().cards().stream()
                    .filter(c -> c.zone() == com.ygocraft.engine.state.ZoneType.HAND && c.controller() == YgoClientNetworking.DUEL.bottomPlayer())
                    .limit(2).toList();
            var oppHand = YgoClientNetworking.DUEL.view().cards().stream()
                    .filter(c -> c.zone() == com.ygocraft.engine.state.ZoneType.HAND && c.controller() != YgoClientNetworking.DUEL.bottomPlayer())
                    .findFirst().orElseThrow();
            java.util.List<com.ygocraft.engine.decision.PendingDecision.ActivatableEffect> choices = new java.util.ArrayList<>();
            for (var c : mineHand) choices.add(new com.ygocraft.engine.decision.PendingDecision.ActivatableEffect(c.uid(), Long.toString(c.cardId()), 1, 1, java.util.List.of()));
            choices.add(new com.ygocraft.engine.decision.PendingDecision.ActivatableEffect(oppHand.uid(), "0", 1, 1, java.util.List.of()));
            var fake = new com.ygocraft.core.protocol.Message.DuelPrompt(YgoClientNetworking.DUEL.duelId(), YgoClientNetworking.DUEL.seq(),
                    PromptKind.SELECT, YgoClientNetworking.DUEL.bottomPlayer(), "ygocraft.select.fusion_monster", false, choices, 30);
            ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(fake));
            ctx.waitTicks(30);
            int shown = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testSelectCandidates().size());
            if (shown != 3) throw new AssertionError("Le panneau de choix montre " + shown + " cartes au lieu de 3");
            int pick = mineHand.getFirst().uid();
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickSelect(pick));
            ctx.waitTicks(5);
            ctx.takeScreenshot("09_choix_resolution");

            // ---------------------------------------------------------------- Cimetières consultables + carte révélée
            var gyView = YgoClientNetworking.DUEL.view();
            int meSeat = YgoClientNetworking.DUEL.bottomPlayer();
            boolean myGy = gyView.cards().stream().anyMatch(c -> c.zone() == com.ygocraft.engine.state.ZoneType.GRAVEYARD && c.controller() == meSeat);
            boolean oppGy = gyView.cards().stream().anyMatch(c -> c.zone() == com.ygocraft.engine.state.ZoneType.GRAVEYARD && c.controller() != meSeat);
            if (myGy || oppGy) {
                boolean opened = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen())
                        .testOpenPile(myGy, com.ygocraft.engine.state.ZoneType.GRAVEYARD));
                if (!opened) throw new AssertionError("Le Cimetière ne s'ouvre pas au clic");
                // dessus de la pile = plus grande séquence = première carte du panneau
                var shownPile = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testSelectCandidates());
                int topUid = gyView.cards().stream().filter(c -> c.zone() == com.ygocraft.engine.state.ZoneType.GRAVEYARD
                                && (c.controller() == meSeat) == myGy)
                        .max(java.util.Comparator.comparingInt(com.ygocraft.engine.state.CardView::sequence)).orElseThrow().uid();
                if (shownPile.getFirst() != topUid) throw new AssertionError("Le panneau du Cimetière ne commence pas par la dernière carte envoyée");
                ctx.waitTicks(20);
                int focusUid = shownPile.getFirst();
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickSelect(focusUid));   // clic = détail de la carte
                ctx.waitTicks(10);
                ctx.takeScreenshot("10_cimetiere_consulte");
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClosePile());
            } else {
                System.out.println("[YGOCraft test] aucun Cimetière non vide à ce stade : panneau non capturé");
            }
            long revealedId = gyView.cards().stream().filter(c -> !c.hidden()).findFirst().orElseThrow().cardId();
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testReveal(1 - meSeat, revealedId));
            ctx.waitTicks(20);
            ctx.takeScreenshot("11_carte_revelee");

            // ---------------------------------------------------------------- marqueurs (tours restants, compteurs) sur les cartes
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClearOverlays());
            var markView = YgoClientNetworking.DUEL.view();
            var onField = markView.cards().stream().filter(c -> c.zone().isOnField() && c.faceUp() && !c.hidden()).findFirst();
            if (onField.isPresent()) {
                int markUid = onField.get().uid();
                var withMarkers = new com.ygocraft.engine.state.DuelView(markView.viewer(), markView.turnNumber(), markView.turnPlayer(),
                        markView.phase(), markView.lifePoints(), markView.handSizes(), markView.deckSizes(), markView.extraSizes(),
                        markView.cards(), markView.chain(), java.util.List.of(
                        new com.ygocraft.engine.state.DuelView.Marker(markUid, com.ygocraft.engine.state.DuelView.Marker.TURNS_LEFT, 3),
                        new com.ygocraft.engine.state.DuelView.Marker(markUid, com.ygocraft.engine.state.DuelView.Marker.NO_ATTACK_UNTIL, 5)));
                ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(
                        YgoClientNetworking.DUEL.duelId(), YgoClientNetworking.DUEL.seq(), withMarkers, java.util.List.of())));
                ctx.waitTicks(5);
                var shownMarkers = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testMarkers(markUid));
                if (shownMarkers.size() != 2 || !shownMarkers.getFirst().equals("3T"))
                    throw new AssertionError("Marqueurs affichés : " + shownMarkers);
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(markUid));   // détail : texte complet
                ctx.waitTicks(10);
                ctx.takeScreenshot("12_marqueurs_tours");
            } else {
                System.out.println("[YGOCraft test] aucune carte face recto sur le Terrain : marqueurs non capturés");
            }
            // ---------------------------------------------------------------- Pendules : zones, Échelles, Invocation, Extra Deck
            var base = YgoClientNetworking.DUEL.view();
            int pMe = YgoClientNetworking.DUEL.bottomPlayer();
            var cards = new java.util.ArrayList<>(base.cards().stream().filter(c -> c.zone() != ZoneType.SPELL_TRAP_ZONE).toList());
            var atk = com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK;
            var markers = new java.util.ArrayList<com.ygocraft.engine.state.DuelView.Marker>();
            long[][] scales = {{900, 94415058L, pMe, 5}, {901, 20409757L, pMe, 6}, {902, 43785278L, 1 - pMe, 5}, {903, 4239451L, 1 - pMe, 6}};
            for (long[] sc : scales) {
                cards.add(new CardView((int) sc[0], sc[1], (int) sc[2], ZoneType.SPELL_TRAP_ZONE, (int) sc[3], atk, true, 0, 0));
                markers.add(new com.ygocraft.engine.state.DuelView.Marker((int) sc[0],
                        com.ygocraft.engine.state.DuelView.Marker.PENDULUM_SCALE, sc[0] == 900 ? 1 : sc[0] == 901 ? 8 : sc[0] == 902 ? 2 : 3));
            }
            cards.add(new CardView(910, 17390179L, pMe, ZoneType.HAND, 9, atk, false, 0, 0));
            cards.add(new CardView(911, 16178681L, pMe, ZoneType.EXTRA_DECK, 0, atk, true, 0, 0));
            cards.add(new CardView(912, 78835747L, 1 - pMe, ZoneType.EXTRA_DECK, 0, atk, true, 0, 0));
            for (int uid : new int[]{910, 911}) markers.add(new com.ygocraft.engine.state.DuelView.Marker(uid,
                    com.ygocraft.engine.state.DuelView.Marker.PENDULUM_SUMMONABLE, 1));
            var pend = new com.ygocraft.engine.state.DuelView(base.viewer(), base.turnNumber(), base.turnPlayer(), base.phase(),
                    base.lifePoints(), base.handSizes(), base.deckSizes(), base.extraSizes(), cards, base.chain(), markers);
            ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(
                    YgoClientNetworking.DUEL.duelId(), YgoClientNetworking.DUEL.seq(), pend, java.util.List.of())));
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClearOverlays());
            ctx.waitTicks(10);
            ctx.takeScreenshot("13_zones_pendule");
            // effets du duel (client.fx) : grosse Invocation, activation et dégâts simulés, puis retour à la vue d'avant
            var fxCards = new java.util.ArrayList<>(cards.stream().filter(c -> c.zone() != ZoneType.MONSTER_ZONE).toList());
            fxCards.add(new CardView(920, 89631139L, pMe, ZoneType.MONSTER_ZONE, 2, atk, true, 3000, 2500));
            var fxView = new com.ygocraft.engine.state.DuelView(base.viewer(), base.turnNumber(), base.turnPlayer(), base.phase(),
                    base.lifePoints(), base.handSizes(), base.deckSizes(), base.extraSizes(), fxCards, base.chain(), markers);
            ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(
                    YgoClientNetworking.DUEL.duelId(), YgoClientNetworking.DUEL.seq(), fxView, java.util.List.of(
                    new com.ygocraft.engine.event.DuelEvent.Summoned(920, pMe, com.ygocraft.engine.summon.SummonType.values()[0]),
                    new com.ygocraft.engine.event.DuelEvent.ChainLinkAdded(1, 900, "", pMe),
                    new com.ygocraft.engine.event.DuelEvent.LifePointsChanged(1 - pMe, 8000, 5000)))));
            ctx.waitTicks(4);
            ctx.takeScreenshot("13f_effets_duel");
            ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(
                    YgoClientNetworking.DUEL.duelId(), YgoClientNetworking.DUEL.seq(), pend, java.util.List.of())));
            ctx.waitTicks(5);
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testBeginPendulum());
            ctx.waitTicks(5);
            var offered = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testSelectCandidates());
            if (!offered.containsAll(java.util.List.of(910, 911)) || offered.size() != 2)
                throw new AssertionError("Invocation Pendule : main + Extra Deck face recto attendus, proposés " + offered);
            ctx.takeScreenshot("14_invocation_pendule");
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testPickCards(java.util.List.of(910, 911)));
            ctx.waitTicks(5);
            var zones = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testLegalZones());
            if (zones.isEmpty()) throw new AssertionError("Choix des cases Pendule : aucune case proposée");
            ctx.takeScreenshot("14b_choix_des_cases");
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClearOverlays());
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickZone(false, ZoneType.EXTRA_DECK));
            ctx.waitTicks(5);
            ctx.takeScreenshot("15_extra_adverse_face_recto");
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClosePile());
            ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(
                    YgoClientNetworking.DUEL.duelId(), YgoClientNetworking.DUEL.seq(), base, java.util.List.of())));

            graveyardTargetsAndDirectAttack(ctx);
            consultDuringChoices(ctx);
            newCardsSection(ctx);
            abyrSection(ctx);
            ltgySection(ctx);
            jotlSection(ctx);
            docsSection(ctx);
        boshSection(ctx);

            // ---------------------------------------------------------------- boutique de boosters
            ctx.setScreen(() -> null);
            ctx.waitTicks(5);
            String noAccess = world.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().getFirst();
                // sans PNJ ni Boutique portable : pas de boutique (le bouton du Classeur et /ygo shop n'existent plus)
                if (com.ygocraft.mod.collection.ShopAccess.allowed(pl)) return "accès sans PNJ ni Boutique portable";
                if (server.getCommands().getDispatcher().getRoot().getChild("ygo").getChild("shop") != null) return "/ygo shop existe encore";
                pl.getInventory().add(new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.PORTABLE_SHOP));
                com.ygocraft.mod.item.YgoItems.PORTABLE_SHOP.use(pl.level(), pl, net.minecraft.world.InteractionHand.MAIN_HAND);
                return "";
            });
            if (!noAccess.isEmpty()) throw new AssertionError("Boutique : " + noAccess);
            ctx.waitForScreen(com.ygocraft.mod.client.screen.ShopScreen.class);
            ctx.waitTicks(60);
            ctx.takeScreenshot("20_boutique");
            var shopState = ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).state());
            if (shopState.items().isEmpty()) throw new AssertionError("La boutique ne propose aucun booster");
            if (!com.ygocraft.core.booster.SealedBoosters.RANDOM_ID.equals(shopState.items().getFirst().id()))
                throw new AssertionError("Le Booster aléatoire n'est pas en tête de la boutique : " + shopState.items().getFirst().id());
            if (shopState.items().size() < 2 || shopState.items().getFirst().price() * 2 < shopState.items().get(1).price()
                    || shopState.items().getFirst().price() >= shopState.items().get(1).price())
                throw new AssertionError("Le Booster aléatoire doit coûter la moitié d'un booster : " + shopState.items());
            if (shopState.items().getFirst().locked()) throw new AssertionError("Le premier booster de la boutique est verrouillé");
            shopScrollSection(ctx, shopState);
            lockedBoosterSection(ctx, shopState);
            var booster = shopState.items().get(1);                 // [0] = Booster aléatoire (sans image de paquet)
            if (booster.imageUrl().isEmpty()) throw new AssertionError("Le booster n'a pas d'image de paquet");
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).testShowContents(booster.id()));
            ctx.waitFor(mc -> mc.gui.screen() instanceof com.ygocraft.mod.client.screen.ShopScreen s && s.contentsShown() != null, 200);
            ctx.waitTicks(60);
            ctx.takeScreenshot("20b_contenu_booster");
            var packContents = ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).contentsShown());
            if (packContents.cards().size() < 50) throw new AssertionError("Aperçu du contenu : seulement " + packContents.cards().size() + " cartes");
            long walletBefore = shopState.wallet();
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).testBuy(booster.id()));
            ctx.waitFor(mc -> mc.gui.screen() instanceof com.ygocraft.mod.client.screen.ShopScreen s && s.opening() != null, 200);
            ctx.waitTicks(16);
            ctx.takeScreenshot("21_ouverture_en_cours");
            ctx.waitTicks(80);
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).testFocusCard(
                    ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).opening().cards().getLast().cardId()));
            ctx.waitTicks(40);
            ctx.takeScreenshot("22_booster_ouvert");
            var opened = ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).opening());
            if (opened.cards().size() != booster.cardsPerPack())
                throw new AssertionError("Booster ouvert : " + opened.cards().size() + " cartes au lieu de " + booster.cardsPerPack());
            if (opened.wallet() != walletBefore - booster.price())
                throw new AssertionError("Solde après achat : " + opened.wallet() + " (attendu " + (walletBefore - booster.price()) + ")");

            // ---------------------------------------------------------------- achat groupé : x1, x5, x10, x Max
            shopBulkSection(ctx, world, booster);

            // ---------------------------------------------------------------- boosters scellés dans les coffres
            int[] chest = world.getServer().computeOnServer(server -> {
                var table = server.reloadableRegistries().getLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.SIMPLE_DUNGEON);
                var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(server.overworld())
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.ZERO)
                        .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                int withBooster = 0, locked = 0;
                for (int i = 0; i < 200; i++) {
                    boolean found = false;
                    for (var stack : table.getRandomItems(params)) {
                        if (stack.getItem() != com.ygocraft.mod.item.YgoItems.SEALED_BOOSTER) continue;
                        found = true;
                        String id = com.ygocraft.mod.item.SealedBoosterItem.boosterId(stack);
                        if (id.contains("mrd")) locked++;                      // Metal Raiders n'est pas débloqué
                    }
                    if (found) withBooster++;
                }
                return new int[]{withBooster, locked};
            });
            System.out.println("YGOCraft gametest: " + chest[0] + "/200 dungeon chests had a sealed booster");
            if (chest[0] < 60 || chest[0] > 140) throw new AssertionError("Boosters dans les coffres : " + chest[0] + "/200 (≈ 100 attendu)");
            if (chest[1] != 0) throw new AssertionError("Un booster d'une extension verrouillée est sorti d'un coffre");
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                String err = com.ygocraft.mod.collection.ShopService.openSealed(player, com.ygocraft.core.booster.SealedBoosters.RANDOM_ID);
                if (err != null) throw new AssertionError("Ouverture du Booster aléatoire refusée : " + err);
            });
            ctx.waitFor(mc -> mc.gui.screen() instanceof com.ygocraft.mod.client.screen.ShopScreen s && s.opening() != null
                    && s.opening().boosterId().equals(com.ygocraft.core.booster.SealedBoosters.RANDOM_ID), 200);
            ctx.waitTicks(100);
            ctx.takeScreenshot("23_booster_aleatoire_ouvert");

            // ---------------------------------------------------------------- booster scellé en main : clic droit = 1, Maj + clic droit = toute la pile
            int[] sealed = world.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().getFirst();
                var stack = com.ygocraft.mod.item.SealedBoosterItem.create(com.ygocraft.core.booster.SealedBoosters.RANDOM_ID,
                        net.minecraft.network.chat.Component.translatable("item.ygocraft.sealed_booster.random"));
                stack.setCount(4);
                pl.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, stack);
                boolean creative = pl.getAbilities().instabuild;
                pl.getAbilities().instabuild = false;                     // les boosters doivent être consommés
                var item = pl.getMainHandItem().getItem();
                item.use(pl.level(), pl, net.minecraft.world.InteractionHand.MAIN_HAND);
                int afterOne = pl.getMainHandItem().getCount();
                pl.setShiftKeyDown(true);
                item.use(pl.level(), pl, net.minecraft.world.InteractionHand.MAIN_HAND);
                pl.setShiftKeyDown(false);
                int afterAll = pl.getMainHandItem().isEmpty() ? 0 : pl.getMainHandItem().getCount();
                pl.getAbilities().instabuild = creative;
                return new int[]{afterOne, afterAll};
            });
            if (sealed[0] != 3 || sealed[1] != 0)
                throw new AssertionError("Boosters scellés : après clic droit " + sealed[0] + " (attendu 3), après Maj + clic droit " + sealed[1] + " (attendu 0)");
            ctx.waitFor(mc -> mc.gui.screen() instanceof com.ygocraft.mod.client.screen.ShopScreen s && s.opening() != null
                    && s.opening().packs() == 3, 200);
            ctx.waitTicks(60);
            ctx.takeScreenshot("23b_trois_boosters_scelles_ouverts");

            // ---------------------------------------------------------------- monnaie : sacs d'argent et solde dans l'inventaire
            int[] bags = world.getServer().computeOnServer(server -> {
                var table = server.reloadableRegistries().getLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.SIMPLE_DUNGEON);
                var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(server.overworld())
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.ZERO)
                        .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                int[] n = new int[3];
                for (int i = 0; i < 500; i++)
                    for (var stack : table.getRandomItems(params)) {
                        if (stack.getItem() == com.ygocraft.mod.item.YgoItems.MONEY_BAG_SMALL) n[0]++;
                        if (stack.getItem() == com.ygocraft.mod.item.YgoItems.MONEY_BAG_MEDIUM) n[1]++;
                        if (stack.getItem() == com.ygocraft.mod.item.YgoItems.MONEY_BAG_LARGE) n[2]++;
                    }
                return n;
            });
            System.out.println("YGOCraft gametest: money bags in 500 chests: " + bags[0] + " small, " + bags[1] + " medium, " + bags[2] + " large");
            if (bags[0] < 30 || bags[0] > 140 || bags[1] < 5 || bags[1] > 70 || bags[2] > bags[1] || bags[1] > bags[0])
                throw new AssertionError("Sacs d'argent dans les coffres : " + java.util.Arrays.toString(bags));
            long[] bagUse = world.getServer().computeOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var profile = com.ygocraft.mod.profile.ProfileManager.get().online(player.getUUID()).orElseThrow();
                long before = profile.wallet();
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                        new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.MONEY_BAG_LARGE, 2));
                player.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND)
                        .use(player.level(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
                player.getInventory().add(new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.MONEY_BAG_SMALL, 3));
                player.getInventory().add(new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.MONEY_BAG_MEDIUM));
                return new long[]{before, profile.wallet()};
            });
            long gained = bagUse[1] - bagUse[0];
            if (gained < 400 || gained > 800) throw new AssertionError("Gros sac d'argent : +" + gained + " (400–800 attendu)");
            ctx.waitFor(mc -> com.ygocraft.mod.client.screen.WalletHud.balance() == bagUse[1], 100);
            ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(
                    net.minecraft.client.Minecraft.getInstance().player));
            ctx.waitTicks(10);
            ctx.takeScreenshot("38_inventaire_solde");
            ctx.setScreen(() -> null);

            // ---------------------------------------------------------------- Classeur : vendre les exemplaires en trop
            world.getServer().runOnServer(server ->
                    com.ygocraft.mod.collection.CollectionService.openFor(server.getPlayerList().getPlayers().getFirst()));
            ctx.waitForScreen(com.ygocraft.mod.client.screen.BinderScreen.class);
            long extraCard = ctx.computeOnClient(mc -> binder(mc).page().entries().getFirst().cardId());
            long[] beforeSale = world.getServer().computeOnServer(server -> {
                var profile = com.ygocraft.mod.profile.ProfileManager.get()
                        .online(server.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow();
                profile.lock().lock();
                try {
                    profile.addCards(extraCard, 6);
                    return new long[]{profile.count(extraCard), profile.wallet()};
                } finally {
                    profile.lock().unlock();
                }
            });
            world.getServer().runOnServer(server ->
                    com.ygocraft.mod.collection.CollectionService.openFor(server.getPlayerList().getPlayers().getFirst()));
            ctx.waitFor(mc -> mc.gui.screen() instanceof com.ygocraft.mod.client.screen.BinderScreen b && b.testSurplus() >= 6, 100);
            ctx.waitTicks(5);
            boolean focused = ctx.computeOnClient(mc -> {
                var entries = binder(mc).page().entries();
                for (int i = 0; i < entries.size(); i++)
                    if (entries.get(i).cardId() == extraCard) return binder(mc).testClickCell(i);
                return false;
            });
            if (!focused) throw new AssertionError("Carte en trop introuvable sur la page du Classeur");
            ctx.waitTicks(2);
            if (!ctx.computeOnClient(mc -> binder(mc).testClick("sell:one"))) throw new AssertionError("Bouton « Vendre 1 » absent");
            ctx.waitFor(mc -> !binder(mc).testSellStatus().isEmpty(), 100);
            ctx.waitTicks(10);
            long[] afterOne = world.getServer().computeOnServer(server -> {
                var profile = com.ygocraft.mod.profile.ProfileManager.get()
                        .online(server.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow();
                return new long[]{profile.count(extraCard), profile.wallet()};
            });
            if (afterOne[0] != beforeSale[0] - 1 || afterOne[1] != beforeSale[1] + 1)
                throw new AssertionError("Vendre 1 : " + java.util.Arrays.toString(beforeSale) + " -> " + java.util.Arrays.toString(afterOne));
            ctx.runOnClient(mc -> binder(mc).testClick("sell:all"));      // 1er clic : demande de confirmation
            ctx.waitTicks(2);
            ctx.takeScreenshot("39_classeur_vendre_surplus");
            int surplusBefore = ctx.computeOnClient(mc -> binder(mc).testSurplus());
            var sellLayout = ctx.computeOnClient(mc -> binder(mc).testLayoutProblems());
            if (!sellLayout.isEmpty()) throw new AssertionError("Classeur (vente) : " + sellLayout);
            if (!ctx.computeOnClient(mc -> binder(mc).testClick("sell:all"))) throw new AssertionError("Bouton « Vendre le surplus » absent");
            ctx.waitFor(mc -> binder(mc).testSurplus() == 0, 100);
            ctx.waitTicks(5);
            if (!ctx.computeOnClient(mc -> binder(mc).testSellStatus()).contains("(+" + surplusBefore + ")"))
                throw new AssertionError("Message de vente : " + ctx.computeOnClient(mc -> binder(mc).testSellStatus()));
            ctx.takeScreenshot("39b_classeur_surplus_vendu");
            int maxCopies = world.getServer().computeOnServer(server -> com.ygocraft.mod.profile.ProfileManager.get()
                    .online(server.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow()
                    .collectionView().values().stream().mapToInt(Integer::intValue).max().orElse(0));
            if (maxCopies > 3) throw new AssertionError("Après « Vendre le surplus », une carte a encore " + maxCopies + " exemplaires");
            ctx.setScreen(() -> null);

            // ---------------------------------------------------------------- modèles 3D du Classeur et du Duel Disk
            ctx.setScreen(() -> null);
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                        new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.BINDER));
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,
                        new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.DUEL_DISK));
            });
            ctx.waitTicks(40);
            ctx.takeScreenshot("30_objets_en_main_1re_personne");
            ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
            ctx.waitTicks(20);
            ctx.takeScreenshot("31_objets_en_main_3e_personne");
            ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(
                    net.minecraft.client.Minecraft.getInstance().player));
            ctx.waitTicks(20);
            ctx.takeScreenshot("32_inventaire_icones");
            ctx.setScreen(() -> null);
            // ---------------------------------------------------------------- Duel Disk en 16 couleurs
            int dyeRecipes = world.getServer().computeOnServer(server -> {
                int n = 0;
                for (String c : new String[]{"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
                        "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"})
                    if (server.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                            net.minecraft.resources.Identifier.fromNamespaceAndPath("ygocraft", "duel_disk_" + c))).isPresent()) n++;
                return n;
            });
            if (dyeRecipes != 16) throw new AssertionError("Recettes de teinture du Duel Disk chargées : " + dyeRecipes + "/16");
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                int[] colors = {0xB02E26, 0x3C44AA, 0x5E7C16, 0xFED83D, 0x1D1D21, 0xF9FFFE};
                for (int i = 0; i < colors.length; i++) {
                    var disk = new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.DUEL_DISK);
                    disk.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(colors[i]));
                    player.getInventory().setItem(3 + i, disk);
                }
                var red = new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.DUEL_DISK);
                red.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0xB02E26));
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, red);
            });
            ctx.waitTicks(20);
            ctx.takeScreenshot("33_duel_disks_couleurs");
            // ---------------------------------------------------------------- Duel Disk porté au bras gauche (dans l'inventaire)
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst()
                    .setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, net.minecraft.world.item.ItemStack.EMPTY));
            ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
            ctx.waitTicks(45);
            int wearers = ctx.computeOnClient(mc -> com.ygocraft.mod.client.render.DuelDiskArmLayer.knownWearers());
            if (wearers < 1) throw new AssertionError("Le client ne sait pas que le joueur porte un Duel Disk");
            ctx.takeScreenshot("34_duel_disk_au_bras_face");
            ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
            ctx.waitTicks(10);
            ctx.takeScreenshot("35_duel_disk_au_bras_dos");
            // tenu en main secondaire : même rendu (au poignet), rien dans la main
            world.getServer().runOnServer(server -> {
                var red = new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.DUEL_DISK);
                red.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0xB02E26));
                server.getPlayerList().getPlayers().getFirst().setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, red);
            });
            ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
            ctx.waitTicks(20);
            ctx.takeScreenshot("36_duel_disk_en_main_secondaire");
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst()
                    .setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, net.minecraft.world.item.ItemStack.EMPTY));
            ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            // ---------------------------------------------------------------- touche « Défier » : choix puis proposition en écran
            boolean keyBound = ctx.computeOnClient(mc -> com.ygocraft.mod.client.challenge.ChallengeKeys.challenge != null
                    && com.ygocraft.mod.client.challenge.ChallengeKeys.challenge.getName().equals("key.ygocraft.challenge"));
            if (!keyBound) throw new AssertionError("Touche « Défier » non enregistrée");
            ctx.runOnClient(mc -> com.ygocraft.mod.client.challenge.ChallengeKeys.testChallenge("Kaito", "00000000-0000-0000-0000-000000000001"));
            ctx.waitTicks(5);
            ctx.takeScreenshot("36_defi_choix");
            ctx.setScreen(() -> new com.ygocraft.mod.client.challenge.ChallengeOfferScreen(
                    new com.ygocraft.core.protocol.Message.ChallengeOffer("Kaito", com.ygocraft.core.protocol.Message.ChallengeKind.DUEL, 30), null));
            ctx.waitTicks(5);
            ctx.takeScreenshot("37_defi_propose");
            ctx.setScreen(() -> null);
            // ---------------------------------------------------------------- PNJ Marchand de boosters
            merchantSection(ctx, world);
            // ---------------------------------------------------------------- Duellistes errants (bots)
            tagDuelScreenSection(ctx, world);
            pendulumDuelSection(ctx, world);
            duelistSection(ctx, world);
            // touche R hors duel, sans viser de joueur = Duel Disk utilisé dans le vide : joueurs à portée (24e-ui-5)
            // (avant : le duel principal était encore en cours, et R y ramène pendant un duel)
            ctx.setScreen(() -> null);
            ctx.waitFor(mc -> !com.ygocraft.mod.client.screen.DuelAwayHud.duelActive(), 200);
            ctx.waitTicks(2);
            ctx.getInput().pressKey(com.ygocraft.mod.client.challenge.ChallengeKeys.challenge);
            ctx.waitForScreen(com.ygocraft.mod.client.screen.DiskScreen.class);
            ctx.waitTicks(5);
            ctx.takeScreenshot("36a_touche_r_joueurs_a_portee");
            ctx.setScreen(() -> null);
            // ---------------------------------------------------------------- onglet créatif, recettes, Table d'échange
            int recipes = world.getServer().computeOnServer(server -> {
                int n = 0;
                for (String r : new String[]{"duel_disk", "binder", "duel_table", "trade_table"})
                    if (server.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                            net.minecraft.resources.Identifier.fromNamespaceAndPath("ygocraft", r))).isPresent()) n++;
                return n;
            });
            if (recipes != 4) throw new AssertionError("Recettes YGOCraft chargées : " + recipes + "/4");
            orichalcumSection(world);
            imageFallbackSection(ctx);
            millenniumSection(ctx, world);
            if (!net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.containsKey(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("ygocraft", "main")))
                throw new AssertionError("Onglet créatif YGOCraft absent");
            // ---------------------------------------------------------------- villageois Marchand de boosters
            boosterVillagerSection(ctx, world);
            // ---------------------------------------------------------------- partage de decks (avant les dons admin)
            deckShareSection(world);
            // ---------------------------------------------------------------- commandes d'administration (en dernier : remplit la collection)
            adminCommandsSection(world);
            // ---------------------------------------------------------------- /ygo config (opérateurs)
            configSection(ctx, world);
            // ---------------------------------------------------------------- API des add-ons (2e joueur simulé)
            organizedDuelSection(ctx, world);
        }
    }

    /** {@code /ygo config} : écran, enregistrement appliqué en direct, recherche par nom, refus d'un non-opérateur. */
    private static void configSection(ClientGameTestContext ctx, TestSingleplayerContext world) {
        ctx.setScreen(() -> null);
        String before = world.getServer().computeOnServer(server -> readConfig());
        world.getServer().runOnServer(server -> {
            var me = server.getPlayerList().getPlayers().getFirst();
            server.getPlayerList().op(me.nameAndId());
            server.getCommands().performPrefixedCommand(me.createCommandSourceStack(), "ygo config");
        });
        ctx.waitForScreen(com.ygocraft.mod.client.screen.ConfigScreen.class);
        ctx.waitTicks(5);
        ctx.takeScreenshot("60_config_deblocage");
        onConfig(ctx, c -> c.testChoose("unlock.mode", "progressive"));
        ctx.waitTicks(3);
        ctx.takeScreenshot("60b_config_progressif");
        onConfig(ctx, c -> c.testChoose("unlock.mode", "fixed"));
        onConfig(ctx, c -> c.testTab("economy"));
        ctx.waitTicks(2);
        onConfig(ctx, c -> c.testType("economy.win_reward", "123"));
        onConfig(ctx, c -> c.testTab("banlist"));
        onConfig(ctx, c -> c.testOpenList("banlist.forbidden", "Raigeki"));
        ctx.waitTicks(2);
        onConfig(ctx, c -> c.testAddFirstResult("banlist.forbidden"));
        ctx.waitTicks(5);
        ctx.takeScreenshot("61_config_cartes_interdites");
        onConfig(ctx, com.ygocraft.mod.client.screen.ConfigScreen::testSave);
        for (int i = 0; i < 100 && !"ygocraft.config.saved".equals(configStatus(ctx)); i++) ctx.waitTick();
        expect("statut après enregistrement", configStatus(ctx), "ygocraft.config.saved");
        expect("récompense appliquée en direct", world.getServer().computeOnServer(server ->
                com.ygocraft.mod.config.ServerConfigLoader.get().economy().winReward()), 123L);
        ctx.takeScreenshot("62_config_enregistre");
        onConfig(ctx, c -> c.testTab("duel"));
        ctx.waitTicks(3);
        ctx.takeScreenshot("63_config_duels");
        onConfig(ctx, c -> c.testTab("banlist"));
        onConfig(ctx, c -> { c.testOpenList("banlist.ban_rules", ""); c.testScrollToBottom(); });
        ctx.waitTicks(3);
        onConfig(ctx, com.ygocraft.mod.client.screen.ConfigScreen::testScrollToBottom);
        ctx.waitTicks(3);
        ctx.takeScreenshot("64_config_regles");
        // un joueur non opérateur ne peut rien écrire, même en forgeant le message
        var intruder = java.util.UUID.randomUUID();
        world.getServer().runOnServer(server -> joinMockPlayer(server, intruder, "Intrus"));
        ctx.waitTicks(10);
        String saved = world.getServer().computeOnServer(server -> readConfig());
        world.getServer().runOnServer(server -> com.ygocraft.mod.config.ConfigService.onSave(server.getPlayerList().getPlayer(intruder),
                new com.ygocraft.core.protocol.Message.ConfigSave(com.ygocraft.core.config.ConfigEditor.version(saved),
                        "{\"economy.win_reward\": 999999}")));
        ctx.waitTicks(20);
        expect("fichier intact après un non-opérateur", world.getServer().computeOnServer(server -> readConfig()), saved);
        world.getServer().runOnServer(server -> {
            server.getPlayerList().remove(server.getPlayerList().getPlayer(intruder));
            server.getPlayerList().deop(server.getPlayerList().getPlayers().getFirst().nameAndId());
            try { java.nio.file.Files.writeString(com.ygocraft.mod.config.ServerConfigLoader.path(), before); }
            catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
            com.ygocraft.mod.config.ServerConfigLoader.reloadAsync(server, key -> {});
        });
        ctx.waitTicks(20);
        ctx.setScreen(() -> null);
    }

    private static String readConfig() {
        try { return java.nio.file.Files.readString(com.ygocraft.mod.config.ServerConfigLoader.path()); }
        catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    private static void onConfig(ClientGameTestContext ctx, java.util.function.Consumer<com.ygocraft.mod.client.screen.ConfigScreen> action) {
        ctx.runOnClient(mc -> action.accept((com.ygocraft.mod.client.screen.ConfigScreen) mc.gui.screen()));
    }

    private static String configStatus(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.ConfigScreen) mc.gui.screen()).testStatus());
    }

    /**
     * API version 2 : don à numéro unique (boosters remis une seule fois), duel organisé avec des LP choisis entre le
     * joueur et un 2e joueur simulé (comme {@code GameTestHelper.makeMockServerPlayerInLevel}), refus, annulation.
     */
    private static void organizedDuelSection(ClientGameTestContext ctx, TestSingleplayerContext world) {
        ctx.setScreen(() -> null);
        java.util.List<String> events = new java.util.concurrent.CopyOnWriteArrayList<>();
        var rivalId = java.util.UUID.randomUUID();
        world.getServer().runOnServer(server -> {
            com.ygocraft.mod.api.YgoEvents.PROFILE_READY.register(p -> events.add("ready " + p.getUUID()));
            com.ygocraft.mod.api.YgoEvents.DUEL_ENDED.register((id, winner, reason) -> events.add("ended " + winner + " " + reason));
            joinMockPlayer(server, rivalId, "Rival");
        });
        world.getServer().waitFor(server -> events.contains("ready " + rivalId), 20 * 20);

        int before = world.getServer().computeOnServer(server -> sealedCount(server.getPlayerList().getPlayers().getFirst()));
        com.ygocraft.core.deck.Deck[] decks = new com.ygocraft.core.deck.Deck[1];
        world.getServer().runOnServer(server -> {
            var api = com.ygocraft.mod.api.YgoApi.get();
            var me = server.getPlayerList().getPlayers().getFirst();
            me.getInventory().clearContent();                       // de la place pour les boosters du don
            // 40 monstres normaux de LOB (sans script, jamais interdits) pour les deux joueurs
            java.util.List<Long> ids = api.cards().printingsInSet("LOB").stream().map(c -> c.cardId()).distinct()
                    .filter(id -> api.cards().find(id).map(c -> !c.needsScript() && !c.isExtraDeck()).orElse(false))
                    .limit(40).toList();
            decks[0] = new com.ygocraft.core.deck.Deck("api", "API", ids, java.util.List.of(), java.util.List.of());
            var cards = ids.stream().collect(java.util.stream.Collectors.toMap(id -> id, id -> 1));
            var boosters = java.util.Map.of(com.ygocraft.core.booster.SealedBoosters.RANDOM_ID, 2);
            expect("don", api.grantOnce(me.getUUID(), "test-1", 0, cards, boosters, "test"),
                    com.ygocraft.mod.api.YgoApi.GrantResult.APPLIED);
            expect("même don", api.grantOnce(me.getUUID(), "test-1", 0, cards, boosters, "test"),
                    com.ygocraft.mod.api.YgoApi.GrantResult.ALREADY_APPLIED);
            expect("don au rival", api.grantOnce(rivalId, "test-1", 0, cards, java.util.Map.of(), "test"),
                    com.ygocraft.mod.api.YgoApi.GrantResult.APPLIED);
            var noDeck = api.startDuel(new com.ygocraft.mod.api.YgoApi.DuelRequest(me.getUUID(), rivalId, decks[0], null,
                    0, -1, false, "test"));
            expect("sans deck", noDeck.duelId(), null);
            expect("sans deck : clé", noDeck.errorKey(), "ygocraft.api.error.no_deck");
            var empty = api.startDuel(new com.ygocraft.mod.api.YgoApi.DuelRequest(me.getUUID(), rivalId, decks[0],
                    com.ygocraft.core.deck.Deck.empty("e", "E"), 0, -1, false, "test"));
            if (empty.duelId() != null || empty.problems1().isEmpty() || !empty.problems0().isEmpty())
                throw new AssertionError("Deck vide : " + empty);
        });
        world.getServer().waitFor(server -> sealedCount(server.getPlayerList().getPlayers().getFirst()) == 2, 20 * 20);
        ctx.waitTicks(120);                                          // au-delà d'un nouvel essai de remise (5 s)
        int after = world.getServer().computeOnServer(server -> sealedCount(server.getPlayerList().getPlayers().getFirst()));
        expect("boosters remis une seule fois (avant : " + before + ")", after, 2);

        String duelId = world.getServer().computeOnServer(server -> {
            var api = com.ygocraft.mod.api.YgoApi.get();
            var me = server.getPlayerList().getPlayers().getFirst().getUUID();
            api.duelOf(me).ifPresent(id -> api.cancelDuel(id, "test précédent"));
            events.clear();
            var start = api.startDuel(new com.ygocraft.mod.api.YgoApi.DuelRequest(me, rivalId, decks[0], decks[0],
                    1234, 0, false, "test"));
            if (start.duelId() == null) throw new AssertionError("startDuel refusé : " + start);
            if (!api.isDueling(me) || !api.isDueling(rivalId) || !api.duelOf(rivalId).orElse("").equals(start.duelId()))
                throw new AssertionError("Les deux joueurs doivent être en duel");
            var summary = DuelManager.get().running().stream().filter(d -> d.id().equals(start.duelId())).findFirst().orElseThrow();
            expect("LP", summary.lifePoints0() + "/" + summary.lifePoints1(), "1234/1234");
            return start.duelId();
        });
        ctx.waitForScreen(DuelScreen.class);
        ctx.waitTicks(40);
        ctx.takeScreenshot("50_duel_organise");
        world.getServer().runOnServer(server -> {
            var api = com.ygocraft.mod.api.YgoApi.get();
            expect("deck pendant un duel", api.setActiveDeck(server.getPlayerList().getPlayers().getFirst().getUUID(), ""),
                    "ygocraft.api.error.deck_in_duel");
            expect("annulation", api.cancelDuel(duelId, "test"), true);
            expect("deuxième annulation", api.cancelDuel(duelId, "test"), false);
            expect("plus en duel", api.isDueling(rivalId), false);
            expect("DUEL_ENDED", events, java.util.List.of("ended null cancelled"));
        });
        ctx.waitTicks(10);
        if (ctx.computeOnClient(mc -> mc.gui.screen() instanceof DuelScreen))
            throw new AssertionError("cancelDuel doit fermer l'écran de duel");
        // deck actif choisi par l'API
        world.getServer().runOnServer(server -> {
            var api = com.ygocraft.mod.api.YgoApi.get();
            var me = server.getPlayerList().getPlayers().getFirst().getUUID();
            var previous = api.activeDeck(me).orElseThrow().id();
            expect("deck inconnu", api.setActiveDeck(me, "inconnu"), "ygocraft.deck.error.unknown");
            expect("hors ligne", api.setActiveDeck(java.util.UUID.randomUUID(), previous), "ygocraft.api.error.player_offline");
            expect("aucun deck", api.setActiveDeck(me, ""), null);
            expect("plus de deck actif", api.activeDeck(me).isPresent(), false);
            expect("deck rechoisi", api.setActiveDeck(me, previous), null);
            expect("deck actif", api.activeDeck(me).orElseThrow().id(), previous);
        });
        // carte entière dessinée par l'API client : vignettes (petit scan) et grand format (grand scan)
        ctx.setScreen(() -> new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.empty()) {
            @Override
            public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
                g.fill(0, 0, width, height, 0xFF202830);
                com.ygocraft.mod.client.api.YgoClientApi.drawFullCard(g, 89631139L, 10, 10, 30, 44);
                com.ygocraft.mod.client.api.YgoClientApi.drawFullCard(g, 46986414L, 45, 10, 30, 44);
                int h = height - 20;
                com.ygocraft.mod.client.api.YgoClientApi.drawFullCard(g, 89631139L, 90, 10, h * 59 / 86, h);
                com.ygocraft.mod.client.api.YgoClientApi.drawCardDetail(g, 89631139L, width - 160, 10, 150, height - 20, 0);
            }
        });
        ctx.waitTicks(100);
        ctx.takeScreenshot("51_carte_entiere");
        ctx.setScreen(() -> null);
        // banlist du serveur ignorée à la demande (tournoi avec sa propre liste) ; la possession reste exigée
        world.getServer().runOnServer(server -> {
            var api = com.ygocraft.mod.api.YgoApi.get();
            var me = server.getPlayerList().getPlayers().getFirst().getUUID();
            var list = com.ygocraft.mod.config.ServerConfigLoader.get().effectiveBanlist(
                    com.ygocraft.mod.data.CardDataReloader.catalog());
            long banned = api.cards().printingsInSet("LOB").stream().map(c -> c.cardId())
                    .filter(id -> list.forbidden().contains(id) && !api.cards().find(id).orElseThrow().isExtraDeck())
                    .findFirst().orElseThrow();
            expect("carte interdite donnée", api.grantOnce(rivalId, "test-ban", 0, java.util.Map.of(banned, 1),
                    java.util.Map.of(), "test"), com.ygocraft.mod.api.YgoApi.GrantResult.APPLIED);
            var withBanned = withFirstCard(decks[0], banned);
            expect("interdite, par défaut", api.validateDeck(rivalId, withBanned).isEmpty(), false);
            expect("interdite, liste ignorée", api.validateDeck(rivalId, withBanned, true), java.util.List.of());
            var request = new com.ygocraft.mod.api.YgoApi.DuelRequest(me, rivalId, decks[0], withBanned, 0, 0, false, "test");
            expect("duel refusé", api.startDuel(request).duelId(), null);
            var allowed = api.startDuel(request, true);
            if (allowed.duelId() == null) throw new AssertionError("startDuel sans banlist refusé : " + allowed);
            expect("annulation", api.cancelDuel(allowed.duelId(), "test"), true);
            long unowned = api.cards().printingsInSet("LOB").stream().map(c -> c.cardId())
                    .filter(id -> api.onlineProfile(rivalId).orElseThrow().count(id) == 0
                            && !api.cards().find(id).orElseThrow().isExtraDeck())
                    .findFirst().orElseThrow();
            var notOwned = withFirstCard(decks[0], unowned);
            expect("non possédée, par défaut", api.validateDeck(rivalId, notOwned).isEmpty(), false);
            expect("non possédée, liste ignorée", api.validateDeck(rivalId, notOwned, true).isEmpty(), false);
        });
        ctx.waitTicks(10);
        organizedTagDuelSection(ctx, world, events, rivalId, decks[0]);
        world.getServer().runOnServer(server -> server.getPlayerList().remove(server.getPlayerList().getPlayer(rivalId)));
    }

    private static void joinMockPlayer(net.minecraft.server.MinecraftServer server, java.util.UUID id, String name) {
        var me = server.getPlayerList().getPlayers().getFirst();
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
                new com.mojang.authlib.GameProfile(id, name), false);
        var player = new net.minecraft.server.level.ServerPlayer(server, me.level(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
    }

    /** Duel organisé 2 contre 2 : le joueur, « Rival » et deux autres joueurs simulés. */
    private static void organizedTagDuelSection(ClientGameTestContext ctx, TestSingleplayerContext world,
                                                java.util.List<String> events, java.util.UUID rivalId,
                                                com.ygocraft.core.deck.Deck deck) {
        var third = java.util.UUID.randomUUID();
        var fourth = java.util.UUID.randomUUID();
        world.getServer().runOnServer(server -> {
            joinMockPlayer(server, third, "Trois");
            joinMockPlayer(server, fourth, "Quatre");
        });
        world.getServer().waitFor(server -> events.contains("ready " + third) && events.contains("ready " + fourth), 20 * 20);
        String duelId = world.getServer().computeOnServer(server -> {
            var api = com.ygocraft.mod.api.YgoApi.get();
            var me = server.getPlayerList().getPlayers().getFirst().getUUID();
            var cards = deck.main().stream().collect(java.util.stream.Collectors.toMap(id -> id, id -> 1));
            for (var id : java.util.List.of(third, fourth))
                expect("don 2v2", api.grantOnce(id, "test-1", 0, cards, java.util.Map.of(), "test"),
                        com.ygocraft.mod.api.YgoApi.GrantResult.APPLIED);
            var two = java.util.List.of(deck, deck);
            var team0 = java.util.List.of(rivalId, me);
            var team1 = java.util.List.of(third, fourth);
            var twice = api.startTagDuel(new com.ygocraft.mod.api.YgoApi.TagDuelRequest(team0,
                    java.util.List.of(third, me), two, two, 0, -1, false, "test"), false);
            expect("joueur en double", twice.errorKey(), "ygocraft.command.error.self");
            var bad = api.startTagDuel(new com.ygocraft.mod.api.YgoApi.TagDuelRequest(team0, team1, two,
                    java.util.List.of(deck, com.ygocraft.core.deck.Deck.empty("e", "E")), 0, -1, false, "test"), false);
            expect("deck vide 2v2", bad.duelId(), null);
            expect("deck vide 2v2 : joueur", bad.problems().keySet(), java.util.Set.of(fourth));
            events.clear();
            var start = api.startTagDuel(new com.ygocraft.mod.api.YgoApi.TagDuelRequest(team0, team1, two, two,
                    2345, 0, false, "test"), false);
            if (start.duelId() == null) throw new AssertionError("startTagDuel refusé : " + start);
            for (var id : java.util.List.of(rivalId, me, third, fourth))
                expect("duelOf 2v2", api.duelOf(id).orElse(null), start.duelId());
            var summary = DuelManager.get().running().stream().filter(d -> d.id().equals(start.duelId())).findFirst().orElseThrow();
            expect("LP 2v2", summary.lifePoints0() + "/" + summary.lifePoints1(), "2345/2345");
            expect("annulation 2v2", api.cancelDuel(start.duelId(), "test"), true);
            for (var id : java.util.List.of(rivalId, me, third, fourth)) expect("libre", api.isDueling(id), false);
            expect("DUEL_ENDED annulé", events, java.util.List.of("ended null cancelled"));
            events.clear();
            var again = api.startTagDuel(new com.ygocraft.mod.api.YgoApi.TagDuelRequest(team0, team1, two, two,
                    0, 1, false, "test"), false);
            if (again.duelId() == null) throw new AssertionError("2e startTagDuel refusé : " + again);
            // abandon du 2e joueur de l'équipe 1 : le vainqueur annoncé est le 1er de l'équipe 0
            DuelManager.get().forfeit(server.getPlayerList().getPlayer(fourth));
            return again.duelId();
        });
        world.getServer().waitFor(server -> events.contains("ended " + rivalId + " surrender"), 20 * 20);
        ctx.waitTicks(10);
        ctx.setScreen(() -> null);
        world.getServer().runOnServer(server -> expect("fini", DuelManager.get().isRunning(duelId), false));
        // observation à distance : les deux duellistes sont loin, le joueur reste spectateur jusqu'à la fermeture de l'écran
        String watched = world.getServer().computeOnServer(server -> {
            var api = com.ygocraft.mod.api.YgoApi.get();
            var me = server.getPlayerList().getPlayers().getFirst();
            expect("personne à regarder", api.spectate(me, third), "ygocraft.command.error.not_in_duel");
            for (var id : java.util.List.of(third, fourth)) {
                var p = server.getPlayerList().getPlayer(id);
                p.setPos(p.getX() + 10_000, p.getY(), p.getZ());
            }
            var start = api.startDuel(new com.ygocraft.mod.api.YgoApi.DuelRequest(third, fourth, deck, deck, 0, 0, false, "test"));
            if (start.duelId() == null) throw new AssertionError("duel à regarder refusé : " + start);
            expect("observer", api.spectate(me, third), null);
            expect("observer deux fois", api.spectate(me, fourth), null);
            expect("spectateur, pas duelliste", api.isDueling(me.getUUID()), false);
            return start.duelId();
        });
        ctx.waitForScreen(DuelScreen.class);
        ctx.waitTicks(60);                                           // le contrôle de portée passe chaque seconde
        world.getServer().runOnServer(server -> expect("toujours spectateur",
                DuelManager.get().duelIdOf(server.getPlayerList().getPlayers().getFirst().getUUID()), watched));
        ctx.runOnClient(mc -> mc.gui.screen().onClose());
        world.getServer().waitFor(server ->
                DuelManager.get().duelIdOf(server.getPlayerList().getPlayers().getFirst().getUUID()) == null, 20 * 20);
        world.getServer().runOnServer(server -> {
            var api = com.ygocraft.mod.api.YgoApi.get();
            var me = server.getPlayerList().getPlayers().getFirst();
            expect("observer à nouveau", api.spectate(me, third), null);
            var own = api.startDuel(new com.ygocraft.mod.api.YgoApi.DuelRequest(me.getUUID(), rivalId, deck, deck,
                    0, 0, false, "test"));
            if (own.duelId() == null) throw new AssertionError("un spectateur à distance doit pouvoir jouer : " + own);
            expect("son duel", api.duelOf(me.getUUID()).orElse(null), own.duelId());
            expect("duelliste ne regarde pas", api.spectate(me, third), "ygocraft.command.error.busy");
            expect("annulation", api.cancelDuel(own.duelId(), "test"), true);
            expect("annulation", api.cancelDuel(watched, "test"), true);
        });
        ctx.waitTicks(10);
        ctx.setScreen(() -> null);
        world.getServer().runOnServer(server -> {
            server.getPlayerList().remove(server.getPlayerList().getPlayer(third));
            server.getPlayerList().remove(server.getPlayerList().getPlayer(fourth));
        });
    }

    private static com.ygocraft.core.deck.Deck withFirstCard(com.ygocraft.core.deck.Deck deck, long cardId) {
        var main = new java.util.ArrayList<>(deck.main());
        main.set(0, cardId);
        return deck.withSections(main, deck.extra(), deck.side());
    }

    private static int sealedCount(net.minecraft.server.level.ServerPlayer player) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var stack = player.getInventory().getItem(i);
            if (stack.getItem() == com.ygocraft.mod.item.YgoItems.SEALED_BOOSTER) n += stack.getCount();
        }
        return n;
    }

    private static void expect(String what, Object actual, Object wanted) {
        if (!java.util.Objects.equals(actual, wanted)) throw new AssertionError(what + " : " + actual + " au lieu de " + wanted);
    }

    /**
     * Fond transparent (réglage) et « retour à la réalité » : la touche Défier ferme l'écran de duel sans arrêter le
     * duel (bandeau + petit terrain en haut de l'écran), puis la même touche y ramène.
     */
    private static void realitySection(ClientGameTestContext ctx, TestSingleplayerContext world) {
        ctx.runOnClient(mc -> com.ygocraft.mod.client.ClientConfig.save(com.ygocraft.mod.client.ClientConfig.current().withTransparentDuel(true)));
        ctx.waitTicks(5);
        ctx.takeScreenshot("04b_fond_transparent");
        ctx.runOnClient(mc -> com.ygocraft.mod.client.ClientConfig.save(com.ygocraft.mod.client.ClientConfig.current().withTransparentDuel(false)));
        String duelId = YgoClientNetworking.DUEL.duelId();
        ctx.getInput().pressKey(com.ygocraft.mod.client.challenge.ChallengeKeys.challenge);
        ctx.waitTicks(10);
        if (ctx.computeOnClient(mc -> mc.gui.screen() instanceof DuelScreen))
            throw new AssertionError("La touche Défier n'a pas fermé l'écran de duel");
        if (!com.ygocraft.mod.client.screen.DuelAwayHud.away()) throw new AssertionError("Pas en mode « retour à la réalité »");
        ctx.waitTicks(20);
        ctx.takeScreenshot("04c_retour_a_la_realite");
        boolean running = world.getServer().computeOnServer(server -> com.ygocraft.mod.duel.DuelManager.get().isRunning(duelId));
        if (!running) throw new AssertionError("Le duel s'est arrêté en sortant de l'écran");
        ctx.getInput().pressKey(com.ygocraft.mod.client.challenge.ChallengeKeys.challenge);
        ctx.waitForScreen(DuelScreen.class);
        if (com.ygocraft.mod.client.screen.DuelAwayHud.away()) throw new AssertionError("Toujours « dans la réalité » après être revenu");
        if (!duelId.equals(YgoClientNetworking.DUEL.duelId())) throw new AssertionError("Revenu dans un autre duel");
        ctx.waitTicks(5);
    }

    /** Réglage « cartes pixellisées » : activé par défaut (scan de 64 px de large), désactivable, puis réactivé. */
    private static void pixelArtSection(ClientGameTestContext ctx) {
        if (!com.ygocraft.mod.client.ClientConfig.current().pixelArt())
            throw new AssertionError("La pixellisation des cartes doit être activée par défaut");
        long card = ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.BinderScreen) mc.gui.screen()).page().entries().getFirst().cardId());
        int[] widths = new int[2];
        for (int pass = 0; pass < 2; pass++) {
            int p = pass;
            int w = 0;
            for (int i = 0; i < 200 && w == 0; i++) {
                ctx.waitTick();
                w = ctx.computeOnClient(mc -> {
                    var tex = com.ygocraft.mod.client.image.ClientImages.small(card);
                    return tex == null ? 0 : tex.width();
                });
            }
            widths[p] = w;
            if (pass == 0) {
                ctx.takeScreenshot("00b2_classeur_pixellise");
                ctx.runOnClient(mc -> {
                    com.ygocraft.mod.client.ClientConfig.save(com.ygocraft.mod.client.ClientConfig.current().withPixelArt(false));
                    com.ygocraft.mod.client.image.ClientImages.applyPixelArtSetting();
                });
            }
        }
        ctx.waitTicks(20);
        ctx.takeScreenshot("00b3_classeur_images_nettes");
        ctx.runOnClient(mc -> {
            com.ygocraft.mod.client.ClientConfig.save(com.ygocraft.mod.client.ClientConfig.current().withPixelArt(true));
            com.ygocraft.mod.client.image.ClientImages.applyPixelArtSetting();
        });
        System.out.println("[YGOCraft test] miniature : " + widths[0] + " px pixellisée, " + widths[1] + " px nette");
        if (widths[0] == 0 && widths[1] == 0) { System.out.println("[YGOCraft test] images indisponibles : pixellisation non vérifiée"); return; }
        if (widths[0] != com.ygocraft.core.image.PixelArt.CARD_WIDTH)
            throw new AssertionError("Miniature pixellisée : " + widths[0] + " px de large au lieu de " + com.ygocraft.core.image.PixelArt.CARD_WIDTH);
        if (widths[1] <= widths[0]) throw new AssertionError("Sans pixellisation, l'image d'origine doit revenir (" + widths[1] + " px)");
    }

    /** Booster verrouillé (extension pas encore sortie) : affiché grisé avec un cadenas, sans bouton d'achat. */
    private static void lockedBoosterSection(ClientGameTestContext ctx, com.ygocraft.core.protocol.Message.ShopState real) {
        var first = real.items().getFirst();
        var locked = new com.ygocraft.core.protocol.Message.ShopItem("ygocraft:test_locked", "Booster verrouillé (test)", first.price(),
                first.coverCard(), first.cardsPerPack(), first.odds(), first.imageUrl(), first.setCode(), true);
        var items = new java.util.ArrayList<>(real.items());
        items.add(1, locked);
        ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen())
                .update(new com.ygocraft.core.protocol.Message.ShopState(true, real.wallet(), items, "")));
        ctx.waitTicks(10);
        ctx.takeScreenshot("20a_booster_verrouille");
        ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).update(real));
        ctx.waitTicks(2);
    }

    /**
     * Villageois Marchand de boosters : métier lié à la Table d'échange, clic droit = boutique (pas de troc),
     * mortel comme un villageois ordinaire (contrairement au Marchand des opérateurs).
     */
    private static void boosterVillagerSection(ClientGameTestContext ctx, TestSingleplayerContext world) {
        ctx.setScreen(() -> null);
        int villagerId = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var level = pl.level();
            var poi = net.minecraft.world.entity.ai.village.poi.PoiTypes.forState(
                    com.ygocraft.mod.block.YgoBlocks.TRADE_TABLE.defaultBlockState());
            if (poi.isEmpty() || !poi.get().is(com.ygocraft.mod.entity.BoosterVillagers.POI))
                throw new AssertionError("La Table d'échange n'est pas le bloc de métier du Marchand de boosters : " + poi);
            var profession = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.VILLAGER_PROFESSION)
                    .getOrThrow(com.ygocraft.mod.entity.BoosterVillagers.PROFESSION);
            if (!profession.value().acquirableJobSite().test(poi.get()))
                throw new AssertionError("Le métier ne s'obtient pas avec la Table d'échange");
            var pos = pl.blockPosition().relative(pl.getDirection(), 3);
            var v = net.minecraft.world.entity.EntityTypes.VILLAGER.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            v.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, pl.getYRot() + 180f, 0f);
            v.setVillagerData(v.getVillagerData().withProfession(profession));
            v.setNoAi(true);                                              // reste face à la caméra pour la capture
            level.addFreshEntity(v);
            level.setBlockAndUpdate(pos.relative(pl.getDirection().getClockWise()), com.ygocraft.mod.block.YgoBlocks.TRADE_TABLE.defaultBlockState());
            return v.getId();
        });
        ctx.waitFor(mc -> mc.level != null && mc.level.getEntity(villagerId) instanceof net.minecraft.world.entity.npc.villager.Villager v
                && com.ygocraft.mod.entity.BoosterVillagers.isBoosterMerchant(v), 100);
        ctx.waitTicks(20);
        ctx.takeScreenshot("42_villageois_marchand_de_boosters");
        // clic droit (côté serveur) = la boutique, pas l'écran de troc
        world.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var v = pl.level().getEntity(villagerId);
            var r = net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker()
                    .interact(pl, pl.level(), net.minecraft.world.InteractionHand.MAIN_HAND, v, null);
            if (!r.consumesAction()) throw new AssertionError("Clic droit sur le Marchand de boosters non intercepté : " + r);
        });
        ctx.waitForScreen(com.ygocraft.mod.client.screen.ShopScreen.class);
        ctx.waitTicks(20);
        ctx.takeScreenshot("43_villageois_boutique");
        ctx.setScreen(() -> null);
        String flaws = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var level = pl.level();
            var v = (net.minecraft.world.entity.npc.villager.Villager) level.getEntity(villagerId);
            StringBuilder sb = new StringBuilder();
            if (pl.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu) sb.append(" écran de troc ouvert;");
            float hp = v.getHealth();
            v.hurtServer(level, level.damageSources().playerAttack(pl), 2f);
            if (v.getHealth() >= hp) sb.append(" invincible;");
            var baby = net.minecraft.world.entity.EntityTypes.VILLAGER.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            baby.setVillagerData(v.getVillagerData());
            baby.setAge(-24000);
            if (com.ygocraft.mod.entity.BoosterVillagers.isBoosterMerchant(baby)) sb.append(" enfant marchand;");
            var plain = net.minecraft.world.entity.EntityTypes.VILLAGER.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (com.ygocraft.mod.entity.BoosterVillagers.isBoosterMerchant(plain)) sb.append(" villageois sans métier pris pour un marchand;");
            if (!com.ygocraft.mod.collection.ShopAccess.allowed(pl)) sb.append(" pas d'accès à côté du marchand;");
            v.discard();
            // (la Boutique portable est dans l'inventaire depuis la section boutique : on la retire pour vérifier
            // que l'accès disparaît avec le PNJ)
            var inv = pl.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++)
                if (inv.getItem(i).is(com.ygocraft.mod.item.YgoItems.PORTABLE_SHOP)) inv.setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
            if (com.ygocraft.mod.collection.ShopAccess.allowed(pl)) sb.append(" accès conservé sans PNJ;");
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(pl.getUUID()).orElseThrow();
            long wallet = profile.wallet();
            int cards = profile.totalCards();
            com.ygocraft.mod.collection.ShopService.onBuy(pl, new com.ygocraft.core.protocol.Message.BuyBooster(
                    com.ygocraft.core.booster.SealedBoosters.RANDOM_ID, 1));
            if (profile.wallet() != wallet || profile.totalCards() != cards) sb.append(" achat accepté sans accès;");
            return sb.toString();
        });
        if (!flaws.isEmpty()) throw new AssertionError("Villageois Marchand de boosters :" + flaws);
    }

    /**
     * Partage de decks : un code exporté se réimporte (copie du deck), un code avec des cartes non possédées est
     * refusé sans rien créer, la commande /ygo deck existe (share / accept / import).
     */
    /**
     * Objets du Millénium : réclamer (case quêtes), équiper depuis le curseur, effet appliqué ; puis captures de
     * l'inventaire (bulles + quêtes) et du joueur de dos / de face avec les 7 objets derrière lui.
     */
    private static void millenniumSection(ClientGameTestContext ctx, TestSingleplayerContext world) {
        String err = world.getServer().computeOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(player.getUUID()).orElseThrow();
            long[] wins = new long[com.ygocraft.core.millennium.Millennium.Stat.values().length];
            wins[com.ygocraft.core.millennium.Millennium.Stat.WINS.ordinal()] = 100;
            profile.lock().lock();
            try { profile.addMillenniumStats(wins); } finally { profile.lock().unlock(); }
            var puzzle = com.ygocraft.core.millennium.Millennium.Item.PUZZLE;
            com.ygocraft.mod.millennium.MillenniumService.onAction(player,
                    new com.ygocraft.core.protocol.Message.MillenniumAction(com.ygocraft.core.protocol.Message.MillenniumOp.CLAIM, puzzle.ordinal()));
            int slot = player.getInventory().findSlotMatchingItem(com.ygocraft.mod.millennium.MillenniumService.stack(puzzle));
            if (slot < 0) return "Puzzle réclamé absent de l'inventaire";
            if ((profile.millenniumClaimed() & puzzle.bit()) == 0) return "Puzzle non marqué réclamé";
            player.containerMenu.setCarried(player.getInventory().removeItem(slot, 1));
            com.ygocraft.mod.millennium.MillenniumService.onAction(player,
                    new com.ygocraft.core.protocol.Message.MillenniumAction(com.ygocraft.core.protocol.Message.MillenniumOp.SLOT_CLICK, puzzle.ordinal()));
            if ((profile.millenniumEquipped() & puzzle.bit()) == 0 || !player.containerMenu.getCarried().isEmpty()) return "Puzzle non équipé";
            com.ygocraft.mod.millennium.MillenniumService.applyEffects(player);
            if (player.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)) return "Puzzle déchargé mais effet actif";
            // activation : 1 Orichalque tenu au curseur, une seule fois
            player.containerMenu.setCarried(new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.ORICHALCUM, 2));
            com.ygocraft.mod.millennium.MillenniumService.onAction(player,
                    new com.ygocraft.core.protocol.Message.MillenniumAction(com.ygocraft.core.protocol.Message.MillenniumOp.SLOT_CLICK, puzzle.ordinal()));
            if ((profile.millenniumCharged() & puzzle.bit()) == 0 || player.containerMenu.getCarried().getCount() != 1) return "Activation par l'Orichalque";
            if (!player.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)) return "Résistance au feu absente après activation";
            com.ygocraft.mod.millennium.MillenniumService.onAction(player,                     // déjà activé : l'Orichalque reste au curseur
                    new com.ygocraft.core.protocol.Message.MillenniumAction(com.ygocraft.core.protocol.Message.MillenniumOp.SLOT_CLICK, puzzle.ordinal()));
            if (player.containerMenu.getCarried().getCount() != 1) return "Orichalque consommé deux fois";
            player.containerMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
            // pour les captures : 6 quêtes réussies, 7 objets équipés (Œil masqué pour montrer le carré gris),
            // une quête encore à réclamer
            long[] all = new long[wins.length];
            for (var item : com.ygocraft.core.millennium.Millennium.Item.values()) all[item.stat.ordinal()] = item.goal;
            all[com.ygocraft.core.millennium.Millennium.Stat.DAMAGE_DEALT.ordinal()] = 640_000;
            profile.lock().lock();
            try {
                profile.addMillenniumStats(all);
                int everything = com.ygocraft.core.millennium.Millennium.ALL;
                // Sceptre : quête pas encore accomplie (640 000 dégâts) → emplacement vide, secret
                int rod = com.ygocraft.core.millennium.Millennium.Item.ROD.bit();
                profile.setMillenniumMasks(everything & ~com.ygocraft.core.millennium.Millennium.Item.SCALE.bit() & ~rod, everything & ~rod,
                        com.ygocraft.core.millennium.Millennium.Item.EYE.bit());
                profile.setMillenniumCharged(everything & ~com.ygocraft.core.millennium.Millennium.Item.KEY.bit());   // Clé déchargée
            } finally { profile.lock().unlock(); }
            com.ygocraft.mod.millennium.MillenniumService.sendState(player);
            com.ygocraft.mod.millennium.MillenniumService.broadcastWearersIfChanged(server);
            player.setYRot(0); player.setYBodyRot(0); player.setYHeadRot(0); player.setXRot(10);
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.ItemStack.EMPTY);
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, net.minecraft.world.item.ItemStack.EMPTY);
            return null;
        });
        if (err != null) throw new AssertionError("Millénium : " + err);
        ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        ctx.waitTicks(20);
        ctx.takeScreenshot("60_millenium_inventaire_bulles");
        // bouton œil : masque seulement l'onglet (réglage client), sans toucher aux objets
        ctx.runOnClient(mc -> com.ygocraft.mod.client.ClientConfig.save(com.ygocraft.mod.client.ClientConfig.current().withMillenniumTab(false)));
        ctx.waitTicks(3);
        ctx.takeScreenshot("60_millenium_inventaire_onglet_masque");
        ctx.runOnClient(mc -> com.ygocraft.mod.client.ClientConfig.save(com.ygocraft.mod.client.ClientConfig.current().withMillenniumTab(true)));
        com.ygocraft.mod.client.screen.MillenniumInventory.testSetQuestsOpen(true);
        ctx.waitTicks(5);
        ctx.takeScreenshot("60_millenium_inventaire_quetes");
        com.ygocraft.mod.client.screen.MillenniumInventory.testSetQuestsOpen(false);
        ctx.setScreen(() -> null);
        // tous affichés pour les vues du joueur
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(player.getUUID()).orElseThrow();
            profile.lock().lock();
            try {
                profile.setMillenniumMasks(profile.millenniumClaimed(), com.ygocraft.core.millennium.Millennium.ALL, 0);
                profile.setMillenniumCharged(com.ygocraft.core.millennium.Millennium.ALL);
            } finally { profile.lock().unlock(); }
            com.ygocraft.mod.millennium.MillenniumService.broadcastWearersIfChanged(server);
        });
        ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        ctx.waitTicks(30);
        ctx.takeScreenshot("61_millenium_dos");
        ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        ctx.waitTicks(30);
        ctx.takeScreenshot("62_millenium_face");
        ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        // remise à zéro pour la suite du test
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(player.getUUID()).orElseThrow();
            profile.lock().lock();
            try { profile.setMillenniumMasks(0, 0, 0); profile.setMillenniumCharged(0); } finally { profile.lock().unlock(); }
            com.ygocraft.mod.millennium.MillenniumService.applyEffects(player);
            com.ygocraft.mod.millennium.MillenniumService.sendState(player);
            com.ygocraft.mod.millennium.MillenniumService.broadcastWearersIfChanged(server);
        });
        ctx.waitTicks(5);
    }

    /**
     * Images de secours : une image copiée sur le serveur arrive au client par le réseau du jeu ; une image de booster
     * inconnue du serveur est refusée (le serveur ne télécharge jamais une URL choisie par un client).
     */
    private static void imageFallbackSection(ClientGameTestContext ctx) {
        try {
            byte[] img = new byte[300 * 1024];                           // plus d'un morceau
            img[0] = (byte) 0xFF; img[1] = (byte) 0xD8; img[2] = (byte) 0xFF;
            for (int i = 3; i < img.length; i++) img[i] = (byte) (i * 31);
            var file = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir()
                    .resolve("ygocraft-images").resolve("small").resolve("999999991.img");
            java.nio.file.Files.createDirectories(file.getParent());
            java.nio.file.Files.write(file, img);
            // le jeu n'avance que pendant les attentes du test : pas de get() bloquant, waitFor puis lecture
            var small = ctx.computeOnClient(mc -> com.ygocraft.mod.client.image.ServerImageFallback
                    .request(com.ygocraft.core.images.ImageMirror.Kind.SMALL, 999999991L, ""));
            ctx.waitFor(mc -> small.isDone(), 20 * 30);
            byte[] got = small.get();
            if (!java.util.Arrays.equals(img, got)) throw new AssertionError("Image de secours reçue différente");
            var pack = ctx.computeOnClient(mc -> com.ygocraft.mod.client.image.ServerImageFallback.request(
                    com.ygocraft.core.images.ImageMirror.Kind.PACK, 0, "https://example.org/not-a-booster.png"));
            ctx.waitFor(mc -> pack.isDone(), 20 * 30);
            if (!pack.isCompletedExceptionally()) throw new AssertionError("Image de booster inconnue acceptée par le serveur");
            java.nio.file.Files.deleteIfExists(file);
        } catch (AssertionError e) {
            throw e;
        } catch (Exception e) {
            throw new AssertionError("Images de secours : " + e, e);
        }
    }

    /** Orichalque : recettes, pioche en fer minimum, drop de poudre, filons présents dans l'Overworld. */
    private static void orichalcumSection(TestSingleplayerContext world) {
        String err = world.getServer().computeOnServer(server -> {
            var level = server.overworld();
            var ore = com.ygocraft.mod.block.YgoBlocks.ORICHALCUM_ORE.defaultBlockState();
            for (String r : new String[]{"orichalcum", "duel_disk", "binder", "duel_table", "trade_table", "portable_shop"})
                if (server.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("ygocraft", r))).isEmpty()) return "recette absente : " + r;
            if (new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE_PICKAXE).isCorrectToolForDrops(ore))
                return "le minerai se récolte à la pioche en pierre";
            var iron = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
            if (!iron.isCorrectToolForDrops(ore)) return "le minerai ne se récolte pas à la pioche en fer";
            var drops = net.minecraft.world.level.block.Block.getDrops(ore, level, net.minecraft.core.BlockPos.ZERO, null, null, iron);
            if (drops.isEmpty() || drops.stream().anyMatch(s -> s.getItem() != com.ygocraft.mod.item.YgoItems.ORICHALCUM_POWDER))
                return "drop du minerai : " + drops;
            var placed = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE)
                    .get(net.minecraft.resources.Identifier.fromNamespaceAndPath("ygocraft", "ore_orichalcum"));
            if (placed.isEmpty()) return "placed_feature ore_orichalcum absente";
            var plains = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME)
                    .getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS).value();
            if (!plains.getGenerationSettings().hasFeature(placed.get().value())) return "filons absents des plaines";
            return null;
        });
        if (err != null) throw new AssertionError("Orichalque : " + err);
    }

    private static void deckShareSection(TestSingleplayerContext world) {
        String result = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(pl.getUUID()).orElseThrow();
            StringBuilder sb = new StringBuilder();
            var deckCmd = server.getCommands().getDispatcher().getRoot().getChild("ygo").getChild("deck");
            if (deckCmd == null || deckCmd.getChild("share") == null || deckCmd.getChild("accept") == null || deckCmd.getChild("import") == null)
                sb.append(" commande /ygo deck incomplète;");
            com.ygocraft.core.deck.Deck any;
            profile.lock().lock();
            try { any = profile.decks().values().stream().filter(d -> !d.main().isEmpty()).findFirst().orElse(null); } finally { profile.lock().unlock(); }
            if (any == null) {
                // pas de deck : un petit deck avec 2 cartes possédées
                long owned = profile.collectionView().keySet().iterator().next();
                any = new com.ygocraft.core.deck.Deck("t", "Test partage", java.util.List.of(owned), java.util.List.of(), java.util.List.of());
            }
            int before = profile.decks().size();
            String err = com.ygocraft.mod.collection.DeckShareService.importCode(pl, com.ygocraft.core.deck.DeckCode.encode(any));
            if (err != null) sb.append(" import d'un deck possédé refusé : ").append(err).append(';');
            if (profile.decks().size() != before + 1) sb.append(" pas de nouveau deck;");
            long notOwned = com.ygocraft.mod.data.CardDataReloader.catalog().all().stream().mapToLong(c -> c.id())
                    .filter(id -> profile.count(id) == 0).findFirst().orElse(0);
            if (notOwned != 0) {
                String refused = com.ygocraft.mod.collection.DeckShareService.importCode(pl, com.ygocraft.core.deck.DeckCode.encode(
                        "Pas à moi", java.util.List.of(notOwned), java.util.List.of(), java.util.List.of()));
                if (!"ygocraft.deck.error.import_missing".equals(refused)) sb.append(" carte non possédée acceptée : ").append(refused).append(';');
                if (profile.decks().size() != before + 1) sb.append(" deck créé malgré le refus;");
            }
            if (!"ygocraft.deck.error.invalid_code".equals(com.ygocraft.mod.collection.DeckShareService.importCode(pl, "n'importe quoi")))
                sb.append(" code invalide accepté;");
            return sb.toString();
        });
        if (!result.isEmpty()) throw new AssertionError("Partage de decks :" + result);
    }

    /** {@code /ygo admin points|cards} (opérateurs), avec auto-complétion des extensions. */
    private static void adminCommandsSection(TestSingleplayerContext world) {
        String result = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(pl.getUUID()).orElseThrow();
            var src = server.createCommandSourceStack();
            var dispatcher = server.getCommands().getDispatcher();
            StringBuilder sb = new StringBuilder();
            var suggestions = dispatcher.getCompletionSuggestions(dispatcher.parse("ygo admin cards @a ", src)).join().getList()
                    .stream().map(com.mojang.brigadier.suggestion.Suggestion::getText).toList();
            if (!suggestions.contains("LOB") || !suggestions.contains("LOD")) sb.append(" auto-complétion des extensions : ").append(suggestions).append(';');
            var sub = dispatcher.getCompletionSuggestions(dispatcher.parse("ygo admin ", src)).join().getList()
                    .stream().map(com.mojang.brigadier.suggestion.Suggestion::getText).toList();
            if (!sub.containsAll(java.util.List.of("cards", "points"))) sb.append(" sous-commandes : ").append(sub).append(';');
            if (!dispatcher.getRoot().getChild("ygo").getChild("admin").canUse(src)) sb.append(" refusé à la console;");
            long before = profile.wallet();
            server.getCommands().performPrefixedCommand(src, "ygo admin points @a 250");
            if (profile.wallet() != Math.min(before + 250, com.ygocraft.mod.config.ServerConfigLoader.get().economy().maxBalance()))
                sb.append(" points : ").append(before).append(" → ").append(profile.wallet()).append(';');
            server.getCommands().performPrefixedCommand(src, "ygo admin cards @a lob");
            var lob = com.ygocraft.core.profile.AdminGrants.cards(com.ygocraft.mod.data.CardDataReloader.catalog(), "LOB");
            long missing = lob.stream().filter(id -> profile.count(id) < 3).count();
            if (lob.isEmpty() || missing > 0) sb.append(" cartes LOB sous 3 exemplaires : ").append(missing).append(';');
            int total = profile.totalCards();
            server.getCommands().performPrefixedCommand(src, "ygo admin cards @a");
            var all = com.ygocraft.core.profile.AdminGrants.cards(com.ygocraft.mod.data.CardDataReloader.catalog(), null,
                    com.ygocraft.mod.data.CardDataReloader.incompleteSets(), com.ygocraft.mod.config.ServerConfigLoader.unlockPolicy());
            if (all.stream().anyMatch(id -> profile.count(id) < 3)) sb.append(" toutes les cartes pas à 3;");
            // date par défaut : seule LOB est débloquée, la commande générale ne donne donc rien de plus
            if (lob.containsAll(all) && profile.totalCards() != total) sb.append(" cartes pas débloquées données;");
            System.out.println("[YGOCraft test] /ygo admin : " + all.size() + " cartes, collection " + profile.totalCards());
            return sb.toString();
        });
        if (!result.isEmpty()) throw new AssertionError("Commandes d'administration :" + result);
    }

    /** Marchand de boosters : apparition (OP), invincible et immobile, clic droit = boutique, retiré par un OP accroupi. */
    private static void merchantSection(ClientGameTestContext ctx, TestSingleplayerContext world) {
        ctx.setScreen(() -> null);
        int merchantId = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            pl.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                    new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.MERCHANT_SUMMONER));
            pl.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, net.minecraft.world.item.ItemStack.EMPTY);
            var pos = pl.blockPosition().relative(pl.getDirection(), 3);
            var m = com.ygocraft.mod.entity.YgoEntities.spawnMerchant(pl.level(), pos, pl.getYRot() + 180f,
                    net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            return m == null ? -1 : m.getId();
        });
        if (merchantId < 0) throw new AssertionError("Le Marchand de boosters n'a pas pu apparaître");
        ctx.waitFor(mc -> mc.level != null && mc.level.getEntity(merchantId) instanceof com.ygocraft.mod.entity.MerchantEntity, 100);
        ctx.waitTicks(30);
        ctx.takeScreenshot("40_marchand_de_boosters");
        // invincible (coups, feu), immobile (poussée), ne disparaît pas, pas d'IA
        String flaws = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var level = pl.level();
            var m = (com.ygocraft.mod.entity.MerchantEntity) level.getEntity(merchantId);
            StringBuilder sb = new StringBuilder();
            float hp = m.getHealth();
            var before = m.position();
            if (m.hurtServer(level, level.damageSources().playerAttack(pl), 50f)) sb.append(" blessé;");
            if (m.hurtServer(level, level.damageSources().inFire(), 50f)) sb.append(" brûlé;");
            if (m.hurtServer(level, level.damageSources().fall(), 50f)) sb.append(" chute;");
            m.push(3, 0, 3);
            m.push(pl);
            if (m.getHealth() != hp || !m.isAlive()) sb.append(" PV perdus;");
            if (!m.position().equals(before)) sb.append(" poussé;");
            if (m.isPushable()) sb.append(" poussable;");
            if (!m.isNoAi()) sb.append(" IA active;");
            if (m.removeWhenFarAway(1000)) sb.append(" disparaît;");
            if (com.ygocraft.mod.item.YgoItems.MERCHANT_SUMMONER == null) sb.append(" pas d'œuf;");
            m.setRemainingFireTicks(100);
            return sb.toString();
        });
        if (!flaws.isEmpty()) throw new AssertionError("Marchand de boosters :" + flaws);
        ctx.waitTicks(5);
        boolean burning = world.getServer().computeOnServer(server ->
                server.getPlayerList().getPlayers().getFirst().level().getEntity(merchantId).isOnFire());
        if (burning) throw new AssertionError("Le Marchand de boosters reste en feu");
        // clic droit = la boutique
        world.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            ((com.ygocraft.mod.entity.MerchantEntity) pl.level().getEntity(merchantId)).use(pl);
        });
        ctx.waitForScreen(com.ygocraft.mod.client.screen.ShopScreen.class);
        ctx.waitTicks(40);
        ctx.takeScreenshot("41_marchand_boutique");
        ctx.setScreen(() -> null);
        // retiré par un opérateur accroupi (en solo, le joueur est opérateur s'il a les commandes)
        boolean[] removal = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var m = (com.ygocraft.mod.entity.MerchantEntity) pl.level().getEntity(merchantId);
            boolean op = com.ygocraft.mod.entity.MerchantEntity.isOperator(pl);
            pl.setShiftKeyDown(true);
            boolean removed = m.use(pl);
            pl.setShiftKeyDown(false);
            return new boolean[]{op, removed, m.isRemoved()};
        });
        System.out.println("[YGOCraft test] marchand : opérateur=" + removal[0] + ", retiré=" + removal[1]);
        if (removal[0] != removal[1] || removal[1] != removal[2])
            throw new AssertionError("Retrait du marchand incohérent : op=" + removal[0] + " retiré=" + removal[1] + " supprimé=" + removal[2]);
        if (!removal[1]) world.getServer().runOnServer(server ->
                server.getPlayerList().getPlayers().getFirst().level().getEntity(merchantId).discard());
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst()
                .setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.ItemStack.EMPTY));
    }

    /**
     * Écran de duel en 2v2 (docs/TAG_DUEL.md) : une vraie {@code DuelSession} 2v2 (moteur réel) dont les messages destinés
     * au joueur A (nous) sont appliqués au client — noms « actif & partenaire », main du partenaire à part, puis le
     * partenaire devient actif (tour 3) et nous n'avons plus la main.
     */
    private static void tagDuelScreenSection(ClientGameTestContext ctx, TestSingleplayerContext world) {
        ctx.setScreen(() -> null);
        world.getServer().runOnServer(server -> DuelManager.get().forfeit(server.getPlayerList().getPlayers().getFirst()));
        ctx.waitTicks(10);
        java.util.UUID me = ctx.computeOnClient(mc -> mc.player.getUUID());
        java.util.UUID b = java.util.UUID.randomUUID(), c = java.util.UUID.randomUUID(), d = java.util.UUID.randomUUID();
        var beaver = com.ygocraft.engine.card.CardData.monster(32452818L, "Beaver Warrior",
                new com.ygocraft.engine.card.MonsterData(com.ygocraft.engine.card.MonsterFrame.NORMAL, java.util.Set.of(),
                        com.ygocraft.engine.card.Attribute.EARTH, com.ygocraft.engine.card.MonsterRace.BEAST_WARRIOR, 4, 1200, 1500), "");
        var engine = new com.ygocraft.engine.DuelEngine(id -> id == beaver.id() ? java.util.Optional.of(beaver) : java.util.Optional.empty(),
                new com.ygocraft.engine.effect.CardScriptRegistry(), com.ygocraft.engine.DuelConfig.STANDARD, 3L);
        var session = new com.ygocraft.core.duel.DuelSession("tag-test", List.of(me, b), List.of(c, d),
                List.of("Moi", "Partenaire", "Rival 1", "Rival 2"), engine, com.ygocraft.core.duel.DuelSession.Timeouts.STANDARD);
        var deck = new com.ygocraft.engine.DuelDeck(java.util.Collections.nCopies(40, beaver.id()), List.of());
        var out = new java.util.ArrayList<>(session.startTag(List.of(deck, deck), List.of(deck, deck), 0, 0));
        ctx.runOnClient(mc -> {
            for (var o : out) if (o.to().equals(me)) YgoClientNetworking.DUEL.apply(o.message());
            mc.gui.setScreen(new DuelScreen());
        });
        ctx.waitTicks(20);
        String label = ctx.computeOnClient(mc -> YgoClientNetworking.DUEL.campLabel(0));
        int partnerShown = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testPartnerHandShown());
        long myHand = ctx.computeOnClient(mc -> YgoClientNetworking.DUEL.view().cards().stream()
                .filter(x -> x.zone() == ZoneType.HAND && x.controller() == 0).count());
        if (!label.equals("Moi & Partenaire") || partnerShown != 5 || myHand != 5)
            throw new AssertionError("2v2 : libellé « " + label + " », main du partenaire " + partnerShown + ", ma main " + myHand);
        ctx.takeScreenshot("17_duel_2v2");
        // A finit son tour, C joue, puis c'est B (notre partenaire) : nous ne faisons plus que conseiller
        for (int i = 0; i < 200 && engine.state().turnNumber() < 3; i++) {
            var dec = engine.pendingDecision();
            com.ygocraft.engine.action.Action act = dec instanceof com.ygocraft.engine.decision.PendingDecision.OpenGameState
                    ? new com.ygocraft.engine.action.Action.NextPhase() : new com.ygocraft.engine.action.Action.Pass();
            var res = session.handle(session.activeMember(dec.player()),
                    new com.ygocraft.core.protocol.Message.DuelActionMsg("tag-test", session.seq(), act), 0);
            ctx.runOnClient(mc -> { for (var o : res) if (o.to().equals(me)) YgoClientNetworking.DUEL.apply(o.message()); });
        }
        ctx.waitTicks(20);
        String label3 = ctx.computeOnClient(mc -> YgoClientNetworking.DUEL.campLabel(0));
        var kind = ctx.computeOnClient(mc -> YgoClientNetworking.DUEL.prompt().kind());
        if (!label3.equals("Partenaire & Moi") || kind != PromptKind.WAIT)
            throw new AssertionError("2v2 au tour 3 : libellé « " + label3 + " », invite " + kind);
        ctx.takeScreenshot("17b_duel_2v2_partenaire_actif");
        // fin par Exodia (message du serveur simulé) : les 5 pièces en cercle, l'onde jaune, puis le titre
        ctx.runOnClient(mc -> {
            for (long id : new long[]{33396948L, 70903634L, 7902349L, 8124921L, 44519536L}) com.ygocraft.mod.client.image.ClientImages.small(id);
        });
        ctx.waitTicks(60);                                                   // images des 5 pièces
        ctx.runOnClient(mc -> {
            YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelClosed("tag-test", 0, "ygocraft.duel.end.exodia"));
            mc.gui.setScreen(new DuelScreen());
        });
        ctx.waitTicks(26);
        ctx.takeScreenshot("17c_exodia_pieces_en_vol");
        ctx.waitTicks(10);
        ctx.takeScreenshot("17d_exodia_onde");
        ctx.waitTicks(40);
        ctx.takeScreenshot("17e_exodia_victoire");
        ctx.setScreen(() -> null);
    }

    // ============================================================== Vrai duel Pendule, de bout en bout

    private static final long STARGAZER = 94415058L, TIMEGAZER = 20409757L, FLASH_KNIGHT = 17390179L,
            DARK_HOLE = 53129443L, FLAME_SWORDSMAN = 45231177L;

    /**
     * Vraies cartes Pendule, vrais scripts, vrai moteur et vraie session. Tout passe par l'écran (glisser, boutons,
     * piles, cases) ; les actions envoyées sont rendues à la session. L'adversaire Invoque un Flash Knight que Trou Noir
     * détruit aussi : son Extra Deck ne doit montrer que celui-là, jamais sa Fusion face verso.
     */
    private static void pendulumDuelSection(ClientGameTestContext ctx, TestSingleplayerContext world) {
        ctx.setScreen(() -> null);
        world.getServer().runOnServer(server -> DuelManager.get().forfeit(server.getPlayerList().getPlayers().getFirst()));
        ctx.waitTicks(10);
        var catalog = com.ygocraft.mod.data.CardDataReloader.catalog();
        var deckList = new java.util.ArrayList<Long>();
        for (long id : new long[]{STARGAZER, TIMEGAZER, FLASH_KNIGHT, DARK_HOLE}) deckList.addAll(java.util.Collections.nCopies(10, id));
        var deck = new com.ygocraft.engine.DuelDeck(deckList, List.of());
        var rivalDeck = new com.ygocraft.engine.DuelDeck(deckList, List.of(FLAME_SWORDSMAN));

        java.util.UUID me = ctx.computeOnClient(mc -> mc.player.getUUID()), rival = java.util.UUID.randomUUID();
        // la première graine : ma main = les 2 Échelles, 2 Flash Knight et Trou Noir ; l'adversaire a un Flash Knight
        com.ygocraft.engine.DuelEngine engine = null;
        com.ygocraft.core.duel.DuelSession session = null;
        java.util.List<com.ygocraft.core.duel.DuelSession.Outbound> opening = null;
        var wanted = java.util.stream.Stream.of(STARGAZER, TIMEGAZER, FLASH_KNIGHT, FLASH_KNIGHT, DARK_HOLE).sorted().toList();
        for (long seed = 0; seed < 50000 && opening == null; seed++) {
            var e = new com.ygocraft.engine.DuelEngine(catalog, com.ygocraft.mod.YgoCraftMod.SCRIPTS,
                    com.ygocraft.engine.DuelConfig.STANDARD, seed);
            var s = new com.ygocraft.core.duel.DuelSession("pend-test", me, rival, List.of("Moi", "Rival"), e,
                    com.ygocraft.core.duel.DuelSession.Timeouts.STANDARD);
            var out = s.start(deck, rivalDeck, 0, 0);
            if (e.state().player(0).hand().stream().map(c -> c.data.id()).sorted().toList().equals(wanted)
                    && e.state().player(1).hand().stream().anyMatch(c -> c.data.id() == FLASH_KNIGHT)) {
                engine = e; session = s; opening = out;
            }
        }
        if (opening == null) throw new AssertionError("Pendule : aucune main de départ adaptée");
        var first = opening;
        ctx.runOnClient(mc -> {
            for (var o : first) if (o.to().equals(me)) YgoClientNetworking.DUEL.apply(o.message());
            mc.gui.setScreen(new DuelScreen());
        });
        var duel = new PendulumDuel(ctx, engine, session, me, rival,
                ctx.computeOnClient(mc -> screen(mc).testCaptureSends()));
        ctx.waitTicks(100);                                                  // images des cartes
        var state = engine.state().player(0);

        // 1. les 2 Échelles : la première glissée, la seconde par son bouton « Activer (Échelle) »
        int low = duel.inHand(STARGAZER).getFirst(), high = duel.inHand(TIMEGAZER).getFirst();
        ctx.runOnClient(mc -> {
            var z = screen(mc).testSlot(true, ZoneType.SPELL_TRAP_ZONE, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT);
            screen(mc).testDrag(low, z.x() + z.w() / 2.0, z.y() + z.h() / 2.0, false);
        });
        duel.pump();
        duel.click(high);
        duel.press("ygocraft.ui.action.activate.pendulum_scale");
        duel.pump();
        check(state.pendulumScales().size() == 2, "les 2 Échelles en place : " + state.pendulumScales());
        ctx.waitTicks(40);
        ctx.takeScreenshot("90_pendule_1_echelles");

        // 2. Invocation Pendule des 2 monstres de la main : panneau, puis une case chacun
        List<Integer> monsters = duel.inHand(FLASH_KNIGHT);
        duel.pendulumSummon(monsters);
        for (int uid : monsters) check(engine.state().card(uid).zone() == ZoneType.MONSTER_ZONE, "Invocation Pendule depuis la main : "
                + engine.state().card(uid).zone());
        ctx.takeScreenshot("90_pendule_2_invoques");

        // 3. tour adverse : il Invoque son Flash Knight ; à mon tour Trou Noir détruit tout
        int theirs = engine.state().player(1).hand().stream().filter(c -> c.data.id() == FLASH_KNIGHT).findFirst().orElseThrow().uid;
        duel.nextTurn(theirs);
        check(engine.state().card(theirs).zone() == ZoneType.MONSTER_ZONE, "le monstre adverse est sur le Terrain");
        duel.click(duel.inHand(DARK_HOLE).getFirst());
        duel.press("ygocraft.ui.action.activate");
        duel.pump();
        for (int uid : new int[]{monsters.get(0), monsters.get(1), theirs}) {
            var c = engine.state().card(uid);
            check(c.zone() == ZoneType.EXTRA_DECK && c.isFaceUp(), "détruit → Extra Deck face recto : " + c.zone() + " " + c.isFaceUp());
        }
        check(state.pendulumScales().size() == 2, "Trou Noir ne touche pas les Échelles");
        ctx.runOnClient(mc -> screen(mc).testOpenExtraDeck());
        ctx.waitTicks(10);
        ctx.takeScreenshot("90_pendule_3_extra_deck");
        check(!ctx.computeOnClient(mc -> screen(mc).testButtonKeys()).contains("ygocraft.prompt.confirm"),
                "Extra Deck de Pendules seuls : simple consultation");
        ctx.runOnClient(mc -> screen(mc).testClearOverlays());

        // 4. l'Extra Deck adverse : son Pendule face recto, et lui seul (la Fusion n'arrive même pas au client)
        var seen = ctx.computeOnClient(mc -> YgoClientNetworking.DUEL.view().cards().stream()
                .filter(c -> c.zone() == ZoneType.EXTRA_DECK && c.controller() == 1).map(c -> c.uid()).toList());
        check(seen.equals(List.of(theirs)), "Extra Deck adverse reçu : " + seen);
        duel.clickZone(false, ZoneType.EXTRA_DECK);
        ctx.waitTicks(10);
        var shown = ctx.computeOnClient(mc -> screen(mc).testSelectCandidates());
        check(shown.equals(List.of(theirs)), "Extra Deck adverse affiché : " + shown);
        ctx.takeScreenshot("90_pendule_4_extra_adverse");
        ctx.runOnClient(mc -> screen(mc).testClosePile());

        // 5. au tour suivant : réinvocation depuis l'Extra Deck
        duel.nextTurn(-1);
        int back = monsters.getFirst();
        duel.pendulumSummon(List.of(back));
        var again = engine.state().card(back);
        check(again.zone() == ZoneType.MONSTER_ZONE, "réinvocation depuis l'Extra Deck : " + again.zone());
        ctx.waitTicks(30);
        ctx.takeScreenshot("90_pendule_5_reinvoque");
        ctx.setScreen(() -> null);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Pendule : " + what);
    }

    /** Relie l'écran à la session : rend au serveur ce que l'écran envoie, et fait passer l'adversaire. */
    private record PendulumDuel(ClientGameTestContext ctx, com.ygocraft.engine.DuelEngine engine,
                                com.ygocraft.core.duel.DuelSession session, java.util.UUID me, java.util.UUID rival,
                                List<com.ygocraft.engine.action.Action> sent) {
        void submit(java.util.UUID who, com.ygocraft.engine.action.Action action) {
            var out = session.handle(who, new com.ygocraft.core.protocol.Message.DuelActionMsg("pend-test", session.seq(), action), 0);
            for (var o : out)
                if (o.message() instanceof com.ygocraft.core.protocol.Message.ActionRejected no)
                    throw new AssertionError("Pendule : action refusée " + action + " : " + no);
            ctx.runOnClient(mc -> { for (var o : out) if (o.to().equals(me)) YgoClientNetworking.DUEL.apply(o.message()); });
            ctx.waitTicks(5);
        }

        /** Envoie les actions de l'écran puis passe toutes les fenêtres jusqu'à ce que la main revienne à nous. */
        void pump() {
            ctx.waitTicks(3);
            for (int i = 0; i < 60; i++) {
                if (!sent.isEmpty()) { submit(me, sent.removeFirst()); continue; }
                var d = engine.pendingDecision();
                boolean open = d instanceof com.ygocraft.engine.decision.PendingDecision.OpenGameState;
                if (d.player() == 0 && open) return;
                if (d instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards x) {
                    check(x.min() == 0, "choix inattendu : " + x);                // « lesquels en Défense ? » : aucun
                    submit(d.player() == 0 ? me : rival, new com.ygocraft.engine.action.Action.Select(List.of()));
                    continue;
                }
                if (d instanceof com.ygocraft.engine.decision.PendingDecision.DiscardExcess x) {
                    submit(d.player() == 0 ? me : rival, new com.ygocraft.engine.action.Action.Discard(x.handUids().subList(0, x.count())));
                    continue;
                }
                submit(d.player() == 0 ? me : rival, open ? new com.ygocraft.engine.action.Action.NextPhase()
                        : new com.ygocraft.engine.action.Action.Pass());
            }
            throw new AssertionError("Pendule : la main ne revient pas : " + engine.pendingDecision());
        }

        /** Jusqu'à ma Main Phase suivante ; {@code rivalSummons} ≥ 0 : l'adversaire Invoque ce monstre à son tour. */
        void nextTurn(int rivalSummons) {
            int turn = engine.state().turnNumber();
            press("ygocraft.prompt.next_phase");
            boolean done = rivalSummons < 0;
            for (int i = 0; i < 60; i++) {
                if (!sent.isEmpty()) { submit(me, sent.removeFirst()); continue; }
                var now = engine.state();
                var d = engine.pendingDecision();
                boolean open = d instanceof com.ygocraft.engine.decision.PendingDecision.OpenGameState;
                if (open && d.player() == 0) {
                    if (now.turnNumber() > turn && now.phase().name().startsWith("MAIN")) { ctx.waitTicks(20); return; }
                    submit(me, new com.ygocraft.engine.action.Action.NextPhase());
                } else if (open && !done && now.phase().name().startsWith("MAIN")) {
                    submit(rival, new com.ygocraft.engine.action.Action.NormalSummon(rivalSummons, List.of()));
                    done = true;
                } else if (d instanceof com.ygocraft.engine.decision.PendingDecision.DiscardExcess x) {
                    submit(d.player() == 0 ? me : rival, new com.ygocraft.engine.action.Action.Discard(x.handUids().subList(0, x.count())));
                } else submit(d.player() == 0 ? me : rival, open ? new com.ygocraft.engine.action.Action.NextPhase()
                        : new com.ygocraft.engine.action.Action.Pass());
            }
            throw new AssertionError("Pendule : mon tour suivant n'arrive pas : " + engine.state().turnNumber());
        }

        /** Bouton « Invocation Pendule » : on coche dans le panneau, on confirme, puis une case par monstre. */
        void pendulumSummon(List<Integer> uids) {
            press("ygocraft.ui.action.pendulum");
            for (int uid : uids) {
                check(ctx.computeOnClient(mc -> screen(mc).testClickSelect(uid)), "monstre " + uid + " proposé");
                ctx.waitTicks(3);
            }
            press("ygocraft.prompt.confirm");
            for (int uid : uids) {
                var zones = ctx.computeOnClient(mc -> screen(mc).testLegalZones());
                check(!zones.isEmpty(), "aucune case proposée");
                ctx.runOnClient(mc -> screen(mc).testClickMonsterZone(zones.getFirst()));
                ctx.waitTicks(3);
            }
            pump();
        }

        List<Integer> inHand(long id) {
            return engine.state().player(0).hand().stream().filter(c -> c.data.id() == id).map(c -> c.uid).toList();
        }

        void click(int uid) {
            check(ctx.computeOnClient(mc -> screen(mc).testClickCard(uid)), "carte " + uid + " cliquable");
            ctx.waitTicks(3);
        }

        void clickZone(boolean mine, ZoneType zone) {
            ctx.runOnClient(mc -> screen(mc).testClickZone(mine, zone));
            ctx.waitTicks(3);
        }

        void press(String key) {
            ctx.waitTicks(3);
            check(ctx.computeOnClient(mc -> screen(mc).testClickButton(key)), "bouton " + key + " absent : "
                    + ctx.computeOnClient(mc -> screen(mc).testButtonKeys()));
            ctx.waitTicks(3);
        }
    }

    /** Duellistes errants : personnages variés, nom affiché, apparition plafonnée, clic droit = duel contre le bot. */
    private static void duelistSection(ClientGameTestContext ctx, TestSingleplayerContext world) {
        ctx.setScreen(() -> null);
        world.getServer().runOnServer(server -> DuelManager.get().forfeit(server.getPlayerList().getPlayers().getFirst()));
        ctx.waitTicks(10);
        var roster = com.ygocraft.core.duelist.DuelistRoster.ALL;
        int[] ids = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            clearDuelists(pl);                                       // ceux apparus naturellement pendant le test
            var dir = pl.getDirection();
            var side = dir.getClockWise();
            int[] out = new int[3];
            for (int i = 0; i < 3; i++) {
                var pos = pl.blockPosition().relative(dir, 4).relative(side, (i - 1) * 2);
                var d = com.ygocraft.mod.entity.YgoEntities.spawnDuelist(pl.level(), pos, pl.getYRot() + 180f,
                        net.minecraft.world.entity.EntitySpawnReason.COMMAND, roster.get(new int[]{0, 1, 3}[i]), null);
                out[i] = d == null ? -1 : d.getId();
                if (d != null) d.setNoAi(true);                          // immobiles pour la capture
            }
            return out;
        });
        for (int id : ids) if (id < 0) throw new AssertionError("Un duelliste errant n'a pas pu apparaître");
        ctx.waitFor(mc -> mc.level != null && java.util.Arrays.stream(ids).allMatch(id ->
                mc.level.getEntity(id) instanceof com.ygocraft.mod.entity.DuelistEntity), 100);
        ctx.waitTicks(30);
        ctx.takeScreenshot("42_duellistes_errants");
        // personnages distincts (côté client aussi : même UUID → même personnage), nom affiché, pas blessable par un joueur
        String flaws = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var level = pl.level();
            StringBuilder sb = new StringBuilder();
            java.util.Set<String> personas = new java.util.HashSet<>();
            for (int id : ids) {
                var d = (com.ygocraft.mod.entity.DuelistEntity) level.getEntity(id);
                personas.add(d.persona().id());
                if (d.getCustomName() == null || !d.getCustomName().getString().contains(d.persona().name())) sb.append(" nom absent;");
                if (d.hurtServer(level, level.damageSources().playerAttack(pl), 50f)) sb.append(" blessé par un joueur;");
                if (d.removeWhenFarAway(1000)) sb.append(" disparition vanilla;");
            }
            if (personas.size() != 3) sb.append(" personnages identiques ").append(personas).append(';');
            return sb.toString();
        });
        if (!flaws.isEmpty()) throw new AssertionError("Duellistes errants :" + flaws);
        String clientPersonas = ctx.computeOnClient(mc -> java.util.Arrays.stream(ids).mapToObj(id ->
                ((com.ygocraft.mod.entity.DuelistEntity) mc.level.getEntity(id)).persona().id()).toList().toString());
        String serverPersonas = world.getServer().computeOnServer(server -> java.util.Arrays.stream(ids).mapToObj(id ->
                ((com.ygocraft.mod.entity.DuelistEntity) server.getPlayerList().getPlayers().getFirst().level().getEntity(id))
                        .persona().id()).toList().toString());
        if (!clientPersonas.equals(serverPersonas))
            throw new AssertionError("Personnages client " + clientPersonas + " ≠ serveur " + serverPersonas);
        world.getServer().runOnServer(server -> { for (int id : ids) server.getPlayerList().getPlayers().getFirst().level().getEntity(id).discard(); });

        // apparition « sauvage » autour du joueur : jamais plus que le plafond de la zone
        int[] wild = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            clearDuelists(pl);
            var s = com.ygocraft.mod.config.ServerConfigLoader.get().duelists();
            int spawned = 0;
            for (int i = 0; i < 12; i++) if (com.ygocraft.mod.entity.DuelistSpawner.spawnWildNear(pl, 0.0, s) != null) spawned++;
            int around = com.ygocraft.mod.entity.DuelistSpawner.wildAround(pl.level(), pl.blockPosition(), s.zoneRadius());
            return new int[]{spawned, around, s.wildCapPerZone()};
        });
        System.out.println("[YGOCraft test] duellistes sauvages : apparus=" + wild[0] + ", présents=" + wild[1] + ", plafond=" + wild[2]);
        if (wild[0] < 1 || wild[0] > wild[2] || wild[1] > wild[2]) throw new AssertionError("Apparition sauvage : " + wild[0] + " (plafond " + wild[2] + ")");
        world.getServer().runOnServer(server -> clearDuelists(server.getPlayerList().getPlayers().getFirst()));

        // clic droit = duel contre le bot, qui porte le nom du duelliste
        int duelistId = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var d = com.ygocraft.mod.entity.YgoEntities.spawnDuelist(pl.level(), pl.blockPosition().relative(pl.getDirection(), 3),
                    pl.getYRot() + 180f, net.minecraft.world.entity.EntitySpawnReason.COMMAND, roster.get(2), null);
            return d.getId();
        });
        String err = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            return ((com.ygocraft.mod.entity.DuelistEntity) pl.level().getEntity(duelistId)).challenge(pl);
        });
        if (err != null) throw new AssertionError("Défi du duelliste refusé : " + err);
        ctx.waitForScreen(DuelScreen.class);
        ctx.waitTicks(30);
        ctx.takeScreenshot("43_duel_contre_duelliste");
        var running = world.getServer().computeOnServer(server -> DuelManager.get().running());
        if (running.size() != 1 || !running.getFirst().names().contains(roster.get(2).name()))
            throw new AssertionError("Le bot doit porter le nom du duelliste : " + running);
        // niveau de l'IA : celui du duelliste (tiré de son UUID), annoncé au début du duel
        String levels = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var d = (com.ygocraft.mod.entity.DuelistEntity) pl.level().getEntity(duelistId);
            return d.difficulty() + "/" + DuelManager.get().botLevel(DuelManager.get().duelIdOf(pl.getUUID()));
        });
        System.out.println("[YGOCraft test] niveau du duelliste / du bot : " + levels);
        String[] lv = levels.split("/");
        if (!lv[0].equals(lv[1])) throw new AssertionError("Le bot doit jouer au niveau du duelliste : " + levels);
        // niveau affiché sur l'écran de duel, à côté du nom du bot
        String shownTag = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testSeatTag(1 - YgoClientNetworking.DUEL.bottomPlayer()));
        String expectedTag = ctx.computeOnClient(mc -> net.minecraft.network.chat.Component.translatable(
                com.ygocraft.core.duel.BotDifficulty.valueOf(lv[0]).translationKey()).getString());
        if (!shownTag.equals(expectedTag)) throw new AssertionError("Niveau affiché « " + shownTag + " », attendu « " + expectedTag + " »");
        boolean inDuel = world.getServer().computeOnServer(server -> ((com.ygocraft.mod.entity.DuelistEntity)
                server.getPlayerList().getPlayers().getFirst().level().getEntity(duelistId)).isInDuel());
        if (!inDuel) throw new AssertionError("Le duelliste doit être marqué en duel");
        com.ygocraft.mod.shadow.ShadowRealm.duelLossOdds = 1;                       // le hasard fausserait la vérification
        world.getServer().runOnServer(server -> DuelManager.get().forfeit(server.getPlayerList().getPlayers().getFirst()));
        ctx.waitTicks(40);
        boolean free = world.getServer().computeOnServer(server -> !((com.ygocraft.mod.entity.DuelistEntity)
                server.getPlayerList().getPlayers().getFirst().level().getEntity(duelistId)).isInDuel());
        if (!free) throw new AssertionError("Le duelliste reste bloqué en duel après l'abandon");
        // abandonner contre un errant, c'est perdre : envoi au Royaume des ombres prévu, annulé ici pour la suite
        String cancelled = world.getServer().computeOnServer(server ->
                com.ygocraft.mod.shadow.ShadowRealm.adminReturn(server.getPlayerList().getPlayers().getFirst()));
        if (!"ygocraft.shadow.admin.returned".equals(cancelled))
            throw new AssertionError("Défaite contre un errant : envoi au royaume attendu, " + cancelled);
        com.ygocraft.mod.shadow.ShadowRealm.duelLossOdds = 4;
        ctx.setScreen(() -> null);
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().level().getEntity(duelistId).discard());
        villageSection(ctx, world);
    }

    /** Un VRAI village (placé par /place structure) : 2 à 4 duellistes y apparaissent, jamais plus de 4. */
    private static void villageSection(ClientGameTestContext ctx, TestSingleplayerContext world) {
        int placed = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            clearDuelists(pl);
            var src = server.createCommandSourceStack().withLevel(pl.level()).withPosition(pl.position()).withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "place structure minecraft:village_plains ~40 ~ ~");
            return 1;
        });
        ctx.waitTicks(40);
        // le joueur va au centre du village (là où est sa cloche, ou au bord de la structure)
        String where = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var level = pl.level();
            var bell = level.getPoiManager().findClosest(h -> h.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.MEETING),
                    pl.blockPosition().offset(40, 0, 0), 96, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY);
            if (bell.isEmpty()) return "pas de cloche";
            var b = bell.get();
            pl.teleportTo(b.getX() + 2.5, b.getY() + 1, b.getZ() + 2.5);
            return b.toShortString();
        });
        System.out.println("[YGOCraft test] village placé (" + placed + "), cloche : " + where);
        if (where.equals("pas de cloche")) throw new AssertionError("Le village placé n'a pas de cloche");
        ctx.waitTicks(40);
        int[] counts = world.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var bb = com.ygocraft.mod.entity.DuelistSpawner.villageAt(pl);
            if (bb == null) return new int[]{-1, 0, 0};
            var s = com.ygocraft.mod.config.ServerConfigLoader.get().duelists();
            int target = com.ygocraft.core.duelist.DuelistSpawnRules.villageTarget(
                    com.ygocraft.core.duelist.DuelistSpawnRules.villageKey(bb.minX(), bb.minZ()), s);
            for (int i = 0; i < 12; i++) com.ygocraft.mod.entity.DuelistSpawner.fillVillage(pl, bb, s);   // plusieurs passages
            int present = pl.level().getEntitiesOfClass(com.ygocraft.mod.entity.DuelistEntity.class,
                    new net.minecraft.world.phys.AABB(bb.minX() - 16, bb.minY() - 16, bb.minZ() - 16,
                            bb.maxX() + 17, bb.maxY() + 17, bb.maxZ() + 17), d -> d.home() != null).size();   // hors errants
            int withHome = pl.level().getEntitiesOfClass(com.ygocraft.mod.entity.DuelistEntity.class,
                    pl.getBoundingBox().inflate(128), d -> d.home() != null).size();
            return new int[]{target, present, withHome};
        });
        System.out.println("[YGOCraft test] village : visés=" + counts[0] + ", présents=" + counts[1] + ", rattachés=" + counts[2]);
        if (counts[0] < 0) throw new AssertionError("Village non détecté autour du joueur");
        if (counts[1] != counts[0] || counts[1] < 2 || counts[1] > 4)
            throw new AssertionError("Duellistes du village : " + counts[1] + " (visés " + counts[0] + ")");
        ctx.waitTicks(60);
        ctx.takeScreenshot("44_duellistes_du_village");
        world.getServer().runOnServer(server -> clearDuelists(server.getPlayerList().getPlayers().getFirst()));
    }

    private static void clearDuelists(net.minecraft.server.level.ServerPlayer pl) {
        pl.level().getEntitiesOfClass(com.ygocraft.mod.entity.DuelistEntity.class, pl.getBoundingBox().inflate(256))
                .forEach(net.minecraft.world.entity.Entity::discard);
    }

    private static void setWallet(TestSingleplayerContext world, long amount) {
        world.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().getFirst();
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(pl.getUUID()).orElseThrow();
            profile.lock().lock();
            try { profile.setWallet(amount); } finally { profile.lock().unlock(); }
            com.ygocraft.mod.collection.ShopService.refresh(pl);
        });
    }

    private static long serverWallet(TestSingleplayerContext world) {
        return world.getServer().computeOnServer(server -> com.ygocraft.mod.profile.ProfileManager.get()
                .online(server.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow().wallet());
    }

    /** Boutique : boutons x1 / x5 / x10 / x Max selon le solde, achat groupé tout-ou-rien revérifié par le serveur. */
    private static void shopBulkSection(ClientGameTestContext ctx, TestSingleplayerContext world, com.ygocraft.core.protocol.Message.ShopItem booster) {
        java.util.function.Function<net.minecraft.client.Minecraft, com.ygocraft.mod.client.screen.ShopScreen> shop =
                mc -> (com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen();
        long price = booster.price(), original = serverWallet(world);
        ctx.setScreen(() -> null);                                       // boutique rouverte à neuf (pas en mode ouverture)
        ctx.waitTicks(2);
        // 7 boosters payables : x1 et x5 actifs, x10 grisé, Max ×7
        setWallet(world, price * 7 + price / 2);
        ctx.waitFor(mc -> mc.gui.screen() instanceof com.ygocraft.mod.client.screen.ShopScreen s && s.opening() == null
                && s.state().wallet() == price * 7 + price / 2, 200);
        ctx.waitTicks(20);
        ctx.runOnClient(mc -> shop.apply(mc).testScrollToTile(booster.id()));   // la liste défile : paquet à l'écran
        ctx.waitTicks(5);
        List<String> labels = ctx.computeOnClient(mc -> shop.apply(mc).testButtonLabels());
        System.out.println("[YGOCraft test] boutons de la boutique : " + labels);
        if (!labels.contains("x1") || !labels.contains("x5") || !labels.contains("x10 (off)") || labels.stream().noneMatch(l -> l.contains("7") && !l.endsWith("(off)")))
            throw new AssertionError("Boutons d'achat inattendus : " + labels);
        ctx.takeScreenshot("22b_boutique_achat_groupe");
        // x10 refusé par le serveur même si le client l'envoie : rien n'est débité
        long before = serverWallet(world);
        ctx.runOnClient(mc -> shop.apply(mc).testBuy(booster.id(), 10));
        ctx.waitTicks(20);
        if (serverWallet(world) != before) throw new AssertionError("x10 sans assez d'argent : le solde a changé");
        if (ctx.computeOnClient(mc -> shop.apply(mc).opening()) != null) throw new AssertionError("x10 refusé ne doit rien ouvrir");
        // x10 avec assez d'argent : 10 paquets, cartes regroupées
        setWallet(world, price * 12);
        ctx.waitFor(mc -> shop.apply(mc).state().wallet() == price * 12, 200);
        ctx.runOnClient(mc -> shop.apply(mc).testBuy(booster.id(), 10));
        ctx.waitFor(mc -> mc.gui.screen() instanceof com.ygocraft.mod.client.screen.ShopScreen s && s.opening() != null
                && s.opening().packs() == 10, 200);
        ctx.waitTicks(100);
        ctx.takeScreenshot("22c_dix_boosters_ouverts");
        var ten = ctx.computeOnClient(mc -> shop.apply(mc).opening());
        int distinct = ctx.computeOnClient(mc -> shop.apply(mc).testBulkEntries());
        if (ten.cards().size() != 10 * booster.cardsPerPack() || ten.wallet() != price * 2 || serverWallet(world) != price * 2)
            throw new AssertionError("x10 : " + ten.cards().size() + " cartes, solde " + ten.wallet());
        if (distinct < 1 || distinct > ten.cards().size()) throw new AssertionError("Regroupement : " + distinct);
        // x Max : 2 paquets avec le reste du solde
        ctx.runOnClient(mc -> shop.apply(mc).testBuy(booster.id(), com.ygocraft.core.protocol.Message.BuyBooster.MAX));
        ctx.waitFor(mc -> mc.gui.screen() instanceof com.ygocraft.mod.client.screen.ShopScreen s && s.opening() != null
                && s.opening().packs() == 2, 200);
        if (serverWallet(world) != 0) throw new AssertionError("x Max : solde restant " + serverWallet(world));
        setWallet(world, original);                                      // la suite du test garde son solde
        ctx.waitTicks(10);
    }

    /** Fait avancer les phases (et les tours) jusqu'à notre Battle Phase avec au moins un monstre en ATK. */
    private static void goToBattlePhaseWithAttacker(ClientGameTestContext ctx, int me) {
        for (int i = 0; i < 30; i++) {
            waitForOurTurn(ctx);
            var v = YgoClientNetworking.DUEL.view();
            String phase = v.phase();
            if (phase.startsWith("BATTLE") && !myAttackers(me).isEmpty()) return;
            if (phase.startsWith("MAIN1") && v.turnNumber() > 1 && myAttackers(me).isEmpty()) summonAnyMonster(ctx, me);
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickButton("ygocraft.prompt.next_phase"));
            ctx.waitTicks(10);
        }
        throw new AssertionError("Impossible d'atteindre une Battle Phase avec un attaquant");
    }

    static List<CardView> myAttackers(int me) {
        return YgoClientNetworking.DUEL.view().cards().stream()
                .filter(c -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == me
                        && c.position() == com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK).toList();
    }

    static void summonAnyMonster(ClientGameTestContext ctx, int me) {
        for (CardView c : YgoClientNetworking.DUEL.view().cards().stream()
                .filter(v -> v.zone() == ZoneType.HAND && v.controller() == me).toList()) {
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(c.uid()));
            ctx.waitTicks(2);
            ctx.runOnClient(mc -> { DuelScreen s = (DuelScreen) mc.gui.screen(); var z = s.testSlot(true, ZoneType.MONSTER_ZONE, 3);
                s.testDrag(c.uid(), z.x() + z.w() / 2.0, z.y() + z.h() / 2.0, false); });   // glisser vers la case 4
            ctx.waitTicks(10);
            if (!myAttackers(me).isEmpty()) return;
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickButton("ygocraft.ui.cancel"));
        }
    }

    /** Passe toutes les fenêtres de réponse jusqu'à ce que ce soit à nous de jouer (ou fin du duel). */
    static void waitForOurTurn(ClientGameTestContext ctx) {
        for (int i = 0; i < 20 * 120; i++) {
            var p = YgoClientNetworking.DUEL.prompt();
            if (YgoClientNetworking.DUEL.closed() != null) return;
            if (p != null && p.kind() == PromptKind.OPEN) return;
            if (p != null && p.kind() == PromptKind.DISCARD) {             // limite de main : on défausse les premières cartes
                ctx.waitTicks(3);                                          // le choix s ouvre au rendu suivant
                int n = p.activatable().getFirst().minTargets();
                for (int k = 0; k < n; k++) {
                    int uid = p.activatable().get(k).uid();
                    ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(uid));
                }
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickButton("ygocraft.prompt.confirm"));
                ctx.waitTicks(5);
            }
            if (p != null && (p.kind() == PromptKind.RESPOND || p.kind() == PromptKind.TRIGGER)) {
                ctx.runOnClient(mc -> {
                    if (mc.gui.screen() instanceof DuelScreen s
                            && !s.testClickButton("ygocraft.prompt.pass")) s.testClickButton("ygocraft.prompt.activate");
                });
                ctx.waitTicks(5);
            }
            ctx.waitTick();
        }
        throw new AssertionError("Notre tour n'est jamais arrivé");
    }

    // ============================================================== Classeur : gestionnaire de decks

    private static com.ygocraft.core.protocol.Message.DeckState deckState(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> binder(mc).deckState());
    }

    /** Onglet Decks : créer, remplir, renommer, activer, retirer ; refus du duel avec un deck invalide ; deck valide. */
    private static java.util.Set<Long> testDeckManager(ClientGameTestContext ctx, TestSingleplayerContext world) {
        clickBinder(ctx, "tab:decks");
        ctx.waitTicks(5);
        if (!ctx.computeOnClient(mc -> binder(mc).deckMode())) throw new AssertionError("L'onglet Decks ne s'est pas ouvert");
        var empty = deckState(ctx);
        if (empty == null || !empty.decks().isEmpty()) throw new AssertionError("Aucun deck attendu au départ : " + empty);
        assertBinderLayout(ctx, "decks vide");
        ctx.takeScreenshot("00g_decks_vide");

        clickBinder(ctx, "deck:new");
        var created = deckState(ctx);
        if (created.decks().size() != 1 || created.selectedDeckId().isEmpty())
            throw new AssertionError("Création de deck : " + created);
        // ajouter des cartes de la collection : chaque carte de la première page, puis la 1re encore 4 fois (limite)
        int cells = ctx.computeOnClient(mc -> binder(mc).page().entries().size());
        for (int i = 0; i < Math.min(cells, 16); i++) {
            int cell = i;
            ctx.runOnClient(mc -> binder(mc).testClickCell(cell));
            ctx.waitTicks(3);
        }
        for (int i = 0; i < 4; i++) {
            ctx.runOnClient(mc -> binder(mc).testClickCell(0));
            ctx.waitTicks(3);
        }
        ctx.waitTicks(5);
        var filled = deckState(ctx);
        int size = filled.main().size() + filled.extra().size() + filled.side().size();
        if (size < Math.min(cells, 16)) throw new AssertionError("Cartes ajoutées : " + size + " / " + Math.min(cells, 16));
        long firstId = ctx.computeOnClient(mc -> binder(mc).page().entries().getFirst().cardId());
        long copies = filled.main().stream().filter(id -> id == firstId).count();
        if (copies > 3) throw new AssertionError("Plus de 3 exemplaires dans le deck : " + copies);
        if (filled.problems().stream().noneMatch(pr -> pr.code() == com.ygocraft.core.deck.DeckProblem.Code.MAIN_TOO_SMALL))
            throw new AssertionError("Le deck de " + size + " cartes devrait signaler un Main Deck trop petit : " + filled.problems());

        ctx.runOnClient(mc -> binder(mc).testDeckName("Mon premier deck"));
        clickBinder(ctx, "deck:rename");
        clickBinder(ctx, "deck:active");
        var named = deckState(ctx);
        if (!"Mon premier deck".equals(named.selected().orElseThrow().name()))
            throw new AssertionError("Renommage : " + named.selected());
        if (!named.activeDeckId().equals(named.selectedDeckId())) throw new AssertionError("Deck actif non enregistré");
        ctx.waitTicks(40);
        assertBinderLayout(ctx, "deck en cours d'édition");
        ctx.takeScreenshot("00h_deck_edition");
        testDeckSortedByType(ctx);
        testDeckBanlistIcons(ctx, world, firstId);
        long focused = ctx.computeOnClient(mc -> binder(mc).testFocusFirstCard());
        if (focused == 0) throw new AssertionError("Aucune carte à afficher en détail");
        ctx.waitTicks(40);
        ctx.takeScreenshot("00h2_deck_detail_carte");
        ctx.runOnClient(mc -> binder(mc).testClearPopup());
        // couverture : « Choisir la couverture » puis clic sur une carte du deck, retour à la galerie de decks
        clickBinder(ctx, "deck:cover");
        String coverRow = ctx.computeOnClient(mc -> binder(mc).testButtonKeys()).stream().filter(k -> k.startsWith("row:MAIN:")).reduce((a, b) -> b).orElseThrow();
        long coverId = Long.parseLong(coverRow.substring("row:MAIN:".length()));
        clickBinder(ctx, coverRow);
        var withCover = deckState(ctx);
        if (withCover.selected().orElseThrow().coverCardId() != coverId)
            throw new AssertionError("Couverture choisie : " + withCover.selected().orElseThrow().coverCardId() + " au lieu de " + coverId);
        if (withCover.main().stream().noneMatch(id -> id == coverId)) throw new AssertionError("Le clic de couverture a retiré la carte");
        clickBinder(ctx, "deck:back");
        if (!ctx.computeOnClient(mc -> binder(mc).testIsGallery())) throw new AssertionError("Retour à la galerie de decks");
        ctx.waitTicks(30);
        ctx.takeScreenshot("00h3_galerie_decks");
        // bouton « deck actif » directement sur la case, sans ouvrir le deck
        String previousActive = deckState(ctx).activeDeckId();
        String tileDeck = withCover.selectedDeckId();
        if (!tileDeck.equals(previousActive)) {
            clickBinder(ctx, "deckactive:" + tileDeck);
            ctx.waitTicks(10);
            if (!deckState(ctx).activeDeckId().equals(tileDeck)) throw new AssertionError("Le bouton « deck actif » de la galerie n'a pas marché");
            if (!ctx.computeOnClient(mc -> binder(mc).testIsGallery())) throw new AssertionError("Le bouton « deck actif » a ouvert le deck");
            ctx.takeScreenshot("00h4_galerie_deck_actif");
            com.ygocraft.mod.client.network.YgoClientNetworking.send(new com.ygocraft.core.protocol.Message.DeckEdit(
                    com.ygocraft.core.protocol.Message.DeckOp.SET_ACTIVE, previousActive, "", 0, null));   // on remet comme avant
            ctx.waitTicks(10);
        }
        clickBinder(ctx, "decktile:" + withCover.selectedDeckId());
        ctx.waitTicks(5);

        // retirer un exemplaire en cliquant sur une ligne du deck
        List<String> rows = ctx.computeOnClient(mc -> binder(mc).testButtonKeys()).stream().filter(k -> k.startsWith("row:")).toList();
        if (rows.isEmpty()) throw new AssertionError("Aucune ligne dans la liste du deck");
        clickBinder(ctx, rows.getFirst());
        int after = deckState(ctx).main().size() + deckState(ctx).extra().size() + deckState(ctx).side().size();
        if (after != size - 1) throw new AssertionError("Retrait d'une carte : " + size + " → " + after);

        // deck actif invalide → duel refusé avec la liste des problèmes
        String refused = world.getServer().computeOnServer(server ->
                DuelManager.get().startBotDuel(server.getPlayerList().getPlayers().getFirst()));
        if (!"ygocraft.deck.error.duel_refused".equals(refused))
            throw new AssertionError("Un deck invalide doit être refusé, reçu : " + refused);

        // dupliquer puis supprimer (avec confirmation)
        clickBinder(ctx, "deck:duplicate");
        if (deckState(ctx).decks().size() != 2) throw new AssertionError("Duplication : " + deckState(ctx).decks());
        clickBinder(ctx, "deck:delete");
        if (deckState(ctx).decks().size() != 2) throw new AssertionError("Supprimer doit demander confirmation");
        clickBinder(ctx, "deck:delete");
        if (deckState(ctx).decks().size() != 1) throw new AssertionError("Suppression : " + deckState(ctx).decks());

        // deck valide de 40 cartes (on donne au joueur 3 exemplaires de 14 Monstres Normaux de Niveau <= 4)
        java.util.Set<Long> ids = world.getServer().computeOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(player.getUUID()).orElseThrow();
            var catalog = com.ygocraft.mod.data.CardDataReloader.catalog();
            var unlock = com.ygocraft.mod.config.ServerConfigLoader.unlockPolicy();
            List<Long> pool = catalog.sets().stream().filter(unlock::isSetUnlocked)          // extensions débloquées seulement
                    .flatMap(set -> catalog.printingsInSet(set.code()).stream())
                    .map(com.ygocraft.core.catalog.CardPrinting::cardId).distinct()
                    .filter(id -> catalog.get(id).isNormalMonster() && catalog.get(id).monster().level() <= 4).limit(14).toList();
            profile.lock().lock();
            try { pool.forEach(id -> profile.addCards(id, 3)); } finally { profile.lock().unlock(); }
            var editor = new com.ygocraft.core.deck.DeckEditor(catalog, com.ygocraft.mod.config.ServerConfigLoader.get().deckRules());
            String id = editor.create(profile, "Normaux").deckId();
            int added = 0;
            for (long card : pool) for (int k = 0; k < 3 && added < 40; k++) if (editor.addCard(profile, id, card, null) == null) added++;
            editor.setActive(profile, id);
            return new java.util.HashSet<>(pool);
        });
        ctx.runOnClient(mc -> YgoClientNetworking.send(new com.ygocraft.core.protocol.Message.DeckEdit(
                com.ygocraft.core.protocol.Message.DeckOp.OPEN, "", "", 0, null)));
        ctx.waitTicks(40);
        var valid = deckState(ctx);
        if (!valid.problems().isEmpty() || !valid.selected().orElseThrow().valid() || valid.main().size() != 40)
            throw new AssertionError("Deck de 40 cartes attendu valide : " + valid.main().size() + " cartes, " + valid.problems());
        assertBinderLayout(ctx, "deck valide");
        ctx.takeScreenshot("00i_deck_valide");
        // survol d'une ligne de la liste du deck : fiche complète de la carte (pas seulement son nom)
        if (ctx.computeOnClient(mc -> binder(mc).testHoverFirstDeckRow()) == 0) throw new AssertionError("Liste du deck vide");
        ctx.waitTicks(10);
        ctx.takeScreenshot("00i2_deck_ligne_survolee");
        ctx.runOnClient(mc -> binder(mc).testClearPopup());
        clickBinder(ctx, "tab:collection");
        if (ctx.computeOnClient(mc -> binder(mc).deckMode())) throw new AssertionError("Retour à l'onglet Collection impossible");
        return ids;
    }

    // ============================================================== Classeur : tri et filtres combinables

    private static com.ygocraft.mod.client.screen.BinderScreen binder(net.minecraft.client.Minecraft mc) {
        return (com.ygocraft.mod.client.screen.BinderScreen) mc.gui.screen();
    }

    private static void clickBinder(ClientGameTestContext ctx, String key) {
        boolean ok = ctx.computeOnClient(mc -> binder(mc).testClick(key));
        if (!ok && ctx.computeOnClient(mc -> binder(mc).testRevealFilter(key))) {   // pastille de filtre hors écran : défiler
            ctx.waitTicks(3);
            ok = ctx.computeOnClient(mc -> binder(mc).testClick(key));
        }
        if (!ok) throw new AssertionError("Bouton du Classeur introuvable : " + key);
        ctx.waitTicks(8);                                   // aller-retour serveur
    }

    private static void assertBinderLayout(ClientGameTestContext ctx, String when) {
        List<String> problems = ctx.computeOnClient(mc -> binder(mc).testLayoutProblems());
        System.out.println("[YGOCraft test] mise en page du Classeur (" + when + ") : " + (problems.isEmpty() ? "OK" : problems));
        if (!problems.isEmpty()) throw new AssertionError("Mise en page du Classeur (" + when + ") : " + problems);
    }

    // ============================================================== écrans Duel Disk / salon / défi (24e-ui-2)

    /**
     * Écrans du Duel Disk, du salon et des défis à plusieurs tailles d'interface : rien ne se chevauche ni ne déborde,
     * la liste des joueurs défile quand elle ne tient pas. Données d'exemple (aucun message n'est envoyé au serveur).
     */
    private static void duelDiskScreensLayoutSection(ClientGameTestContext ctx) {
        var many = new java.util.ArrayList<com.ygocraft.core.protocol.Message.DiskPlayer>();
        for (int i = 1; i <= 9; i++) many.add(new com.ygocraft.core.protocol.Message.DiskPlayer("00000000-0000-0000-0000-00000000000" + i, "Duelliste_n" + i));
        var disk = new com.ygocraft.core.protocol.Message.DiskPlayers(15, many);
        var nobody = new com.ygocraft.core.protocol.Message.DiskPlayers(15, List.of());
        var duels = new com.ygocraft.core.protocol.Message.DiskPlayers(15, many, List.of(
                new com.ygocraft.core.protocol.Message.DiskDuel("d1", List.of("Yugi_Mutou_2000", "Seto_Kaiba_Corp"), false, 4),
                new com.ygocraft.core.protocol.Message.DiskDuel("d2", List.of("Joey_Wheeler_XX & Mai", "Bandit_Keith & Rex"), true, 12)));
        var lobby = new com.ygocraft.core.protocol.Message.LobbyState(true, true, List.of(
                new com.ygocraft.core.protocol.Message.LobbyMember("Player0", 0, true),
                new com.ygocraft.core.protocol.Message.LobbyMember("Yugi_Mutou_2000", 1, false),
                new com.ygocraft.core.protocol.Message.LobbyMember("Seto_Kaiba_Corp", -1, false),
                new com.ygocraft.core.protocol.Message.LobbyMember("Joey_Wheeler_XX", -1, false)), 0, "");
        var lobby1 = new com.ygocraft.core.protocol.Message.LobbyState(true, false, List.of(
                new com.ygocraft.core.protocol.Message.LobbyMember("Player0", 0, true)), 0, "");
        var offer = new com.ygocraft.core.protocol.Message.ChallengeOffer("Kaito_Tenjo_Galax",
                com.ygocraft.core.protocol.Message.ChallengeKind.TAG_DUEL, 30);
        int[][] sizes = {{640, 360}, {854, 480}, {1280, 720}, {1920, 1080}};
        for (int[] sz : sizes) {
            ctx.getInput().resizeWindow(sz[0], sz[1]);
            ctx.waitTicks(5);
            String size = sz[0] + "x" + sz[1];
            ctx.setScreen(() -> new com.ygocraft.mod.client.screen.DiskScreen(disk));
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.DiskScreen) mc.gui.screen()).testSetTag(true));
            ctx.waitTicks(3);
            assertDiskLayout(ctx, "Duel Disk 9 joueurs " + size);
            int rows = ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.DiskScreen) mc.gui.screen()).testVisibleRows());
            if (rows < 9) {                                              // liste défilante : le dernier joueur atteignable
                ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.DiskScreen) mc.gui.screen()).testScrollTo(9));
                ctx.waitTicks(2);
                assertDiskLayout(ctx, "Duel Disk défilé " + size);
            }
            if (sz[0] == 854) ctx.takeScreenshot("00f2_duel_disk_" + size);
            ctx.setScreen(() -> new com.ygocraft.mod.client.screen.DiskScreen(duels));
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.DiskScreen) mc.gui.screen()).testSetWatch());
            ctx.waitTicks(3);
            assertDiskLayout(ctx, "Duel Disk onglet Regarder " + size);
            if (sz[0] == 854) ctx.takeScreenshot("00f2b_duel_disk_regarder_" + size);
            ctx.setScreen(() -> new com.ygocraft.mod.client.screen.DiskScreen(nobody));
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.DiskScreen) mc.gui.screen()).testSetWatch());
            ctx.waitTicks(3);
            assertDiskLayout(ctx, "Duel Disk aucun duel " + size);
            ctx.setScreen(() -> new com.ygocraft.mod.client.screen.DiskScreen(nobody));
            ctx.waitTicks(3);
            assertDiskLayout(ctx, "Duel Disk personne " + size);
            if (sz[0] == 1280) ctx.takeScreenshot("00f3_duel_disk_personne_" + size);
            ctx.setScreen(() -> new com.ygocraft.mod.client.screen.LobbyScreen(lobby));
            ctx.waitTicks(3);
            assertDiskLayout(ctx, "salon 2v2 " + size);
            if (sz[0] == 854) ctx.takeScreenshot("00f4_salon_2v2_" + size);
            ctx.setScreen(() -> new com.ygocraft.mod.client.screen.LobbyScreen(lobby1));
            ctx.waitTicks(3);
            assertDiskLayout(ctx, "salon 1v1 " + size);
            ctx.setScreen(() -> new com.ygocraft.mod.client.challenge.ChallengeOfferScreen(offer, null));
            ctx.waitTicks(3);
            assertDiskLayout(ctx, "proposition de défi " + size);
            if (sz[0] == 640) ctx.takeScreenshot("00f5_defi_propose_" + size);
            ctx.setScreen(() -> new com.ygocraft.mod.client.challenge.ChallengeChoiceScreen("Kaito_Tenjo_Galax", "00000000-0000-0000-0000-000000000001"));
            ctx.waitTicks(3);
            assertDiskLayout(ctx, "choix du défi " + size);
            ctx.setScreen(() -> null);
        }
        ctx.getInput().resizeWindow(1280, 720);
        ctx.waitTicks(5);
    }

    private static void assertDiskLayout(ClientGameTestContext ctx, String when) {
        List<String> problems = ctx.computeOnClient(mc -> switch (mc.gui.screen()) {
            case com.ygocraft.mod.client.screen.DiskScreen d -> d.testLayoutProblems();
            case com.ygocraft.mod.client.screen.LobbyScreen l -> l.testLayoutProblems();
            case com.ygocraft.mod.client.challenge.ChallengeOfferScreen o -> o.testLayoutProblems();
            case com.ygocraft.mod.client.challenge.ChallengeChoiceScreen c -> c.testLayoutProblems();
            case null, default -> List.of("écran inattendu : " + mc.gui.screen());
        });
        System.out.println("[YGOCraft test] mise en page (" + when + ") : " + (problems.isEmpty() ? "OK" : problems));
        if (!problems.isEmpty()) throw new AssertionError("Mise en page (" + when + ") : " + problems);
    }

    // ============================================================== boutique : liste des paquets défilante (24e-ui-3)

    /** Petite fenêtre : la liste des paquets défile (molette / barre) et le dernier paquet est atteignable. */
    private static void shopScrollSection(ClientGameTestContext ctx, com.ygocraft.core.protocol.Message.ShopState shopState) {
        ctx.getInput().resizeWindow(854, 480);
        ctx.waitTicks(10);
        String lastId = shopState.items().stream().filter(it -> !it.special()).toList().getLast().id();
        int maxScroll = ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).testCatalogMaxScroll());
        if (maxScroll <= 0) throw new AssertionError("À petite taille, la liste des " + shopState.items().size() + " paquets devrait défiler");
        if (ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).testTileVisible(lastId)))
            throw new AssertionError("Le dernier paquet est déjà visible sans défiler : test inutile");
        // molette (comme le joueur) jusqu'en bas ; 20 crans par tick, sinon ~100 s de CI à l'écran virtuel (la liste grandit)
        for (int left = maxScroll / 24 + 1; left > 0; left -= 20) {   // un cran = 24 px
            int notches = Math.min(20, left);
            ctx.runOnClient(mc -> { for (int i = 0; i < notches; i++) mc.gui.screen().mouseScrolled(100, 100, 0, -1); });
            ctx.waitTick();
        }
        ctx.waitTicks(5);
        if (!ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).testTileVisible(lastId)))
            throw new AssertionError("Dernier paquet inatteignable en faisant défiler la boutique");
        System.out.println("[YGOCraft test] boutique à petite taille : défilement " + maxScroll + " px, dernier paquet atteint");
        ctx.takeScreenshot("20b_boutique_petite_defilee");
        ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.ShopScreen) mc.gui.screen()).testScrollCatalog(0));
        ctx.getInput().resizeWindow(1280, 720);
        ctx.waitTicks(10);
    }

    /**
     * 24e-ui-4 : la liste du deck est triée par type (Monstres, puis Magies, puis Pièges), chaque groupe avec son nombre
     * de cartes, sous l'en-tête « Main Deck : n » qui donne le total.
     */
    private static void testDeckSortedByType(ClientGameTestContext ctx) {
        List<String> lines = ctx.computeOnClient(mc -> binder(mc).testDeckLines());
        var st = deckState(ctx);
        if (lines.isEmpty() || !lines.getFirst().equals("header:MAIN:" + st.main().size()))
            throw new AssertionError("En-tête du Main Deck (total) : " + lines);
        int sum = 0, lastGroup = -1;
        String current = null;
        java.util.Set<String> kinds = new java.util.TreeSet<>();
        for (String l : lines) {
            String[] p = l.split(":");
            if (p[0].equals("header") && !p[1].equals("MAIN")) break;          // Extra / Side : à part
            if (p[0].equals("group")) {
                int ord = com.ygocraft.core.deck.DeckListGroups.Group.valueOf(p[1]).ordinal();
                if (ord <= lastGroup) throw new AssertionError("Groupes dans le désordre : " + lines);
                lastGroup = ord;
                current = p[1];
                sum += Integer.parseInt(p[2]);
                kinds.add(p[1]);
            } else if (p[0].equals("row")) {
                var info = card(Long.parseLong(p[2]));
                String g = com.ygocraft.core.deck.DeckListGroups.groupOf(info == null ? null : info.kind()).name();
                if (!g.equals(current)) throw new AssertionError("Carte " + p[2] + " (" + g + ") rangée dans " + current + " : " + lines);
            }
        }
        if (sum != st.main().size()) throw new AssertionError("Somme des groupes " + sum + " ≠ Main Deck " + st.main().size() + " : " + lines);
        System.out.println("[YGOCraft test] deck trié par type : groupes " + kinds + ", " + sum + " cartes");
        ctx.takeScreenshot("00h0_deck_trie_par_type");
    }

    // ============================================================== icônes de la liste de cartes interdites / limitées

    /** Remplace la liste du serveur (en mémoire) et l'envoie aux joueurs. @return la config d'avant, à remettre */
    private static com.ygocraft.core.config.ServerConfig withServerBanlist(TestSingleplayerContext world,
                                                                            com.ygocraft.core.rules.Banlist banlist) {
        return world.getServer().computeOnServer(server -> {
            var before = com.ygocraft.mod.config.ServerConfigLoader.get();
            com.ygocraft.mod.config.ServerConfigLoader.set(before.withBanlist(banlist, true));
            server.getPlayerList().getPlayers().forEach(com.ygocraft.mod.collection.BanlistSync::send);
            return before;
        });
    }

    private static void restoreServerConfig(ClientGameTestContext ctx, TestSingleplayerContext world,
                                            com.ygocraft.core.config.ServerConfig config) {
        world.getServer().runOnServer(server -> {
            com.ygocraft.mod.config.ServerConfigLoader.set(config);
            server.getPlayerList().getPlayers().forEach(com.ygocraft.mod.collection.BanlistSync::send);
        });
        var expected = config.effectiveBanlist();
        ctx.waitFor(mc -> expected.equals(com.ygocraft.mod.client.data.ClientBanlist.get()), 100);
    }

    /**
     * 24e-ui-1 : la liste du serveur arrive au client et chaque carte listée du Classeur porte son icône, comme dans le
     * vrai jeu (rond rouge barré = interdite, « 1 » = limitée, « 2 » = semi-limitée) ; le détail de la carte le dit aussi.
     */
    private static void testBinderBanlistIcons(ClientGameTestContext ctx, TestSingleplayerContext world) {
        var initial = ctx.computeOnClient(mc -> com.ygocraft.mod.client.data.ClientBanlist.get());
        var enforced = world.getServer().computeOnServer(server -> com.ygocraft.mod.config.ServerConfigLoader.get().effectiveBanlist());
        if (!initial.equals(enforced)) throw new AssertionError("Liste du serveur non reçue à l'ouverture du Classeur : " + initial);
        List<Long> ids = ctx.computeOnClient(mc -> binder(mc).page().entries().stream().limit(3)
                .map(com.ygocraft.core.protocol.Message.CollectionEntry::cardId).toList());
        if (ids.size() < 3) throw new AssertionError("Pas assez de cartes pour tester les icônes : " + ids);
        var original = withServerBanlist(world, new com.ygocraft.core.rules.Banlist(java.util.Set.of(ids.get(0)),
                java.util.Set.of(ids.get(1)), java.util.Set.of(ids.get(2))));
        ctx.waitFor(mc -> com.ygocraft.mod.client.data.ClientBanlist.limit(ids.get(2)) == 2, 100);
        ctx.waitTicks(5);
        var icons = ctx.computeOnClient(mc -> binder(mc).testBanIcons());
        for (int i = 0; i < 3; i++)
            if (!Integer.valueOf(i).equals(icons.get("cell:" + ids.get(i))))
                throw new AssertionError("Icône de la carte " + ids.get(i) + " : " + icons.get("cell:" + ids.get(i)) + " au lieu de " + i);
        if (icons.size() != 3) throw new AssertionError("Icônes sur des cartes hors liste : " + icons);
        // détail de la carte limitée (clic) : « Limitée (1) »
        ctx.runOnClient(mc -> binder(mc).testClickCell(1));
        ctx.waitTicks(20);
        String line = ctx.computeOnClient(mc -> binder(mc).testCountsLine(ids.get(1)));
        String limited = ctx.computeOnClient(mc -> net.minecraft.network.chat.Component.translatable("ygocraft.binder.banlist.1").getString());
        if (!line.contains(limited)) throw new AssertionError("Détail de la carte limitée : « " + line + " »");
        System.out.println("[YGOCraft test] icônes de la liste du Classeur : " + icons + " ; détail : " + line);
        ctx.takeScreenshot("00b4_classeur_banlist");
        ctx.runOnClient(mc -> binder(mc).testClickCell(1));                 // on désélectionne
        restoreServerConfig(ctx, world, original);
    }

    /** 24e-ui-1 : constructeur de deck — icônes sur la grille ET sur les lignes du deck ; le serveur refuse la carte interdite. */
    private static void testDeckBanlistIcons(ClientGameTestContext ctx, TestSingleplayerContext world, long firstId) {
        var state = deckState(ctx);
        // cartes des deux premières lignes affichées (la liste est triée par type, elle défile)
        List<Long> shown = ctx.computeOnClient(mc -> binder(mc).testButtonKeys()).stream().filter(k -> k.startsWith("row:MAIN:"))
                .map(k -> Long.parseLong(k.substring("row:MAIN:".length()))).toList();
        long forbiddenId = shown.isEmpty() ? firstId : shown.getFirst();
        long semiId = shown.size() > 1 ? shown.get(1) : 0L;
        var original = withServerBanlist(world, new com.ygocraft.core.rules.Banlist(java.util.Set.of(forbiddenId), java.util.Set.of(),
                semiId == 0 ? java.util.Set.of() : java.util.Set.of(semiId)));
        ctx.waitFor(mc -> com.ygocraft.mod.client.data.ClientBanlist.limit(forbiddenId) == 0, 100);
        String deckId = state.selectedDeckId();
        ctx.runOnClient(mc -> YgoClientNetworking.send(new com.ygocraft.core.protocol.Message.DeckEdit(
                com.ygocraft.core.protocol.Message.DeckOp.OPEN, deckId, "", 0, null)));
        ctx.waitFor(mc -> binder(mc).deckState().problems().stream().anyMatch(pr ->
                pr.code() == com.ygocraft.core.deck.DeckProblem.Code.FORBIDDEN && pr.cardId() == forbiddenId), 100);
        ctx.waitTicks(10);
        var icons = ctx.computeOnClient(mc -> binder(mc).testBanIcons());
        boolean row = icons.entrySet().stream().anyMatch(e -> e.getKey().startsWith("row:") && e.getKey().endsWith(":" + forbiddenId) && e.getValue() == 0);
        if (!row) throw new AssertionError("Pas d'icône « interdite » sur la ligne du deck : " + icons);
        boolean forbiddenCellShown = ctx.computeOnClient(mc -> binder(mc).page().entries().stream().anyMatch(en -> en.cardId() == forbiddenId));
        if (forbiddenCellShown && !Integer.valueOf(0).equals(icons.get("cell:" + forbiddenId)))
            throw new AssertionError("Pas d'icône sur la carte de la grille : " + icons);
        // semi-limitée : icône sur la grille, et sur sa ligne du deck si elle est à l'écran (liste défilante)
        boolean semiRowShown = ctx.computeOnClient(mc -> binder(mc).testButtonKeys()).contains("row:MAIN:" + semiId);
        if (semiId != 0 && semiRowShown && !Integer.valueOf(2).equals(icons.get("row:MAIN:" + semiId)))
            throw new AssertionError("Pas d'icône « 2 » sur la ligne du deck : " + icons);
        boolean semiCellShown = ctx.computeOnClient(mc -> binder(mc).page().entries().stream().anyMatch(en -> en.cardId() == semiId));
        if (semiId != 0 && semiCellShown && !Integer.valueOf(2).equals(icons.get("cell:" + semiId)))
            throw new AssertionError("Pas d'icône « 2 » sur la carte de la grille : " + icons);
        assertBinderLayout(ctx, "deck avec cartes interdites / limitées");
        System.out.println("[YGOCraft test] icônes de la liste dans le deck : " + icons);
        ctx.takeScreenshot("00h1_deck_banlist");
        restoreServerConfig(ctx, world, original);
        ctx.runOnClient(mc -> YgoClientNetworking.send(new com.ygocraft.core.protocol.Message.DeckEdit(
                com.ygocraft.core.protocol.Message.DeckOp.OPEN, deckId, "", 0, null)));
        ctx.waitFor(mc -> binder(mc).deckState().problems().stream().noneMatch(pr ->
                pr.code() == com.ygocraft.core.deck.DeckProblem.Code.FORBIDDEN && pr.cardId() == forbiddenId), 100);
    }

    private static com.ygocraft.mod.client.data.ClientCardData.CardInfo card(long id) {
        return com.ygocraft.mod.client.data.ClientCardData.get(id, "en_us");
    }

    private static void testBinderSortAndFilters(ClientGameTestContext ctx) {
        assertBinderLayout(ctx, "ouverture");
        // tri : Type → Nom → Niveau → ATK, puis sens décroissant
        for (int i = 0; i < 3; i++) clickBinder(ctx, "sort");
        clickBinder(ctx, "dir");
        var sorted = ctx.computeOnClient(mc -> binder(mc).page());
        if (sorted.filter().sort() != com.ygocraft.core.profile.CollectionQuery.SortKey.ATK || !sorted.filter().descending())
            throw new AssertionError("Tri attendu ATK décroissant, reçu " + sorted.filter().sort() + " desc=" + sorted.filter().descending());
        boolean seenNonMonster = false;
        int previous = Integer.MAX_VALUE;
        for (var e : sorted.entries()) {
            var info = card(e.cardId());
            if (!info.isMonster()) { seenNonMonster = true; continue; }
            if (seenNonMonster) throw new AssertionError("Monstre après une Magie/Piège dans le tri par ATK");
            if (info.atk() > previous) throw new AssertionError("Tri ATK décroissant non respecté : " + previous + " puis " + info.atk());
            previous = info.atk();
        }
        ctx.waitTicks(10);
        assertBinderLayout(ctx, "tri ATK");
        ctx.takeScreenshot("00c_classeur_tri_atk");

        // panneau de filtres : attribut puis niveau (cumulés), avec le tri conservé
        clickBinder(ctx, "filters");
        assertBinderLayout(ctx, "panneau de filtres");
        ctx.takeScreenshot("00d_classeur_filtres");
        List<String> keys = ctx.computeOnClient(mc -> binder(mc).testButtonKeys());
        String attrKey = keys.stream().filter(k -> k.startsWith("attr:")).findFirst()
                .orElseThrow(() -> new AssertionError("Aucune pastille d'attribut : " + keys));
        clickBinder(ctx, attrKey);
        String attr = attrKey.substring(5);
        var byAttr = ctx.computeOnClient(mc -> binder(mc).page());
        if (byAttr.matching() == 0 || byAttr.filter().attributes().size() != 1)
            throw new AssertionError("Filtre d'attribut " + attr + " sans résultat");
        for (var e : byAttr.entries())
            if (!attr.equalsIgnoreCase(card(e.cardId()).attribute()))
                throw new AssertionError(card(e.cardId()).name() + " n'est pas " + attr);
        int level = card(byAttr.entries().getFirst().cardId()).level();
        clickBinder(ctx, "level:" + level);
        var combined = ctx.computeOnClient(mc -> binder(mc).page());
        if (combined.matching() == 0 || combined.matching() > byAttr.matching())
            throw new AssertionError("Filtres attribut + niveau : " + combined.matching() + " résultats");
        for (var e : combined.entries())
            if (!attr.equalsIgnoreCase(card(e.cardId()).attribute()) || card(e.cardId()).level() != level)
                throw new AssertionError(card(e.cardId()).name() + " ne respecte pas " + attr + " + Niv. " + level);
        assertBinderLayout(ctx, "filtres actifs");
        ctx.takeScreenshot("00e_classeur_filtres_actifs");

        // fermer le panneau : les résultats filtrés restent, le bouton indique 2 critères
        clickBinder(ctx, "filters");
        ctx.takeScreenshot("00f_classeur_resultat_filtre");
        // Magies + attribut = critères contradictoires → aucun résultat, puis réinitialisation
        clickBinder(ctx, "kind:SPELL");
        int none = ctx.computeOnClient(mc -> binder(mc).page().matching());
        if (none != 0) throw new AssertionError("Magies + attribut devrait donner 0 carte, reçu " + none);
        clickBinder(ctx, "kind:SPELL");
        clickBinder(ctx, "filters");
        clickBinder(ctx, "clear");
        var reset = ctx.computeOnClient(mc -> binder(mc).page());
        if (reset.matching() != reset.uniqueCards() || reset.filter().activeCriteria() != 0)
            throw new AssertionError("Réinitialisation : " + reset.matching() + "/" + reset.uniqueCards() + " cartes");
        if (reset.filter().sort() != com.ygocraft.core.profile.CollectionQuery.SortKey.ATK)
            throw new AssertionError("La réinitialisation des filtres ne doit pas changer le tri");
        // critères avancés (bas du panneau) : ATK min 1500 puis cadre Normal
        ctx.waitTicks(5);
        ctx.takeScreenshot("00g2_filtres_avances");
        clickBinder(ctx, "atkmin:1500");
        int strong = ctx.computeOnClient(mc -> binder(mc).page().matching());
        // la collection de départ est aléatoire : le filtre ne doit jamais AJOUTER de cartes (0 possible)
        if (strong > reset.matching()) throw new AssertionError("ATK min 1500 : " + strong + " / " + reset.matching());
        ctx.waitTicks(3);
        clickBinder(ctx, "frame:NORMAL");
        int strongNormal = ctx.computeOnClient(mc -> binder(mc).page().matching());
        if (strongNormal > strong) throw new AssertionError("ATK min + cadre Normal : " + strongNormal + " > " + strong);
        ctx.takeScreenshot("00g3_filtres_avances_actifs");
        clickBinder(ctx, "clear");
        clickBinder(ctx, "filters");
    }

    private static com.ygocraft.engine.state.CardView fakeCard(int uid, long id, int player, com.ygocraft.engine.state.ZoneType zone, int seq) {
        boolean field = zone == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE;
        return new com.ygocraft.engine.state.CardView(uid, id, player, zone, seq,
                field ? com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK : null, true, field ? 1200 : 0, field ? 1000 : 0);
    }

    private static com.ygocraft.core.protocol.Message.DuelPrompt fakePrompt(
            java.util.List<com.ygocraft.engine.decision.PendingDecision.ActivatableEffect> activatable) {
        return new com.ygocraft.core.protocol.Message.DuelPrompt(YgoClientNetworking.DUEL.duelId(), YgoClientNetworking.DUEL.seq(),
                PromptKind.OPEN, YgoClientNetworking.DUEL.bottomPlayer(), null, false, activatable, 60);
    }

    /**
     * Bugs signalés le 2026-12-01, sur une scène fixe : cibles sous la carte du dessus d'un Cimetière (le sien et celui
     * de l'adversaire) choisies en cliquant la pile, et bouton d'attaque directe malgré un monstre adverse.
     */
    private static void graveyardTargetsAndDirectAttack(ClientGameTestContext ctx) {
        var gy = com.ygocraft.engine.state.ZoneType.GRAVEYARD;
        var mz = com.ygocraft.engine.state.ZoneType.MONSTER_ZONE;
        int me = YgoClientNetworking.DUEL.bottomPlayer(), opp = 1 - me;
        long reborn = 83764718L, pot = 55144522L, blueEyes = 89631139L, darkMagician = 46986414L, beaver = 32452818L, ooguchi = 58861941L;
        var cards = java.util.List.of(
                fakeCard(9001, blueEyes, me, gy, 0), fakeCard(9002, beaver, me, gy, 1), fakeCard(9003, pot, me, gy, 2),
                fakeCard(9011, darkMagician, opp, gy, 0), fakeCard(9012, pot, opp, gy, 1),
                fakeCard(9021, reborn, me, com.ygocraft.engine.state.ZoneType.HAND, -1),
                fakeCard(9031, ooguchi, me, mz, 2), fakeCard(9032, beaver, opp, mz, 2));
        var base = YgoClientNetworking.DUEL.view();
        java.util.function.BiFunction<String, java.util.List<com.ygocraft.engine.state.DuelView.Marker>, com.ygocraft.core.protocol.Message.DuelSnapshot> scene =
                (phase, markers) -> new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(), YgoClientNetworking.DUEL.seq(),
                        new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, phase, java.util.List.of(8000, 8000), java.util.List.of(1, 1),
                                java.util.List.of(30, 30), java.util.List.of(0, 0), cards, java.util.List.of(), markers), java.util.List.of());
        var effect = new com.ygocraft.engine.decision.PendingDecision.ActivatableEffect(9021, "activate", 1, 1, java.util.List.of(9001, 9002, 9011));
        ctx.runOnClient(mc -> {
            YgoClientNetworking.DUEL.apply(scene.apply("MAIN1", java.util.List.of()));
            YgoClientNetworking.DUEL.apply(fakePrompt(java.util.List.of(effect)));
            ((DuelScreen) mc.gui.screen()).testClearOverlays();
            ((DuelScreen) mc.gui.screen()).testActivate(effect);
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("13_cible_dans_un_cimetiere");
        if (!ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickPileWhileChoosing(true, gy)))
            throw new AssertionError("Notre Cimetière ne s'ouvre pas pendant le choix d'une cible");
        ctx.waitTicks(15);
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickSelect(9003));       // Magie : pas une cible
        if (!ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testPicks()).isEmpty())
            throw new AssertionError("Une carte qui n'est pas une cible a pu être choisie");
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickSelect(9001));       // tout en dessous de la pile
        if (!ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testPicks()).equals(java.util.List.of(9001)))
            throw new AssertionError("Impossible de choisir une carte sous le dessus de la pile");
        ctx.waitTicks(15);
        ctx.takeScreenshot("14_choix_dans_notre_cimetiere");
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClosePile());
        if (!ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickPileWhileChoosing(false, gy)))
            throw new AssertionError("Le Cimetière adverse ne s'ouvre pas pendant le choix d'une cible");
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickSelect(9011));       // remplace le choix précédent
        if (!ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testPicks()).equals(java.util.List.of(9011)))
            throw new AssertionError("Impossible de choisir dans le Cimetière adverse");
        ctx.waitTicks(15);
        ctx.takeScreenshot("15_choix_dans_le_cimetiere_adverse");

        // attaque directe : le serveur l'autorise pour Ooguchi malgré le monstre adverse
        ctx.runOnClient(mc -> {
            ((DuelScreen) mc.gui.screen()).testClearOverlays();
            YgoClientNetworking.DUEL.apply(scene.apply("BATTLE/BATTLE", java.util.List.of(new com.ygocraft.engine.state.DuelView.Marker(
                    9031, com.ygocraft.engine.state.DuelView.Marker.DIRECT_ATTACK, 1))));
            YgoClientNetworking.DUEL.apply(fakePrompt(java.util.List.of()));
        });
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(9031));
        ctx.waitTicks(10);
        if (!ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys()).contains("ygocraft.ui.action.attack_direct"))
            throw new AssertionError("Bouton « Attaque directe » absent");
        ctx.takeScreenshot("16_attaque_directe");

        // Total Defense Shogun attaque en Défense : bouton « Attaquer » seulement avec le marqueur du serveur
        var shogun = new java.util.ArrayList<>(cards);
        shogun.add(new com.ygocraft.engine.state.CardView(9033, 75372290L, me, mz, 1,
                com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE, true, 1550, 2500));
        for (boolean allowed : new boolean[]{false, true}) {
            ctx.runOnClient(mc -> {
                ((DuelScreen) mc.gui.screen()).testClearOverlays();
                YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                        YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "BATTLE/BATTLE",
                        java.util.List.of(8000, 8000), java.util.List.of(1, 1), java.util.List.of(30, 30), java.util.List.of(0, 0), shogun, java.util.List.of(),
                        allowed ? java.util.List.of(new com.ygocraft.engine.state.DuelView.Marker(9033, com.ygocraft.engine.state.DuelView.Marker.ATTACKS_IN_DEFENSE, 1))
                                : java.util.List.of()), java.util.List.of()));
                YgoClientNetworking.DUEL.apply(fakePrompt(java.util.List.of()));
            });
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(9033));
            ctx.waitTicks(10);
            if (ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys()).contains("ygocraft.ui.action.attack") != allowed)
                throw new AssertionError("Total Defense Shogun : bouton « Attaquer » attendu : " + allowed);
        }
        ctx.takeScreenshot("16e_attaque_en_defense");

        // Embodiment of Apophis (Piège-Monstre) : stats de monstre sur le Terrain, simple Piège au Cimetière (SpecialBatchNTest vérifie la vue du serveur)
        var earth = com.ygocraft.engine.card.Attribute.EARTH;
        var reptile = com.ygocraft.engine.card.MonsterRace.REPTILE;
        long apophis = 28649820L;
        var apophisViews = new java.util.LinkedHashMap<String, com.ygocraft.engine.state.CardView>();
        apophisViews.put("16f_apophis_attaque", new com.ygocraft.engine.state.CardView(9034, apophis, me, mz, 1,
                com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK, true, 1600, 1800, 4, earth, reptile));
        apophisViews.put("16g_apophis_defense", new com.ygocraft.engine.state.CardView(9034, apophis, me, mz, 1,
                com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE, true, 1600, 1800, 4, earth, reptile));
        apophisViews.put("16h_apophis_cimetiere", fakeCard(9034, apophis, me, gy, 3));
        for (var shot : apophisViews.entrySet()) {
            var withApophis = new java.util.ArrayList<>(cards);
            withApophis.add(shot.getValue());
            ctx.runOnClient(mc -> {
                ((DuelScreen) mc.gui.screen()).testClearOverlays();
                YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                        YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "MAIN1",
                        java.util.List.of(8000, 8000), java.util.List.of(1, 1), java.util.List.of(30, 30), java.util.List.of(0, 0), withApophis,
                        java.util.List.of(), java.util.List.of()), java.util.List.of()));
                YgoClientNetworking.DUEL.apply(fakePrompt(java.util.List.of()));
            });
            ctx.waitTicks(40);                                            // téléchargement de l'image
            boolean pile = shot.getValue().zone() == gy;
            if (pile) ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testOpenPile(true, gy));
            ctx.waitTicks(5);
            boolean shown = ctx.computeOnClient(mc -> pile ? ((DuelScreen) mc.gui.screen()).testClickSelect(9034)
                    : ((DuelScreen) mc.gui.screen()).testClickCard(9034));
            ctx.waitTicks(10);
            ctx.takeScreenshot(shot.getKey());
            if (!shown) throw new AssertionError("Apophis introuvable à l'écran : " + shot.getKey());
            if (pile) {                                                  // effet depuis le Cimetière : bouton sur la carte cliquée
                ctx.runOnClient(mc -> {
                    ((DuelScreen) mc.gui.screen()).testClosePile();
                    YgoClientNetworking.DUEL.apply(fakePrompt(java.util.List.of(
                            new com.ygocraft.engine.decision.PendingDecision.ActivatableEffect(9034, "grave", 0, 0, java.util.List.of()))));
                    ((DuelScreen) mc.gui.screen()).testOpenPile(true, gy);
                });
                ctx.waitTicks(5);
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickSelect(9034));
                ctx.waitTicks(3);
                var keys = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys());
                if (!keys.contains("ygocraft.ui.action.activate"))
                    throw new AssertionError("Cimetière : pas de bouton Activer sur la carte cliquée : " + keys);
                ctx.takeScreenshot("16a_cimetiere_bouton_sur_la_carte");
            }
        }
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClosePile());

        // carte avec deux effets proposés en même temps (Dragon's Gunfire : 800 dommages / détruire) : un bouton par effet
        ctx.runOnClient(mc -> {
            ((DuelScreen) mc.gui.screen()).testClearOverlays();
            YgoClientNetworking.DUEL.apply(scene.apply("MAIN1", java.util.List.of()));
            YgoClientNetworking.DUEL.apply(fakePrompt(java.util.List.of(
                    new com.ygocraft.engine.decision.PendingDecision.ActivatableEffect(9021, "burn", 0, 0, java.util.List.of()),
                    new com.ygocraft.engine.decision.PendingDecision.ActivatableEffect(9021, "destroy", 1, 1, java.util.List.of(9031)))));
        });
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(9021));
        ctx.waitTicks(10);
        var twoEffects = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys());
        if (!twoEffects.contains("ygocraft.ui.action.activate.burn") || !twoEffects.contains("ygocraft.ui.action.activate.destroy"))
            throw new AssertionError("Deux effets : boutons " + twoEffects);
        ctx.takeScreenshot("16b_deux_effets_une_carte");

        // LOD : Convulsion of Nature (carte du dessus des deux Decks visible) et A Legendary Ocean (Niveau 5 → 4 en main :
        // le serveur envoie le Niveau actuel, l'Invocation ne demande alors aucun Sacrifice)
        long spikeSeadra = 85326399L;
        var deckTops = new java.util.ArrayList<>(cards);
        deckTops.add(fakeCard(9041, blueEyes, me, com.ygocraft.engine.state.ZoneType.DECK, 0));
        deckTops.add(fakeCard(9042, darkMagician, opp, com.ygocraft.engine.state.ZoneType.DECK, 0));
        deckTops.add(new com.ygocraft.engine.state.CardView(9043, spikeSeadra, me, com.ygocraft.engine.state.ZoneType.HAND, -1,
                null, true, 0, 0, 4));
        // PGD : Moisture Creature (2 ou 3 Sacrifices au choix) et Fushioh Richie (Invoqué seulement par Great Dezard)
        deckTops.add(new com.ygocraft.engine.state.CardView(9044, 75285069L, me, com.ygocraft.engine.state.ZoneType.HAND, -1,
                null, true, 0, 0, 0));
        deckTops.add(new com.ygocraft.engine.state.CardView(9045, 39711336L, me, com.ygocraft.engine.state.ZoneType.HAND, -1,
                null, true, 0, 0, 0));
        deckTops.add(fakeCard(9047, 501000000L, me, com.ygocraft.engine.state.ZoneType.HAND, -1));      // Ulevo : 3 Sacrifices, jamais Posé
        deckTops.add(fakeCard(9048, 10000000L, me, com.ygocraft.engine.state.ZoneType.HAND, -1));      // Obelisk : idem
        // Lava Golem : ses matériels sont les monstres de l'ADVERSAIRE
        deckTops.add(new com.ygocraft.engine.state.CardView(9046, 102380L, me, com.ygocraft.engine.state.ZoneType.HAND, -1,
                null, true, 0, 0, 0));
        ctx.runOnClient(mc -> {
            ((DuelScreen) mc.gui.screen()).testClearOverlays();
            YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                    YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "MAIN1",
                    java.util.List.of(8000, 8000), java.util.List.of(2, 1), java.util.List.of(30, 30), java.util.List.of(0, 0),
                    deckTops, java.util.List.of(), java.util.List.of(new com.ygocraft.engine.state.DuelView.Marker(9046,
                    com.ygocraft.engine.state.DuelView.Marker.PROCEDURE, com.ygocraft.engine.state.DuelView.Marker.PICK_THEIRS))),
                    java.util.List.of()));
            YgoClientNetworking.DUEL.apply(fakePrompt(java.util.List.of()));
        });
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(9043));
        ctx.waitTicks(10);
        var oceanButtons = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys());
        if (!oceanButtons.contains("ygocraft.ui.action.summon"))
            throw new AssertionError("Niveau 4 (réduit) : bouton d'Invocation attendu, boutons " + oceanButtons);
        int tributesNeeded = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testTributesNeeded(9043));
        if (tributesNeeded != 0) throw new AssertionError("Niveau réduit à 4 : " + tributesNeeded + " Sacrifice(s) demandé(s) au lieu de 0");
        int[] moisture = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testTributeRange(9044));
        if (moisture == null || moisture[0] != 2 || moisture[1] != 3)
            throw new AssertionError("Moisture Creature : 2 à 3 Sacrifices attendus, reçu " + java.util.Arrays.toString(moisture));
        int[] ulevo = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testTributeRange(9047));
        if (ulevo == null || ulevo[0] != 3 || ulevo[1] != 3)
            throw new AssertionError("Ulevo : 3 Sacrifices attendus, reçu " + java.util.Arrays.toString(ulevo));
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(9047));
        ctx.waitTicks(5);
        var ulevoButtons = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys());
        if (!ulevoButtons.contains("ygocraft.ui.action.summon") || ulevoButtons.contains("ygocraft.ui.action.set"))
            throw new AssertionError("Ulevo : Invocation sans Pose attendue, boutons " + ulevoButtons);
        ctx.takeScreenshot("16d_ulevo_trois_sacrifices");
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(9048));
        ctx.waitTicks(5);
        var obeliskButtons = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys());
        if (!obeliskButtons.contains("ygocraft.ui.action.summon") || obeliskButtons.contains("ygocraft.ui.action.set"))
            throw new AssertionError("Obelisk : Invocation sans Pose attendue, boutons " + obeliskButtons);
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(9045));
        ctx.waitTicks(5);
        var richieButtons = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys());
        if (richieButtons.contains("ygocraft.ui.action.special_summon") || richieButtons.contains("ygocraft.ui.action.summon")
                || richieButtons.contains("ygocraft.ui.action.set"))
            throw new AssertionError("Fushioh Richie : aucune Invocation depuis la main, boutons " + richieButtons);
        var golemExpected = ctx.computeOnClient(mc -> YgoClientNetworking.DUEL.view().cards().stream()
                .filter(c -> c.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && c.controller() == opp)
                .map(com.ygocraft.engine.state.CardView::uid).collect(java.util.stream.Collectors.toSet()));
        if (!golemExpected.isEmpty()) {
            var golemMaterials = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testProcedureMaterials(9046));
            if (!golemMaterials.equals(golemExpected))
                throw new AssertionError("Lava Golem : matériels " + golemMaterials + " au lieu des monstres adverses " + golemExpected);
        }
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(9043));
        ctx.waitTicks(5);
        ctx.takeScreenshot("16c_decks_retournes_niveau_reduit");

        // longues listes (Type, nom de carte déclaré) : panneau avec recherche ; zones Monstre bloquées
        ctx.runOnClient(mc -> {
            ((DuelScreen) mc.gui.screen()).testClearOverlays();
            YgoClientNetworking.DUEL.apply(scene.apply("MAIN1", java.util.List.of(new com.ygocraft.engine.state.DuelView.Marker(
                    9031, com.ygocraft.engine.state.DuelView.BLOCKED_ZONES, 1 << (5 * me) | 1 << (5 * opp + 4)))));
            YgoClientNetworking.DUEL.apply(optionPrompt(1001, "ygocraft.select.declare_type", java.util.Arrays
                    .stream(com.ygocraft.engine.card.MonsterRace.values())
                    .map(r -> "ygocraft.race." + r.name().toLowerCase(java.util.Locale.ROOT)).toList()));
        });
        ctx.waitTicks(10);
        ctx.takeScreenshot("17_declarer_un_type");
        int types = com.ygocraft.engine.card.MonsterRace.values().length;
        int typesShown = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testShownOptions()).size();
        if (typesShown != types) throw new AssertionError("Types proposés : " + typesShown + " au lieu de " + types);
        ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(optionPrompt(1002, "ygocraft.select.declare_name",
                java.util.List.of(reborn, pot, blueEyes, 36996508L, beaver, ooguchi, 54652250L, 4206964L).stream().map(id -> "card:" + id).toList())));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testOptionSearch("magicien"));   // nom français, interface en anglais
        ctx.waitTicks(10);
        var found = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testShownOptions());
        if (!found.equals(java.util.List.of("Dark Magician"))) throw new AssertionError("Recherche « magicien » : " + found);
        ctx.takeScreenshot("18_declarer_un_nom");
        ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(fakePrompt(java.util.List.of())));
        ctx.waitTicks(10);
        ctx.takeScreenshot("19_zones_bloquees");

        // LON : Jeton Slime affiché (nom, stats) et bouton d'Invocation des monstres qui bannissent des cartes du Cimetière
        long spiritOfFlames = 13522325L;
        var lonCards = java.util.List.of(
                fakeCard(9101, spiritOfFlames, me, com.ygocraft.engine.state.ZoneType.HAND, -1),
                fakeCard(9102, 21770261L, me, mz, 1), fakeCard(9103, 94212438L, me, com.ygocraft.engine.state.ZoneType.SPELL_TRAP_ZONE, 0),
                fakeCard(9104, 31893528L, me, com.ygocraft.engine.state.ZoneType.SPELL_TRAP_ZONE, 1),
                fakeCard(9105, 67287533L, me, com.ygocraft.engine.state.ZoneType.SPELL_TRAP_ZONE, 2));
        ctx.runOnClient(mc -> {
            ((DuelScreen) mc.gui.screen()).testClearOverlays();
            YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                    YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "MAIN1",
                    java.util.List.of(8000, 8000), java.util.List.of(1, 0), java.util.List.of(30, 30), java.util.List.of(0, 0), lonCards,
                    java.util.List.of(), java.util.List.of(new com.ygocraft.engine.state.DuelView.Marker(9103, "shown_messages", 2),
                    new com.ygocraft.engine.state.DuelView.Marker(9101, com.ygocraft.engine.state.DuelView.Marker.PROCEDURE, 0))),
                    java.util.List.of()));
            YgoClientNetworking.DUEL.apply(fakePrompt(java.util.List.of()));
        });
        ctx.waitTicks(60);                                                // téléchargement des images
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(9101));
        ctx.waitTicks(10);
        if (!ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys()).contains("ygocraft.ui.action.special_summon"))
            throw new AssertionError("Spirit of Flames : bouton d'Invocation Spéciale absent");
        ctx.takeScreenshot("19b_lon_invocation_par_bannissement");
        ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(9102));
        ctx.waitTicks(10);
        ctx.takeScreenshot("19c_lon_jeton_slime");
        if (!"Slime Token".equals(com.ygocraft.mod.client.data.ClientCardData.get(21770261L, "en").name()))
            throw new AssertionError("Nom du Jeton Slime introuvable");
    }

    /**
     * Pendant chaque type de choix : lire une carte, ouvrir un Cimetière, les bannies et l'Extra Deck, revenir
     * exactement au même état, sans rien envoyer au serveur, puis valider.
     */
    private static void consultDuringChoices(ClientGameTestContext ctx) {
        var gy = ZoneType.GRAVEYARD;
        int me = YgoClientNetworking.DUEL.bottomPlayer(), opp = 1 - me;
        long blueEyes = 89631139L, darkMagician = 46986414L, beaver = 32452818L, pot = 55144522L, reborn = 83764718L, skull = 11901678L;
        var cards = List.of(
                fakeCard(9001, blueEyes, me, gy, 0), fakeCard(9002, beaver, me, gy, 1),
                fakeCard(9011, darkMagician, opp, gy, 0), fakeCard(9012, pot, opp, ZoneType.BANISHED, 0),
                fakeCard(9201, reborn, me, ZoneType.HAND, -1), fakeCard(9202, beaver, me, ZoneType.MONSTER_ZONE, 2),
                new CardView(9203, pot, me, ZoneType.SPELL_TRAP_ZONE, 1, null, false, 0, 0),            // notre carte Posée
                new CardView(9204, 0L, opp, ZoneType.MONSTER_ZONE, 2,                                   // face verso adverse
                        com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE, false, 0, 0),
                fakeCard(9205, skull, me, ZoneType.EXTRA_DECK, 0));
        var base = YgoClientNetworking.DUEL.view();
        ctx.runOnClient(mc -> {
            screen(mc).testClearOverlays();
            YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                    YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "MAIN1",
                    List.of(8000, 8000), List.of(1, 0), List.of(30, 30), List.of(1, 0), cards, List.of(), List.of()), List.of()));
        });
        var sent = ctx.computeOnClient(mc -> screen(mc).testCaptureSends());

        // 1. panneau de cartes (choix pendant la résolution)
        ask(ctx, 2001, PromptKind.SELECT, "ygocraft.select.fusion_monster", List.of(
                choice(9001, Long.toString(blueEyes), 2), choice(9002, Long.toString(beaver), 2), choice(9201, Long.toString(reborn), 2)));
        ctx.runOnClient(mc -> screen(mc).testClickSelect(9001));
        ctx.waitTicks(20);
        ctx.takeScreenshot("70_consulter_1_panneau");
        press(ctx, "ygocraft.ui.see_field");
        consult(ctx, "70_consulter_2_panneau_reduit");
        expectPicks(ctx, List.of(9001));
        ctx.runOnClient(mc -> screen(mc).testClickCard(9201));             // carte valide vue sur le terrain : choisie
        expectPicks(ctx, List.of(9001, 9201));
        press(ctx, "ygocraft.ui.back_to_choice");
        if (!ctx.computeOnClient(mc -> screen(mc).testSelectCandidates()).equals(List.of(9001, 9002, 9201)))
            throw new AssertionError("Le panneau de choix n'a pas retrouvé ses cartes");
        expectPicks(ctx, List.of(9001, 9201));
        ctx.takeScreenshot("70_consulter_3_retour_au_choix");
        press(ctx, "ygocraft.prompt.confirm");
        expectSent(sent, 1);

        // 2. longue liste d'options avec recherche
        ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(optionPrompt(2002, "ygocraft.select.declare_type", java.util.Arrays
                .stream(com.ygocraft.engine.card.MonsterRace.values())
                .map(r -> "ygocraft.race." + r.name().toLowerCase(java.util.Locale.ROOT)).toList())));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> screen(mc).testOptionSearch("a"));
        ctx.waitTicks(5);
        var options = ctx.computeOnClient(mc -> screen(mc).testShownOptions());
        press(ctx, "ygocraft.ui.see_field");
        consult(ctx, "70_consulter_4_options_reduites");
        press(ctx, "ygocraft.ui.back_to_choice");
        if (!"a".equals(ctx.computeOnClient(mc -> screen(mc).testSearchText()))
                || !ctx.computeOnClient(mc -> screen(mc).testShownOptions()).equals(options))
            throw new AssertionError("Recherche perdue après consultation");
        expectSent(sent, 1);
        ctx.takeScreenshot("70_consulter_5_options_retour");
        ctx.runOnClient(mc -> screen(mc).testClickFirstOption());
        expectSent(sent, 2);

        // 3. options courtes (colonne de droite)
        ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(optionPrompt(2003, "ygocraft.select.declare_type",
                List.of("ygocraft.race.dragon", "ygocraft.race.warrior"))));
        ctx.waitTicks(5);
        consult(ctx, "70_consulter_6_options_courtes");
        expectSent(sent, 2);
        press(ctx, "ygocraft.race.dragon");
        expectSent(sent, 3);

        // 4. choix sur le plateau : cibles
        var effect = new com.ygocraft.engine.decision.PendingDecision.ActivatableEffect(9201, "activate", 2, 2, List.of(9001, 9002));
        ask(ctx, 2004, PromptKind.OPEN, null, List.of(effect));
        ctx.runOnClient(mc -> screen(mc).testActivate(effect));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> screen(mc).testClickZone(true, gy));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> { screen(mc).testClickSelect(9001); screen(mc).testClosePile(); });
        ctx.waitTicks(5);
        consult(ctx, "70_consulter_7_cibles");
        expectPicks(ctx, List.of(9001));
        expectSent(sent, 3);
        ctx.runOnClient(mc -> screen(mc).testClickZone(true, gy));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> { screen(mc).testClickSelect(9002); screen(mc).testClosePile(); });
        ctx.waitTicks(5);
        press(ctx, "ygocraft.prompt.confirm");
        expectSent(sent, 4);

        // 5. défausse obligatoire
        ask(ctx, 2005, PromptKind.DISCARD, null, List.of(choice(9201, "discard", 1)));
        ctx.runOnClient(mc -> screen(mc).testClickCard(9201));
        consult(ctx, "70_consulter_8_defausse");
        expectPicks(ctx, List.of(9201));
        expectSent(sent, 4);
        press(ctx, "ygocraft.prompt.confirm");
        expectSent(sent, 5);

        // 6. fenêtre de réponse : l'Extra Deck s'ouvre en lecture seule
        ask(ctx, 2006, PromptKind.RESPOND, null, List.of(choice(9203, "activate", 0)));
        consult(ctx, "70_consulter_9_reponse");
        expectSent(sent, 5);

        // 7. panneau de l'Extra Deck (tour libre) : réduit, consultation, retour avec la coche
        ask(ctx, 2007, PromptKind.OPEN, null, List.of());
        ctx.runOnClient(mc -> screen(mc).testClickZone(true, ZoneType.EXTRA_DECK));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> screen(mc).testClickSelect(9205));
        press(ctx, "ygocraft.ui.see_field");
        ctx.runOnClient(mc -> screen(mc).testClickZone(true, gy));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> screen(mc).testClosePile());
        ctx.waitTicks(5);
        press(ctx, "ygocraft.ui.back_to_choice");
        expectPicks(ctx, List.of(9205));
        expectSent(sent, 5);
        ctx.runOnClient(mc -> screen(mc).testClearOverlays());
    }

    /** Depuis le terrain : détail de nos cartes (dont la Posée), rien pour la face verso adverse, piles et Extra Deck. */
    private static void consult(ClientGameTestContext ctx, String shot) {
        var picks = ctx.computeOnClient(mc -> screen(mc).testPicks());
        for (int uid : new int[]{9202, 9203, 9204}) {
            if (picks.contains(uid)) continue;
            ctx.runOnClient(mc -> { screen(mc).testTakeDetailUid(); screen(mc).testClickCard(uid); });
            ctx.waitTicks(3);
            int detail = ctx.computeOnClient(mc -> screen(mc).testTakeDetailUid());
            if ((detail == uid) == (uid == 9204)) throw new AssertionError(shot + " : détail " + detail + " après clic sur " + uid);
        }
        ctx.runOnClient(mc -> screen(mc).testClickCard(9203));
        ctx.waitTicks(10);
        ctx.takeScreenshot(shot);
        pileContains(ctx, shot, false, ZoneType.GRAVEYARD, 9011);
        pileContains(ctx, shot, false, ZoneType.BANISHED, 9012);
        pileContains(ctx, shot, true, ZoneType.EXTRA_DECK, 9205);
    }

    private static void pileContains(ClientGameTestContext ctx, String shot, boolean mine, ZoneType zone, int uid) {
        var picks = ctx.computeOnClient(mc -> screen(mc).testPicks());
        ctx.runOnClient(mc -> screen(mc).testClickZone(mine, zone));
        ctx.waitTicks(5);
        var shown = ctx.computeOnClient(mc -> screen(mc).testSelectCandidates());
        if (!shown.equals(List.of(uid))) throw new AssertionError(shot + " : " + zone + " montre " + shown);
        ctx.runOnClient(mc -> screen(mc).testClickSelect(uid));             // détail dans la pile, rien de choisi
        ctx.waitTicks(5);
        ctx.takeScreenshot(shot + "_" + zone.name().toLowerCase(java.util.Locale.ROOT));
        ctx.runOnClient(mc -> screen(mc).testClosePile());
        ctx.waitTicks(3);
        if (!ctx.computeOnClient(mc -> screen(mc).testPicks()).equals(picks))
            throw new AssertionError(shot + " : la consultation de " + zone + " a modifié le choix");
    }

    private static DuelScreen screen(net.minecraft.client.Minecraft mc) { return (DuelScreen) mc.gui.screen(); }

    private static com.ygocraft.engine.decision.PendingDecision.ActivatableEffect choice(int uid, String key, int count) {
        return new com.ygocraft.engine.decision.PendingDecision.ActivatableEffect(uid, key, count, count, List.of());
    }

    private static void ask(ClientGameTestContext ctx, int seq, PromptKind kind, String title,
                            List<com.ygocraft.engine.decision.PendingDecision.ActivatableEffect> choices) {
        ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelPrompt(
                YgoClientNetworking.DUEL.duelId(), seq, kind, YgoClientNetworking.DUEL.bottomPlayer(), title, false, choices, 60)));
        ctx.waitTicks(10);
    }

    private static void press(ClientGameTestContext ctx, String key) {
        if (!ctx.computeOnClient(mc -> screen(mc).testClickButton(key))) throw new AssertionError("Bouton absent : " + key);
        ctx.waitTicks(5);
    }

    private static void expectPicks(ClientGameTestContext ctx, List<Integer> expected) {
        var picks = ctx.computeOnClient(mc -> screen(mc).testPicks());
        if (!picks.equals(expected)) throw new AssertionError("Coches : " + picks + " au lieu de " + expected);
    }

    private static void expectSent(List<?> sent, int count) {
        if (sent.size() != count) throw new AssertionError("Actions envoyées : " + sent + " (attendu : " + count + ")");
    }

    private static com.ygocraft.core.protocol.Message.DuelPrompt optionPrompt(int seq, String title, java.util.List<String> keys) {
        return new com.ygocraft.core.protocol.Message.DuelPrompt(YgoClientNetworking.DUEL.duelId(), seq, PromptKind.SELECT,
                YgoClientNetworking.DUEL.bottomPlayer(), title, false, java.util.stream.IntStream.range(0, keys.size())
                .mapToObj(i -> new com.ygocraft.engine.decision.PendingDecision.ActivatableEffect(i, "opt:" + keys.get(i), 1, 1, java.util.List.of()))
                .toList(), 60);
    }
    /**
     * Dimension of Chaos : boutons de D/D Savant Galilei dans la main, effets du Cimetière (bouton en bas à gauche ET clic sur
     * la carte), Niveau de Mirror Resonator, nouveaux Jetons, choix de Pot of The Forbidden. Captures 84_.
     */
    private static void docsSection(ClientGameTestContext ctx) {
        int me = YgoClientNetworking.DUEL.bottomPlayer(), opp = 1 - me;
        var mz = ZoneType.MONSTER_ZONE;
        long galilei = 74605254L, reborn = 14816688L, wings = 72413000L;
        var cards = List.of(fakeCard(9801, galilei, me, ZoneType.HAND, -1), fakeCard(9802, reborn, me, ZoneType.GRAVEYARD, 0),
                fakeCard(9803, wings, me, ZoneType.GRAVEYARD, 1), fakeCard(9804, 29491335L, me, mz, 0),
                fakeCard(9805, 28674153L, me, mz, 1), fakeCard(9806, 62125439L, me, mz, 2), fakeCard(9807, galilei, opp, mz, 2));
        var markers = List.of(new com.ygocraft.engine.state.DuelView.Marker(9806, com.ygocraft.engine.state.DuelView.Marker.SYNCHRO_LEVEL, 6));
        var base = YgoClientNetworking.DUEL.view();
        ctx.runOnClient(mc -> {
            screen(mc).testClearOverlays();
            screen(mc).testClosePile();
            YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                    YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "MAIN1",
                    List.of(8000, 8000), List.of(1, 0), List.of(30, 30), List.of(0, 0), cards, List.of(), markers), List.of()));
        });
        ask(ctx, 3501, PromptKind.OPEN, null, List.of(choice(9801, "pendulum_scale", 0), choice(9801, "galilei_recall", 0),
                choice(9802, "grave_reborn", 0), choice(9803, "grave_wings", 0)));
        ctx.waitTicks(40);                                                   // images des cartes
        ctx.takeScreenshot("84_docs_terrain_jetons_niveau");
        ctx.runOnClient(mc -> screen(mc).testClickCard(9801));
        ctx.waitTicks(10);
        ctx.takeScreenshot("84_docs_galilei_en_main");
        var keys = ctx.computeOnClient(mc -> screen(mc).testButtonKeys());
        for (String k : new String[]{"pendulum_scale", "galilei_recall"})
            if (!keys.contains("ygocraft.ui.action.activate." + k)) throw new AssertionError("Galilei : bouton " + k + " absent : " + keys);
        if (!keys.contains("ygocraft.ui.action.activate_from_gy")) throw new AssertionError("Pas de bouton du Cimetière : " + keys);
        ctx.runOnClient(mc -> screen(mc).testClickZone(true, ZoneType.GRAVEYARD));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> screen(mc).testClickSelect(9802));
        ctx.waitTicks(10);
        ctx.takeScreenshot("84_docs_cimetiere_clic");
        keys = ctx.computeOnClient(mc -> screen(mc).testButtonKeys());
        if (!keys.contains("ygocraft.ui.action.activate")) throw new AssertionError("Shuffle Reborn au Cimetière : " + keys);
        ctx.runOnClient(mc -> screen(mc).testClosePile());
        ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(optionPrompt(3502, "ygocraft.select.effect", List.of(
                "ygocraft.option.pot_draw", "ygocraft.option.pot_return", "ygocraft.option.pot_destroy", "ygocraft.option.pot_shuffle"))));
        ctx.waitTicks(10);
        ctx.takeScreenshot("84_docs_choix_pot");
        ask(ctx, 3503, PromptKind.OPEN, null, List.of());
    }

    /** Breakers of Shadow : effets du Cimetière (bouton en bas à gauche ET clic sur la carte), main, choix aux longs libellés. Captures 85_. */
    private static void boshSection(ClientGameTestContext ctx) {
        int me = YgoClientNetworking.DUEL.bottomPlayer(), opp = 1 - me;
        var mz = ZoneType.MONSTER_ZONE;
        var cards = List.of(fakeCard(9901, 64280356L, me, ZoneType.HAND, -1), fakeCard(9902, 36630403L, me, ZoneType.GRAVEYARD, 0),
                fakeCard(9903, 34710660L, me, ZoneType.GRAVEYARD, 1), fakeCard(9904, 58901502L, me, mz, 0),
                fakeCard(9905, 80335817L, me, mz, 1), fakeCard(9906, 10443957L, opp, mz, 2));
        var base = YgoClientNetworking.DUEL.view();
        ctx.runOnClient(mc -> {
            screen(mc).testClearOverlays();
            screen(mc).testClosePile();
            YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                    YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "MAIN1",
                    List.of(8000, 8000), List.of(1, 0), List.of(30, 30), List.of(0, 0), cards, List.of(), List.of()), List.of()));
        });
        ask(ctx, 3601, PromptKind.OPEN, null, List.of(choice(9901, "tin_reveal", 0), choice(9902, "grave_spectral", 0),
                choice(9903, "grave_turtle", 0), choice(9905, "timeslip", 0)));
        ctx.waitTicks(40);
        ctx.takeScreenshot("85_bosh_terrain");
        var keys = ctx.computeOnClient(mc -> screen(mc).testButtonKeys());
        if (!keys.contains("ygocraft.ui.action.activate_from_gy")) throw new AssertionError("Pas de bouton du Cimetière : " + keys);
        ctx.runOnClient(mc -> screen(mc).testClickZone(true, ZoneType.GRAVEYARD));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> screen(mc).testClickSelect(9902));
        ctx.waitTicks(10);
        ctx.takeScreenshot("85_bosh_cimetiere_clic");
        keys = ctx.computeOnClient(mc -> screen(mc).testButtonKeys());
        if (!keys.contains("ygocraft.ui.action.activate")) throw new AssertionError("Spectralsword au Cimetière : " + keys);
        ctx.runOnClient(mc -> screen(mc).testClosePile());
        ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(optionPrompt(3602, "ygocraft.select.effect", List.of(
                "ygocraft.option.rex_again", "ygocraft.option.rex_shuffle", "ygocraft.option.rex_hand"))));
        ctx.waitTicks(10);
        ctx.takeScreenshot("85_bosh_choix_longs");
        ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(optionPrompt(3603, "ygocraft.select.face_off",
                List.of("ygocraft.option.pendulum_zone", "ygocraft.option.special_summon"))));
        ctx.waitTicks(10);
        ctx.takeScreenshot("85_bosh_face_off");
        ask(ctx, 3604, PromptKind.OPEN, null, List.of());
    }

    /**
     * Abyss Rising : huit effets du Cimetière à la fois, Invocations grisées (nom rappelé, coût absent), Compteurs Glace,
     * Matériels Xyz et choix propres à l'extension. Captures 81_.
     */
    private static void abyrSection(ClientGameTestContext ctx) {
        var gy = ZoneType.GRAVEYARD;
        var mz = ZoneType.MONSTER_ZONE;
        var hand = ZoneType.HAND;
        int me = YgoClientNetworking.DUEL.bottomPlayer(), opp = 1 - me;
        long[] grave = {51282878L, 21767650L, 66853752L, 60316373L, 19310321L, 45705025L, 18988391L, 84650463L};
        long swallow = 2521011L, snowdust = 67675300L, dragon = 43748308L, gaios = 74371660L, dweller = 21044178L;
        var cards = new java.util.ArrayList<CardView>();
        for (int i = 0; i < grave.length; i++) cards.add(fakeCard(9401 + i, grave[i], me, gy, i));
        cards.addAll(List.of(fakeCard(9421, swallow, me, hand, -1), fakeCard(9422, snowdust, me, hand, -1),
                fakeCard(9423, dragon, me, hand, -1), fakeCard(9431, gaios, me, mz, 1), fakeCard(9432, dweller, me, mz, 3),
                fakeCard(9433, 32452818L, opp, mz, 2),
                new CardView(9441, grave[0], me, ZoneType.OVERLAY, 9431, null, true, 0, 0)));
        var base = YgoClientNetworking.DUEL.view();
        String procedure = com.ygocraft.engine.state.DuelView.Marker.PROCEDURE;
        String blocked = com.ygocraft.engine.state.DuelView.Marker.PROCEDURE_BLOCKED;
        var markers = List.of(new com.ygocraft.engine.state.DuelView.Marker(9421, procedure, 0),
                new com.ygocraft.engine.state.DuelView.Marker(9421, blocked, 0),
                new com.ygocraft.engine.state.DuelView.Marker(9422, procedure, com.ygocraft.engine.state.DuelView.Marker.PICK_BOTH),
                new com.ygocraft.engine.state.DuelView.Marker(9423, com.ygocraft.engine.state.DuelView.Marker.NO_NORMAL_SUMMON, 1),
                new com.ygocraft.engine.state.DuelView.Marker(9431, com.ygocraft.engine.state.DuelView.Marker.MATERIALS, 1),
                new com.ygocraft.engine.state.DuelView.Marker(9431, "shown_ice", 3),
                new com.ygocraft.engine.state.DuelView.Marker(9433, "shown_ice", 12));
        ctx.runOnClient(mc -> {
            screen(mc).testClearOverlays();
            YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                    YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "MAIN1",
                    List.of(8000, 8000), List.of(3, 1), List.of(30, 30), List.of(1, 0), cards, List.of(), markers), List.of()));
        });
        var effects = new java.util.ArrayList<com.ygocraft.engine.decision.PendingDecision.ActivatableEffect>();
        for (int i = 0; i < grave.length; i++) effects.add(choice(9401 + i, "activate", 0));
        ask(ctx, 3101, PromptKind.OPEN, null, effects);
        ctx.waitTicks(40);
        ctx.takeScreenshot("81_abyr_huit_effets_du_cimetiere");
        press(ctx, "ygocraft.ui.action.more_from_gy");                  // huit effets : les derniers passent par la pile
        ctx.waitTicks(5);
        ctx.takeScreenshot("81_abyr_plus_de_boutons");
        ctx.runOnClient(mc -> screen(mc).testClosePile());
        ctx.runOnClient(mc -> screen(mc).testClickZone(true, gy));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> screen(mc).testClickSelect(9401));
        ctx.waitTicks(10);
        ctx.takeScreenshot("81_abyr_cimetiere_pile");
        if (!ctx.computeOnClient(mc -> screen(mc).testButtonKeys()).contains("ygocraft.ui.action.activate"))
            throw new AssertionError("Cimetière : pas de bouton Activer sur la carte cliquée");
        ctx.runOnClient(mc -> screen(mc).testClosePile());

        for (int uid : new int[]{9421, 9422, 9423, 9431}) {
            ctx.runOnClient(mc -> screen(mc).testClickCard(uid));
            ctx.waitTicks(20);
            var keys = ctx.computeOnClient(mc -> screen(mc).testButtonKeys());
            ctx.takeScreenshot("81_abyr_carte_" + uid);
            boolean special = keys.contains("ygocraft.ui.action.special_summon");
            boolean summon = keys.contains("ygocraft.ui.action.summon");
            if (uid == 9421 && special) throw new AssertionError("Swallow sans 3 Formations : " + keys);
            if (uid == 9422 && !special) throw new AssertionError("Snowdust Dragon : " + keys);
            if (uid == 9423 && (summon || !keys.contains("ygocraft.ui.action.set"))) throw new AssertionError("Nom rappelé : " + keys);
        }

        var texts = new String[][]{{"ygocraft.select.level_gain", "level_one", "level_two"},
                {"ygocraft.select.top_or_bottom", "deck_top", "deck_bottom"},
                {"ygocraft.select.duston_more", "yes", "no"},
                {"ygocraft.select.position", "face_up_attack", "face_down_defense"}};
        for (int i = 0; i < texts.length; i++) {
            String[] t = texts[i];
            int seq = 3102 + i;
            ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(optionPrompt(seq, t[0],
                    List.of("ygocraft.option." + t[1], "ygocraft.option." + t[2]))));
            ctx.waitTicks(10);
            ctx.takeScreenshot("81_abyr_choix_" + t[1]);
        }
        ask(ctx, 3110, PromptKind.OPEN, null, List.of());
    }

    /**
     * Judgment of the Light : chaque effet du Cimetière se lance par le bouton de la colonne d'actions ET en cliquant la
     * carte dans la pile ; question de The Atmosphere (Terrain + Cimetière). Captures 83_.
     */
    private static void jotlSection(ClientGameTestContext ctx) {
        int me = YgoClientNetworking.DUEL.bottomPlayer(), opp = 1 - me;
        // Quilin, Blue Impala, Fishborg Archer, Xyz Agent, Interceptomato, Turtle
        long[] ids = {69723159L, 67489919L, 62023839L, 72502414L, 19113101L, 5818294L};
        String[] keys = {"grave_destroy", "grave_token", "grave_volley", "grave_attach", "grave_ward", "grave_negate"};
        var base = YgoClientNetworking.DUEL.view();
        for (int i = 0; i < ids.length; i++) {
            int uid = 9601 + i, seq = 3301 + i * 2;
            var cards = List.of(fakeCard(uid, ids[i], me, ZoneType.GRAVEYARD, 0), fakeCard(9690, 15025844L, opp, ZoneType.MONSTER_ZONE, 2));
            ctx.runOnClient(mc -> {
                screen(mc).testClearOverlays();
                screen(mc).testClosePile();
                YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                        YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "MAIN1",
                        List.of(8000, 8000), List.of(0, 0), List.of(30, 30), List.of(1, 0), cards, List.of(), List.of()), List.of()));
            });
            ask(ctx, seq, i >= 4 ? PromptKind.RESPOND : PromptKind.OPEN, null, List.of(choice(uid, keys[i], 0)));
            ctx.waitTicks(20);
            ctx.takeScreenshot("83_jotl_bouton_" + keys[i]);
            var shown = ctx.computeOnClient(mc -> screen(mc).testButtonKeys());
            if (!shown.contains("ygocraft.ui.action.activate_from_gy")) throw new AssertionError(keys[i] + " : bouton du bas " + shown);
            ctx.runOnClient(mc -> screen(mc).testOpenPile(true, ZoneType.GRAVEYARD));
            ctx.waitTicks(10);
            if (!ctx.computeOnClient(mc -> screen(mc).testClickSelect(uid))) throw new AssertionError(keys[i] + " : carte non cliquable dans la pile");
            ctx.waitTicks(20);
            ctx.takeScreenshot("83_jotl_clic_" + keys[i]);
            var after = ctx.computeOnClient(mc -> screen(mc).testButtonKeys());
            if (!after.contains("ygocraft.ui.action.activate")) throw new AssertionError(keys[i] + " : clic sur la carte " + after);
        }
        ask(ctx, 3400, PromptKind.OPEN, null, List.of());
        ctx.runOnClient(mc -> screen(mc).testClosePile());
        ctx.runOnClient(mc -> {
            screen(mc).testClearOverlays();
            var cards = List.of(fakeCard(9701, 15025844L, me, ZoneType.MONSTER_ZONE, 1), fakeCard(9702, 15025844L, me, ZoneType.MONSTER_ZONE, 3),
                    fakeCard(9703, 15025844L, me, ZoneType.GRAVEYARD, 0));
            YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                    YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "MAIN1",
                    List.of(8000, 8000), List.of(0, 0), List.of(30, 30), List.of(1, 0), cards, List.of(), List.of()), List.of()));
        });
        ask(ctx, 3401, PromptKind.SELECT, "ygocraft.select.banish_materials",
                List.of(choice(9701, "15025844", 3), choice(9702, "15025844", 3), choice(9703, "15025844", 3)));
        ctx.waitTicks(20);
        ctx.takeScreenshot("83_jotl_atmosphere");
        ask(ctx, 3402, PromptKind.OPEN, null, List.of());
    }

    /**
     * Lord of the Tachyon Galaxy : effet du Cimetière pendant une réponse (Counterpunch), Jeton, deux boutons d'un Dragon
     * Dirigeant en main, liste des zones à bloquer (Number 57). Captures 82_.
     */
    private static void ltgySection(ClientGameTestContext ctx) {
        int me = YgoClientNetworking.DUEL.bottomPlayer();
        long counterpunch = 4549095L, redox = 90411554L, token = 31533705L;
        var cards = List.of(fakeCard(9501, counterpunch, me, ZoneType.GRAVEYARD, 0), fakeCard(9502, redox, me, ZoneType.HAND, -1),
                fakeCard(9503, token, me, ZoneType.MONSTER_ZONE, 2));
        var base = YgoClientNetworking.DUEL.view();
        ctx.runOnClient(mc -> {
            screen(mc).testClearOverlays();
            YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                    YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "BATTLE",
                    List.of(8000, 8000), List.of(1, 0), List.of(30, 30), List.of(1, 0), cards, List.of(), List.of()), List.of()));
        });
        ask(ctx, 3201, PromptKind.RESPOND, null, List.of(choice(9501, "grave_punch#grave", 0)));
        ctx.waitTicks(20);
        ctx.takeScreenshot("82_ltgy_cimetiere_en_reponse");
        if (!ctx.computeOnClient(mc -> screen(mc).testButtonKeys()).contains("ygocraft.ui.action.activate_from_gy"))
            throw new AssertionError("Counterpunch : pas de bouton du Cimetière en réponse : "
                    + ctx.computeOnClient(mc -> screen(mc).testButtonKeys()));
        ask(ctx, 3202, PromptKind.OPEN, null, List.of(choice(9502, "ruler#rise", 0), choice(9502, "ruler#discard", 0)));
        ctx.runOnClient(mc -> screen(mc).testClickCard(9502));
        ctx.waitTicks(20);
        ctx.takeScreenshot("82_ltgy_dragon_deux_boutons");
        var keys = ctx.computeOnClient(mc -> screen(mc).testButtonKeys());
        if (!keys.contains("ygocraft.ui.action.activate.ruler#rise") || !keys.contains("ygocraft.ui.action.activate.ruler#discard"))
            throw new AssertionError("Redox : " + keys);
        var zones = new java.util.ArrayList<String>();
        for (String side : new String[]{"mine", "theirs"}) for (int z = 1; z <= 5; z++) zones.add("ygocraft.option.zone." + side + "." + z);
        for (String side : new String[]{"mine", "theirs"}) for (int z = 1; z <= 5; z++) zones.add("ygocraft.option.spell_zone." + side + "." + z);
        ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(optionPrompt(3203, "ygocraft.select.block_any_zone", zones)));
        ctx.waitTicks(10);
        ctx.takeScreenshot("82_ltgy_vingt_zones");
        ask(ctx, 3204, PromptKind.OPEN, null, List.of());
    }

    /**
     * Cartes récentes vues par un joueur : effet du Cimetière, deux boutons, longue liste d'options, Matériels Xyz,
     * Invocation depuis la main, longs textes. Chaque bouton attendu doit exister ; les captures 80_ montrent la lisibilité.
     */
    private static void newCardsSection(ClientGameTestContext ctx) {
        var gy = ZoneType.GRAVEYARD;
        var mz = ZoneType.MONSTER_ZONE;
        var hand = ZoneType.HAND;
        int me = YgoClientNetworking.DUEL.bottomPlayer(), opp = 1 - me;
        long general = 17502671L, destroyer = 56174248L, excalibur = 60645181L, galaxy = 66523544L, baaple = 49374988L,
                uniflora = 36318200L, beaver = 32452818L, slifer = 10000020L;
        var cards = new java.util.ArrayList<>(List.of(
                fakeCard(9301, general, me, gy, 0), fakeCard(9302, destroyer, me, gy, 1), fakeCard(9303, beaver, me, gy, 2),
                fakeCard(9311, excalibur, me, mz, 1), fakeCard(9312, galaxy, me, mz, 3), fakeCard(9313, beaver, opp, mz, 2),
                fakeCard(9314, slifer, me, mz, 4),
                new CardView(9321, beaver, me, ZoneType.OVERLAY, 9311, null, true, 0, 0),
                new CardView(9322, general, me, ZoneType.OVERLAY, 9311, null, true, 0, 0),
                fakeCard(9331, baaple, me, hand, -1), fakeCard(9332, uniflora, me, hand, -1), fakeCard(9333, destroyer, me, hand, -1),
                fakeCard(9341, excalibur, me, ZoneType.EXTRA_DECK, 0)));
        var base = YgoClientNetworking.DUEL.view();
        var markers = List.of(new com.ygocraft.engine.state.DuelView.Marker(9332, com.ygocraft.engine.state.DuelView.Marker.PROCEDURE,
                        com.ygocraft.engine.state.DuelView.Marker.PICK_OWN),
                new com.ygocraft.engine.state.DuelView.Marker(9302, com.ygocraft.engine.state.DuelView.Marker.PROCEDURE,
                        com.ygocraft.engine.state.DuelView.Marker.PICK_OWN),
                new com.ygocraft.engine.state.DuelView.Marker(9311, com.ygocraft.engine.state.DuelView.Marker.MATERIALS, 2));
        ctx.runOnClient(mc -> {
            screen(mc).testClearOverlays();
            YgoClientNetworking.DUEL.apply(new com.ygocraft.core.protocol.Message.DuelSnapshot(YgoClientNetworking.DUEL.duelId(),
                    YgoClientNetworking.DUEL.seq(), new com.ygocraft.engine.state.DuelView(base.viewer(), 3, me, "MAIN1",
                    List.of(8000, 8000), List.of(3, 1), List.of(30, 30), List.of(1, 0), cards, List.of(), markers), List.of()));
        });
        var sent = ctx.computeOnClient(mc -> screen(mc).testCaptureSends());
        var effects = List.of(choice(9301, "activate", 0), choice(9311, "gust#draw", 0), choice(9311, "gust#revive", 0),
                choice(9312, "activate", 0));
        ask(ctx, 3001, PromptKind.OPEN, null, effects);
        ctx.waitTicks(40);                                  // illustrations

        // effet du Cimetière : clic sur la carte dans la pile, puis bouton en bas à gauche
        ctx.runOnClient(mc -> screen(mc).testClickZone(true, gy));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> screen(mc).testClickSelect(9301));
        ctx.waitTicks(10);
        ctx.takeScreenshot("80_cimetiere_pile");
        ctx.runOnClient(mc -> screen(mc).testClosePile());
        ctx.waitTicks(10);
        ctx.takeScreenshot("80_cimetiere_bouton_en_bas");

        // carte à deux boutons, avec ses Matériels
        ctx.runOnClient(mc -> screen(mc).testClickCard(9311));
        ctx.waitTicks(10);
        ctx.takeScreenshot("80_deux_boutons_xyz");
        var keys = ctx.computeOnClient(mc -> screen(mc).testButtonKeys());
        for (String k : List.of("ygocraft.ui.action.activate.gust#draw", "ygocraft.ui.action.activate.gust#revive",
                "ygocraft.ui.action.materials", "ygocraft.ui.action.position"))
            if (!keys.contains(k)) throw new AssertionError("Bouton absent : " + k + " (" + keys + ")");
        press(ctx, "ygocraft.ui.action.materials");
        ctx.runOnClient(mc -> screen(mc).testClickSelect(9322));
        ctx.waitTicks(10);
        ctx.takeScreenshot("80_materiels_xyz");
        ctx.runOnClient(mc -> screen(mc).testClosePile());

        // Invocation par procédure depuis la main ; long nom et long texte
        ctx.runOnClient(mc -> screen(mc).testClickCard(9332));
        ctx.waitTicks(10);
        ctx.takeScreenshot("80_invocation_depuis_la_main");
        press(ctx, "ygocraft.ui.action.special_summon");
        ctx.waitTicks(10);
        ctx.takeScreenshot("80_procedure_choix");
        press(ctx, "ygocraft.ui.cancel");
        for (int uid : new int[]{9331, 9314, 9312}) {
            ctx.runOnClient(mc -> screen(mc).testClickCard(uid));
            ctx.waitTicks(20);
            ctx.takeScreenshot("80_texte_long_" + uid);
        }
        expectSent(sent, 0);

        // longues listes d'options : noms de cartes (dont les plus longs) et attributs
        ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(optionPrompt(3002, "ygocraft.select.declare_name",
                java.util.stream.Stream.of(general, destroyer, excalibur, galaxy, baaple, uniflora, beaver, slifer, 29515122L,
                        56910167L, 9161357L, 1828513L).map(id -> "card:" + id).toList())));
        ctx.waitTicks(10);
        ctx.takeScreenshot("80_declarer_un_nom");
        ctx.runOnClient(mc -> screen(mc).testClickFirstOption());
        ctx.runOnClient(mc -> YgoClientNetworking.DUEL.apply(optionPrompt(3003, "ygocraft.select.declare_type", java.util.Arrays
                .stream(com.ygocraft.engine.card.MonsterRace.values())
                .map(r -> "ygocraft.race." + r.name().toLowerCase(java.util.Locale.ROOT)).toList())));
        ctx.waitTicks(10);
        ctx.takeScreenshot("80_declarer_un_type");
        ctx.runOnClient(mc -> screen(mc).testClickFirstOption());
        // choix de résolution à titre long
        ask(ctx, 3004, PromptKind.SELECT, "ygocraft.select.painful_choice",
                List.of(choice(9331, Long.toString(baaple), 1), choice(9332, Long.toString(uniflora), 1)));
        ctx.takeScreenshot("80_titre_long");
        ctx.runOnClient(mc -> screen(mc).testClearOverlays());
    }
}
