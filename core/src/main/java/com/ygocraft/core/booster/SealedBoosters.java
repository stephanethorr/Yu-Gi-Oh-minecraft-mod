package com.ygocraft.core.booster;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Boosters scellés (trouvés dans les coffres) : quels boosters peuvent apparaître, et le « Booster aléatoire » qui
 * mélange toutes les extensions débloquées. Calcul pur (testable sans Minecraft) ; seul ce qui est débloqué sur le
 * serveur au moment du tirage peut sortir — jamais une extension future.
 */
public final class SealedBoosters {
    private SealedBoosters() {}

    /** Identifiant du Booster aléatoire (pool = toutes les extensions débloquées). */
    public static final String RANDOM_ID = "ygocraft:random";
    /** Catégorie du Booster aléatoire (toujours vendu par la boutique, à moitié prix). */
    public static final String RANDOM_CATEGORY = "random";

    /** Booster fourni avec le mod (onglet créatif), dans l'ordre de sortie des extensions. */
    public record Bundled(String id, String setName) {}

    /**
     * Tous les boosters fournis avec le mod, dans l'ordre de sortie : l'onglet créatif en propose un de chaque (plus le
     * Booster aléatoire). Une nouvelle extension ajoutée aux données doit être ajoutée ici (vérifié par un test).
     */
    public static final List<Bundled> BUNDLED = List.of(
            new Bundled("ygocraft:lob_classic", "Legend of Blue Eyes White Dragon"),
            new Bundled("ygocraft:mrd_classic", "Metal Raiders"),
            new Bundled("ygocraft:mrl_classic", "Magic Ruler"),
            new Bundled("ygocraft:psv_classic", "Pharaoh's Servant"),
            new Bundled("ygocraft:lon_classic", "Labyrinth of Nightmare"),
            new Bundled("ygocraft:lod_classic", "Legacy of Darkness"),
            new Bundled("ygocraft:pgd_classic", "Pharaonic Guardian"),
            new Bundled("ygocraft:mfc_classic", "Magician's Force"),
            new Bundled("ygocraft:dcr_classic", "Dark Crisis"),
            new Bundled("ygocraft:ioc_classic", "Invasion of Chaos"),
            new Bundled("ygocraft:ast_classic", "Ancient Sanctuary"),
            new Bundled("ygocraft:sod_classic", "Soul of the Duelist"),
            new Bundled("ygocraft:rds_classic", "Rise of Destiny"),
            new Bundled("ygocraft:fet_classic", "Flaming Eternity"),
            new Bundled("ygocraft:tlm_classic", "The Lost Millennium"),
            new Bundled("ygocraft:crv_classic", "Cybernetic Revolution"),
            new Bundled("ygocraft:een_classic", "Elemental Energy"),
            new Bundled("ygocraft:soi_classic", "Shadow of Infinity"),
            new Bundled("ygocraft:eoj_classic", "Enemy of Justice"),
            new Bundled("ygocraft:potd_classic", "Power of the Duelist"),
            new Bundled("ygocraft:cdip_classic", "Cyberdark Impact"),
            new Bundled("ygocraft:dds_special", "Yu-Gi-Oh! Dark Duel Stories promotional cards"),
            new Bundled("ygocraft:sdk_special", "Starter Deck: Kaiba"),
            new Bundled("ygocraft:sdy_special", "Starter Deck: Yugi"),
            new Bundled("ygocraft:tp1_special", "Tournament Pack: 1st Season"),
            new Bundled("ygocraft:tp2_special", "Tournament Pack: 2nd Season"),
            new Bundled("ygocraft:bpt_special", "Booster Pack Collectors Tins 2002"),
            new Bundled("ygocraft:eds_special", "Yu-Gi-Oh! The Eternal Duelist Soul promotional cards"),
            new Bundled("ygocraft:fmr_special", "Yu-Gi-Oh! Forbidden Memories promotional cards"),
            new Bundled("ygocraft:jmp_special", "Shonen Jump Vol. 1, Issue 1 promotional card"),
            new Bundled("ygocraft:mp1_special", "McDonald's Promotional Cards"),
            new Bundled("ygocraft:dl1_special", "Duelist League Series 1 participation cards"),
            new Bundled("ygocraft:dor_special", "Yu-Gi-Oh! The Duelists of the Roses promotional cards"),
            new Bundled("ygocraft:tp3_special", "Tournament Pack: 3rd Season"),
            new Bundled("ygocraft:sdj_special", "Starter Deck: Joey"),
            new Bundled("ygocraft:sdp_special", "Starter Deck: Pegasus"),
            new Bundled("ygocraft:bpt3_special", "Collectible Tins 2003"),
            new Bundled("ygocraft:sdd_special", "Yu-Gi-Oh! Worldwide Edition: Stairway to the Destined Duel promotional cards"),
            new Bundled("ygocraft:tp4_special", "Tournament Pack 4"),
            new Bundled("ygocraft:dmg_special", "Duel Master's Guide promotional cards"),
            new Bundled("ygocraft:tfk_special", "Yu-Gi-Oh! The Falsebound Kingdom promotional cards"),
            new Bundled("ygocraft:tsc_special", "Yu-Gi-Oh! The Sacred Cards promotional cards"),
            new Bundled("ygocraft:pcyl_special", "Yu-Gi-Oh! Power of Chaos: Yugi the Destiny Limited Collector's Edition"),
            new Bundled("ygocraft:pcy_special", "Yu-Gi-Oh! Power of Chaos: Yugi the Destiny promotional cards"),
            new Bundled("ygocraft:hl1_special", "Hobby League 1 participation cards A"),
            new Bundled("ygocraft:jmp2_special", "Shonen Jump Vol. 2, Issue 1 promotional card"),
            new Bundled("ygocraft:wc4_special", "Yu-Gi-Oh! World Championship Tournament 2004 promotional cards"),
            new Bundled("ygocraft:ske_special", "Starter Deck: Kaiba Evolution"),
            new Bundled("ygocraft:sye_special", "Starter Deck: Yugi Evolution"),
            new Bundled("ygocraft:dod_special", "Yu-Gi-Oh! The Dawn of Destiny promotional cards"),
            new Bundled("ygocraft:pck_special", "Yu-Gi-Oh! Power of Chaos: Kaiba the Revenge promotional cards"),
            new Bundled("ygocraft:em1_special", "Yu-Gi-Oh! Trading Card Game Tour 2004 promotional card"),
            new Bundled("ygocraft:pcj_special", "Yu-Gi-Oh! Power of Chaos: Joey the Passion promotional cards"),
            new Bundled("ygocraft:rod_special", "Yu-Gi-Oh! Reshef of Destruction promotional cards"),
            new Bundled("ygocraft:ep1k_special", "Kids WB Duel of Destiny promotional card"),
            new Bundled("ygocraft:ep1_special", "Exclusive Pack"),
            new Bundled("ygocraft:wcs_special", "Yu-Gi-Oh! World Championship 2004 prize cards"),
            new Bundled("ygocraft:mov_special", "Movie Pack"),
            new Bundled("ygocraft:ct1_special", "Collectible Tins 2004"),
            new Bundled("ygocraft:db1_special", "Dark Beginning 1"),
            new Bundled("ygocraft:dbt_special", "Yu-Gi-Oh! Destiny Board Traveler promotional cards"),
            new Bundled("ygocraft:jmps_special", "Swedish Shonen Jump 2004, Issue 2 promotional card"),
            new Bundled("ygocraft:tp5_special", "Tournament Pack 5"),
            new Bundled("ygocraft:cmc_special", "Yu-Gi-Oh! Capsule Monster Coliseum promotional cards"),
            new Bundled("ygocraft:dl6_special", "Duelist League Series 6 participation card"),
            new Bundled("ygocraft:mc1_special", "Master Collection Volume 1"),
            new Bundled("ygocraft:sjc_special", "Shonen Jump Championship 2004 Prize Card"),
            new Bundled("ygocraft:hl1c_special", "Hobby League 1 participation cards C"),
            new Bundled("ygocraft:jmp3_special", "Shonen Jump Vol. 3, Issue 1 promotional card"),
            new Bundled("ygocraft:sdde_special", "Structure Deck: Deluxe Edition"),
            new Bundled("ygocraft:sd1_special", "Structure Deck: Dragon's Roar"),
            new Bundled("ygocraft:sd2_special", "Structure Deck: Zombie Madness"),
            new Bundled("ygocraft:wc5_special", "Yu-Gi-Oh! 7 Trials to Glory: World Championship Tournament 2005 promotional cards"),
            new Bundled("ygocraft:sp1f_special", "Flaming Eternity Sneak Peek Participation Card"),
            new Bundled("ygocraft:dr1_special", "Dark Revelation Volume 1"),
            new Bundled("ygocraft:dl7_special", "Duelist League Series 7 participation card"),
            new Bundled("ygocraft:sd3_special", "Structure Deck: Blaze of Destruction"),
            new Bundled("ygocraft:sd4_special", "Structure Deck: Fury from the Deep"),
            new Bundled("ygocraft:sp1l_special", "The Lost Millennium Sneak Peek Participation Card"),
            new Bundled("ygocraft:tp6_special", "Tournament Pack 6"),
            new Bundled("ygocraft:dl8_special", "Duelist League Series 8 participation card"),
            new Bundled("ygocraft:db2_special", "Dark Beginning 2"),
            new Bundled("ygocraft:tyl_special", "Make-A-Wish Foundation promotional card"),
            new Bundled("ygocraft:wcs5_special", "Yu-Gi-Oh! World Championship 2005 prize cards"),
            new Bundled("ygocraft:sp1c_special", "Cybernetic Revolution Sneak Peek Participation Card"),
            new Bundled("ygocraft:sdys_special", "Summoned Skull Sample promotional card"),
            new Bundled("ygocraft:sjc5_special", "Shonen Jump Championship 2005 Prize Card"),
            new Bundled("ygocraft:ntr_special", "Yu-Gi-Oh! Nightmare Troubadour promotional cards"),
            new Bundled("ygocraft:ct2_special", "Collectible Tins 2005"),
            new Bundled("ygocraft:fl1_special", "Forbidden Legacy"),
            new Bundled("ygocraft:mc2_special", "Master Collection Volume 2"),
            new Bundled("ygocraft:dr2_special", "Dark Revelation Volume 2"),
            new Bundled("ygocraft:sd5_special", "Structure Deck: Warrior's Triumph"),
            new Bundled("ygocraft:jmps2_special", "Swedish Shonen Jump 2005, Issue 12 promotional card"),
            new Bundled("ygocraft:tp7_special", "Tournament Pack 7"),
            new Bundled("ygocraft:sp1e_special", "Elemental Energy Sneak Peek Participation Card"),
            new Bundled("ygocraft:eense_special", "Elemental Energy: Special Edition"),
            new Bundled("ygocraft:pt1_special", "Pharaoh Tour 2005 promotional cards"),
            new Bundled("ygocraft:hl2a_special", "Hobby League 2 participation card A"),
            new Bundled("ygocraft:hl2b_special", "Hobby League 2 participation card B"),
            new Bundled("ygocraft:hl2c_special", "Hobby League 2 participation card C"),
            new Bundled("ygocraft:hl2d_special", "Hobby League 2 participation card D"),
            new Bundled("ygocraft:hl2e_special", "Hobby League 2 participation card E"),
            new Bundled("ygocraft:hl2f_special", "Hobby League 2 participation card F"),
            new Bundled("ygocraft:hl3a_special", "Hobby League 3 participation card A"),
            new Bundled("ygocraft:hl3b_special", "Hobby League 3 participation card B"),
            new Bundled("ygocraft:hl3c_special", "Hobby League 3 participation card C"),
            new Bundled("ygocraft:hl3d_special", "Hobby League 3 participation card D"),
            new Bundled("ygocraft:hl3e_special", "Hobby League 3 participation card E"),
            new Bundled("ygocraft:hl3f_special", "Hobby League 3 participation card F"),
            new Bundled("ygocraft:hl3g_special", "Hobby League 3 participation card G"),
            new Bundled("ygocraft:jmp4_special", "Shonen Jump Vol. 4, Issue 1 promotional card"),
            new Bundled("ygocraft:mf01_special", "Mattel Action Figure promotional cards: Series 1"),
            new Bundled("ygocraft:mf02_special", "Mattel Action Figure promotional cards: Series 2"),
            new Bundled("ygocraft:mf03_special", "Mattel Action Figure promotional cards: Series 3"),
            new Bundled("ygocraft:dl9_special", "Duelist League Series 9 participation card"),
            new Bundled("ygocraft:gx1_special", "Yu-Gi-Oh! GX Duel Academy promotional cards"),
            new Bundled("ygocraft:sd6_special", "Structure Deck: Spellcaster's Judgment"),
            new Bundled("ygocraft:dp1_special", "Duelist Pack: Jaden Yuki"),
            new Bundled("ygocraft:dp2_special", "Duelist Pack: Chazz Princeton"),
            new Bundled("ygocraft:sp2s_special", "Shadow of Infinity Sneak Peek Participation Card"),
            new Bundled("ygocraft:dbpk_special", "Yu-Gi-Oh! Double Pack promotional cards"),
            new Bundled("ygocraft:ysdse_special", "Starter Deck 2006: Special Edition"),
            new Bundled("ygocraft:dpk_special", "Duelist Pack: Special Edition"),
            new Bundled("ygocraft:wc6_special", "Yu-Gi-Oh! Ultimate Masters: World Championship Tournament 2006 promotional cards"),
            new Bundled("ygocraft:ysd06_special", "Starter Deck 2006"),
            new Bundled("ygocraft:gse_special", "Yu-Gi-Oh! GX Special Edition"),
            new Bundled("ygocraft:soise_special", "Shadow of Infinity: Special Edition"),
            new Bundled("ygocraft:dl10_special", "Duelist League Series 10 participation card"),
            new Bundled("ygocraft:dl2_special", "Duelist League Series 2 participation cards"),
            new Bundled("ygocraft:dl3_special", "Duelist League Series 3 participation card"),
            new Bundled("ygocraft:dl4_special", "Duelist League Series 4 participation card"),
            new Bundled("ygocraft:dl5_special", "Duelist League Series 5 participation card"),
            new Bundled("ygocraft:tp8_special", "Tournament Pack 8"),
            new Bundled("ygocraft:jump06_special", "Shonen Jump May 2006 subscription bonus"),
            new Bundled("ygocraft:sjc06_special", "Shonen Jump Championship 2006 Prize Card"),
            new Bundled("ygocraft:sp2e_special", "Enemy of Justice Sneak Peek Participation Card"),
            new Bundled("ygocraft:sd7_special", "Structure Deck: Invincible Fortress"),
            new Bundled("ygocraft:wcps06_special", "Yu-Gi-Oh! World Championship 2006 prize cards"),
            new Bundled("ygocraft:sd8_special", "Structure Deck: Lord of the Storm"),
            new Bundled("ygocraft:ubp1_special", "Yu-Gi-Oh! GX Ultimate Beginner's Pack"),
            new Bundled("ygocraft:sp02p_special", "Power of the Duelist Sneak Peek Participation Card"),
            new Bundled("ygocraft:ct3a_special", "Collectible Tins 2006 Wave 1"),
            new Bundled("ygocraft:sd9_special", "Structure Deck: Dinosaur's Rage"),
            new Bundled("ygocraft:sd9s_special", "Structure Deck: Dinosaur's Rage Special Set"),
            new Bundled("ygocraft:pt02_special", "Pharaoh Tour 2006 promotional cards"),
            new Bundled("ygocraft:ct3b_special", "Collectible Tins 2006 Wave 2"),
            new Bundled("ygocraft:j411_special", "Shonen Jump Vol. 4, Issue 11 promotional card"),
            new Bundled("ygocraft:cdipp_special", "Cyberdark Impact Sneak Peek Participation Card"),
            new Bundled("ygocraft:cp01_special", "Champion Pack: Game One"),
            new Bundled("ygocraft:ue02_special", "Ultimate Edition 2"),
            new Bundled("ygocraft:gx02_special", "Yu-Gi-Oh! GX Tag Force promotional cards"),
            new Bundled("ygocraft:dr3_special", "Dark Revelation Volume 3"),
            new Bundled("ygocraft:j412_special", "Shonen Jump Vol. 4, Issue 12 promotional card"),
            new Bundled("ygocraft:mdp2_special", "McDonald's Promotional Cards 2"),
            new Bundled("ygocraft:hl4a_special", "Hobby League 4 participation card A"),
            new Bundled("ygocraft:hl4b_special", "Hobby League 4 participation card B"),
            new Bundled("ygocraft:hl4c_special", "Hobby League 4 participation card C"),
            new Bundled("ygocraft:hl4f_special", "Hobby League 4 participation card F"),
            new Bundled("ygocraft:hl5a_special", "Hobby League 5 participation card A"),
            new Bundled("ygocraft:hl5b_special", "Hobby League 5 participation card B"),
            new Bundled("ygocraft:hl5c_special", "Hobby League 5 participation card C"),
            new Bundled("ygocraft:hl5d_special", "Hobby League 5 participation card D"),
            new Bundled("ygocraft:hl5e_special", "Hobby League 5 participation card E"),
            new Bundled("ygocraft:hl5f_special", "Hobby League 5 participation card F"),
            new Bundled("ygocraft:j501_special", "Shonen Jump Vol. 5, Issue 1 promotional card"),
            new Bundled("ygocraft:gx03_special", "Yu-Gi-Oh! GX Spirit Caller promotional cards"),
            new Bundled("ygocraft:sd10_special", "Structure Deck: Machine Re-Volt"),
            new Bundled("ygocraft:sjcs07a_special", "Shonen Jump Championship 2007 Prize Card A"),
            new Bundled("ygocraft:cp02_special", "Champion Pack: Game Two"),
            new Bundled("ygocraft:dp03_special", "Duelist Pack: Jaden Yuki 2"),
            new Bundled("ygocraft:dp05_special", "Duelist Pack: Aster Phoenix"),
            new Bundled("ygocraft:sp1n_special", "Strike of Neos Sneak Peek Participation Card"),
            new Bundled("ygocraft:ston_classic", "Strike of Neos"),
            new Bundled("ygocraft:stonse_special", "Strike of Neos: Special Edition"),
            new Bundled("ygocraft:dp4_special", "Duelist Pack: Zane Truesdale"),
            new Bundled("ygocraft:wc7_special", "Yu-Gi-Oh! World Championship 2007 promotional cards"),
            new Bundled("ygocraft:j504_special", "Shonen Jump Vol. 5, Issue 4 promotional card"),
            new Bundled("ygocraft:cp03_special", "Champion Pack: Game Three"),
            new Bundled("ygocraft:j506_special", "Shonen Jump Vol. 5, Issue 6 promotional card"),
            new Bundled("ygocraft:fotbp_special", "Force of the Breaker Sneak Peek Participation Card"),
            new Bundled("ygocraft:fotb_classic", "Force of the Breaker"),
            new Bundled("ygocraft:fotbse_special", "Force of the Breaker: Special Edition"),
            new Bundled("ygocraft:jump07_special", "Shonen Jump 2007 subscription bonus"),
            new Bundled("ygocraft:ysdj_special", "Starter Deck: Jaden Yuki"),
            new Bundled("ygocraft:ysds_special", "Starter Deck: Syrus Truesdale"),
            new Bundled("ygocraft:sjcs07b_special", "Shonen Jump Championship 2007 Prize Card B"),
            new Bundled("ygocraft:ct4a_special", "Collectible Tins 2007 Wave 1"),
            new Bundled("ygocraft:j509_special", "Shonen Jump Vol. 5, Issue 9 promotional card"),
            new Bundled("ygocraft:cp04_special", "Champion Pack: Game Four"),
            new Bundled("ygocraft:taevse_special", "Tactical Evolution: Special Edition"),
            new Bundled("ygocraft:gx04_special", "Yu-Gi-Oh! GX Tag Force 2 promotional cards"),
            new Bundled("ygocraft:pt03_special", "Pharaoh Tour 2007 promotional cards"),
            new Bundled("ygocraft:sdrl_special", "Rise of the Dragon Lords Structure Deck"),
            new Bundled("ygocraft:glasp_special", "Gladiator's Assault Sneak Peek Participation Card"),
            new Bundled("ygocraft:glas_classic", "Gladiator's Assault"),
            new Bundled("ygocraft:glasse_special", "Gladiator's Assault: Special Edition"),
            new Bundled("ygocraft:j511_special", "Shonen Jump Vol. 5, Issue 11 promotional card"),
            new Bundled("ygocraft:hl6b_special", "Hobby League 6 participation card B"),
            new Bundled("ygocraft:hl6c_special", "Hobby League 6 participation card C"),
            new Bundled("ygocraft:hl6d_special", "Hobby League 6 participation card D"),
            new Bundled("ygocraft:hl6e_special", "Hobby League 6 participation card E"),
            new Bundled("ygocraft:hl6f_special", "Hobby League 6 participation card F"),
            new Bundled("ygocraft:hl7a_special", "Hobby League 7 participation card A"),
            new Bundled("ygocraft:hl7b_special", "Hobby League 7 participation card B"),
            new Bundled("ygocraft:hl7c_special", "Hobby League 7 participation card C"),
            new Bundled("ygocraft:hl7d_special", "Hobby League 7 participation card D"),
            new Bundled("ygocraft:hl7e_special", "Hobby League 7 participation card E"),
            new Bundled("ygocraft:hl7f_special", "Hobby League 7 participation card F"),
            new Bundled("ygocraft:j601_special", "Shonen Jump Vol. 6, Issue 1 promotional card"),
            new Bundled("ygocraft:cp05_special", "Champion Pack: Game Five"),
            new Bundled("ygocraft:jle1_special", "Limited Edition 1"),
            new Bundled("ygocraft:hl6a_special", "Hobby League 6 participation card A"),
            new Bundled("ygocraft:dp06_special", "Duelist Pack: Jaden Yuki 3"),
            new Bundled("ygocraft:dp07_special", "Duelist Pack: Jesse Anderson"),
            new Bundled("ygocraft:j603_special", "Shonen Jump Vol. 6, Issue 3 promotional card"),
            new Bundled("ygocraft:gxng_special", "GX Next Generation"),
            new Bundled("ygocraft:yg01_special", "Yu-Gi-Oh! GX Volume 1 promotional card"),
            new Bundled("ygocraft:hl4e_special", "Hobby League 4 participation card E"),
            new Bundled("ygocraft:ehc1_special", "Yu-Gi-Oh! Elemental Hero Collection 1"),
            new Bundled("ygocraft:ehc2_special", "Yu-Gi-Oh! Elemental Hero Collection 2"),
            new Bundled("ygocraft:dr4_special", "Dark Revelation Volume 4"),
            new Bundled("ygocraft:ldpp_special", "Light and Darkness Power Pack"),
            new Bundled("ygocraft:ct4b_special", "Collectible Tins 2007 Wave 2"),
            new Bundled("ygocraft:ydb1_special", "Yu-Gi-Oh! GX Card Almanac promotional cards"),
            new Bundled("ygocraft:wc8_special", "Yu-Gi-Oh! World Championship 2008 promotional cards"),
            new Bundled("ygocraft:gx05_special", "Yu-Gi-Oh! GX Tag Force Evolution promotional cards"),
            new Bundled("ygocraft:sjcs08_special", "Shonen Jump Championship 2008 Prize Card"),
            new Bundled("ygocraft:dpct_special", "Duelist Pack Collection Tin 2008"),
            new Bundled("ygocraft:dpctj_special", "Duelist Pack Collection Tin: Jaden Yuki"),
            new Bundled("ygocraft:gld1_special", "Gold Series"),
            new Bundled("ygocraft:sdde08_special", "The Dark Emperor Structure Deck"),
            new Bundled("ygocraft:jump08_special", "Shonen Jump May 2008 subscription bonus"),
            new Bundled("ygocraft:j605_special", "Shonen Jump Vol. 6, Issue 5 promotional card"),
            new Bundled("ygocraft:pp01_special", "Premium Pack (TCG)"),
            new Bundled("ygocraft:wcps07_special", "Yu-Gi-Oh! World Championship 2007 prize cards"),
            new Bundled("ygocraft:hl4d_special", "Hobby League 4 participation card D"),
            new Bundled("ygocraft:taevp_special", "Tactical Evolution Sneak Peek Participation Card"),
            new Bundled("ygocraft:taev_classic", "Tactical Evolution"),
            new Bundled("ygocraft:ptdn_classic", "Phantom Darkness"),
            new Bundled("ygocraft:ptdnp_special", "Phantom Darkness Sneak Peek Participation Card"),
            new Bundled("ygocraft:ptdnse_special", "Phantom Darkness: Special Edition"),
            new Bundled("ygocraft:lodtp_special", "Light of Destruction Sneak Peek Participation Card"),
            new Bundled("ygocraft:lodt_classic", "Light of Destruction"),
            new Bundled("ygocraft:cp06_special", "Champion Pack: Game Six"),
            new Bundled("ygocraft:lodtse_special", "Light of Destruction: Special Edition"),
            new Bundled("ygocraft:rp01_special", "Retro Pack"),
            new Bundled("ygocraft:pp02_special", "Premium Pack 2 (TCG)"),
            new Bundled("ygocraft:dtp1_special", "Duel Terminal - Preview Wave 1"),
            new Bundled("ygocraft:5ds1_special", "Starter Deck: Yu-Gi-Oh! 5D's"),
            new Bundled("ygocraft:tdgsp_special", "The Duelist Genesis Sneak Peek Participation Card"),
            new Bundled("ygocraft:ct5a_special", "Collectible Tins 2008 Wave 1"),
            new Bundled("ygocraft:cp07_special", "Champion Pack: Game Seven"),
            new Bundled("ygocraft:j609_special", "Shonen Jump Vol. 6, Issue 9 promotional card"),
            new Bundled("ygocraft:tdgs_classic", "The Duelist Genesis"),
            new Bundled("ygocraft:sdzw_special", "Zombie World Structure Deck"),
            new Bundled("ygocraft:csocsp_special", "Crossroads of Chaos Sneak Peek Participation Card"),
            new Bundled("ygocraft:ct5b_special", "Collectible Tins 2008 Wave 2"),
            new Bundled("ygocraft:yg02_special", "Yu-Gi-Oh! GX Volume 2 promotional card"),
            new Bundled("ygocraft:j612_special", "Shonen Jump Vol. 6, Issue 12 promotional card"),
            new Bundled("ygocraft:csoc_classic", "Crossroads of Chaos"),
            new Bundled("ygocraft:dlg1_special", "Dark Legends"),
            new Bundled("ygocraft:gx06_special", "Yu-Gi-Oh! GX Tag Force 3 promotional cards"),
            new Bundled("ygocraft:yap1_special", "Anniversary Pack"),
            new Bundled("ygocraft:j701_special", "Shonen Jump Vol. 7, Issue 1 promotional card"),
            new Bundled("ygocraft:cp08_special", "Champion Pack: Game Eight"),
            new Bundled("ygocraft:jump09_special", "Shonen Jump February 2009 subscription bonus"),
            new Bundled("ygocraft:dp08_special", "Duelist Pack: Yusei"),
            new Bundled("ygocraft:crmssp_special", "Crimson Crisis Sneak Peek Participation Card"),
            new Bundled("ygocraft:j703_special", "Shonen Jump Vol. 7, Issue 3 promotional card"),
            new Bundled("ygocraft:crms_classic", "Crimson Crisis"),
            new Bundled("ygocraft:dpct09_special", "Duelist Pack Collection Tin 2009"),
            new Bundled("ygocraft:sdsc_special", "Spellcaster's Command Structure Deck"),
            new Bundled("ygocraft:sjcs09_special", "Shonen Jump Championship 2009 Prize Card"),
            new Bundled("ygocraft:rgbtsp_special", "Raging Battle Sneak Peek Participation Card"),
            new Bundled("ygocraft:rgbt_classic", "Raging Battle"),
            new Bundled("ygocraft:wc09a_special", "Yu-Gi-Oh! 5D's Stardust Accelerator promotional cards"),
            new Bundled("ygocraft:wb01_special", "Yu-Gi-Oh! 5D's Wheelie Breakers Promotional Cards"),
            new Bundled("ygocraft:wc09_special", "Yu-Gi-Oh! 5D's World Championship 2009: Stardust Accelerator promotional cards"),
            new Bundled("ygocraft:j706_special", "Shonen Jump Vol. 7, Issue 6 promotional card"),
            new Bundled("ygocraft:yg03_special", "Yu-Gi-Oh! GX Volume 3 promotional card"),
            new Bundled("ygocraft:5ds2_special", "Starter Deck: Yu-Gi-Oh! 5D's 2009"),
            new Bundled("ygocraft:dtp2_special", "Duel Terminal - Preview Wave 2"),
            new Bundled("ygocraft:anprsp_special", "Ancient Prophecy Sneak Peek Participation Card"),
            new Bundled("ygocraft:ct6a_special", "Collectible Tins 2009 Wave 1"),
            new Bundled("ygocraft:anpr_classic", "Ancient Prophecy"),
            new Bundled("ygocraft:j709_special", "Shonen Jump Vol. 7, Issue 9 promotional card"),
            new Bundled("ygocraft:sdws_special", "Warriors' Strike Structure Deck"),
            new Bundled("ygocraft:ddy1_special", "Duel Disk - Yusei Version"),
            new Bundled("ygocraft:j711_special", "Shonen Jump Vol. 7, Issue 11 promotional card"),
            new Bundled("ygocraft:sovrsp_special", "Stardust Overdrive Sneak Peek Participation Card"),
            new Bundled("ygocraft:ct6b_special", "Collectible Tins 2009 Wave 2"),
            new Bundled("ygocraft:ha01_special", "Hidden Arsenal"),
            new Bundled("ygocraft:sovr_classic", "Stardust Overdrive"),
            new Bundled("ygocraft:tf04_special", "Yu-Gi-Oh! 5D's Tag Force 4 promotional cards"));

    /** Boosters qui peuvent sortir d'un coffre : non désactivés et avec au moins une carte débloquée, triés par id. */
    public static List<BoosterDefinition> available(Collection<BoosterDefinition> boosters, BoosterOpener opener, Set<String> disabled) {
        List<BoosterDefinition> out = new ArrayList<>();
        for (BoosterDefinition def : boosters)
            if (!disabled.contains(def.id()) && !opener.pool(def).isEmpty()) out.add(def);
        out.sort(Comparator.comparing(BoosterDefinition::id));
        return out;
    }

    /**
     * Booster aléatoire : même composition (slots, taux) que le premier booster classique disponible, mais son pool
     * réunit les extensions de tous les boosters disponibles, et il coûte la moitié de ce booster (arrondi au-dessus).
     * Recalculé à chaque usage : une extension débloquée (ou reverrouillée) par la config entre ou sort toute seule,
     * et le tirage filtre encore chaque carte par {@link BoosterOpener#pool}. Vide si aucun booster n'est disponible.
     */
    public static Optional<BoosterDefinition> randomBooster(List<BoosterDefinition> available) {
        available = available.stream().filter(d -> !d.isSpecial()).toList();   // extensions seulement, jamais un produit spécial
        if (available.isEmpty()) return Optional.empty();
        BoosterDefinition model = available.stream().filter(BoosterDefinition::isClassic).findFirst().orElse(available.getFirst());
        Set<String> sets = new LinkedHashSet<>();
        for (BoosterDefinition def : available) sets.addAll(def.sets());
        return Optional.of(new BoosterDefinition(RANDOM_ID, "Random Booster", RANDOM_CATEGORY, Math.max(1, (model.price() + 1) / 2),
                List.copyOf(sets), model.slots(), ""));
    }

    /** Le booster désigné par un id d'objet scellé : un booster disponible, ou le Booster aléatoire. */
    public static Optional<BoosterDefinition> resolve(String id, List<BoosterDefinition> available) {
        if (RANDOM_ID.equals(id)) return randomBooster(available);
        return available.stream().filter(d -> d.id().equals(id)).findFirst();
    }

    /**
     * Tirage pour un coffre : avec la probabilité {@code chance}, un booster choisi uniformément parmi les boosters
     * disponibles et le Booster aléatoire ; sinon (ou si rien n'est disponible) aucun.
     */
    public static Optional<String> pickForChest(List<BoosterDefinition> available, double chance, RandomGenerator rng) {
        available = available.stream().filter(d -> !d.isSpecial()).toList();   // un deck complet ne se trouve pas dans un coffre
        if (available.isEmpty() || rng.nextDouble() >= chance) return Optional.empty();
        int i = rng.nextInt(available.size() + 1);
        return Optional.of(i == available.size() ? RANDOM_ID : available.get(i).id());
    }
}
