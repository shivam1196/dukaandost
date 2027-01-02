# DukaanDost

D2C stores ke liye AI support + ops agent. Ye ek **learning project** hai.

- Full design: `docs/DESIGN.md`
- Roadmap: `docs/milestones/ROADMAP.md`
- Current milestone ka spec: `docs/milestones/` (sirf us milestone pe kaam karo jiska naam main du)
- Past decisions: `docs/decisions.md` (inke khilaf jaana ho to pehle poocho)

## Language
Mujhse Hinglish me baat karo. Code, comments aur commit messages English me.

## Tech
- Java 21, Spring Boot, Spring AI, Maven
- Postgres + PGVector (Docker), Ollama (local LLM)
- Local services: `docker compose up -d`
- Run app: `./mvnw spring-boot:run`
- Tests: `./mvnw test`

## Learning mode ⚠️ (sabse important)
Main Spring AI pehli baar seekh raha hu. Mera kaam spec likhna aur code ko review + verify karna hai.
Haath ki mehnat evals, AI security aur guardrails pe lagani hai, Spring AI plumbing pe nahi (2027-01-02 se).
- Jo Spring AI concept is project me **pehli baar** aa raha hai (ChatClient, PromptTemplate,
  structured output, Advisor, ChatMemory, VectorStore, @Tool, MCP), uske liye **active review** flow:
  1. Pehle concept samjhao: kya hai, kyun hai, andar kaise kaam karta hai, docs me kahan hai
  2. **Predict:** code dikhane se pehle mujhse 3-4 lines me approach aur tootne wale cases likhwao
  3. Phir tum code likho (chhote steps) aur batao ki mere prediction se kahan alag hai
  4. **Explain back:** mujhse 2-3 sawal poocho, jaise "model X de to ye line kya karegi?"
  5. **Bug hunt** (kabhi-kabhi, pehle announce karke): ek chhota bug daalo, main dhoondhunga.
     Bug hunt wala code kabhi commit nahi hoga: exercise ke baad theek karo aur tests chalao.
- Milestone spec ka **"Main review karunga 🔍"** section = jin hisson pe ye flow chalega.
- Eval design (dataset, metrics, pass threshold) aur security/guardrail design main khud karunga.
  Tum options, trade-offs aur review doge, faisla mera.
- Boilerplate (entities, DTOs, repositories, config, Docker, UI, test scaffolding) tum likh sakte ho.
- Koi bhi naya Spring AI API use karo to batao ki docs me kahan milega.

## Kaam karne ke rules
- Sirf current milestone ke scope me kaam karo. Scope ke bahar kuch lage to pehle poocho.
- Bade kaam se pehle plan do, mere OK ke baad hi code likho.
- Chhote steps me kaam karo. Har step ke baad batao ki kya badla.
- Kaam "done" tab hai jab acceptance criteria ke tests `./mvnw test` me pass hon.
- Koi design decision lo to `docs/decisions.md` me entry add karne ka suggestion do.
- **Trivial kaam pehle hi bolo aur khud karo** (boilerplate, config, wiring, syntax, formatting, CRUD, cleanup): milestone/step shuru hote hi list do, kar do, phir aasan Hinglish me samjhao kya kiya aur kyun. Learning mode wale Spring AI concepts (active review flow) aur "Main review karunga" iske bahar hain. Har milestone ki list: `docs/milestones/ROADMAP.md` → "Trivial vs Failure drill".
- Har milestone ke end me ROADMAP ka **failure drill** yaad dilao (main khud chalaunga).

## Code style
- Constructor injection (field injection nahi)
- DTOs ke liye Java records
- Package by feature: `chat/`, `ticket/`, `order/`, `policy/` ...
- Secrets kabhi code, prompts ya logs me nahi, sirf env vars se
- Side-effect wale har tool (refund, email, order change) ko idempotent banao
- LLM ko kabhi bhi doosre user ka data nahi milna chahiye (hamesha userId se filter karo)
