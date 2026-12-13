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
| TicketExtractor | TODO | M2 |
| PolicyRag | TODO | M4 |
| OrderTools | TODO | M5 |
| IntentRouter | TODO | M7 |
| ReplyEvaluator | TODO | M8 |
| OwnerMcpServer | TODO | M9 |

## 6. Data model
💭 Kaunsi tables chahiye? Kaunse fields? Kaunsi cheez kis user ki hai (ownership)?

```
orders(id, customer_id, status, amount, created_at, ...)
tickets(id, customer_id, order_id, issue_type, sentiment, status, ...)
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
| Customer ne prompt injection kiya | TODO | TODO |
| Vector DB down | TODO | TODO |
| TODO | TODO | TODO |

## 11. Open questions
- TODO
