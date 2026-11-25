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
}
