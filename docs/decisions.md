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

## ADR-005: System prompt `.st` resource file me, Java code me nahi
- **Date:** 2026-12-28
- **Milestone:** M1
- **Context:** v1 system prompt `DukaanDostChatConfiguration` me Java text block tha. v2 ~60 lines ka hai (role, limits, language, rules, examples), aur aage v3, step 7 ke variables (`{storeName}`, `{tone}`) aur M10 ki prompt versioning aayegi.
- **Options:** (a) Java `String` constant / text block, (b) `src/main/resources/prompts/*.st` file, `@Value("classpath:...") Resource` + `ChatClient.Builder#defaultSystem(Resource)` se load, (c) database ya external config me prompt
- **Decision:** (b). Support prompt `src/main/resources/prompts/support-system.st` me hai, app start pe classpath se load hota hai.
- **Kyun:** Prompt ek "content" hai, code nahi: file me padhna, likhna aur git diff dekhna aasan hai, aur prompt badalne pe Java code nahi chhuna padta. `.st` extension StringTemplate syntax dikhata hai, jo step 7 me PromptTemplate variables ke liye kaam aayega. (c) abhi zaroorat se zyada hai. Trade-off: prompt app start pe ek baar load hota hai, to badalne ke baad restart chahiye. File galat jagah ho to error tabhi aata hai jab bean banta hai. Aur `{ }` brackets template variable maane jaate hain, to prompt text me literal brackets nahi likh sakte.

## ADR-006: Interactive chat ke liye LLM retry fail-fast
- **Date:** 2026-12-28 (setting M1 Step 4 me lagi thi)
- **Milestone:** M1
- **Context:** Spring AI har LLM call ko fail hone pe khud retry karta hai. Defaults: `max-attempts=10`, pehla wait 2 s, har baar x5. Test me Ollama band karke `POST /api/chat` bheja to 503 ki jagah request latak gayi (curl 240 s pe ruka; poore 10 attempts me ~1.5 ghante se zyada lagte).
- **Options:** (a) Spring AI defaults rehne do, (b) `spring.ai.retry.*` chhota karo: 1 jaldi retry, phir fail, (c) retry band karo (`max-attempts=1`)
- **Decision:** (b). `spring.ai.retry.max-attempts=2`, `backoff.initial-interval=1s`, `multiplier=2`, `max-interval=5s`. Fail hone pe `ChatController` ~3 s me 503 ProblemDetail deta hai.
- **Kyun:** Chat me customer jawab ka intezaar kar raha hai; ghanton latakne se behtar hai jaldi saaf error dena, aur server threads bhi nahi atakte. Ek retry chhote glitch sambhal leta hai, jo (c) me nahi hota. Trade-off: Ollama 5-10 s ke liye atka ho (jaise model load) to pehle default retry khud theek kar deta, ab user ko error milega. Ye setting poore app pe lagti hai: aage koi background job (jahan intezaar theek hai) aaye to use alag retry chahiye hoga, tab ye decision dobara dekhna.

## ADR-007: Support chat ke liye temperature 0.4
- **Status:** Superseded by ADR-008 (2026-12-28)
- **Date:** 2026-12-28
- **Milestone:** M1
- **Context:** Ollama ka default temperature ~0.8 hai. M1 Step 8 me v3 prompt ke saath wahi 6 sawal 0.0 / 0.7 / 1.2 pe chalaye (details `docs/milestones/M1-plan.md`, "Step 8"). 0.0 pe dono runs bilkul same aur koi invention nahi; 0.7 pe kabhi-kabhi order number maanga; 1.2 pe nakli raaste ("delivery team", "refund team"), invented products aur bematlab Hinglish.
- **Options:** (a) 0.0: sabse consistent, par har customer ko bilkul same, robotic jawab, (b) 0.2–0.4: kam randomness, thoda natural jawab, (c) 0.7 / default ~0.8: natural, par invention aur order number maangna dikha
- **Decision:** (b), `spring.ai.ollama.chat.temperature=0.4`. Poore app ka default model option hai (property se, code me nahi).
- **Kyun:** Support bot ka kaam sahi aur bharosemand jawab dena hai, creative hona nahi; phir bhi jawab thoda natural lage, isliye 0.0 nahi. Trade-off: 0.4 pe test (wahi 6 sawal x 2) me invention 0.0 se zyada dikha: refund pe "customer care se contact" / "order details se contact", "#12" pe "check on the platform", shaadi pe dono baar "jewelry". Yaani 0.4 pe nakli raaste aur products wapas aate hain (0.7 jaisa). Ye risk jaan ke 0.4 chuna; M4.5 evals me 0.0 / 0.2 ke saath compare karke dobara dekhna. Temperature determinism ki guarantee nahi hai (cloud API pe GPU batching se 0 pe bhi jawab badal sakta hai), isliye tests exact string pe nahi, properties pe check karein. Aage evals jaise kaam ko alag temperature chahiye to request-level `options(...)` se denge.

## ADR-008: Support chat ke liye temperature 0.2 (supersedes ADR-007)
- **Date:** 2026-12-28
- **Milestone:** M1
- **Context:** ADR-007 me 0.4 chuna tha. Uske baad 0.4 aur 0.2 dono pe wahi 6 sawal x 2 chalaye (details `docs/milestones/M1-plan.md`, "Step 8"). 12 jawab me invention (nakli raasta ya product): 0.0 → 0, 0.2 → 1 (refund pe "account se check"), 0.4 → 4 ("platform", "customer care", jewelry x2), 0.7 → 1-2, 1.2 → 4+.
- **Options:** (a) 0.0, (b) 0.2, (c) 0.4 rehne do
- **Decision:** (b), `spring.ai.ollama.chat.temperature=0.2`.
- **Kyun:** 0.2 lagbhag 0.0 jitna safe hai aur jawab thoda natural; English "#12" sawal ka sahi English jawab sirf 0.2 pe aaya. 0.4 pe invention saaf taur pe zyada tha, aur support me "customer care se contact karein" jaisa nakli raasta asli nuksaan hai. Trade-off: 0.0 se thoda zyada risk (12 me 1 invention). Har temperature pe sirf 12 jawab dekhe, to ye mote andaaze hain; M4.5 evals me zyada sawalon ke saath dobara dekhna.

## ADR-009: Streaming chat SSE pe, `token` / `done` / `error` events aur JSON data ke saath
- **Date:** 2026-12-31
- **Milestone:** M1 (Part 2)
- **Context:** `GET /api/chat/stream` ko jawab token-by-token browser tak bhejna hai. Teen problems: (1) jab model fail hota hai, tab tak `200` header aksar ja chuka hota hai, to HTTP status se error nahi bata sakte; (2) stream khatam hone pe browser ka `EventSource` khud reconnect karke **wahi sawal dobara LLM ko bhejta hai** (double cost); (3) tokens aksar space se shuru hote hain (`" Desi"`), aur SSE me browser `data:` ke baad ka ek space kaat deta hai.
- **Options:** (a) Sirf default (bina naam ke) `message` events, stream band = jawab khatam; (b) Named events: `token`, `done`, `error`; (c) WebSocket ya fetch + `ReadableStream` (custom format). Data ke liye: raw text vs JSON (`{"text":"..."}`). Error event ke naam ke liye: `error` vs `chat-error`.
- **Decision:** (b). `Flux<ServerSentEvent<ChatChunk>>`. `token` = jawab ka tukda (jaisa aaya waisa append), `done` = khatam (client `close()` kare), `error` = customer ko dikhane layak message (andar ki details sirf log me). Data hamesha JSON `ChatChunk(text)` me jaata hai. Error event ka naam `error` hi rakha.
- **Kyun:**
  - `done` ke bina client ko pata nahi chalta ki jawab poora hua ya connection toota, aur `close()` na ho to auto-reconnect sawal dobara bhejta hai.
  - `error` event `onErrorResume` se aata hai, isliye header jaane ke baad bhi UI ko saaf message milta hai (M1 Open question 2).
  - (c) M1 ke liye zyada hai. SSE plain HTTP hai, `EventSource` browser me built-in hai, aur Spring MVC `Flux` return karne pe khud SSE likh deta hai.
  - **JSON:** test me pata chala ki Spring MVC khud `data: ` (space ke saath) likhta hai, to raw token ka space bhi bach jaata. Phir bhi JSON rakha, kyunki wo is baat pe nirbhar nahi karta ki SSE line kaise likhi jaati hai, aur aage fields jodne ki jagah deta hai (jaise `done` me token count).
  - **Trade-off (`error` naam):** `EventSource` ka apna built-in `error` event bhi hota hai (connection fail, 400, server band), aur dono ek hi listener me aate hain. Page `event.data` se pehchanta hai: data hai to server ka message, nahi to connection fail. `chat-error` naam se ye if/else bach jaata, par `error` naam se dono failure cases ek jagah sambhale jaate hain, aur dono me `close()` zaroori hai.
  - **Trade-off (GET):** sawal URL me jaata hai (`?message=`), kyunki `EventSource` sirf GET karta hai. URL access logs / proxies me dikh sakta hai (PII). Abhi access log band hai. M3 (memory) me sawal POST se bhejna aur stream ko id se kholna dobara dekhna.
  - Streaming ke raaste me `RetryTemplate` nahi hai (`OllamaChatModel.internalStream`), aur errors raw `WebClient` exceptions ke roop me aate hain (`NonTransientAiException` nahi). Ek retry ke liye bhi stream me koi automatic chhoot nahi hai.

## ADR-010: API errors ek global `@RestControllerAdvice` me, AI exceptions ke liye 503 / 502
- **Date:** 2026-12-31
- **Milestone:** M1 (Part 2)
- **Context:** Part 1 me sirf `ChatController` me `ResourceAccessException` → 503 handler tha. Spring AI ke exceptions (jaise galat model naam → `NonTransientAiException`) 500 bante the, aur unhandled 500 purane Boot error format me aata tha, ProblemDetail me nahi. Aage aur controllers aayenge (orders, tickets), aur sabko ek jaisa error format chahiye.
- **Options:** (a) Har controller me apna `@ExceptionHandler`; (b) Global `@RestControllerAdvice`, plain; (c) Global `@RestControllerAdvice` jo `ResponseEntityExceptionHandler` extend kare.
- **Decision:** (c). `web/ApiExceptionHandler`. Har error body RFC 9457 ProblemDetail me jaata hai:
  - `ResourceAccessException` (Ollama tak pahunch nahi, `call()` me retries ke baad) → **503**
  - `TransientAiException` (overloaded, 5xx, baad me chal sakta hai) → **503**
  - `NonTransientAiException` (model nahi mila, bad request: retry se kuch nahi badlega) → **502**
  - Baaki sab `Exception` → **500**. Response me generic message, stack trace sirf log me.
- **Kyun:**
  - (a) me har naye controller me copy-paste hota.
  - (b) me humara `Exception` catch-all validation 400, 404, 405 ko bhi 500 bana deta. Saath hi Boot ka built-in `ProblemDetailsExceptionHandler` `@ConditionalOnMissingBean(ResponseEntityExceptionHandler.class)` hai (Boot 4.2 jar me check kiya). (c) me Boot ka handler peeche hat jaata hai, Spring ke apne exceptions base class sahi status ke saath sambhalti hai, aur ek hi advice me sabse close matching exception type jeet-ta hai.
  - `NonTransientAiException` pe 502, 503 nahi: galti upstream (model / humari config) ki hai, customer ki nahi, aur "thodi der baad try karo" se theek nahi hogi. Isliye ise `error` level pe log karte hain, taaki alert ho.
  - Response me kabhi exception message nahi jaata (andar ki details, URL, model naam leak na hon). Test `chatReturns500WithoutLeakingExceptionMessage` ye check karta hai.
  - Trade-off: streaming errors yahan nahi aate (wo `error` SSE event banate hain, ADR-009), to error handling do jagah hai. `spring.mvc.problemdetails.enabled=true` ab bekaar tha (humara advice uski jagah le leta hai), isliye 31/12/2026 ko hata diya; tests green. Aage koi `@ResponseStatus` wali custom exception banai, to catch-all use 500 bana dega. Tab use yahan alag handler dena hoga.

## ADR-011: Ticket priority server `issueType` se calculate karega, LLM nahi
- **Date:** 2027-01-02
- **Milestone:** M2
- **Context:** User ke spec draft me `priority` LLM ke nikaale fields me tha, bina kisi rule ke. Chhota model same problem pe likhne ke tareeke se alag priority deta (gusse wala message HIGH), jo DESIGN Rule 2 ke khilaf hai, aur jiska test bhi nahi ho sakta.
- **Options:** (a) LLM bhare, prompt me rules ke saath; (b) server code me `issueType` se calculate kare; (c) M2 me `priority` hata do
- **Decision:** (b). `TicketPriorityPolicy`: NOT_DELIVERED → HIGH; DAMAGED, WRONG_ITEM, REFUND_REQUEST → MEDIUM; OTHER → LOW. `Ticket` ke constructor me `priority` parameter hi nahi hai.
- **Kyun:** Jo cheez code se pakki tay ho sakti hai, wo LLM ko nahi deni. Hamesha same jawab, unit test ho sakta hai, tone/sentiment ka asar nahi. `switch` bina `default`: naya `IssueType` bina priority ke compile nahi hoga. Trade-off: message ki urgency ("kal shaadi hai") rule nahi pakadta; zaroorat ho to aage order amount ya dates jaise server data se rule badhao, LLM se nahi.

## ADR-012: Structured output ke liye apna validation-retry loop (feedback ke saath, max 3 calls)
- **Date:** 2027-01-02
- **Milestone:** M2
- **Context:** `.entity(TicketDraft.class)` galat enum / toote JSON pe `JacksonException` phenkta hai aur Bean Validation (`@NotBlank`, `@Size`) chalata hi nahi (Spring AI 2.1.0, tests se confirm). ADR-006 wala `spring.ai.retry` sirf transport failures ke liye hai.
- **Options:** (a) koi retry nahi, pehli galti pe error; (b) wahi prompt dobara bhejo; (c) apna loop: raw text → `BeanOutputConverter.convert()` → `Validator`, galat ho to model ka pichhla jawab + problems baatcheet me bhej ke retry; (d) Spring AI ka built-in `StructuredOutputValidationAdvisor`
- **Decision:** (c), `TicketExtractor` me. Max 3 calls (1 + 2 retry). Cap ke baad `TicketExtractionException` → 502, kuch save nahi. Sirf parse, khaali jawab aur validation violations retry hote hain; transport errors seedha bahar.
- **Kyun:** (b) temperature 0 pe bekaar hai: same prompt, same galti. Retry isliye kaam karta hai kyunki prompt badalta hai. (d) sirf JSON Schema check karta hai (Bean Validation nahi), aur Advisor M3 ka concept hai; M3 me compare karna. Transport errors pakadte to ADR-006 ke 2 attempts × 3 = 6 calls aur lamba intezaar. `orderId = null` valid hai, to info na ho to retry nahi hota. Logs aur exception me sirf field naam, customer text ya model ka jawab nahi (PII). Trade-off: worst case ~3 calls × ~3.3 s ≈ 10 s; `.entity()` ki simplicity gayi aur format instructions (`getFormat()`) khud jodni padti hain.

## ADR-013: Ticket idempotency: per-customer key, pehle lookup, phir UNIQUE constraint; LLM call transaction ke bahar
- **Date:** 2027-01-02
- **Milestone:** M2
- **Context:** Same message do baar (double click) se do tickets nahi banne chahiye. LLM call 3-10 s leti hai.
- **Options:** (a) client `X-Idempotency-Key` + DB `UNIQUE (customer_id, idempotency_key)`; (b) server `(customer, message hash, time window)` se dedupe; (c) kuch nahi. Transaction ke liye: poora `create()` `@Transactional`, ya har repository call ka chhota transaction.
- **Decision:** (a), key required (1-100 chars), per customer. Flow: lookup → mila to same message pe 200 / alag pe 409 (LLM call nahi) → `extract()` kisi transaction ke bahar → `saveAndFlush`. Insert pe `DataIntegrityViolationException` aaye to winner dobara dhoondh ke wahi lautao; winner na mile to rethrow. `TicketService` jaan-boojh ke `@Transactional` nahi.
- **Kyun:** Lookup akele race nahi rok sakta (do requests ek saath uske paar nikal jaati hain); sirf DB constraint guarantee deta hai. Test (`CyclicBarrier`) aur asli app (2 parallel curl) dono me race path chala: 201 + 200, 1 row. LLM call transaction me hoti to har request seconds tak pooled connection pakadti (default pool 10). Postgres me fail hue statement ke baad transaction aborted ho jaata hai, to `@Transactional` ke andar catch ke baad lookup bhi nahi chalta. Alag message pe 409, kyunki purana ticket chupchaap lautane se naya complaint gum ho jaata. Trade-off: race me dono requests LLM call karti hain (ticket ek hi). M5 refund me paisa judega: wahan `PENDING` row pehle ya lock socho.

## ADR-014: LLM ka nikala `orderId` untrusted hai: customer ka na ho to `null`, request reject nahi
- **Date:** 2027-01-02
- **Milestone:** M2
- **Context:** Model customer ke text se `orderId` padhta hai. Customer 1 "order 2" likh sakta hai jo customer 2 ka hai, ya aisa number jo exist hi nahi karta.
- **Options:** (a) `orderId = null` karke ticket save; (b) request reject (400/404); (c) jaisa aaya waisa save
- **Decision:** (a). `OrderRepository.findByIdAndCustomerId`; na mile to `null` aur info log (order id nahi).
- **Kyun:** (c) doosre customer ka order ticket pe daal deta (CLAUDE.md rule). (b) ka alag error bata deta ki kaunse order ids exist karte hain (enumeration), aur complaint phir bhi asli hai. Trade-off (manual check me dikha): `summary` me customer ka likha "order 2" reh jaata hai jabki `orderId` null hai. Data leak nahi (customer ka apna text hai), par ticket ulta-pulta dikhta hai; owner view / M2.5 me tay karna.
