# DukaanDost: Design (HLD)

> ✍️ **Ye file aap khud bharoge.** Har section me 💭 wale sawal guide hain.
> Jaise-jaise milestones aage badhenge, waise-waise sections bharte jao.
> Ek baar me sab bharne ki zaroorat nahi hai. Jo abhi samajh nahi aaya, use `TODO` chhod do.
>
> Bharne ke baad Claude se critique karwao:
> *"DESIGN.md ko senior engineer ki tarah review karo. Kya missing hai, kahan failure ho sakta hai? Code mat likhna."*

---

## 1. Problem
💭 Kiski problem hai? Aaj wo kya karte hain? Usme dikkat kya hai?

TODO

## 2. Users aur use cases
💭 Kaun-kaun use karega? Har user kya karna chahta hai?

| User | Use case |
|---|---|
| Customer | Order kahan hai pooch sake |
| Customer | TODO |
| Store owner | TODO |

## 3. Scope
**In scope (v1):**
- TODO

**Out of scope (abhi nahi):**
- Real payment gateway
- WhatsApp integration
- TODO

## 4. Architecture

```
  Customer (Web chat UI)                Store Owner
          │                          (Claude Desktop / Claude Code)
          ▼                                   │ MCP
  ┌──────────────────────────────┐            ▼
  │   Spring Boot: DukaanDost    │   ┌────────────────────┐
  │                              │   │  MCP Server        │
  │  RateLimit → Cache Advisor   │   │  (owner tools)     │
  │       → Router (intent)      │   └─────────┬──────────┘
  │     ┌────────┼─────────┐     │             │
  │     ▼        ▼         ▼     │             │
  │   RAG     Tools     Human    │             │
  │       → Evaluator → Reply    │             │
  └──────┬───────────┬───────────┘             │
         ▼           ▼                         ▼
     PGVector    Postgres (orders, tickets, chat memory)
                     │
                 RabbitMQ → Daily Report Worker
```

💭 Ye diagram final nahi hai. Jo milestone ban gaya, uske hisaab se update karte raho.

## 5. Components
💭 Har component ki **ek line** me responsibility likho. Agar ek line me nahi aa rahi, to shayad wo do components hain.

| Component | Responsibility | Milestone |
|---|---|---|
| ChatController | Customer ke message lena, streaming response dena | M1 |
| TicketExtractor | Customer ke free-text message se validated `TicketDraft` nikaalna (structured output + validation-retry, max 3 calls) | M2 |
| TicketService | Ticket idempotently banana: customer check, key lookup, extraction, order ownership, save | M2 |
| PolicyRag | TODO | M4 |
| OrderTools | TODO | M5 |
| IntentRouter | TODO | M7 |
| ReplyEvaluator | TODO | M8 |
| OwnerMcpServer | TODO | M9 |

## 6. Data model
💭 Kaunsi tables chahiye? Kaunse fields? Kaunsi cheez kis user ki hai (ownership)?

```
orders(id, customer_id, status, amount, created_at, ...)
tickets(id, customer_id, order_id NULL, idempotency_key, message, issue_type, priority, summary, sentiment, status, created_at,
        UNIQUE (customer_id, idempotency_key))   -- M2, V3; priority code se (ADR-011)
refunds(id, order_id, amount, status, idempotency_key UNIQUE, ...)
TODO
```

## 7. Request flow
💭 Customer ne likha "Mera order 1234 toota hua aaya, refund chahiye". Shuru se aakhir tak kya-kya hota hai? Step by step likho.

1. TODO
2. TODO

## 8. LLM design
💭 Kaunsa model kis kaam ke liye? System prompt kya hai? Kab bada model, kab chhota?

| Kaam | Model | Kyun |
|---|---|---|
| Chat | TODO | TODO |
| Embeddings | TODO | TODO |

## 9. Non-functional requirements
💭 Kitna fast? Kitna sasta? Kya kabhi nahi hona chahiye?

- **Latency:** first token < TODO sec
- **Cost:** per conversation < TODO tokens
- **Security:** user A kabhi user B ka data na dekhe; secrets kabhi LLM tak na jaayein
- **Reliability:** LLM provider down ho to TODO
- **Correctness:** refund kabhi double na ho

## 10. Failure scenarios
💭 Kya-kya galat ho sakta hai? Har ek ke liye plan kya hai? (Ye section interview me sabse zyada kaam aayega.)

| Kya galat hua | Asar | Plan |
|---|---|---|
| LLM ne refund tool 2 baar call kiya | Double refund 💸 | Idempotency key + unique constraint |
| LLM ne customer verify kiye bina refund tool call kiya | Galat account me refund 💸 | Programmatic prerequisite: verified customer ID ke bina tool block (section 12, rule 1) |
| LLM ne limit se bada refund maanga | Policy toot gayi | Code me limit check, escalation pe redirect (section 12, rule 1) |
| Tool timeout aur "order nahi mila" dono ka ek hi error | Agent galat retry ya galat jawab de | Structured `ToolError(category, retryable)`, empty result ko error mat banao |
| Lambi chat me amount/order ID summary me kho gaya | Galat refund amount | "Case facts" block har prompt ke saath |
| Customer ne prompt injection kiya | TODO | TODO |
| Vector DB down | TODO | TODO |
| TODO | TODO | TODO |

## 11. Open questions
- TODO

## 12. Design rules (exam guide se seekhe, inke khilaf mat jaana)

> Ye rules Claude Certified Architect exam guide ke sample sawalon se aaye hain, aur hamara pehla plan inke khilaf tha.
> Har milestone ka design inhi ke hisaab se check karna.

### Rule 1: Zaroori business rules code se enforce karo, prompt se nahi (CCA 1.4, 1.5)
**Pehla plan (galat):** refund ke rules system prompt me likhna ("pehle customer verify karo", "₹2000 se upar mat karo").
**Kyun galat:** LLM prompt ko zyada-tar maanta hai, hamesha nahi. Paise aur identity wale kaam me "zyada-tar" kaafi nahi hai.
**Sahi design:**
- `processRefund` / `lookupOrder` tool tab tak block jab tak `getCustomer` ne verified customer ID na di ho (code me state check)
- Limit se upar ka refund tool call code hi rok de aur escalation flow pe bheje
- Prompt me bhi likho (taaki LLM sahi raasta pakde), lekin **guarantee code ki hai**

| Kaam | Prompt se | Code se |
|---|---|---|
| Tone, style, kaise baat karni hai | ✅ | |
| Kaunsa tool kab use karna hai (guidance) | ✅ | |
| Pehle verify, phir refund | | ✅ |
| Refund limit | | ✅ |
| User A ko User B ka data na mile | | ✅ |

### Rule 2: Escalation saaf criteria se, sentiment ya confidence se nahi (CCA 5.2)
**Pehla plan (galat):** "gussa customer → human", "agent ka confidence kam → human".
**Kyun galat:** gussa hona case ki mushkil ka sign nahi hai, kyunki simple case pe bhi log gusse me hote hain. Aur LLM ka khud bataya confidence score calibrated nahi hota. Wo mushkil case pe bhi confident ho sakta hai.
**Sahi design:** system prompt me explicit criteria + few-shot examples:
- Customer khud human maange → **turant** escalate
- Policy chup hai ya exception chahiye → escalate
- Agent aage nahi badh paa raha → escalate
- Gussa + simple case → pehle solve karne ki offer; customer dobara human maange tab escalate
- Ek naam ke kai customers → aur identifier maango, andaze se mat chuno

`tickets.sentiment` field rakh sakte ho (reports ke liye), lekin escalation ka faisla usse nahi hoga.

### Rule 3: Agent loop model ke signal se khatam ho (CCA 1.1)
**Pehla plan (galat):** "max iterations" ko stop condition banana.
**Kyun galat:** cap se loop beech me kat jayega jab kaam aadha ho, ya bekaar chalta rahega jab kaam ho chuka ho.
**Sahi design:**
- Loop tab khatam jab model aur tool call na maange (kaam pura)
- Max iterations sirf **safety net** hai: hit ho to graceful escalation, aur ise bug maan ke log karo
- Model ke text me "done" jaise shabd dhoondh ke loop rokna bhi galat hai
