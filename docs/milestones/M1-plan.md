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

## Progress (17/12/2026 ko session ruka)
- ✅ Step 1: Open questions + plan
- ✅ Step 2: `ChatClient` bean: `chat/DukaanDostChatConfiguration.java` (`defaultSystem` + inline system prompt v1)
- ✅ Step 3: `chat/ChatService.java`: `chat(String)` → `.prompt().user(...).call().content()`
  - Review me bacha: `chatClient` field ko `private final` banana
- ⏭️ **Agla: Step 4 (Claude):** `StoreProperties`, `ChatRequest`/`ChatReply`, `ChatController` (`POST /api/chat`)
- Phir step 5 (curl), 6 (prompt v2/v3 + `.st` file), 7 (PromptTemplate), 8 (temperature)

Resume prompt: *"CLAUDE.md aur docs/milestones/M1-plan.md padho. Progress section se aage, step 4 se shuru karo."*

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
