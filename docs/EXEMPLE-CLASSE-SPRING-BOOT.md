# Exemple d'une classe Spring Boot : `Fournisseur`

L'exemple est tiré du processus d'achat, bloc 3. D'après la règle CF-04, on ne consulte que des fournisseurs **référencés et actifs** : il faut donc une classe pour les représenter.

1. [La classe complète](#1-la-classe-complète)
2. [L'explication, ligne par ligne](#2-lexplication-ligne-par-ligne)
3. [Les autres classes autour](#3-les-autres-classes-autour)
4. [Essayer](#4-essayer)
5. [Relier deux classes : l'`idFournisseur` du pro-forma](#5-relier-deux-classes--lidfournisseur-du-pro-forma)
6. [Les erreurs fréquentes](#6-les-erreurs-fréquentes)

---

## 1. La classe complète

Cette classe est une **entité** : elle représente une table de la base. Un objet `Fournisseur` correspond à une ligne, et chaque champ à une colonne.

Fichier : `backend/src/main/java/com/mrtovo/backend/entity/Fournisseur.java`

```java
package com.mrtovo.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "fournisseur")
@Getter
@Setter
@NoArgsConstructor
public class Fournisseur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String nom;

    @Column(length = 150)
    private String email;

    @Column(length = 30)
    private String telephone;

    /** Règle CF-04 : seul un fournisseur actif peut être consulté. */
    @Column(nullable = false)
    private boolean actif = true;
}
```

Au démarrage, Hibernate crée la table tout seul, grâce à `ddl-auto=update` dans `application.properties` :

| Colonne | Type | Obligatoire |
|---|---|---|
| `id` | entier, numéroté par la base | oui |
| `nom` | texte, 150 caractères, unique | oui |
| `email` | texte, 150 caractères | non |
| `telephone` | texte, 30 caractères | non |
| `actif` | vrai ou faux | oui |

---

## 2. L'explication, ligne par ligne

Les lignes qui commencent par `@` sont des **annotations** : des consignes données à Spring, Hibernate ou Lombok.

### Sur la classe

| Ligne | Rôle |
|---|---|
| `@Entity` | « Cette classe est une table. » Sans elle, Hibernate l'ignore. |
| `@Table(name = "fournisseur")` | Donne le nom de la table. |
| `@Getter` `@Setter` | Lombok écrit à ta place `getNom()`, `setNom(...)`, et ainsi de suite. |
| `@NoArgsConstructor` | Lombok écrit le constructeur vide, dont Hibernate a besoin pour créer l'objet. |

### Sur les champs

| Ligne | Rôle |
|---|---|
| `@Id` | Ce champ est la **clé primaire**. |
| `@GeneratedValue(strategy = GenerationType.IDENTITY)` | C'est la base qui choisit le numéro : 1, 2, 3… On ne le remplit jamais soi-même. |
| `@Column(nullable = false)` | Le champ est obligatoire. |
| `unique = true` | Deux fournisseurs ne peuvent pas avoir exactement le même nom. |
| `length = 150` | 150 caractères au maximum. |
| `private boolean actif = true;` | Un nouveau fournisseur est actif par défaut. |

`private` empêche les autres classes de toucher directement au champ : elles passent par `getNom()` et `setNom(...)`.

---

## 3. Les autres classes autour

Une entité seule ne fait rien : elle décrit les données. Quatre autres classes la font vivre, chacune avec **un seul rôle** :

```
Navigateur → Controller → Service → Repository → base de données
             reçoit la    applique   lit et
             requête      les règles écrit
```

La cinquième, la **Request**, transporte les données envoyées par le navigateur.

### Le Repository : lire et écrire en base

`repository/FournisseurRepository.java`

```java
package com.mrtovo.backend.repository;

import com.mrtovo.backend.entity.Fournisseur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FournisseurRepository extends JpaRepository<Fournisseur, Long> {

    List<Fournisseur> findByActifTrueOrderByNomAsc();

    boolean existsByNomIgnoreCase(String nom);
}
```

Il n'y a aucun SQL à écrire : `JpaRepository` fournit déjà `save`, `findById`, `findAll` et `deleteById`. Pour le reste, Spring **lit le nom de la méthode** : `findBy` + `ActifTrue` + `OrderByNomAsc` veut dire « trouve ceux qui sont actifs, triés par nom ».

### La Request : ce que le navigateur envoie

`dto/FournisseurRequest.java`

```java
package com.mrtovo.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FournisseurRequest(
        @NotBlank @Size(max = 150) String nom,
        @Email @Size(max = 150) String email,
        @Size(max = 30) String telephone) {
}
```

Elle ne contient ni `id` ni `actif` : l'utilisateur n'a pas à les choisir. `@NotBlank` refuse un nom vide.

### Le Service : les règles métier

`service/FournisseurService.java`

```java
package com.mrtovo.backend.service;

import com.mrtovo.backend.dto.FournisseurRequest;
import com.mrtovo.backend.entity.Fournisseur;
import com.mrtovo.backend.exception.ApiException;
import com.mrtovo.backend.repository.FournisseurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class FournisseurService {

    private final FournisseurRepository repository;

    @Transactional(readOnly = true)
    public List<Fournisseur> listerActifs() {
        return repository.findByActifTrueOrderByNomAsc();
    }

    public Fournisseur creer(FournisseurRequest requete) {
        String nom = requete.nom().trim();
        if (repository.existsByNomIgnoreCase(nom)) {
            throw ApiException.conflit("FOURNISSEUR_EXISTANT", "Le fournisseur « " + nom + " » existe déjà.");
        }
        Fournisseur fournisseur = new Fournisseur();
        fournisseur.setNom(nom);
        fournisseur.setEmail(requete.email());
        fournisseur.setTelephone(requete.telephone());
        return repository.save(fournisseur);
    }
}
```

- `@Service` : Spring crée l'objet et le donne à qui en a besoin.
- `@RequiredArgsConstructor` : Lombok écrit le constructeur qui reçoit le repository. C'est l'**injection de dépendances** : on ne fait jamais `new FournisseurRepository()`.
- `@Transactional` : si une erreur survient au milieu, tout est annulé.

### Le Controller : les adresses de l'API

`controller/FournisseurController.java`

```java
package com.mrtovo.backend.controller;

import com.mrtovo.backend.dto.FournisseurRequest;
import com.mrtovo.backend.entity.Fournisseur;
import com.mrtovo.backend.service.FournisseurService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/achats/fournisseurs")
@RequiredArgsConstructor
public class FournisseurController {

    private final FournisseurService service;

    @GetMapping
    public List<Fournisseur> lister() {
        return service.listerActifs();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Fournisseur creer(@Valid @RequestBody FournisseurRequest requete) {
        return service.creer(requete);
    }
}
```

- `@RequestMapping` donne le début de l'adresse. `@GetMapping` sert à lire, `@PostMapping` à créer.
- `@RequestBody` transforme le JSON reçu en objet Java, et `@Valid` vérifie les règles de la Request.

Le controller ne contient **aucune règle métier** : il passe le travail au service.

---

## 4. Essayer

Après avoir créé les cinq fichiers et redémarré le backend :

```bash
# Créer un fournisseur
curl -u rh@rh.com:rh123 -H 'Content-Type: application/json' \
  -d '{"nom":"Bureau Plus","email":"contact@bureauplus.mg"}' \
  http://localhost:8080/api/achats/fournisseurs

# Lister les fournisseurs actifs
curl -u rh@rh.com:rh123 http://localhost:8080/api/achats/fournisseurs
```

| Situation | Réponse |
|---|---|
| Création réussie | 201, avec le fournisseur et son `id` |
| Nom vide | 400, « ne doit pas être vide » |
| Nom déjà pris, même avec d'autres majuscules | 409, « existe déjà » |
| Sans connexion | 401 |
| Connecté comme salarié (`emp@mail.com`) | 403 |

Pour l'instant, tous les managers, le RH, la Finance et la Direction y ont accès, par la règle générale de `SecurityConfig`. Il faudra la resserrer quand le rôle « service d'achat » existera.

---

## 5. Relier deux classes : l'`idFournisseur` du pro-forma

Chaque pro-forma vient d'**un** fournisseur, et un fournisseur peut envoyer **plusieurs** pro-formas :

```
fournisseur                     proforma
┌────┬─────────────┐            ┌────┬────────────────┬─────────┐
│ id │ nom         │            │ id │ id_fournisseur │ prix    │
├────┼─────────────┤            ├────┼────────────────┼─────────┤
│ 1  │ Bureau Plus │ ◄────┬──── │ 1  │ 1              │ 950 000 │
│ 2  │ Info Mada   │ ◄──┐ └──── │ 2  │ 1              │ 980 000 │
└────┴─────────────┘    └────── │ 3  │ 2              │ 900 000 │
                                └────┴────────────────┴─────────┘
```

Deux numéros différents apparaissent dans `proforma` :

| | `id` | `id_fournisseur` |
|---|---|---|
| Que désigne-t-il ? | le pro-forma **lui-même** | le fournisseur **qui l'a envoyé** |
| Son nom | clé **primaire** | clé **étrangère** |
| Qui le choisit ? | la base, toute seule | celui qui crée le pro-forma |
| Peut-il se répéter ? | non | oui |

### L'id du pro-forma

Rien de nouveau, c'est le même que dans `Fournisseur` :

```java
@Id
@GeneratedValue(strategy = GenerationType.IDENTITY)
private Long id;
```

### L'id du fournisseur

On pense d'abord à écrire :

```java
private int idFournisseur;   // à éviter
```

Pour Hibernate, c'est un nombre comme un autre. On pourrait y mettre 99 alors que le fournisseur 99 n'existe pas, et la base l'accepterait. La bonne version déclare un **objet** `Fournisseur` :

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "id_fournisseur", nullable = false)
private Fournisseur fournisseur;
```

La colonne en base s'appelle toujours `id_fournisseur` et contient toujours un numéro. Mais en Java, on manipule directement le fournisseur.

| Morceau | Rôle |
|---|---|
| `@ManyToOne` | **Plusieurs** (*Many*) pro-formas pour **un** (*One*) fournisseur. Se lit depuis la classe où on l'écrit. |
| `fetch = FetchType.LAZY` | Ne charge le fournisseur que si on s'en sert. |
| `optional = false` et `nullable = false` | Un pro-forma a toujours un fournisseur. |
| `@JoinColumn(name = "id_fournisseur")` | Le nom de la colonne en base. |
| `private Fournisseur fournisseur` | Le type est la **classe**, pas `int` ni `Long`. |

Pour retrouver le numéro ou le nom :

```java
proforma.getFournisseur().getId();    // 1
proforma.getFournisseur().getNom();   // "Bureau Plus"
```

### La classe `Proforma` complète

```java
package com.mrtovo.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "proforma")
@Getter
@Setter
@NoArgsConstructor
public class Proforma {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_fournisseur", nullable = false)
    private Fournisseur fournisseur;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal prix;

    @Column(name = "date_livraison", nullable = false)
    private LocalDate dateLivraison;

    @Column(name = "date_validite", nullable = false)
    private LocalDate dateValidite;

    /** En jours. */
    @Column(name = "delai_paiement", nullable = false)
    private int delaiPaiement;
}
```

Le prix est en `BigDecimal` et **sans** `unique = true` : deux fournisseurs ont le droit de proposer le même prix.

### Créer un pro-forma

Le navigateur envoie seulement le **numéro** du fournisseur, dans la Request :

```java
public record ProformaRequest(
        @NotNull Long idFournisseur,
        @NotNull @Positive BigDecimal prix,
        @NotNull LocalDate dateLivraison,
        @NotNull LocalDate dateValidite,
        @PositiveOrZero int delaiPaiement) {
}
```

Le service transforme ce numéro en vrai fournisseur :

```java
@Service
@RequiredArgsConstructor
@Transactional
public class ProformaService {

    private final ProformaRepository proformaRepository;
    private final FournisseurRepository fournisseurRepository;

    public ProformaDto creer(ProformaRequest requete) {
        // 1. Le numéro reçu devient un vrai fournisseur, ou une erreur 404.
        Fournisseur fournisseur = fournisseurRepository.findById(requete.idFournisseur())
                .orElseThrow(() -> ApiException.notFound("Fournisseur introuvable : " + requete.idFournisseur()));

        // 2. On donne l'objet au pro-forma, pas le numéro.
        Proforma proforma = new Proforma();
        proforma.setFournisseur(fournisseur);
        proforma.setPrix(requete.prix());
        proforma.setDateLivraison(requete.dateLivraison());
        proforma.setDateValidite(requete.dateValidite());
        proforma.setDelaiPaiement(requete.delaiPaiement());
        proformaRepository.save(proforma);

        // 3. On répond avec le numéro et le nom du fournisseur.
        return new ProformaDto(proforma.getId(), fournisseur.getId(), fournisseur.getNom(), proforma.getPrix(),
                proforma.getDateLivraison(), proforma.getDateValidite(), proforma.getDelaiPaiement());
    }
}
```

L'étape 1 est la plus importante : si le fournisseur n'existe pas, on répond par une erreur claire au lieu d'enregistrer un pro-forma faux.

La réponse passe par un DTO, qui choisit ce qu'on montre :

```java
public record ProformaDto(
        Long id,
        Long idFournisseur,
        String nomFournisseur,
        BigDecimal prix,
        LocalDate dateLivraison,
        LocalDate dateValidite,
        int delaiPaiement) {
}
```

Renvoyer directement un `Proforma` provoquerait une erreur 500 : à cause de `LAZY`, son fournisseur n'est pas encore chargé au moment de fabriquer le JSON.

Le repository permet aussi de chercher à travers la relation : `FournisseurId` veut dire « l'id du fournisseur ».

```java
public interface ProformaRepository extends JpaRepository<Proforma, Long> {

    /** Tous les pro-formas d'un fournisseur. */
    List<Proforma> findByFournisseurId(Long idFournisseur);
}
```

`ProformaService` a aussi besoin d'un `FournisseurRepository`, celui de la partie 3. Sa méthode `findByActifTrue…` exige le champ `actif` dans `Fournisseur` : sans ce champ, l'application ne démarre pas.

### Ce que la base garantit maintenant

| Situation | Résultat |
|---|---|
| Pro-forma pour un fournisseur existant | enregistré |
| Pro-forma pour un fournisseur inconnu | refusé, 404 |
| Pro-forma sans fournisseur | refusé, 400 |
| Supprimer un fournisseur qui a des pro-formas | refusé par la base |

### Si la table `proforma` existe déjà

`ddl-auto=update` ajoute des colonnes, mais ne corrige pas celles qui existent. Si tu as déjà lancé le backend avec une première version de la classe (prix en `double`, `unique = true`…), la table garde ses anciens défauts. Tant qu'elle est vide, le plus simple est de la supprimer : elle sera recréée correctement au prochain démarrage.

```bash
docker exec postgres-16 psql -U mrtovo -d rh_db -c "DROP TABLE mrtovo.proforma;"
```

---

## 6. Les erreurs fréquentes

| Erreur | Conséquence |
|---|---|
| Oublier `@Entity` | L'application ne démarre pas : « Not a managed type ». |
| Importer `javax.persistence` | Le code ne compile pas : depuis Spring Boot 3, c'est `jakarta.persistence`. |
| Ajouter `@Data` sur une entité liée à d'autres | Peut provoquer une boucle infinie entre deux entités qui se référencent. Préférer `@Getter @Setter`. |
| Renommer un champ en comptant sur `ddl-auto=update` | Hibernate **ajoute** une nouvelle colonne, sans renommer ni supprimer l'ancienne. |
| Ajouter un champ `nullable = false` à une table déjà remplie | La base refuse : les lignes existantes n'ont pas de valeur. Il faut une valeur par défaut. |
| Utiliser `double` pour un prix | Erreurs d'arrondi. Pour de l'argent, utiliser `BigDecimal`. |

| Renvoyer une entité reliée à une autre depuis le controller | Erreur 500. Renvoyer un DTO, comme dans la partie 5. |
