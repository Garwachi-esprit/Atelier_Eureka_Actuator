# JobBoard – Ateliers Eureka & Observabilité (Actuator)

**Équipe :** _Nom 1, Nom 2, Nom 3, Nom 4_  ← à compléter
**Module :** Architecture Web Distribuée – 2026-2027

## Architecture

| Microservice | Technologie | Port(s) | Nom dans Eureka | Santé / info |
|---|---|---|---|---|
| eureka-server | Spring Boot 3.2.5 + Spring Cloud 2023.0.4 | 8761 | – | dashboard http://localhost:8761 |
| candidat | Spring Boot + H2 | 8081 (+ 8091) | CANDIDAT | `/actuator/health`, `/actuator/info` |
| job | Spring Boot + MySQL | 8082 | JOB | `/actuator/health` (db + `jobCatalog`) |
| canditature | Spring Boot | 8085 | CANDIDATURE | `/actuator/health`, `/actuator/info` |
| meeting | Node.js / Express + eureka-js-client | 8083 (+ 8093) | MEETING | `/health`, `/info` |
| notification | Python / FastAPI + py-eureka-client | 8084 (+ 8094) | NOTIFICATION | `/health`, `/info` |

Tous les services s'enregistrent auprès du même serveur Eureka (`http://localhost:8761/eureka`) et se retrouvent par leur nom.
Chaque instance a un identifiant unique `nom:port`, ce qui permet de voir plusieurs instances d'un même service.

## Lancement (dans cet ordre)

1. **MySQL** (XAMPP / WAMP). La première fois, créer la base de Job : `mysql -u root < job/database/job_db.sql`
2. **Eureka** : lancer `EurekaApplication` (dossier `eureka-server`) → http://localhost:8761
3. **Candidat, Job, Candidature** : lancer `CandidatApplication`, `JobApplication`, `CanditatureApplication`
   - 2ᵉ instance de Candidat : *Run → Edit Configurations → Copy Configuration*, puis *Modify options → Add VM options* : `-Dserver.port=8091`
   - ou : `mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8091`
4. **Meeting** (dossier `meeting`) :
   ```powershell
   npm install
   npm start                            # port 8083
   $env:PORT=8093; npm start            # 2e instance (autre terminal)
   ```
5. **Notification** (dossier `notification`) :
   ```powershell
   python -m venv venv; .\venv\Scripts\Activate.ps1
   pip install -r requirements.txt
   python -m uvicorn app.main:app --port 8084          # 1re instance
   $env:PORT=8094; python -m uvicorn app.main:app --port 8094   # 2e instance (autre terminal)
   ```

## Atelier 1 – Eureka : ce qui a été fait

- **Partie 1** : projet `eureka-server` (`spring-cloud-starter-netflix-eureka-server`, `@EnableEurekaServer`, port 8761, `register-with-eureka=false`, `fetch-registry=false`).
- **Partie 2** : Candidat, Job et Candidature sont clients Eureka (`spring-cloud-starter-netflix-eureka-client`, `@EnableDiscoveryClient`, `eureka.client.service-url.defaultZone`, `prefer-ip-address`). Candidat tourne sur 2 instances (8081 et 8091).
- **Partie 3** :
  - Meeting : `eureka-js-client` (`src/config/eureka.js`), enregistré sous `MEETING` au démarrage du serveur, port lu dans `PORT`, désinscription propre à l'arrêt (Ctrl+C).
  - Notification : `py-eureka-client` dans `requirements.txt`, enregistré sous `NOTIFICATION` dans l'événement `lifespan` de FastAPI (`init_async`), arrêté à l'arrêt de l'application (`stop_async`), port lu dans `PORT`.
- Vérifié : les 8 instances (CANDIDAT ×2, JOB, CANDIDATURE, MEETING ×2, NOTIFICATION ×2) sont **UP** en même temps dans le dashboard, et les endpoints hello répondent :
  `GET http://localhost:8083/api/meetings/hello`, `GET http://localhost:8084/api/notifications/hello`.

**Capture du dashboard Eureka :**

![Dashboard Eureka](captures/eureka-dashboard.png)

## Atelier 2 – Observabilité avec Actuator : ce qui a été fait

- `spring-boot-starter-actuator` dans Candidat, Job et Candidature.
- Endpoints exposés : `health, info, metrics, loggers` ; `show-details=always` ; `management.info.env.enabled=true` + propriétés `info.app.*`.
- `eureka.client.healthcheck.enabled=true` : le statut de `/actuator/health` est publié dans Eureka.
- `management.health.eureka.enabled=false` : sinon, une fois DOWN, l'instance reste DOWN même après réparation (le composant « eureka » de `/health` recopie le statut DOWN que Eureka a reçu de l'instance elle-même : boucle).
- **HealthIndicator personnalisé** : `job/src/main/java/com/awd/job/health/JobCatalogHealthIndicator.java` → composant `jobCatalog` (UP avec le nombre d'offres, DOWN avec l'erreur si la base est inaccessible).
- **Partie 5** : Meeting et Notification exposent `GET /health` → `{"status":"UP"}` et `GET /info` (nom + version), déclarés dans Eureka (`healthCheckUrl` / `statusPageUrl`, `health_check_url` / `status_page_url`). Vérifiable avec `GET http://localhost:8761/eureka/apps/NOTIFICATION`.

### Scénario de panne de la base (testé)

| Étape | `/actuator/health` de Job | Statut JOB dans Eureka |
|---|---|---|
| MySQL démarré | 200, `UP` (`db`, `jobCatalog` : 5 offres) | UP |
| MySQL arrêté | 503, `DOWN` | **DOWN** (≈ 30 s plus tard) |
| MySQL redémarré | 200, `UP` | **UP** (≈ 30 s plus tard) |

![Job DOWN dans Eureka](captures/job-down.png)

### Changer le niveau des logs à chaud (`/actuator/loggers`)

```powershell
Invoke-RestMethod http://localhost:8082/actuator/loggers/com.awd.job                     # {"effectiveLevel":"INFO"}
Invoke-RestMethod http://localhost:8082/actuator/loggers/com.awd.job -Method Post `
  -ContentType 'application/json' -Body '{"configuredLevel":"DEBUG"}'                     # 204, sans redémarrage
Invoke-RestMethod http://localhost:8082/actuator/loggers/com.awd.job                     # {"configuredLevel":"DEBUG","effectiveLevel":"DEBUG"}
```

### Question – `/actuator/metrics/http.server.requests`

Mesures relevées sur Candidat après 10 appels à `GET /mic1/candidates` (les valeurs dépendent de chaque exécution) :

- **COUNT = 12** requêtes HTTP traitées (les 10 appels + `/actuator` et `/actuator/info`, appelés juste avant).
- **MAX = 0,378 s** : durée de la requête la plus lente (la première, le temps que Hibernate et le pool de connexions s'initialisent).
- `?tag=status:200` ne garde que les requêtes terminées avec le code 200 : **COUNT = 13** (toutes les requêtes avaient réussi ; la requête `metrics` précédente s'y ajoute). Avec une erreur 404 ou 400, celle-ci n'apparaîtrait que sous `?tag=status:404` / `status:400`.
- Les tags disponibles (`uri`, `method`, `status`, `outcome`, `exception`) permettent de filtrer de la même façon, par ex. `?tag=uri:/mic1/candidates`.
- `/actuator/metrics/jvm.memory.used` : ≈ 250 Mo utilisés par la JVM.

## Tests

| Projet | Commande | Résultat |
|---|---|---|
| eureka-server, candidat, job, canditature | `mvn package` | OK |
| meeting | `npm test` | 6 tests OK (dont `/health` et `/info`) |
| notification | `pytest` | 6 tests OK (dont `/health` et `/info`) |
