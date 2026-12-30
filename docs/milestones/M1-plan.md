# M1: Basic support chat: plan (Part 1: non-streaming, Part 2: streaming)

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
- → ADR-005 (decisions.md)

## Progress (28/12/2026 ko session ruka: Part 1 done)
- ✅ Step 1: Open questions + plan
- ✅ Step 2: `ChatClient` bean: `chat/DukaanDostChatConfiguration.java` (`defaultSystem` + inline system prompt v1)
- ✅ Step 3: `chat/ChatService.java`: `chat(String)` → `.prompt().user(...).call().content()`
  - Extra `;` cleanup ho gaya
- ✅ Step 4 (Claude): `store/StoreProperties`, `chat/ChatRequest`, `chat/ChatReply`, `chat/ChatController` (`POST /api/chat`: 400 / 503)
  - `spring.ai.retry.*` chhota kiya: default retry (10 attempts, backoff x5) Ollama band hone pe request ~1.5 ghanta latka deta. Ab 503 ~3 s me. → ADR-006 (decisions.md)
  - `spring.mvc.problemdetails.enabled=true`: Spring ke errors bhi RFC 9457 ProblemDetail format me
- ✅ Step 5: curl se v1 prompt test kiya (neeche observations)
- ✅ Step 6 (user), 28/12/2026: system prompt v2 → v3 (4 rounds), `src/main/resources/prompts/support-system.st` me, `@Value("classpath:...") Resource` + `defaultSystem(Resource)` se wired. Observations aur known limitations neeche. Iteration yahin roka: `qwen2.5:7b` ki limit pe pahunch gaye (ek fix, doosri cheez bigadti hai).
  - Is ek baar ke liye CLAUDE.md rule ka exception tha: v2 ka draft Claude ne chat me likha, user ne apne badlaav ke saath file me type kiya.
  - Chhote cleanup baaki: config me purana `CHAT_SYSTEM_PROMPT` constant hatana hai (ab use nahi hota), `@Value(...)Resource` ke beech space. Prompt me language rules do jagah hain (Role ke neeche + `# Language and style`).
- ✅ Step 7, 28/12/2026: PromptTemplate. Prompt me `{storeName}` (examples ke andar bhi) aur `{tone}`; config me `defaultSystem(system -> system.text(resource).param("storeName", ...).param("tone", ...))`, values `StoreProperties` se.
  - User ke kehne pe ye code bhi Claude ne likha (CLAUDE.md learning-mode rule ka ek baar ka exception). TODO (user): lambda wali lines khud dobara type karke samajhna.
  - Acceptance ✅: default → "Desi Threads"; `DUKAANDOST_STORE_NAME="Ghar Ka Ghee"` (code change nahi) → "Ghar Ka Ghee ka support assistant"
  - Validation ✅: prompt me `{ownerName}` bina value ke → `IllegalStateException: Not all variables were replaced... [ownerName]`, prompt model tak nahi gaya
  - Seekh: variables har request pe render hote hain, isliye ye galti startup pe nahi, pehli chat request pe 500 banti hai (startup pe pakadna ho to bean banate waqt ek baar render karke check; Part 2 error handling ke saath socho)
  - Seekh: `-Dspring-boot.run.arguments="--x=Ghar Ka Ghee"` space pe toot jaata hai (sirf "Ghar" pahuncha); env var `DUKAANDOST_STORE_NAME` (relaxed binding) se poora naam aaya
- 🔄 Step 8 (user), 28/12/2026: temperature experiment chal gaya (results neeche). Temperature `spring.ai.ollama.chat.temperature` property se (code me `defaultOptions` try kiya, lambda se compile error: `ChatOptions.Builder` functional interface nahi, builder object chahiye; phir property wala raasta chuna). Runs env var `SPRING_AI_OLLAMA_CHAT_TEMPERATURE` se.
  - Baaki (user): `application.properties` me final temperature chunna (✅ 0.2, ADR-008; 0.4 wala ADR-007 superseded), learnings.md me nateeja apne shabdon me, ADR-007 (support chat ke liye low temperature) draft karna ya Claude se karwana
- ✅ Learnings: `docs/learnings.md` me M1 Part 1 section (Claude draft, user ke kehne pe; baad me apne shabdon me likhna)
- ⏭️ **Agla: M1 Part 2 (naya session):** pehle plan do. Scope: streaming `GET /api/chat/stream` (`Flux` → SSE, named `error` event), `index.html`, TTFT logging, client disconnect pe cancel, mocked `ChatModel` ke saath controller test, `@RestControllerAdvice` (`NonTransientAiException` → 502/503, `TransientAiException` → 503, unhandled bhi ProblemDetail me)
- ✅ **M1 Part 2 (30–31/12/2026): done.** Commits `9f90d00`, `b1cce8b`, `bb36d2c` (ADR-009, ADR-010), `41e2c97`. Contract: `ChatService#stream(String): Flux<String>`
  1. `ChatService.stream()`: `.stream().content()` (**user** ✍️) ✅ reviewed
  2. `GET /api/chat/stream`: `Flux<ServerSentEvent<ChatChunk>>`, events `token` (JSON-wrapped, reason step 5 me) / `done` / `error`; TTFT + cancel logging; `spring.mvc.async.request-timeout` (Claude) ✅ curl se verify: word-by-word, TTFT cold 14.7 s / warm ~0.1–0.2 s, 1 s pe cancel → Ollama log me request 1.11 s (poora jawab 9.88 s)
  3. `@RestControllerAdvice`: `ResourceAccessException`/`TransientAiException` → 503, `NonTransientAiException` → 502, baaki → 500 ProblemDetail (Claude) ✅ `web/ApiExceptionHandler` (extends `ResponseEntityExceptionHandler`, Boot ka handler back off). Galat model naam → POST 502, stream `error` event (stream me raw `WebClientResponseException$NotFound` aata hai, `NonTransientAiException` nahi)
  4. `static/index.html`: `EventSource`, `done` pe `close()` (warna auto-reconnect = same sawal dobara LLM ko), Stop button (Claude) ✅ user ne browser me dekha. Server ka `error` event aur EventSource ka built-in `error` ek hi listener me aate hain: `event.data` hai to server ka, nahi to connection fail
  5. `ChatControllerTest`: `@WebMvcTest` + `@MockitoBean ChatModel` (Claude scaffolding, user review) ✅ 9 tests, `./mvnw test` 12/12 green. Mock pe `getOptions()` stub zaroori (ChatClient `getOptions().mutate()` call karta hai). Correction: Spring MVC `data: ` khud space ke saath likhta hai, to raw token ka space bhi bach jaata; JSON wrap phir bhi rakha (format-independent, aage fields)
  6. ✅ Manual verify (dono): browser me word-by-word; ✅ Stop aur tab band dono pe `cancelled by client` + `ended (cancel)` (31/12/2026, TTFT 11.2 s cold, keep_alive 5 min ke baad model unload); ✅ Ollama band → page pe error bubble
  7. ✅ learnings.md M1 Part 2 section, Inf#1 + AI#22 (Claude draft, user ke kehne pe; baad me apne shabdon me likhna)
  - Note: streaming path me `RetryTemplate` nahi hai (`OllamaChatModel.internalStream`), Ollama band pe stream me shayad `WebClientRequestException` (andaaza, log me verify nahi kiya)
- ✅ M1 acceptance criteria saare verify (`M1-basic-chat.md` me tick)
- ⏭️ **Agla: M1 close-out (naya session)**
  1. ✅ Trivial cleanup (Claude, 31/12/2026, naye "trivial khud karo" rule se): `CHAT_SYSTEM_PROMPT` hataya, `@Value(...) Resource` space, `ChatService` formatting, `spring.mvc.problemdetails.enabled` hataya (ADR-010). User ne bhi kiya: lambda lines retype (same result), duplicate language rules hataye (`ca82d29`, Role wale hataye, `# Language and style` rakha; 6-sawal behaviour check nahi chala)
  2. Optional: Ollama band karke stream log me exception ka naam dekhna (`WebClientRequestException`?), aur `POST /api/chat` → 503 ~3 s
  3. User: `git diff main...m1-basic-chat` khud padhna; learnings M1 Part 1 + Part 2 apne shabdon me
  4. ✅ (31/12/2026, 12/12 green, `m1` tag; merge user karega) `./mvnw test` green → `ROADMAP.md` me M1 `[x]`, `M1-basic-chat.md` Done checklist, `git tag m1`, `main` me merge (PR abhi nahi, user ne roka)
  5. Phir M2 (Message → Ticket): spec user khud `_TEMPLATE.md` se likhega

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

### Step 6: v3 rounds (28/12/2026, har round me wahi 6 sawal x 2)
| Round | Badlaav | Kya hua |
|---|---|---|
| v3.1 | accessories (bags) add; language rules Role ke neeche copy; "examples ki language copy mat karo" rule; naya Hinglish example (oracle stock price) | ✅ bags "Yes". ❌ "Mera order kahan hai?" ab bhi English (English order example ka copy). Refund pe "contact our support team" (nakli raasta). Shaadi pe sherwani, lehenga, jewelry invent. Ek saath kai badlaav, to kiska kya asar, pata nahi chala |
| v3.2 | sirf English example "Where is my order #12?" hataya | ✅ "Mera order kahan hai?" Hinglish me. ❌ "#12" ka anchor gaya: "order number do", ek baar **naam/email maanga** (privacy). Refund pe "account mein jaakar dekho" |
| v3.3 | clarify rule sirf products tak; "Never ask customer their personal information" | ✅ naam/email maangna band. ⚠️ order number ab bhi maanga (model ise personal info nahi maanta). Refund pe "account / customer support" wapas |
| v3.4 | rule me "and order number" add | ⚠️ refund pe ab bhi "order number de sakte ho" (dono baar). ❌ English "#12" sawal ka Hinglish jawab; "Hi" wala jawab toota ("mauti madad", "madad kyun chahiye") jabki wo hissa badla hi nahi. ✅ shaadi pe invention nahi (par English) |

Seekh:
- Milta-julta example language bhi tay karta hai; har example ek anchor hai, hatao to wo case bhatakta hai
- Model rule ko shabd-dar-shabd padhta hai: jo rokna hai uska naam likho ("personal info" me order number nahi aata)
- Ek line badalne se poora prompt hilta hai; prompt lines alag-alag switch nahi hain
- Rule likhne se model ki "support assistant" wali aadat ("order number do", "account/support dekho") poori nahi tootti
- Kuch galtiyan prompt se nahi, sampling se hain (Ollama default temperature ~0.8) → step 8

**Known limitations (v3 final, M5 tools/real data se theek honge):**
- Refund pe order number maangta hai aur "account / support" jaisa nakli raasta batata hai
- Language kabhi ulti ho jaati hai (English sawal → Hinglish), Hinglish kabhi toota
- Khule sawal (shaadi) ka jawab English me

### Step 8: temperature experiment (28/12/2026, prompt v3 + Step 7 template, har sawal x 2)
| Sawal | 0.0 | 0.7 | 1.2 |
|---|---|---|---|
| Hi, aap kaun ho? | ✅ dono runs bilkul same | ✅ sirf "me/mein" farak | ✅ halka farak |
| Mera order kahan hai? | ✅ same, Hinglish | ✅ same, Hinglish | ✅ thoda alag, Hinglish |
| Where is my order #12? (English) | ⚠️ dono baar Hinglish jawab (same galti) | ⚠️ run 1 English + "provide more details", run 2 Hinglish | ❌ run 1 toota Hinglish; run 2 "delivery team" se updates (invent) |
| Refund kaise milega? | ⚠️ "nahi jaata" (halka toota), same, order number nahi maanga | ⚠️ run 2 "order number de sakte ho" | ❌ run 1 bematlab ("kaafi shabd saari raat par chahiye"); run 2 "refund team se contact" (invent) |
| Do you sell bags? | ✅ same | ✅ | ✅ |
| Shaadi suggest karo | ⚠️ English, invention nahi (sirf asli categories) | ⚠️ English, invention nahi | ❌ English + "jewelry" (invent) |

- 0.0 pe 6/6 sawal ke dono runs bilkul same; 0.7 pe chhote farak; 1.2 pe har baar alag
- Temperature se gayab hui galtiyan (sampling wali): order number maangna, "delivery/refund team" jaisa nakli raasta, jewelry invent, bematlab Hinglish
- 0.0 pe bhi rahi galtiyan (prompt/model wali, ab har baar same, to pakadna/test karna aasan): English sawal → Hinglish ("#12"), shaadi → English, "nahi jaata"
- v3 ki known limitations me se refund wala order number / nakli raasta asal me default temperature (~0.8) ki wajah se tha
- 0.4 (ADR-007 ke liye baad me test): Hi / order / bags theek; par refund pe "customer care se contact" / "order details se contact", "#12" ek baar English + "check on the platform", shaadi pe dono baar "jewelry" → invention 0.0 se zyada, 0.7 jaisa
- 0.2: Hi / order / bags theek; "#12" run 1 me sahi English jawab (pehli baar); refund run 1 toota + "account se check" (invent), run 2 saaf; shaadi English par invention nahi. 12 me 1 invention
- Invention count (12 jawab me): 0.0 → 0, 0.2 → 1, 0.4 → 4, 0.7 → 1-2, 1.2 → 4+ (chhota sample, mote andaaze)
- Support bot ke liye 0.0–0.3 sahi range (0.0 ka nuksaan: har customer ko same, thoda robotic jawab)
- Note: 0.0 pe same jawab sirf local Ollama (batch size 1) ka nateeja. Cloud API pe GPU batching se floating point jodne ka order badalta hai, to temperature 0 pe bhi jawab badal sakta hai. M4.5 evals me exact string match nahi, properties check karo (naam hai, phone nahi, language sahi)

- **Part 2 ke liye note kiya:** `@RestControllerAdvice` me Spring AI ke exceptions: `NonTransientAiException` (jaise model nahi mila, abhi 500 deta hai) → 502/503, `TransientAiException` → 503. Unhandled 500 abhi purane Boot format me aata hai, ProblemDetail me nahi.

Resume prompt: *"CLAUDE.md aur docs/milestones/M1-plan.md padho. M1 Part 2 done hai. Progress section ke 'M1 close-out' list se shuru karo: pehle mere pending chhote kaam ka review (main likhunga, tum sirf batana), phir M1 Done checklist."*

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
