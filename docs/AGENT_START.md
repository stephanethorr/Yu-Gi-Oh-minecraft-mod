# Démarrage rapide pour l'agent (à lire en premier)

Sommaire et pièges déjà rencontrés. Il ne remplace pas la lecture d'ARCHITECTURE et de CARD_FIDELITY.

## 1. Règles

Lis `CLAUDE.md` en entier (court).

## 2. Où est le travail

- Lis `docs/ARCHITECTURE.md` une fois. `docs/CARD_FIDELITY.md` est long : cherche-y seulement ce qui touche tes cartes
  (`grep -n`), ne le relis pas en entier.
- Prochaine case : première case non cochée de `docs/ROADMAP.md` ; prochain produit : première ligne de
  `docs/worklists/ordre_chronologique.md` (classiques et spéciaux mélangés).
- Journal : fin de `docs/ROADMAP.md` (10 lignes max).
- Worklist du set en cours : `docs/worklists/<set>.md`.

## 3. Méthode (consigne du propriétaire, 2026-12-16)

1. **Classer avant de coder** : regroupe les cartes restantes par MÉCANIQUE manquante (remplacement, coût modifié,
   restriction d'Invocation, chaîne, fenêtre de dommages…), pas par nom. Montre le tableau des groupes (nb de cartes).
2. **Primitive générique** dès que 2-3 cartes partagent un comportement absent : une seule primitive moteur
   (EffectContext / RestrictionKind / Builder), puis toutes les cartes du groupe branchées dessus. Script spécifique
   seulement pour un comportement unique. Ne modifie pas une primitive existante qui passe déjà ses tests.
3. **Une famille de mécaniques par lot**, fichiers touchés au strict minimum (nouvelle classe de scripts par lot).
4. **Tests Java purs** (jamais Minecraft pour une règle) : un test par primitive et par carte, cas limites d'abord
   (ordre de chaîne, ciblage, coûts, timing). Lot fini = tests verts.
5. **Sobriété** : pas de réexplication de l'architecture ; plan court → diff → résultat des tests. Brancher une carte
   sur une primitive existante : applique le modèle, sans nouvelle analyse.
6. **Plusieurs lots d'affilée avant la CI** : tests ciblés à chaque lot, suite complète (`tools/local-test.sh --parallel`, ~30 min sur 4 cœurs,
   en arrière-plan) puis push et CI une seule fois pour la série. Pas de sous-agents (trop coûteux).
7. Fin de série : supprime des `.md` ce qui est fini et validé (CLAUDE.md règle 14).

## 3 bis. Pour chaque nouvelle carte

1. Cherche une carte voisine déjà scriptée (même mécanique) dans `engine/src/main/java/com/ygocraft/cards/` et réutilise son style et ses aides.
2. Écris le script, puis un test de comportement par interaction (RealDuel).
3. Relecture : `CardTextAuditTest` doit passer. Une exception `EXCEPTIONS` doit avoir une raison en une ligne.
4. Ne relis pas les anciennes cartes : la relecture les couvre déjà à chaque lancement des tests.
4. **OBLIGATOIRE à CHAQUE fin de session (consigne du propriétaire, 2026-12-16)** : ajoute au moins UNE amélioration qui
   réduit les tokens de la création de cartes, tirée de ce que tu as compris ou réglé pendant la session, puis dis-la dans
   le résumé final (« Amélioration : … »). Par ordre de préférence : (a) une primitive `EffectContext`/`Filters` ou une
   aide de test (`RealDuel`, `d.settle()`…) qui évite de réécrire du code ; (b) un outil (`tools/ScriptWorklist` : meilleurs
   regroupements, cartes proches) ; (c) une recette dans « Recettes de création de cartes » (§3 bis) ou un piège (§5). Fusionne ou supprime les lignes
   devenues inutiles : ce fichier reste court (une ligne par astuce, pas d'historique).

5. **OBLIGATOIRE à CHAQUE fin de session (consigne du propriétaire, 2026-12-24)** : ajoute aussi au moins UNE amélioration qui
   raccourcit la CI (fuzz moins redondants, classes de test lentes découpées ou allégées sans perdre de cas, cache Gradle,
   étapes en parallèle), sans retirer de vérification. Mesure avant (durée du dernier run vert), annonce-la dans le résumé
   (« CI : … »). Le but est une CI de plus en plus courte, même si la session y perd un peu de temps.

6. **OBLIGATOIRE à CHAQUE fin de session (consigne du propriétaire, 2026-12-24)** : accélère aussi les TESTS en local
   (`tools/local-test.sh`) et le FUZZ (parties de bots), sans retirer de vérification ni de parties. Mesure avant et après
   (`build/local-test/durations.txt`), annonce « Tests : … » et « Fuzz : … ». Termine toujours la session par le prompt
   complet de la suivante, amélioré, qui reprend cette consigne.

### Recettes de création de cartes (à enrichir à CHAQUE session, voir le point 4)

- CI : après un run vert, `tools/ci-durations.sh` reprend les vraies durées des classes (les mesures locales faussent la répartition des 5 machines).
- Fusion : après `merge-lots.sh`, lancer la suite COMPLÈTE avant de croire à « compile OK » (un lot peut changer le type d'une liste partagée sans erreur de compilation).
- Lots en parallèle, sans rien réécrire : `tools/import-lot.py`, puis `tools/split-lots.py cartes.txt "Arch1" "Arch2,Arch3" _ …` (un argument par lot), consignes toutes prêtes dans `docs/AGENT_CONSIGNES.md`, prompts de 3 lignes.
- CI : la tâche « tests » tourne sur 4 machines (`-Pshard=i/4`, équilibrées par `tools/durations.txt`) ; recopier `build/local-test/durations.txt` dans ce fichier en fin de session.
- Écrans : bloquer le clic ne suffit pas, bloquer aussi le relâchement (`allowMouseRelease`) hors du panneau, sinon Minecraft jette la pile tenue.
- Fusion de lots : `git merge` puis `tools/keep-both.py` (ne résout que les ajouts des deux côtés ; le reste à la main), compiler APRÈS CHAQUE lot, puis relancer les tests des lots déjà fusionnés (une fusion peut perdre un appel sans erreur de compilation). Deux lots peuvent coder la même mécanique sous deux noms (Djinn) : mettre les cartes d'une même famille dans le même lot.
- CI : Gradle lance les CLASSES de test en parallèle, jamais les méthodes d'une classe : un fuzz lourd = sa propre classe (`FocusFuzz1-6Test`). `tools/local-test.sh --parallel` finit par la liste des 15 plus lentes (`build/local-test/durations.txt`).
- Travail à plusieurs (chef + agents) : sessions cloud (`Agent` avec `isolation: "remote"` SANS `subagent_type`, sinon même dossier). Base sur une branche NEUVE (`lot/base-<set>`, jamais de push forcé), `docs/worklists/lot-X.md` (cartes + texte) et consignes communes commitées : les prompts tiennent en 3 lignes. Un 8e agent peut être refusé (limite) : le relancer par `send_message` quand un autre a fini.
- Préparer la base : importer, `tools/wire-set.sh <set> "Nom"` (crée 8 fichiers de lots branchés) et `tools/wire-set.sh --special <code> "Nom"` par produit, puis `tools/new-cards.py --pending <sets…>` (liste les cartes et les fait tolérer par les tests ; à vider à la fin). Fusion : `tools/keep-both.py` puis compiler ; les conflits du moteur sur une même ligne se résolvent à la main.
- Chef : `tools/merge-lots.sh <set> h a c …` fusionne, résout les ajouts, compile après chaque lot (`tools/comp.sh` seul = tout compiler en 30 s).
- Fusion : une méthode du moteur touchée par deux lots (partenaires de Synchro en main) se recombine à la main ; `materials` vide à l'import quand le matériel est un archétype (`FidGapsGTest` le signale).
- Tests côté joueur (protocole réseau) : `Bp01WireKit` (mise en place, `offered`, cibles, réponses) et `WireDuelTest` ; un fuzz
  joueur = copier `Bp01WireFuzzTest`, listes de cartes dans `core/src/test/resources/<lot>/` (jamais dans `docs/worklists`, supprimées).
- Fin de lot : après les agents de cartes, lancer 2 agents « joueur », 1 « écran » (test client + captures) et 1 « fidélité »
  (raccourcis signalés) sur la branche fusionnée : ils ont trouvé une quinzaine de bugs que les suites vertes des lots ne voyaient pas.
- Tribut « Tribute Summoned » = `MAY_TRIBUTE_ONE_IF` (+ `MAY_SET_WITH_ONE_TRIBUTE_TOO`) ; « Tributed for a Tribute Summon » = `DuelEvent.Tributed` + `tributedForSummonTurn` ; effet Rapide en main pendant le tour adverse : la fenêtre ne s'ouvre qu'après une action adverse.
- Tests de cartes : `TdgsKit` (`resolveAll` résout tout, déclencheurs obligatoires compris ; `clean(t)` = tour + mains vides, `revivable` = Xyz/Synchro au Cimetière qui peut revenir, `turn`, `attack`, `fire`, `pick`, `option`, `emptyHand`, `procedure`, `normal`) évite de réécrire la mise en place ; une erreur de bots sans pile = `JAVA_TOOL_OPTIONS=-XX:-OmitStackTraceInFastThrow`.
- Lot complet en une commande : `tools/import-lot.py lot.txt > cartes.txt` (une ligne = arguments de SetImporter ; règle 16, câblage et pending-scripts compris). Découpe entre agents : regrouper par ARCHÉTYPE (les Duel Terminal en sont pleins), un `docs/worklists/lot-X.md` par agent + un fichier de consignes commité, prompts de 3 lignes, rapports de 20 lignes par message.
- Suite locale : 10 classes par JVM environ (une JVM par classe coûtait ~1,5 s chacune) ; durées par classe dans `build/local-test/durations.txt`.
- Flip : la résolution a lieu après la Damage Step, `ctx.attacker()` est vide (retenir l'attaquant sur `PositionChanged`). Choisir une position en différé = un `TRIGGER`, pas `atNextEndPhase`.
- Import en local (plus rapide que le workflow) : `javac` sur `tools/src/main core/src/main engine/src/main` (classpath Gson) puis `java com.ygocraft.tools.SetImporter --set XXX …` ; une carte nouvelle = son nom absent de `cards/*.json`.
- Nouvelle extension : `gh workflow run` est bloqué (GraphQL) → `gh api repos/<o>/<r>/actions/workflows/import-set.yml/dispatches -f ref=main -f 'inputs[set]=IOC' -f 'inputs[langs]=fr'`,
  puis `git fetch origin 'refs/heads/import/*:refs/remotes/origin/import/*'` et `git checkout origin/import/<set>-<n> -- docs/worklists mod/src/main/resources/data`.
- « Invocation Spéciale en bannissant N du Cimetière » : `banishingProcedure(n, filtre)` ; « 1 X et 1 Y » : `banishingEachProcedure(f1, f2)` (modèle : `IocScriptsA`).
- Test d'un déclencheur : OBLIGATOIRE (sans `.optional()`) = résolu tout seul, pas de `fire` ; `optional()` = `PgdBatchDTest.fire`. « Une fois par tour, 1 effet parmi 2 » :
  `usedThisTurn("clé")`/`markUsedThisTurn("clé")` (propre à la carte). Compteur de tour : le joueur 0 attaque aux tours impairs ≥ 3 (`toBattle(3)`).
- « A, then B » dans un même effet : appeler `ctx.then()` entre A et B (un « When … : you can » déclenché par A manque alors son moment) ; test : `WordingRulesTest` (spells 916-918).
- Duel de test : `d.ok(0, DeclareAttack)` ouvre d'abord une fenêtre au joueur du tour s'il peut activer (Spirit Ryu…), sinon à l'adversaire ; `FidPriorityTest` montrent le patron.
- Test moteur avec cartes factices (règle sans carte réelle) : `CardData.monster/trap(...)` + `SimpleScript.of` dans un `CardScriptRegistry`, `mapRepo(...)`, `MrdBatchATest.put(e, carte, joueur, zone, n)` (+ `setFaceUp(true)`), puis `e.activatable(0)` ; modèle : `FidSkillDrainTest`.
- Monstre « LV » : `SodScriptsA.lvUp(clé, "Nom LV suivant", LvTiming.OWN_STANDBY|END_AFTER_KILL, opt)` (+ condition / action sur l'Invoqué) ;
  « Must be Special Summoned by X » = `cannotNormalSummon()` + `SPECIAL_SUMMONED_ONLY_PROPERLY`, et X Invoque par `specialSummonProperly`.
- Info d'une carte qui a changé de zone (« si elle avait été Invoquée par … ») : `setCardCounter` avant, `previousCardCounter` dans le déclencheur.
- Une Magie qui peut détruire une Magie/un Piège doit déclarer `.destroysSpellTraps(ctx -> …)` (Judgment of Anubis) et un effet qui détruit un monstre `.threatensMonsters(…)` : le fuzz les vérifie. Contrôler qu'un correctif est causal : `git stash` le fichier moteur, relancer le test (il doit échouer), `git stash pop`.
- « Au début de votre Draw Phase » (avant la pioche normale) : `TRIGGER` sur `PhaseChanged(DRAW)` du joueur du tour, relevé par `preDrawTriggers` (modèle : Cyber Archfiend, `CrvScriptsA`) ; « main vide » : `CrvScriptsA.emptyHand`.
- « Tribute 1 <Attribut> monster » (+ info du Sacrifié : ATK d'origine, exclusion « except the Tributed monster ») : `CrvScriptsB.tributeAttribute(a, (ctx, m) -> …)` ;
  « give control to your opponent until the End Phase » : `ctx.giveControlUntilEndOfTurn`. Test : `d.onField(p, nom)` cherche par PROPRIÉTAIRE (carte volée : `onField(propriétaire)` puis `.controller()`) ;
  `d.settle()` répond aussi aux questions de résolution (1er choix) : pour choisir, `pick` (coût) → `d.passAll()` → `pick`.
- « Tue un monstre au combat » : `ctx.destroyedByBattleThisTurn(ctx.source())` dans le `when` (le combat est déjà fini ; `attacker()` est vide).
- « Target 1 X and 1 Y » : `Targeting.oneEach(fX, fY)` ; « Fusion Summon 1 <Type/archétype> » (main+Terrain, ou bannis du Terrain+Cimetière) : `CrvScriptsC.fuse(ctx, filtre, terrainOuCimetière)` (renvoie le monstre Invoqué : Power Bond). Test : Extra Deck = `d.e.state().createCard(RealDuel.card(nom), p, ZoneType.EXTRA_DECK)`.

- Question hors chaîne (effet « avant la pioche » sans maillon, comme Maharaghi) : `ctx.beforeNextDraw(joueur, c2 -> …)` ; `c2.select/chooseOption` y sont rejoués avec leurs réponses (`runPreDrawHooks`). Plusieurs Unions qui protègent : `equipSubstitutes` ; « Carte Magie » sur le Terrain : `ctx.isSpellCard(c)`, jamais `c.data.isSpell()`.
- Un effet qui fait défausser l'adversaire
  doit déclarer `.makesDiscard()` (sinon le fuzz « défausse non déclarée » échoue) ; le fuzz le détecte seulement avec la carte dans un deck.
- « À la fin de la Damage Step, si cette carte a combattu un monstre : … » : `IocScriptsB.afterBattle(id, clé, filtreAdversaire, action)` (retient l'adversaire à la déclaration d'attaque).
  Test : l'adversaire doit SURVIVRE au combat (monstre en Défense avec DEF > ATK de l'attaquant). Stats/races réelles : lire `cards/<set>.json` (race en minuscules), jamais de mémoire.
- « Tant qu'Umi est face recto » : voir `IocScriptsB.umiFaceUp` ; restrictions de combat existantes : `PIERCING`, `CAN_ATTACK_DIRECTLY`, `SECOND_ATTACK`, `MUST_ATTACK`, `CANNOT_BE_ATTACKED`, `UNAFFECTED_BY_SPELLS`, `DESTROYED_UNLESS`.
- Une question (`choosePosition`, `select`) doit être posée AVANT toute modification dans une résolution (sinon « chooseOption() after modifying the duel ») : poser la position une fois, puis boucler.
- Un effet avec `withSetRule` doit pouvoir être satisfait : `Targeting.isSatisfiable` teste maintenant les ensembles (sinon le déclencheur obligatoire bloque le duel, vu par le fuzz).
- Magie/Piège IOC : `IocScripts.spell(id, cond, ciblage, résolution)` ; coûts `IocScripts.tributeCost(filtre)` / `banishFromGraveyardCost(n, filtre)` ; `IocScripts.isEnd(ctx, e, joueur)` pour un déclencheur d'End Phase.
  Test d'un déclencheur d'End/Standby : `advanceTo` REFUSE les déclencheurs optionnels ; avance à la main jusqu'à la phase puis `PgdBatchDTest.fire` (modèle : `IocBatchD2Test.toEnd`, `IocBatchETest.toTrigger`).
  Une `Select` répond avec des UID de cartes (pas des index) ; l'ordre est : coût, `passAll()`, puis questions de résolution. Les decks de `RealDuel` sont pleins de Beaver Warrior (Bête-Guerrier) : désigne toujours la carte voulue.
- Trouver le type d'une carte avant de la tester : `kind`/`spell_type`/`trap_type` dans `cards/<set>.json` (Ninjitsu, Human-Wave = Pièges Continus → `d.setCard`, pas `d.hand`). Un Piège à jouer pendant le tour adverse : `d.toBattle(2)` + `DeclareAttack(x, DeclareAttack.DIRECT)` ouvre la fenêtre.
- Carte qui doit détruire/retrouver « ce monstre-là » quand elle part : `ctx.setCardCounter(monstre, "clé", source.uid + 1)` à la résolution, puis un `TRIGGER` « source quitte le Terrain » qui cherche les monstres portant ce compteur (Ninjitsu, Amplifier ; `+ 1` car le compteur par défaut vaut 0).
- Excavation : `ctx.excavate(joueur, n)` / `ctx.excavateUntil(joueur, filtre)` (montrent les cartes ; à appeler APRÈS les `select`, voir Monster Gate / Enchanting Fitting Room dans `AstScriptsK`).
- Règles moteur à drapeau (une `RestrictionKind` par règle, jamais un test sur le nom d'une carte) : `DOUBLE_TRIBUTE`, `BATTLE_VICTIMS_SHUFFLED_INTO_DECK`, `NEGATE_GRAVEYARD_EFFECTS`, `DOES_NOT_NEGATE_OWN_TRAPS`, substitut de Fusion = `MaterialRules.substitute` (d'après le texte).
- Nouvelle extension, fin de lot : vérifier avec `ids absents` : `grep -o '[0-9]\+L' docs/worklists/<set>.md | sort -u` contre `grep -rho '[0-9]\+L' engine/.../cards/<set>/`.
- Vol de monstre : `takeControl(m, Until.END_OF_TURN)` (jusqu'à la End Phase), `takeControlWhileOnField` (Équipement), `takeControlWhileFaceUp` (Charmers) ; « qui peut être Invoqué Normalement » : `ctx.canBeNormalSummonedOrSet`. « If this card attacks, no Spell/Trap » : `TlmScriptsB.gearLock()`.
- Piège/Jeu-Rapide « When … is Summoned » : `ctx.recentEvents()` est VIDE à la résolution → retenir le monstre dans le coût (`Cost.of(…, ctx -> ctx.setCostValue(uid))`, modèle : Inferno Reckless Summon, `SpecialScriptsR`). Équipement « détruit à la place au combat, sans dommages » : Bubble Blaster (même fichier).
- Coût « Pay N LP » : `EffectParts.Cost.payLp(n)` (ne plus recopier de `payLp` privé). « This turn, X » : `ctx.restrictThisTurn(kind, filtre)` (filtre testé avec le contexte de la carte source,
  même partie) : dommages annulés (`CONTROLLER_TAKES_NO_DAMAGE_FROM`), attaques directes (`CANNOT_BE_ATTACKED` sur ses monstres), annulation (`NEGATE_EFFECTS_THIS_TURN`).
- « The turn player can/must … » : maillon du contrôleur, mais `ctx.select(joueurDuTour, …)` / `chooseOption(joueurDuTour, …)` (modèle : `SodScriptsE` Two-Man Cell, `SodScriptsF` Ectoplasmer).
  « Envoyé au Cimetière par l'effet d'une Magie Continue » : `ctx.sentToGraveyardBy(c)` (modèle : Malice Doll).
- Carte qui répond à une CATÉGORIE d'effet (Muko, Barrel, Watcher) : champ booléen dans `EffectDefinition` (+ `withX`, `Builder.x()`, `SimpleScript.x(clé)`), invariant dans `FocusFuzzTest.sub`, condition `ctx.respondingTo().effect().x()`, effet par n° de maillon (`discardDrawsOf`, `redirectDamage`). Tout effet de pioche déclare `.drawsCards()`.
- Carte qui AJOUTE du Deck à la main : déclarer la clé de l'effet dans `SearchEffects` (Thunder King / Mistake) ; « Deck ou Cimetière » : filtrer avec `ctx::addable`.
- Piège « When X : » en test : `d.activate(...)` de l'action X puis `d.untilOffered(p, piège)` (sans `settle()` avant : il passerait la fenêtre).
  Attribut : toujours `ctx.hasAttribute(c, A)` (Doriado), jamais `ctx.attribute(c) == A` ; « le Niveau devient N ce tour » : `ctx.setLevelThisTurn`.
- Tests : `d.handSize(p)` / `d.graveSize(p)` / `d.lp(p)` / `d.atk(c)` (auras comprises) / `d.onField(p, "Nom")` (renvoie la carte ou null : `assertNotNull`) au lieu de `d.e.state()…`.
- Aides publiques réutilisables : Équipement ciblé `MrdScripts.equipActivation(filtre, atk, def)` (+ `LobScripts.equipOnlyTo`) ; Piège Continu lié à 1 monstre
  `RdsScriptsE.bind(ctx, t)` / `RdsScriptsE::bound` (filtre de restriction) ; « bannir N ou plus » `banishingAtLeastProcedure` + `ctx.banishedForSummon(c)`.
  Une carte mélangée dans le Deck change d'uid : vérifier par le nom (`deck().stream().anyMatch(c -> c.data.name().equals(…))`).
- Aides partagées entre extensions (publiques) : `SodScriptsA.lvUp`/`faceUp`, `SodScriptsC.attributeOnField`, `RdsScriptsB.DISCARD_1` (coût
  « Discard 1 card »), `RdsScriptsC.flippedFaceUp`. « Name always treated as "X" » : `Filters.hasName(c, "X")`, jamais `data.id() ==`.
- « When Normal Summoned, no Traps can be activated » : `CANNOT_BE_ACTIVATED` + `ctx.beingNormalSummoned(ctx.source())` (`RdsScriptsA`).
  Nouvelle clé de traduction : l'ajouter à `en_us.json` ET `fr_fr.json` (avant le `}` final).
- Coût « Tribute this card » : `EffectParts.Cost.tributeSelf()`. Magie qui cible annulée sans destruction : `NEGATE_TARGETING_SPELLS_KEEP` ; attaque rendue directe : `ctx.makeAttackDirect()` ;
  copier un maillon : `ctx.copyResolution(link)` ; détruit → dessus du Deck : `ctx.destroyToDeckTop` ; Invocation sans Sacrifice : `MAY_SUMMON_WITHOUT_TRIBUTES`.
  Test : `RdsBatchETest.toQuestion(d)` passe les fenêtres ET place les déclencheurs obligatoires jusqu'à la question (sinon `PlaceTrigger` au lieu de `SelectCards`).
  Déclencheur « après le calcul » : `attacker()`/`attackTarget()` y sont VIDES → retenir le combat sur `AttackDeclared` (modèle : Big Core, `RdsScriptsE`).
- Aides FET : coût « un de chaque X » = `Cost.chooseSet(clé, candidats, n, peutPayer, règle, payer)` ; « chaque fois que » = `FetScriptsC.gains500WhenDestroyed` / `afterEachSpellResolves` ;
  Équipement qui réanime = `FetScriptsD.reviveAndEquip` ; Fusion par Sacrifices = `FetScriptsE.hexSealed` ; « pendant N tours, quand il pioche » = `ctx.watchDraws` ;
  fenêtre de réponse en test : `FetBatchATest.windowFor(d, p)`. Ressusciter une Fusion/un Rituel en test : `markProperlySummoned` d'abord (sinon refusé).
  Filtre de restriction qui relit les ATK (Pole Position) : garde-fou `ThreadLocal`, sinon le fuzz tourne des heures (lancer le fuzz de l'extension SEUL d'abord, ~1 min).
- Combat (CRV lot D) : « une fois par tour non détruit au combat » = `ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE` ; Pièges depuis la main = `TRAPS_FROM_HAND_WHEN_ATTACKED` ; dommages de combat renvoyés « pour ce combat » = `ctx.reflectBattleDamageThisBattle(joueur)` ; « Défense en fin de BP + position figée » = `PsvScripts.restAfterAttacking()` ; « When opponent declares an attack » = `MrdScripts.opponentJustAttacked` ; monstre que l'adversaire vient de Poser = `PsvScripts.justSetByOpponent`. Aura qui COMPARE des ATK (Skyscraper) : garde `ThreadLocal` (`CrvScriptsD.COMPARING`), sinon récursion infinie. Test d'un Piège Continu déjà actif : `d.setCard(…).setFaceUp(true)` (un Piège Posé n'est pas proposé en Main Phase adverse sans fenêtre).
- Compteurs (CRV lot E) : « put N counters » = `ctx.setCardCounter(c, CrvScriptsE.COUNTER, n)` (affiché « Compteurs : N », lu en test par `d.e.viewFor(p).markersOf(uid)`) ;
  coût « autant que de compteurs » = `Cost.chooseCount(clé, candidats, ctx -> n, payer)` ; « exactement N cibles » = `new Targeting(1, max, f).withSetRule((ctx, s) -> s.size() == n)`
  (`isSatisfiable` essaie toutes les tailles) ; recruteur « 1500 ATK ou moins » d'un Type = `MrlScripts.recruiter(id, filtre)` ; « attaqué face verso puis détruit » =
  `PositionChanged` depuis face verso + `CardDestroyed(byBattle)` dans `ctx.recentEvents()` (Poison Draw Frog) ; changement de position d'Union = `MfcScripts.unionPositionChange()`.
- Fidélité lot E : `d.untilOffered(p, carte)` passe aussi les phases (Standby suivante…) ; « effets annulés ? » = `ctx.effectsNegated(c)` (RESET_DISABLE, modèle Fusilier) ;
  carte face recto dans un Deck = `ctx.shuffleFaceUpIntoDeckOf` ; Invocation hors chaîne au début de la Standby Phase = réponse possible (`beingSummoned`) ;
  déclencheur « à votre prochaine Standby Phase » = observateur `alsoJustSentToGraveyard` qui note le tour + `TRIGGER` sur `PhaseChanged(STANDBY)` (Vampire Lord).
- Attaque ou Invocation avec un coût : `attackTribute()`, `handSpecialSummonPaying(lp, cond)` ; règle propre à la carte (3 Sacrifices, sans Sacrifice, déclencheur depuis le Deck) = tableau « été 2004 » de CARD_FIDELITY.
- Un marqueur de `publicMarkers(viewer)` doit supporter `DuelView.SPECTATOR` (-1) : pas de `state.player(viewer)` sans garde.
- Amélioration : déclencheur résolu par un AUTRE joueur (« the turn player / the summoner can ») = `EffectParts.TriggerWhen.by(when, (ctx, e) -> joueur)` ; plusieurs déclarations à l'activation = `Cost.declaring(Cost.declaring(coût, …), …)` (index combiné dans `ctx.costValue()`) ; « les Pièges ne peuvent pas être activés » (cartes, pas effets) = `CARD_CANNOT_BE_ACTIVATED` ; ATK fixée « ce tour » = `ctx.setFinalAtkThisTurn` ; ATK/DEF d'origine remplacées = `ctx.setOriginalAtk` + `ctx.setOriginalDef` (posées à l'Invocation par un `onEvent`, modèle Fusilier Dragon ; à brancher sur Behemoth, Catnipped Kitty, Lost Guardian, Megarock Dragon) ; Équipement qui part AVEC son monstre = `ctx.leftTheFieldEquipped`. Archétype douteux : `setcode` dans `cards.cdb` (BabelCDB). `tools/local-test.sh` demande gson ≥ 2.11 (`YGO_GSON`).

- Amélioration : effet activé depuis le Cimetière = effet `IGNITION` à clé `grave_…` avec condition `zone() == GRAVEYARD` (modèle Phoenix Blade, `SpecialScriptsP`) ; libellé de bouton ≤ 16 caractères (`EffectLabelsTest`) ; mémoire d'un monstre détruit au combat = `ctx.previousCardCounter`.
- Produit spécial en cloud : `db.ygoprodeck.com` répond, donc importer en local ; seuls les ids de `cards/<set>.json` absents de `engine/.../cards` sont à scripter. Un produit fait de Jetons seuls donne 0 carte.
- Bloquer des zones : `ctx.blockMonsterZones(carte, codes)` avec `freeMonsterZoneCodes()` (Monstre) ou `unusedSpellTrapZoneCodes()` (Magie/Piège) ; « N <Type> monsters » en Matériels = `MaterialRules` (rien à scripter).
- « Ce tour, l'adversaire ne peut pas… » : `ctx.restrictThisTurn` + `OPPONENT_CANNOT_SUMMON_OR_SET_MONSTERS` / `_SET_SPELL_TRAPS` / `_SPECIAL_SUMMON`, `MONSTER_EFFECTS_CANNOT_BE_ACTIVATED`, `NEGATE_EFFECTS_THIS_TURN`.
- Piège-Monstre (`specialSummonAsTrapMonster`) : seuls ses effets `CONTINUOUS` restent actifs une fois Invoqué (Stronghold, `SpecialScriptsAA`) ; question posée APRÈS des destructions = `ctx.andThen(next -> next.select(…))`.
- Tests en cloud : `apt-get update && apt-get install -y openjdk-25-jdk-headless junit5`, `PATH=/usr/lib/jvm/java-25-openjdk-amd64/bin:$PATH`, `tools/local-test.sh --parallel` en arrière-plan.
- Monstre rangé en Zone Magie/Piège : `ctx.placeAsSpell` ; « Magie/Piège Continu » (ces monstres compris) : `FotbScripts.continuous` ; « a été Sacrifié » : `ctx.tributedThisTurn`. Lancer le fuzz de l'extension dès les scripts compilés (~40 s) : il liste tous les `inflictsDamage` / `threatensMonsters` / `drawsCards` oubliés.
- Gemini : le moteur ignore les effets d'un Gemini pas encore réveillé (rien à tester dans le script) ; « Monstre Normal » = `c.isNormalMonster()`, jamais `c.data.…` ; test : `c.unlockGemini()`.
- Import en cloud : Gson = `/opt/apache-maven-*/lib/gson-2.13*.jar` (le copier dans `~/.m2/.../2.13.1/`) ; codes JUMP du dépôt = `J509`, `J511`. Une règle « annule des monstres » doit aussi couvrir Jinzo (`cardRestrictionActive`, `jinzoNegates`).

- Synchro : `d.e.synchroOptions(joueur)` (bots, fuzz) ; test = `SynchroTest.synchro(d, extra(d, nom), matériels…)` ; Niveau modifié = `LEVEL_PLUS_ONE` / `LEVEL_MINUS_ONE` ; « Set this card again » = `ctx.setAgain`.

- Aides RealDuel : `endTurn()`, `activateAndPick(joueur, carte, choix…)`, `assertNeverOffered(joueur, carte)`, `banished(nom, joueur)`, `passThenPick(choix…)` (après `activate` avec cibles ou clé), `synchro(joueur, synchro, matériels…)` (dit POURQUOI c'est refusé) ; `onField` (nom), `untilOffered`, `toTrigger`, `trigger(carte, cibles…)` (attend le déclencheur et l'active).
- Un nouveau balayage de `state.allCards()` pour une règle commence par `if (!anyDeclares(kind)) return false;` (genres portés par les cartes du duel ; un `disguise` remet `inDuelStamp = -1`). Il a divisé la suite par deux.
- Règle continue demandée à chaque carte : passer par `CardScriptRegistry.declares(id, kind)` (mémorisé) AVANT `effectsOf` ; ne jamais balayer les effets de tout le Terrain dans une méthode appelée par `effectsOf` (les fuzz perdaient 75 % de leur temps).
- Moteur, chemin chaud : genres de règles et effets d'une carte = `c.declared(scripts)` / `c.scriptEffects(scripts)` (gardés sur la carte) ; avant un balayage, `anyDeclares(kind)` ; tester le gratuit (tampon, zone) avant `effectsNegated`.
- Lenteur d'un test : `java -XX:StartFlightRecording=filename=f.jfr,settings=profile …` puis `jfr print --events jdk.ExecutionSample f.jfr` ; la CI affiche `LENT <s> <classe>` au-delà de 60 s.
- Travail à plusieurs : un bug ancien trouvé par le fuzz est corrigé par PLUSIEURS agents à la fois (Lifeforce Harmonizer, 5 fois) : après `keep-both.py`, chercher les lignes doublées. Faire `git fetch` des branches juste avant de fusionner (une branche poussée après le fetch manque sans erreur).
- Audit des textes : une aide `static` écrite sur UNE ligne fait lire à l'audit la méthode suivante ; une aide au nom banal (`monsters`, `named`) peut casser la relecture d'une carte d'une autre extension.
- Carte Xyz : rien à coder pour l'Invocation (`MaterialRules.xyzLine` lit « N[+] Level L [Attribut|Type] monsters » ; une autre condition = l'étendre là, avec un test). Détacher comme coût = `Cost.detach(n)` (tout Matériel de vos monstres : `ctx.detachMaterial`) ; nombre = `ctx.overlayCount` ; « détachez 1 à la place de la destruction » = `MAY_DETACH_INSTEAD`. Un Xyz n'a pas de Niveau : filtres « Niveau N ou moins » = `levelAtMost(N)` / `ctx.levelAtMost(c, N)`, jamais `level() <= N`. Modèle : `SpecialScriptsYs11`, tests `Ys11Test`.

- Lots en parallèle : une même règle lue dans le texte (« cannot be used as a Synchro Material Monster ») est codée par presque chaque agent : après fusion, chercher les doublons (`RestrictionKind`, `MaterialRules`, `DuelEngine`). Le fuzz croisé (`HaseMergeFuzzTest`) trouve les drapeaux oubliés (`specialSummons()`).
- Entretien « once per turn, during your Standby / End Phase » (sans maillon, même annulé) : `onEvent(new StandbyDuty(…))` / `EndPhaseDuty` ; règle « while… » pour les DEUX joueurs : filtre = la condition, lu par `conditionalRule` (`ShviScriptsC`).

## 4. Vérifier avant de pousser

- Tests locaux : `tools/local-test.sh --parallel`.
- Ne boucle pas sur l'attente de la CI (souvent 30 min ou plus). Pousse, mets à jour la case et le journal,
  puis termine. La prochaine exécution vérifie le résultat de la CI avant de continuer.
- Une case ne se coche que si sa CI est verte.

## 5. Pièges déjà rencontrés (ne pas les refaire)

- `destroy` détruit ; il n'annule pas. Une Magie Normale ou Jeu-Rapide détruite en chaîne se résout quand même.
- « When a monster is Summoned » ne répond qu'à une Invocation, pas à une Magie activée ensuite.
- Une carte qui reste sur le Terrain jusqu'à ce que son script la retire utilise `keepOnFieldWithCount` (compteur affiché juste), jamais un faux nombre de tours.
- Les tests qui parcourent des fichiers doivent être indépendants de l'ordre de lecture (la CI ne lit pas dans le même ordre).
- Les noms d'API Minecraft 26.3 ne se devinent pas : vérifie dans le dépôt.
- Le nom d'une carte dans un texte n'est pas toujours celui des données (« Red-Eyes B. Dragon » = `Red-Eyes Black Dragon`) : vérifie dans `cards/*.json`.
- Une ligne de texte de lang trop longue fait échouer `EffectLabelsTest` (16 caractères max pour un libellé multi-effets).
- Le quota d'artefacts GitHub peut être plein : son échec seul n'est pas un échec du mod (la CI ignore désormais ces étapes).
- Un test client (`DuelScreenClientTest`) vérifie les débordements : un texte qui peut être long doit être raccourci.
- `CardTextAuditTest` rattache à une carte le code qui suit la 1re apparition de son identifiant : n'écris JAMAIS
  l'identifiant d'une AUTRE carte en littéral dans un script (passe par son nom).
- `CardTextAuditTest` suit le corps de la 1re définition d'une aide appelée par son nom : une surcharge qui délègue doit venir APRÈS la version complète.
- Fichiers de langue : ils contiennent des clés en double ; ajoute des lignes avant le `}` final, ne les reformate pas.
- `ygotest.sh` accepte `YGO_ROOT` / `YGO_OUT` (autre copie du dépôt) et `--select-class <classe>` (tests ciblés).
- Un test ne passe pas l'effet d'un monstre qui ne gagne pas son combat : vérifie les ATK/DEF des cartes de test.
- `SodScriptsA.faceUp` = monstre face recto en Zone Monstre : pour une Magie/un Piège face recto, `c.zone().isOnField() && c.isFaceUp()`.
- Le test client (CI seulement) plante sur une rareté inconnue des données : `RarityDataTest` le voit sans Minecraft (raretés de `cards/*.json`, emplacements de booster non vides).
- Les cartes d'Extra Deck (Fusions…) à effet se scriptent comme les autres : `CardData.needsScript()` les met dans la worklist et dans `<Set>ScriptCoverageTest` ; seules les Fusions dont le texte n'a que leurs matériels sont exclues. Branchement : `r.register`, pas `add`. Un coût « Discard 1 card » d'une Magie jouée depuis la main exclut la carte elle-même (`MfcScripts.discardOne()` / `RdsScriptsB.DISCARD_1`).
  Modèles : `cards/fusion/FusionScripts` (Invocation par bannissement des matériels = `summonProcedure` sur une Fusion, lue par `DuelEngine.contactFusion` ; le menu la propose si le texte contient « by banishing the above cards you control »).
- Procédures d'Invocation : l'écran ne les devine plus, il suit le marqueur serveur `PROCEDURE` (`DuelEngine.procedureMarker`) ; rien à coder côté client.
- « Cannot be Normal Summoned (but can be Normal Set) » : le client propose seulement « Poser » (`ClientCardData.normalSetOnly`).

## 6 bis. Fin d'une extension entière : liste de cartes interdites / limitées (consigne du propriétaire, 2026-12-16)

Seulement au bilan d'une extension (toutes ses cartes scriptées), pas après un lot. Relire TOUTES les cartes débloquées
jusqu'à cette extension et refaire la liste conseillée : ce qui était interdit / limité / semi-limité à l'époque (listes TCG de
la sortie de l'extension), ce qui le serait avec ce qu'on sait aujourd'hui, et ce que le pool de cartes du mod rend plus ou
moins fort (moins de cartes : pioche, vol et retrait pèsent plus lourd). Mettre à jour ENSEMBLE :
1. `mod/src/main/resources/ygocraft/banlist.recommended.json` (IDs + `_names`) : appliquée toute seule au lancement du serveur ;
2. `docs/banlists/recommandee.md` : une ligne par carte avec sa raison (titre et « dernière relecture » à jour ; section
   « Extensions relues sans changement » pour ce qui reste à 3) ;
3. `ServerConfigTest` : une assertion par carte ajoutée ; `everyRecommendedCardIsExplainedInTheDoc` vérifie le reste.

- Bouton d'Invocation d'une procédure : `procedureImpossible` doit refuser ce que `handProcedure` refuserait (conditions ET matériels) ; le fuzz protocole le vérifie.
- Jetons (chef) : ne jamais `cat` un gros doc ni deux docs ensemble ; `docs/AGENT_API.md` se cherche par `grep -i` ; un agent = 20 cartes au plus (son contexte est relu à chaque appel).

## 6. Fin de session

Une case finie = code poussé, case cochée, ligne ajoutée au journal, `CARD_FIDELITY.md` mis à jour pour les
cartes concernées. Termine par un petit résumé en français : fait / pas fait / reste à faire.

## 7. Astuces apprises (session 2026-12-16)

- Sans Gradle (cloud ou Windows) : `tools/local-test.sh --select-class <classe>` (en-tête du script : apt JDK 25 + junit5, ou sous Windows
  rien à régler : jars de `~/.m2` trouvés seuls ; ~10 s ; `--scan-classpath` = tout, ~25 min, en arrière-plan).
  Gson récent téléchargé seul dans `~/.m2` (celui de Gradle, 2.10, ne compile pas `RarityDataTest`). Outil worklist sans Gradle :
  compiler `tools/src` avec javac puis `java com.ygocraft.tools.ScriptWorklist --set XXX --scaffold`. Supprimer le bloc de commentaires du squelette.
- Les noms de cartes se vérifient dans `docs/worklists/<set>.md` (identifiant + texte) ; les cartes déjà scriptées se trouvent en
  cherchant l'identifiant `123L` dans `engine/src/main/java/com/ygocraft/cards`.
- Tests : `d.settle()` répond tout seul aux questions (min de cartes, 1er choix) et refuse les déclencheurs optionnels ; pour un
  déclencheur optionnel ou une question à vraie réponse, utiliser `PgdBatchDTest.fire(d, carte, clé)` puis `d.passAll()`,
  `LodBatchBTest.question(d)` / `PgdBatchATest.option(d, clé)`.
- Les monstres sont détruits à la fin de `damageCalculation()` AVANT que les déclencheurs soient relevés : un déclencheur « après le
  calcul » ne voit plus le Terrain du combat. Retenir ce qu'il faut (compteur posé à la déclaration d'attaque) ou lire les compteurs.
- Une nouvelle instance de carte (nouvelle incarnation) naît à chaque changement de zone : comparer des `CardInstance` mémorisées
  avant/après un déplacement ne marche pas ; relire `state().card(uid)` ou comparer les noms.
- Un effet « Activate 1 of these effects » sur un DÉCLENCHEUR : une définition par option, clés `groupe#nom` (le moteur retire les autres).

- Cloud : `export PATH=/usr/lib/jvm/java-25-openjdk-amd64/bin:$PATH` avant `tools/local-test.sh` (le JDK par défaut est le 21). `YGO_OUT=<autre dossier>` permet un test ciblé pendant que la suite complète tourne.

## 8. Fusion de branches et tests 

- Windows : ni `gradlew` ni Python. Suite complète = `tools/local-test.sh --parallel` (~6 min sur 4 cœurs, en arrière-plan ; une JVM par classe,
  journaux et `failed.txt` dans `build/local-test` ; ne pas relancer le script pendant ce temps : il vide ce dossier).
- `gh workflow run build.yml --ref <branche> -R stephanethorr/Yu-Gi-Oh-minecraft-mod` fonctionne.
- Fusion de deux extensions : garder les DEUX lignes (`RealDuel`, `BuiltinCardScripts`, `SealedBoosters`, `LobDataAndBotTest`,
  `RestrictionKind`, langues, banlist) ; chercher une règle ajoutée deux fois sous le même nom (`UNAFFECTED_BY_TRAPS`).
- Un produit spécial n'a presque pas de câblage : `SetImporter --special …`, une ligne dans `SealedBoosters.BUNDLED`,
  les scripts dans `cards/special` (`SpecialSetsTest` vérifie le reste). Une réimpression garde exactement le même texte.
  Gros booster de réimpression : `--special 9 --price 100` et 8 communes + 1 rare ou mieux (l'importeur met 80 par défaut).
- Fuzz ciblé d'un lot (~5 s) : `FocusFuzzTest.run(60, graine, decks)` avec les noms du lot (modèle : `SpecialBatchKTest`) ; trouve les `threatensMonsters` oubliés.
- Script qui réunit `monsters()` et `spellTraps()` pour COMPTER : `.distinct()` (un Piège-Monstre est dans les deux ; `spellTraps()` contient déjà la Zone Terrain).
- Un Toon adverse se reconnaît à sa capacité `TOON` ; `NEGATE_SPELLS` marche aussi porté par un monstre (Silent Swordsman LV7).
- Une Fusion sans `materials` dans `cards/<set>.json`, ou qui cite l'identifiant d'une autre illustration, est impossible à Invoquer (`FidGapsGTest` le signale).
- `markUsedThisTurn` est oublié quand la carte change de zone ; « plus tard ce tour » = `markUsedOncePerDuel` avec le numéro du tour.
- Un script ne peut pas `select()` après avoir modifié le duel (même après `then()`) : choisir avant, parmi les cartes à venir.
- Long fuzz : `-Dygocraft.fuzz.soi=30 -Dygocraft.fuzz.skip=0`, puis 30, 60… dans plusieurs JVM.
- Avant d'écrire les scripts d'une extension : lancer `FidGapsGTest` sur les données importées (matériels de Fusion absents ou d'une autre illustration).
- `RealDuel.advanceTo(tour, DRAW)` n'aboutit jamais (pas de fenêtre) : viser MAIN1. `ctx.sendToDeckBottom` crée une nouvelle instance : comparer le nom.
- Test qui relit une carte déplacée : `state().card(uid)` vaut null pour un Jeton détruit.
- Fusion de lots parallèles : les conflits (SealedBoosters, `registerAll`, langues, CARD_FIDELITY) se résolvent en GARDANT les deux côtés (virgule entre les clés JSON, `}, {` entre deux decks) ; SealedBoosters rangé par date. Après une fusion, `git merge origin/main`, jamais `git rebase` (il rejoue et aplatit les commits de fusion).
- Texte de carte : il a souvent plusieurs lignes (`text.en` avec retours) ; une liste d'une ligne par carte doit les aplatir (`new-cards.py` le fait).
- La défausse de limite de main attend la fin des déclencheurs d'End Phase (`discardNow`). Un coût à nombre libre + cibles « autant que » : `costValue` est transmis au ciblage après coût.
- `git push -f` est refusé : ne jamais réutiliser une branche distante d'une session passée.
- **Surveiller la durée de la CI** : après un push sur `main`, comparer avec les runs précédents
  (`gh run list --branch main -w Build -L 5`). Si elle dépasse d'environ 50 % la dernière verte, le dire à l'utilisateur,
  trouver l'étape lente (`gh api repos/<dépôt>/actions/runs/<id>/jobs`, journal disponible seulement à la fin du job) et
  corriger la cause (fuzz trop gros, test qui boucle, tests non parallèles) dans la même session. Ne jamais annoncer une
  durée sans avoir lu celle du dernier run.
- **Le mod se compile en local** : `tools/mod-compile.sh` (1 à 3 min, hôtes Mojang et Fabric autorisés). Obligatoire dès que
  `mod/` change et avant chaque push sur `main` ; après une fusion, des variables en double dans `DuelScreen` sont fréquentes.

