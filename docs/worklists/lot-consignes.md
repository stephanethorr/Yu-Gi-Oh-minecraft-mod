# Consignes des agents (série DREV → CT07 vague 2)

Tu es un agent d'une série parallèle. Pas de sous-agents. Active le skill `ponytail`.
Lis `CLAUDE.md`, `docs/AGENT_START.md` (§3 bis et §5 surtout), `docs/ARCHITECTURE.md` au besoin, ce fichier, puis ta tranche `docs/worklists/lot-<X>.md`.
Branche `lot/drev-<x>` partie de `origin/lot/base-drev`. Pousse-la souvent (le conteneur peut redémarrer). Jamais `main`, jamais de push forcé.

- Scripts : UNIQUEMENT tes cartes, dans `engine/src/main/java/com/ygocraft/cards/drev/DrevScripts<X>.java` (déjà branché ; une classe d'aide à toi est permise), même pour les cartes des produits spéciaux.
- Primitive manquante : ajout minimal dans le moteur, avec son test. Règle continue : filtrer avec `mayDeclare()`/`declares()` avant `effectsOf()`. Ne change pas une primitive qui marche.
- Fiches des Jetons, matériels Synchro/Fusion non lus par `MaterialRules`, libellés `en_us.json` ET `fr_fr.json` (16 caractères max), boutons client si besoin puis `tools/mod-compile.sh`.
- Tests : `core/src/test/java/com/ygocraft/core/Drev<X>Test.java` (découpe en plusieurs classes si > 40 s). Au moins un test de comportement par carte, CHAQUE phrase du texte vérifiée ; cas limites : chaîne, ciblage, coûts, timing, activation impossible, carte annulée ou partie avant résolution, Jetons, contrôle volé, Duel en Équipe (TdgsKit, RealDuel). Un bug trouvé = un test puis la correction.
- Fuzz de bots sur tes cartes (modèle `SpecialBatchKTest` : `FocusFuzzTest.run(n, graine, decks)`), ~100 parties, et laisse-le dans la suite (~5-10 s).
- Fin : `CardTextAuditTest` vert, puis suite complète `tools/local-test.sh --parallel` seule, en arrière-plan (timeout 7200000), après `export PATH=/usr/lib/jvm/java-25-openjdk-amd64/bin:$PATH` (apt : openjdk-25-jdk-headless junit5), Gson 2.13 de Maven (`/opt/apache-maven-*/lib/gson-2*.jar`). `tools/mod-compile.sh` si `mod/` a changé.
- Ne touche PAS : ROADMAP, ordre_chronologique, banlist, test_decks.json, pending-scripts.txt, les autres tranches.
- Une carte infaisable fidèlement : fais-la limitée avec un commentaire `shortcut:` et dis-le.

Rapport final, COURT (20 lignes max), au chef par send_message : fait, pas fait, raccourcis, fichiers communs modifiés, cartes à essayer à la main (avec une phrase), une idée d'amélioration. Envoie-le même si tu échoues en partie.
