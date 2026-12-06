# QuizArena — quiz multijoueur sur les systèmes répartis

Mini-projet **Développement d'applications réparties** (LSI 3, FSS 2026-2027) — binôme : _Nom1 Prénom1_ / _Nom2 Prénom2_

Des joueurs rejoignent une partie, reçoivent les questions en direct, répondent le plus vite possible (bonus de rapidité et bonus « premier à trouver ») et suivent le classement en temps réel.

## Technologies (4 sur 5) et options « Excellence »

| Technologie | Rôle dans le jeu | Inspiré de |
|---|---|---|
| **Socket TCP** multi-threads | Le serveur envoie un **objet `Question`** (sérialisable) à chaque joueur ; le joueur répond par une chaîne `ANS\|id\|choix`. Un thread `ClientProcess` par joueur, numéro d'ordre, compteur de réponses synchronisé | TP2, TP3 |
| **Socket UDP** | Sondes de présence `HB\|pseudo` (client → serveur) et compte à rebours `TICK\|n` (serveur → clients). Un paquet perdu est sans conséquence | TP4 |
| **RMI** | Service distant `IGameService` : `rejoindre`, `demarrerPartie`, `getClassement`, `getEtat`, `getJoueursEnLigne` | TP5 |
| **JNDI** | Publication (`rebind`) et recherche (`lookup`) du service via `jndi.properties` (RegistryContextFactory) | TP5-2 |
| **JMS / ActiveMQ** | Broker embarqué et Topic `quizarena.evenements` : début, question, bonne réponse, fin. Publisher côté serveur, Subscriber (MessageListener) côté joueurs | TP7 |
| **SSL/TLS** (`SSLServerSocket`, `keytool`) | Le canal TCP du jeu est chiffré : certificat auto-signé, `serveur.jks` (clé privée) côté serveur, `client-truststore.jks` (certificat public) côté joueur | Distinction |
| **Docker** | `Dockerfile` + `docker-compose.yml` : le serveur (broker JMS, RMI, TCP/SSL, UDP) se lance avec une commande | Distinction |

Interface graphique : **Swing**.

## Pourquoi ces choix
- **TCP** pour les questions et les réponses : rien ne doit être perdu ni désordonné.
- **UDP** pour le compte à rebours et la présence : message léger, répété chaque seconde.
- **RMI + JNDI** pour la logique de jeu appelée comme une méthode locale, sans coder l'adresse du service en dur.
- **JMS (Topic)** pour diffuser les événements à tous les joueurs sans que le serveur connaisse chaque abonné.

## Architecture

```
                 ┌────────────────────── ServerMain ──────────────────────┐
Joueur (Swing)   │  GameEngine (synchronized : scores, question courante) │
 ├─ RMI/JNDI ───►│  GameServiceImpl  (RMIRegistry 1099)                   │
 ├─ TCP 5000 ◄──►│  TcpGameServer    (1 thread / joueur, objets Question) │
 ├─ UDP 9999 ◄──►│  UdpTickServer    (sondes + compte à rebours)          │
 └─ JMS 61616 ◄──│  EventPublisher → Broker ActiveMQ (Topic)              │
                 └────────────────────────────────────────────────────────┘
```

```
quizarena
├── model    Question (Serializable), Score (Serializable)
├── game     GameEngine, QuestionBank
├── net      TcpGameServer, TcpGameClient, UdpTickServer, UdpClient
├── rmi      IGameService, GameServiceImpl
├── jms      BrokerStarter, EventPublisher, EventSubscriber
├── server   ServerMain
└── client   ClientMain, GameFrame
```

## Lancement avec IntelliJ IDEA (**JDK 11 ou plus**)
1. **File > Open** → choisir `pom.xml` (Open as Project). Maven télécharge ActiveMQ 5.19.1.
2. Si un ActiveMQ installé tourne déjà, l'arrêter (le broker embarqué utilise le même port 61616).
3. Lancer `quizarena.server.ServerMain` (broker, TCP/SSL, UDP, RMIRegistry et JNDI démarrent).
4. Lancer `quizarena.client.ClientMain` pour chaque joueur (*Run > Edit Configurations > Allow multiple instances*) avec un pseudo différent.
5. Un joueur clique sur **Démarrer la partie**.

## Jouer sur plusieurs machines
- Serveur : option VM `-Dquizarena.hote=<IP_du_serveur>` (adresse annoncée pour RMI). Ouvrir dans le pare-feu les ports 1099 et 1100 (RMI), 5000 (TCP), 61616 (JMS) et 9999 (UDP).
- Clients : passer `<IP_du_serveur>` en *Program arguments* de `ClientMain`.

## Option 1 : sécurité SSL/TLS
- Le canal TCP du jeu (questions, réponses, chat) passe par `SSLServerSocket` / `SSLSocket` (TLS 1.2). Un joueur qui se connecte en TCP « en clair » reçoit une alerte TLS, et un client qui ne connaît pas le certificat est rejeté (`SSLHandshakeException`).
- Les certificats ont été générés avec `keytool` (mots de passe de démonstration : `quizarena`) :
  ```
  keytool -genkeypair -alias quizarena -keyalg RSA -keysize 2048 -validity 730 -dname "CN=QuizArena" -keystore src/main/resources/serveur.jks -storepass quizarena
  keytool -exportcert -alias quizarena -keystore src/main/resources/serveur.jks -storepass quizarena -file quizarena.cer
  keytool -importcert -noprompt -alias quizarena -file quizarena.cer -keystore src/main/resources/client-truststore.jks -storepass quizarena
  ```
- Limites assumées : certificat auto-signé et mots de passe dans le dépôt (acceptable pour un projet pédagogique, pas pour la production). Seul le canal TCP est chiffré : RMI, JMS et UDP restent en clair.

## Option 2 : déploiement Docker
```
docker compose up --build                                  # serveur en local
PUBLIC_HOST=192.168.1.20 docker compose up --build         # joueurs sur d'autres machines
```
Le conteneur démarre `ServerMain` (broker JMS, TCP/SSL, UDP, RMIRegistry et JNDI). Ensuite, lancer les clients Swing depuis IntelliJ (`ClientMain`, avec l'IP en argument si le serveur est sur une autre machine). Sous PowerShell : `$env:PUBLIC_HOST="..."; docker compose up --build`.

## Fonctionnalités du jeu
- **20 questions** (Sockets, RMI, Objets, CORBA, JNDI, JMS, Threads) : 10 tirées au hasard à chaque partie, **réponses mélangées**.
- **Score** : 100 points + 5 points par seconde restante + 50 points pour le premier à trouver + **bonus de série** (25 points par bonne réponse consécutive déjà réalisée, plafonné à 100).
- **Joker 50/50** (une fois par partie) : retire deux mauvaises réponses, la question vaut alors 100 points.
- **Fin anticipée** : la question s'arrête dès que tous les joueurs connectés ont répondu.
- **Correction visuelle** : la bonne réponse passe en vert, la vôtre en rouge si elle est fausse.
- **Barre de temps** alimentée par le compte à rebours UDP, **podium** final, classement avec rang.
- **Chat entre joueurs** (onglet « Chat », sockets TCP) : message public, **message privé** avec `/w pseudo message`, annonces d'arrivée et de départ, compteur de messages non lus, liste des joueurs en ligne (sondes UDP via RMI).
- Pseudo : 1 à 15 caractères (lettres, chiffres, `_` ou `-`), unique.

## Protocole TCP (chaînes échangées)
| Sens | Message | Rôle |
|---|---|---|
| client → serveur | `JOIN\|pseudo`, `ANS\|id\|choix`, `JOKER\|id`, `CHAT\|texte`, `MP\|cible\|texte` | rejoindre, répondre, joker, chat public, message privé |
| serveur → client | objet `Question` | nouvelle question |
| serveur → client | `RESULTAT\|BON\|pts\|serie`, `RESULTAT\|FAUX`, `REVEAL\|idx\|texte`, `JOKER\|i\|j`, `CHAT\|pseudo\|texte`, `MP\|de\|a\|texte`, `SYS\|texte`, `PODIUM\|a:pts,b:pts` | résultats et fin de partie |

## Scénario de démonstration (2-3 min)
1. Démarrer le serveur puis deux clients (alice, bob) : « a rejoint la partie » apparaît dans les événements JMS.
2. alice clique sur **Démarrer** : la question arrive en TCP, la barre de temps avance grâce à l'UDP.
3. Les deux répondent : la question se termine tout de suite, la bonne réponse passe en vert.
4. Montrer la série de bonnes réponses, le joker 50/50, un message public puis un message privé (`/w bob salut`) dans l'onglet Chat.
5. Fin de partie : podium. Console serveur : numéros de joueurs et compteur de réponses.

## Captures d'écran
_À insérer._

## Répartition du travail
_À compléter._
