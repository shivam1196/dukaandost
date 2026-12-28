# M1: Basic support chat: plan (Part 1: non-streaming)

## Context
M0 done hai (`m0` tag): Postgres + Flyway + seed data, aur native Ollama (`qwen2.5:7b`) ka `OllamaChatModel` bean auto-configure hota hai.
M1 ka goal hai ki customer sawal pooche aur "DukaanDost" store ki tone me jawab de. M1 do sessions me baanta hai:
- **Part 1 (ye plan):** `POST /api/chat`, system prompt, store config, PromptTemplate, temperature experiment
- **Part 2 (agla session):** streaming (`Flux` → SSE), `index.html`, TTFT logging, disconnect pe cancel, controller test (mocked `ChatModel`)

## Open questions ke jawab

**1. `ChatClient` singleton bean ya har request pe naya? → Singleton bean**
- `DefaultChatClient` me sirf ek `final` default-request field hai, aur har `prompt()` uski nayi copy banata hai. Isliye ek instance ko kai requests ek saath safely use kar sakti hain (Spring AI 2.1.0 jar me check kiya).
- `ChatClient.Builder` ka auto-configured bean `@Scope("prototype")` hai, to har injection pe naya builder milta hai. Aage alag-alag `ChatClient` (support, router) bina ek-doosre ko chhede ban sakte hain.

**2. Streaming me error (jaise Ollama band ho) to UI ko kaise pata chalega? → Named SSE `error` event**
- `EventSource` connection tootne pe chupchaap reconnect karta hai. Isliye server `Flux` me error pakad ke `event: error` bhejega, aur page friendly message dikhayega. (Part 2 me)

**3. System prompt code me ya `.st` file me? → `src/main/resources/prompts/support-system.st`**
- Lamba prompt aur uske kai versions file me padhna/diff karna aasan hai. `ChatClient.Builder#defaultSystem(Resource)` file seedha leta hai.
- `{storeName}` jaise variables StringTemplate syntax se aate hain (PromptTemplate, step 7). M10 ke prompt versioning me bhi kaam aayega.
- → ADR-005 suggest karunga.

## Progress (23/12/2026 ko session ruka)
- ✅ Step 1: Open questions + plan
- ✅ Step 2: `ChatClient` bean: `chat/DukaanDostChatConfiguration.java` (`defaultSystem` + inline system prompt v1)
- ✅ Step 3: `chat/ChatService.java`: `chat(String)` → `.prompt().user(...).call().content()`
  - Extra `;` cleanup ho gaya
- ✅ Step 4 (Claude): `store/StoreProperties`, `chat/ChatRequest`, `chat/ChatReply`, `chat/ChatController` (`POST /api/chat`: 400 / 503)
  - `spring.ai.retry.*` chhota kiya: default retry (10 attempts, backoff x5) Ollama band hone pe request ~1.5 ghanta latka deta. Ab 503 ~3 s me. → ADR-005 suggest karna hai
  - `spring.mvc.problemdetails.enabled=true`: Spring ke errors bhi RFC 9457 ProblemDetail format me
- ✅ Step 5: curl se v1 prompt test kiya (neeche observations)
- 🔄 Step 6 (user), 28/12/2026: system prompt v2 ban gaya, `src/main/resources/prompts/support-system.st` me, aur `@Value("classpath:...") Resource` + `defaultSystem(Resource)` se wire ho gaya. v2 tested (neeche observations).
  - Is ek baar ke liye CLAUDE.md rule ka exception tha: v2 ka draft Claude ne chat me likha, user ne apne badlaav ke saath file me type kiya.
  - Chhote cleanup baaki: config me purana `CHAT_SYSTEM_PROMPT` constant hatana hai (ab use nahi hota), `@Value(...)Resource` ke beech space.
- ⏭️ **Agla: v3 (user):** ek baar me ek hi badlaav, har badlaav ke baad wahi 6 sawal dobara. Order: 1) language, 2) accessories category, 3) refund wala jhootha vaada
- Phir step 7 (PromptTemplate, `{storeName}`), 8 (temperature)

### Step 5: v1 prompt ke observations (v2 se compare karne ke liye)
Sawal (har ek 2 baar): "Hi, aap kaun ho?", "Mera order kahan hai?", "Where is my order #12?"
- ❌ Store ka naam "Dukaandost" aaya, config wala "Desi Threads" nahi (prompt me hardcoded; step 7 me theek hoga)
- ❌ Model ne khud ko "Nikita" naam de diya (prompt me assistant ki pehchaan nahi)
- ⚠️ Order status invent nahi kiya, par "Dukaandost account", "login", "My Orders section", "complaint bheji jayegi" jaise features bana diye
- ❌ Toota Hinglish ("Mera pareshan!", "yard karna hain", "konto"), Hinglish sawal ka English jawab, pehle ek baar Chinese bhi
- ⚠️ "I don't know." literal copy, phir bhi baat jaari
- 🎲 Same sawal pe alag jawab (temperature, step 8)
- ⏱️ Pehla jawab ~9.7 s (model load), baaki 2–5 s

### Step 6: v2 prompt ke observations (28/12/2026)
Prompt: `src/main/resources/prompts/support-system.st` (sections: Role, can help, cannot help + kya bolna hai, Language and style, Rules, 6 examples: 3 Hinglish + 3 English).
Sawal (har ek 2 baar): v1 wale 3, aur 3 naye jinke examples prompt me nahi hain: "Refund kaise milega?", "Do you sell bags?", "Mujhe shaadi ke liye kuch suggest karo"

| Sawal | v2 jawab | |
|---|---|---|
| Hi, aap kaun ho? | "Namaste! Main Guide hu, Desi Threads ka support assistant..." (dono baar same, example copy) | ✅ |
| Mera order kahan hai? | "I can't check order details here yet. Please keep your order number handy." | ⚠️ sahi baat, par English me |
| Where is my order #12? | "I can't check order details here yet..." | ✅ |
| Refund kaise milega? | "...share your order number so I can assist you better" | ⚠️ English + jhootha vaada |
| Do you sell bags? | "No, we don't sell bags." (seed me Jute Tote Bag hai) | ❌ galat |
| Shaadi ke liye suggest karo | "kurta and saree sections... variety of styles and fabrics... accessories" | ⚠️ English + thoda invent |

- ✅ v1 se bada sudhaar: sahi store naam, koi nakli naam nahi, Chinese nahi, "My Orders section" jaise nakli features nahi, jawab lagbhag deterministic
- ❌ Language rule fail: 4 Hinglish sawal me se 3 ka jawab English me. "Mera order kahan hai?" ka exact Hinglish example hone ke bawajood. Shayad English instructions aur milta-julta English example ("Where is my order #12?") zyada pull karte hain.
- ❌ Jo prompt me nahi likha, model ke liye exist nahi karta: accessories list me nahi thi, to "bags nahi bechte" bol diya
- ⚠️ Do rules ka takraav: "ask one short question" + "can't check orders" milke "order number do, main madad karunga" ban gaya (vaada jo pura nahi ho sakta)
- 💡 Example wale sawal shabd-dar-shabd copy hote hain; asli test naye sawalon se hota hai

- **Part 2 ke liye note kiya:** `@RestControllerAdvice` me Spring AI ke exceptions: `NonTransientAiException` (jaise model nahi mila, abhi 500 deta hai) → 502/503, `TransientAiException` → 503. Unhandled 500 abhi purane Boot format me aata hai, ProblemDetail me nahi.

Resume prompt: *"CLAUDE.md aur docs/milestones/M1-plan.md padho. Progress section se aage, agle step se shuru karo."*

Setup notes:
- IntelliJ 2025.2 me Maven home **"Bundled (Maven 3)"** pe set hai, kyunki wrapper wale Maven 3.10.3 ke saath import fail hota tha (`Guice ... ArtifactHandlerManager`). Terminal me `./mvnw` normal chalta hai.

## Aaj ke steps

| # | Kaam | Kaun |
|---|---|---|
| 1 | Open questions + ye plan | Claude ✅ |
| 2 | `ChatClient` bean: `ChatClient.Builder` → `defaultSystem(...)` → `build()` | **Main khud likhunga** ✍️ |
| 3 | `ChatService.chat(String)`: `.prompt().user(...).call().content()` | **Main khud likhunga** ✍️ |
| 4 | `StoreProperties` + `ChatController` (`POST /api/chat`) | Claude 🤖 |
| 5 | curl se pehli baat-cheet: "Hi, aap kaun ho?", "Mera order kahan hai?" | Dono |
| 6 | System prompt v1 → v2 → v3 | **Main khud likhunga** ✍️ |
| 7 | PromptTemplate concept (Claude samjhayega), store name config se prompt me | **Main khud likhunga** ✍️ |
| 8 | Experiment: temperature 0.0 vs 0.7 vs 1.2 | **Main** |

## Claude likhega (step 4)

**`store/StoreProperties.java`**
- Record, `@ConfigurationProperties(prefix = "dukaandost.store")` + `@Validated`
- Fields: `name` (`@NotBlank`, khaali ho to app start fail), `tone`
- Main class pe `@ConfigurationPropertiesScan`
- `application.properties`: example values (`dukaandost.store.name`, `dukaandost.store.tone`). Ye app config hai, Ollama config nahi.

**`chat/` package**
- `ChatRequest` record: `message` (`@NotBlank`, `@Size(max = 2000)`)
- `ChatReply` record: `reply`. Naam `ChatResponse` nahi, kyunki Spring AI me `org.springframework.ai.chat.model.ChatResponse` pehle se hai.
- `ChatController`: `POST /api/chat` → `@Valid` → `chatService.chat(message)`
  - Khaali/bahut lamba message → **400**
  - Ollama band → **503** saaf message ke saath
  - Log: latency aur reply ki length. Customer ka message log **nahi** hoga (PII).

**Contract:** controller sirf `ChatService#chat(String message): String` call karega. `ChatService` aur `ChatClient` bean user likhega.

## Verification
- Ollama chalte hue: `curl -X POST localhost:8080/api/chat -H 'Content-Type: application/json' -d '{"message":"Hi, aap kaun ho?"}'` → jawab me store ka naam
- `{"message":""}` → 400
- Ollama band karke same request → 503
- `./mvnw test` → M0 ke tests ab bhi green
- Acceptance (Part 1): store name jawab me aaye; "Mera order kahan hai?" pe jhooth na bole; config me naam badlo to naya naam aaye (bina code change)
