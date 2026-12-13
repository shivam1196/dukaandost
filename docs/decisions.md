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
