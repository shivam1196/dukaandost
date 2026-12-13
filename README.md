# DukaanDost 🛍️

Chhote D2C stores ke liye AI support aur operations agent.
Spring Boot + Spring AI seekhne ke liye learning project.

---

## Ye template kaise use karna hai

Is folder me abhi **sirf docs** hain, code nahi. Code aap milestone by milestone banaoge.

```
dukaandost/
├── README.md                    ← Ye file
├── CLAUDE.md                    ← Claude Code ke rules (har session automatically padhta hai)
└── docs/
    ├── DESIGN.md                ← HLD: aap dheere-dheere bharoge
    ├── decisions.md             ← Bade decisions ka log (kya chuna, kyun)
    ├── learnings.md             ← Aapki apni diary: kya seekha
    └── milestones/
        ├── ROADMAP.md           ← M0 se M12 tak ki list + progress
        ├── _TEMPLATE.md         ← Naye milestone spec ka template
        ├── M0-setup.md          ← Ready hai, yahin se shuru karo
        └── M1-basic-chat.md     ← Ready hai
```

### Har milestone ka loop

1. `docs/milestones/Mx-....md` padho. Agar spec nahi hai to `_TEMPLATE.md` copy karke khud likho.
2. Claude Code me plan mode on karo, phir bolo:
   *"docs/milestones/Mx-....md padho aur plan do. Code abhi mat likho."*
3. Plan review karo aur "Open questions" pe Claude se discuss karo.
4. **"Main khud likhunga"** wala hissa IntelliJ me khud likho.
5. Boilerplate Claude se likhwao.
6. Acceptance criteria ke saare tests pass karwao.
7. Diff padho, commit karo, aur `git tag mX` lagao.
8. `learnings.md` aur `decisions.md` update karo.
9. Naya milestone, naya Claude session.

### Kaunsa kaam kahan

| Kaam | Kahan |
|---|---|
| Code padhna/likhna, run, debug, breakpoints | **IntelliJ IDEA** |
| Plan, explain, review, boilerplate | **Claude Code** (same folder pe) |
| Docker (Postgres, Ollama etc.) | Terminal ya IntelliJ ka terminal |

Dono ek hi folder pe kaam karte hain. Claude jo file badlega wo IntelliJ me turant dikhegi.
