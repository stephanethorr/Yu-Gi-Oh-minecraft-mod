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

            // Classeur offert à la bienvenue → clic droit (simulé côté serveur) → écran de collection
            boolean hasBinder = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst()
                    .getInventory().contains((java.util.function.Predicate<net.minecraft.world.item.ItemStack>)
                            s -> s.getItem() == com.ygocraft.mod.item.YgoItems.BINDER));
            if (!hasBinder) throw new AssertionError("Le Classeur n'a pas été offert à la bienvenue");
            world.getServer().runOnServer(server ->
                    com.ygocraft.mod.collection.CollectionService.openFor(server.getPlayerList().getPlayers().getFirst()));
            ctx.waitForScreen(com.ygocraft.mod.client.screen.BinderScreen.class);
            ctx.waitTicks(80);                                   // téléchargement des miniatures
            ctx.takeScreenshot("00b_classeur");
            int collected = ctx.computeOnClient(mc ->
                    ((com.ygocraft.mod.client.screen.BinderScreen) mc.gui.screen()).page().totalCards());
            if (collected != 27) throw new AssertionError("Le Classeur affiche " + collected + " cartes au lieu de 27");
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.BinderScreen) mc.gui.screen()).testSearch("a"));
            ctx.waitTicks(20);
            ctx.runOnClient(mc -> ((com.ygocraft.mod.client.screen.BinderScreen) mc.gui.screen()).testSearch(""));
            ctx.waitTicks(10);
            testBinderSortAndFilters(ctx);
            ctx.setScreen(() -> null);

            world.getServer().runOnServer(server ->
                    DuelManager.get().startBotDuel(server.getPlayerList().getPlayers().getFirst()));
            ctx.waitForScreen(DuelScreen.class);
            ctx.waitTicks(20);
            ctx.takeScreenshot("01_duel_ouvert");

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
            var log = YgoClientNetworking.DUEL.eventLog();
            boolean attacked = log.subList(Math.min(logBefore, log.size()), log.size()).stream().anyMatch(ev ->
                    ev instanceof com.ygocraft.engine.event.DuelEvent.AttackDeclared a && a.attackerUid() == attacker);
            if (!attacked) throw new AssertionError("L'attaque par glisser-déposer n'a pas été déclarée (erreur : "
                    + YgoClientNetworking.DUEL.lastErrorKey() + ")");

            if (YgoClientNetworking.DUEL.lastErrorKey() != null)
                System.out.println("[YGOCraft test] dernière erreur affichée : " + YgoClientNetworking.DUEL.lastErrorKey());
        }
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

    private static List<CardView> myAttackers(int me) {
        return YgoClientNetworking.DUEL.view().cards().stream()
                .filter(c -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == me
                        && c.position() == com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK).toList();
    }

    private static void summonAnyMonster(ClientGameTestContext ctx, int me) {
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
    private static void waitForOurTurn(ClientGameTestContext ctx) {
        for (int i = 0; i < 20 * 120; i++) {
            var p = YgoClientNetworking.DUEL.prompt();
            if (YgoClientNetworking.DUEL.closed() != null) return;
            if (p != null && p.kind() == PromptKind.OPEN) return;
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

    // ============================================================== Classeur : tri et filtres combinables

    private static com.ygocraft.mod.client.screen.BinderScreen binder(net.minecraft.client.Minecraft mc) {
        return (com.ygocraft.mod.client.screen.BinderScreen) mc.gui.screen();
    }

    private static void clickBinder(ClientGameTestContext ctx, String key) {
        boolean ok = ctx.computeOnClient(mc -> binder(mc).testClick(key));
        if (!ok) throw new AssertionError("Bouton du Classeur introuvable : " + key);
        ctx.waitTicks(8);                                   // aller-retour serveur
    }

    private static void assertBinderLayout(ClientGameTestContext ctx, String when) {
        List<String> problems = ctx.computeOnClient(mc -> binder(mc).testLayoutProblems());
        System.out.println("[YGOCraft test] mise en page du Classeur (" + when + ") : " + (problems.isEmpty() ? "OK" : problems));
        if (!problems.isEmpty()) throw new AssertionError("Mise en page du Classeur (" + when + ") : " + problems);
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
        clickBinder(ctx, "filters");
    }
}
