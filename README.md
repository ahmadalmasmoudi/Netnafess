# Netnafess - réseau de survie civile

> *« Netnafess » : « nous respirons ».* Une application répartie en Java qui aide les civils sous les bombardements à dire **« je suis vivant »**, alerte les secours quand quelqu'un ne répond plus et permet aux familles de **retrouver leurs proches**.

Mini-projet *Développement d'applications réparties* (LSI 3, Faculté des Sciences de Sfax, 2026-2027). 
* Réalisé par: Ahmed Masmoudi
* Groupe TP: 2TP1

---

## Le problème

Pendant les bombardements, trois choses manquent :

1. **Les familles** ne savent pas si leurs proches sont en vie.
2. **Les secouristes** ne savent pas qui chercher en premier, ni où.
3. **Les civils** ne reçoivent pas à temps les informations vitales (frappe, évacuation, abri plein).

Netnafess répond à ces trois besoins en combinant **six technologies réparties**, chacune utilisée pour ce qu'elle fait de mieux.

## Fonctionnalités

| Pour qui | Ce que l'application fait |
|---|---|
| **Civil** (à Gaza) | Signal automatique « je suis vivant » ; alertes de sa zone ; question « Êtes-vous en sécurité ? » après une frappe ; bouton **SOS « Je suis coincé(e) »** ; demandes d'aide en un clic (eau, nourriture, médicaments, abri) ; **mode économie de batterie** |
| **Famille** (hors de Gaza) | Recherche d'un proche ; **suivi en direct** de son statut ; discussion chiffrée avec le secouriste (texte + photo) ; notification **« retrouvé(e) »** |
| **Secouriste** | Urgences **triées par priorité** ; fiche de la victime ; **faire sonner le téléphone** de la victime pour la localiser sous les décombres ; « retrouvé(e) » |
| **Centre de coordination** | Publication des alertes par zone ; **carte des signaux** en direct ; lits et poches de sang des hôpitaux ; réservation d'un lit |

### Les 3 statuts de surveillance

| Statut | Signal UDP | Réponse humaine | Couleur | Priorité |
|---|---|---|---|---|
| Vivant (confirmé) | oui | oui | 🟢 vert | aucune |
| Téléphone actif, ne répond pas | oui | non | 🔴 rouge | **9 (maximale)** |
| Sans signal | non | non | ⚫ noir | **7 (haute)** |

**Pourquoi « ne répond pas » passe avant « sans signal » ?** Le danger est **certain** (le téléphone marche mais la personne ne réagit pas : blessée, coincée ou inconsciente) et la **position est transmise en direct**, donc les secours savent où creuser. « Sans signal » est souvent dû à une batterie vide ou à une coupure réseau ; c'est grave mais plus incertain. Le statut **Retrouvé** (🔵) clôt le sauvetage.

## Architecture

```mermaid
flowchart LR
    subgraph clients["Clients Swing"]
        C["Civil / Famille"]
        S["Secouriste"]
        K["Coordination"]
    end
    subgraph serveur["Serveur central Java"]
        R["Registre RMI"]
        U["Récepteur UDP"]
        D["Détection de détresse"]
        T["Chat TCP + SSL"]
    end
    B[("Broker ActiveMQ")]
    H["Hôpitaux CORBA (Python)"]
    N["orbd : nommage CORBA"]

    C -->|"UDP : je suis vivant"| U
    C -->|"RMI : enregistrer, Je vais bien, rechercher"| R
    S -->|"RMI : prise en charge, retrouvé"| R
    K -->|"RMI : carte"| R
    C <-->|"TCP+SSL : chat, sonnerie"| T
    S <-->|"TCP+SSL"| T
    K -->|"JMS Topic : alertes par zone"| B
    B -->|"alertes (abonnement durable)"| C
    B -->|"FRAPPE (sélecteur)"| D
    D -->|"JMS Queue : urgences + priorité"| B
    C -->|"JMS Queue : SOS"| B
    B -->|"urgences"| S
    R -->|"JMS Topic : nouvelles des familles"| B
    K -->|"CORBA IIOP"| H
    H -.->|"enregistrement"| N
    K -.->|"lookup"| N
```

## Technologies et justification

| Technologie | Rôle dans Netnafess | Pourquoi celle-ci |
|---|---|---|
| **UDP** | Signal « je suis vivant » toutes les 10 s (60 s si batterie < 20 %) | Milliers de petits messages sur un réseau en ruine ; perdre un signal n'est pas grave, le suivant arrive. TCP serait trop lourd. |
| **TCP + SSL** | Chat famille ↔ secouriste (texte + photo), commande « faire sonner » | Une conversation et une photo ne tolèrent aucune perte ; SSL empêche de lire ou de falsifier la position des victimes. |
| **RMI** | Registre des survivants : enregistrer, rechercher, « Je vais bien », prise en charge, retrouvé | Actions métier qui demandent une réponse immédiate ; appel distant aussi simple qu'un appel local. |
| **JMS** (ActiveMQ) | Topic d'alertes par zone (abonnés **durables**, expiration) ; Queue des urgences (**un seul secouriste** par demande, **priorités**) ; Topic des familles (**sélecteurs**) | Diffusion à tous, asynchrone, même aux téléphones éteints au moment de l'envoi ; répartition des urgences. |
| **JNDI** | Lookup de la ConnectionFactory, des Topics/Queues (`jndi.properties`) et du registre RMI | Aucune adresse dans le code ; ajouter une zone = ajouter une ligne de configuration. |
| **CORBA** | Hôpitaux (lits, poches de sang) : serveur **Python** (omniORBpy), client Java | Les hôpitaux ont leurs propres systèmes dans d'autres langages : on les fait communiquer sans les réécrire (IDL + IIOP). |

## Structure du projet

```
netnafess/
├── pom.xml                      # Maven : ActiveMQ client, FlatLaf, Java 8
├── idl/Hopital.idl              # contrat CORBA commun Java / Python
├── python-hopital/serveur_hopital.py
├── scripts/                     # scripts .bat de lancement (Windows)
└── src/main/
    ├── resources/
    │   ├── netnafess.properties # ports, délais, SSL... (aucune valeur en dur)
    │   └── jndi.properties      # annuaire JMS
    └── java/com/netnafess/
        ├── commun/              # config, modèles, interface RMI, JMS, TCP/SSL, composants UI
        ├── serveur/             # rmi, udp, jms, surveillance, tcp + ServeurCentral
        ├── civil/               # application du civil / de la famille
        ├── secours/             # application du secouriste
        ├── coordination/        # centre de coordination + client CORBA
        └── corba/hopital/       # stubs générés par idlj
```


## Lancement (dans cet ordre)

| # | Composant | Commande |
|---|---|---|
| 0 | Broker ActiveMQ | `scripts\0-activemq.bat` |
| 1 | Service de nommage CORBA | `scripts\1-annuaire-corba.bat` |
| 2 | Hôpitaux (Python) | `scripts\2-hopital-python.bat` (dans Anaconda Prompt, env. activé) |
| 3 | Serveur central | `scripts\3-serveur.bat` ou *Run* `ServeurCentral` |
| 4 | Civil(s) / famille | `scripts\4-civil.bat` (une fenêtre par personne) |
| 5 | Secouriste | `scripts\5-secouriste.bat` |
| 6 | Coordination | `scripts\6-coordination.bat` |

Console web ActiveMQ : <http://localhost:8161/admin> (admin / admin).

## Scénario de démonstration

1. **Amal** s'enregistre à Rafah ; son téléphone envoie ses signaux.
2. Son frère **Omar**, au Caire (zone « Hors de Gaza »), la cherche et la **suit**.
3. Le coordinateur publie une **frappe** sur Rafah.
4. Amal voit « Êtes-vous en sécurité ? »… et **ne répond pas**.
5. Son statut passe au **rouge** ; l'urgence (priorité 9) arrive chez le secouriste **Karim** ; Omar est prévenu.
6. Karim **prend en charge** ; Omar lui écrit et envoie une **photo**.
7. Karim **fait sonner** le téléphone d'Amal pour la localiser, puis la marque **retrouvée** : Omar reçoit la bonne nouvelle.
8. Le coordinateur **réserve un lit** à Al-Shifa (Java → Python par CORBA) ; Omar sait où est sa sœur.


## Captures d'écran

| Civil | Secouriste | Coordination |
|---|---|---|
| ![civil](docs/captures/civil.png) | ![secouriste](docs/captures/secouriste.png) | ![coordination](docs/captures/coordination.png) |


## Qualité et bonnes pratiques

- Packages par rôle (`commun`, `serveur`, `civil`, `secours`, `coordination`) ; interface `Notificateur` qui découple le registre de JMS.
- Threads : `ExecutorService` (chat), `ScheduledExecutorService` (surveillance), thread UDP dédié, `SwingWorker` pour ne jamais figer l'interface.
- Synchronisation : `ConcurrentHashMap`, blocs `synchronized(civil)`, écritures synchronisées dans les flux TCP, `volatile`.
- Mode dégradé : sans ActiveMQ, le serveur continue (RMI, UDP, chat) ; le SOS passe directement par le broker même si le serveur central tombe.
- Sécurité : chat chiffré SSL/TLS ; le serveur refuse un message dont l'expéditeur ne correspond pas à la connexion.

## Limites et pistes d'amélioration

- Les données sont en mémoire (un redémarrage du serveur vide le registre) → base de données.
- Les positions GPS sont simulées → vraie application mobile.
- Mot de passe SSL de démonstration dans la configuration → coffre à secrets.


