package com.ygocraft.core;

import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.DeckSendEffects;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Une carte dont le texte envoie du Deck au Cimetière doit être dans {@link DeckSendEffects} (ou exemptée ici, avec sa raison). */
class DeckSendCoverageTest {
    private static final Pattern SENDS = Pattern.compile("(?i)send[^.:;]{0,80}(from|of) (your |the |their |each player's )?(hand(,| or| and/or)? )?(your )?(Main )?Deck[^.]{0,60}(GY|Graveyard)"
            + "|send[^.]{0,30}(the )?top[^.]{0,50}(GY|Graveyard)|excavat[^.]{0,120}(send|sent)[^.]{0,80}(GY|Graveyard)|(Deck|top)[^.]{0,60}to the (GY|Graveyard)"
            + "|excavat.{0,200}(send|sent) [^.]{0,80}(GY|Graveyard)");

    /** Cartes dont le texte ressemble mais qui ne se bloquent pas en entier. */
    private static final Map<Long, String> EXEMPT = Map.ofEntries(
            Map.entry(45644898L, "Master with Eyes of Blue : se mélange DANS le Deck puis envoie un monstre du Terrain ; rien ne part du Deck"),
            Map.entry(16494704L, "Odd-Eyes Advent : envoie depuis l'Extra Deck, pas depuis le Deck"),
            Map.entry(32566831L, "Cards of the Red Stone : envoi facultatif après la pioche (filtré dans le script)"),
            Map.entry(15978426L, "Performapal Secondonkey : « envoyer » ou (2 Échelles) « ajouter à la main » ; les envois interdits sont filtrés par canReachGraveyard"),
            Map.entry(53315891L, "Timaeus the Knight of Destiny : envoie depuis le Terrain, Invoque depuis le Deck"),
            Map.entry(60743819L, "Fiend Griefing : envoi facultatif après le mélange (filtré dans le script)"),
            Map.entry(54407825L, "Earthshattering Event : interdit l'envoi, n'en fait aucun"),
            Map.entry(19221310L, "Odd-Eyes Saber Dragon : reste la main et le Terrain (le Deck est filtré dans le script)"),
            Map.entry(34086406L, "Lavalval Chain : seule l'option d'envoi disparaît"),
            Map.entry(47611119L, "Lapis Lazuli : reste l'Extra Deck"),
            Map.entry(76922029L, "Don Zaloog : reste la défausse"),
            Map.entry(9126351L, "Swap Frog : reste le Terrain"),
            Map.entry(69750546L, "Volcanic Scattershot : reste la main"),
            Map.entry(62188962L, "Vampire Kingdom : reste la main"),
            Map.entry(57473560L, "Wightprince : reste la main (condition du script)"),
            Map.entry(75840616L, "Bujintei Susanowo : reste l'ajout en main"),
            Map.entry(89801755L, "Abyssal Designator : reste la main adverse"),
            Map.entry(14289852L, "Catapult Zone : activation sans envoi, remplacement retiré par le moteur"),
            Map.entry(16762927L, "Gravekeeper's Servant : activation sans envoi, coût d'attaque refusé par le script"),
            Map.entry(77565204L, "Future Fusion : envoi obligatoire en Standby Phase"),
            Map.entry(30127518L, "Darkfall : envoie d'abord les monstres du Terrain (EDOPro ne le bloque pas)"),
            Map.entry(81172176L, "Fiend Comedian : pile = bannissement (EDOPro ne le bloque pas)"),
            Map.entry(27632240L, "Altitude Knight : obligatoire"),
            Map.entry(14882493L, "Gaia Polar : envoie depuis la main"),
            Map.entry(40371092L, "Gaia Mid-Knight : envoie depuis la main"),
            Map.entry(32339440L, "Bujin Yamato : envoie depuis la main"),
            Map.entry(8611007L, "Lavalval Dragun : envoie depuis la main"));

    /** Le texte parle d'un envoi, mais aucun effet à activer n'envoie (envoi obligatoire, réaction à un envoi, Extra Deck…). */
    private static final Set<Long> NO_VOLUNTARY_SEND = Set.of(16229315L, 16437822L, 16960351L, 19974580L, 22624373L, 25407406L, 30502181L,
            35577420L, 36099620L, 40164421L, 44182827L, 4779823L, 51124303L, 52496105L, 52665542L, 52913738L, 56350972L, 61962135L,
            63571750L, 6859683L, 99013397L, 7165085L, 73026394L, 76372778L, 79606837L, 79707116L, 80159717L, 80769747L,
            83027236L, 83258273L, 88686573L, 9272381L, 94933468L, 95239444L, 95503687L);

    private static boolean voluntary(EffectDefinition e) {
        return e.type() != EffectType.CONTINUOUS && (!e.type().isTriggerLike() || e.optional());
    }

    @Test
    void everyCardThatSendsFromTheDeckIsListed() {
        Set<String> missing = new TreeSet<>();
        for (var c : RealDuel.catalog().all()) {
            String text = c.text().replace('\n', ' ');
            if (!SENDS.matcher(text).find() || DeckSendEffects.KEYS.containsKey(c.id()) || EXEMPT.containsKey(c.id()) || NO_VOLUNTARY_SEND.contains(c.id())) continue;
            var keys = RealDuel.scripts().effectsOf(c.id()).stream().filter(DeckSendCoverageTest::voluntary).map(EffectDefinition::key).toList();
            if (!keys.isEmpty()) missing.add(c.id() + " " + c.name() + " " + keys);
        }
        assertTrue(missing.isEmpty(), () -> "à ajouter à DeckSendEffects (ou EXEMPT avec sa raison) :\n" + String.join("\n", missing));
    }

    @Test
    void everyListedKeyExists() {
        DeckSendEffects.KEYS.forEach((id, keys) -> {
            var mine = RealDuel.scripts().effectsOf(id).stream().map(EffectDefinition::key).toList();
            if (!mine.isEmpty()) assertTrue(mine.containsAll(keys), id + " : " + keys + " parmi " + mine);
        });
    }
}
