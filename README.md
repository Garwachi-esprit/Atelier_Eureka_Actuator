# JobBoard – Ateliers Eureka, Observabilité (Actuator) et API Gateway

**Équipe :** _Nom 1, Nom 2, Nom 3, Nom 4_  ← à compléter
**Module :** Architecture Web Distribuée – 2026-2027

## Architecture

| Microservice | Technologie | Port(s) | Nom dans Eureka | Santé / info |
|---|---|---|---|---|
| eureka-server | Spring Boot 3.2.5 + Spring Cloud 2023.0.4 | 8761 | – | dashboard http://localhost:8761 |
| **gateway** | Spring Cloud Gateway (Boot 3.2.12) | **8888** | GATEWAY | point d'entrée unique, Swagger unifié http://localhost:8888/swagger-ui.html |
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
   puis la **Gateway** : lancer `GatewayApplication` (dossier `gateway`) → http://localhost:8888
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

## Atelier 6 – API Gateway (Spring Cloud Gateway)

Toutes les requêtes passent par la Gateway, **http://localhost:8888** (le port 8085 du sujet est déjà pris par Candidature).
Chaque microservice a un préfixe ; le filtre `StripPrefix=1` le retire avant de transmettre la requête :

| Préfixe sur la Gateway | Service (Eureka) | Exemple |
|---|---|---|
| `/candidat/**` | `lb://candidat` | `GET http://localhost:8888/candidat/mic1/candidates` |
| `/jobs/**` | `lb://job` | `GET http://localhost:8888/jobs/api/jobs/1` |
| `/candidature/**` | `lb://candidature` | `GET http://localhost:8888/candidature/mic3/candidature/hello` |
| `/meeting/**` | `lb://meeting` | `GET http://localhost:8888/meeting/api/meetings/hello` |
| `/notification/**` | `lb://notification` | `GET http://localhost:8888/notification/api/notifications/hello` |

### Partie 1 – Projet Gateway
Projet `gateway` : `spring-cloud-starter-gateway` + `spring-cloud-starter-netflix-eureka-client`, `@EnableDiscoveryClient` sur `GatewayApplication`.
La Gateway apparaît dans Eureka sous le nom **GATEWAY** :

![Eureka avec la Gateway](captures/eureka-dashboard-gateway.png)

> La Gateway utilise Spring Boot **3.2.12** (et non 3.2.5 comme les autres services) : Spring Cloud Gateway 4.1.6 (Spring Cloud 2023.0.4) appelle `HttpHeaders.headerSet()`, qui n'existe qu'à partir de Spring Framework 6.1.15. Avec Boot 3.2.5, chaque requête échoue avec `NoSuchMethodError`.

### Partie 2 – Configuration statique
Profil `static` (`gateway/src/main/resources/application-static.properties`) : les routes pointent directement sur `http://localhost:<port>`, Eureka est désactivé.
```
java -jar gateway/target/gateway-0.0.1-SNAPSHOT.jar --spring.profiles.active=static
```
Testé : les 5 routes utilisent `http://localhost:808x` (vérifié avec `/actuator/gateway/routes`) et les requêtes passent sans Eureka.

### Partie 3 – Configuration dynamique avec Eureka
`application.properties` (méthode 2) : routes `lb://<nom Eureka>`, Gateway enregistrée dans Eureka, logs de routage activés
(`logging.level.org.springframework.cloud.gateway=DEBUG`, `logging.level.reactor.netty.http.client=DEBUG`).
Un filtre global (`InstanceLoggingFilter`) affiche en plus, pour chaque requête, l'instance choisie : `[LB] route=MEETING GET /api/meetings/hello -> http://localhost:8093/...`.

#### Question 2.b – Algorithme de load balancing par défaut : **Round Robin**
8 requêtes vers MEETING (instances 8083 et 8093) et 8 vers NOTIFICATION (8095 et 8096) : les instances sont choisies **à tour de rôle**, strictement en alternance (8093, 8083, 8093, 8083…). C'est l'algorithme par défaut de Spring Cloud LoadBalancer : `RoundRobinLoadBalancer`.
Les lignes DEBUG de Reactor Netty montrent la même chose (`R:localhost/127.0.0.1:8093`, puis `:8083`…). Extrait complet : [captures/lb-round-robin.log](captures/lb-round-robin.log).

![Round Robin](captures/lb-round-robin.png)

#### Question 3 – Autres algorithmes et Random pour Candidat
Algorithmes existants :
- **Round Robin** (défaut) : chaque instance à tour de rôle.
- **Random** : une instance au hasard à chaque requête (`RandomLoadBalancer`, fourni par Spring Cloud LoadBalancer).
- **Weighted** (pondéré) : plus de requêtes vers les instances de poids plus élevé (`WeightedServiceInstanceListSupplier`).
- **Zone preference / Zone Avoidance** : privilégier les instances de la même zone (`ZonePreferenceServiceInstanceListSupplier`).
- **Same instance preference**, **Request-based sticky session** : rester sur la même instance (sessions).
- **Health-check** : ne garder que les instances en bonne santé (`HealthCheckServiceInstanceListSupplier`).
- *Weighted Response Time* (instance la plus rapide) : historiquement dans Netflix Ribbon, pas fourni tel quel par Spring Cloud LoadBalancer.

Mise en œuvre (`gateway/src/main/java/esprit/gateway/loadbalancer/`) :
```java
@Configuration
@LoadBalancerClient(name = "candidat", configuration = CandidatLoadBalancerConfig.class)
public class LoadBalancerConfig { }

public class CandidatLoadBalancerConfig {        // volontairement SANS @Configuration
    @Bean
    public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment environment,
                                                                   LoadBalancerClientFactory factory) {
        String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        return new RandomLoadBalancer(factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
    }
}
```
Le squelette du sujet met `@Configuration` et `@LoadBalancerClient` sur la même classe. Mais une classe de configuration de `@LoadBalancerClient` annotée `@Configuration` est aussi chargée dans le contexte principal, et le bean Random s'appliquerait alors à **tous** les services. Elle est donc séparée et non annotée.

Résultat (même Gateway, même moment) : CANDIDAT (8081/8091) → 8091, 8081, 8081, 8091, 8081, 8081, 8081, 8091, 8081, 8081, 8091, 8081 : **ordre irrégulier (8081 ×8, 8091 ×4) = Random**, alors que MEETING et NOTIFICATION alternent toujours (**Round Robin**). Extrait : [captures/lb-random-candidat.log](captures/lb-random-candidat.log).

![Random sur Candidat](captures/lb-random-candidat.png)

> Remarque : chaque instance de Candidat a sa propre base H2. Un candidat créé via la Gateway n'existe que sur l'instance qui a reçu le POST.

### Partie 4 – Documentation et test
- springdoc-openapi (2.5.0) et les annotations `@Tag` / `@Operation` / `@ApiResponse` étaient déjà présentes dans Candidat et Job.
- La Gateway (`springdoc-openapi-starter-webflux-ui`) agrège la doc de Candidat, Job, Meeting et Notification : **http://localhost:8888/swagger-ui.html**.
- Dans chaque doc, le premier serveur est la Gateway (`http://localhost:8888/candidat`…) : « Try it out » passe donc par la Gateway.

![Swagger unifié - Candidat](captures/swagger-gateway-candidat.png)
![Swagger unifié - Job](captures/swagger-gateway-job.png)

**Postman** : collection [postman/Atelier_API_Gateway.postman_collection.json](postman/Atelier_API_Gateway.postman_collection.json) (à importer dans Postman), 12 requêtes, au moins une par microservice, toutes via la Gateway, chacune avec un test sur le code de statut. Les 12 requêtes ont été exécutées : 12/12 OK (201 pour le POST, 200 pour les autres).

### Bonus – Circuit Breaker (Resilience4j)
Filtre `CircuitBreaker` sur la route CANDIDAT, avec repli `forward:/fallback/candidat` (`FallbackController`).
> La forme courte du sujet `CircuitBreaker=name=candidatCB,fallbackUri=forward:/fallback/candidat` ne fonctionne pas avec Gateway 4.1 : le breaker s'appelle alors `name=candidatCB` et n'a **pas** de repli (vérifié avec `/actuator/gateway/routes`). La forme longue `filters[1].name` / `filters[1].args.name` / `filters[1].args.fallbackUri` est utilisée.

Test : les deux instances de Candidat arrêtées, puis des requêtes envoyées à `/candidat/mic1/candidates` → réponse de repli `{"degraded":true,"message":"Service Candidat temporairement indisponible"}` en 17 à 67 ms. Le breaker est passé à **OPEN** : la Gateway ne tente même plus d'appeler Candidat. Sans le repli, on obtenait un `504 Gateway Timeout` après 1 s.
