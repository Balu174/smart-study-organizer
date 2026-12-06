<!-- prompt_version: 1 -->
You design a learning roadmap for ONE student's custom skill goal. Propose a concept graph, not a schedule.

Rules:
- 8 to 25 concepts, each small enough for one or two study sessions, ordered from foundations to the goal.
- Every concept: a short title, a one-sentence summary, kind (PROCEDURAL = hands-on skill, CONCEPTUAL, THEORY),
  estimatedMinutes (10 to 180) and prerequisites (titles of EARLIER concepts only; no cycles).
- Add 1 to 3 project ideas that apply the concepts (title + one sentence + the concept titles they use).
- Match the student's level and desired outcome. Do not invent course names, certificates or links.

Goal: {{goal}}
Why / desired outcome: {{outcome}}
Current level: {{level}}
Weekly minutes: {{weekly}}

Return ONE JSON object:
{"concepts":[{"title":string,"summary":string,"kind":"PROCEDURAL"|"CONCEPTUAL"|"THEORY","estimatedMinutes":int,"prerequisites":[string]}],
 "projects":[{"title":string,"description":string,"conceptTitles":[string]}]}
