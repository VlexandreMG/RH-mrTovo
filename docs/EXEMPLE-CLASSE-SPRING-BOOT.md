# Exemple d'une classe Spring Boot : `Fournisseur`

L'exemple est tiré du processus d'achat, bloc 3. D'après la règle CF-04, on ne consulte que des fournisseurs **référencés et actifs** : il faut donc une classe pour les représenter.

1. [La classe complète](#1-la-classe-complète)
2. [L'explication, ligne par ligne](#2-lexplication-ligne-par-ligne)
3. [Les autres classes autour](#3-les-autres-classes-autour)
4. [Essayer](#4-essayer)
5. [Les erreurs fréquentes](#5-les-erreurs-fréquentes)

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

## 5. Les erreurs fréquentes

| Erreur | Conséquence |
|---|---|
| Oublier `@Entity` | L'application ne démarre pas : « Not a managed type ». |
| Importer `javax.persistence` | Le code ne compile pas : depuis Spring Boot 3, c'est `jakarta.persistence`. |
| Ajouter `@Data` sur une entité liée à d'autres | Peut provoquer une boucle infinie entre deux entités qui se référencent. Préférer `@Getter @Setter`. |
| Renommer un champ en comptant sur `ddl-auto=update` | Hibernate **ajoute** une nouvelle colonne, sans renommer ni supprimer l'ancienne. |
| Ajouter un champ `nullable = false` à une table déjà remplie | La base refuse : les lignes existantes n'ont pas de valeur. Il faut une valeur par défaut. |
| Utiliser `double` pour un prix | Erreurs d'arrondi. Pour de l'argent, utiliser `BigDecimal`. |

La dernière te concernera dès ta prochaine classe, le **pro-forma**, qui contient un prix.
