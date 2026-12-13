# M0: Step 4 (Docker Compose) + Step 5 (Fake store data): plan

## Context
M0 ka goal hai ek Spring Boot app jo local Postgres (pgvector) aur Ollama se connected ho, saath me fake store data ho. Steps 1–3 ho chuke hain (Java 21 Temurin, project generated: Boot 4.2.0, Spring AI 2.1.0, pehla commit `b7f9fd7`). Ab Step 4 aur 5 karne hain, jo spec ke hisaab se Claude likhega.

Current state jo mila:
- `compose.yaml` start.spring.io ka default hai: `postgres:latest` (pgvector nahi) + `ollama/ollama:latest` container.
- `pom.xml` me `spring-boot-docker-compose` **aur** `spring-ai-spring-boot-docker-compose` dono hain. Agar compose me `ollama` service rahi to Spring AI ka base URL khud container pe point ho jaayega, aur us container me koi model nahi hoga.
- Mac (Apple M4, 16 GB) pe Ollama already `127.0.0.1:11434` pe chal raha hai (qwen2.5:7b, llama3.1, nomic-embed-text). Port 5432 free hai.

## Open questions ke jawab

**1. Spring Boot Docker Compose support kya karta hai?**
- App start pe ye `compose.yaml` dhoondhta hai, `docker compose up` chalata hai, aur containers ke healthy/ready hone tak wait karta hai.
- Phir har service ka image dekh ke **ServiceConnection** bana deta hai. Jaise `postgres` image se `spring.datasource.url/username/password` khud set ho jaate hain, to properties me DB config likhni nahi padti.
- App band hone pe default lifecycle `start-and-stop` hai, to containers `stop` hote hain (`down` nahi), aur data volume bacha rehta hai.
- **Manual `docker compose up` zaroori nahi hai.** Acceptance criteria me wo ek check hai, aur manually chalane se koi nuksaan nahi: Boot dekhega ki containers already chal rahe hain aur unhi ko use karega.
- ⚠️ Tests me ye default se **skip** hota hai (`spring.docker.compose.skip.in-tests=true`). Isliye context-load test ke liye ise test properties me on karna padega (neeche dekho).

**2. Ollama Docker me ya Mac pe directly? → Mac pe directly (recommended)**
- Mac pe Docker ek Linux VM ke andar chalta hai, aur us VM ko **Apple GPU (Metal) nahi milta**. Container wala Ollama sirf CPU pe chalega, jo 7B model ke liye ~5–10x slow hai.
- Native Ollama Metal + unified memory use karta hai, to M4 pe qwen2.5:7b aaram se chalega.
- Models already downloaded hain. Container me inhe dobara ~10 GB download karna padta.
- Trade-off: native setup "reproducible" kam hai (doosri machine pe khud install karna padega), aur Linux server/CI pe container wala tareeka better hai. Learning project ke liye native hi theek hai.
- Model suggestion (Step 6 ke liye): 16 GB RAM pe **qwen2.5:7b** chat ke liye best rahega (tool-calling bhi achha karta hai, jo M5 me kaam aayega). Embeddings ke liye **nomic-embed-text** (M4 me kaam aayega).
- → ADR-003 suggest karunga: "Ollama native on Mac, not in Docker".

**3. `ddl-auto=update` vs Flyway → Flyway (recommended)**
- `ddl-auto=update` Hibernate se schema "guess" karwata hai. Ye columns add to karta hai, par rename/drop/constraint kabhi nahi karta, aur production me koi ise use nahi karta.
- Aage chalke `refunds.idempotency_key UNIQUE` (M5), `CREATE EXTENSION vector` (M4) jaisi cheezein chahiye hongi, jo SQL migrations me saaf dikhti hain aur git me versioned rehti hain.
- Seed data bhi ek migration ban jaata hai, to wo sirf ek baar chalega aur restart pe duplicate inserts nahi honge.
- Setup: Flyway migrations + `spring.jpa.hibernate.ddl-auto=validate`. Agar Entity aur SQL match nahi karte to app start pe hi fail hoga, aur ye achhi learning hai.
- Cost: SQL khud likhna padta hai (2 files, chhoti si).
- → ADR-004 suggest karunga.

## Step 4: Docker Compose

**File: `compose.yaml`** (poora replace)
- `ollama` service **hatao**.
- `postgres` service:
  - image `pgvector/pgvector:pg17` (version pinned, `latest` nahi)
  - env: `POSTGRES_DB=dukaandost`, `POSTGRES_USER=dukaandost`, `POSTGRES_PASSWORD=${POSTGRES_PASSWORD:-localdev}` (sirf local-dev default, real secret nahi)
  - ports: `5432:5432` (fixed, taaki IntelliJ/psql se seedha connect ho sake. Port abhi free hai.)
  - named volume `pgdata` taaki restart pe data bacha rahe
  - healthcheck: `pg_isready`
- `CREATE EXTENSION vector` abhi nahi. Wo M4 me Flyway migration se hoga.

**File: `pom.xml`**
- `spring-ai-spring-boot-docker-compose` dependency **hatao**. Ollama ab compose me nahi hai, to ye bekaar hai, aur aage ollama service galti se add ho gayi to confusion karegi.
- Add: `spring-boot-starter-flyway` (Boot 4 ka modular starter) + `org.flywaydb:flyway-database-postgresql`.

**Ollama config** → `application.properties` me base URL + model **aap khud likhoge** (spec: "Main khud likhunga"). Hint: Spring AI docs → *Ollama Chat* page → "Chat Properties" table, prefix `spring.ai.ollama`.

## Step 5: Fake store data

Package by feature (CLAUDE.md rule ke hisaab se):

```
com.dukaandost
├── customer/  Customer.java, CustomerRepository.java
├── product/   Product.java, ProductRepository.java
└── order/     Order.java, OrderStatus.java (enum), OrderRepository.java,
               OrderResponse.java (record DTO), OrderController.java
```
      
**Entities** (JPA, plain getters, `protected` no-arg constructor):
- `Customer`: id, name, email (unique), phone, city, createdAt
- `Product`: id, sku (unique), name, category, price (`BigDecimal`), stock
- `Order` → table **`orders`** (kyunki `order` SQL ka reserved word hai): id, customer (`@ManyToOne LAZY`), product (`@ManyToOne LAZY`), quantity, amount (`BigDecimal`), status (`@Enumerated(STRING)`), createdAt, updatedAt
  - Ek order me ek product rakha hai (OrderItem table nahi). M0 ke liye simple rakhna theek hai. DESIGN.md ke `orders(id, customer_id, status, amount, created_at)` se match karta hai, aur `product_id` aage "toota hua product" wale flows ke liye kaam aayega.
- `OrderStatus`: `PLACED, SHIPPED, DELIVERED, CANCELLED`
- IDs: `IDENTITY` (Postgres `bigserial`/identity column)

**Migrations** (`src/main/resources/db/migration/`):
- `V1__create_store_tables.sql`: customers, products, orders + FKs + `CHECK (status IN (...))` + index `orders(customer_id)`
- `V2__seed_store_data.sql`: 5 customers (Indian names/cities), 10 products (D2C type: kurta, sneakers, ghee, skincare...), 20 orders jinme saare 4 statuses mix hon (~6 PLACED, 5 SHIPPED, 6 DELIVERED, 3 CANCELLED), alag-alag dates. Order id 1 zaroor exist kare.
  - Isme sirf fake data hai, koi real personal info nahi (emails `@example.com`).

**Endpoint**: `GET /api/orders/{id}`
- `OrderController` (constructor injection) → `OrderRepository` me `@EntityGraph`/`JOIN FETCH` wala `findWithDetailsById`, taaki lazy-loading/Jackson ka issue na aaye.
- Response `OrderResponse` record ho (entity directly expose nahi karenge): `id, status, quantity, amount, createdAt, customer{id,name}, product{id,sku,name}`.
- Order nahi mila to **404** (`ResponseStatusException`).
- ⚠️ Note: ye endpoint kisi bhi customer ka order dikha deta hai (koi userId filter nahi). Spec ke hisaab se ye **sirf test ke liye** hai aur auth out of scope hai. Code me ek comment rahega, aur M5 me LLM tools hamesha customerId se filter karenge.

**`application.properties`** (sirf non-Ollama boilerplate, main add karunga):
- `spring.jpa.hibernate.ddl-auto=validate`
- `spring.jpa.open-in-view=false`
- DB URL/password yahan **nahi** hoga, kyunki Docker Compose support ServiceConnection se khud de deta hai.

## Tests
- `src/test/resources/application.properties` (ya `@SpringBootTest(properties=...)`): `spring.docker.compose.skip.in-tests=false`, taaki test bhi compose wala Postgres use kare.
- `DukaandostApplicationTests.contextLoads()`: already hai, ab real DB + Flyway + validate ke saath chalega.
- Naya `OrderControllerTest` (`@SpringBootTest` + `@AutoConfigureMockMvc`):
  - `GET /api/orders/1` → 200, JSON me `id`, `status`, `customer.name`
  - `GET /api/orders/9999` → 404
- Ollama tests me call nahi hota (bean banta hai, server hit nahi hota), to tests ke liye Ollama chalna zaroori nahi.

## Kaam ka order (chhote steps, har step ke baad batata rahunga)
0. Ye poora plan `docs/milestones/M0-plan.md` me save karna (aapki request), taaki project me versioned rahe
1. `compose.yaml` + pom changes → `docker compose up -d`, `docker compose ps` healthy
2. Entities + repositories + `V1` migration → app start (validate pass)
3. `V2` seed → `psql` se count check (5/10/20)
4. DTO + controller → curl
5. Tests → `./mvnw test`
6. ADR-003/004 entries `docs/decisions.md` me suggest karunga (likhoon ya aap likhoge, ye aap batana)

## Verification (acceptance criteria)
- `docker compose up -d` → `docker compose ps` me postgres `healthy`
- Aapki Ollama properties likhne ke baad `./mvnw spring-boot:run` → bina error start; logs me Flyway "Successfully applied 2 migrations" aur Ollama auto-config (`--debug` ke saath `OllamaChatAutoConfiguration matched`)
- `curl localhost:8080/api/orders/1` → order JSON; `/api/orders/9999` → 404
- `./mvnw test` → contextLoads + OrderControllerTest green
