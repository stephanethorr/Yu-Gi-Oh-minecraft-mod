# Consignes communes des lots (2009-03, CRMS → DTP2 vague 2)

Tu es l'agent d'UN lot (ta lettre X). Tes cartes : `docs/worklists/lot-X.md` (id, nom, produit, texte). Personne d'autre ne les fait ;
tu ne fais aucune autre carte. Pas d'autres agents, pas de sous-agents.

- Lis `CLAUDE.md`, `docs/AGENT_START.md` (surtout §3 bis et §5), `docs/ARCHITECTURE.md` ; active le skill `ponytail`.
- Ta branche `lot/<x>` (minuscule) part de `origin/lot/base-crms`. Tu ne pousses QUE ta branche, jamais `main` ni `lot/base-crms`.
- Scripts : TOUTES tes cartes (même celles d'un produit spécial) dans `engine/.../cards/crms/CrmsScripts<X>.java` pour les cartes CRMS,
  `cards/rgbt/RgbtScripts<X>.java` pour les autres (fichiers vides déjà branchés). Une mécanique manquante = une primitive dans
  `EffectContext`/`Filters`/moteur (ajoutée à la fin du fichier commun, pour limiter les conflits). Conditions Synchro spéciales : `MaterialRules`.
  Réutilise les aides des extensions précédentes (`grep` avant d'écrire).
- Tests (dans `core/src/test/.../<Set><X>Test.java`, ex. `CrmsATest`) : au moins un test de comportement par carte, plusieurs dès
  qu'il y a des cas limites (ordre de chaîne, ciblage, coûts, timing, activation impossible, carte annulée ou partie avant la
  résolution, Jetons, contrôle volé, Duel en Équipe). CHAQUE phrase du texte est vérifiée par un test. Chaque bug trouvé = un test
  qui le reproduit, puis la correction. Fuzz de bots sur tes cartes (au moins 200 parties au total, modèle `SpecialBatchKTest`),
  plus un fuzz de toutes les cartes ; lance aussi `CardTextAuditTest` et `EffectLabelsTest`.
- Libellés fr ET en, Jetons (données + fiche client), boutons client si une façon de jouer est nouvelle.
- Avant de rendre : suite complète `PATH=/usr/lib/jvm/java-25-openjdk-amd64/bin:$PATH tools/local-test.sh --parallel`
  (apt `openjdk-25-jdk-headless junit5`), SEULE, en arrière-plan, timeout 7200000. Une classe en échec qui vient d'un autre lot
  (cartes dans `pending-scripts.txt`) est tolérée. Puis pousse ta branche.
- Ne touche pas à : ROADMAP, `ordre_chronologique.md`, banlist, `test_decks.json`, `pending-scripts.txt`, les autres `lot-*.md`.
- Ne laisse aucune carte à moitié : si une est vraiment infaisable, dis-le, ne la script pas à peu près.

Rends (message final ET fichier `docs/worklists/retour-X.md` poussé sur ta branche, court) : fait ; pas fait ; raccourcis pris ;
fichiers communs modifiés ; cartes à essayer à la main (une phrase en français chacune) ; une idée d'amélioration pour la session suivante.
