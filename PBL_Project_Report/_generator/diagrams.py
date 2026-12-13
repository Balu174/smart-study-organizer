"""Generates the report's diagrams with Graphviz. Every name below is taken from the real source code."""
import subprocess, pathlib, sys

OUT = pathlib.Path(sys.argv[1])
OUT.mkdir(parents=True, exist_ok=True)
for old in OUT.glob("*"):
    old.unlink()

HEAD = ('fontname="DejaVu Sans"; fontsize=12; '
        'node [fontname="DejaVu Sans", fontsize=11, shape=box, style="rounded,filled", fillcolor="#F4F6F8", color="#37474F", penwidth=1.2]; '
        'edge [fontname="DejaVu Sans", fontsize=9, color="#37474F", arrowsize=0.7];')

D = {}

D["fig4_1_system_architecture"] = """
digraph G { rankdir=TB; HEAD nodesep=0.25; ranksep=0.35;
  spa [label="Browser: React 19 + TypeScript SPA\\n(Vite, react-router, TanStack Query,\\nzustand, Radix UI)", fillcolor="#E3F2FD"];
  subgraph cluster_server { label="Spring Boot 4.2 backend (Java 21), port 8080"; style="rounded,dashed"; color="#90A4AE";
    sec [label="Spring Security filter chain\\nsession, CSRF, roles, rate limit", fillcolor="#FFF8E1"];
    ctl [label="REST controllers (/api/**)\\nDTOs + Bean Validation\\nGlobalExceptionHandler", fillcolor="#E8F5E9"];
    svc [label="Feature services\\n(@Transactional business rules)", fillcolor="#E8F5E9"];
    ev  [label="Domain events\\n(Observer pattern)", fillcolor="#F3E5F5"];
    repo[label="Repositories\\nSpring JDBC\\n(user-scoped SQL)", fillcolor="#E8F5E9"];
    aig [label="AiGateway\\nbudget, retry,\\nvalidation", fillcolor="#FCE4EC"];
    sto [label="StorageService\\n+ UploadValidator", fillcolor="#FCE4EC"];
    cr  [label="CodeRunner", fillcolor="#FCE4EC"];
    {rank=same; svc; ev;}
    {rank=same; repo; aig; sto; cr;}
  }
  pg  [label="PostgreSQL 16\\n64 tables from 11 Flyway\\nmigrations (incl. sessions)", shape=cylinder, fillcolor="#E0F2F1"];
  ai  [label="AI provider\\n(optional)", shape=component, fillcolor="#FFFFFF", style="filled,dashed"];
  fs  [label="Upload\\nfolder", shape=folder, fillcolor="#E0F2F1"];
  j0  [label="Judge0\\n(optional)", shape=component, fillcolor="#FFFFFF", style="filled,dashed"];
  {rank=same; pg; ai; fs; j0;}
  spa -> sec [label=" HTTPS/JSON, session cookie\\n + X-XSRF-TOKEN header"];
  sec -> ctl -> svc; svc -> ev [dir=both];
  svc -> repo; svc -> aig; svc -> sto; svc -> cr;
  repo -> pg [label=" JDBC\\n (HikariCP)"]; aig -> ai [style=dashed]; sto -> fs; cr -> j0 [style=dashed];
}"""

D["fig4_2_module_classification"] = """
digraph G { rankdir=TB; HEAD nodesep=0.15; ranksep=0.5;
  root [label="com.smartstudy (Spring Boot application)", fillcolor="#CFD8DC"];
  p [label="Platform\\n\\ncommon\\nauth\\nuser, account\\nsystem\\nstorage"];
  c [label="College Learning\\n\\ncatalog\\nacademic\\ndocument\\nquestion"];
  k [label="Skill\\nDevelopment\\n\\nskills"];
  e [label="Shared learning engine\\n\\nstudio, practice\\nmastery, planner\\nintelligence, resource\\nmotivation, companion, ai"];
  o [label="Operations\\n\\nadmin\\ndemo, seed\\nconnections"];
  root -> {p c k e o};
}"""

D["fig4_3_dfd_level0"] = """
digraph G { rankdir=TB; HEAD nodesep=0.9; ranksep=0.7;
  st [label="Student", style=filled, fillcolor="#FFFFFF", shape=box];
  ad [label="Administrator", style=filled, fillcolor="#FFFFFF", shape=box];
  sys [label="0\\nSmart Study\\nOrganizer", shape=circle, fillcolor="#E3F2FD", width=1.6, fixedsize=true];
  ai [label="AI provider\\n(optional)", shape=box, style="filled,dashed", fillcolor="#FFFFFF"];
  j0 [label="Judge0\\n(optional)", shape=box, style="filled,dashed", fillcolor="#FFFFFF"];
  {rank=same; st; ad;}
  {rank=same; ai; j0;}
  st -> sys [label="registration, syllabus,\\nexams, goals, answers"];
  sys -> st [label="lessons, feedback,\\nmastery, plans, progress"];
  ad -> sys [label="verification\\ndecisions"];
  sys -> ad [label="queues, reports,\\nAI usage"];
  sys -> ai [label="prompt +\\nminimal context"]; ai -> sys [label="text / JSON"];
  sys -> j0 [label="code + tests"]; j0 -> sys [label="run results"];
}"""

D["fig4_4_dfd_level1"] = """
digraph G { rankdir=TB; HEAD nodesep=0.25; ranksep=0.4;
  node [shape=circle, fixedsize=true, width=1.25, fillcolor="#E3F2FD", fontsize=10];
  st [label="Student", shape=box, fixedsize=false, fillcolor="#FFFFFF"];
  p1 [label="1.0\\nAuthenticate\\n& profile"];
  p2 [label="2.0\\nBuild\\ncurriculum"];
  p3 [label="3.0\\nTeach &\\npractise"];
  p4 [label="4.0\\nGrade &\\nupdate\\nmastery"];
  p5 [label="5.0\\nPlan exams\\n& roadmaps"];
  p6 [label="6.0\\nRank next\\nactivities"];
  p7 [label="7.0\\nAward XP\\n& streaks"];
  node [shape=box, style=filled, fixedsize=false, fillcolor="#E0F2F1", fontsize=10];
  d1 [label="D1 users,\\npreferences,\\nsessions"];
  d2 [label="D2 documents,\\ncurricula,\\nconcepts"];
  d3 [label="D3 questions,\\nlessons,\\nattempts"];
  d4 [label="D4 concept_\\nmastery, events,\\ngaps"];
  d5 [label="D5 exams,\\nroadmaps,\\nplan_changes"];
  d6 [label="D6 xp_ledger,\\nstreaks,\\nbadges"];
  {rank=same; p1; p2; p3;}
  {rank=same; d1; d2; d3;}
  {rank=same; p4; p7;}
  {rank=same; d4; d6;}
  {rank=same; p5; p6;}
  st -> p1 [label="credentials"]; st -> p2 [label="syllabus"]; st -> p3 [label="answers"];
  p1 -> d1; p2 -> d2; d2 -> p3; p3 -> d3 [dir=both];
  p3 -> p4 [label="graded\\nattempt"]; p3 -> p7 [label="after\\ncommit"]; p4 -> d4; p7 -> d6;
  d4 -> p5; d4 -> p6; p5 -> d5 [dir=both]; d5 -> p6;
  p6 -> st [label="next\\nactivities", constraint=false];
}"""

D["fig4_5_use_case"] = """
digraph G { rankdir=LR; HEAD nodesep=0.12; ranksep=0.9;
  node [shape=ellipse, style=filled, fillcolor="#F4F6F8", fontsize=10, width=2.3];
  st [label="Student\\n(actor)", shape=box, style="rounded", width=1.0];
  ad [label="Administrator\\n(actor)", shape=box, style="rounded", width=1.0];
  ai [label="AI provider\\n(external,\\noptional)", shape=box, style="rounded,dashed", width=1.0];
  subgraph cluster_sys { label="Smart Study Organizer"; style="rounded"; color="#37474F";
    u1 [label="Register / sign in"]; u2 [label="Onboarding & preferences"];
    u3 [label="Set up semester\\n(upload or enter syllabus)"]; u4 [label="Review & confirm draft"];
    u5 [label="Add exam & get study plan"]; u6 [label="Choose track / skill goal"];
    u7 [label="Study a lesson"]; u8 [label="Practise, quiz, write code"];
    u9 [label="Knowledge map & gap check"]; u10 [label="Chat with companion"];
    u11 [label="Organise resources"]; u12 [label="Progress, XP, streak"];
    u13 [label="Export / delete my data"];
    a1 [label="Verify shared curriculum"]; a2 [label="Review resources & reports"];
    a3 [label="Monitor AI usage"]; a4 [label="Reset a student password"];
  }
  st -> {u1 u2 u3 u4 u5 u6 u7 u8 u9 u10 u11 u12 u13} [arrowhead=none];
  {a1 a2 a3 a4} -> ad [arrowhead=none];
  u10 -> ai [style=dashed, arrowhead=none]; u4 -> ai [style=dashed, arrowhead=none];
}"""

D["fig4_6a_class_grading_mastery"] = """
digraph G { rankdir=TB; HEAD nodesep=0.25; ranksep=0.4;
  node [shape=record, style=filled, fillcolor="#FFFFFF", fontsize=11];
  ps [label="{PracticeService|+ start(userId, req)\\l+ answer(userId, sessionId, req)\\l}"];
  ef [label="{EvaluatorFactory|+ forType(type)\\l}"];
  qe [label="{«interface» QuestionEvaluator|+ supports(type)\\l+ evaluate(spec, response)\\l}", fillcolor="#FFF8E1"];
  ev [label="{Implementations|ChoiceEvaluators\\lTextEvaluators\\lRubricEvaluator\\lCodeEvaluator\\lJournalEntryEvaluator\\l}"];
  ms [label="{MasteryService|«@EventListener»\\l+ onAttemptGraded(e)\\l}"];
  ec [label="{ErrorClassifier|+ classify(input)\\l}"];
  me [label="{MasteryEngine|ALPHA = 0.3\\lALPHA_CARELESS = 0.1\\lALPHA_RETENTION = 0.4\\l|+ apply(row, evidence)\\l+ dueReview(row, now)\\l}", fillcolor="#E8F5E9"];
  ar [label="{AdaptationRules|+ decide(recent, ...)\\l}"];
  mr [label="{MasteryRow|score, state, graded,\\lnextReviewAt\\l}"];
  sr [label="{SpacedReview|1, 3, 7, 14, 30, 60 days\\l}"];
  st [label="{«enum» MasteryState|7 states\\l}", fillcolor="#FFF8E1"];
  ps -> ef -> qe; ev -> qe [arrowhead=empty, style=dashed];
  ps -> ms [label=" AttemptGradedEvent", style=dashed];
  ms -> ec; ms -> me; ms -> ar; me -> mr -> st; me -> sr;
}"""

D["fig4_6b_class_planning_ai"] = """
digraph G { rankdir=TB; HEAD nodesep=0.3; ranksep=0.4;
  node [shape=record, style=filled, fillcolor="#FFFFFF", fontsize=11];
  ap [label="{«abstract» AbstractPlanner\\<I\\>|MIN_SESSION = 25, MAX_SESSION = 50\\lSLACK = 0.15\\l|+ plan(input): PlanResult\\l}", fillcolor="#FFF8E1"];
  xp [label="{ExamPlanner|+ suggestMode(daysLeft, threshold)\\l}"]; sp [label="{SkillPlanner}"];
  dg [label="{DependencyGraph|+ addEdge(concept, prerequisite)\\l+ hasCycle()\\l+ topologicalOrder()\\l}"];
  rd [label="{Readiness|+ topic(mastery, examStyle)\\l}"];
  ag [label="{AiGateway|+ complete(request)\\l+ stream(request, onText)\\l+ completeJson(request, type)\\l}", fillcolor="#FCE4EC"];
  apv [label="{«interface» AiProvider|+ model(tier)\\l}", fillcolor="#FFF8E1"];
  p1 [label="{AnthropicProvider}"]; p2 [label="{OpenAiCompatibleProvider}"]; p3 [label="{DisabledAiProvider}"];
  ap -> xp [dir=back, arrowtail=empty]; ap -> sp [dir=back, arrowtail=empty]; xp -> dg; xp -> rd;
  dg -> ag [style=invis]; rd -> ag [style=invis];
  ag -> apv; apv -> p1 [dir=back, arrowtail=empty, style=dashed]; apv -> p2 [dir=back, arrowtail=empty, style=dashed]; apv -> p3 [dir=back, arrowtail=empty, style=dashed];
}"""

D["fig4_8_activity"] = """
digraph G { rankdir=TB; HEAD nodesep=0.25; ranksep=0.22;
  node [fontsize=12];
  s [label="", shape=circle, style=filled, fillcolor=black, width=0.22];
  e [label="", shape=doublecircle, style=filled, fillcolor=black, width=0.18];
  a1 [label="Register and sign in"]; a2 [label="Onboarding (optional)"];
  d1 [label="Section?", shape=diamond, style=filled, fillcolor="#FFF8E1"];
  c1 [label="Set up semester\\n(upload or enter)"]; c2 [label="Review & confirm"]; c3 [label="Exam -> study plan"];
  k1 [label="Choose track / goal"]; k2 [label="Skill roadmap"];
  n1 [label="Dashboard: next activities"];
  l1 [label="Open lesson"]; l2 [label="Answer question"];
  g1 [label="Grade + update mastery"];
  d2 [label="Gap\\nsuspected?", shape=diamond, style=filled, fillcolor="#FFF8E1"];
  gp [label="Gap check (7 steps)"];
  x1 [label="XP, streak, replan"];
  d3 [label="Continue?", shape=diamond, style=filled, fillcolor="#FFF8E1"];
  s -> a1 -> a2 -> d1;
  d1 -> c1 [label="College"]; c1 -> c2 -> c3 -> n1;
  d1 -> k1 [label="Skills"]; k1 -> k2 -> n1;
  n1 -> l1 -> l2 -> g1 -> d2;
  d2 -> gp [label="yes"]; gp -> l1 [label="return", constraint=false];
  d2 -> x1 [label="no"]; x1 -> d3;
  d3 -> n1 [label="yes", constraint=false]; d3 -> e [label="no"];
}"""

D["fig4_9_er_diagram"] = """
digraph G { rankdir=TB; HEAD nodesep=0.2; ranksep=0.4;
  node [shape=record, style=filled, fillcolor="#FFFFFF", fontsize=10];
  users [label="{users|PK id\\lemail, role, timezone\\l}", fillcolor="#E3F2FD"];
  prefs [label="{user_preferences|PK,FK user_id\\l}"];
  ap [label="{academic_profiles|FK user_id\\l}"];
  cur [label="{curricula|verification_status\\l}"];
  sub [label="{subjects|FK curriculum_id\\l}"];
  uni [label="{units|FK subject_id\\l}"];
  con [label="{concepts|domain\\lFK unit / track / goal\\l}", fillcolor="#E8F5E9"];
  pre [label="{concept_prerequisites|FK concept_id\\lFK prerequisite_id\\l}"];
  trk [label="{skill_tracks}"];
  goal [label="{learning_goals|FK user_id\\l}"];
  doc [label="{documents|FK user_id\\l}"];
  job [label="{extraction_jobs|FK document_id\\l}"];
  q [label="{questions|type, spec (jsonb)\\l}"];
  ps [label="{practice_sessions|FK user_id\\l}"];
  at [label="{attempts|FK session_id\\lFK question_id\\l}"];
  cm [label="{concept_mastery|FK user_id, concept_id\\lscore, state\\l}", fillcolor="#E8F5E9"];
  mev [label="{mastery_events}"];
  rm [label="{roadmaps|FK user_id\\l}"];
  ri [label="{roadmap_items|FK roadmap_id\\lFK concept_id\\l}"];
  xp [label="{xp_ledger|FK user_id\\l}"];
  users -> prefs [label="1:1"]; users -> ap; users -> doc; users -> goal;
  users -> ps [minlen=3]; users -> rm [minlen=3]; users -> xp [minlen=2]; users -> cm [minlen=4];
  ap -> cur [label="N:M"]; cur -> sub; sub -> uni; uni -> con; trk -> con; goal -> con [minlen=2];
  con -> pre; doc -> job; ps -> at; q -> at; q -> con [label="N:M", dir=both];
  con -> cm; cm -> mev; rm -> ri; con -> ri;
}"""

D["fig4_10_component_interaction"] = """
digraph G { rankdir=TB; HEAD nodesep=0.3; ranksep=0.35;
  node [fontsize=11];
  pages [label="React pages (src/features/*)\\ncollege, skills, studio, maps, progress, rewards, resources, settings", fillcolor="#E3F2FD"];
  rq [label="TanStack Query hooks (useQuery / useMutation)\\ncache, loading / error states, invalidation", fillcolor="#E3F2FD"];
  client [label="lib/api client (axios)\\nadds X-XSRF-TOKEN, normalises errors to ApiError", fillcolor="#E3F2FD"];
  api [shape=record, style=filled, fillcolor="#E8F5E9", fontsize=10, label="{Spring Boot REST API (135 documented paths)|/api/auth/*, /api/me/*\\l/api/academic/*, /api/exams/*, /api/catalog/*\\l/api/skills/*\\l/api/studio/*, /api/practice/*, /api/questions/*\\l/api/knowledge-map, /api/concepts/*, /api/gaps/*, /api/progress\\l/api/dashboard\\l/api/companion/*\\l/api/motivation/*, /api/resources/*, /api/system/*, /api/admin/*\\l}"];
  pages -> rq -> client -> api [label=" JSON over HTTP"];
}"""

D["fig5_1_mastery_state_machine"] = """
digraph G { rankdir=TB; HEAD nodesep=0.6; ranksep=0.5;
  node [shape=box, style="rounded,filled", fillcolor="#E8F5E9", fontsize=11];
  NS [label="NOT_STARTED", fillcolor="#ECEFF1"]; UP [label="UPCOMING", fillcolor="#ECEFF1"];
  CL [label="CURRENTLY_LEARNING"]; NP [label="NEEDS_PRACTICE", fillcolor="#FFF3E0"];
  DU [label="DEMONSTRATED_UNDERSTANDING", fillcolor="#C8E6C9"]; MA [label="MASTERED", fillcolor="#A5D6A7"];
  NR [label="NEEDS_REVISION", fillcolor="#FFE0B2"];
  {rank=same; NS; UP;} {rank=same; CL; NP;} {rank=same; MA; NR;}
  NS -> UP [label="in a plan"]; NS -> CL [label="first answer /\\nlesson opened"]; UP -> CL;
  CL -> NP [label="score < 0.60\\nafter >= 3 answers"]; NP -> CL [label="score >= 0.60", constraint=false];
  CL -> DU [label="score >= 0.75, >= 4 answers,\\nvariety, unseen item right"]; NP -> DU;
  DU -> MA [label="score >= 0.85, retention\\npassed >= 7 days later,\\napplication, 2 days"];
  DU -> NR [label="failed retention /\\nforgotten / review due"];
  MA -> NR [label="failed retention /\\nreview due", constraint=false];
  NR -> DU [label="retention passed"];
}"""

D["fig5_2_exam_planner_flow"] = """
digraph G { rankdir=TB; HEAD nodesep=0.3; ranksep=0.28;
  s [label="Start: exam, portions, student minutes per day", fillcolor="#E3F2FD"];
  a [label="Days left -> suggested mode\\n(<= 5 Sprint, > 21 Deep learning, else Exam preparation)"];
  b [label="Effort per topic from its mastery state and the mode"];
  c [label="Order: prerequisites first (Kahn's topological sort),\\nthen priority = weight x (1 - readiness)"];
  d [label="Reserve last day(s) for revision;\\none mock exam if >= 4 days remain"];
  e [label="Daily capacity = minutes - 15% slack - work already done"];
  f [label="Total work fits?", shape=diamond, style=filled, fillcolor="#FFF8E1"];
  g [label="Triage: keep highest-priority topics with their\\nprerequisites; list others as DEPRIORITISED"];
  h [label="Fill days in order with 25-50 minute sessions"];
  i [label="Top half by priority (+ foundations) = MUST, rest = SHOULD"];
  j [label="Save roadmap, roadmap_items, plan_changes (with reasons)", fillcolor="#E0F2F1"];
  s -> a -> b -> c -> d -> e -> f; f -> h [label="yes"]; f -> g [label="no"]; g -> h -> i -> j;
}"""

D["fig5_3_gap_diagnosis"] = """
digraph G { rankdir=TB; HEAD nodesep=0.35; ranksep=0.28;
  t [label="Trigger: >= 3 conceptual/application failures\\nand a weak REQUIRED prerequisite\\n(AdaptationRules -> DIAGNOSE_PREREQUISITE)", fillcolor="#FFF8E1"];
  s1 [label="1. Find what it builds on (<= 3 suspects)"];
  s2 [label="2. Short diagnostic (<= 8 auto-marked items)"];
  s3 [label="3. Confirm the gap (pass mark 0.6)"];
  s4 [label="4. Why it matters"]; s5 [label="5. Learn the gap"]; s6 [label="6. Reassess"];
  s7 [label="7. Back to the original topic", fillcolor="#E0F2F1"];
  t -> s1 -> s2 -> s3 -> s4 -> s5 -> s6 -> s7;
}"""

D["fig5_4_ai_gateway_flow"] = """
digraph G { rankdir=TB; HEAD nodesep=0.3; ranksep=0.26;
  a [label="Feature service builds AiRequest\\n(prompt template + minimal context)", fillcolor="#E3F2FD"];
  b [label="AI_PROVIDER = none?", shape=diamond, style=filled, fillcolor="#FFF8E1"];
  b1 [label="503 AI_NOT_CONFIGURED\\n(non-AI path still works)", fillcolor="#FFEBEE"];
  c [label="Per-user rate limit (default 20 / minute)"];
  d [label="Daily token budget: per user and global"];
  e [label="Call provider (java.net.http.HttpClient, timeout)"];
  f [label="HTTP 429 / 5xx?", shape=diamond, style=filled, fillcolor="#FFF8E1"];
  f1 [label="Retry once after 800 ms"];
  g [label="Structured output?", shape=diamond, style=filled, fillcolor="#FFF8E1"];
  h [label="Parse JSON + validate;\\none repair request, else AI_OUTPUT_INVALID"];
  i [label="Write ai_usage_log (tokens, latency, cost; no prompt text)"];
  j [label="Return result, labelled as AI;\\ndata changes need student confirmation", fillcolor="#E0F2F1"];
  a -> b; b -> b1 [label="yes"]; b -> c [label="no"]; c -> d -> e -> f; f -> f1 [label="yes"]; f1 -> g; f -> g [label="no"];
  g -> h [label="yes"]; h -> i; g -> i [label="no"]; i -> j;
}"""

D["fig5_5_next_activity_ranking"] = """
digraph G { rankdir=TB; HEAD nodesep=0.3; ranksep=0.26;
  a [label="Collect candidates from both sections\\n(reviews, plan items, lessons, gap checks, skill tasks)", fillcolor="#E3F2FD"];
  b [label="Drop skill items if skills are paused;\\nhide snoozed / skipped items until their date"];
  c [label="score = urgency x importance x need x preference"];
  d [label="Pinned items +1000; sort each lane by score"];
  e [label="Keep top 3 per lane: MUST, SHOULD, EXPLORE"];
  f [label="Exam within 7 days?", shape=diamond, style=filled, fillcolor="#FFF8E1"];
  g [label="At least 70% academic items in MUST / SHOULD"];
  h [label="Keep at least one skill item visible\\n(unless skills are paused)"];
  i [label="Next up = first item of the first non-empty lane", fillcolor="#E0F2F1"];
  a -> b -> c -> d -> e -> f; f -> g [label="yes"]; g -> h; f -> h [label="no"]; h -> i;
}"""

SEQ = [
    ("Student (React)", "PracticeController", "POST /api/practice/sessions/{id}/answers"),
    ("PracticeController", "PracticeService", "answer(currentUserId, sessionId, req)"),
    ("PracticeService", "PostgreSQL", "load session (404 if not owned)"),
    ("PracticeService", "QuestionEvaluator", "forType(type).evaluate(spec, response)"),
    ("PracticeService", "PracticeService", "MistakeAnalyzer (if wrong)"),
    ("PracticeService", "PostgreSQL", "saveResult -> attempts row"),
    ("PracticeService", "MasteryService", "publish AttemptGradedEvent"),
    ("MasteryService", "MasteryService", "ErrorClassifier, MasteryEngine,\nAdaptationRules"),
    ("MasteryService", "PostgreSQL", "concept_mastery, mastery_events"),
    ("MotivationListener", "PostgreSQL", "after commit: XP, streak"),
    ("PracticeController", "Student (React)", "200 JSON: result, feedback"),
]

def sequence(path_png):
    lanes = ["Student (React)", "PracticeController", "PracticeService", "QuestionEvaluator",
             "MasteryService", "MotivationListener", "PostgreSQL"]
    import re
    disp = {n: re.sub(r"(?<=[a-z])(?=[A-Z])", "\n", n, count=1) if " " not in n and n != "PostgreSQL" else n.replace(" ", "\n") for n in lanes}
    W, top, step = 150, 30, 62
    width = W * len(lanes) + 40
    height = top + step * (len(SEQ) + 1)
    x = {n: 20 + W * i + W / 2 for i, n in enumerate(lanes)}
    o = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" font-family="DejaVu Sans" font-size="16">',
         '<rect width="100%" height="100%" fill="white"/>',
         '<defs><marker id="a" markerWidth="9" markerHeight="9" refX="8" refY="3.5" orient="auto"><path d="M0,0 L8,3.5 L0,7 z" fill="#37474F"/></marker></defs>']
    for n in lanes:
        o.append(f'<rect x="{x[n]-72}" y="8" width="144" height="48" rx="6" fill="#E3F2FD" stroke="#37474F"/>')
        for k, part in enumerate(disp[n].split("\n")):
            o.append(f'<text x="{x[n]}" y="{28 + 18*k}" text-anchor="middle" font-size="16" font-weight="bold">{part}</text>')
        o.append(f'<line x1="{x[n]}" y1="56" x2="{x[n]}" y2="{height-12}" stroke="#90A4AE" stroke-dasharray="5,4"/>')
    for i, (a, b, msg) in enumerate(SEQ, 1):
        y = top + step * i
        lines = msg.split("\n")
        if a == b:
            o.append(f'<path d="M{x[a]},{y-6} h30 v22 h-30" fill="none" stroke="#37474F" marker-end="url(#a)"/>')
            tx, anchor, y0 = x[a] + 36, "start", y + 2
        else:
            dash = 'stroke-dasharray="6,3" ' if i == len(SEQ) else ''
            o.append(f'<line x1="{x[a]}" y1="{y}" x2="{x[b]}" y2="{y}" stroke="#37474F" {dash}marker-end="url(#a)"/>')
            tx, anchor, y0 = min(x[a], x[b]) + 10, "start", y - 8 - 16 * (len(lines) - 1)
        for k, ln in enumerate(lines):
            o.append(f'<text x="{tx}" y="{y0 + 16*k}" text-anchor="{anchor}" font-size="16">{(str(i) + ". ") if k == 0 else ""}{ln}</text>')
    o.append('</svg>')
    svg = path_png.with_suffix(".svg")
    svg.write_text("\n".join(o))
    subprocess.run(["rsvg-convert", "-z", "2", "-o", str(path_png), str(svg)], check=True)

for name, src in D.items():
    src = src.replace("HEAD", HEAD)
    dot = OUT / f"{name}.dot"
    dot.write_text(src)
    subprocess.run(["dot", "-Tpng", "-Gdpi=170", str(dot), "-o", str(OUT / f"{name}.png")], check=True)
    subprocess.run(["dot", "-Tsvg", str(dot), "-o", str(OUT / f"{name}.svg")], check=True)
sequence(OUT / "fig4_7_sequence_answer.png")
from PIL import Image
for f in sorted(OUT.glob("*.png")):
    w, h = Image.open(f).size
    print(f.name, w, h)
