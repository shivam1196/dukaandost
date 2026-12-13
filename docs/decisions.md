# Decisions log (ADR)

> Jab bhi koi bada choice karo (library, database, design pattern), yahan likho.
> 3 mahine baad aap khud bhool jaoge ki "ye kyun kiya tha". Interview me ye log bahut kaam aata hai.
> Claude Code bhi ise padhta hai, isliye wo purane decisions ke khilaf nahi jayega.

## Template

```
## ADR-00X: <Title>
- **Date:**
- **Milestone:**
- **Context:** Kya problem thi?
- **Options:** Kya-kya choices thi?
- **Decision:** Kya chuna?
- **Kyun:** Kyun chuna? Trade-off kya hai?
```

---

## ADR-001: Local LLM ke liye Ollama
- **Date:** 
- **Milestone:** M0
- **Context:** Seekhte waqt baar-baar LLM call hogi. Paid API me har call ka paisa lagta hai.
- **Options:** (a) Ollama local, (b) OpenAI/Anthropic API, (c) dono
- **Decision:** Development Ollama pe. Baad me (M7) ek cloud model router ke liye add karenge.
- **Kyun:** Free hai aur offline chalta hai. Chhote model ki galtiyan robust code likhna sikhaati hain. Trade-off: quality kam aur machine pe load zyada.

## ADR-002: Vector store ke liye PGVector
- **Date:** 
- **Milestone:** M0 (setup), M4 (use)
- **Context:** RAG ke liye vector DB chahiye. Postgres pehle se use ho raha hai.
- **Options:** PGVector, Chroma, Redis, Qdrant
- **Decision:** PGVector
- **Kyun:** Ek hi database me orders aur vectors dono rahenge, aur ek service kam chalani padegi. Trade-off: bahut bade scale pe dedicated vector DB zyada fast hoga.

<!-- Naye ADR yahan neeche add karo -->

## ADR-003: Ollama Mac pe native, Docker me nahi
- **Date:** 2026-12-14
- **Milestone:** M0
- **Context:** Local LLM (ADR-001) chalana hai. Spring Boot ki Docker Compose support se Ollama container bhi chalaya ja sakta tha. Machine Apple M4 hai, 16 GB RAM.
- **Options:** (a) `ollama/ollama` container `compose.yaml` me, (b) Mac pe natively install kiya hua Ollama (`localhost:11434`)
- **Decision:** Native Ollama. `compose.yaml` me sirf Postgres hai, aur `spring-ai-spring-boot-docker-compose` dependency hata di.
- **Kyun:** Mac pe Docker ek Linux VM me chalta hai, jisko Apple GPU (Metal) nahi milta. Container wala Ollama sirf CPU pe chalta aur 7B model kaafi slow hota. Native Ollama Metal + unified memory use karta hai, aur models (qwen2.5:7b, nomic-embed-text) pehle se downloaded hain. Trade-off: setup kam reproducible hai (doosri machine pe Ollama khud install karna padega), aur Linux server/CI pe container wala tareeka zyada theek rahega.

## ADR-004: Database schema Flyway migrations se, Hibernate `ddl-auto=update` se nahi
- **Date:** 2026-12-14
- **Milestone:** M0
- **Context:** Tables (customers, products, orders) aur seed data banane ka tareeka chahiye. Aage tickets, refunds (`idempotency_key UNIQUE`) aur pgvector (`CREATE EXTENSION vector`) bhi aayenge.
- **Options:** (a) `spring.jpa.hibernate.ddl-auto=update` + `data.sql`/`CommandLineRunner`, (b) Flyway versioned SQL migrations + `ddl-auto=validate`
- **Decision:** Flyway. Schema `V1__create_store_tables.sql` me hai, seed data `V2__seed_store_data.sql` me. Hibernate sirf `validate` karta hai.
- **Kyun:** `update` mode schema ka andaaza lagata hai: columns add to karta hai, par rename, drop aur constraints sambhal nahi pata, aur production me ise koi use nahi karta. Migrations git me versioned rehti hain aur har baar ek hi tarah chalti hain. Seed sirf ek baar chalta hai, to restart pe duplicate rows nahi bante. `validate` se entity aur table ka mismatch app start hote hi pakda jaata hai. Trade-off: SQL haath se likhna padta hai, aur jo migration chal chuki hai use edit nahi kar sakte, badlav ke liye naya `V<n>__` banana padta hai.
