# M1: Basic support chat + streaming

## Goal
Customer ek chat window me sawal pooche aur AI "DukaanDost" ki tone me jawab de, word-by-word streaming ke saath.

## Concept jo seekhna hai
- `ChatModel` vs `ChatClient`: dono kya hain aur `ChatClient` kyun prefer karte hain
- System prompt vs user prompt
- `PromptTemplate`: prompt me variables (store name, customer name)
- Streaming: `.stream().content()` → `Flux<String>` → SSE
- Chat options: temperature ka jawab pe kya asar padta hai
- Padhne ke liye: Spring AI docs → "Chat Client API", "Prompts"

## Scope
- `POST /api/chat`: poora jawab ek baar me
- `GET /api/chat/stream?message=...`: streaming (SSE)
- System prompt: DukaanDost ek friendly support assistant hai jo Hinglish aur English dono samajhta hai, aur jo kuch nahi jaanta wo invent nahi karta
- Store name aur tone config se aaye (`application.properties`)
- Ek simple HTML chat page

## Out of scope
- Memory: abhi har message alag hai, pichhli baat yaad nahi rahegi (M3 me)
- Orders ka data: AI abhi orders nahi dekh sakta (M5 me)
- Policies (M4 me)

## Acceptance criteria
- [x] "Hi, aap kaun ho?" pe jawab me store ka naam aata hai
- [x] Streaming endpoint browser me word-by-word dikhta hai
- [x] "Mera order kahan hai?" pe AI **jhooth nahi bolta**, balki kehta hai ki abhi order check nahi kar sakta
- [x] Store name config me badlo to jawab me naya naam aaye (bina code change ke)
- [x] Ek test jisme `ChatModel` mock ho aur controller ka flow check ho
- [x] Streaming ke beech browser tab band karo, to server pe generation ruk jaaye (logs me dikhe) (AI#22)
- [x] Har request ka time-to-first-token (TTFT) log ho (AI#7)

## Interview angle
- Request aane se first token tak kya-kya hota hai? Apne shabdon me `learnings.md` me likho (Inf#1)
- Streaming me client disconnect ho jaaye to kya hota hai, aur cancel kyun zaroori hai (cost!)? (AI#22)

## Main khud likhunga ✍️
- `ChatClient` bean ki configuration (`ChatClient.Builder` se, default system prompt ke saath)
- `ChatService`: `.prompt().user(...).call().content()` aur streaming version
- System prompt ka text (ye prompt engineering ki practice hai, 3-4 versions try karo)

## Claude likhega 🤖
- `ChatController` (REST + SSE endpoints)
- `static/index.html` chat page (simple JS, EventSource se streaming)
- Config properties class (`@ConfigurationProperties`)
- Controller test scaffolding

## Experiments (karo aur `learnings.md` me likho)
- Temperature 0.0 vs 0.7 vs 1.2: same sawal pe jawab kaise badle?
- System prompt hata ke dekho: AI ka behaviour kitna badla?
- Do alag Ollama models try karo: Hinglish kaunsa better samajhta hai?

## Open questions
- `ChatClient` ko singleton bean banayein ya har request pe build karein?
- Streaming me error aaye (Ollama band ho) to UI ko kaise pata chalega?
- System prompt code me rakhein ya ek alag `.st` resource file me?

## Claude Code ke liye pehla prompt
> "docs/milestones/M1-basic-chat.md padho. Pehle mujhe ChatClient ka concept samjhao, code mat likhna. Phir 'Claude likhega' wale hisse ka plan do."

## Done hone ke baad
- [x] Saare tests pass
- [ ] Diff khud padha
- [x] `git tag m1`
- [x] `learnings.md` updated (experiments ke results ke saath) (Claude draft; apne shabdon me likhna baaki)
- [x] `ROADMAP.md` me `[x]`
