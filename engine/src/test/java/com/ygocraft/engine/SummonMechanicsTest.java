package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.LinkArrow;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Mécaniques d'invocation de l'Extra Deck, Rituel et Pendule (étape 9b). */
class SummonMechanicsTest {

    static MonsterData stats(MonsterFrame f, Set<MonsterAbility> ab, int level, int rank, int link, Set<LinkArrow> arrows,
                             int scale, List<Long> named, int count) {
        return new MonsterData(f, ab, Attribute.DARK, MonsterRace.WARRIOR, level, 1000, f == MonsterFrame.LINK ? 0 : 1000,
                rank, link, arrows, scale, named, count);
    }

    static CardData mon(long id, MonsterData m) { return CardData.monster(id, "M" + id, m, ""); }

    static CardData lvl(long id, int level) { return mon(id, stats(MonsterFrame.NORMAL, Set.of(), level, 0, 0, Set.of(), 0, List.of(), 0)); }

    static CardData tuner(long id, int level) {
        return mon(id, stats(MonsterFrame.EFFECT, Set.of(MonsterAbility.TUNER), level, 0, 0, Set.of(), 0, List.of(), 0));
    }

    // ------------------------------------------------------------------ règles pures

    @Test
    void fusionNeedsExactlyTheNamedMaterials() {
        CardData a = lvl(1, 4), b = lvl(2, 4), c = lvl(3, 4);
        CardData fusion = mon(10, stats(MonsterFrame.FUSION, Set.of(), 5, 0, 0, Set.of(), 0, List.of(1L, 2L), 0));
        assertTrue(MaterialRules.fusion(fusion, List.of(b, a)), "ordre indifférent");
        assertFalse(MaterialRules.fusion(fusion, List.of(a, c)));
        assertFalse(MaterialRules.fusion(fusion, List.of(a, b, c)), "pas de matériel en trop");
        assertFalse(MaterialRules.fusion(lvl(11, 5), List.of(a, b)), "pas un monstre Fusion");
        CardData twoOfTheSame = mon(12, stats(MonsterFrame.FUSION, Set.of(), 6, 0, 0, Set.of(), 0, List.of(1L, 1L), 0));
        assertFalse(MaterialRules.fusion(twoOfTheSame, List.of(a, b)));
        assertTrue(MaterialRules.fusion(twoOfTheSame, List.of(a, a)));
    }

    @Test
    void ritualNeedsEnoughLevelsWithoutSuperfluousTributes() {
        CardData ritual = mon(20, stats(MonsterFrame.RITUAL, Set.of(), 8, 0, 0, Set.of(), 0, List.of(), 0));
        assertTrue(MaterialRules.ritual(ritual, List.of(lvl(1, 4), lvl(2, 4)), false));
        assertTrue(MaterialRules.ritual(ritual, List.of(lvl(1, 7), lvl(2, 4)), false), "11 ≥ 8 et chaque sacrifice est nécessaire");
        assertFalse(MaterialRules.ritual(ritual, List.of(lvl(1, 4), lvl(2, 3)), false), "7 < 8");
        assertFalse(MaterialRules.ritual(ritual, List.of(lvl(1, 8), lvl(2, 1)), false), "le Niveau 1 est superflu");
        assertFalse(MaterialRules.ritual(ritual, List.of(lvl(1, 7), lvl(2, 4)), true), "exactement 8 demandé");
    }

    @Test
    void synchroXyzLinkAndPendulumRules() {
        CardData synchro = mon(30, stats(MonsterFrame.SYNCHRO, Set.of(), 7, 0, 0, Set.of(), 0, List.of(), 0));
        assertTrue(MaterialRules.synchro(synchro, List.of(tuner(1, 3), lvl(2, 4))));
        assertFalse(MaterialRules.synchro(synchro, List.of(lvl(1, 3), lvl(2, 4))), "il faut un Syntoniseur");
        assertFalse(MaterialRules.synchro(synchro, List.of(tuner(1, 3), tuner(2, 4))), "un seul Syntoniseur");
        assertFalse(MaterialRules.synchro(synchro, List.of(tuner(1, 2), lvl(2, 4))), "6 ≠ 7");

        CardData xyz = mon(40, stats(MonsterFrame.XYZ, Set.of(), 0, 4, 0, Set.of(), 0, List.of(), 2));
        assertTrue(MaterialRules.xyz(xyz, List.of(lvl(1, 4), lvl(2, 4))));
        assertFalse(MaterialRules.xyz(xyz, List.of(lvl(1, 4), lvl(2, 3))));
        assertFalse(MaterialRules.xyz(xyz, List.of(lvl(1, 4))));
        assertFalse(MaterialRules.xyz(xyz, List.of(lvl(1, 4), xyz)), "un Xyz n'a pas de Niveau");
        assertEquals(4, MaterialRules.stars(xyz.monster()));

        CardData link2 = mon(50, stats(MonsterFrame.LINK, Set.of(), 0, 0, 2, Set.of(LinkArrow.LEFT, LinkArrow.RIGHT), 0, List.of(), 2));
        CardData link3 = mon(51, stats(MonsterFrame.LINK, Set.of(), 0, 0, 3,
                Set.of(LinkArrow.LEFT, LinkArrow.RIGHT, LinkArrow.BOTTOM), 0, List.of(), 2));
        assertTrue(MaterialRules.link(link2, List.of(lvl(1, 4), lvl(2, 1))));
        assertFalse(MaterialRules.link(link2, List.of(lvl(1, 4))), "au moins 2 matériels");
        assertTrue(MaterialRules.link(link3, List.of(link2, lvl(2, 4))), "un Lien 2 compte pour 2");
        assertTrue(MaterialRules.link(link3, List.of(lvl(1, 4), lvl(2, 4), lvl(3, 4))));
        assertFalse(MaterialRules.link(link2, List.of(lvl(1, 4), lvl(2, 4), lvl(3, 4))), "trop de matériels");
        assertThrows(IllegalArgumentException.class, () ->
                stats(MonsterFrame.LINK, Set.of(), 0, 0, 2, Set.of(LinkArrow.LEFT), 0, List.of(), 0), "flèches = Note Lien");

        CardData pend = lvl(60, 5);
        assertTrue(MaterialRules.pendulumSummonable(pend, 1, 8));
        assertTrue(MaterialRules.pendulumSummonable(pend, 8, 1), "ordre des Échelles indifférent");
        assertFalse(MaterialRules.pendulumSummonable(pend, 5, 8), "strictement entre les Échelles");
        assertTrue(SummonType.LINK.isSpecial() && !SummonType.LINK.usesNormalSummon());
    }

    // ------------------------------------------------------------------ procédures dans le moteur

    static final CardData MAT_A = lvl(70_001L, 4), MAT_B = lvl(70_002L, 4);
    static final CardData FUSION = mon(70_010L, stats(MonsterFrame.FUSION, Set.of(), 7, 0, 0, Set.of(), 0, List.of(70_001L, 70_002L), 0));
    static final CardData RITUAL = mon(70_020L, stats(MonsterFrame.RITUAL, Set.of(), 8, 0, 0, Set.of(), 0, List.of(), 0));
    /** « Fusion test » : Invoque par Fusion le premier monstre Fusion de l'Extra Deck avec A + B (main/terrain). */
    static final CardData POLY = CardData.spell(70_100L, "Test Fusion", SpellType.NORMAL, "");
    /** « Rituel test » : Invoque par Rituel RITUAL en sacrifiant A et B. */
    static final CardData RITUAL_SPELL = CardData.spell(70_101L, "Test Ritual", SpellType.RITUAL, "");
    /** « Réanimation test » : Invoque Spécialement le premier monstre du Cimetière du contrôleur. */
    static final CardData REVIVE = CardData.spell(70_102L, "Test Revive", SpellType.NORMAL, "");

    static CardInstance find(DuelEngine e, int p, ZoneType z, CardData d) {
        return e.state().allCards().stream().filter(c -> c.owner == p && c.zone() == z && c.data.id() == d.id()).findFirst().orElse(null);
    }

    static DuelEngine duel(List<Long> main, List<Long> extra) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        s.register(SimpleScript.of(POLY.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx -> {
            CardInstance f = ctx.state().player(ctx.controller()).extraDeck().getFirst();
            List<CardInstance> mats = new ArrayList<>();
            for (CardData d : List.of(MAT_A, MAT_B))
                ctx.state().allCards().stream().filter(c -> c.data.id() == d.id() && c.owner == ctx.controller()
                        && (c.zone() == ZoneType.HAND || c.zone() == ZoneType.MONSTER_ZONE)).findFirst().ifPresent(mats::add);
            ctx.fusionSummon(f, mats);
        }).build()));
        s.register(SimpleScript.of(RITUAL_SPELL.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx -> {
            CardInstance r = ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.id() == RITUAL.id()).findFirst().orElseThrow();
            List<CardInstance> tributes = ctx.state().player(ctx.controller()).hand().stream()
                    .filter(c -> c.data.id() == MAT_A.id() || c.data.id() == MAT_B.id()).limit(2).toList();
            ctx.ritualSummon(r, tributes, false);
        }).build()));
        s.register(SimpleScript.of(REVIVE.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx -> {
            ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()).findFirst()
                    .ifPresent(c -> ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK));
        }).build()));
        DuelEngine e = new DuelEngine(mapRepo(MAT_A, MAT_B, FUSION, RITUAL, POLY, RITUAL_SPELL, REVIVE, BEAVER_WARRIOR),
                s, DuelConfig.STANDARD, 3L);
        e.start(new DuelDeck(main, extra), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static void ok(SubmitResult r) { assertTrue(r.accepted(), () -> "rejected: " + r.errorKey()); }

    /** Deck de 40 : ces cartes + du remplissage. */
    static List<Long> deck(CardData... top) {
        List<Long> d = new ArrayList<>();
        for (CardData c : top) d.add(c.id());
        while (d.size() < 40) d.add(BEAVER_WARRIOR.id());
        return d;
    }

    static void activate(DuelEngine e, CardInstance spell) {
        ok(e.submit(0, new Action.Activate(spell.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
    }

    /** Prend la carte dans le deck et la met en main (préparation de test). */
    static CardInstance toHand(DuelEngine e, int p, CardData d) {
        CardInstance c = find(e, p, ZoneType.DECK, d);
        assertNotNull(c, "carte absente du deck : " + d.name());
        e.state().moveCard(c, ZoneType.HAND, p, -1);
        return c;
    }

    @Test
    void fusionSummonSendsMaterialsAndEnablesRevival() {
        DuelEngine e = duel(deck(MAT_A, MAT_B, POLY, REVIVE), List.of(FUSION.id()));
        toHand(e, 0, MAT_A);
        toHand(e, 0, MAT_B);
        CardInstance poly = toHand(e, 0, POLY), revive = toHand(e, 0, REVIVE);
        CardInstance fusion = find(e, 0, ZoneType.EXTRA_DECK, FUSION);

        // un effet générique ne peut pas Invoquer un monstre Fusion qui n'a jamais été Invoqué correctement
        e.state().moveCard(fusion, ZoneType.GRAVEYARD, 0, -1);
        activate(e, revive);
        assertEquals(ZoneType.GRAVEYARD, fusion.zone(), "pas de résurrection sans Invocation Fusion correcte");
        e.state().moveCard(fusion, ZoneType.EXTRA_DECK, 0, -1);

        ok(e.submit(0, new Action.Activate(poly.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        SubmitResult res = e.submit(0, new Action.Pass());
        ok(res);
        assertEquals(ZoneType.MONSTER_ZONE, fusion.zone());
        assertTrue(fusion.properlySummoned());
        final int fuid = fusion.uid;
        assertTrue(res.events().stream().anyMatch(ev -> ev instanceof DuelEvent.Summoned s && s.uid() == fuid && s.type() == SummonType.FUSION));
        assertEquals(2, e.state().player(0).graveyard().stream().filter(c -> c.data.id() == MAT_A.id() || c.data.id() == MAT_B.id()).count(),
                "les matériels vont au Cimetière");
    }

    @Test
    void ritualSummonTributesFromHand() {
        DuelEngine e = duel(deck(RITUAL, RITUAL_SPELL, MAT_A, MAT_B), List.of());
        CardInstance ritual = toHand(e, 0, RITUAL), spell = toHand(e, 0, RITUAL_SPELL);
        toHand(e, 0, MAT_A);
        toHand(e, 0, MAT_B);
        activate(e, spell);
        assertEquals(ZoneType.MONSTER_ZONE, ritual.zone(), "4 + 4 = 8 : Invocation Rituelle");
        assertTrue(ritual.properlySummoned());
        assertEquals(ZoneType.GRAVEYARD, spell.zone(), "la Magie Rituelle va au Cimetière après résolution");
        assertNull(find(e, 0, ZoneType.HAND, MAT_A));
    }
}
