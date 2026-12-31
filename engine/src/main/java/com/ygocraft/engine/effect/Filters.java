package com.ygocraft.engine.effect;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.state.ZoneType;

import java.util.EnumSet;
import java.util.Set;

/**
 * Filtres réutilisables pour écrire des scripts courts.
 * ATTENTION information cachée : un filtre de CIBLE ne doit jamais dépendre de l'identité d'une
 * carte face verso (sinon la liste des cibles légales révèle la carte). Ex. « cibler 1 Piège » :
 * on cible n'importe quelle carte posée, et on vérifie le type à la résolution.
 */
public final class Filters {
    private Filters() {}

    public static CardFilter monsterOnField() { return (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE; }

    public static CardFilter faceUpMonster() {
        return (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp();
    }

    public static CardFilter spellTrapOnField() {
        return (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE || c.isTrapMonster();
    }

    /** Carte posée (identité cachée) OU face recto du bon type : sûr pour le ciblage. */
    public static CardFilter setOrFaceUpTrap() {
        return spellTrapOnField().and((ctx, c) -> !c.isFaceUp() || c.data.isTrap());
    }

    public static CardFilter setOrFaceUpSpell() {
        return spellTrapOnField().and((ctx, c) -> !c.isFaceUp() || ctx.isSpellCard(c));
    }

    public static CardFilter faceUpTrap() { return spellTrapOnField().and((ctx, c) -> c.isFaceUp() && c.data.isTrap()); }

    public static CardFilter monsterInGraveyard() {
        return (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster();
    }

    /**
     * Monstre qu'un effet bannit « du Cimetière » : celui du Cimetière de son propriétaire ou, si Spirit Elimination
     * s'applique à ce joueur ce tour-ci, un monstre de son Terrain à la place (face verso compris ; référence EDOPro).
     */
    public static CardFilter monsterInGraveyardOrSubstitute() {
        return (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE ? ctx.fieldReplacesGraveyard(c.controller())
                : c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && !ctx.fieldReplacesGraveyard(c.owner);
    }

    public static CardFilter controlledByOpponent() { return (ctx, c) -> c.controller() == ctx.opponent(); }
    public static CardFilter controlledByYou() { return (ctx, c) -> c.controller() == ctx.controller(); }
    /** Monstre dont le contrôle peut changer (pas sous Remove Brainwashing). */
    public static CardFilter controlCanChange() { return (ctx, c) -> ctx.controlCanChange(); }
    public static CardFilter ownedByOpponent() { return (ctx, c) -> c.owner == ctx.opponent(); }
    public static CardFilter ownedByYou() { return (ctx, c) -> c.owner == ctx.controller(); }
    public static CardFilter notSelf() { return (ctx, c) -> c != ctx.source(); }

    public static CardFilter defensePosition() {
        return (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.position().isDefense();
    }

    public static CardFilter attribute(com.ygocraft.engine.card.Attribute a) {
        return (ctx, c) -> c.data.isMonster() && ctx.hasAttribute(c, a);
    }

    /** La carte source elle-même (capacités du type « ce monstre peut attaquer directement »). */
    public static CardFilter self() { return (ctx, c) -> c == ctx.source(); }

    /** « Umi », ou une carte dont le nom est toujours traité comme « Umi » (A Legendary Ocean). */
    public static boolean isUmi(com.ygocraft.engine.state.CardInstance c) { return c.data.id() == 22702055L || c.data.id() == 295517L || c.data.id() == 34103656L; }

    /** Carte « X » : nom qui contient X, ou « always treated as a(n) "X" card » ; « not treated as » l'exclut (Violet Crystal). */
    public static boolean isArchetype(com.ygocraft.engine.state.CardInstance c, String x) {
        if (c == null) return false;   // Jeton disparu : state().card(uid) vaut null
        String t = c.data.text();
        if (c.nameOverride() != null) return c.nameOverride().contains(x);   // « this card's name becomes … » : l'archétype suit le nom
        if (t.contains("not treated as a \"" + x + "\"") || t.contains("not treated as an \"" + x + "\"")) return false;
        // « Magician » (魔術師, setcode EDOPro 0x98) : seuls les Monstres Pendule ; les マジシャン (Tuning, Dark, Toy Magician…) n'en sont pas.
        if (x.equals("Magician") && !c.isPendulumCard()) return false;
        return c.data.name().contains(x)
                || x.equals("Gishki") && c.data.name().contains("Evigishki")       // noms composés du même archétype
                || x.equals("Gusto") && c.data.name().contains("Daigusto")
                || x.equals("Red-Eyes") && c.data.name().equals("Black Dragon's Chick")   // ancien nom de « Red-Eyes B. Chick »
                || x.equals("Yosenju") && c.data.name().contains("Mayosenju")        // 魔妖仙獣
                || x.equals("Noble Knight") && c.data.name().contains("Ignoble Knight")
                || x.equals("Ritual Beast") && c.data.name().contains("Spiritual Beast")     // 霊獣 : « Spiritual Beast » en fait partie
                || x.equals("Qli") && (c.data.name().contains("Apoqliphort") || c.data.name().equals("Saqlifice"))   // クリフォート
                || t.contains("always treated as a \"" + x + "\" card") || t.contains("always treated as an \"" + x + "\" card");
    }

    private static final java.util.regex.Pattern FIELD_NAME = java.util.regex.Pattern.compile("name (?:becomes|is treated as) \"([^\"]+)\" while(?! (?:it is )?in the (?:GY|Graveyard))");

    private static final java.util.regex.Pattern PAINTED_NAME =
            java.util.regex.Pattern.compile("^While this card is face-up on the field, its name is treated as \"([^\"]+)\"");

    private static final java.util.regex.Pattern GRAVE_NAME = java.util.regex.Pattern.compile("name becomes \"([^\"]+)\" while (?:it is )?(?:on the field or )?in the (?:Graveyard|GY)");

    /**
     * Nom actuel : celui de la carte ou, face recto sur le Terrain, celui que son texte lui donne (« This card's name becomes
     * "Cyber Dragon" while on the field »). shortcut: vaut aussi sous Skill Drain, à revoir si une carte en dépend.
     */
    public static String nameOf(com.ygocraft.engine.state.CardInstance c) {
        // contains/startsWith avant chaque regex : nameOf est appelé des millions de fois par fuzz
        if (c.zone() == ZoneType.GRAVEYARD && c.data.text().contains("name becomes \"")) {   // The Lady in Wight
            java.util.regex.Matcher g = GRAVE_NAME.matcher(c.data.text());
            return g.find() ? g.group(1) : c.data.name();
        }
        if (c.zone() == ZoneType.GRAVEYARD) return c.data.name();
        if (c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.data.text().contains("this card's name becomes \"Umi\"")) return "Umi";
        if (c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.data.text().contains("\" while in the Spell & Trap Zone")) {   // Blaze Accelerator Reload
            java.util.regex.Matcher s = FIELD_NAME.matcher(c.data.text());
            return s.find() ? s.group(1) : c.data.name();
        }
        if (c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp() && c.data.text().contains("\" while in the Field Zone")) {   // Toon Kingdom
            java.util.regex.Matcher s = FIELD_NAME.matcher(c.data.text());
            return s.find() ? s.group(1) : c.data.name();
        }
        if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return c.data.name();
        if (c.nameOverride() != null) return c.nameOverride();
        if (c.data.text().startsWith("While this card is face-up on the field, its name")) {   // Pain Painter
            var painted = PAINTED_NAME.matcher(c.data.text());
            if (painted.find()) return painted.group(1);
        }
        if (c.isDormantGemini() || !c.data.text().contains("\" while ")) return c.data.name();
        java.util.regex.Matcher m = FIELD_NAME.matcher(c.data.text());
        return m.find() ? m.group(1) : c.data.name();
    }

    /** Nom exact, ou « This card's name is always treated as "X" » (Harpie Lady 1/2/3). */
    /** « "Hole" Normal Trap Card » (Trap Hole, Bottomless Trap Hole…). */
    public static boolean isHoleTrap(com.ygocraft.engine.card.CardData d) {
        return d.isTrap() && d.trapType() == com.ygocraft.engine.card.TrapType.NORMAL && d.name().contains("Hole");
    }

    /** « Toon World » face recto sur le Terrain de {@code player} (Toon Kingdom porte ce nom dans la Zone Terrain). */
    public static boolean controlsToonWorld(EffectContext ctx, int player) {
        return ctx.state().player(player).spellTraps().stream().anyMatch(c -> c.isFaceUp() && hasName(c, "Toon World"));
    }

    /** {@code c}, qui vient d'être détruite, était « Toon World » sur le Terrain. */
    public static boolean wasToonWorld(EffectContext ctx, com.ygocraft.engine.state.CardInstance c) {
        return c.data.name().equals("Toon World") || c.data.text().contains("name becomes \"Toon World\"")
                && ctx.zoneWhenItLeftTheField(c) == ZoneType.FIELD_ZONE && ctx.wasFaceUpWhenItLeftTheField(c);
    }

    public static boolean hasName(com.ygocraft.engine.state.CardInstance c, String name) {
        if (c.data.name().equals(name) && c.nameOverride() == null) return true;
        String t = c.data.text();
        if (t.contains("treated as \"") && (t.contains("name is always treated as \"" + name + "\"")
                || t.contains("name is also treated as \"" + name + "\"")
                || t.contains("This card is also always treated as \"" + name + "\""))) return true;
        return nameOf(c).equalsIgnoreCase(name);
    }

    public static CardFilter cardInGraveyard() { return (ctx, c) -> c.zone() == ZoneType.GRAVEYARD; }

    public static CardFilter race(MonsterRace first, MonsterRace... more) {
        Set<MonsterRace> set = EnumSet.of(first, more);
        return (ctx, c) -> c.data.isMonster() && set.contains(ctx.race(c));
    }
}
