package com.ygocraft.core;

import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.config.ServerConfigParser;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ServerConfigTest {

    static final Path RECOMMENDED = Path.of("..", "mod", "src", "main", "resources", "ygocraft", "banlist.recommended.json");

    static ServerConfigParser.Result parseFile(Path p) throws Exception {
        com.ygocraft.core.rules.Banlist rec;
        try (Reader r = Files.newBufferedReader(RECOMMENDED, StandardCharsets.UTF_8)) { rec = ServerConfigParser.parse(r).config().banlist(); }
        try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) { return ServerConfigParser.parse(r, rec); }
    }

    @Test
    void shippedDefaultAndDocumentedExampleAreValid() throws Exception {
        for (Path p : new Path[]{Path.of("..", "mod", "src", "main", "resources", "ygocraft", "server.default.json"),
                Path.of("..", "docs", "config", "server.example.json")}) {
            ServerConfigParser.Result r = parseFile(p);
            assertTrue(r.warnings().isEmpty(), () -> p + " : " + r.warnings());
            assertEquals(8000, r.config().duel().startingLp());
            assertEquals(500, r.config().economy().startingBalance());
        }
        // liste conseillée livrée avec le mod (docs/banlists/recommandee.md), appliquée par défaut et dans l'exemple
        for (Path p : new Path[]{Path.of("..", "mod", "src", "main", "resources", "ygocraft", "server.default.json"),
                Path.of("..", "docs", "config", "server.example.json")}) {
            ServerConfig c = parseFile(p).config();
            assertEquals(1, c.banlist().maxCopies(55144522L, 3), p + " : Pot of Greed limitée");
            assertEquals(0, c.banlist().maxCopies(12580477L, 3), "Raigeki interdite");
            assertEquals(2, c.banlist().maxCopies(71044499L, 3), "Nobleman of Crossout semi-limitée");
            assertEquals(1, c.banlist().maxCopies(83764718L, 3), "Monster Reborn limitée");
            assertEquals(0, c.banlist().maxCopies(41482598L, 3), "Mirage of Nightmare interdite (PGD)");
            assertEquals(1, c.banlist().maxCopies(83555666L, 3), "Ring of Destruction limitée (PGD)");
            assertEquals(2, c.banlist().maxCopies(14087893L, 3), "Book of Moon semi-limitée (PGD)");
            assertEquals(0, c.banlist().maxCopies(34206604L, 3), "Magical Scientist interdite (MFC)");
            assertEquals(1, c.banlist().maxCopies(71413901L, 3), "Breaker the Magical Warrior limitée (MFC)");
            assertEquals(1, c.banlist().maxCopies(33184167L, 3), "Tribe-Infecting Virus limitée (MFC)");
                        assertEquals(2, c.banlist().maxCopies(29843091L, 3), "Ojama Trio semi-limitée (DCR)");
            assertEquals(0, c.banlist().maxCopies(82301904L, 3), "Chaos Emperor Dragon interdit (IOC)");
            assertEquals(1, c.banlist().maxCopies(23557835L, 3), "Dimension Fusion limitée (IOC)");
            assertEquals(2, c.banlist().maxCopies(98045062L, 3), "Enemy Controller semi-limitée (AST)");
            assertEquals(1, c.banlist().maxCopies(87910978L, 3), "Brain Control limitée (TLM)");
            assertEquals(2, c.banlist().maxCopies(70095154L, 3), "Cyber Dragon semi-limitée (CRV)");
            assertEquals(2, c.banlist().maxCopies(67169062L, 3), "Pot of Avarice semi-limitée (EEN)");
            assertEquals(1, c.banlist().maxCopies(57728570L, 3), "Crush Card Virus limitée (SJCS)");
            assertEquals(1, c.banlist().maxCopies(40044918L, 3), "Elemental HERO Stratos limité (JUMP)");
            assertEquals(2, c.banlist().maxCopies(85087012L, 3), "Card Trooper semi-limité (DP03)");
            assertEquals(1, c.banlist().maxCopies(12538374L, 3), "Treeborn Frog limitée (SOI)");
            assertEquals(1, c.banlist().maxCopies(65192027L, 3), "Dark Armed Dragon limité (PTDN)");
            assertEquals(1, c.banlist().maxCopies(1475311L, 3), "Allure of Darkness limitée (PTDN)");
            assertEquals(0, c.banlist().maxCopies(68811206L, 3), "Tyler the Great Warrior interdite (jamais autorisée en vrai)");
            assertEquals(0, c.banlist().maxCopies(501000006L, 3), "Chimaera : carte de prix WC2007");
            assertEquals(0, c.banlist().maxCopies(501000007L, 3), "Emperor of Lightning : carte de prix WC2007");
            assertEquals(0, c.banlist().maxCopies(111000561L, 3), "Get Your Game On! : réservée aux présents au WC2007");
            assertEquals(1, c.banlist().maxCopies(57774843L, 3), "Judgment Dragon limité (LODT)");
            assertEquals(2, c.banlist().maxCopies(37742478L, 3), "Honest semi-limité (LODT)");
            assertEquals(2, c.banlist().maxCopies(94886282L, 3), "Charge of the Light Brigade semi-limitée (TDGS)");
            assertEquals(1, c.banlist().maxCopies(44330098L, 3), "Gorz limité (DLG1)");
            assertEquals(0, c.banlist().maxCopies(32646477L, 3), "Dark Strike Fighter interdit (CRMS)");
            assertEquals(1, c.banlist().maxCopies(8903700L, 3), "Djinn Releaser of Rituals limité (SOVR)");
            assertEquals(1, c.banlist().maxCopies(85138716L, 3), "Rescue Rabbit limité (PHSW)");
            assertEquals(1, c.banlist().maxCopies(66957584L, 3), "Infernity Launcher limité (TSHD)");
            assertEquals(1, c.banlist().maxCopies(2009101L, 3), "Gale the Whirlwind limité (CRMS)");
            assertEquals(1, c.banlist().maxCopies(91351370L, 3), "Black Whirlwind limité (RGBT)");
            assertEquals(1, c.banlist().maxCopies(2295440L, 3), "One for One limitée (RGBT)");
            assertEquals(0, c.banlist().maxCopies(3136426L, 3), "Level Limit - Area B interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(85742772L, 3), "Gravity Bind interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(39537362L, 3), "Ordeal of a Traveler interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(44656491L, 3), "Messenger of Peace interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(17078030L, 3), "Wall of Revealing Light interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(60912752L, 3), "D.D. Borderline interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(18634367L, 3), "Red Screen interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(296499L, 3), "The Regulation of Tribe interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(54719828L, 3), "Number 16: Shock Master");
            assertEquals(0, c.banlist().maxCopies(48179391L, 3), "The Seal of Orichalcos");
            assertEquals(1, c.banlist().maxCopies(34086406L, 3), "Lavalval Chain");
            assertEquals(1, c.banlist().maxCopies(73599290L, 3), "Soul Drain");
            assertEquals(0, c.banlist().maxCopies(91279700L, 3), "Evilswarm Ophion");
            assertEquals(1, c.banlist().maxCopies(21044178L, 3), "Abyss Dweller");
            assertEquals(1, c.banlist().maxCopies(97997309L, 3), "Spellbook of Fate");
            assertEquals(1, c.banlist().maxCopies(96381979L, 3), "Brotherhood of the Fire Fist - Tiger King");
            assertEquals(1, c.banlist().maxCopies(95352218L, 3), "Unification");
            assertEquals(0, c.banlist().maxCopies(90411554L, 3), "Redox, Dragon Ruler of Boulders");
            assertEquals(0, c.banlist().maxCopies(26400609L, 3), "Tidal, Dragon Ruler of Waterfalls");
            assertEquals(0, c.banlist().maxCopies(53804307L, 3), "Blaster, Dragon Ruler of Infernos");
            assertEquals(0, c.banlist().maxCopies(89399912L, 3), "Tempest, Dragon Ruler of Storms");
            assertEquals(0, c.banlist().maxCopies(46448938L, 3), "Spellbook of Judgment");
            assertEquals(1, c.banlist().maxCopies(68937720L, 3), "Mind Drain");
            assertEquals(1, c.banlist().maxCopies(91020571L, 3), "Reactan, Dragon Ruler of Pebbles");
            assertEquals(1, c.banlist().maxCopies(27415516L, 3), "Stream, Dragon Ruler of Droplets");
            assertEquals(1, c.banlist().maxCopies(53797637L, 3), "Burner, Dragon Ruler of Sparks");
            assertEquals(1, c.banlist().maxCopies(89185742L, 3), "Lightning, Dragon Ruler of Drafts");
            assertEquals(0, c.banlist().maxCopies(5851097L, 3), "Vanity's Emptiness interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(93016201L, 3), "Royal Oppression interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(23516703L, 3), "Summon Limit interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(1149109L, 3), "Deck Lockdown interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(58921041L, 3), "Anti-Spell Fragrance interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(68462976L, 3), "Secret Village of the Spellcasters interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(82732705L, 3), "Skill Drain interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(35316708L, 3), "Time Seal interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(55773067L, 3), "Drop Off interdite (blocage)");
            assertEquals(0, c.banlist().maxCopies(29549364L, 3), "Mask of Restrict interdite (blocage)");
            assertEquals(1, c.banlist().maxCopies(58775978L, 3), "Nightmare's Steelcage limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(12923641L, 3), "Swords of Concealing Light limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(54704216L, 3), "Nightmare Wheel limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(18807108L, 3), "Spellbinding Circle limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(29267084L, 3), "Shadow Spell limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(50078509L, 3), "Fiendish Chain limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(46083380L, 3), "Attraffic Control limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(69296555L, 3), "Array of Revealing Light limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(83266092L, 3), "Grave of the Super Ancient Organism limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(85101228L, 3), "Morphtronic Bind limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(36361633L, 3), "Threatening Roar limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(98427577L, 3), "Scrap-Iron Scarecrow limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(33782437L, 3), "One Day of Peace limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(90502999L, 3), "Ground Collapse limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(53334471L, 3), "Gozen Match limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(90846359L, 3), "Rivalry of Warlords limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(46480475L, 3), "Discord limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(27581098L, 3), "Non-Fusion Area limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(19844995L, 3), "Power Filter limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(55271628L, 3), "Tyrant's Throes limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(62784717L, 3), "Tour of Doom limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(47084486L, 3), "Vanity's Fiend limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(72634965L, 3), "Vanity's Ruler limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(42009836L, 3), "Fossil Dyna Pachycephalo limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(84478195L, 3), "Barrier Statue of the Abyss limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(19740112L, 3), "Barrier Statue of the Drought limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(46145256L, 3), "Barrier Statue of the Heavens limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(47961808L, 3), "Barrier Statue of the Inferno limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(73356503L, 3), "Barrier Statue of the Stormwinds limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(10963799L, 3), "Barrier Statue of the Torrent limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(81674782L, 3), "Dimensional Fissure limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(30241314L, 3), "Macro Cosmos limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(53341729L, 3), "Light-Imprisoning Mirror limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(99735427L, 3), "Shadow-Imprisoning Mirror limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(33950246L, 3), "Royal Command limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(60627999L, 3), "Sanguine Swamp limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(76721030L, 3), "Tyrant's Tirade limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(38318146L, 3), "Tyrant's Tantrum limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(71564252L, 3), "Thunder King Rai-Oh limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(84636823L, 3), "Spell Canceller limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(60682203L, 3), "Cold Wave limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(54447022L, 3), "Soul Charge limitée");
            assertEquals(1, c.banlist().maxCopies(33746252L, 3), "Majesty's Fiend limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(47594939L, 3), "And the Band Played On limitée (blocage)");
            assertEquals(1, c.banlist().maxCopies(7394770L, 3), "Brilliant Fusion limitée");
            assertEquals(1, c.banlist().maxCopies(67616300L, 3), "Chicken Game limitée");
            assertEquals(1, c.banlist().maxCopies(17330916L, 3), "Performapal Monkeyboard limitée");
            assertEquals(1, c.banlist().maxCopies(47075569L, 3), "Performapal Pendulum Sorcerer limitée");
            assertEquals(1, c.banlist().maxCopies(84171830L, 3), "Domain of the True Monarchs limitée (blocage)");
        }
    }

    /** Chaque carte de la liste livrée existe dans les données et a sa raison dans docs/banlists/recommandee.md. */
    @Test
    void everyRecommendedCardIsExplainedInTheDoc() throws Exception {
        String doc = Files.readString(Path.of("..", "docs", "banlists", "recommandee.md"), StandardCharsets.UTF_8);
        var b = parseFile(Path.of("..", "docs", "config", "server.example.json")).config().banlist();
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (var ids : java.util.List.of(b.forbidden(), b.limited(), b.semiLimited()))
            for (long id : ids) {
                var card = RealDuel.catalog().find(id);
                if (card.isEmpty() || !doc.contains("| " + card.get().name())) missing.add(id + " " + card.map(c -> c.name()).orElse("(inconnue)"));
            }
        assertTrue(missing.isEmpty(), () -> "absentes des données ou sans ligne dans recommandee.md : " + missing);
    }

    @Test
    void recommendedListIsAddedUnlessDisabledAndTheStricterStatusWins() {
        var rec = new com.ygocraft.core.rules.Banlist(java.util.Set.of(1L), java.util.Set.of(2L), java.util.Set.of(3L));
        ServerConfig on = ServerConfigParser.parse(new StringReader("{ \"banlist\": { \"semi_limited\": [1, 4] } }"), rec).config();
        assertEquals(0, on.banlist().maxCopies(1L, 3), "interdite dans la liste conseillée : plus strict que semi-limitée");
        assertEquals(1, on.banlist().maxCopies(2L, 3));
        assertEquals(2, on.banlist().maxCopies(4L, 3), "ajout du serveur");
        ServerConfig off = ServerConfigParser.parse(new StringReader("{ \"banlist\": { \"use_recommended\": false } }"), rec).config();
        assertTrue(off.banlist().isEmpty());
    }

    @Test
    void missingFieldsFallBackToDefaultsAndBadValuesAreReported() {
        ServerConfigParser.Result r = ServerConfigParser.parse(new StringReader("""
                { "unlock": { "mode": "weird", "current_date": "pas-une-date" },
                  "duel": { "duel_disk_max_range": 50, "starting_lp": -3 },
                  "banlist": { "forbidden": [123, "abc"] } }"""));
        ServerConfig c = r.config();
        assertEquals("fixed", c.unlock().mode());
        assertEquals(20, c.duel().duelDiskMaxRange(), "portée bornée à 10-20 blocs");
        assertEquals(8000, c.duel().startingLp());
        assertEquals(0, c.banlist().maxCopies(123L, 3));
        assertEquals(40, c.deckRules().minMain());
        assertTrue(c.requireClientMod(), "par défaut, le mod est exigé côté client");
        assertTrue(c.downloadUrl().startsWith("https://"));
        assertTrue(r.warnings().size() >= 4, r.warnings()::toString);
    }

    @Test
    void progressiveUnlockAdvancesByStep() {
        ServerConfig c = ServerConfigParser.parse(new StringReader("""
                { "unlock": { "mode": "progressive", "progressive": {
                   "start_real_date": "2026-12-01", "start_format_date": "2002-03-08",
                   "days_per_step": 14, "step_months": 3 } } }""")).config();
        assertEquals(LocalDate.of(2002, 3, 8), c.unlock().formatDate(LocalDate.of(2026, 12, 10)));
        assertEquals(LocalDate.of(2002, 6, 8), c.unlock().formatDate(LocalDate.of(2026, 12, 15)));
        assertEquals(LocalDate.of(2002, 9, 8), c.unlock().formatDate(LocalDate.of(2026, 12, 29)));
        assertEquals(LocalDate.of(2002, 3, 8), c.unlock().formatDate(LocalDate.of(2026, 1, 1)), "avant le début : date de départ");
    }
}
