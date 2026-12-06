# QuizArena — quiz multijoueur sur les systèmes répartis

Mini-projet **Développement d'applications réparties** — LSI 3, Faculté des Sciences de Sfax, 2026-2027
Binôme : _Nom1 Prénom1_ et _Nom2 Prénom2_ — Enseignantes : Amal ABID, Zeineb DAOUD

Des joueurs, sur une ou plusieurs machines, rejoignent une partie, reçoivent les questions en direct, répondent le plus vite possible (bonus de rapidité, de série, joker 50/50), discutent entre eux et suivent le classement en temps réel.

## Technologies

| Technologie | Rôle dans le jeu | Inspiré de |
|---|---|---|
| **Socket TCP** multi-threads | Le serveur envoie un **objet `Question`** (sérialisable) à chaque joueur ; le joueur répond par une chaîne. Un thread `ClientProcess` par joueur, numéro d'ordre, compteur de réponses synchronisé. Sert aussi au chat | TP2, TP3 |
| **Socket UDP** | Sondes de présence `HB\|pseudo` (client → serveur) et compte à rebours `TICK\|n` (serveur → clients). Un paquet perdu est sans conséquence | TP4 |
| **RMI** | Service distant `IGameService` : `rejoindre`, `demarrerPartie`, `getClassement`, `getEtat`, `getJoueursEnLigne` | TP5 |
| **JNDI** | Publication (`rebind`) et recherche (`lookup`) du service via `jndi.properties` | TP5-2 |
| **JMS / ActiveMQ** | Broker embarqué et Topic `quizarena.evenements` : joueur arrivé, question, bonne réponse, fin. Publisher côté serveur, Subscriber (`MessageListener`) côté joueurs | TP7 |
| **SSL/TLS** (option) | Le canal TCP du jeu est chiffré (`SSLServerSocket`, certificat auto-signé généré avec `keytool`) | — |
| **Docker** (option) | `Dockerfile` + `docker-compose.yml` : le serveur se lance avec une commande | — |

Interface graphique : **Swing** (composants personnalisés : boutons de réponse colorés A-D avec correction vert/rouge, compte à rebours circulaire, classement en podium, onglets Événements / Chat).

## Pourquoi ces choix
- **TCP** pour les questions, réponses et le chat : rien ne doit être perdu ni désordonné.
- **UDP** pour le compte à rebours et la présence : message léger, répété chaque seconde.
- **RMI + JNDI** pour la logique de jeu appelée comme une méthode locale, sans coder l'adresse du service en dur.
- **JMS (Topic)** pour diffuser les événements à tous les joueurs sans que le serveur connaisse chaque abonné.

## Architecture

```
                 ┌────────────────────── ServerMain ──────────────────────┐
Joueur (Swing)   │  GameEngine (synchronized : scores, question courante) │
 ├─ RMI/JNDI ───►│  GameServiceImpl  (RMIRegistry 1099, objet 1100)       │
 ├─ TCP/SSL 5000◄►│  TcpGameServer    (1 thread / joueur, objets Question) │
 ├─ UDP 9999 ◄──►│  UdpTickServer    (sondes + compte à rebours)          │
 └─ JMS 61616 ◄──│  EventPublisher → Broker ActiveMQ (Topic)              │
                 └────────────────────────────────────────────────────────┘
```

```
quizarena
├── model    Question (Serializable), Score (Serializable)
├── game     GameEngine, QuestionBank
├── net      TcpGameServer, TcpGameClient, UdpTickServer, UdpClient, SslUtil
├── rmi      IGameService, GameServiceImpl
├── jms      BrokerStarter, EventPublisher, EventSubscriber
├── server   ServerMain
└── client   ClientMain, GameFrame, Theme
```

## Lancement sur une seule machine (IntelliJ IDEA, JDK 11 ou plus)
1. **File > Open** → choisir `pom.xml` (Open as Project). Maven télécharge ActiveMQ 5.19.1.
2. Si un ActiveMQ installé tourne déjà, l'arrêter (le broker embarqué utilise le même port 61616).
3. Lancer `quizarena.server.ServerMain`.
4. Lancer `quizarena.client.ClientMain` pour chaque joueur (*Run > Edit Configurations > Modify options > Allow multiple instances*) et saisir un pseudo différent.
5. Un joueur clique sur **Démarrer la partie**.

## Lancement sur deux machines (ou plus)
Une machine héberge le serveur (ici `192.168.1.13`), les autres lancent des clients. Toutes sont sur le même réseau.

**1. Machine serveur — avec Docker (PowerShell)**
```powershell
cd C:\chemin\vers\QuizArenaFinal
$env:PUBLIC_HOST="192.168.1.13"      # adresse IP de la machine serveur
docker compose up --build
```
`PUBLIC_HOST` est l'adresse que RMI annonce aux clients. Sans Docker : lancer `ServerMain` avec l'option VM `-Dquizarena.hote=192.168.1.13`.

**2. Pare-feu Windows de la machine serveur** — ouvrir les ports 1099, 1100 (RMI), 5000 (TCP), 61616 (JMS) et 9999 (UDP).

**3. Machines clientes — IntelliJ**
*Run > Edit Configurations > ClientMain* : dans **Program arguments**, mettre l'IP du serveur (`192.168.1.13`), cocher *Allow multiple instances*, puis lancer. Le client utilise cette adresse pour le `lookup` JNDI/RMI, la connexion TCP, les paquets UDP et l'abonnement JMS.

**4. Vérifications** : `ping 192.168.1.13` depuis le client ; si la fenêtre « Connexion impossible » apparaît, vérifier l'IP, le pare-feu et que le conteneur tourne.

## Option : sécurité SSL/TLS
- Le canal TCP du jeu (questions, réponses, chat) passe par `SSLServerSocket` / `SSLSocket` (TLS 1.2). Une connexion TCP « en clair » reçoit une alerte TLS, et un client qui ne connaît pas le certificat est rejeté (`SSLHandshakeException`).
- Certificats générés avec `keytool` (mots de passe de démonstration : `quizarena`) :
  ```
  keytool -genkeypair -alias quizarena -keyalg RSA -keysize 2048 -validity 730 -dname "CN=QuizArena" -keystore src/main/resources/serveur.jks -storepass quizarena
  keytool -exportcert -alias quizarena -keystore src/main/resources/serveur.jks -storepass quizarena -file quizarena.cer
  keytool -importcert -noprompt -alias quizarena -file quizarena.cer -keystore src/main/resources/client-truststore.jks -storepass quizarena
  ```
- Limites assumées : certificat auto-signé et mots de passe dans le dépôt (acceptable pour un projet pédagogique). Seul le canal TCP est chiffré : RMI, JMS et UDP restent en clair.

## Fonctionnalités du jeu
- **20 questions** (Sockets, RMI, Objets, CORBA, JNDI, JMS, Threads) : 10 tirées au hasard à chaque partie, **réponses mélangées**.
- **Score** : 100 points + 5 points par seconde restante + 50 points pour le premier à trouver + **bonus de série** (25 points par bonne réponse consécutive déjà réalisée, plafonné à 100).
- **Joker 50/50** (une fois par partie) : retire deux mauvaises réponses ; la question vaut alors 100 points.
- **Fin anticipée** : la question s'arrête dès que tous les joueurs connectés ont répondu.
- **Correction visuelle** : la bonne réponse passe en vert, la vôtre en rouge si elle est fausse.
- **Chat** : message public, **message privé** avec `/w pseudo message`, annonces d'arrivée et de départ, compteur de messages non lus, liste des joueurs en ligne.
- **Podium** final. Pseudo : 1 à 15 caractères (lettres, chiffres, `_` ou `-`), unique.

## Protocole TCP (chaînes échangées)
| Sens | Message | Rôle |
|---|---|---|
| client → serveur | `JOIN\|pseudo`, `ANS\|id\|choix`, `JOKER\|id`, `CHAT\|texte`, `MP\|cible\|texte` | rejoindre, répondre, joker, chat public, message privé |
| serveur → client | objet `Question` | nouvelle question |
| serveur → client | `RESULTAT\|BON\|pts\|serie`, `RESULTAT\|FAUX`, `REVEAL\|idx\|texte`, `JOKER\|i\|j`, `CHAT\|pseudo\|texte`, `MP\|de\|a\|texte`, `SYS\|texte`, `PODIUM\|a:pts,b:pts` | résultats, chat et fin de partie |

## Scénario de démonstration
1. Démarrer le serveur (Docker) puis un client sur chaque machine (alice, bob) : « a rejoint la partie » apparaît dans les événements JMS.
2. alice clique sur **Démarrer la partie** : la question arrive en TCP, le cercle de temps avance grâce à l'UDP.
3. Les deux répondent : la question se termine tout de suite, la bonne réponse passe en vert.
4. Montrer la série de bonnes réponses, le joker 50/50, un message public puis un message privé (`/w bob salut`).
5. Fin de partie : podium. Console serveur : numéros de joueurs et compteur de réponses.



## Répartition du travail
_À compléter : qui a fait quoi (RMI/JNDI/JMS, sockets/chat/interface, Docker/SSL, README/vidéo)._
