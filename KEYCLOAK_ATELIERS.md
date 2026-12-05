# Chapitre 8 – Sécurité des microservices avec Keycloak

Keycloak : `http://localhost:8089`, realm **JobBoardKeycloack**.

## Atelier 1 – Sécurisation de l'API Gateway
1. Realm `JobBoardKeycloack`, client `gateway` (Client authentication ON, Service accounts roles ON), Root/Home/Admin URL = URL de la Gateway.
2. `gateway/pom.xml` : `spring-boot-starter-security` + `spring-boot-starter-oauth2-resource-server`.
3. `gateway/.../security/SecurityConfig.java` : `/eureka/**` (et `/actuator/**`) publics, tout le reste authentifié, validation JWT.
4. `application.properties` : `spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8089/realms/JobBoardKeycloack`
5. Test : lancer Eureka → Candidat → Gateway.
   - `GET http://localhost:8888/candidat/mic1/candidates` sans token → **401 Unauthorized**
   - Postman → Authorization → OAuth 2.0 : Token Name `KeycloakToken`, Grant type **Client Credentials**,
     Access Token URL = `http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/token`,
     Client ID `gateway`, Client Secret (onglet Credentials), Scope vide, *Send as Basic Auth header* → Get New Access Token → **200 OK**.

> La Gateway de ce projet tourne sur le port 8888 (8085/8080 déjà pris sur le poste) ; le sujet utilise 8093.

## Atelier 2 – Sécurisation du MS Candidat
1. Client `candidat-service` : Client authentication ON, Standard flow, Direct access grants, Service accounts roles.
2. Rôles client : `admin`, `user`. Utilisateurs : **ahmed** (admin), **amine** (user), mot de passe non temporaire.
3. Users → Role mapping → Assign role → Filter by clients → `candidat-service`.
4. `candidat/pom.xml` : `spring-boot-starter-security`, `spring-boot-starter-oauth2-resource-server`, `spring-security-oauth2-jose`.
5. `candidat/.../security/SecurityConfig.java` (`@EnableMethodSecurity`, `/actuator/**` + Swagger publics) et `KeycloakRoleConverter`
   (rôles `resource_access.candidat-service.roles` → `ROLE_admin` / `ROLE_user`).
6. Autorisation par rôle dans `CandidateController` : GET → `user` ou `admin` ; POST/PUT/DELETE → `admin`.
7. Test Postman (Grant type **Password Credentials**, client `candidat-service` + secret, user `ahmed`) :
   - sans token → 401 ; token `amine` sur POST/DELETE → 403 ; token `ahmed` → OK.
