package com.ygocraft.core;

import com.ygocraft.core.settings.ClientSettings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClientSettingsTest {
    @Test
    void roundTripAndTolerantParsing() {
        ClientSettings s = ClientSettings.DEFAULT.withHighlightPlayable(false).withCardLanguage("en");
        assertEquals(s, ClientSettings.parse(s.toJson()));
        assertEquals(ClientSettings.DEFAULT, ClientSettings.parse("pas du json"), "fichier corrompu → défauts");
        assertEquals(ClientSettings.DEFAULT, ClientSettings.parse(null));
        ClientSettings partial = ClientSettings.parse("{ \"response_prompts\": false, \"highlight_playable\": \"oui\", \"image_cache_mb\": 1 }");
        assertFalse(partial.responsePrompts());
        assertTrue(partial.highlightPlayable(), "mauvais type → défaut");
        assertEquals(64, partial.imageCacheMb(), "quota borné");
    }

    @Test
    void cardLanguageFollowsTheGameUnlessForced() {
        assertEquals("fr", ClientSettings.DEFAULT.effectiveCardLanguage("fr_fr"));
        assertEquals("en", ClientSettings.DEFAULT.effectiveCardLanguage("en_us"));
        assertEquals("en", ClientSettings.DEFAULT.withCardLanguage("EN").effectiveCardLanguage("fr_fr"));
        ClientSettings s = ClientSettings.DEFAULT;
        for (int i = 0; i < ClientSettings.LANGUAGES.size(); i++) s = s.nextCardLanguage();
        assertEquals(ClientSettings.AUTO, s.cardLanguage(), "le bouton fait le tour des langues");
    }

    @Test
    void sleeveIsSavedAndUnknownSleevesFallBackToTheClassicBack() {
        var s = ClientSettings.DEFAULT.withSleeve("plain_blue");
        assertEquals("plain_blue", ClientSettings.parse(s.toJson()).sleeve());
        assertEquals(com.ygocraft.core.settings.Sleeves.CLASSIC, ClientSettings.DEFAULT.withSleeve("../../evil").sleeve());
        assertEquals(1 + 2 * com.ygocraft.core.settings.Sleeves.COLORS.size(), com.ygocraft.core.settings.Sleeves.ALL.size(),
                "dos de base + dos de base en couleurs + dos unis");
        assertTrue(com.ygocraft.core.settings.Sleeves.isValid("classic_red"));
        var msg = new com.ygocraft.core.protocol.Message.DuelSleeves("d", "classic", "plain_gold");
        assertEquals(msg, com.ygocraft.core.protocol.ProtocolCodec.decode(com.ygocraft.core.protocol.ProtocolCodec.encode(msg)));
        var set = new com.ygocraft.core.protocol.Message.SetSleeve("plain_red");
        assertEquals(set, com.ygocraft.core.protocol.ProtocolCodec.decodeFromClient(com.ygocraft.core.protocol.ProtocolCodec.encode(set)));
    }

    @Test
    void pixelArtIsOnByDefaultAndSaved() {
        assertTrue(ClientSettings.DEFAULT.pixelArt(), "style Minecraft par défaut");
        assertTrue(ClientSettings.parse("{}").pixelArt(), "ancien fichier sans le champ → activé");
        ClientSettings off = ClientSettings.DEFAULT.withPixelArt(false);
        assertFalse(ClientSettings.parse(off.toJson()).pixelArt());
        assertEquals(off, ClientSettings.parse(off.toJson()));
        assertFalse(off.withSleeve("plain_red").withCardLanguage("fr").withCustomBack(false).pixelArt(),
                "les autres réglages ne réactivent pas la pixellisation");
        assertTrue(ClientSettings.parse("{ \"pixel_art\": \"non\" }").pixelArt(), "mauvais type → défaut");
    }

    @Test
    void pixelArtShrinksByAveragingBlocksAndFlattensColours() {
        // 4×2 : moitié gauche rouge, moitié droite bleue → 2×1 : un pixel rouge, un pixel bleu
        int R = 0xFFFF0000, B = 0xFF0000FF;
        var img = new com.ygocraft.core.image.PixelArt.Image(4, 2, new int[]{R, R, B, B, R, R, B, B});
        var px = com.ygocraft.core.image.PixelArt.pixelate(img, 2, 24);
        assertEquals(2, px.width());
        assertEquals(1, px.height());
        assertArrayEquals(new int[]{R, B}, px.argb());
        // moyenne d'un bloc noir / blanc : gris, ramené au niveau le plus proche
        var bw = new com.ygocraft.core.image.PixelArt.Image(2, 1, new int[]{0xFF000000, 0xFFFFFFFF});
        int grey = com.ygocraft.core.image.PixelArt.pixelate(bw, 1, 24).argb()[0];
        assertEquals(0xFF, grey >>> 24);
        int r = (grey >> 16) & 0xFF;
        assertEquals(r, (grey >> 8) & 0xFF);
        assertEquals(r, grey & 0xFF);
        assertTrue(Math.abs(r - 128) <= 6, "gris moyen : " + r);
        assertEquals(0, Math.round(r * 23 / 255.0) * 255.0 / 23 - r, 0.51, "sur un des 24 niveaux");
    }

    @Test
    void pixelArtKeepsTheCardProportionsAndNeverEnlarges() {
        int w = 168, h = 246;
        int[] argb = new int[w * h];
        for (int i = 0; i < argb.length; i++) argb[i] = 0xFF000000 | ((i * 7919) & 0xFFFFFF);
        var scan = com.ygocraft.core.image.PixelArt.pixelate(new com.ygocraft.core.image.PixelArt.Image(w, h, argb),
                com.ygocraft.core.image.PixelArt.CARD_WIDTH, com.ygocraft.core.image.PixelArt.LEVELS);
        assertEquals(64, scan.width());
        assertEquals(94, scan.height(), "proportions d'une carte conservées");
        for (int p : scan.argb()) {
            assertEquals(0xFF, p >>> 24, "opaque reste opaque");
            for (int c : new int[]{(p >> 16) & 0xFF, (p >> 8) & 0xFF, p & 0xFF}) {
                double level = c * 23 / 255.0;
                assertEquals(Math.round(level), level, 0.06, "canal sur un niveau de la palette : " + c);
            }
        }
        var tiny = com.ygocraft.core.image.PixelArt.pixelate(new com.ygocraft.core.image.PixelArt.Image(10, 5, new int[50]), 64, 24);
        assertEquals(10, tiny.width(), "jamais agrandie");
        assertEquals(5, tiny.height());
        var transparent = com.ygocraft.core.image.PixelArt.pixelate(new com.ygocraft.core.image.PixelArt.Image(2, 2,
                new int[]{0, 0, 0xFFFFFFFF, 0xFFFFFFFF}), 1, 24);
        assertEquals(0x80, transparent.argb()[0] >>> 24, "transparence moyennée");
        assertThrows(IllegalArgumentException.class, () -> new com.ygocraft.core.image.PixelArt.Image(2, 2, new int[3]));
    }

    @Test
    void soundsAndAnimationsAreOnByDefaultAndCanBeTurnedOff() {
        assertTrue(ClientSettings.DEFAULT.effects());
        assertTrue(ClientSettings.parse("{}").effects(), "ancien fichier → activé");
        ClientSettings off = ClientSettings.DEFAULT.withEffects(false);
        assertFalse(ClientSettings.parse(off.toJson()).effects());
        assertFalse(off.withPixelArt(false).withSleeve("plain_red").effects(), "les autres réglages ne la réactivent pas");
        assertTrue(off.withEffects(true).withPixelArt(false).pixelArt() == false);
    }

    @Test
    void onlyTheRarestCardsGetARevealEffect() {
        for (String none : new String[]{"common", "short_print", "super_short_print", "rare", "", null, "starfoil_common"})
            assertEquals(com.ygocraft.core.booster.RevealTier.NONE, com.ygocraft.core.booster.RevealTier.of(none), String.valueOf(none));
        assertEquals(com.ygocraft.core.booster.RevealTier.SUPER, com.ygocraft.core.booster.RevealTier.of("super_rare"));
        assertEquals(com.ygocraft.core.booster.RevealTier.ULTRA, com.ygocraft.core.booster.RevealTier.of("ultra_rare"));
        assertEquals(com.ygocraft.core.booster.RevealTier.SECRET, com.ygocraft.core.booster.RevealTier.of("secret_rare"));
        assertEquals(com.ygocraft.core.booster.RevealTier.SECRET, com.ygocraft.core.booster.RevealTier.of("Ultimate_Rare"), "les plus hautes l'emportent");
        assertEquals(com.ygocraft.core.booster.RevealTier.SECRET, com.ygocraft.core.booster.RevealTier.of("ghost_rare"));
        assertFalse(com.ygocraft.core.booster.RevealTier.SUPER.veryRare());
        assertTrue(com.ygocraft.core.booster.RevealTier.ULTRA.veryRare());
        assertTrue(com.ygocraft.core.booster.RevealTier.SECRET.veryRare());
    }

    @Test
    void duelBackgroundIsOpaqueByDefaultAndCanBeMadeTransparent() {
        assertFalse(ClientSettings.DEFAULT.transparentDuel(), "fond de base par défaut");
        assertFalse(ClientSettings.parse("{}").transparentDuel());
        ClientSettings t = ClientSettings.DEFAULT.withTransparentDuel(true);
        assertTrue(ClientSettings.parse(t.toJson()).transparentDuel());
        assertTrue(t.withEffects(false).withPixelArt(false).withSleeve("plain_red").transparentDuel(), "conservé par les autres réglages");
        assertEquals(t, ClientSettings.parse(t.toJson()));
    }
}
