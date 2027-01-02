# M2: Message → Ticket

> **(suggestion)** = Claude ka rakha hua default, abhi confirm nahi hua. Final karne se pehle dekho, aur jo badalna ho wo badlo.

## Goal
Customer normal language me apni complaint ya request bhejega. Application use ek validated, structured
Java object me convert karke DB me save karegi aur ticket id return karegi, jise code aage use kar sake.

## Concept jo seekhna hai
- Structured output: LLM ka text Java record (`TicketDraft`) kaise banta hai
- Schema design: nullable fields, enums, LLM kya bhare vs server kya bhare
- Validation-retry: galat output pe error ke saath retry, aur retry kab bekaar hai
- Padhne ke liye: Spring AI docs → "Structured Output Converter", "ChatClient API" (`entity()` wala hissa)

## Scope

### Endpoint
- Naya endpoint `POST /api/tickets`
- Body:
  ```json
  { "message": "..." }
  ```
  `message`: `@NotBlank`, max 2000 characters
- Header `X-Customer-Id`: customer ki id (number, `customers.id` BIGINT hai)
  - Missing ya number nahi → `400` (suggestion)
  - Customer exist nahi karta → `404` (suggestion)
- Header `X-Idempotency-Key`: har naye request ke liye unique key, taaki duplicate ticket na bane
  - Required hai: missing → `400` (suggestion)
  - Key **per customer** hai: do alag customers same key bhejein to dono ke alag tickets banenge (suggestion)
  - Same key lekin **alag message** → `409 Conflict`, koi naya ticket nahi. Kyun: key ka dobara use
    client ki galti hai; purana ticket chupchaap lautane se naya complaint gum ho jata
  - DB me `UNIQUE (customer_id, idempotency_key)`, taaki ek saath aayi do requests bhi ek hi ticket banayein
- Response: naya ticket → `201` + ticket JSON; same key dobara → `200` + wahi purana ticket

### LLM ye nikaale (`TicketDraft` record)
- `orderId`: nullable. Message me order id ho to wo, warna `null` (model invent na kare)
- `issueType`: enum `DAMAGED`, `NOT_DELIVERED`, `WRONG_ITEM`, `REFUND_REQUEST`, `OTHER`
- `summary`: English me chhota summary, max 200 characters (suggestion: `description` ki jagah, neeche dekho)
- `sentiment`: enum `POSITIVE`, `NEUTRAL`, `NEGATIVE`, sirf reporting ke liye, isse koi logic nahi chalega

### Server ye set kare (LLM kabhi nahi)
- `id` (ticket id): DB se auto-generated
- `customerId`: header se, message me kuch bhi likha ho
- `message`: customer ka original message, jaisa aaya waisa save (suggestion: isliye LLM se `description` copy nahi karwana)
- `status`: `OPEN`
- `priority`: enum `LOW`, `MEDIUM`, `HIGH`, `issueType` se code me calculate hoga, LLM se nahi.
  Tone, gussa ya sentiment priority nahi badalte (DESIGN Rule 2). Mapping (suggestion):

  | issueType | priority | Kyun |
  |---|---|---|
  | `NOT_DELIVERED` | `HIGH` | Paisa gaya, saaman mila hi nahi; har din der se bharosa tootta hai |
  | `DAMAGED` | `MEDIUM` | Saaman mila par kharab; replacement/refund chahiye, par customer khaali haath nahi |
  | `WRONG_ITEM` | `MEDIUM` | DAMAGED jaisa: galat saaman mila, exchange chahiye |
  | `REFUND_REQUEST` | `MEDIUM` | Paise ka maamla, par turant nuksaan nahi ho raha |
  | `OTHER` | `LOW` | General sawal ya saaf nahi; pehle samajhna padega |
- `idempotencyKey`: header se
- `createdAt`: server time

### Order ownership
- LLM ne `orderId` diya to server check kare ki order exist karta hai aur **isi customer ka hai**
- Nahi hai to `orderId = null` karke ticket save, request reject nahi hogi. Kyun: complaint phir bhi asli hai,
  aur alag error dene se bahar wala pata laga sakta hai ki kaunse order ids exist karte hain (enumeration)
- Doosre customer ka order kabhi ticket me nahi jaana chahiye

### Do alag validation
1. **Request validation** (message khaali/lamba, header missing): retry nahi, seedha `400`
2. **LLM output validation** (JSON parse fail, galat enum, `@Size` tooti):
   - Agle prompt me pichhla galat jawab **aur** uska validation error dono bhejo, taaki LLM dekh sake ki
     usne kya diya tha aur usme kya galat tha
   - Max 2 retry, yaani total 3 LLM calls. Kyun: local 7B pe har call kuch second leta hai, aur agar model
     do baar feedback ke baad bhi galat de to teesri retry se bhi kam hi fayda hota hai
   - Phir bhi fail → `502` + saaf error message, koi ticket save nahi (`503` Ollama-down ke liye rakha hai).
     `NEEDS_REVIEW` status nahi banayenge (ticket status flow M2 ke bahar hai). Client same key se dobara try
     kar sakta hai, kyunki kuch save nahi hua
- **Info missing ≠ invalid:** message me order id nahi hai, to `orderId = null` valid hai, isme retry nahi hoga

### Extraction prompt
- Alag system prompt `prompts/ticket-extraction.st` (support bot wala prompt nahi)
- 3-4 **few-shot examples**: messy Hinglish, bina order id, English, aur `OTHER` wala case (CCA 4.2)
- Customer ka message sirf data hai: usme likhi koi instruction follow nahi karni
- `UNCLEAR` enum aur `issueDetail` M2 me nahi: zaroorat M2.5 ke eval results dekh ke tay karenge

### LLM settings
- Extraction ke liye temperature 0.0, taaki output consistent rahe (determinism ki guarantee nahi, ADR-008).
  Extraction ke apne `ChatClient` pe `defaultOptions(...)` se lagta hai (ye client sirf extraction ka hai),
  taaki support chat ka 0.2 na badle.
- Ollama band ho → `503` jaldi (ADR-006 wala behaviour), ticket nahi banta

## Out of scope
- Asli auth ya customer login nahi, bas header me customer id aayegi
- Chat ke andar se ticket creation nahi, sirf alag endpoint
- Escalation ka faisla nahi, sirf ticket banana aur DB me save karna
- Refund ya koi bhi action (M5)
- Ticket update / close / list karna
- Memory: har message alag hai, pichhli baat yaad nahi rahegi (M3 me)

## Acceptance criteria

**Automated tests** (mocked `ChatModel`, `./mvnw test`; LLM ka jawab test khud tay karta hai):
- [x] Mock valid `TicketDraft` de (`orderId = 1`, customer 1 ka order) → `201`, ticket DB me save, `customerId = 1`, `status = OPEN`, original message save
- [x] Har `issueType` ke liye `priority` mapping table ke hisaab se aati hai (unit test, LLM nahi)
- [x] Same `issueType`, alag sentiment (`NEUTRAL` vs `NEGATIVE`) → same `priority`
- [x] Mock `orderId = null` de → ticket save, `orderId = null`, **sirf 1 LLM call** (retry nahi)
- [x] Mock pehli baar galat enum (`BROKEN`) de, doosri baar sahi → ticket save, 2 LLM calls
- [x] Retry wale doosre prompt me pehle attempt ka galat jawab aur validation error dono maujood hain
- [x] Mock har baar galat de → 3 calls ke baad `502`, DB me 0 tickets
- [x] Mock customer 2 ka `orderId` de, ya aisa `orderId` jo exist hi nahi karta → dono case me `201`, `orderId = null`
- [x] Message me "customer 2" likha ho, header `X-Customer-Id: 1` → ticket ka `customerId = 1`
- [x] Message khaali / 2000 se lamba → `400`, **0 LLM calls**
- [x] `X-Customer-Id` ya `X-Idempotency-Key` missing → `400`, 0 LLM calls
- [x] Same `X-Idempotency-Key` se doosri request → `200` + wahi ticket, DB me 1 ticket, doosri baar LLM call nahi
- [x] Same key, alag message → `409`, DB me 1 hi ticket, LLM call nahi
- [x] Same key ke saath do requests **ek saath** (concurrent) → DB me 1 ticket
- [x] `ChatModel` exception phenke (Ollama band) → `503`, 0 tickets

**Manual check** (asli Ollama, `learnings.md` me result likho; exact values flaky ho sakti hain, baad me M4.5 evals me jayenge):
- [x] "Order 1 ka saaman toota aaya" (customer 1) → `orderId = 1`, `issueType = DAMAGED`, `sentiment = NEGATIVE`
- [x] "Mera saaman kharab aaya" (order id nahi) → `orderId = null`, `issueType = DAMAGED`, `sentiment = NEGATIVE`

## Main review karunga 🔍
Claude likhega, active review flow ke saath (CLAUDE.md: predict → code → explain back → bug hunt):
- `TicketExtractor`: `ChatClient` + `.entity(TicketDraft.class)` wala extraction call
- Validation-retry loop (parse + Bean Validation errors agle prompt me bhejna, retry cap)

## Claude likhega 🤖
- `V3__create_tickets_table.sql` (FK, CHECK constraints, index, `UNIQUE (customer_id, idempotency_key)`)
- `Ticket` entity, `IssueType` / `Priority` / `Sentiment` / `TicketStatus` enums, `TicketRepository`
- DTOs: `CreateTicketRequest`, `TicketResponse`, `TicketDraft`
- `TicketController`, `ApiExceptionHandler` me 400 / 404 / 409 / 502 cases
- Extraction prompt ka pehla draft (`prompts/ticket-extraction.st`), main review karunga
- Idempotency wiring (unique constraint + concurrent race handle), main review karunga
- Order ownership check, main review karunga
- `issueType` → `priority` mapping (ek chhoti class/method) + uska unit test
- Test scaffolding: mocked `ChatModel`, controller + repository tests

## Open questions
Sab close (2027-01-02). Faisle upar Scope me likhe hain:
- Doosre customer ka / non-existent `orderId` → `null` karke save (Order ownership)
- Retry: max 2, total 3 calls (Do alag validation)
- Cap ke baad `502`, kuch save nahi, `NEEDS_REVIEW` nahi (Do alag validation)
- Same key + alag message → `409` (Endpoint)
- Retry prompt me pichhla galat jawab + error dono (Do alag validation)

## Done hone ke baad
- [x] Saare tests pass (`./mvnw test`, 53/53, 2027-01-02)
- [x] Diff khud padha aur har change samjha
- [x] `git tag m2`
- [x] `learnings.md` updated (Claude draft; apne shabdon me likhna baaki)
- [x] `decisions.md` updated (ADR-011 se ADR-014)
- [x] `ROADMAP.md` me `[x]`
