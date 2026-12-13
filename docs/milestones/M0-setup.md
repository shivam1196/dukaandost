# M0: Project setup

## Goal
Ek chalta hua Spring Boot project jo local Postgres aur Ollama se connected ho, saath me fake store data ho. Abhi koi AI feature nahi.

## Concept jo seekhna hai
- Spring AI project ka structure, starters aur auto-configuration
- Docker Compose se local services chalana
- Claude Code ka workflow: `CLAUDE.md`, plan mode, diff review
- Padhne ke liye: Spring AI docs → "Getting Started" aur "Ollama Chat" pages

## Steps (is milestone me order matter karta hai)

### 1. Tools install karo (khud)
- [ ] Java 21 (`java -version` se check karo)
- [ ] IntelliJ IDEA (Community bhi chalega)
- [ ] Docker Desktop
- [ ] Git

### 2. Project banao (khud, IntelliJ ya start.spring.io se) ✍️
IntelliJ → New Project → Spring Boot (ya start.spring.io), phir:
- Group: `com.dukaandost`, Artifact: `dukaandost`
- Java 21, Maven
- Dependencies: **Spring Web**, **Spring Data JPA**, **PostgreSQL Driver**, **Ollama** (Spring AI section me), **Docker Compose Support**, **Validation**
- Spring AI ka jo latest stable version mile, wahi lo

Phir is template ki `CLAUDE.md` aur `docs/` folder ko project ke root me copy karo.

### 3. Git (khud)
- [ ] `git init`, pehla commit: "Initial project + docs"

### 4. Docker Compose (Claude likhega) 🤖
- Postgres **with pgvector** image (aage M4 me kaam aayega)
- Ollama container, ya phir local install kiya hua Ollama use karo (Claude se dono ka trade-off poocho)

### 5. Fake store data (Claude likhega) 🤖
- Entities: `Customer`, `Product`, `Order`
- ~5 customers, ~10 products, ~20 orders (alag-alag status: PLACED, SHIPPED, DELIVERED, CANCELLED)
- Seed data: `data.sql` ya ek `CommandLineRunner`
- Read-only endpoint: `GET /api/orders/{id}`, sirf test ke liye

### 6. Ollama test (khud) ✍️
- `ollama pull` se ek chhota model download karo (Claude se poocho ki aapki machine ke hisaab se kaunsa theek rahega)
- Terminal me `ollama run <model>` se ek sawal poocho. Model chal raha hai, bas itna confirm karna hai.

## Out of scope
- Koi bhi AI/chat feature (wo M1 me)
- UI
- Authentication

## Acceptance criteria
- [ ] `docker compose up -d` se Postgres chalu ho jaata hai
- [ ] `./mvnw spring-boot:run` bina error ke start hota hai
- [ ] `GET /api/orders/1` order ka JSON deta hai
- [ ] App ke logs me dikhta hai ki Ollama auto-config load hua
- [ ] Ek basic test (`@SpringBootTest` context load) pass hota hai

## Main khud likhunga ✍️
- Project generate karna aur dependencies chunna
- `application.properties` me Ollama ki config (base URL, model name). Docs se dhoondh ke likho.

## Claude likhega 🤖
- `compose.yaml`
- Entities, repositories, seed data, order endpoint
- Context load test

## Open questions (Claude se discuss karo)
- Spring Boot Docker Compose support kya karta hai? Kya iske baad `docker compose up` manually chalana padega?
- Ollama Docker me chalayein ya Mac pe directly? (Mac pe GPU/performance ka kya farak padta hai?)
- `ddl-auto=update` vs Flyway: learning project ke liye kya theek hai?

## Claude Code ke liye pehla prompt
> "CLAUDE.md aur docs/milestones/M0-setup.md padho. Step 4 aur 5 ke liye plan do (plan mode). Pehle Open questions ka jawab do, code baad me."

## Done hone ke baad
- [ ] Saare tests pass
- [ ] Diff khud padha
- [ ] `git tag m0`
- [ ] `learnings.md` updated
- [ ] `ROADMAP.md` me `[x]`
