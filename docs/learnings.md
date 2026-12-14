# Learnings 📓

> Ye aapki apni diary hai. **Claude se mat likhwana.**
> Har milestone ke baad 5-10 minute me apne shabdon me likho. Apne words me likhna hi asli revision hai.

## Template

```
## Mx: <naam>  (date)
**Concept apne shabdon me:**
**Sabse zyada time kahan laga:**
**Galti jo hui aur kya seekha:**
**Experiment ke results:**
**Claude Code ke baare me kya seekha:** (kaunsa prompt achha chala, kahan Claude galat tha)
**Interview me kaise samjhaunga (2 line):**
```

---

## M0: Setup  (15/12/2026)
> ✍️ TODO: Ye draft Claude ne likha hai. Baad me padh ke apne shabdon me dobara likhna.

**Concept apne shabdon me:**
- Spring Boot Docker Compose support app start pe `compose.yaml` ke containers chala deta hai, aur image ke naam se DB connection khud bana deta hai (ServiceConnection). `spring.datasource.*` likhna hi nahi pada.
- Starter + auto-configuration: dependency add karo aur properties likho, bean khud ban jaata hai (jaise `OllamaChatModel`). `--debug` ki "Positive matches" list me dikhta hai ki kaunsi auto-config kis condition se chali (jaise `spring.ai.model.chat=ollama`).
- Flyway: schema aur seed data versioned SQL files (`V1__`, `V2__`) me rehte hain aur har migration sirf ek baar chalti hai. Hibernate sirf `validate` karta hai.

**Sabse zyada time kahan laga:**
- Ye samajhne me ki app ko DB kyun nahi mil raha, jabki container chal raha tha (pgvector label wali problem, neeche dekho).

**Galti jo hui aur kya seekha:**
- `pgvector/pgvector` image ko Spring Boot ne Postgres nahi pehchana, aur error aaya `Failed to determine a suitable driver class`. Fix: `compose.yaml` me label `org.springframework.boot.service-connection: postgres`. Seekh: ServiceConnection image ke naam se pehchanta hai.
- `src/test/resources/application.properties` main wali file ko replace kar deti hai, merge nahi karti. Isse test me `ddl-auto=validate` jaisi settings chhoot jaati.
- Spring AI 2.x me `spring.ai.ollama.chat.options.model` deprecated hai, ab `spring.ai.ollama.chat.model` use hota hai. Purane tutorials pe bharosa mat karo.
- `init.*` properties likhi thi jo sab default values hi thi. Pehle docs ki table me default dekh lena chahiye.
- IntelliJ me properties file save nahi hui thi, aur Docker Desktop band tha to app start nahi hui. Chhoti cheezein, par time le gayi.

**Experiment ke results:**
- `ollama run qwen2.5:7b --verbose` (Apple M4, 16 GB): eval rate ~21.5 tokens/s, prompt eval ~108 tokens/s, 256 tokens ka jawab ~12 s me.
- Sawal: "Mera order 1234 abhi tak nahi aaya, kya karu?" (bina system prompt ke):
  - Sawal Hinglish me tha, par jawab English me aaya.
  - Model ne khud ko seller nahi samjha, bola "Contact the Seller".
  - Order id ko tracking number maan liya.
  - Jawab lamba aur generic tha (6 points).
  - Achhi baat: koi fake order status nahi banaya.
  - M1 me system prompt ke baad isi sawal se compare karna hai.

**Claude Code ke baare me kya seekha:**
- Plan mode me Claude sirf plan file edit kar sakta hai, project files nahi. Plan ko project me rakhna ho to approve karne ke baad copy karwana padta hai.
- Chhote steps + har step ke baad verify (app start, curl, psql) se galtiyan turant pakdi gayi.
- Claude ne property names jar ki metadata se verify kiye. Ye docs/tutorials se zyada pakka hai.
- Session resume: `claude -c` (latest session) ya `claude -r` (list).

**Interview me kaise samjhaunga (2 line):**
- Postgres (pgvector) Docker me chalta hai, aur Spring Boot use khud start karke connect karta hai. Schema Flyway migrations se versioned hai.
- LLM Mac pe native Ollama me chalta hai taaki GPU mile, aur Spring AI ka starter `OllamaChatModel` bean khud bana deta hai.
