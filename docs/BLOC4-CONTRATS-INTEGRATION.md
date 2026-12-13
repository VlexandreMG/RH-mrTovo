# Bloc 4 — contrats d’intégration et règles de calcul

L’application Achats expose actuellement uniquement l’interface du Bloc 4. Les autres rôles sont conservés pour les tâches de validation; aucun rôle ou système de permission parallèle n’est ajouté.

## Entrée Bloc 3 → Bloc 4 : pro-forma fiable

Le modèle Pro-forma n’existe pas dans le Bloc 3 présent dans ce dépôt. Bloc 4 ne prend donc plus un pro-forma commercial dans le corps d’une requête et n’accepte aucun booléen `validee` transmis par un utilisateur.

- Port applicatif : `ProformaValideePort` (`listerValidees`, `chargerValidee`). Le Bloc 3 devra fournir un adaptateur qui ne retourne qu’un pro-forma effectivement validé par son workflow.
- Sélection : `GET /api/bloc4/proformas-validees`.
- Création : `POST /api/bloc4/bons-commande` avec uniquement `{"proformaRef":"PF-…"}`. Le BC copie fournisseur, DA, lignes, prix, quantités, date, délai, taux de TVA et conditions depuis le port.
- En profils autres que `dev`, l’adaptateur par défaut répond `503 PROFORMA_NON_CONNECTE` tant que le Bloc 3 n’est pas raccordé; il ne fabrique aucune donnée.
- Fixtures fixes et isolées : `DevProformaValideeAdapter`, activé seulement avec `SPRING_PROFILES_ACTIVE=dev`. Elles ne peuvent pas être modifiées dans l’écran ni remplacées par les champs d’une requête.

## Montants

- `montantHT = somme(quantité × prix unitaire)`.
- `montantTVA = montantHT × tauxTVA / 100`, arrondi à deux décimales; `totalInitial = HT + TVA`.
- L’ancien champ absolu `taxes` reste lu pour les BC historiques lorsque `tauxTva` est absent; les nouveaux pro-formas utilisent un taux.
- Le montant des surplus acceptés est calculé séparément. `totalAPayer = totalInitial + surplus acceptés TTC`. Le total initial du BC ne change pas.
- Chaque ligne d’événement Bloc 5 comprend `quantite`, `prixUnitaire`, `delaiPaiementJours`, `montantHT`, `tauxTva`, `montantTva`, `montantTTC`, `bcId`, `numeroBc`, `brId` et `typeLigne= SURPLUS_ACCEPTE`. Bloc 5 reste responsable des factures et paiements.

## Validation, budget et versions

- `bloc4.budget.confirmation-requise` (variable d’environnement `BLOC4_BUDGET_CONFIRMATION_REQUISE`) vaut `true` par défaut. La Finance confirme ou refuse le budget sur chaque BC avant son émission; à `false`, l’étape de confirmation est omise.
- Aucun rôle de validation finale du BC n’étant défini dans la spécification, le choix explicite du MVP est que le rôle Achats existant (`RH`) émet le BC après confirmation Finance. La Direction ne valide pas le BC; elle décide seulement des surplus.
- Après émission, aucun champ du BC ne peut être modifié directement. RH propose un avenant complet et motivé (`POST /bons-commande/{id}/avenants`); Finance valide le budget de cette nouvelle version ou la refuse avec motif (`POST /avenants/{id}/decision-budget`). Les quantités ne peuvent pas être réduites sous les quantités déjà acceptées. Les snapshots, auteurs, dates, versions et décisions restent consultables.
- Le numéro BC est séquentiel, généré depuis la séquence PostgreSQL alignée sur les identifiants historiques. Les numéros déjà attribués ne sont pas réécrits.

## Traçabilité et autorisations

Les auteurs viennent du principal authentifié. Le réceptionnaire est le compte connecté; il n’est pas fourni par le client. Création, validation BR, annulation BC (motif obligatoire), clôture BC, approbation et décisions d’avenant/surplus enregistrent auteur et date.

| Action | Rôle existant |
|---|---|
| Créer/émettre/annuler un BC, créer/valider un BR, proposer un avenant | `RH` (mappé au service Achats dans ce MVP) |
| Confirmer/refuser un budget BC ou un avenant | `FINANCE` |
| Accepter/refuser un surplus | `DIRECTION` |
| Consulter le suivi BC | `RH`, `FINANCE`, `DIRECTION` |

Les rôles ci-dessus ont accès à l’application dédiée Achats, pas aux écrans de gestion RH. Les routes d’écrans RH/employés/recrutement ne sont pas exposées par ce build; le système d’authentification et les rôles existants demeurent.

## Sortie Bloc 4 → Blocs 2 et 5

À la validation d’un BR, des événements sont ajoutés à `b4_evenement_outbox` dans la transaction du BR et du recalcul du BC. `GET /api/bloc4/evenements-integration` ne retourne que les événements `A_TRANSMETTRE`.

- `STOCK_ENTREE` (Bloc 2) : lignes `BC` acceptées et `SURPLUS_ACCEPTE`, avec référence produit/ligne BC/BR.
- `FOURNISSEUR_RETOUR` (Bloc 2) : refus ordinaires et surplus refusés, avec quantités, observations ou motif.
- `BLOC5_SURPLUS_ACCEPTE` : ligne financière distincte par surplus accepté, incluant montants et échéance.

Exemple de ligne stock : `{"produitRef":"ART-10","ligneBCId":1,"brLigneId":4,"typeLigne":"BC","quantite":55}`.

Les événements ne signifient pas que le consommateur a effectivement inscrit le stock ou créé une facture. Les consommateurs traitent de manière idempotente `(type, referenceType, referenceId)`, puis acquittent l’événement via `POST /api/bloc4/evenements-integration/{id}/acquitter`. Le statut de paiement n’est jamais stocké par le Bloc 4.

## Quantités

Le BR porte `reçue = acceptée ordinaire + refusée + surplus`. Le surplus est la partie excédant le reliquat après exclusion des quantités refusées. Le reliquat est `quantité commandée − cumul des acceptées ordinaires validées`; le surplus accepté n’y est jamais compté. Le refus d’articles exige une observation; chaque surplus exige son prix et délai avant décision. Aucun BR contenant un surplus non décidé ne peut être validé.
