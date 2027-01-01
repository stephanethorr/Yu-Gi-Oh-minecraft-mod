package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.core.protocol.Message.DuelActionMsg;
import com.ygocraft.core.protocol.Message.DuelClosed;
import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonRules;
import com.ygocraft.core.settings.ClientSettings;
import com.ygocraft.mod.client.data.ClientCardData;
import com.ygocraft.mod.client.data.ClientCardData.CardInfo;
import com.ygocraft.mod.client.duel.ClientDuelState;
import com.ygocraft.mod.client.duel.DuelLayout;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.duel.ResponsePrompt;
import com.ygocraft.mod.client.duel.ResponsePrompt.PromptUi;
import com.ygocraft.mod.client.image.ClientImages;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Écran de duel (dessiné entièrement par le mod, pas un menu de coffre).
 * Tout l'état vient de {@link ClientDuelState} (instantanés serveur) ; l'écran n'applique aucune
 * règle : il propose des actions, le serveur valide et renvoie une erreur claire si besoin.
 *
 * Interaction : clic sur une carte → panneau de détail + boutons d'action contextuels.
 * Invocation Sacrifice / ciblage / attaque → mode de sélection (les choix valides brillent) → Confirmer.
 */
public final class DuelScreen extends Screen {
    // couleurs ARGB (l'alpha est obligatoire)
    private static final int TEXT = Theme.TEXT, DIM = Theme.DIM, GOLD = Theme.GOLD, RED = Theme.RED, GREEN = Theme.GREEN, BACK = 0xFF5A3A1E;

    private enum Mode { IDLE, TRIBUTES, TARGETS, ATTACK, DISCARD, SELECT, EXTRA_VIEW, MATERIALS, PENDULUM, PENDULUM_ZONE, PILE_VIEW }

    private record UiButton(Rect rect, Component label, Runnable onClick) {
        /** Couleur selon l'action : lapis = ce qui fait avancer le duel, ocre = abandonner. */
        Theme.Style style() {
            return switch (keyOf(label)) {
                case "ygocraft.ui.surrender", "ygocraft.ui.surrender_confirm" -> Theme.Style.DANGER;
                case "ygocraft.prompt.next_phase", "ygocraft.prompt.confirm", "ygocraft.prompt.choose_card", "ygocraft.prompt.activate",
                     "ygocraft.ui.action.summon", "ygocraft.ui.action.attack", "ygocraft.ui.back_to_choice" -> Theme.Style.MAIN;
                default -> Theme.Style.STD;
            };
        }
    }

    private static String keyOf(Component label) {
        return label.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "";
    }

    private final ClientDuelState duel = YgoClientNetworking.DUEL;
    private ClientSettings settings = ClientSettings.DEFAULT;          // relu à chaque image (config/ygocraft/client.json)
    private final SplittableRandom rng = new SplittableRandom();
    private final Map<Integer, Rect> cardRects = new LinkedHashMap<>();
    private final List<UiButton> buttons = new ArrayList<>();
    private DuelLayout layout;
    private int actionTop;                      // haut des boutons d'action (le détail s'arrête au-dessus)

    private int selectedUid = -1, hoveredUid = -1;
    private Mode mode = Mode.IDLE;
    private final List<Integer> picks = new ArrayList<>();
    private Set<Integer> pickable = Set.of();
    private int pickMin, pickMax;
    private boolean ownFieldWithoutPick;                 // Kaiju : confirmer sans rien = sur son Terrain
    /** Reçoit une COPIE des choix : la sélection est effacée avant l'envoi (bug corrigé : on envoyait une liste vide). */
    private java.util.function.Consumer<List<Integer>> onPicksConfirmed = chosen -> {};
    private boolean confirmSurrender;
    private final com.ygocraft.mod.client.replay.ReplayControls replayControls = new com.ygocraft.mod.client.replay.ReplayControls();
    private final float[] displayedLp = {-1, -1};     // LP affichés (animés vers la vraie valeur)
    private int startLp = 8000;
    private int autoPassSeq = -1, promptSeq = -1;
    private int detailUid = -1, detailScroll, detailMaxScroll;     // défilement du panneau de détail
    private int historyScroll;                                       // lignes remontées dans l'historique
    private Rect historyRect;
    private long promptReceivedAt;
    private long autoPassAt;

    public DuelScreen() { super(Component.translatable("ygocraft.ui.duel.title")); }

    @Override
    protected void init() {
        layout = new DuelLayout(width, height);
        // recherche des longues listes d'options (Type, nom de carte…) : dessinée à la main, au-dessus du panneau
        optionSearch = new net.minecraft.client.gui.components.EditBox(font, 0, 0, 160, 14, Component.translatable("ygocraft.ui.option_search"));
        optionSearch.setHint(Component.translatable("ygocraft.ui.option_search"));
        optionSearch.setResponder(text -> optionScroll = 0);
        optionSearch.visible = false;
        addWidget(optionSearch);
    }
    @Override public boolean isPauseScreen() { return false; }          // le serveur intégré doit continuer (bot, délais)
    /** Un spectateur qui ferme l'écran le signale : le serveur n'arrête que les observations à distance (API). */
    @Override public void onClose() {
        if (duel.isReplay()) { com.ygocraft.mod.client.replay.ReplayPlayback.stop(); super.onClose(); return; }
        if (duel.isSpectator() && duel.duelId() != null && duel.closed() == null && testSent == null)
            YgoClientNetworking.send(new DuelActionMsg(duel.duelId(), duel.seq(), new Action.Surrender()));
        super.onClose();
    }

    @Override public boolean shouldCloseOnEsc() { return true; }         // rouvert automatiquement quand on doit agir

    // =========================================================================== rendu

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // mur du tombeau, ou « transparent » (réglage) : le monde reste visible derrière un léger voile
        if (transparent()) g.fill(0, 0, width, height, 0x38000000); else Theme.wall(g, width, height);
    }

    private boolean transparent() { return com.ygocraft.mod.client.ClientConfig.current().transparentDuel(); }

    /**
     * Touche « Défier » (R par défaut) : retour à la réalité — l'écran se ferme, le duel continue (ni arrêt ni pause) ;
     * la même touche y ramène ({@link DuelAwayHud}).
     */
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        boolean typing = optionSearch != null && optionSearch.isFocused();
        if (!typing && duel.closed() == null && com.ygocraft.mod.client.challenge.ChallengeKeys.challenge != null
                && com.ygocraft.mod.client.challenge.ChallengeKeys.challenge.matches(event)) {
            DuelAwayHud.leave(net.minecraft.client.Minecraft.getInstance());
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        settings = com.ygocraft.mod.client.ClientConfig.current();
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        ClientImages.get().tickRenderThread();          // uploads GPU bornés (quelques images par image)
        if (layout != null && actionTop == 0) actionTop = actionBase();
        buttons.clear();
        inlineIcons.clear();
        optionPrompt = null;
        cardRects.clear();
        DuelView v = duel.view();
        if (v == null || layout == null) {
            g.centeredText(font, Component.translatable("ygocraft.ui.duel.loading"), width / 2, height / 2, TEXT);
            return;
        }
        int me = duel.bottomPlayer(), opp = 1 - me;
        drawTable(g);
        drawSlots(g);
        drawBlockedZones(g, v, me);
        for (int z : legalZones()) Theme.frame(g, layout.slot(true, ZoneType.MONSTER_ZONE, z), GREEN);
        layoutCards(v, me);
        consumeEvents();
        hoveredUid = -1;
        for (Map.Entry<Integer, Rect> e : cardRects.entrySet()) if (e.getValue().contains(mouseX, mouseY)) hoveredUid = e.getKey();
        // la carte survolée / sélectionnée est dessinée en dernier (par-dessus les autres)
        List<CardView> shown = showingPartnerHand(v)
                ? java.util.stream.Stream.concat(v.cards().stream(), duel.partnerHand().stream()).toList() : v.cards();
        for (CardView c : shown) if (c.uid() != hoveredUid && c.uid() != selectedUid) drawCard(g, c, cardRects.get(c.uid()));
        for (CardView c : shown) if (c.uid() == selectedUid && c.uid() != hoveredUid) drawCard(g, c, cardRects.get(c.uid()));
        for (CardView c : shown) if (c.uid() == hoveredUid) drawCard(g, c, cardRects.get(c.uid()));
        drawPiles(g, v, me, opp);
        drawHeader(g, v, me, opp);
        drawChain(g, v);
        drawHistory(g, v);
        drawDetail(g);
        actionTop = actionBase();
        drawPromptAndActions(g, v, me);
        if (optionPrompt != null && optionFolded()) {
            Rect box = layout.promptBox;
            buttons.add(new UiButton(new Rect(box.x() + 3, box.y() + box.h() - 21, box.w() - 6, 16),
                    Component.translatable("ygocraft.ui.back_to_choice"), () -> { if (mode == Mode.PILE_VIEW) endPick(); optionFoldedSeq = -1; }));
        }
        drawButtons(g, mouseX, mouseY);
        for (OptionIcon ic : inlineIcons) drawOptionIcon(g, ic);
        com.ygocraft.mod.client.tutorial.TutorialOverlay.draw(g, font, duel, layout.oppHand, height);
        g.nextStratum();                                 // effets du duel : sur le terrain, sous les panneaux
        duelFx.draw(g);
        if (panelOpen()) {
            g.nextStratum();
            drawSelectPanel(g, mouseX, mouseY);
            drawPanelDetail(g, mouseX, mouseY);          // effet, ATK…
        }
        if (optionPrompt != null && !optionFolded()) {
            g.nextStratum();
            drawOptionPanel(g, mouseX, mouseY, partialTick);
        } else if (optionSearch.visible) {
            optionSearch.visible = false;
            optionSearch.setFocused(false);
        }
        drawReveal(g, mouseX, mouseY);
        if (duel.closed() != null) { g.nextStratum(); drawEnd(g, duel.closed(), me); }
        if (dragging) g.nextStratum();                  // la carte glissée passe au-dessus des textes
        drawDrag(g);
        drawFloating(g);
        drawZoneTooltip(g, mouseX, mouseY);
        g.nextStratum();                                 // pièce / dé par-dessus le terrain et les panneaux
        coinDiceFx.draw(g, font, width / 2, height / 2 - 70, System.currentTimeMillis());
        handleAutoPass();
    }

    /** Suffixe des textures translucides (fond transparent). */
    private String glass() { return transparent() ? "_glass" : ""; }

    /** Emprise de la table : ni panneau ni bouton de colonne ne doit la toucher. */
    private Rect table() {
        Rect bar = layout.phaseBar;
        int x = Math.max(bar.x() - 9, layout.myLp.x() + layout.myLp.w() + 2), y = Math.max(0, layout.oppHand.y() - 6);
        return new Rect(x, y, 2 * bar.x() + bar.w() - 2 * x, Math.min(height, layout.myHand.y() + layout.cardH + 3) - y);
    }

    /** Tests client : panneaux et boutons des colonnes hors de l'écran, sur la table ou l'un sur l'autre. */
    public List<String> testLayoutProblems() {
        List<DiskFrame.Box> boxes = new ArrayList<>();
        boxes.add(new DiskFrame.Box("table", table()));
        boxes.add(new DiskFrame.Box("LP adverses", layout.oppLp));
        boxes.add(new DiskFrame.Box("mes LP", layout.myLp));
        for (UiButton b : buttons) boxes.add(new DiskFrame.Box("bouton " + b.label().getString(), b.rect()));
        return DiskFrame.problems(font, width, height, new Rect(0, 0, width, height), boxes);
    }

    /** Table de grès (ou son cadre seul, en fond transparent), bande centrale des phases et œil gravé. */
    private void drawTable(GuiGraphicsExtractor g) {
        Rect bar = layout.phaseBar, t = table();
        int x = t.x(), y = t.y(), w = t.w(), h = t.h();
        if (!transparent()) g.fill(x + 3, y + 3, x + w + 3, y + h + 3, 0x70000000);
        Theme.sprite(g, "table" + glass(), x, y, w, h);
        Theme.sprite(g, "band" + glass(), bar.x(), bar.y(), bar.w(), bar.h());
        int k = iconScale(), ew = 22 * k, eh = 16 * k;
        Theme.sprite(g, "eye" + glass(), bar.x() + (bar.w() - ew + k) / 2, bar.y() + (bar.h() - eh) / 2, ew, eh);
    }

    /** Pictogrammes agrandis en pixels entiers quand les cartes sont grandes (échelle d'interface 1 ou 2). */
    private int iconScale() { return Math.max(1, layout.cardW / 22); }

    /** Textes posés sur les cartes et cartouches des phases : doublés quand les cartes sont très grandes (échelle 1). */
    private int textScale() { return Math.max(1, iconScale() / 2); }

    private void drawSlots(GuiGraphicsExtractor g) {
        for (var e : layout.slots().entrySet()) {
            Rect r = e.getValue();
            // pictogramme dans les zones spéciales (visible tant qu'elles sont vides) ; nom complet dessous s'il tient, sinon au survol
            String zone = zoneIcon(e.getKey());
            Theme.sprite(g, ("banished".equals(zone) || "extra_zone".equals(zone) ? "slot_" + zone : "slot") + glass(), r.x(), r.y(), r.w(), r.h());
            if (zone == null) continue;
            int color = "banished".equals(zone) ? 0xFFC79BDC : "extra_zone".equals(zone) ? GOLD : transparent() ? 0xFFE6CB92 : 0xFF4A3216;
            int k = iconScale(), ix = r.x() + (r.w() - 7 * k) / 2;
            Component name = zoneName(zone);
            boolean named = font.width(name) <= r.w() - 6;
            int iy = r.y() + (r.h() - 7 * k - (named ? 12 : 0)) / 2;
            Theme.sprite(g, "icon_" + zone, ix, iy, 7 * k, 7 * k, color);
            if (named) g.text(font, name, r.x() + (r.w() - font.width(name)) / 2, iy + 7 * k + 4, color, false);
        }
    }

    /** Pictogramme d'une zone spéciale ({@code null} : zone Monstre ou Magie / Piège ordinaire, Deck). */
    private static String zoneIcon(DuelLayout.Slot slot) {
        return switch (slot.zone()) {
            case GRAVEYARD -> "graveyard";
            case BANISHED -> "banished";
            case FIELD_ZONE -> "field";
            case EXTRA_DECK -> "extra";
            case MONSTER_ZONE -> slot.index() >= DuelLayout.EMZ_LEFT ? "extra_zone" : null;
            // zones Pendule à part, après les 5 zones Magie-Piège (Master Rule 3)
            case SPELL_TRAP_ZONE -> slot.index() >= PlayerState.PENDULUM_LEFT ? "pendulum" : null;
            default -> null;
        };
    }

    private static Component zoneName(String zone) { return Component.translatable("ygocraft.ui.zone." + ("extra_zone".equals(zone) ? "emz" : zone)); }

    /** Nom de la zone vide survolée (les petites cases n'ont qu'un pictogramme). */
    private void drawZoneTooltip(GuiGraphicsExtractor g, int mx, int my) {
        if (hoveredUid >= 0 || panelOpen() || dragging || duel.closed() != null || optionPrompt != null) return;
        for (var e : layout.slots().entrySet()) {
            if (!e.getValue().contains(mx, my)) continue;
            String zone = zoneIcon(e.getKey());
            if (zone != null) g.setTooltipForNextFrame(font, zoneName(zone), mx, my);
            return;
        }
    }

    /** Zones Monstre inutilisables (Ground Collapse, Dimensionhole) : fond rouge et croix. */
    private void drawBlockedZones(GuiGraphicsExtractor g, DuelView v, int me) {
        for (DuelView.Marker m : v.markers()) {
            if (!m.key().equals(DuelView.BLOCKED_ZONES)) continue;
            for (int bit = 0; bit < 22; bit++) {
                if ((m.value() >> bit & 1) == 0 || bit >= 10 && bit < 20) continue;      // 10-19 : Magie/Piège ; 20-21 : zones Extra
                Rect r = bit < 10 ? layout.slot(bit / 5 == me, ZoneType.MONSTER_ZONE, bit % 5)
                        : layout.slot(true, ZoneType.MONSTER_ZONE, DuelLayout.EMZ_LEFT + (me == 0 ? bit - 20 : 21 - bit));
                g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0x60A01818);
                g.outline(r.x(), r.y(), r.w(), r.h(), RED);
                g.centeredText(font, "\u2716", r.x() + r.w() / 2, r.y() + r.h() / 2 - 4, RED);
            }
        }
    }

    /** Position de chaque carte visible : zones de terrain, mains (éventail), dessus du cimetière / bannies. */
    private void layoutCards(DuelView v, int me) {
        for (int p = 0; p < 2; p++) {
            boolean mine = p == me;
            int player = p;
            List<CardView> hand = mine && showingPartnerHand(v) ? duel.partnerHand()
                    : v.cards().stream().filter(c -> c.zone() == ZoneType.HAND && c.controller() == player)
                    .sorted(Comparator.comparingInt(CardView::uid)).toList();
            for (int i = 0; i < hand.size(); i++) cardRects.put(hand.get(i).uid(), layout.handCard(mine, i, hand.size()));
            v.cards().stream().filter(c -> c.zone() == ZoneType.DECK && c.controller() == player)   // Decks retournés
                    .findFirst().ifPresent(top -> cardRects.put(top.uid(), layout.slot(mine, ZoneType.DECK, 0)));
            for (ZoneType pile : List.of(ZoneType.GRAVEYARD, ZoneType.BANISHED)) {
                v.cards().stream().filter(c -> c.zone() == pile && c.controller() == player)
                        .max(Comparator.comparingInt(CardView::sequence))      // dessus = dernière carte envoyée
                        .ifPresent(top -> cardRects.put(top.uid(), layout.slot(mine, pile, 0)));
            }
        }
        for (CardView c : v.cards()) {
            if (!c.zone().isOnField()) continue;
            Rect slot = layout.slot(c.controller() == me, c.zone(), c.zone() == ZoneType.FIELD_ZONE ? 0 : c.sequence());
            if (slot != null) cardRects.put(c.uid(), slot);
        }
    }

    private void drawCard(GuiGraphicsExtractor g, CardView c, Rect r) {
        if (r == null) return;
        r = animated(c, r);
        // Effet de survol : la carte se soulève (surtout en main), grossit un peu et projette une ombre.
        boolean hovered = c.uid() == hoveredUid, selected = c.uid() == selectedUid;
        if (hovered || selected) {
            int lift = c.zone() == ZoneType.HAND ? (hovered ? layout.cardH / 5 : layout.cardH / 10) : (hovered ? 2 : 0);
            int grow = hovered ? 3 : 1;
            r = new Rect(r.x() - grow, r.y() - grow - lift, r.w() + 2 * grow, r.h() + 2 * grow);
            g.fill(r.x() + 3, r.y() + 5, r.x() + r.w() + 3, r.y() + r.h() + 5, 0x70000000);
        }
        Rect portrait = r;
        boolean sideways = c.zone() == ZoneType.MONSTER_ZONE && c.position() != null && c.position().isDefense();
        if (sideways) r = new Rect(r.x() + (r.w() - r.h()) / 2, r.y() + (r.h() - r.w()) / 2, r.h(), r.w());
        boolean showFace = !c.hidden();
        if (!showFace) {
            drawCardBack(g, r, c.controller());
        } else {
            CardInfo info = info(c.cardId());
            ClientImages.CardTexture tex = ClientImages.small(c.cardId());
            if (tex != null) {
                // vraie carte (scan) ; en position de défense, tournée de 90°
                if (sideways) {
                    g.pose().pushMatrix();
                    g.pose().translate(portrait.x() + portrait.w() / 2f, portrait.y() + portrait.h() / 2f);
                    g.pose().rotate((float) (-Math.PI / 2));
                    g.pose().translate(-portrait.w() / 2f, -portrait.h() / 2f);
                    blitScaled(g, tex, 0, 0, portrait.w(), portrait.h());
                    g.pose().popMatrix();
                } else {
                    blitScaled(g, tex, r.x(), r.y(), r.w(), r.h());
                }
            } else {
                // repli immédiat pendant le téléchargement : cadre coloré + nom
                g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), frameColor(info));
                g.fill(r.x() + 2, r.y() + 10, r.x() + r.w() - 2, r.y() + r.h() - 10, 0x66000000);
                String name = info == null ? "#" + c.cardId() : info.name();
                g.text(font, font.plainSubstrByWidth(name, r.w() - 3), r.x() + 2, r.y() + 1, 0xFF000000, false);
            }
            if (c.zone() == ZoneType.MONSTER_ZONE) {
                // la stat qui compte dans la position actuelle (ATK en attaque, DEF en défense), colorée si modifiée
                boolean def = c.position() != null && c.position().isDefense();
                int shown = def ? c.def() : c.atk(), printed = info == null || !info.isMonster() ? shown : def ? info.def() : info.atk();
                int color = shown > printed ? GREEN : shown < printed ? RED : TEXT;
                statLabel(g, String.valueOf(shown), r, color);
            } else if (info != null && info.isMonster() && r.w() >= 36) {
                statLabel(g, String.valueOf(info.atk()), r, TEXT);
            }
            if (c.zone().isOnField() && !c.faceUp()) {
                // Carte POSÉE (face verso) : seul son propriétaire la voit, assombrie et marquée clairement.
                // L'adversaire, lui, ne reçoit que le dos de la carte (filtrage côté serveur).
                g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0x99301A0A);
                g.outline(r.x(), r.y(), r.w(), r.h(), 0xFFB5651D);
                // posé sur la carte, jamais plus large qu'elle
                Theme.tag(g, font, Component.translatable("ygocraft.ui.set_card").getString(), r.x(), r.y() + (sideways ? r.h() : r.h() / 2 + 5),
                        r.w(), 0xFFFFB050, false, textScale());
            }
        }
        if (c.zone().isOnField() && c.faceUp()) drawMarkers(g, c, r);
        boolean highlight = highlighted().contains(c.uid());
        boolean picked = picks.contains(c.uid());
        if (picked) Theme.frame(g, r, 0xFF4BE07A);
        else if (highlight) glow(g, r);
        if (hovered) {                                                   // halo lumineux au survol
            Theme.frame(g, r, 0xFFFFF2C0);
        } else if (selected) {
            Theme.frame(g, r, Theme.LAPIS);
        }
    }

    /** Carte jouable : liseré qui passe de l'or au blanc, coins marqués. */
    private static void glow(GuiGraphicsExtractor g, Rect r) {
        int b = (int) (110 + 90 * Math.sin(System.currentTimeMillis() / 180.0));
        Theme.frame(g, r, 0xFFFFD000 | b);
        for (int x : new int[]{r.x() - 2, r.x() + r.w()}) for (int y : new int[]{r.y() - 2, r.y() + r.h()}) g.fill(x, y, x + 2, y + 2, 0xFFFFF3C4);
    }


    // =========================================================================== marqueurs (tours restants, compteurs)

    /**
     * Pastilles en haut de la carte (informations publiques du serveur) : « 3T » = tours restants, « ⚔T5 » = ne peut
     * pas attaquer jusqu'au tour 5, « ✝T6 » = détruite à la fin du tour 6, « ×2 » = compteur. Le texte complet est
     * dans le panneau de détail.
     */
    private void drawMarkers(GuiGraphicsExtractor g, CardView c, Rect r) {
        DuelView v = duel.view();
        if (v == null) return;
        int y = r.y() + 1;
        for (DuelView.Marker m : shownMarkers(v, c.uid())) {
            String s = shortMarker(m);
            float scale = Math.min(1f, (r.w() - 4) / (float) (font.width(s) + 6));
            int w = Math.round((font.width(s) + 6) * scale), h = Math.round(11 * scale);
            int x = r.x() + r.w() - w - 1;
            g.fill(x, y, x + w, y + h, 0xE01C1512);
            g.outline(x, y, w, h, markerColor(m));
            g.pose().pushMatrix();
            g.pose().translate(x + 3 * scale, y + 2 * scale);
            g.pose().scale(scale, scale);
            g.text(font, s, 0, 0, markerColor(m), false);
            g.pose().popMatrix();
            y += h + 1;
        }
    }

    /** Marqueurs à montrer : une procédure bloquée pour l'instant n'existe pas pour le joueur. */
    private static List<DuelView.Marker> shownMarkers(DuelView v, int uid) {
        List<DuelView.Marker> all = v.markersOf(uid).stream()                  // les boutons cachés ne se montrent pas
                .filter(m -> !m.key().equals(DuelView.Marker.NO_SUMMON_BUTTON) && !m.key().equals(DuelView.Marker.NO_SET_BUTTON)
                        && !m.key().equals(DuelView.Marker.PENDULUM_SUMMONABLE)).toList();
        return all.stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE_BLOCKED))
                ? all.stream().filter(m -> !m.key().startsWith(DuelView.Marker.PROCEDURE)).toList() : all;
    }

    private boolean marked(int uid, String key) {
        return duel.view().markersOf(uid).stream().anyMatch(m -> m.key().equals(key));
    }

    /** Nom actuel d'une carte renommée, dans la langue des cartes quand la carte de ce nom est connue. */
    private Component renamed(DuelView.Marker m) {
        CardInfo info = m.value() == 0 ? null : info(m.value());
        return Component.literal(info != null ? info.name() : m.key().substring(DuelView.Marker.RENAMED.length()));
    }

    private static String shortMarker(DuelView.Marker m) {
        if (m.key().startsWith(DuelView.Marker.RENAMED)) return "\u270E";
        return switch (m.key()) {
            case DuelView.Marker.TURNS_LEFT -> m.value() + "T";
            case DuelView.Marker.NO_ATTACK_UNTIL -> m.value() == Integer.MAX_VALUE ? "\u2694X" : "\u2694T" + m.value();   // X : tant qu'il reste là
            case DuelView.Marker.DESTROYED_ON -> "\u2620T" + m.value();
            case DuelView.Marker.WIN_AT_END_OF -> "\u231BT" + m.value();
            case DuelView.Marker.DIRECT_ATTACK -> "\u2694LP";
            case DuelView.Marker.ATTACKS_IN_DEFENSE -> "\u2694";
            case DuelView.Marker.GEMINI_ACTIVE -> "\u2726";
            case DuelView.Marker.SYNCHRO_LEVEL -> "\u2605" + m.value();
            case DuelView.Marker.BORROWED_TRIBUTE -> "\u2620";
            case DuelView.Marker.STORM_TRIBUTE -> "\u2694";
            case DuelView.Marker.BORROWED_MATERIAL -> "\u21C4";
            case DuelView.Marker.HAND_MATERIAL -> "\u270B";
            case DuelView.Marker.NO_TRIBUTE -> "0\u2605";
            case DuelView.Marker.NO_NORMAL_SUMMON -> "\u2718";
            case DuelView.Marker.ONE_TRIBUTE -> "1\u2605";
            case DuelView.Marker.PROCEDURE -> "\u2191";
            case DuelView.Marker.PENDULUM_SCALE -> "\u25C8" + m.value();
            case DuelView.Marker.PROCEDURE_BLOCKED, DuelView.Marker.NO_SUMMON_BUTTON, DuelView.Marker.NO_SET_BUTTON, DuelView.Marker.PENDULUM_SUMMONABLE -> "";
            case DuelView.Marker.ONE_FEWER_TRIBUTE -> "-1\u2605";
            case DuelView.Marker.ONE_FEWER_TRIBUTE_SUMMON -> "-" + m.value() + "\u2605";
            case DuelView.Marker.MATERIALS -> "\u25C9" + m.value();
            case "shown_type" -> "Type";
            case "shown_attribute", "shown_new_attribute", "shown_declared" -> "Att.";
            case "shown_ekibyo_left" -> "\u2620" + m.value();
            case "shown_name" -> "\u2718";
            case DuelView.BLOCKED_ZONES -> "\u2716";
            default -> "\u00D7" + m.value();
        };
    }

    private static int markerColor(DuelView.Marker m) {
        return switch (m.key()) {
            case DuelView.Marker.TURNS_LEFT -> 0xFFFFC83D;
            case DuelView.Marker.NO_ATTACK_UNTIL -> 0xFF8AB4FF;
            case DuelView.Marker.DESTROYED_ON -> 0xFFFF6B6B;
            case DuelView.Marker.MATERIALS -> 0xFFFFC83D;
            default -> 0xFF7CE08A;
        };
    }

    /** Lignes complètes pour le panneau de détail (« 2 tour(s) adverse(s) restant(s) »…). */
    private List<Component> markerLines(int uid) {
        DuelView v = duel.view();
        if (v == null) return List.of();
        return shownMarkers(v, uid).stream().map(m -> (Component) (m.key().startsWith(DuelView.Marker.RENAMED)
                ? Component.translatable("ygocraft.ui.marker.renamed", renamed(m))
                : Component.translatable("ygocraft.ui.marker." + m.key(), markerValue(m)))).toList();
    }

    /** Valeur affichée : le nom du Type déclaré (The Regulation of Tribe…), sinon le nombre. */
    private static Object markerValue(DuelView.Marker m) {
        if (m.key().equals("shown_attribute") || m.key().equals("shown_new_attribute"))
            return Component.translatable("ygocraft.attribute." + com.ygocraft.engine.card.Attribute.values()[m.value() - 1].name().toLowerCase(java.util.Locale.ROOT));
        if (m.key().equals("shown_declared")) {                  // Disciple of the Forbidden Spell : masque d'Attributs
            var out = Component.empty();
            for (var a : com.ygocraft.engine.card.Attribute.values()) if ((m.value() >> a.ordinal() & 1) != 0) {
                if (!out.getSiblings().isEmpty()) out.append(", ");
                out.append(Component.translatable("ygocraft.attribute." + a.name().toLowerCase(java.util.Locale.ROOT)));
            }
            return out;
        }
        if (m.key().equals("shown_name")) return optionLabel("card:" + m.value());
        if (m.key().equals(DuelView.BLOCKED_ZONES)) return Integer.bitCount(m.value());
        var races = com.ygocraft.engine.card.MonsterRace.values();
        if (!m.key().equals("shown_type") || m.value() < 1 || m.value() > races.length) return m.value();
        return Component.translatable("ygocraft.race." + races[m.value() - 1].name().toLowerCase(java.util.Locale.ROOT));
    }

    /** Pour les tests : marqueurs affichés sur une carte. */
    public List<String> testMarkers(int uid) {
        DuelView v = duel.view();
        return v == null ? List.of() : shownMarkers(v, uid).stream().map(DuelScreen::shortMarker).toList();
    }
    private void drawPiles(GuiGraphicsExtractor g, DuelView v, int me, int opp) {
        for (int p : new int[]{me, opp}) {
            boolean mine = p == me;
            int seat = p;
            boolean deckTopShown = v.cards().stream().anyMatch(c -> c.zone() == ZoneType.DECK && c.controller() == seat);
            pile(g, layout.slot(mine, ZoneType.DECK, 0), v.deckSizes().get(p), !deckTopShown, p);   // Convulsion of Nature
            pile(g, layout.slot(mine, ZoneType.EXTRA_DECK, 0), v.extraSizes().get(p), true, p);
            long faceUp = v.cards().stream().filter(c -> c.zone() == ZoneType.EXTRA_DECK && c.controller() == seat && c.faceUp()).count();
            Rect ex = layout.slot(mine, ZoneType.EXTRA_DECK, 0);
            if (faceUp > 0 && ex != null) Theme.tag(g, font, "\u2191" + faceUp, ex.x() + ex.w(), ex.y() + 11, ex.w(), GOLD, true, textScale());
            int player = p;
            for (ZoneType pileZone : List.of(ZoneType.GRAVEYARD, ZoneType.BANISHED)) {   // compteur en pastille
                long n = v.cards().stream().filter(c -> c.zone() == pileZone && c.controller() == player).count();
                Rect gr = layout.slot(mine, pileZone, 0);
                if (n > 0 && choosingOnBoard() && v.cards().stream().anyMatch(c -> c.zone() == pileZone && c.controller() == player
                        && pickable.contains(c.uid()))) glow(g, gr);
                if (n > 0) Theme.tag(g, font, String.valueOf(n), gr.x() + gr.w(), gr.y() + gr.h(), gr.w(), pileZone == ZoneType.BANISHED ? 0xFFDDB8F0 : TEXT, true, textScale());
            }
        }
    }

    private void pile(GuiGraphicsExtractor g, Rect r, int count, boolean faceDown, int seat) {
        if (r == null) return;
        if (count > 0 && faceDown) {
            // effet de pile : deux dos décalés
            if (count > 1) drawCardBack(g, new Rect(r.x() + 2, r.y() + 2, r.w(), r.h()), seat);
            drawCardBack(g, r, seat);
        }
        if (count <= 0) return;                                          // zone vide : seul le libellé reste
        Theme.tag(g, font, String.valueOf(count), r.x() + r.w(), r.y() + r.h(), r.w(), TEXT, true, textScale());
    }

    /**
     * Dos de carte. Si le joueur a mis sa propre image ({@code config/ygocraft/card_back.png}), elle est utilisée ;
     * sinon un dos dessiné dans l'esprit des cartes à jouer de duel (cadre brun, vortex ovale) —
     * volontairement pas une copie du dos officiel, qui est une illustration protégée.
     */
    private void drawCardBack(GuiGraphicsExtractor g, Rect r, int seat) {
        boolean mine = !duel.isSpectator() && (seat < 0 || seat == duel.bottomPlayer());
        ClientImages.CardTexture custom = mine ? ClientImages.cardBack() : null;     // image perso : visible par soi seul
        if (custom != null) { blitScaled(g, custom, r.x(), r.y(), r.w(), r.h()); return; }
        SleeveRenderer.draw(g, r, seat < 0 ? com.ygocraft.mod.client.ClientConfig.current().sleeve() : duel.sleeveOf(seat));
    }

    /** Ellipse pleine dessinée par bandes horizontales (2 px). */
    private static void ellipse(GuiGraphicsExtractor g, int cx, int cy, int a, int b, int color) {
        if (a < 1 || b < 1) return;
        for (int dy = -b; dy < b; dy += 2) {
            double t = (dy + 1.0) / b;
            int half = (int) Math.round(a * Math.sqrt(Math.max(0, 1 - t * t)));
            if (half > 0) g.fill(cx - half, cy + dy, cx + half, cy + dy + 2, color);
        }
    }

    private void drawHeader(GuiGraphicsExtractor g, DuelView v, int me, int opp) {
        // 2v2 : « Duelliste actif & partenaire » pour chaque équipe
        drawLpPanel(g, layout.oppLp, duel.campLabel(opp), opp, v, true);
        drawLpPanel(g, layout.myLp, duel.campLabel(me), me, v, false);
        if (v.isTag()) drawPartnerHand(g, v, me);
        drawPhaseChips(g, v);
        if (duel.isReplay()) return;                    // « Quitter » est dans les commandes de relecture
        // abandon (deux clics)
        Rect sur = new Rect(width - 90, 4, 86, 14);
        buttons.add(new UiButton(sur, Component.translatable(confirmSurrender ? "ygocraft.ui.surrender_confirm" : "ygocraft.ui.surrender"),
                () -> { if (confirmSurrender) send(new Action.Surrender()); confirmSurrender = !confirmSurrender; }));
    }

    /**
     * 2v2 : main du partenaire non actif (visible par son équipe, lecture seule) en petites cartes, et nombre de cartes
     * de la main du partenaire adverse.
     */
    private void drawPartnerHand(GuiGraphicsExtractor g, DuelView v, int me) {
        int opp = 1 - me;
        List<CardView> partner = duel.partnerHand();
        // sous les LP adverses ; le détail d'une carte survolée ou choisie passe par-dessus
        Rect col = layout.detailPanel;
        List<net.minecraft.util.FormattedCharSequence> lines = new ArrayList<>(font.split(
                Component.translatable("ygocraft.ui.partner_hand", partner.size()), col.w() - 12));
        int own = lines.size();
        if (v.partnerHandSizes().size() == 2)
            lines.addAll(font.split(Component.translatable("ygocraft.ui.partner_hand_opponent", v.partnerHandSizes().get(opp)), col.w() - 12));
        Theme.panel(g, new Rect(col.x(), col.y(), col.w(), lines.size() * 9 + 38), false, transparent());
        int x = col.x() + 6, y = col.y() + 8 + own * 9, step = Math.min(16, (col.w() - 26) / Math.max(1, partner.size() - 1));
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), x, col.y() + 6 + i * 9 + (i < own ? 0 : 26), DIM, false);
        // bouton : la main du bas montre ma main ou celle du partenaire (lecture seule), toujours accessible au-dessus de mes LP
        buttons.add(new UiButton(new Rect(col.x(), layout.actionArea.y() + layout.actionArea.h() - 16, col.w(), 16), Component.translatable(viewPartnerHand
                ? "ygocraft.ui.view_my_hand" : "ygocraft.ui.view_partner_hand"), () -> viewPartnerHand = !viewPartnerHand));
        for (int i = 0; i < partner.size(); i++) drawCardBack(g, new Rect(x + i * step, y, 14, 20), me);
        partnerHandRects.clear();
        for (int i = 0; i < partner.size(); i++) partnerHandRects.put(partner.get(i).uid(), new Rect(x + i * step, y, 14, 20));
    }

    private final Map<Integer, Rect> partnerHandRects = new HashMap<>();
    /** 2v2 : la main affichée en bas est celle du partenaire (lecture seule : ses cartes n'ont aucune action). */
    private boolean viewPartnerHand;

    private boolean showingPartnerHand(DuelView v) { return viewPartnerHand && v.isTag(); }

    /** Pour les tests : bascule la main affichée en 2v2. */
    public void testTogglePartnerHand() { viewPartnerHand = !viewPartnerHand; }

    /** Pour les tests : nombre de cartes affichées dans la main du partenaire. */
    public int testPartnerHandShown() { return partnerHandRects.size(); }

    /** Étiquette traduite d'une place (niveau du bot : « Expert »), ou chaîne vide. */
    private String seatTag(int seat) {
        List<String> tags = duel.seatTags();
        String tag = seat >= 0 && seat < tags.size() ? tags.get(seat) : "";
        return tag.isEmpty() ? "" : Component.translatable(tag).getString();
    }

    /** Étiquette affichée dans le panneau de LP d'une place (tests). */
    public String testSeatTag(int seat) { return seatTag(seat); }

    /**
     * Panneau de LP « style duel » : cadre doré pour le joueur du tour, nom, grand compteur animé
     * (les LP défilent vers leur nouvelle valeur) et barre de vie qui passe du vert au rouge.
     */
    private void drawLpPanel(GuiGraphicsExtractor g, Rect r, String name, int player, DuelView v, boolean top) {
        int lp = v.lifePoints().get(player);
        float shown = displayedLp[player] < 0 ? lp : displayedLp[player];
        shown += (lp - shown) * 0.12f;                                  // animation du compteur
        if (Math.abs(lp - shown) < 1) shown = lp;
        displayedLp[player] = shown;
        boolean active = player == v.turnPlayer();
        boolean dropping = shown > lp + 1;

        Theme.panel(g, r, active, transparent());
        // niveau du bot : étiquette ocre à droite du nom si elle tient, sinon à la suite du nom
        String tag = seatTag(player);
        int tagW = font.width(tag) + 6, room = r.w() - 12 - (active ? 10 : 0);
        boolean chip = !tag.isEmpty() && room - tagW >= Math.min(font.width(name), 40);
        if (!tag.isEmpty() && !chip) name = name + " " + tag;
        // nom long (2v2 : « A & B ») : réduit d'un tiers au plus, puis coupé
        int nameW = chip ? room - tagW - 2 : room;
        float ns = Math.clamp(nameW / (float) Math.max(1, font.width(name)), 0.66f, 1f);
        g.pose().pushMatrix();
        g.pose().translate(r.x() + 6, r.y() + 5 + 3.5f * (1 - ns));
        g.pose().scale(ns, ns);
        g.text(font, font.plainSubstrByWidth(name, (int) (nameW / ns)), 0, 0, active ? GOLD : DIM, true);
        g.pose().popMatrix();
        if (chip) {
            int cx = r.x() + 6 + room - tagW;
            g.fill(cx, r.y() + 4, cx + tagW, r.y() + 14, Theme.OCHRE);
            g.text(font, tag, cx + 3, r.y() + 5, 0xFFFFF0DC, false);
        }
        if (active) Theme.sprite(g, "icon_turn", r.x() + r.w() - 12, r.y() + 5, 7, 7, GOLD);

        // compteur en double taille
        g.pose().pushMatrix();
        g.pose().translate(r.x() + 6, r.y() + 15);
        g.pose().scale(2f, 2f);
        g.text(font, String.valueOf(Math.round(shown)), 0, 0, dropping ? RED : 0xFFFFF6DF, true);
        g.pose().popMatrix();
        if (8 + 2 * font.width(String.valueOf(Math.round(shown))) < r.w() - 18) g.text(font, "LP", r.x() + r.w() - 17, r.y() + 20, Theme.GOLD_DARK, true);

        // vie restante en gemmes (proportion des LP de départ) : turquoise, puis or, puis ocre
        float ratio = Math.max(0, Math.min(1, shown / Math.max(1f, startLp)));
        int n = (r.w() - 11) / 6, lit = lp > 0 ? Math.max(1, Math.round(n * ratio)) : 0, y = r.y() + r.h() - 6;
        int gem = ratio > 0.5f ? Theme.TURQUOISE : ratio > 0.25f ? GOLD : 0xFFD9502F, shine = ratio > 0.5f ? 0xFF8FF0DE : ratio > 0.25f ? 0xFFFFE9A0 : 0xFFFF9C7A;
        for (int i = 0; i < n; i++) {
            int x = r.x() + 6 + i * 6;
            g.fill(x, y, x + 5, y + 3, i < lit ? gem : 0xFF120D0A);
            if (i < lit) g.fill(x, y, x + 5, y + 1, shine);
        }
    }

    /** Frise des phases : DP SP M1 BP M2 EP, la phase en cours en doré + numéro du tour. */
    private void drawPhaseChips(GuiGraphicsExtractor g, DuelView v) {
        String[] keys = {"draw", "standby", "main1", "battle", "main2", "end"};
        String[] labels = {"DP", "SP", "M1", "BP", "M2", "EP"};
        String current = v.phase().split("/")[0].toLowerCase(java.util.Locale.ROOT);
        Rect bar = layout.phaseBar;
        // la rangée centrale porte les zones Monstre Extra (colonnes 3 et 5) : la frise est coupée en deux groupes,
        // à gauche (tour, DP, SP, M1) et à droite (BP, M2, EP)
        int col = layout.cardW + layout.gap, groupW = 3 * col - layout.gap;
        int chipH = 15 * textScale(), y = bar.y() + (bar.h() - chipH) / 2;
        String[] leftLabels = {"T" + v.turnNumber(), labels[0], labels[1], labels[2]};
        drawChipGroup(g, bar.x(), y, groupW, chipH, leftLabels, new String[]{null, keys[0], keys[1], keys[2]}, current);
        drawChipGroup(g, bar.x() + 6 * col, y, groupW, chipH, new String[]{labels[3], labels[4], labels[5]},
                new String[]{keys[3], keys[4], keys[5]}, current);
    }

    private void drawChipGroup(GuiGraphicsExtractor g, int gx, int y, int groupW, int chipH, String[] labels, String[] keys, String current) {
        int n = labels.length, gapX = groupW / n < 16 ? 1 : 3;
        int k = textScale(), chipW = Math.max(12, Math.min(24 * k, (groupW - (n - 1) * gapX) / n));
        int x = gx + (groupW - (n * chipW + (n - 1) * gapX)) / 2;
        for (int i = 0; i < n; i++) {
            boolean turn = keys[i] == null, on = !turn && keys[i].equals(current);
            Theme.sprite(g, turn ? "chip_turn" : on ? "chip_on" : "chip", x, y, chipW, chipH);
            if (on) g.fill(x, y + chipH + 1, x + chipW, y + chipH + 2, GOLD);
            // « T12 » : réduit pour rester dans son cartouche
            float s = Math.min(k, (chipW - 2) / (float) font.width(labels[i]));
            g.pose().pushMatrix();
            g.pose().translate(x + (chipW - (font.width(labels[i]) - 1) * s) / 2f, y + (chipH - 7 * s) / 2f);
            g.pose().scale(s, s);
            g.text(font, labels[i], 0, 0, turn || on ? TEXT : 0xFF54391A, on);
            g.pose().popMatrix();
            x += chipW + gapX;
        }
    }

    private void drawChain(GuiGraphicsExtractor g, DuelView v) {
        if (v.chain().isEmpty()) return;
        Rect p = layout.chainPanel;
        Rect box = new Rect(p.x(), p.y(), p.w(), chainHeight(v));
        Theme.panel(g, box, true, transparent());
        int y = Theme.header(g, font, box, Component.translatable("ygocraft.ui.chain"));
        for (int i = v.chain().size() - 1; i >= 0; i--) {           // CL la plus haute en haut
            String[] parts = v.chain().get(i).split(":");
            CardView c = duel.card(Integer.parseInt(parts[1]));
            CardInfo info = c == null ? null : info(c.cardId());
            String label = "CL" + parts[0] + " " + (info == null ? "?" : info.name());
            g.text(font, font.plainSubstrByWidth(label, p.w() - 14), p.x() + 7, y, TEXT, false);
            y += 12;
        }
    }

    private int chainHeight(DuelView v) { return v.chain().isEmpty() ? 0 : 23 + 12 * v.chain().size(); }

    /** Historique des actions, sous la chaîne (colonne de droite) : le plus récent en bas, molette pour remonter. */
    private void drawHistory(GuiGraphicsExtractor g, DuelView v) {
        Rect c = layout.chainPanel;
        int top = c.y() + (v.chain().isEmpty() ? 0 : chainHeight(v) + 4), h = c.y() + c.h() - top;
        historyRect = new Rect(c.x(), top, c.w(), Math.max(0, h));
        int rows = (h - 24) / 9;
        if (rows <= 0 || duel.history().isEmpty()) return;
        record Line(net.minecraft.util.FormattedCharSequence text, int color) {}
        List<Line> lines = new ArrayList<>();
        for (var e : duel.history()) {
            Component text = Component.translatable("ygocraft.log." + e.key(), duel.campLabel(e.player()), logName(e.card()),
                    logName(e.other()), e.amount());
            for (var line : font.split(text, c.w() - 14)) lines.add(new Line(line, e.key().equals("turn") ? GOLD : TEXT));
        }
        historyScroll = Math.max(0, Math.min(historyScroll, lines.size() - rows));
        Theme.panel(g, historyRect, false, transparent());
        int end = lines.size() - historyScroll, y = Theme.header(g, font, historyRect, Component.translatable("ygocraft.ui.history"));
        for (int i = Math.max(0, end - rows); i < end; i++, y += 9) g.text(font, lines.get(i).text(), c.x() + 7, y, lines.get(i).color(), false);
    }

    private Component logName(long cardId) {
        CardInfo info = cardId == 0 ? null : info(cardId);
        return info == null ? Component.translatable("ygocraft.log.a_card") : Component.literal(info.name());
    }

    private void drawDetail(GuiGraphicsExtractor g) {
        int uid = hoveredUid >= 0 ? hoveredUid : selectedUid;
        CardView c = uid < 0 ? null : duel.card(uid);
        if (c == null || c.hidden()) return;
        if (duel.view().isTag()) g.nextStratum();                   // recouvre la main du partenaire, textes compris
        drawCardDetail(g, uid, c.cardId());
    }

    /**
     * Panneaux de choix et de consultation (Cimetière, bannies, Extra Deck, « choisissez une carte… ») : détail de la
     * carte survolée, sinon de la dernière cliquée — y compris les cartes du Deck proposées par une recherche.
     */
    private void drawPanelDetail(GuiGraphicsExtractor g, int mx, int my) {
        int uid = -1;
        for (Map.Entry<Integer, Rect> e : selectRects.entrySet()) if (e.getValue().contains(mx, my)) uid = e.getKey();
        if (uid < 0) uid = panelFocusUid;
        Long id = uid < 0 ? null : selectShown.get(uid);
        if (id == null || id == 0 || info(id) == null) return;      // carte inconnue : pas de cadre vide
        Rect p = layout.detailPanel;
        if (pilePanel != null && overlapsPanel(p)) return;          // jamais par-dessus les cartes à choisir
        g.nextStratum();
        drawCardDetail(g, uid, id);
    }

    private boolean overlapsPanel(Rect p) {
        Rect q = pilePanel;
        return p.x() < q.x() + q.w() && q.x() < p.x() + p.w() && p.y() < q.y() + q.h() && q.y() < p.y() + p.h();
    }

    private int panelFocusUid = -1;

    /** Largeur utile du panneau de choix : centré, sans recouvrir le panneau de détail (à gauche) ni son symétrique. */
    private int panelRoom() {
        Rect d = layout.detailPanel;
        return Math.max(120, width - 2 * (d.x() + d.w() + 6) - 20);
    }

    private void drawCardDetail(GuiGraphicsExtractor g, int uid, long cardId) {
        CardInfo info = info(cardId);
        if (info == null) return;
        if (uid != detailUid) { detailUid = uid; detailScroll = 0; }        // nouvelle carte : on revient en haut
        Rect p = detailRect();
        Theme.panel(g, p, panelOpen(), transparent() && !panelOpen());
        g.enableScissor(p.x() + 2, p.y() + 3, p.x() + p.w() - 2, p.y() + p.h() - 3);     // le texte ne déborde jamais du panneau
        int top = p.y() + 2 - detailScroll;                                 // tout le contenu défile (molette)
        int textW = p.w() - 16, x = p.x() + 6;
        // illustration carrée à gauche, ATK / DEF à droite ; panneau trop bas : le texte d'abord
        int artH = p.h() < 100 ? 0 : Math.min((p.w() - 12) * 52 / 100, Math.max(40, p.h() / 3));
        ClientImages.CardTexture art = artH == 0 ? null : ClientImages.art(cardId);
        if (artH > 0) {
            g.fill(x, top + 4, x + artH, top + 4 + artH, Theme.GOLD_DARK);
            if (art != null) blitScaled(g, art, x + 1, top + 5, artH - 2, artH - 2);
            else g.fill(x + 1, top + 5, x + artH - 1, top + 3 + artH, frameColor(info));                // repli pendant le téléchargement
        }
        // monstre face recto sur le Terrain : valeurs actuelles (Mirage Token, DNA Surgery, Niveau modifié…)
        CardView live = duel.view() == null ? null : duel.view().cards().stream()
                .filter(c -> c.uid() == uid && c.zone() == ZoneType.MONSTER_ZONE && c.faceUp() && !c.hidden()).findFirst().orElse(null);
        int shownAtk = live != null ? live.atk() : info.atk(), shownDef = live != null ? live.def() : info.def();
        String shownAttribute = live != null && live.attribute() != null ? live.attribute().name() : info.attribute();
        String shownRace = live != null && live.race() != null ? live.race().name().toLowerCase(java.util.Locale.ROOT) : info.race();
        boolean asMonster = info.isMonster() || live != null && live.attribute() != null;   // Piège-Monstre (Embodiment of Apophis)
        Component atk = Component.literal("ATK").withColor(0xFF9D5C), def = Component.literal("DEF").withColor(0x7FB0FF);
        int y = top + (artH > 0 ? 8 + artH : 5);
        if (asMonster && artH >= 36 && x + artH + 4 + 24 <= p.x() + p.w() - 8) {
            int sx = x + artH + 4, step = Math.min(20, artH / 2);
            g.text(font, atk, sx, top + 5, TEXT, true);
            g.text(font, String.valueOf(shownAtk), sx, top + 14, TEXT, true);
            g.text(font, def, sx, top + 5 + step, TEXT, true);
            g.text(font, String.valueOf(shownDef), sx, top + 14 + step, TEXT, true);
        } else if (asMonster) {                                             // pas la place à côté : une seule ligne
            Component stats = Component.empty().append(atk).append(" " + shownAtk + "  ").append(def).append(" " + shownDef);
            float s = Math.min(1f, textW / (float) Math.max(1, font.width(stats)));
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().scale(s, s);
            g.text(font, stats, 0, 0, TEXT, false);
            g.pose().popMatrix();
            y += 11;
        }
        Component title = duel.view() == null ? null : duel.view().markersOf(uid).stream()
                .filter(m -> m.key().startsWith(DuelView.Marker.RENAMED)).map(this::renamed).findFirst().orElse(null);
        y = wrap(g, title != null ? title : Component.literal(info.name()), x, y, textW, GOLD) + 2;
        Component type = asMonster
                ? Component.translatable("xyz".equals(info.subtype()) ? "ygocraft.ui.rank" : "ygocraft.ui.level", live != null ? currentLevel(live, info) : info.level()).append(" ").append(CardDetailPanel.trait("attribute", shownAttribute)).append(" ")
                        .append(CardDetailPanel.trait("race", shownRace)).append(" [").append(CardDetailPanel.subtype(info)).append("]").append(info.tuner()
                        ? Component.literal(" ").append(Component.translatable("ygocraft.ability.tuner")) : Component.empty())
                : CardDetailPanel.subtype(info);
        y = wrap(g, type, x, y, textW, DIM) + 2;
        for (Component line : markerLines(uid)) y = wrap(g, line, x, y, textW, GOLD) + 1;   // tours restants, compteurs…
        y = wrap(g, Component.literal(info.text()), x, y, textW, TEXT) + 4;
        g.disableScissor();

        // barre de défilement si le contenu dépasse
        int contentH = y - top;
        detailMaxScroll = Math.max(0, contentH - (p.h() - 6));
        Theme.scrollbar(g, p.x() + p.w() - 7, p.y() + 5, p.h() - 10, Math.min(detailScroll, detailMaxScroll), p.h() - 6, contentH);
    }

    private Rect detailRect() {
        Rect d = layout.detailPanel;
        return new Rect(d.x(), d.y(), d.w(), panelOpen() ? d.h() : actionTop - 4 - d.y());   // panneau ouvert : boutons masqués
    }

    /** Molette sur le panneau de détail : fait défiler le texte de la carte. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (optionPrompt != null && !optionFolded()) {
            optionScroll = (int) Math.max(0, Math.min(optionMaxScroll, optionScroll - Math.signum(scrollY) * 2));
            return true;
        }
        if (layout != null && detailRect().contains(mouseX, mouseY) && detailMaxScroll > 0) {
            detailScroll = (int) Math.max(0, Math.min(detailMaxScroll, detailScroll - scrollY * 12));
            return true;
        }
        if (historyRect != null && historyRect.contains(mouseX, mouseY)) {
            historyScroll = (int) Math.max(0, historyScroll + Math.signum(scrollY) * 2);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Dessine toute la texture, mise à l'échelle dans le rectangle donné. */
    private static void blitScaled(GuiGraphicsExtractor g, ClientImages.CardTexture t, int x, int y, int w, int h) {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, t.id(), x, y, 0f, 0f, w, h,
                t.width(), t.height(), t.width(), t.height());
    }

    /** Texte sur plusieurs lignes ; renvoie la position Y sous la dernière ligne. */
    private int wrap(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        g.textWithWordWrap(font, text, x, y, width, color);
        return y + font.split(text, width).size() * font.lineHeight;
    }

    /** ATK/DEF en bas de la carte, sur un fond sombre pour rester lisible sur l'illustration. */
    private void statLabel(GuiGraphicsExtractor g, String value, Rect r, int color) {
        Theme.tag(g, font, value, r.x(), r.y() + r.h(), Math.min(r.w(), r.h()), color, false, textScale());   // carte couchée : même taille que debout
    }

    // =========================================================================== invites & actions

    private void drawPromptAndActions(GuiGraphicsExtractor g, DuelView v, int me) {
        DuelPrompt prompt = duel.prompt();
        Rect box = layout.promptBox;
        if (duel.isReplay()) {
            if (prompt != null && prompt.seq() != promptSeq) {      // autre image : une pile ouverte ne vaut plus
                promptSeq = prompt.seq();
                if (mode == Mode.PILE_VIEW) endPick();
            }
            actionTop = layout.actionArea.y() + layout.actionArea.h() - (v.isTag() ? 54 : 36);
            replayControls.draw(g, font, layout, prompt, transparent(),
                    (r, label, press) -> buttons.add(new UiButton(r, label, press)));
            return;
        }
        if (duel.isSpectator()) {
            Theme.panel(g, box, false, transparent());
            g.textWithWordWrap(font, Component.translatable("ygocraft.ui.spectating"), box.x() + 7, box.y() + 7, box.w() - 13, TEXT);
            return;
        }
        closeStalePick(prompt);
        // choix d'OPTION pendant la résolution (Attaque / Défense, Pile / Face…) : un bouton par option
        if (prompt != null && prompt.kind() == PromptKind.SELECT && !prompt.activatable().isEmpty()
                && prompt.activatable().getFirst().effectKey().startsWith("opt:")) {
            if (prompt.seq() != answeredSeq && prompt.activatable().size() > SHORT_OPTIONS) optionPrompt = prompt;   // panneau au centre
            else if (prompt.seq() != answeredSeq) {
                Theme.panel(g, box, true, transparent());
                int oy = Theme.header(g, font, box, Component.translatable(prompt.trigger()));
                int optH = Math.min(18, (box.y() + box.h() - 5 - oy) / prompt.activatable().size() - 1);   // toutes les options tiennent
                int seqNow = prompt.seq();
                for (ActivatableEffect e : prompt.activatable()) {
                    Rect r = new Rect(box.x() + 3, oy, box.w() - 6, optH);
                    buttons.add(new UiButton(r, Component.translatable(e.effectKey().substring(4)),
                            () -> { answeredSeq = seqNow; send(new Action.Select(List.of(e.uid()))); }));
                    inlineIcons.add(new OptionIcon(r, e.effectKey().substring(4)));
                    oy += optH + 1;
                }
            }
            return;
        }
        // choix pendant la résolution d'un effet : panneau des cartes candidates (même hors du terrain)
        if (prompt != null && prompt.kind() == PromptKind.SELECT && mode == Mode.IDLE && !prompt.activatable().isEmpty()
                && prompt.seq() != answeredSeq) {
            Set<Integer> cands = new HashSet<>();
            selectShown.clear();
            for (ActivatableEffect e : prompt.activatable()) {
                cands.add(e.uid());
                selectShown.put(e.uid(), Long.parseLong(e.effectKey()));    // pour SELECT : effectKey = ID montré (0 = caché)
            }
            ActivatableEffect first = prompt.activatable().getFirst();
            selectTitle = prompt.trigger();
            int seqNow = prompt.seq();
            beginPick(cands, first.minTargets(), first.maxTargets(), chosen -> { answeredSeq = seqNow; send(new Action.Select(chosen)); }, Mode.SELECT);
        }
        // limite de main : le choix des cartes à défausser s'ouvre tout seul (pas d'annulation possible)
        if (prompt != null && prompt.kind() == PromptKind.DISCARD && mode == Mode.IDLE && !prompt.activatable().isEmpty()
                && prompt.seq() != answeredSeq) {
            Set<Integer> hand = new HashSet<>();
            for (ActivatableEffect e : prompt.activatable()) hand.add(e.uid());
            int n = prompt.activatable().getFirst().minTargets();
            int seqNow = prompt.seq();
            beginPick(hand, n, n, chosen -> { answeredSeq = seqNow; send(new Action.Discard(chosen)); }, Mode.DISCARD);
        }
        if (mode == Mode.PILE_VIEW) return;                         // simple consultation : aucune barre de choix
        if (mode != Mode.IDLE) { drawPickBar(g, box); return; }
        if (prompt == null) return;
        if (prompt.seq() != promptSeq) { promptSeq = prompt.seq(); promptReceivedAt = System.currentTimeMillis(); }

        PromptUi ui = ResponsePrompt.build(prompt, settings, rng);
        int y = box.y() + 4;
        if (ui.titleKey() != null) {
            Theme.panel(g, box, ui.modal(), transparent());
            y = Theme.header(g, font, box, Component.translatable(ui.titleKey()));
            if (prompt.kind() == PromptKind.OPEN)   // nom complet de la phase pour les débutants (la frise n'a que des sigles)
                y = wrap(g, Component.translatable("ygocraft.ui.phase." + v.phase().split("/")[0].toLowerCase(java.util.Locale.ROOT)), box.x() + 7, y, box.w() - 13, TEXT) + 2;
            int bottom = box.y() + box.h() - 5 - ui.buttons().size() * 18 - (duel.lastErrorKey() != null ? 20 : 0);
            if (ui.detailKey() != null)
                y = Theme.fitted(g, font, Component.translatable(ui.detailKey()), new Rect(box.x() + 7, y, box.w() - 13, bottom - 10 - y), DIM) + 3;
            y = Math.min(y, bottom - 8);
            long left = ui.secondsLeft() - (System.currentTimeMillis() - promptReceivedAt) / 1000;
            if (left > 0) {
                Theme.sprite(g, "icon_hourglass", box.x() + 7, y, 7, 7, left <= 10 ? RED : GOLD);
                y = wrap(g, Component.literal(left + " s"), box.x() + 18, y, box.w() - 24, left <= 10 ? RED : TEXT) + 4;
            }
        }
        if (duel.lastErrorKey() != null)
            y = Theme.fitted(g, font, Component.translatable(duel.lastErrorKey()), new Rect(box.x() + 7, y, box.w() - 13,
                    box.y() + box.h() - 5 - ui.buttons().size() * 18 - y), RED) + 4;
        // boutons empilés en bas de la colonne (grands, faciles à viser)
        int by = box.y() + box.h() - 3 - ui.buttons().size() * 18;
        for (ResponsePrompt.Button b : ui.buttons()) {
            Rect r = new Rect(box.x() + 3, by, box.w() - 6, 16);
            buttons.add(new UiButton(r, Component.translatable(b.labelKey()), () -> onPromptButton(b.action(), prompt)));
            by += 18;
        }
        if (ui.autoPassDelayMs() > 0 && autoPassSeq != prompt.seq()) {
            autoPassSeq = prompt.seq();
            autoPassAt = System.currentTimeMillis() + ui.autoPassDelayMs();
        }
        drawCardActions(g, v, me, prompt);
    }

    /** Au-delà, les boutons ne tiennent pas dans la colonne de droite : panneau central avec recherche et défilement. */
    private static final int SHORT_OPTIONS = 6;
    private net.minecraft.client.gui.components.EditBox optionSearch;
    private DuelPrompt optionPrompt;              // longue liste d'options affichée en ce moment (null = aucune)
    private int optionScroll, optionMaxScroll, optionSeq = -1;
    private int optionFoldedSeq = -1;             // liste réduite (« Voir le terrain ») pour cette invite
    private boolean optionFolded() { return optionPrompt.seq() == optionFoldedSeq; }

    /**
     * Texte d'une option : « card:ID » = nom de la carte dans la langue choisie, « number:N » = le nombre N (montant de LP
     * à payer…), sinon une clé de traduction.
     */
    private static Component optionLabel(String key) {
        if (key.startsWith("number:")) return Component.literal(key.substring(7));
        if (!key.startsWith("card:")) return Component.translatable(key);
        CardInfo info = info(Long.parseLong(key.substring(5)));
        return Component.literal(info == null ? "#" + key.substring(5) : info.name());
    }

    /** La recherche marche en français et en anglais pour les noms de cartes. */
    private static boolean optionMatches(String key, String query) {
        if (query.isEmpty() || optionLabel(key).getString().toLowerCase(java.util.Locale.ROOT).contains(query)) return true;
        if (!key.startsWith("card:")) return false;
        long id = Long.parseLong(key.substring(5));
        for (String lang : List.of("fr", "en")) {
            CardInfo info = ClientCardData.get(id, lang);
            if (info != null && info.name().toLowerCase(java.util.Locale.ROOT).contains(query)) return true;
        }
        return false;
    }

    private List<ActivatableEffect> optionCache = List.of();
    private String optionCacheKey = "";

    /** Options filtrées et triées par nom (recalculées seulement quand la recherche ou l'invite change). */
    private List<ActivatableEffect> shownOptions() {
        String query = optionSearch.getValue().strip().toLowerCase(java.util.Locale.ROOT);
        String key = optionPrompt.seq() + ":" + query;
        if (!key.equals(optionCacheKey)) {
            optionCacheKey = key;
            optionCache = optionPrompt.activatable().stream().filter(e -> optionMatches(e.effectKey().substring(4), query))
                    .sorted(Comparator.comparing(e -> optionLabel(e.effectKey().substring(4)).getString(), String.CASE_INSENSITIVE_ORDER)).toList();
        }
        return optionCache;
    }

    private void drawOptionPanel(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        buttons.clear();                                         // rien n'est cliquable sous le panneau
        if (optionSeq != optionPrompt.seq()) {
            optionSeq = optionPrompt.seq();
            optionScroll = 0;
            optionSearch.setValue("");
        }
        int pw = Math.min(width - 16, 420), ph = Math.min(height - 16, 230), px = (width - pw) / 2, py = (height - ph) / 2;
        g.fill(0, 0, width, height, 0x90000000);
        Theme.panel(g, new Rect(px, py, pw, ph), true);
        g.centeredText(font, Component.translatable(optionPrompt.trigger()), width / 2, py + 6, GOLD);
        optionSearch.visible = true;
        optionSearch.setX(px + 10);
        optionSearch.setY(py + 20);
        optionSearch.setWidth(pw - 20);
        optionSearch.extractRenderState(g, mx, my, partialTick);
        Theme.field(g, optionSearch);
        List<ActivatableEffect> shown = shownOptions();
        List<OptionIcon> icons = new ArrayList<>();
        boolean names = !shown.isEmpty() && shown.getFirst().effectKey().startsWith("opt:card:");
        int top = py + 40, rowH = names ? 20 : 18, cols = Math.max(1, (pw - 20) / (names ? 190 : 130)), colW = (pw - 20) / cols;
        int rows = Math.max(1, (ph - 66) / rowH);
        optionMaxScroll = Math.max(0, (shown.size() + cols - 1) / cols - rows);
        optionScroll = Math.max(0, Math.min(optionScroll, optionMaxScroll));
        int seqNow = optionPrompt.seq();
        for (int i = optionScroll * cols; i < Math.min(shown.size(), (optionScroll + rows) * cols); i++) {
            ActivatableEffect e = shown.get(i);
            Rect r = new Rect(px + 10 + (i % cols) * colW, top + (i / cols - optionScroll) * rowH, colW - 4, rowH - 2);
            buttons.add(new UiButton(r, optionLabel(e.effectKey().substring(4)), () -> { answeredSeq = seqNow; send(new Action.Select(List.of(e.uid()))); }));
            icons.add(new OptionIcon(r, e.effectKey().substring(4)));
        }
        buttons.add(new UiButton(new Rect(width / 2 - 60, py + ph - 22, 120, 16),
                Component.translatable("ygocraft.ui.see_field"), () -> optionFoldedSeq = seqNow));
        drawButtons(g, mx, my);
        for (OptionIcon ic : icons) drawOptionIcon(g, ic);
        Theme.scrollbar(g, px + pw - 9, top, rows * rowH - 2, optionScroll, rows, rows + optionMaxScroll);
    }

    private record OptionIcon(Rect rect, String key) {}
    private final List<OptionIcon> inlineIcons = new ArrayList<>();

    /** Pièce (Face/Pile) ou dé (« Garder le N ») dessinés à gauche du bouton d'option correspondant. */
    private void drawOptionIcon(GuiGraphicsExtractor g, OptionIcon ic) {
        boolean heads = ic.key().endsWith("option.heads") || ic.key().contains("keep_heads");
        boolean tails = ic.key().endsWith("option.tails") || ic.key().contains("keep_tails");
        int die = ic.key().contains("dice_keep_") ? ic.key().charAt(ic.key().length() - 1) - '0' : 0;
        if (!heads && !tails && (die < 1 || die > 6)) return;
        Rect r = ic.rect();
        CoinDiceArt.Painter p = (x, y, w, h, c) -> g.fill(r.x() + 1 + x, r.y() + (r.h() - 16) / 2 + y, r.x() + 1 + x + w,
                r.y() + (r.h() - 16) / 2 + y + h, c);
        if (die > 0) CoinDiceArt.die(die, p); else CoinDiceArt.coin(heads, p);
    }

    /** Pour les tests : textes des options affichées (page visible du panneau), et recherche. */
    public List<String> testShownOptions() {
        return optionPrompt == null ? List.of() : shownOptions().stream().map(e -> optionLabel(e.effectKey().substring(4)).getString()).toList();
    }
    public void testOptionSearch(String text) { optionSearch.setValue(text); }
    /** Pour les tests : répond par le clic sur la première option affichée. */
    public boolean testClickFirstOption() {
        if (optionPrompt == null || buttons.isEmpty()) return false;
        buttons.getFirst().onClick().run();
        return true;
    }

    /**
     * Jamais de blocage : un choix commencé pour une invite qui n'est plus d'actualité (délai écoulé, autre décision)
     * est abandonné, et une simple consultation de pile se ferme quand un choix obligatoire arrive.
     */
    private void closeStalePick(DuelPrompt prompt) {
        if (mode == Mode.IDLE) return;
        boolean mandatory = prompt != null && (prompt.kind() == PromptKind.SELECT || prompt.kind() == PromptKind.DISCARD)
                && prompt.seq() != answeredSeq;
        if (mode == Mode.PILE_VIEW || mode == Mode.EXTRA_VIEW) {
            if (mandatory && prompt.seq() != pickSeq) endPick();
        } else if (prompt == null || prompt.seq() != pickSeq) endPick();
    }

    private int pickSeq = -1;                    // invite pour laquelle le choix en cours a été ouvert

    private void onPromptButton(ResponsePrompt.ButtonAction a, DuelPrompt prompt) {
        switch (a) {
            case PASS, DECLINE_TRIGGER -> send(new Action.Pass());
            case NEXT_PHASE -> send(new Action.NextPhase());
            case CHOOSE_CARD -> {
                if (!prompt.activatable().isEmpty()) selectedUid = prompt.activatable().getFirst().uid();
            }
            case ACTIVATE_TRIGGER -> activate(prompt.activatable().getFirst());
        }
    }

    /** Boutons contextuels pour la carte sélectionnée (le serveur reste seul juge). */
    private void drawCardActions(GuiGraphicsExtractor g, DuelView v, int me, DuelPrompt prompt) {
        List<UiButton> acts = new ArrayList<>();
        List<UiButton> global = new ArrayList<>();          // après ceux de la carte choisie
        boolean myOpenTurn = prompt.kind() == PromptKind.OPEN;
        String phase = v.phase();
        // actions globales : Invocation Pendule (2 Échelles en place), Extra Deck
        if (myOpenTurn && phase.startsWith("MAIN") && !pendulumCandidates(v).isEmpty())
            global.add(action("ygocraft.ui.action.pendulum", () -> beginPendulum(v, me)));
        if (myOpenTurn && phase.startsWith("MAIN") && maySynchro(v, me))
            global.add(action("ygocraft.ui.action.synchro", this::openExtraDeck));
        if (myOpenTurn && phase.startsWith("MAIN") && mayXyz(v, me))
            global.add(action("ygocraft.ui.action.xyz", this::openExtraDeck));
        if (myOpenTurn && phase.startsWith("MAIN")) for (CardView gy : v.cards()) {      // Endymion depuis le Cimetière
            CardInfo known = gy.hidden() || gy.zone() != ZoneType.GRAVEYARD || gy.controller() != me ? null : info(gy.cardId());
            if (known != null && procedurePick(v, gy.uid()) >= 0) global.add(new UiButton(new Rect(0, 0, 0, 0),
                    Component.translatable("ygocraft.ui.action.summon_from_gy", known.name()),
                    () -> beginHandProcedure(gy.uid(), v, me)));
        }
        if (myOpenTurn || prompt.kind() == PromptKind.RESPOND) for (ActivatableEffect e : prompt.activatable()) {   // effet depuis le Cimetière, aussi en réponse (Counterpunch)
            CardView spell = duel.card(e.uid());
            CardInfo known = spell == null || spell.hidden() || spell.zone() != ZoneType.GRAVEYARD ? null : info(spell.cardId());
            if (known != null && e.uid() != selectedUid) global.add(new UiButton(new Rect(0, 0, 0, 0), Component.translatable("ygocraft.ui.action.activate_from_gy", known.name()), () -> activate(e)));
        }
        CardView c = selectedUid < 0 ? null : duel.card(selectedUid);
        if (c != null && c.controller() == me) {
        CardInfo info = c.hidden() ? null : info(c.cardId());

        // plusieurs effets proposés pour la même carte (Dragon's Gunfire…) : un bouton par effet, avec son propre libellé
        long offeredHere = prompt.activatable().stream().filter(e -> e.uid() == c.uid()).count();
        for (ActivatableEffect e : prompt.activatable()) {
            if (e.uid() == c.uid()) acts.add(action(offeredHere > 1 || e.effectKey().equals("pendulum_scale") ? "ygocraft.ui.action.activate."
                    + (e.effectKey().startsWith("borrowed_") ? "borrowed" : e.effectKey())        // effet copié (Majestic Star)
                    : "ygocraft.ui.action.activate", () -> activate(e)));
        }
        if (myOpenTurn && info != null) {
            boolean main = phase.startsWith("MAIN");
            boolean nomi = ClientCardData.cannotNormalSummon(c.cardId());
            if (c.zone() == ZoneType.HAND && main && procedurePick(v, c.uid()) >= 0)
                acts.add(action("ygocraft.ui.action.special_summon", () -> beginHandProcedure(c.uid(), v, me)));
            if (c.zone() == ZoneType.HAND && main && info.isMonster() && !info.needsSpecialProcedure() && !nomi) {
                int tributes = tributesFor(c, info);
                if (!marked(c.uid(), DuelView.Marker.NO_NORMAL_SUMMON) && !marked(c.uid(), DuelView.Marker.NO_SUMMON_BUTTON))
                    acts.add(action("ygocraft.ui.action.summon", () -> summon(c.uid(), fewerForSummon(c, tributes), false)));
                if (!ClientCardData.mustTributeThree(c.cardId()) && !marked(c.uid(), DuelView.Marker.NO_SET_BUTTON)) acts.add(action("ygocraft.ui.action.set", () -> summon(c.uid(), tributes, true)));
            } else if (c.zone() == ZoneType.HAND && main && info.isMonster() && ClientCardData.normalSetOnly(c.cardId()) && !marked(c.uid(), DuelView.Marker.NO_SET_BUTTON)) {
                int tributes = tributesFor(c, info);   // « (but can be Normal Set) »
                acts.add(action("ygocraft.ui.action.set", () -> summon(c.uid(), tributes, true)));
            }
            if (c.zone() == ZoneType.HAND && main && info.isMonster() && ClientCardData.settableAsSpell(c.cardId()))
                acts.add(action("ygocraft.ui.action.set_as_spell", () -> send(new Action.SetSpellTrap(c.uid()))));
            if (c.zone() == ZoneType.HAND && main && !info.isMonster())
                acts.add(action("ygocraft.ui.action.set", () -> send(new Action.SetSpellTrap(c.uid()))));
            if (c.zone() == ZoneType.MONSTER_ZONE && main && c.faceUp() && info.gemini()
                    && duel.view().markersOf(c.uid()).stream().noneMatch(m -> m.key().equals(DuelView.Marker.GEMINI_ACTIVE))
                    && !marked(c.uid(), DuelView.Marker.NO_SUMMON_BUTTON))
                acts.add(action("ygocraft.ui.action.gemini", () -> send(new Action.NormalSummon(c.uid(), List.of(), Action.ANY_ZONE))));
            if (c.zone() == ZoneType.MONSTER_ZONE && main) {
                if (c.position() == BattlePosition.FACE_DOWN_DEFENSE)
                    acts.add(action("ygocraft.ui.action.flip", () -> send(new Action.FlipSummon(c.uid()))));
                else acts.add(action("ygocraft.ui.action.position", () -> send(new Action.ChangePosition(c.uid()))));
                if (c.faceUp() && ClientCardData.charmer(c.cardId()))        // Familiar-Possessed du Deck : le serveur demande lequel
                    acts.add(action("ygocraft.ui.action.special_summon_deck",
                            () -> send(new Action.ProcedureSummon(Action.ProcedureSummon.FROM_DECK, List.of(), Action.ANY_ZONE))));
            }
            if (c.zone() == ZoneType.MONSTER_ZONE && phase.startsWith("BATTLE")
                    && (c.position() == BattlePosition.FACE_UP_ATTACK || attacksInDefense(v, c.uid())))
                acts.add(action("ygocraft.ui.action.attack", () -> beginAttack(c.uid(), v, me)));
            if (canAttackDirectly(v, c.uid()))              // l'adversaire a des monstres, mais le serveur l'autorise
                acts.add(action("ygocraft.ui.action.attack_direct",
                        () -> send(new Action.DeclareAttack(c.uid(), Action.DeclareAttack.DIRECT))));
        }
        }
        if (c != null && c.zone() == ZoneType.MONSTER_ZONE) {          // Matériels Xyz : publics, pour les deux joueurs
            Map<Integer, Long> units = materialsOf(v, c.uid());
            if (!units.isEmpty()) acts.add(action("ygocraft.ui.action.materials",
                    () -> showPile(units, Component.translatable("ygocraft.ui.pile.materials", units.size()))));
        }
        acts.addAll(global);
        Rect a = layout.actionArea;
        // plus de 4 boutons : la colonne grandit vers le haut, sur le bas du panneau de détail
        int rows = Math.min(acts.size(), (actionBase() - layout.detailPanel.y() - 40) / 18);
        int y = actionBase() - rows * 18;
        actionTop = y;
        List<UiButton> shown = new ArrayList<>(acts.subList(0, Math.max(0, rows)));
        if (acts.size() > rows && rows > 0)        // trop d'effets du Cimetière : le dernier bouton ouvre la pile, où ils sont tous
            shown.set(rows - 1, new UiButton(new Rect(0, 0, 0, 0), Component.translatable("ygocraft.ui.action.more_from_gy",
                    acts.size() - rows + 1), () -> openPile(true, ZoneType.GRAVEYARD)));
        for (UiButton b : shown) {
            buttons.add(new UiButton(new Rect(a.x(), y, a.w(), 16), b.label(), b.onClick()));
            y += 18;
        }
    }

    private static Map<Integer, Long> materialsOf(DuelView v, int holderUid) {
        Map<Integer, Long> units = new LinkedHashMap<>();
        for (CardView u : v.cards()) if (u.zone() == ZoneType.OVERLAY && u.sequence() == holderUid) units.put(u.uid(), u.cardId());
        return units;
    }

    /** Pour les tests : Sacrifices demandés par le client pour Invoquer cette carte de la main (-1 : inconnue). */
    public int testTributesNeeded(int uid) {
        CardView c = duel.card(uid);
        CardInfo info = c == null || c.hidden() ? null : info(c.cardId());
        return info == null ? -1 : fewerForSummon(c, tributesFor(c, info));
    }

    /** Pour les tests : {min, max} des Sacrifices proposés pour Invoquer cette carte de la main (null : inconnue). */
    public int[] testTributeRange(int uid) {
        int min = testTributesNeeded(uid);
        return min < 0 ? null : new int[]{min, maxTributes(duel.card(uid), min)};
    }

    /** Moisture Creature : 2 ou 3 Sacrifices au choix (le serveur le revérifie) ; sinon exactement {@code tributes}. */
    /** Haut de la colonne des boutons quand elle est vide : posés juste au-dessus des LP (2v2 : du bouton « main du partenaire »). */
    private int actionBase() {
        Rect a = layout.actionArea;
        return a.y() + a.h() - (duel.view() != null && duel.view().isTag() && !duel.isSpectator() ? 18 : 0);
    }

    private static int maxTributes(CardView card, int tributes) {
        if (card != null && !card.hidden() && tributes > 0 && ClientCardData.mayTributeAnyNumber(card.cardId())) return 5;
        return tributes == 2 && card != null && !card.hidden() && ClientCardData.mayTributeThree(card.cardId()) ? 3 : tributes;
    }

    /** Sacrifices demandés par son Niveau actuel ; toujours 3 pour Ulevo et Meteo the Matchless. */
    private int tributesFor(CardView c, CardInfo info) {
        if (ClientCardData.mustTributeThree(c.cardId())) return 3;
        int required = SummonRules.tributesRequired(currentLevel(c, info));
        return required > 0 && duel.view().markersOf(c.uid()).stream().anyMatch(m -> m.key().equals(DuelView.Marker.ONE_FEWER_TRIBUTE))
                ? required - 1 : required;                                              // Simorgh, Geartown
    }

    /** Hazy Pillar / Hazy Glory : moins de Sacrifices pour Invoquer (la Pose garde les siens). */
    private int fewerForSummon(CardView c, int tributes) {
        for (DuelView.Marker m : duel.view().markersOf(c.uid()))
            if (m.key().equals(DuelView.Marker.ONE_FEWER_TRIBUTE_SUMMON)) return Math.max(0, tributes - m.value());
        return tributes;
    }

    /** Niveau actuel envoyé par le serveur (A Legendary Ocean le réduit), sinon le Niveau imprimé. */
    private static int currentLevel(CardView c, CardInfo info) { return c.level() > 0 ? c.level() : info.level(); }

    private UiButton action(String key, Runnable r) { return new UiButton(new Rect(0, 0, 0, 0), Component.translatable(key), r); }

    private void summon(int handUid, int tributes, boolean set) { summon(handUid, tributes, set, Action.ANY_ZONE); }

    /** @param zone case choisie par glisser-déposer, ou {@link Action#ANY_ZONE} */
    private void summon(int handUid, int tributes, boolean set, int zone) {
        if (tributes == 0) { send(set ? new Action.SetMonster(handUid, List.of(), zone) : new Action.NormalSummon(handUid, List.of(), zone)); return; }
        if (!set && duel.view().markersOf(handUid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.NO_TRIBUTE))) {   // Ancient Gear Factory
            send(new Action.NormalSummon(handUid, List.of(), zone));
            return;
        }
        Set<Integer> mine = new HashSet<>();
        CardView card = duel.card(handUid);
        boolean instead = false;                                 // Ancient Gear Castle : 1 seule carte à la place des Sacrifices
        for (CardView c : duel.view().cards()) {
            boolean lent = c.zone() == ZoneType.MONSTER_ZONE && c.controller() != duel.bottomPlayer()   // Soul Exchange : ce monstre adverse est imposé
                    && duel.view().markersOf(c.uid()).stream().anyMatch(m -> m.key().equals(DuelView.Marker.BORROWED_TRIBUTE));
            if (lent && tributes == 1) { mine.clear(); mine.add(c.uid()); instead = false; break; }
            if (lent || c.zone() == ZoneType.MONSTER_ZONE && c.controller() != duel.bottomPlayer()       // Stormforth : au choix
                    && duel.view().markersOf(c.uid()).stream().anyMatch(m -> m.key().equals(DuelView.Marker.STORM_TRIBUTE))) mine.add(c.uid());
            if (c.controller() != duel.bottomPlayer()) {
                if (c.zone() == ZoneType.MONSTER_ZONE && card != null && !card.hidden() && ClientCardData.tributesEitherSide(card.cardId()))
                    mine.add(c.uid());                                   // Râ Mode Sphère : 3 d'un même côté (le serveur le vérifie)
                continue;
            }
            if (c.zone() == ZoneType.MONSTER_ZONE) mine.add(c.uid());
            else if (!set && card != null && !card.hidden() && c.zone() == ZoneType.SPELL_TRAP_ZONE && c.faceUp()
                    && ClientCardData.tributedInstead(c.cardId(), card.cardId()) && duel.view().markersOf(c.uid()).stream()
                    .anyMatch(m -> m.key().equals("shown_counter") && m.value() >= tributes)) instead |= mine.add(c.uid());
        }
        int min = instead ? 1 : card != null && !card.hidden() && ClientCardData.maySummonWithoutTributes(card.cardId()) ? 0
                : card != null && !card.hidden() && ClientCardData.mayTributeOne(card.cardId()) ? Math.min(1, tributes) : tributes;
        if (!set && duel.view().markersOf(handUid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.ONE_TRIBUTE)))
            min = Math.min(1, min);
        if (!set && !instead && card != null && !card.hidden())                       // Majestic Mech - Ohka, Goryu
            for (int n = 0; n < 2; n++) if (ClientCardData.fewerTributesToSummon(card.cardId(), n)) min = Math.min(min, n);
        CardInfo summoned = card == null || card.hidden() ? null : info(card.cardId());
        if (min >= 2 && summoned != null && mine.stream().map(duel::card).anyMatch(c -> !c.hidden() && c.faceUp()
                && ClientCardData.countsAsTwo(c.cardId(), summoned))) min--;   // Double Coston, Steelswarm Genome
        else if (!set && min >= 2 && summoned != null && duel.view().cards().stream().anyMatch(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE
                && c.controller() == duel.bottomPlayer() && c.faceUp() && ClientCardData.countsAsTwo(c.cardId(), summoned))) min--;   // Saqlifice
        if (min == 2 && summoned != null && summoned.level() >= 7                                              // Advance Force
                && duel.view().cards().stream().anyMatch(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.controller() == duel.bottomPlayer()
                && c.faceUp() && ClientCardData.doublesHighTributes(c.cardId()))
                && mine.stream().map(duel::card).anyMatch(c -> !c.hidden() && info(c.cardId()) != null && currentLevel(c, info(c.cardId())) >= 5)) min = 1;
        beginPick(mine, min, maxTributes(card, tributes), chosen -> send(set ? new Action.SetMonster(handUid, chosen, zone)
                : new Action.NormalSummon(handUid, chosen, zone)), Mode.TRIBUTES);
    }

    private void activate(ActivatableEffect e) {
        if (e.maxTargets() == 0) { send(new Action.Activate(e.uid(), e.effectKey(), List.of())); return; }
        beginPick(new HashSet<>(e.targetCandidates()), e.minTargets(), e.maxTargets(),
                chosen -> send(new Action.Activate(e.uid(), e.effectKey(), chosen)), Mode.TARGETS);
    }

    /** Marqueur du serveur : ce monstre peut attaquer directement alors que l'adversaire contrôle des monstres. */
    private static boolean canAttackDirectly(DuelView v, int uid) {
        return v.markersOf(uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.DIRECT_ATTACK));
    }

    /** Marqueur du serveur : ce monstre en Défense peut attaquer les monstres adverses (Total Defense Shogun). */
    private static boolean attacksInDefense(DuelView v, int uid) {
        return v.markersOf(uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.ATTACKS_IN_DEFENSE));
    }

    private void beginAttack(int attackerUid, DuelView v, int me) {
        Set<Integer> targets = new HashSet<>();
        for (CardView c : v.cards()) if (c.zone() == ZoneType.MONSTER_ZONE && c.controller() != me) targets.add(c.uid());
        if (targets.isEmpty()) { send(new Action.DeclareAttack(attackerUid, Action.DeclareAttack.DIRECT)); return; }
        beginPick(targets, 1, 1, chosen -> send(new Action.DeclareAttack(attackerUid, chosen.getFirst())), Mode.ATTACK);
    }

    private void beginPick(Set<Integer> candidates, int min, int max, java.util.function.Consumer<List<Integer>> onConfirm, Mode m) {
        mode = m;
        panelFocusUid = -1;
        ownFieldWithoutPick = false;
        pilePick = false;
        folded = false;
        pickSeq = duel.prompt() == null ? -1 : duel.prompt().seq();
        picks.clear();
        pickable = candidates;
        pickMin = min;
        pickMax = max;
        onPicksConfirmed = onConfirm;
    }

    private void drawPickBar(GuiGraphicsExtractor g, Rect box) {
        Theme.panel(g, box, true, transparent());
        String key = switch (mode) {
            case TRIBUTES -> "ygocraft.ui.pick.tributes";
            case ATTACK -> "ygocraft.ui.pick.attack";
            case DISCARD -> "ygocraft.ui.pick.discard";
            case SELECT -> "ygocraft.ui.pick.select";
            case MATERIALS -> ownFieldWithoutPick ? "ygocraft.ui.pick.kaiju" : "ygocraft.ui.pick.materials";
            case PENDULUM -> "ygocraft.ui.pick.pendulum";
            case PENDULUM_ZONE -> "ygocraft.ui.pick.pendulum_zone";
            case EXTRA_VIEW -> "ygocraft.ui.zone.extra";
            default -> "ygocraft.ui.pick.targets";
        };
        CardView placing = mode == Mode.PENDULUM_ZONE && zonesChosen.size() < zonesFor.size() ? duel.card(zonesFor.get(zonesChosen.size())) : null;
        CardInfo placed = placing == null ? null : info(placing.cardId());
        int hintY = Theme.header(g, font, box, placed != null ? Component.translatable(key, placed.name())
                : Component.translatable(key, picks.size(), pickMax));
        if (pickableInPiles()) Theme.fitted(g, font, Component.translatable("ygocraft.ui.pick.in_piles"),
                new Rect(box.x() + 7, hintY, box.w() - 13, box.y() + box.h() - (folded ? 60 : 42) - hintY), TEXT);
        if (mode != Mode.ATTACK && mode != Mode.PENDULUM_ZONE)
            buttons.add(new UiButton(new Rect(box.x() + 3, box.y() + box.h() - 39, box.w() - 6, 16),
                    Component.translatable("ygocraft.prompt.confirm"), () -> {
                if (picks.size() >= pickMin && picks.size() <= pickMax) { confirmPicks(); }
            }));
        if (folded)
            buttons.add(new UiButton(new Rect(box.x() + 3, box.y() + box.h() - (mode == Mode.SELECT ? 21 : 57), box.w() - 6, 16),
                    Component.translatable("ygocraft.ui.back_to_choice"), () -> folded = false));
        if (mode != Mode.DISCARD && mode != Mode.SELECT)          // défausse et choix de résolution : obligatoires
            buttons.add(new UiButton(new Rect(box.x() + 3, box.y() + box.h() - 21, box.w() - 6, 16),
                    Component.translatable("ygocraft.ui.cancel"), this::endPick));
    }

    /** Copie les choix AVANT de vider la sélection, puis les envoie. */
    private void confirmPicks() {
        List<Integer> chosen = List.copyOf(picks);
        var callback = onPicksConfirmed;
        endPick();
        callback.accept(chosen);
    }

    private void endPick() {
        mode = Mode.IDLE;
        panelFocusUid = -1;
        pilePick = false;
        folded = false;
        picks.clear();
        pickable = Set.of();
    }

    private Set<Integer> highlighted() {
        if (mode != Mode.IDLE) return pickable;
        DuelPrompt p = duel.prompt();
        if (p == null || !settings.highlightPlayable()) return Set.of();
        Set<Integer> s = new HashSet<>();
        for (ActivatableEffect e : p.activatable()) s.add(e.uid());
        return s;
    }

    private void drawButtons(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        for (UiButton b : buttons) {
            Rect r = b.rect();
            boolean waiting = keyOf(b.label()).equals("ygocraft.prompt.confirm") && mode != Mode.IDLE && (picks.size() < pickMin || picks.size() > pickMax);
            Theme.button(g, font, r, b.label(), b.style(), !waiting, r.contains(mouseX, mouseY));
        }
    }

    private long endShownAt;

    /**
     * Fin du duel : titre très grand et coloré (or qui scintille pour la victoire, rouge pour la défaite, bleu pour
     * le match nul) qui apparaît avec un petit rebond ; victoire = rayons dorés et confettis, défaite = voile rouge
     * qui pulse. Un son distinct pour chaque issue. Animations et sons coupés par le réglage « Sons et animations ».
     */
    private void drawEnd(GuiGraphicsExtractor g, DuelClosed closed, int me) {
        long now = System.currentTimeMillis();
        boolean spectator = duel.isSpectator(), draw = closed.winner() == 2;
        boolean win = !spectator && !draw && closed.winner() == me, lose = !spectator && !draw && !win;
        if (endShownAt == 0) {
            endShownAt = now;
            if (win) ClientFx.victory(); else if (lose) ClientFx.defeat();
        }
        boolean fx = ClientFx.on();
        long t = fx ? now - endShownAt : 60_000;
        boolean exodiaEnd = closed.reasonKey().endsWith(".exodia");
        g.fill(0, 0, width, height, (int) ((exodiaEnd ? 0xE0 : 0xB0) * Math.min(1f, t / 400f)) << 24);
        float cy = height / 2f - 30;
        if (lose) {                                                 // voile rouge qui pulse sur les bords
            int a = fx ? (int) (70 + 40 * Math.sin(t / 350.0)) : 80;
            g.fillGradient(0, 0, width, height / 3, (a << 24) | 0x7A0000, 0x007A0000);
            g.fillGradient(0, height - height / 3, width, height, 0x007A0000, (a << 24) | 0x7A0000);
        }
        boolean exodia = closed.reasonKey().endsWith(".exodia");
        if (exodia) {                                               // les 5 pièces en cercle, onde jaune, puis le titre
            long shown = drawExodia(g, closed.winner() == duel.bottomPlayer() || spectator && closed.winner() == 0, t);
            if (shown < 0) return;                                  // le titre n'apparaît qu'après l'onde
            t = shown;
            cy = height * 0.14f + 10;
        } else if (win && fx) ClientFx.rays(g, width / 2f, cy, Math.min(width, height) * 0.55f, 18, t / 2600f, 0x28FFD54F);
        String key = draw ? "ygocraft.ui.end.draw" : spectator ? "ygocraft.ui.end.over" : win ? "ygocraft.ui.end.win" : "ygocraft.ui.end.lose";
        if (exodia) key = "ygocraft.ui.end.exodia_" + (spectator ? "over" : win ? "win" : "lose");
        Component title = Component.translatable(key);
        int color = win ? (Math.sin(t / 180.0) > 0 ? 0xFFFFD54F : 0xFFFFF3A0)
                : lose ? 0xFFFF5252 : draw ? 0xFF90CAF9 : 0xFFE8E8E8;
        float maxScale = Math.min(4f, (width - 40f) / Math.max(1, font.width(title)));
        float k = fx ? ClientFx.pop(t / 750f) : 1f;
        float scale = Math.max(0.01f, maxScale * k);
        float dy = lose && fx ? (float) (-30 * Math.max(0, 1 - t / 500.0)) + (t < 900 ? (float) Math.sin(t / 25.0) * 2 * (1 - t / 900f) : 0) : 0;
        g.pose().pushMatrix();
        g.pose().translate(width / 2f, cy + dy);
        g.pose().scale(scale, scale);
        g.centeredText(font, title, 0, -4, color);
        g.pose().popMatrix();
        Component reason = Component.translatable(closed.reasonKey());
        float rs = Math.min(1.5f, (width - 24f) / Math.max(1, font.width(reason)));   // jamais plus large que l'écran
        g.pose().pushMatrix();                                      // raison, un peu plus grande qu'avant
        g.pose().translate(width / 2f, exodia ? height - 46 : cy + 26);
        g.pose().scale(rs, rs);
        g.centeredText(font, reason, 0, 0, win ? 0xFFFFE9A8 : lose ? 0xFFFFB0B0 : DIM);
        g.pose().popMatrix();
        if (win && fx) ClientFx.confetti(g, width, height, t, 90, (int) (endShownAt & 0xFFFF));
        buttons.clear();
        Rect r = exodia ? new Rect(width / 2 - 50, height - 26, 100, 16) : new Rect(width / 2 - 50, height / 2 + 24, 100, 16);
        buttons.add(new UiButton(r, Component.translatable("ygocraft.ui.close"), this::onClose));
        drawButtons(g, -1, -1);
    }

    /** Les 5 pièces d'Exodia comme son corps face à nous : la tête en haut, les bras de chaque côté, les jambes en bas (droite ↔ gauche de l'écran inversées). */
    private static final long EXODIA_HEAD = 33396948L, RIGHT_ARM = 70903634L, LEFT_ARM = 7902349L, RIGHT_LEG = 8124921L, LEFT_LEG = 44519536L;
    private static final long EXODIA_FLY = 300, EXODIA_STEP = 170, EXODIA_LAND = 650, EXODIA_WAVE = 1700, EXODIA_TITLE = 2100;

    /**
     * Victoire par Exodia : les 5 cartes sortent de la main du gagnant et volent jusqu'à leur place autour du centre
     * (la tête au milieu ; Exodia nous fait face, donc son bras droit est en haut à GAUCHE de l'écran, son bras gauche
     * en haut à droite, sa jambe droite en bas à gauche, sa jambe gauche en bas à droite), puis une onde jaune et un
     * éclair partent de la tête.
     * @param fromBottom les cartes viennent du bas de l'écran (la main du joueur) plutôt que du haut (l'adversaire)
     * @return le temps écoulé depuis l'apparition du titre, ou -1 tant qu'il ne doit pas encore apparaître
     */
    private boolean exodiaWavePlayed;

    private long drawExodia(GuiGraphicsExtractor g, boolean fromBottom, long t) {
        float cx = width / 2f, cyy = height * 0.52f;
        int ch = Math.max(36, (int) (height * 0.22f)), cw = (int) Math.round(ch * 59.0 / 86.0);
        float dx = cw * 1.2f;
        long[] ids = {RIGHT_LEG, LEFT_LEG, RIGHT_ARM, LEFT_ARM, EXODIA_HEAD};          // la tête arrive en dernier
        // Exodia nous fait face : son bras / sa jambe DROITS sont à gauche de l'écran, les GAUCHES à droite
        // Silhouette : la tête en haut, au-dessus des bras, les jambes en dessous, côte à côte
        float[][] spots = {{cx - cw * 0.58f, cyy + ch * 0.85f}, {cx + cw * 0.58f, cyy + ch * 0.85f},
                {cx - dx, cyy}, {cx + dx, cyy}, {cx, cyy - ch * 0.55f}};
        if (t >= EXODIA_WAVE)                                         // rayons dorés derrière la tête
            ClientFx.rays(g, cx, cyy - ch * 0.55f, Math.max(width, height) * 0.7f, 20, t / 2400f, 0x30FFE066);
        for (int i = 0; i < 5; i++) {
            long lt = t - EXODIA_FLY - i * EXODIA_STEP;
            if (lt < 0) continue;
            float k = Math.min(1f, lt / (float) EXODIA_LAND);
            float e = 1 - (1 - k) * (1 - k) * (1 - k);                  // départ rapide, arrivée douce
            float sx = cx + (i - 2) * cw * 0.6f, sy = fromBottom ? height + ch : -ch;
            float x = sx + (spots[i][0] - sx) * e, y = sy + (spots[i][1] - sy) * e;
            float scale = i == 4 ? 1.15f : 1f;
            int w = Math.round(cw * scale), h = Math.round(ch * scale);
            int left = Math.round(x - w / 2f), top = Math.round(y - h / 2f);
            g.fill(left - 3, top - 3, left + w + 3, top + h + 3, k >= 1 ? 0xC0FFD54F : 0x80FFD54F);   // liseré doré
            ClientImages.CardTexture tex = ClientImages.small(ids[i]);
            if (tex != null) g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex.id(), left, top, 0f, 0f, w, h,
                    tex.width(), tex.height(), tex.width(), tex.height());
            else g.fillGradient(left, top, left + w, top + h, 0xFF8A5A2A, 0xFF4A2A10);
        }
        if (t >= EXODIA_WAVE) {                                      // onde de choc jaune + éclair
            long wt = t - EXODIA_WAVE;
            if (!exodiaWavePlayed) { exodiaWavePlayed = true; if (t < EXODIA_WAVE + 1000) ClientFx.exodiaWave(); }
            float maxR = (float) Math.hypot(width, height);
            for (int ring = 0; ring < 2; ring++) {
                float rk = (wt - ring * 180) / 900f;
                if (rk <= 0 || rk >= 1) continue;
                ring(g, cx, cyy - ch * 0.55f, maxR * rk, Math.max(3, Math.round(10 * (1 - rk))), ((int) (0xE0 * (1 - rk)) << 24) | 0xFFE033);
            }
            if (wt < 500) g.fill(0, 0, width, height, ((int) (0xB0 * (1 - wt / 500f)) << 24) | 0xFFF59D);
        }
        return t < EXODIA_TITLE ? -1 : t - EXODIA_TITLE;
    }

    /** Anneau (onde de choc) de rayon {@code r} et d'épaisseur {@code th}, fait de petits segments. */
    private void ring(GuiGraphicsExtractor g, float cx, float cy, float r, int th, int argb) {
        int n = Math.max(24, Math.round(r / 3));
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            int x = Math.round(cx + (float) Math.cos(a) * r), y = Math.round(cy + (float) Math.sin(a) * r);
            if (x < -th || y < -th || x > width + th || y > height + th) continue;
            g.fill(x - th / 2, y - th / 2, x + th / 2 + 1, y + th / 2 + 1, argb);
        }
    }

    private void handleAutoPass() {
        DuelPrompt p = duel.prompt();
        if (choosingOnBoard() || panelOpen()) return;               // jamais pendant un choix ou une consultation
        if (p != null && draggedAttacker >= 0 && p.seq() != draggedSeq) {
            if (p.kind() == PromptKind.RESPOND && ("attack:" + draggedAttacker).equals(p.trigger())) send(new Action.Pass());
            if (p.kind() != PromptKind.WAIT) draggedAttacker = -1;
        }
        if (p != null && autoPassSeq == p.seq() && autoPassAt > 0 && System.currentTimeMillis() >= autoPassAt) {
            autoPassAt = 0;
            send(new Action.Pass());
        }
    }

    // =========================================================================== Extra Deck, Synchro / Xyz / Lien, Pendule

    /** Monstres que le serveur déclare Invocables par Pendule maintenant (main et Extra Deck face recto). */
    private Map<Integer, Long> pendulumCandidates(DuelView v) {
        Map<Integer, Long> out = new LinkedHashMap<>();
        for (CardView c : v.cards())
            if (v.markersOf(c.uid()).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PENDULUM_SUMMONABLE))) out.put(c.uid(), c.cardId());
        return out;
    }

    /** Un Syntoniseur face recto et un Synchro dans l'Extra Deck : le bouton s'affiche (le serveur reste seul juge). */
    private boolean maySynchro(DuelView v, int me) {
        boolean tuner = false, synchro = false;
        for (CardView c : v.cards()) {
            if (c.controller() != me || c.hidden()) continue;
            CardInfo info = info(c.cardId());
            if (info == null) continue;
            tuner |= c.zone() == ZoneType.MONSTER_ZONE && c.faceUp() && info.tuner();
            synchro |= c.zone() == ZoneType.EXTRA_DECK && "synchro".equals(info.subtype());
        }
        return tuner && synchro;
    }

    /** Deux monstres face recto et un Xyz dans l'Extra Deck : le bouton s'affiche (le serveur reste seul juge). */
    private boolean mayXyz(DuelView v, int me) {
        int monsters = 0;
        boolean xyz = false, onTop = false, over = false;
        for (CardView c : v.cards()) {
            if (c.controller() != me || c.hidden()) continue;
            if (c.zone() == ZoneType.MONSTER_ZONE && c.faceUp()) monsters++;
            CardInfo info = c.zone() == ZoneType.EXTRA_DECK ? info(c.cardId()) : null;
            xyz |= info != null && "xyz".equals(info.subtype());
            onTop |= info != null && "xyz".equals(info.subtype()) && ClientCardData.xyzOnTop(c.cardId());
            over |= info != null && ClientCardData.xyzOnXyz(c.cardId());
        }
        return monsters >= 2 && xyz || monsters >= 1 && (onTop || over);
    }

    /** Invocation Pendule : panneau des monstres Invocables (main et Extra Deck face recto), plusieurs à la fois. */
    private void beginPendulum(DuelView v, int me) {
        Map<Integer, Long> cards = pendulumCandidates(v);
        if (cards.isEmpty()) return;
        selectShown.clear();
        selectShown.putAll(cards);
        beginPick(new HashSet<>(cards.keySet()), 1, Math.min(5, cards.size()), this::beginPendulumZones, Mode.PENDULUM);
    }

    private List<Integer> zonesFor = List.of();                       // monstres à placer, dans l'ordre
    private final List<Integer> zonesChosen = new ArrayList<>();

    /** Invocation Pendule, 2e temps : le joueur choisit la case de chaque monstre, l'un après l'autre. */
    private void beginPendulumZones(List<Integer> monsters) {
        zonesFor = monsters;
        zonesChosen.clear();
        beginPick(Set.of(), 0, 0, x -> {}, Mode.PENDULUM_ZONE);
        if (legalZones().isEmpty()) endPick();
    }

    /** Cases où peut aller le monstre en cours : main → zones principales libres ; Extra Deck → aussi une zone Extra. */
    private List<Integer> legalZones() {
        DuelView v = duel.view();
        List<Integer> out = new ArrayList<>();
        if (v == null || mode != Mode.PENDULUM_ZONE || zonesChosen.size() >= zonesFor.size()) return out;
        int me = duel.bottomPlayer();
        CardView c = duel.card(zonesFor.get(zonesChosen.size()));
        long blocked = v.markers().stream().filter(m -> m.key().equals(DuelView.BLOCKED_ZONES)).mapToLong(DuelView.Marker::value)
                .reduce(0, (a, b) -> a | b);
        for (int i = 0; i < 5; i++)
            if (!occupied(ZoneType.MONSTER_ZONE, me, i) && (blocked >> (me * 5 + i) & 1) == 0) out.add(i);
        boolean emzTaken = occupied(ZoneType.MONSTER_ZONE, me, 5) || occupied(ZoneType.MONSTER_ZONE, me, 6)
                || zonesChosen.stream().anyMatch(z -> z >= 5);
        if (c != null && c.zone() == ZoneType.EXTRA_DECK && !emzTaken)
            for (int z = 5; z <= 6; z++) if (!occupied(ZoneType.MONSTER_ZONE, 1 - me, 11 - z)) out.add(z);
        out.removeAll(zonesChosen);
        return out;
    }

    private void clickZone(double x, double y) {
        for (int z : legalZones()) {
            if (!layout.slot(true, ZoneType.MONSTER_ZONE, z).contains(x, y)) continue;
            zonesChosen.add(z);
            if (zonesChosen.size() == zonesFor.size()) {
                send(new Action.PendulumSummon(zonesFor, zonesChosen));
                endPick();
            } else if (legalZones().isEmpty()) endPick();             // plus de case : on recommence
            return;
        }
    }

    public List<Integer> testLegalZones() { return legalZones(); }

    public void testPickCards(List<Integer> uids) { picks.addAll(uids); confirmPicks(); }

    public void testBeginPendulum() { if (duel.view() != null) beginPendulum(duel.view(), duel.bottomPlayer()); }

    /** Clic sur son Extra Deck : panneau de ses cartes ; choisir un Synchro / Xyz / Lien lance le choix des matériels. */
    private void openExtraDeck() {
        DuelView v = duel.view();
        if (v == null || duel.isSpectator()) return;
        int me = duel.bottomPlayer();
        Map<Integer, Long> cards = new LinkedHashMap<>();
        for (CardView c : v.cards())
            if (c.zone() == ZoneType.EXTRA_DECK && c.controller() == me) cards.put(c.uid(), c.cardId());
        if (cards.isEmpty()) return;
        DuelPrompt p = duel.prompt();
        boolean pendulumsOnly = cards.values().stream().map(DuelScreen::info)          // rien à Invoquer d'ici : on consulte
                .allMatch(i -> i != null && "pendulum".equals(i.subtype()));
        if (mode != Mode.IDLE || pendulumsOnly || p != null && p.kind() != PromptKind.OPEN) {   // un choix attend : lecture seule
            showPile(cards, Component.translatable("ygocraft.ui.pile.extra", cards.size()));
            return;
        }
        selectShown.clear();
        selectShown.putAll(cards);
        selectTitle = "ygocraft.ui.extra_deck";
        beginPick(new HashSet<>(selectShown.keySet()), 1, 1, chosen -> beginMaterials(chosen.getFirst()), Mode.EXTRA_VIEW);
    }

    private void beginMaterials(int extraUid) {
        DuelPrompt p = duel.prompt();
        DuelView v = duel.view();
        CardView card = duel.card(extraUid);
        CardInfo info = card == null || card.hidden() ? null : info(card.cardId());
        boolean contact = info != null && ("fusion".equals(info.subtype()) || "synchro".equals(info.subtype())) && (ClientCardData.contactFusion(card.cardId()) || procedurePick(v, extraUid) >= 0);   // XYZ-Dragon Cannon
        boolean procedure = contact || info != null && java.util.Set.of("synchro", "xyz", "link").contains(info.subtype());
        if (!procedure || p == null || p.kind() != PromptKind.OPEN || !v.phase().startsWith("MAIN")) return;   // simple consultation
        Set<Integer> mine = new HashSet<>();
        boolean either = contact && ClientCardData.contactEitherField(card.cardId());             // Chimeratech Fortress Dragon
        for (CardView c : v.cards())
            if (either && c.zone() == ZoneType.MONSTER_ZONE && c.faceUp()
                    || c.controller() == duel.bottomPlayer() && (c.zone() == ZoneType.MONSTER_ZONE && (c.faceUp() || contact)
                    || contact && c.zone() == ZoneType.SPELL_TRAP_ZONE && c.faceUp() && info(c.cardId()) != null && info(c.cardId()).isMonster()))
                mine.add(c.uid());                                          // une Union équipée compte (W-Wing Catapult)
        if ("synchro".equals(info.subtype()))                               // Synchro Material
            for (CardView c : v.cards())
                if (v.markersOf(c.uid()).stream().anyMatch(m -> m.key().equals(DuelView.Marker.BORROWED_MATERIAL))) mine.add(c.uid());
        if ("synchro".equals(info.subtype()) && v.cards().stream().anyMatch(c -> mine.contains(c.uid())
                && (ClientCardData.handSynchroPartner(c.cardId())
                || v.markersOf(c.uid()).stream().anyMatch(m -> m.key().equals(DuelView.Marker.HAND_MATERIAL)))))           // Eccentric Boy : l'autre Matériel vient de la main
            for (CardView c : v.cards()) {
                CardInfo held = c.hidden() || c.zone() != ZoneType.HAND || c.controller() != duel.bottomPlayer() ? null : info(c.cardId());
                if (held != null && held.isMonster()) mine.add(c.uid());
            }
        if (ClientCardData.xyzDiscards(card.cardId()))                      // Number 99 : la « Magie-Rang-Plus » à défausser
            for (CardView c : v.cards()) {
                CardInfo held = c.hidden() || c.zone() != ZoneType.HAND || c.controller() != duel.bottomPlayer() ? null : info(c.cardId());
                if (held != null && ClientCardData.rankUpSpell(c.cardId())) mine.add(c.uid());
            }
        if (mine.isEmpty()) return;
        int min = java.util.Set.of("synchro", "xyz").contains(info.subtype())
                && !ClientCardData.xyzOnTop(card.cardId()) && !ClientCardData.xyzOnXyz(card.cardId()) ? 2 : 1;
        if (mine.size() < min) return;
        beginPick(mine, min, Math.min(5, mine.size()), chosen -> send(new Action.ProcedureSummon(extraUid, chosen, Action.ANY_ZONE)),
                Mode.MATERIALS);
    }


    /** Marqueur {@code PROCEDURE} de la carte : ses {@code PICK_…}, ou -1 sans procédure. */
    private static int procedurePick(DuelView v, int uid) {
        return shownMarkers(v, uid).stream().filter(m -> m.key().equals(DuelView.Marker.PROCEDURE)).mapToInt(DuelView.Marker::value)
                .findFirst().orElse(-1);
    }

    /** Invocation Spéciale depuis la main (ou le Cimetière) : le serveur dit quoi désigner et vérifie les matériels. */
    private void beginHandProcedure(int handUid, DuelView v, int me) {
        int pick = procedurePick(v, handUid);
        Set<Integer> mine = new HashSet<>();
        for (CardView c : v.cards())
            if (c.zone() == ZoneType.MONSTER_ZONE && (pick == DuelView.Marker.PICK_BOTH
                    || pick == DuelView.Marker.PICK_OWN && c.controller() == me
                    || (pick == DuelView.Marker.PICK_THEIRS || pick == DuelView.Marker.PICK_THEIRS_OR_NONE) && c.controller() != me)) mine.add(c.uid());
        // rien à désigner : demande directe, le serveur vérifie la procédure et demande lui-même les cartes à bannir
        if (mine.isEmpty()) { send(new Action.ProcedureSummon(handUid, List.of(), Action.ANY_ZONE)); return; }
        boolean orNone = pick == DuelView.Marker.PICK_THEIRS_OR_NONE;
        beginPick(mine, 0, orNone ? 1 : Math.min(5, mine.size()), chosen -> send(new Action.ProcedureSummon(handUid, chosen, Action.ANY_ZONE)),
                Mode.MATERIALS);
        ownFieldWithoutPick = orNone;                        // après beginPick, qui le remet à faux
    }
    /** Pour les tests : monstres proposés comme matériels de la procédure de cette carte de la main. */
    public Set<Integer> testProcedureMaterials(int handUid) {
        beginHandProcedure(handUid, duel.view(), duel.bottomPlayer());
        Set<Integer> out = mode == Mode.MATERIALS ? new HashSet<>(pickable) : Set.of();
        endPick();
        return out;
    }

    /** Pour les tests : ouvre le panneau de l'Extra Deck. */
    public void testOpenExtraDeck() { openExtraDeck(); }

    // =========================================================================== choix pendant la résolution

    private final Map<Integer, Long> selectShown = new java.util.LinkedHashMap<>();
    private final Map<Integer, Rect> selectRects = new java.util.LinkedHashMap<>();
    private String selectTitle = "";
    private int answeredSeq = -1;                                // invite déjà répondue (évite de rouvrir le choix)

    /**
     * Panneau central (au-dessus de tout) : cartes candidates en grille — y compris hors du terrain (Extra Deck, deck,
     * Cimetière) ; les cartes cachées apparaissent de dos. Clic = (dé)sélectionner, puis « Confirmer ».
     */
    private void drawSelectPanel(GuiGraphicsExtractor g, int mx, int my) {
        buttons.clear();                                         // les boutons sous le panneau ne sont plus cliquables
        selectRects.clear();
        int n = selectShown.size();
        boolean pile = mode == Mode.PILE_VIEW || pilePick;
        // simple lecture : aucune carte à choisir dans cette pile, donc pas de « Confirmer »
        boolean viewing = mode == Mode.PILE_VIEW || pilePick && java.util.Collections.disjoint(selectShown.keySet(), pickable);
        int cw = Math.max(24, Math.min(54, layout.cardW)), ch = cw * 86 / 59;
        int cols = Math.max(1, Math.min(n, panelRoom() / (cw + 6)));
        int rows = (n + cols - 1) / cols;
        int footer = viewing ? 8 : 30;
        while (cw > 16 && 44 + rows * (ch + 6) + footer > height - 8) {   // beaucoup de cartes : plus petites, tout tient
            cw -= 2;
            ch = cw * 86 / 59;
            cols = Math.max(1, Math.min(n, panelRoom() / (cw + 6)));
            rows = (n + cols - 1) / cols;
        }
        Component title = pile ? pileTitle : mode == Mode.PENDULUM ? Component.translatable("ygocraft.ui.action.pendulum") : Component.translatable(selectTitle);
        int pw = Math.max(Math.max(220, Math.min(width - 8, font.width(title) + 56)), cols * (cw + 6) + 20), ph = 44 + rows * (ch + 6) + footer;
        int px = (width - pw) / 2, py = Math.max(4, (height - ph) / 2);
        g.fill(0, 0, width, height, 0x90000000);
        Theme.panel(g, new Rect(px, py, pw, ph), true);
        Theme.sprite(g, "header", px + 4, py + 4, pw - 8, 15);
        g.centeredText(font, title, width / 2, py + 8, GOLD);
        CardView first = selectShown.isEmpty() ? null : duel.card(selectShown.keySet().iterator().next());
        boolean extraDeck = first != null && first.zone() == ZoneType.EXTRA_DECK;
        extraDeck |= first != null && first.zone() == ZoneType.OVERLAY;          // Matériels : pas d'ordre d'envoi
        g.centeredText(font, viewing ? Component.translatable(extraDeck ? "ygocraft.ui.pile.hint_extra" : "ygocraft.ui.pile.hint")
                : Component.translatable("ygocraft.ui.pick.select", picks.size(), pickMax), width / 2, py + 22, DIM);
        int i = 0;
        for (Map.Entry<Integer, Long> e : selectShown.entrySet()) {
            Rect r = new Rect(px + 10 + (i % cols) * (cw + 6) + (pw - 20 - cols * (cw + 6) + 6) / 2,
                    py + 38 + (i / cols) * (ch + 6), cw, ch);
            selectRects.put(e.getKey(), r);
            ClientImages.CardTexture tex = e.getValue() == 0 ? null : ClientImages.small(e.getValue());
            if (tex != null) blitScaled(g, tex, r.x(), r.y(), r.w(), r.h());
            else if (e.getValue() == 0) drawCardBack(g, r, -1);
            else g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), BACK);
            boolean picked = picks.contains(e.getKey());
            CardView shownCard = duel.card(e.getKey());                        // Pendule face recto dans l'Extra Deck
            if (shownCard != null && shownCard.zone() == ZoneType.EXTRA_DECK && shownCard.faceUp())
                Theme.tag(g, font, "\u2191", r.x() + r.w(), r.y() + 11, r.w(), GOLD, true, textScale());
            if (pilePick && !viewing && !pickable.contains(e.getKey()))          // pas une cible : assombrie (mais consultable)
                g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0xB01C1512);
            else if (pilePick && !viewing && !picked) Theme.frame(g, r, GREEN);
            if (picked) { g.outline(r.x() - 2, r.y() - 2, r.w() + 4, r.h() + 4, GOLD); g.outline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, GOLD); }
            else if (r.contains(mx, my)) g.outline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, TEXT);
            i++;
        }
        if (!pile) {
            Rect see = new Rect(width / 2 - 102, py + ph - 24, 100, 18);
            Theme.button(g, font, see, Component.translatable("ygocraft.ui.see_field"), Theme.Style.STD, true, see.contains(mx, my));
            buttons.add(new UiButton(see, Component.translatable("ygocraft.ui.see_field"), () -> folded = true));
        }
        if (!viewing) {
            Rect ok = new Rect(pile ? width / 2 - 50 : width / 2 + 2, py + ph - 24, 100, 18);
            boolean ready = picks.size() >= pickMin && picks.size() <= pickMax;
            Theme.button(g, font, ok, Component.translatable("ygocraft.prompt.confirm"), Theme.Style.MAIN, ready, ok.contains(mx, my));
            buttons.add(new UiButton(ok, Component.translatable("ygocraft.prompt.confirm"), () -> { if (ready) confirmPicks(); }));
        }
        pilePanel = new Rect(px, py, pw, ph);
        Rect from = mode == Mode.PILE_VIEW ? selectRects.get(pileActionUid) : null;
        if (from != null) {
            g.nextStratum();                                          // les boutons recouvrent les cartes, textes compris
            int y = from.y() + from.h() - 4;
            for (UiButton a : pileActions(pileActionUid)) {
                int bw = Math.max(60, font.width(a.label()) + 12);
                Rect r = new Rect(Math.max(2, Math.min(width - bw - 2, from.x() + from.w() / 2 - bw / 2)), y, bw, 16);
                Theme.button(g, font, r, a.label(), Theme.Style.MAIN, true, r.contains(mx, my));
                buttons.add(0, new UiButton(r, a.label(), a.onClick()));
                y += 18;
            }
        }
        if (mode == Mode.EXTRA_VIEW || pile) {                        // simple consultation : bouton Fermer
            Rect close = new Rect(px + pw - 22, py + 4, 18, 14);
            Theme.button(g, font, close, Component.literal("x"), Theme.Style.DANGER, true, close.contains(mx, my));
            buttons.add(new UiButton(close, Component.literal("x"), this::closePanel));
        }
    }

    /** Un panneau central est ouvert (choix, consultation, ou pile ouverte pendant le choix d'une cible). */
    private boolean panelOpen() {
        return !folded && (mode == Mode.SELECT || mode == Mode.EXTRA_VIEW || mode == Mode.PENDULUM) || mode == Mode.PILE_VIEW || pilePick;
    }

    /** Choix fait directement sur le plateau (cibles, Sacrifices, matériels…), pas dans un panneau. */
    private boolean choosingOnBoard() {
        return mode != Mode.IDLE && mode != Mode.PILE_VIEW && (folded || mode != Mode.SELECT && mode != Mode.EXTRA_VIEW && mode != Mode.PENDULUM);
    }

    /** Ferme le panneau : pendant un choix de cible, on revient au plateau en gardant les cartes déjà choisies. */
    private void closePanel() {
        if (!pilePick) { endPick(); return; }
        pilePick = false;
        panelFocusUid = -1;
        selectShown.clear();
        selectShown.putAll(keptShown);
    }

    /** Le choix en cours accepte des cartes d'un Cimetière ou bannies (le sien ou celui de l'adversaire). */
    private boolean pickableInPiles() {
        DuelView v = duel.view();
        return v != null && choosingOnBoard() && v.cards().stream().anyMatch(c -> pickable.contains(c.uid())
                && (c.zone() == ZoneType.GRAVEYARD || c.zone() == ZoneType.BANISHED));
    }

    private boolean pilePick;                    // pile ouverte PENDANT un choix : ses cartes valides sont sélectionnables
    private final Map<Integer, Long> keptShown = new LinkedHashMap<>();    // cartes du panneau de choix, le temps d'une pile
    private boolean folded;                      // panneau de choix réduit (« Voir le terrain »)

    /** Montre une pile de cartes sans perdre le choix en cours (coches, cartes proposées). */
    private void showPile(Map<Integer, Long> cards, Component title) {
        boolean choosing = mode != Mode.IDLE && mode != Mode.PILE_VIEW;
        if (choosing) {
            keptShown.clear();
            keptShown.putAll(selectShown);
        }
        selectShown.clear();
        selectShown.putAll(cards);
        pileTitle = title;
        pileActionUid = -1;
        if (choosing) pilePick = true;
        else beginPick(Set.of(), 0, 0, chosen -> {}, Mode.PILE_VIEW);
        panelFocusUid = -1;
    }


    // =========================================================================== Cimetières / bannies consultables

    private Component pileTitle = Component.empty();
    private int pileActionUid = -1;              // carte de la pile cliquée : ses boutons d'action sont dessous
    private Rect pilePanel;

    /**
     * Ouvre le Cimetière (ou les bannies) d'un joueur : toutes ses cartes, la dernière envoyée en premier ; survol =
     * détail. Information publique, donc aussi celui de l'adversaire et pour les spectateurs.
     */
    private void openPile(boolean mine, ZoneType zone) {
        DuelView v = duel.view();
        if (v == null) return;
        int player = mine ? duel.bottomPlayer() : 1 - duel.bottomPlayer();
        List<CardView> cards = v.cards().stream().filter(c -> c.zone() == zone && c.controller() == player)
                .sorted(Comparator.comparingInt(CardView::sequence).reversed()).toList();
        if (cards.isEmpty()) return;
        Map<Integer, Long> shown = new LinkedHashMap<>();
        for (CardView c : cards) shown.put(c.uid(), c.cardId());
        String key = zone == ZoneType.EXTRA_DECK ? "ygocraft.ui.pile.extra_" + (duel.isReplay() ? mine ? "replay_mine" : "replay_opp" : "opp")
                : (zone == ZoneType.GRAVEYARD ? "ygocraft.ui.pile.graveyard_" : "ygocraft.ui.pile.banished_") + (mine ? "mine" : "opp");
        showPile(shown, Component.translatable(key, cards.size()));
    }

    /** Actions proposées pour une carte d'une pile : effets du serveur et Invocation depuis le Cimetière. */
    private List<UiButton> pileActions(int uid) {
        List<UiButton> acts = new ArrayList<>();
        DuelPrompt p = duel.prompt();
        CardView c = duel.card(uid);
        DuelView v = duel.view();
        if (p == null || c == null || v == null) return acts;
        Rect none = new Rect(0, 0, 0, 0);
        long offered = p.activatable().stream().filter(e -> e.uid() == uid).count();
        for (ActivatableEffect e : p.activatable())
            if (e.uid() == uid) acts.add(new UiButton(none, Component.translatable(offered > 1 || e.effectKey().equals("pendulum_scale") ? "ygocraft.ui.action.activate."
                    + (e.effectKey().startsWith("borrowed_") ? "borrowed" : e.effectKey()) : "ygocraft.ui.action.activate"),
                    () -> { endPick(); activate(e); }));
        if (p.kind() == PromptKind.OPEN && v.phase().startsWith("MAIN") && !c.hidden() && c.zone() == ZoneType.GRAVEYARD
                && c.controller() == duel.bottomPlayer() && procedurePick(v, c.uid()) >= 0)
            acts.add(new UiButton(none, Component.translatable("ygocraft.ui.action.special_summon"),
                    () -> { endPick(); send(new Action.ProcedureSummon(uid, List.of(), Action.ANY_ZONE)); }));
        return acts;
    }

    /** Clic sur une zone Cimetière / bannies (la sienne ou celle de l'adversaire) ? */
    private boolean clickPile(double x, double y) {
        DuelPrompt p = duel.prompt();
        boolean choosing = mode != Mode.IDLE;
        for (boolean mine : new boolean[]{true, false})
            for (ZoneType z : List.of(ZoneType.GRAVEYARD, ZoneType.BANISHED)) {
                Rect r = layout.slot(mine, z, 0);
                if (r == null || !r.contains(x, y)) continue;
                // carte du dessus avec une action possible (effet depuis le Cimetière) : aussi sélectionnée, pour que son
                // bouton « Activer » soit là quand on referme la pile
                if (!choosing) for (Map.Entry<Integer, Rect> e : cardRects.entrySet())
                    if (e.getValue().equals(r) && p != null && p.activatable().stream().anyMatch(a -> a.uid() == e.getKey()))
                        selectedUid = e.getKey();
                openPile(mine, z);
                return panelOpen();
            }
        Rect oppExtra = layout.slot(false, ZoneType.EXTRA_DECK, 0);
        if (oppExtra != null && oppExtra.contains(x, y)) {
            openPile(false, ZoneType.EXTRA_DECK);
            return panelOpen();
        }
        return false;
    }

    // =========================================================================== cartes révélées

    private record Reveal(int player, long cardId, long start) {}
    private final java.util.ArrayDeque<Reveal> reveals = new java.util.ArrayDeque<>();
    private Rect revealRect;
    private static final long REVEAL_MS = 4000;

    /** Carte ajoutée à la main depuis le Deck (recherche) : montrée aux deux joueurs quelques secondes (clic = fermer). */
    private void drawReveal(GuiGraphicsExtractor g, int mx, int my) {
        revealRect = null;
        long now = System.currentTimeMillis();
        while (!reveals.isEmpty() && now - reveals.peekFirst().start() > REVEAL_MS) {
            reveals.pollFirst();
            if (!reveals.isEmpty()) {                   // la suivante commence maintenant
                Reveal next = reveals.pollFirst();
                reveals.addFirst(new Reveal(next.player(), next.cardId(), now));
            }
        }
        Reveal r = reveals.peekFirst();
        if (r == null) return;
        int cw = Math.max(40, Math.min(80, layout.cardW * 3 / 2)), ch = cw * 86 / 59;
        boolean mine = r.player() == duel.bottomPlayer();
        Component title = Component.translatable(mine ? "ygocraft.ui.reveal.mine" : "ygocraft.ui.reveal.opp");
        CardInfo info = info(r.cardId());
        String name = info == null ? "" : info.name();
        int pw = Math.max(cw + 20, Math.max(font.width(title), font.width(name)) + 16), ph = ch + 40;
        int px = (width - pw) / 2, py = Math.max(4, height / 2 - ph / 2 - 30);
        g.nextStratum();
        Theme.panel(g, new Rect(px, py, pw, ph), true);
        g.centeredText(font, title, width / 2, py + 5, GOLD);
        Rect card = new Rect(width / 2 - cw / 2, py + 17, cw, ch);
        ClientImages.CardTexture tex = ClientImages.small(r.cardId());
        if (tex != null) blitScaled(g, tex, card.x(), card.y(), card.w(), card.h());
        else g.fill(card.x(), card.y(), card.x() + card.w(), card.y() + card.h(), BACK);
        g.centeredText(font, font.plainSubstrByWidth(name, pw - 8), width / 2, py + ph - 14, TEXT);
        revealRect = new Rect(px, py, pw, ph);
    }

    /** Pour les tests : ouvre un Cimetière / les bannies comme un clic sur la zone. */
    public boolean testOpenPile(boolean mine, ZoneType zone) {
        endPick();                                       // comme un clic sur la zone, depuis l'état normal
        Rect r = layout.slot(mine, zone, 0);
        if (r == null || !clickPile(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0)) openPile(mine, zone);
        return mode == Mode.PILE_VIEW;
    }

    public void testClosePile() { if (mode == Mode.PILE_VIEW || pilePick) closePanel(); }

    /** Pour les tests : commence un choix de cibles comme un clic sur « Activer ». */
    public void testActivate(ActivatableEffect e) { endPick(); activate(e); }

    /** Pour les tests : clic réel sur une pile pendant un choix. @return vrai si son panneau s'ouvre sans perdre le choix */
    public boolean testClickPileWhileChoosing(boolean mine, ZoneType zone) {
        Rect r = layout.slot(mine, zone, 0);
        mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0,
                new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
        return pilePick && mode == Mode.TARGETS;
    }

    public List<Integer> testPicks() { return List.copyOf(picks); }

    /** Pour les tests : ferme panneaux et cartes révélées, et considère l'invite en cours comme traitée. */
    public void testClearOverlays() {
        reveals.clear();
        endPick();
        if (duel.prompt() != null) answeredSeq = duel.prompt().seq();
    }

    /** Pour les tests : cartes révélées en attente d'affichage (identifiants). */
    public List<Long> testReveals() { return reveals.stream().map(Reveal::cardId).toList(); }

    /** Pour les tests : affiche une carte révélée (comme à la réception de l'événement). */
    public void testReveal(int player, long cardId) { reveals.addLast(new Reveal(player, cardId, System.currentTimeMillis())); }
    /** Pour les tests : uids proposés dans le panneau de choix. */
    public List<Integer> testSelectCandidates() { return List.copyOf(selectShown.keySet()); }

    /** Pour les tests : clic sur une carte du panneau de choix. */
    public boolean testClickSelect(int uid) {
        Rect r = selectRects.get(uid);
        if (r == null) return false;
        return mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0,
                new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
    }

    // =========================================================================== entrées

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x(), y = event.y();
        for (UiButton b : List.copyOf(buttons)) {
            if (b.rect().contains(x, y)) { b.onClick().run(); return true; }
        }
        if (optionPrompt != null && !optionFolded()) {               // longue liste d'options : seuls ses boutons et la recherche
            super.mouseClicked(event, doubleClick);
            return true;
        }
        if (revealRect != null && revealRect.contains(x, y)) { reveals.pollFirst(); return true; }   // carte révélée : fermer
        if (duel.isReplay() && replayControls.click(x, y)) return true;
        if (mode == Mode.PENDULUM_ZONE) { clickZone(x, y); return true; }
        if (mode == Mode.PILE_VIEW) {                                 // consultation : un clic hors du panneau le ferme
            for (Map.Entry<Integer, Rect> e : selectRects.entrySet())     // clic sur une carte = son détail reste affiché
                if (e.getValue().contains(x, y)) {
                    panelFocusUid = e.getKey();
                    int uid = e.getKey();             // effet depuis le Cimetière : bouton sous la carte, et en bas à gauche une fois fermé
                    pileActionUid = uid;
                    if (!pileActions(uid).isEmpty()) selectedUid = uid;
                    return true;
                }
            if (pilePanel == null || !pilePanel.contains(x, y)) endPick();
            return true;
        }
        if (panelOpen()) {      // panneau de choix : seules ses cartes réagissent
            for (Map.Entry<Integer, Rect> e : selectRects.entrySet()) {
                if (!e.getValue().contains(x, y)) continue;
                int uid = e.getKey();
                panelFocusUid = uid;                                  // détail de la carte cliquée (effet, ATK…)
                if (pilePick && !pickable.contains(uid)) return true;  // consultable, mais pas une cible
                if (pilePick && pickMax == 1) picks.clear();           // une seule cible : le nouveau clic remplace
                if (picks.contains(uid)) picks.remove(Integer.valueOf(uid));
                else if (picks.size() < pickMax) picks.add(uid);
                return true;
            }
            if (pilePick && pilePanel != null && !pilePanel.contains(x, y)) closePanel();
            return true;
        }
        // terrain accessible (même pendant un choix) : Extra Deck, Cimetières, bannies
        Rect extraPile = layout.slot(true, ZoneType.EXTRA_DECK, 0);
        if (extraPile != null && extraPile.contains(x, y)) {
            if (duel.isReplay()) openPile(true, ZoneType.EXTRA_DECK); else openExtraDeck();
            return true;
        }
        if (clickPile(x, y)) return true;
        for (Map.Entry<Integer, Rect> e : cardRects.entrySet()) {
            if (!e.getValue().contains(x, y)) continue;
            int uid = e.getKey();
            selectedUid = uid;                                       // détail de toute carte cliquée
            confirmSurrender = false;
            if (mode != Mode.IDLE) {
                if (pickable.contains(uid)) {
                    if (picks.contains(uid)) picks.remove(Integer.valueOf(uid));
                    else if (picks.size() < pickMax) picks.add(uid);
                    if (mode == Mode.ATTACK && picks.size() == 1) { confirmPicks(); }
                }
            } else {
                pressUid = uid; pressX = x; pressY = y; dragX = x; dragY = y;
            }
            return true;
        }
        if (mode == Mode.IDLE) selectedUid = -1;
        return super.mouseClicked(event, doubleClick);
    }

    // =========================================================================== glisser-déposer

    private int pressUid = -1;
    private double pressX, pressY, dragX, dragY;
    private boolean dragging;
    /** Monstre dont l'attaque vient d'être lâchée à la souris : la fenêtre de réponse à sa propre déclaration est passée seule. */
    private int draggedAttacker = -1, draggedSeq;

    /** Une cible de dépôt valide : où elle est, et ce qui se passe si on lâche la carte dessus. */
    private record DropTarget(Rect rect, java.util.function.Consumer<Boolean> onDrop) {}

    /**
     * Cibles valides pour la carte glissée (le serveur reste seul juge ; ceci ne fait que proposer).
     * Main → case de Monstre (Invoquer, Maj = Poser) ; Magie/Piège → case Magie-Piège libre
     * (Magie activable = Activer, sinon Poser ; Maj = Poser) ; monstre en Battle Phase → monstre adverse (attaque),
     * ou n'importe quelle case adverse si l'adversaire n'a aucun monstre (attaque directe).
     */
    private List<DropTarget> dropTargets(int uid) {
        List<DropTarget> out = new ArrayList<>();
        DuelView v = duel.view();
        DuelPrompt prompt = duel.prompt();
        CardView c = duel.card(uid);
        if (v == null || c == null || prompt == null || duel.isSpectator() || c.controller() != duel.bottomPlayer()) return out;
        CardInfo info = c.hidden() ? null : info(c.cardId());
        boolean open = prompt.kind() == PromptKind.OPEN;
        boolean main = v.phase().startsWith("MAIN");
        int me = duel.bottomPlayer();

        if (c.zone() == ZoneType.HAND && info != null && open && main) {
            if (info.isMonster() && !info.needsSpecialProcedure()) {
                int tributes = tributesFor(c, info);
                for (int i = 0; i < 5; i++) {
                    int zone = i;
                    if (!occupied(ZoneType.MONSTER_ZONE, me, i) || tributes > 0)
                        out.add(new DropTarget(layout.slot(true, ZoneType.MONSTER_ZONE, i), shift -> summon(uid, shift ? tributes : fewerForSummon(c, tributes), shift, zone)));
                }
                // monstre Pendule : on peut aussi le poser comme Échelle dans une zone Pendule libre (à part)
                if (info.isPendulum()) {
                    for (int pz : new int[]{PlayerState.PENDULUM_LEFT, PlayerState.PENDULUM_RIGHT}) {
                        if (occupied(ZoneType.SPELL_TRAP_ZONE, me, pz)) continue;
                        out.add(new DropTarget(layout.slot(true, ZoneType.SPELL_TRAP_ZONE, pz),
                                shift -> send(new Action.ActivatePendulumScale(uid, pz))));
                    }
                }
            } else if (!info.isMonster()) {
                ActivatableEffect act = prompt.activatable().stream().filter(e -> e.uid() == uid).findFirst().orElse(null);
                if ("field".equals(info.subtype())) {
                    out.add(new DropTarget(layout.slot(true, ZoneType.FIELD_ZONE, 0),
                            shift -> { if (act != null && !shift) activate(act); else send(new Action.SetSpellTrap(uid)); }));
                } else {
                    for (int i = 0; i < 5; i++) {
                        int zone = i;
                        if (occupied(ZoneType.SPELL_TRAP_ZONE, me, i)) continue;
                        out.add(new DropTarget(layout.slot(true, ZoneType.SPELL_TRAP_ZONE, i), shift -> {
                            if (act != null && !shift && "spell".equals(info.kind())) activate(act);
                            else send(new Action.SetSpellTrap(uid, zone));
                        }));
                    }
                }
            }
        }
        // en Main Phase 1 aussi (sauf au 1er tour) : le serveur passe en Battle Phase puis déclare l'attaque
        boolean canAttackNow = v.phase().startsWith("BATTLE") || v.phase().startsWith("MAIN1") && v.turnNumber() > 1 && v.turnPlayer() == me;
        if (c.zone() == ZoneType.MONSTER_ZONE && open && canAttackNow
                && (c.position() == com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK || attacksInDefense(v, uid))) {
            List<CardView> theirs = v.cards().stream().filter(x -> x.zone() == ZoneType.MONSTER_ZONE && x.controller() != me).toList();
            for (CardView t : theirs) {
                Rect r = cardRects.get(t.uid());
                if (r != null) out.add(new DropTarget(r, shift -> dragAttack(uid, t.uid())));
            }
            if (theirs.isEmpty()) {
                for (int i = 0; i < 5; i++)
                    out.add(new DropTarget(layout.slot(false, ZoneType.MONSTER_ZONE, i),
                            shift -> dragAttack(uid, Action.DeclareAttack.DIRECT)));
            }
            if (theirs.isEmpty() || canAttackDirectly(v, uid))       // lâcher sur les LP adverses = attaque directe
                out.add(new DropTarget(layout.oppLp, shift -> dragAttack(uid, Action.DeclareAttack.DIRECT)));
        }
        return out;
    }

    private void dragAttack(int attacker, int target) {
        draggedAttacker = attacker;
        draggedSeq = duel.prompt().seq();
        send(new Action.DeclareAttack(attacker, target));
    }

    private boolean occupied(ZoneType zone, int player, int seq) {
        return duel.view().cards().stream().anyMatch(x -> x.zone() == zone && x.controller() == player && x.sequence() == seq);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (pressUid >= 0 && mode == Mode.IDLE) {
            dragX = event.x();
            dragY = event.y();
            if (!dragging && Math.hypot(dragX - pressX, dragY - pressY) > 5 && !dropTargets(pressUid).isEmpty()) dragging = true;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging) {
            int uid = pressUid;
            for (DropTarget t : dropTargets(uid)) {
                if (t.rect().contains(event.x(), event.y())) { t.onDrop().accept(event.hasShiftDown()); break; }
            }
            dragging = false;
            pressUid = -1;
            return true;
        }
        pressUid = -1;
        return super.mouseReleased(event);
    }

    /** Carte qui suit la souris + cases où on peut la lâcher (vert, la case survolée plus vive). */
    private void drawDrag(GuiGraphicsExtractor g) {
        if (!dragging) return;
        for (DropTarget t : dropTargets(pressUid)) {
            Rect r = t.rect();
            boolean over = r.contains(dragX, dragY);
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), over ? 0x6040FF70 : 0x2040FF70);
            g.outline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, over ? 0xFF7CFF9A : 0xA040FF70);
        }
        CardView c = duel.card(pressUid);
        if (c == null) return;
        int w = layout.cardW, h = layout.cardH;
        Rect ghost = new Rect((int) dragX - w / 2, (int) dragY - h / 2, w, h);
        g.fill(ghost.x() + 4, ghost.y() + 6, ghost.x() + w + 4, ghost.y() + h + 6, 0x80000000);
        ClientImages.CardTexture tex = c.hidden() ? null : ClientImages.small(c.cardId());
        if (tex != null) blitScaled(g, tex, ghost.x(), ghost.y(), w, h);
        else g.fill(ghost.x(), ghost.y(), ghost.x() + w, ghost.y() + h, frameColor(info(c.cardId())));
        g.outline(ghost.x() - 1, ghost.y() - 1, w + 2, h + 2, 0xFFFFF2C0);
    }

    /** Pour les tests client : simule un glisser-déposer complet d'une carte vers un point de l'écran. */
    public void testDrag(int uid, double toX, double toY, boolean shift) {
        Rect from = cardRects.get(uid);
        if (from == null) return;
        selectedUid = uid;
        pressUid = uid;
        pressX = from.x() + from.w() / 2.0;
        pressY = from.y() + from.h() / 2.0;
        dragX = toX;
        dragY = toY;
        dragging = !dropTargets(uid).isEmpty();
        if (!dragging) { pressUid = -1; return; }
        for (DropTarget t : dropTargets(uid)) {
            if (t.rect().contains(toX, toY)) { t.onDrop().accept(shift); break; }
        }
        dragging = false;
        pressUid = -1;
    }

    /** Pour les tests client : rectangle d'une case du terrain. */
    public Rect testSlot(boolean mine, ZoneType zone, int index) { return layout.slot(mine, zone, index); }

    // =========================================================================== petites animations

    private final Map<Integer, float[]> shownPos = new HashMap<>();        // position affichée (glisse vers la vraie)
    private int lungeAttacker = -1, lungeTarget = -1;
    private long lungeStart;
    private record FloatingText(String text, float x, float y, int color, long start) {}
    private final List<FloatingText> floating = new ArrayList<>();
    private final CoinDiceFx coinDiceFx = new CoinDiceFx();
    private final com.ygocraft.mod.client.fx.DuelFx duelFx = new com.ygocraft.mod.client.fx.DuelFx();

    /** Fait glisser la carte depuis sa position précédente (pioche, invocation, retour en main…). */
    private Rect animated(CardView c, Rect target) {
        float[] p = shownPos.get(c.uid());
        if (p == null) {
            // nouvelle carte à l'écran : elle part de la pioche si elle arrive en main, sinon apparaît sur place
            Rect from = c.zone() == ZoneType.HAND
                    ? layout.slot(c.controller() == duel.bottomPlayer(), ZoneType.DECK, 0) : target;
            p = new float[]{from.x(), from.y()};
            shownPos.put(c.uid(), p);
        }
        p[0] += (target.x() - p[0]) * 0.22f;
        p[1] += (target.y() - p[1]) * 0.22f;
        if (Math.abs(target.x() - p[0]) < 0.5f && Math.abs(target.y() - p[1]) < 0.5f) { p[0] = target.x(); p[1] = target.y(); }
        Rect r = new Rect(Math.round(p[0]), Math.round(p[1]), target.w(), target.h());
        // l'attaquant fonce vers sa cible puis revient (0,45 s)
        if (c.uid() == lungeAttacker) {
            float t = (System.currentTimeMillis() - lungeStart) / 450f;
            if (t >= 1) lungeAttacker = -1;
            else {
                Rect to = lungeTarget >= 0 ? cardRects.get(lungeTarget) : layout.oppLp;
                if (to != null) {
                    float k = (float) Math.sin(Math.PI * t) * 0.7f;
                    r = new Rect(Math.round(r.x() + (to.x() + to.w() / 2f - r.x() - r.w() / 2f) * k),
                            Math.round(r.y() + (to.y() + to.h() / 2f - r.y() - r.h() / 2f) * k), r.w(), r.h());
                }
            }
        }
        return r;
    }

    /** Consomme les événements reçus pour déclencher les effets visuels. */
    private void consumeEvents() {
        if (duel.view() == null) return;
        int me = duel.bottomPlayer();
        for (var ev = duel.pollAnimation(); ev != null; ev = duel.pollAnimation()) {
            duelFx.accept(ev, duel::card, cardRects, layout, me);
            switch (ev) {
                case com.ygocraft.engine.event.DuelEvent.AttackDeclared a -> {
                    lungeAttacker = a.attackerUid();
                    lungeTarget = a.targetUid();
                    lungeStart = System.currentTimeMillis();
                }
                case com.ygocraft.engine.event.DuelEvent.LifePointsChanged l -> {
                    int delta = l.newLp() - l.oldLp();
                    Rect panel = l.player() == me ? layout.myLp : layout.oppLp;
                    floating.add(new FloatingText((delta > 0 ? "+" : "") + delta, panel.x() + panel.w() - 50,
                            panel.y() + (l.player() == me ? -6 : panel.h() + 4), delta < 0 ? RED : GREEN, System.currentTimeMillis()));
                }
                case com.ygocraft.engine.event.DuelEvent.CardRevealed rv ->        // recherche : carte montrée aux deux joueurs
                        reveals.addLast(new Reveal(rv.player(), rv.cardId(), System.currentTimeMillis()));
                case com.ygocraft.engine.event.DuelEvent.AttackReplay r -> {      // « Rejeu » au-dessus du terrain
                    Rect panel = layout.myLp;
                    floating.add(new FloatingText(Component.translatable("ygocraft.ui.replay").getString(),
                            width / 2 - 30, panel.y() - 40, GOLD, System.currentTimeMillis()));
                }
                case com.ygocraft.engine.event.DuelEvent.DiceRolled d -> coinDiceFx.die(d.value(), System.currentTimeMillis());
                case com.ygocraft.engine.event.DuelEvent.Declared q ->            // Type / nom déclaré à l'activation
                        floating.add(new FloatingText(optionLabel(q.optionKey()).getString(),
                                width / 2f - 30, layout.myLp.y() - 60, GOLD, System.currentTimeMillis() + 600));
                case com.ygocraft.engine.event.DuelEvent.CoinTossed c -> coinDiceFx.coin(c.heads(), System.currentTimeMillis());
                default -> { }
            }
        }
    }

    /** Dégâts / soins qui montent en s'estompant pendant 1,4 s. */
    private void drawFloating(GuiGraphicsExtractor g) {
        long now = System.currentTimeMillis();
        floating.removeIf(f -> now - f.start() > 1400);
        for (FloatingText f : floating) {
            float t = Math.max(0, now - f.start()) / 1400f;          // un départ dans le futur = reste affiché plus longtemps
            int alpha = (int) (255 * (1 - t * t));
            g.pose().pushMatrix();
            g.pose().translate(f.x(), f.y() - 18 * t);
            g.pose().scale(1.5f, 1.5f);
            g.text(font, f.text(), 0, 0, (Math.max(alpha, 8) << 24) | (f.color() & 0xFFFFFF), true);
            g.pose().popMatrix();
        }
    }

    private void send(Action action) {
        if (duel.duelId() == null || duel.isSpectator() || duel.closed() != null) return;
        if (testSent != null) testSent.add(action);
        else YgoClientNetworking.send(new DuelActionMsg(duel.duelId(), duel.seq(), action));
        selectedUid = -1;
    }

    // =========================================================================== accès pour les tests automatisés

    private List<Action> testSent;

    /** Tests client : retient les actions au lieu de les envoyer, et renvoie la liste (vivante). */
    public List<Action> testCaptureSends() { return testSent = new ArrayList<>(); }

    /** Carte dont le détail est affiché, puis oubli (tests client). */
    public int testTakeDetailUid() { int uid = detailUid; detailUid = -1; return uid; }

    /** Clic au centre d'une case du terrain (tests client). */
    public void testClickMonsterZone(int index) {
        Rect r = layout.slot(true, ZoneType.MONSTER_ZONE, index);
        mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0,
                new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
    }

    public void testClickZone(boolean mine, ZoneType zone) {
        Rect r = layout.slot(mine, zone, 0);
        mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0,
                new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
    }

    /** Texte tapé dans la recherche d'options (tests client). */
    public String testSearchText() { return optionSearch.getValue(); }

    /** Positions des cartes affichées à la dernière image (tests client). */
    public Map<Integer, Rect> testCardRects() { return Map.copyOf(cardRects); }

    /** Clés de traduction des boutons affichés à la dernière image (tests client). */
    public List<String> testButtonKeys() {
        List<String> keys = new ArrayList<>();
        for (UiButton b : buttons)
            if (b.label().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t) keys.add(t.getKey());
        return keys;
    }

    /** Simule la molette sur le panneau de détail (tests client). */
    public void testScrollDetail(double amount) {
        Rect p = layout.detailPanel;
        mouseScrolled(p.x() + p.w() / 2.0, p.y() + p.h() / 2.0, 0, amount);
    }

    /** Simule un clic au centre d'une carte (passe par le vrai code de clic). */
    public boolean testClickCard(int uid) {
        Rect r = cardRects.get(uid);
        if (r == null) return false;
        return mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0,
                new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
    }

    /** Simule un clic sur le bouton portant cette clé de traduction. */
    public boolean testClickButton(String key) {
        for (UiButton b : List.copyOf(buttons)) {
            if (b.label().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals(key)) {
                Rect r = b.rect();
                return mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0,
                        new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
            }
        }
        return false;
    }

    // =========================================================================== utilitaires

    private static CardInfo info(long cardId) {
        return ClientCardData.get(cardId, com.ygocraft.mod.client.ClientConfig.cardLanguage());
    }

    /** Couleur de cadre officielle approximative selon le type. */
    private static int frameColor(CardInfo info) {
        if (info == null) return 0xFF777777;
        return switch (info.kind()) {
            case "spell" -> 0xFF1D9E74;
            case "trap" -> 0xFFBC5A84;
            default -> switch (info.subtype()) {
                case "normal" -> 0xFFFDE68A;
                case "fusion" -> 0xFFA086B7;
                case "synchro" -> 0xFFE8E8E8;
                case "xyz" -> 0xFF5A5A66;
                case "ritual" -> 0xFF9DB5CC;
                default -> 0xFFFF8B53;
            };
        };
    }
}
