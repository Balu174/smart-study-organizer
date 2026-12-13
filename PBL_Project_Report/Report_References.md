# Report references — verified source list

These are the sources cited in `PBL_Final_Report.pdf` / `.docx`, with their citation details and what each is used for.

**How the papers were checked.** References [1]–[10] were checked on 2026-12-12/13 by web search against the publisher's record or a bibliographic index (title, authors, journal, volume, issue, pages, year, DOI). The summaries in Chapter 2 cover only what those records and abstracts state. The full texts were not re-read for this report. Before you submit, open each DOI link and confirm the details.

## Research papers and publications (Chapter 2)

| # | Citation | DOI / link | Used in the report for |
|---|----------|------------|------------------------|
| 1 | B. S. Bloom, "The 2 Sigma Problem: The Search for Methods of Group Instruction as Effective as One-to-One Tutoring," *Educational Researcher*, 13(6), 4–16, 1984. | https://doi.org/10.3102/0013189X013006004 | Mastery learning; corrective work on prerequisites |
| 2 | A. T. Corbett and J. R. Anderson, "Knowledge Tracing: Modeling the Acquisition of Procedural Knowledge," *User Modeling and User-Adapted Interaction*, 4(4), 253–278, 1994. Some indexes list the year as 1995. | https://doi.org/10.1007/BF01099821 | Per-concept knowledge estimate; why a simpler deterministic EMA was chosen |
| 3 | P. Brusilovsky and E. Millán, "User Models for Adaptive Hypermedia and Adaptive Educational Systems," in *The Adaptive Web*, LNCS 4321, Springer, 2007, pp. 3–53. | https://doi.org/10.1007/978-3-540-72079-9_1 | Overlay learner model (`concept_mastery`) |
| 4 | K. VanLehn, "The Relative Effectiveness of Human Tutoring, Intelligent Tutoring Systems, and Other Tutoring Systems," *Educational Psychologist*, 46(4), 197–221, 2011. | https://doi.org/10.1080/00461520.2011.611369 (check this DOI; it was not shown in the search result) | Answer-based vs step-based tutoring; hints and solutions |
| 5 | N. J. Cepeda, H. Pashler, E. Vul, J. T. Wixted and D. Rohrer, "Distributed Practice in Verbal Recall Tasks: A Review and Quantitative Synthesis," *Psychological Bulletin*, 132(3), 354–380, 2006. | https://doi.org/10.1037/0033-2909.132.3.354 | Spacing effect; spaced review |
| 6 | H. L. Roediger III and J. D. Karpicke, "Test-Enhanced Learning: Taking Memory Tests Improves Long-Term Retention," *Psychological Science*, 17(3), 249–255, 2006. | https://doi.org/10.1111/j.1467-9280.2006.01693.x | Testing effect; graded retrieval practice as mastery evidence |
| 7 | J. Dunlosky, K. A. Rawson, E. J. Marsh, M. J. Nathan and D. T. Willingham, "Improving Students' Learning With Effective Learning Techniques," *Psychological Science in the Public Interest*, 14(1), 4–58, 2013. | https://doi.org/10.1177/1529100612453266 | Practice testing and distributed practice rated high utility |
| 8 | A. B. Kahn, "Topological Sorting of Large Networks," *Communications of the ACM*, 5(11), 558–562, 1962. | https://doi.org/10.1145/368996.369025 | Kahn's algorithm in `DependencyGraph.topologicalOrder()` |
| 9 | S. Deterding, D. Dixon, R. Khaled and L. Nacke, "From Game Design Elements to Gamefulness: Defining 'Gamification'," *Proc. 15th Int. Academic MindTrek Conference*, ACM, 2011, pp. 9–15. | https://doi.org/10.1145/2181037.2181040 | Definition of gamification; XP, streak and badge rules |
| 10 | E. Kasneci et al., "ChatGPT for Good? On Opportunities and Challenges of Large Language Models for Education," *Learning and Individual Differences*, 103, 102274, 2023. | https://doi.org/10.1016/j.lindif.2023.102274 | Risks of LLMs in education; design of the optional AI layer |

## Standards and official technical documentation (references [11]–[19])

These are the official home pages of the standards and tools the project uses. The URLs are the projects' public documentation addresses. They were **not fetched in this session**, so open each one once before you submit.

| # | Source | Link | Used for |
|---|--------|------|----------|
| 11 | M. Nottingham and E. Wilde, "Problem Details for HTTP APIs," IETF RFC 7807, 2016. Later replaced by RFC 9457. | https://www.rfc-editor.org/rfc/rfc7807 | Error response format |
| 12 | Spring Boot Reference Documentation | https://docs.spring.io/spring-boot/ | Backend framework |
| 13 | Spring Security Reference | https://docs.spring.io/spring-security/reference/ | Sessions, CSRF, roles |
| 14 | PostgreSQL 16 Documentation | https://www.postgresql.org/docs/16/ | Database |
| 15 | React Documentation | https://react.dev/ | Frontend library |
| 16 | OWASP Cheat Sheet Series: Cross-Site Request Forgery Prevention | https://cheatsheetseries.owasp.org/ | CSRF approach |
| 17 | Apache PDFBox | https://pdfbox.apache.org/ | PDF text extraction |
| 18 | Playwright Documentation | https://playwright.dev/ | End-to-end tests |
| 19 | Testcontainers for Java | https://java.testcontainers.org/ | Integration tests with real PostgreSQL |

## Project evidence used for facts and numbers

| Evidence | Where it comes from |
|----------|---------------------|
| Backend tests: 252 run, 0 failures, 0 errors, 1 skipped; JaCoCo line coverage 86.3%, branch coverage 65.8% | `./mvnw verify`, run for this report on 2026-12-13 |
| Frontend tests: 56 passed in 18 files | Vitest run on 2026-12-13 |
| End-to-end tests: 31 passed, 1 skipped (the responsive check runs on desktop only), 0 failed | Playwright run on 2026-12-13 |
| Bundle size 181.6 KB gzipped; dashboard median 31 ms, p95 48 ms | `docs/TEST_REPORT.md` (Phase 7, 2026-12-09) |
| 64 tables, 11 migrations, 135 API paths, seed counts | Migration files, `docs/api/openapi.json`, backend start-up log |
| Screenshots | Captured from the running app (demo profile, SAMPLE DATA, no AI connected) with Playwright |
| Diagrams | Drawn by hand with Graphviz from the source code. They are not generated automatically from the code. |
