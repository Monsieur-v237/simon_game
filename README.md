# Simon Game - Projektdokumentation

## Projektbeschreibung

**Simon Game** ist eine moderne, webbasierte Implementierung des klassischen Gedächtnisspiels "Simon" mit Mehrspieler-Funktionalität. Das Projekt kombiniert verschiedene Technologien zu einem vollständigen System, das `webbasierte Controller` unterstützt.

### Projektkonzept
Das traditionelle Simon-Spiel wird erweitert, um mehrere Spieler gleichzeitig zu unterstützen. Spieler können über Webbrowser teilnehmen. Das System verwaltet Spielsitzungen, verfolgt Spielerfortschritte und ermöglicht Echtzeit-Interaktionen zwischen den Teilnehmern.

### Technologische Architektur
Das Projekt folgt einer modernen Mikroservice-Architektur:
- **Backend**: Java mit Vert.x für reactive, asynchrone Verarbeitung
- **Database**: MariaDB für relationale Datenpersistierung
- **Frontend**: Statische Webseite mit `CSS` für responsives Design
- **Messaging**: MQTT für IoT-Kommunikation zwischen Frontend und Controller
- **Containerisierung**: Docker für einheitliche Deployment-Umgebung

## Obligatorische User Stories

### 1. **Spielablauf und Spielmechanik**
- ✅ **Visualisierung der Farbsequenz**
- ✅ **Reaktion auf Spielereingaben**
- ✅ **Spielbeendigung bei Fehlern**
- ✅ **Zeitgesteuerte Spieleraktionen**
- ✅ **Erstellung einer Datenbank für Spiel(er)daten**
- ✅ **Synchrones Spielmanagement**

### 2. **Frontend**
- ✅ **Benutzerregistrierung**
- ✅ **Benutzeranmeldung**
- ✅ **Benutzeroberfläche für Spielinformationen**
- ✅ **Erstellung/Nutzung eines Web-basierten Controllers**
- ✅ **Spielstart über das Frontend**


## Zusätzliche (Optionale) User Stories

- ✅ **Anzeige der Spiel- und Rundenergebnisse**
- ✅ **Globaler Highscore im Frontend-Controller**
- ✅ **Swagger-Dokumentation von REST-APIs**
- ✅ **Sicherheit gegen SQL-Injection**

- ❌ **Schwierigkeitsgrade und Inaktivitäts-Timeout**
- ❌ **Spielen gegen einen Bot**
- ❌ **Teilnahme als Gast**
- ❌ **Benutzerprofile**


## Datenbankstruktur

```mermaid
erDiagram
    USERS ||--o{ GAMES : "host_id (1:n)"
    USERS ||--o{ GAME_PLAYERS : "user_id (1:n)"
    USERS ||--o{ GAME_TURNS : "player_id (1:n)"
    USERS ||--o{ SCORES : "player_id (1:n)"
    
    GAMES ||--o{ GAME_PLAYERS : "game_id (1:n)"
    GAMES ||--o{ GAME_TURNS : "game_id (1:n)"
    GAMES ||--o{ SCORES : "game_id (1:n)"

    USERS {
        varchar(36) id PK "UUID - Primärschlüssel"
        varchar(100) username UK "Eindeutiger Benutzername"
        varchar(255) email UK "Eindeutige E-Mail-Adresse"
        varchar(255) password "Verschlüsseltes Passwort"
        timestamp created_at "Erstellungszeitpunkt"
        timestamp updated_at "Letzte Aktualisierung"
    }

    GAMES {
        varchar(36) id PK "UUID - Primärschlüssel"
        varchar(36) host_id FK "Verweis auf Spielleiter (users.id)"
        int(11) invite_code "Numerischer Einladungscode"
        enum type "SOLO oder MULTIPLAYER"
        enum status "PENDING, IN_PROGRESS, FINISHED"
        timestamp created_at "Erstellungszeitpunkt"
        timestamp started_at "Startzeitpunkt"
        timestamp ended_at "Endzeitpunkt"
    }

    GAME_PLAYERS {
        varchar(36) game_id PK,FK "Verweis auf Spiel (games.id)"
        varchar(36) user_id PK,FK "Verweis auf Benutzer (users.id)"
        varchar(36) controller_id "Controller-Identifikation"
        int(11) player_order "Spielerreihenfolge"
        enum status "READY oder NOT_READY"
        int(11) game_round "Aktuelle Spielrunde"
        int(11) total_move_time "Gesamte Bewegungszeit"
        tinyint(1) is_eliminated "Eliminierungsstatus"
        timestamp joined_at "Beitrittszeitpunkt"
    }

    GAME_TURNS {
        varchar(36) id PK "UUID - Primärschlüssel"
        varchar(36) game_id FK "Verweis auf Spiel (games.id)"
        varchar(36) player_id FK "Verweis auf Spieler (users.id)"
        int(11) turn_number "Zugnummer"
        text generated_sequence "Generierte Spielsequenz"
        int(11) sequence_length "Länge der Sequenz"
        text played_sequence "Gespielte Sequenz"
        int(11) move_time "Bewegungszeit für diesen Zug"
        timestamp created_at "Erstellungszeitpunkt"
    }

    SCORES {
        varchar(36) id PK "UUID - Primärschlüssel"
        varchar(36) game_id FK "Verweis auf Spiel (games.id)"
        varchar(36) player_id FK "Verweis auf Spieler (users.id)"
        int(11) round "Spielrunde"
        int(11) total_move_time "Gesamte Bewegungszeit"
        timestamp created_at "Erstellungszeitpunkt"
    }
```

## Anwendungsfunktionalität und Ausführung

### Systemkomponenten
Das System besteht aus sechs Hauptkomponenten, die in Docker-Containern ausgeführt werden:

| Komponente | Port(s) | URL                             | Beschreibung |
|------------|----------|---------------------------------|--------------|
| **Java-Backend** | `8080`    | http://localhost:8080/api       | REST-API Server mit Vert.x               |
| **MariaDB** | `3306`   | --- n/a ---                     | Relationale Datenbank                   |
| **Nginx-frontend** | `80/443`  | http://localhost:80             | Webserver für Frontend-Bereitstellung   |
| **Nginx-web-controller** | `81/443`  | http://localhost:81             | Webserver für Controller-Bereitstellung |
| **Mosquitto MQTT Broker** | `1883/9001` | --- n/a ---                     | IoT-Messaging                  |
| **phpMyAdmin** | `8081`     | http://localhost:8081           | Datenbank-Verwaltungsinterface |
| **Swagger-UI** | `--- n/a ---`     | http://localhost:8080/swagger-ui | API-Dokumentation und Test-Interface |

### Systemvoraussetzungen

| Anforderung | Spezifikation |
|-------------|---------------|
| **Betriebssystem** | Linux (empfohlen: Ubuntu) oder Windows mit WSL |
| **Docker** | Version 20.10+ |
| **Docker Compose** | Version 2.0+ |
| **Verfügbare Ports** | 80, 81, 443, 1883, 3306, 8080, 8081, 9001 |

### Installation und Ausführung

#### Schritt 1: Repository klonen

```bash
git clone https://git.thm.de/gen1002-informatik-projekt-sose25/student-project-work/group-38.git
```


#### Schritt 2: Umgebungsvariablen konfigurieren
Das Projekt verwendet eine `.env`-Datei für die Konfiguration. Die Standardwerte sind bereits konfiguriert:

```dotenv
# Datenbank-Konfiguration
DB_USER=user
DB_PASSWORD=userpassword
DB_ROOT_PASSWORD=rootpassword
DB_NAME=simon_game
DB_HOST=mariadb
DB_PORT=3306
# MQTT-Broker-Konfiguration
MQTT_BROKER_URL=your_mqtt_broker_url
MQTT_BROKER_PORT=your_mqtt_broker_port
MQTT_USERNAME=your_mqtt_username
MQTT_PASSWORD=your_mqtt_password
MQTT_MESSAGE_PREFIX=your_message_prefix
```

> **Hinweis**: Passen Sie die MQTT-Konfiguration entsprechend Ihrem externen MQTT-Broker an.


#### Schritt 3: Docker-Container starten
Führen Sie folgenden Befehl im Projektverzeichnis aus:
```bash
docker compose up --build --watch
```

Dieser Befehl:
- Baut alle notwendigen Docker-Images
- Startet alle Systemkomponenten
- Aktiviert das Watch-Modus für automatische Neuerstellung bei Änderungen


#### Schritt 4: Installation überprüfen
Nach erfolgreichem Start sollten alle Container laufen. Überprüfen Sie dies mit:
```bash
docker ps
```


Erwartete Container:
- `mariadb` - Datenbank-Server
- `java-backend` - REST-API Server
- `nginx-frontend` - Frontend-Webserver
- `nginx-web-controller` - Controller-Webserver
- `phpmyadmin` - Datenbank-Verwaltung

### Systemzugang und Tests

#### Verfügbare URLs
Nach der Installation sind folgende Services verfügbar:

| Service | URL | Beschreibung |
|---------|-----|--------------|
| **Hauptanwendung** | http://localhost:80 | Simon Game Frontend |
| **Web-Controller** | http://localhost:81 | Webbasierter Spielcontroller |
| **API-Dokumentation** | http://localhost:8080/swagger-ui | Swagger UI für REST-API |
| **Datenbankadministration** | http://localhost:8081 | phpMyAdmin Interface |
| **Backend-API** | http://localhost:8080/api | REST-API Endpunkt |

