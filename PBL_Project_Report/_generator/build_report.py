"""Builds PBL_Final_Report.docx. Usage: build_report.py OUT_DIR [pages.json]"""
import json, sys, pathlib
from report_lib import Report, fix_widths, set_font, J, C, L, R, Cm, Pt

OUT = pathlib.Path(sys.argv[1])
PAGES = json.loads(pathlib.Path(sys.argv[2]).read_text()) if len(sys.argv) > 2 else {}
DIA = OUT / "Project_Diagrams"
SHOT = OUT / "Project_Screenshots"
E2E = json.loads((pathlib.Path(__file__).parent / "e2e_result.json").read_text())

TITLE = "AI-Powered Smart Study Resource Organizer with Dependency Mapping and Adaptive Learning"
SHORT = "Smart Study Organizer – Adaptive Learning Platform"
r = Report()
doc = r.doc

def pg(key, default="--"):
    return str(PAGES.get(key, default))

# =====================================================================================
# COVER PAGE (section 1, bordered, no number)
# =====================================================================================
s1 = doc.sections[0]
r.page_border(s1)
r.para("[INSTITUTION NAME IN CAPITALS]", 13, C, bold=True, after=0, line=1.15)
r.para("[(Autonomous / Affiliated status, e.g. Autonomous Institute under University)]", 11.5, C, after=0, line=1.15)
r.para("[Affiliation, approvals and accreditation line]", 11.5, C, after=0, line=1.15)
r.para("[Institution address with PIN code]", 11.5, C, after=26, line=1.15)
r.para("[INSTITUTION LOGO]", 12, C, after=26, line=1.15)
p = r.para("", 17, C, after=6, line=1.2)
set_font(p.add_run("“" + TITLE.upper() + "”"), 17, bold=True, italic=True, color="C00000")
r.para("", after=10)
r.para("Project Based Learning on [COURSE NAME] – [COURSE CODE] completed in [N]th Semester, in partial fulfilment of "
       "the requirements for the award of the degree of Bachelor of Engineering in [DEPARTMENT / BRANCH]",
       12.5, C, bold=True, after=26, line=1.3)
r.para("Submitted by", 13, C, bold=True, after=8, line=1.15)
t = doc.add_table(rows=4, cols=2)
t.alignment = 1
for i in range(4):
    for j, txt in enumerate((f"[STUDENT {i+1} NAME]", f"[USN {i+1}]")):
        cp = t.rows[i].cells[j].paragraphs[0]
        cp.alignment = L if j == 0 else C
        r.runs(cp, txt, 12.5, bold=True)
fix_widths(t, [8.0, 5.0])
r.para("", after=10)
r.para("Under the guidance of", 12, C, after=2, line=1.15)
r.para("[GUIDE NAME], [DESIGNATION], [DEPARTMENT / ORGANISATION]", 12, C, bold=True, after=26, line=1.15)
r.para("DEPARTMENT OF [DEPARTMENT NAME]", 13, C, bold=True, after=2, line=1.15)
r.para("[ACADEMIC YEAR, e.g. 2026]", 13, C, bold=True, after=0, line=1.15)

# CERTIFICATE
r.page_break()
r.para("[INSTITUTION NAME]", 14, C, bold=True, after=0, line=1.15)
r.para("[(Autonomous / Affiliated status)] · [Affiliation and accreditation line]", 11, C, after=0, line=1.15)
r.para("[Institution address]", 11, C, after=6, line=1.15)
p = r.para("Department of [DEPARTMENT NAME]", 12.5, C, bold=True, after=20, line=1.15)
r._bottom_rule(p, "000000", "12")
p = r.para("", 16, C, after=22, line=1.15)
rr = p.add_run("CERTIFICATE"); set_font(rr, 16, bold=True, italic=True); rr.underline = True
r.para("This is to certify that the Project Based Learning on [COURSE NAME] – [COURSE CODE] titled "
       f"**“{TITLE.upper()}”** is carried out by **[STUDENT 1 NAME] – [USN 1], [STUDENT 2 NAME] – [USN 2], "
       "[STUDENT 3 NAME] – [USN 3], [STUDENT 4 NAME] – [USN 4]**, bonafide students of [INSTITUTION NAME], "
       "in partial fulfilment for the award of the degree of Bachelor of Engineering in [DEPARTMENT / BRANCH] of "
       "[UNIVERSITY NAME] during the year [ACADEMIC YEAR], under the guidance of **[GUIDE NAME]**, [DESIGNATION], "
       "[ORGANISATION].", 12, J, after=70, line=1.5)
t = doc.add_table(rows=4, cols=2)
for j, col in enumerate((["[FACULTY IN-CHARGE NAME]", "[Designation]", "Department of [DEPARTMENT NAME]", "[Signature]"],
                         ["[HEAD OF DEPARTMENT NAME]", "[Designation]", "Department of [DEPARTMENT NAME]", "[Signature]"])):
    for i, txt in enumerate(col):
        cp = t.rows[i].cells[j].paragraphs[0]
        cp.alignment = C
        r.runs(cp, txt, 12, bold=(i == 0))
fix_widths(t, [7.9, 7.9])

# DEPARTMENT VISION AND MISSION (section 2, no border, no number)
s2 = r.new_section()
p = r.para("", 14, C, after=30, line=1.15)
rr = p.add_run("DEPARTMENT VISION AND MISSION"); set_font(rr, 14, bold=True); rr.underline = True
r.para("**Vision of the Department:**", 12, L, after=2, line=1.3)
r.para("[Paste the official vision statement of the department here, exactly as published by the department.]", 12, J, after=20)
r.para("**Mission of the Department:**", 12, L, after=2, line=1.3)
r.bullets(["[Mission statement 1]", "[Mission statement 2]", "[Mission statement 3]", "[Mission statement 4]"])

# =====================================================================================
# PRELIMINARY PAGES (roman)
# =====================================================================================
s3 = r.new_section("lowerRoman", 1)
r.roman_footer(s3)
r.para("ABSTRACT", 16, C, bold=True, after=16, line=1.15)
abstract = [
    "College students in India typically manage two kinds of learning at the same time: the academic programme "
    "defined by their university (a syllabus, an academic calendar, internal tests and semester examinations) and "
    "personal skills they choose to build, such as programming or spreadsheet modelling. These are usually handled "
    "with unconnected tools — PDF syllabi, calendars, notes, videos, flash-card applications and general-purpose AI "
    "chatbots — none of which knows what the student actually understands, which topics a new topic depends on, or how "
    "much time remains before an examination. As a result, progress is often measured by time spent or pages read "
    "rather than by demonstrated understanding, weak prerequisite knowledge goes unnoticed, and exam preparation is "
    "planned by guesswork.",
    "This project presents the **Smart Study Organizer**, a full-stack web application that brings both journeys into "
    "one account. The **College Learning** section turns a syllabus (uploaded as PDF or text, or entered manually and "
    "always confirmed by the student) into subjects, units and topics, records exams, and generates a deterministic "
    "exam-preparation plan. The **My Skill Development** section offers curated skill tracks and student-defined goals "
    "with week-by-week roadmaps and projects. Both sections share one learning engine: a lesson Studio, a practice "
    "engine that grades eleven question types on the server, a rule-based **evidence-driven mastery engine** "
    "(exponential moving average with a seven-state transition table), a prerequisite **dependency graph** with cycle "
    "detection and Kahn's topological ordering, a seven-step **knowledge-gap diagnosis**, **spaced review** at expanding "
    "intervals, a ranked “what next” dashboard, a resource organiser and a motivation layer (XP, streaks, badges) that "
    "rewards only real learning actions.",
    "The system follows a layered client–server architecture: a React 19 + TypeScript single-page application "
    "communicates over a JSON REST API (135 documented paths) with a Java 21 / Spring Boot 4.2 backend, which holds all "
    "business rules and stores all data in PostgreSQL 16 through Spring JDBC with parameterised, user-scoped queries "
    "(64 tables created by 11 Flyway migrations). Authentication uses server-side sessions stored in PostgreSQL, CSRF "
    "protection, BCrypt password hashing and login rate limiting. An optional AI layer (Anthropic or OpenAI-compatible "
    "providers behind a single Java gateway with budgets, retries and validated JSON output) can generate lessons, "
    "structure extracted documents and power a tutor companion; the application remains fully usable without an AI key.",
    "The implementation was verified with automated tests that were executed for this report: 252 backend unit and "
    f"integration tests against a real PostgreSQL database (0 failures, 1 intentionally skipped), 56 frontend component "
    f"tests, and {E2E['summary']} end-to-end browser tests with accessibility scans. Live AI calls and the external code "
    "runner were not available during development and are reported as not executed. The project demonstrates how "
    "established learning-science principles — mastery learning, retrieval practice, spaced repetition and "
    "prerequisite-aware sequencing — can be implemented as transparent, testable rules in a conventional Java web stack.",
]
for a in abstract:
    r.para(a, 12, J, after=8)

# CONTENTS
r.page_break()
p = r.para("", 16, C, after=14, line=1.15)
rr = p.add_run("CONTENTS"); set_font(rr, 16, bold=True); rr.underline = True
TOC = PAGES.get("toc") or [["ch", str(i), t, "--"] for i, t in enumerate(
    ["Introduction", "Literature Survey", "System Requirements", "System Design", "Implementation Methods",
     "Testing and Conclusion"], 1)] + [["ch", "", "References", "--"], ["ch", "", "Institution Vision and Mission", "--"]]
t = doc.add_table(rows=1, cols=3)
t.style = "Table Grid"; t.alignment = 1
for i, (h, w) in enumerate((("Chapter", 2.4), ("Title", 9.6), ("Page No.", 2.6))):
    c = t.rows[0].cells[i]; c.width = Cm(w)
    cp = c.paragraphs[0]; cp.alignment = C; set_font(cp.add_run(h), 12, bold=True)
for kind, ch, title, page in TOC:
    cells = t.add_row().cells
    for i, (v, w) in enumerate(((ch, 2.4), (title, 9.6), (page, 2.6))):
        cells[i].width = Cm(w)
        cp = cells[i].paragraphs[0]; cp.alignment = L if i == 1 else C
        big = kind == "ch"
        cp.paragraph_format.space_before = Pt(3 if big else 0); cp.paragraph_format.space_after = Pt(3 if big else 0)
        if i == 1 and not big:
            cp.paragraph_format.left_indent = Cm(0.6)
        set_font(cp.add_run(v), 11.5 if big else 10.5, bold=big)
fix_widths(t, [2.4, 9.6, 2.6])

# LIST OF FIGURES / TABLES (filled from the first build)
FIGS = PAGES.get("figs", [])
TABS = PAGES.get("tabs", [])
r.page_break()
p = r.para("", 16, C, after=10, line=1.15)
rr = p.add_run("LIST OF FIGURES"); set_font(rr, 16, bold=True); rr.underline = True
for label, cap, page in FIGS:
    p = r.para("", 11, L, after=1, line=1.15)
    p.paragraph_format.tab_stops.add_tab_stop(Cm(2.3))
    p.paragraph_format.tab_stops.add_tab_stop(Cm(15.6), alignment=2, leader=1)
    set_font(p.add_run(f"{label}\t{cap}\t{page}"), 11)
r.page_break()
p = r.para("", 16, C, after=10, line=1.15)
rr = p.add_run("LIST OF TABLES"); set_font(rr, 16, bold=True); rr.underline = True
for label, cap, page in TABS:
    p = r.para("", 11, L, after=1, line=1.15)
    p.paragraph_format.tab_stops.add_tab_stop(Cm(2.3))
    p.paragraph_format.tab_stops.add_tab_stop(Cm(15.6), alignment=2, leader=1)
    set_font(p.add_run(f"{label}\t{cap}\t{page}"), 11)

# =====================================================================================
# MAIN MATTER
# =====================================================================================
s4 = r.new_section("decimal", 1)
r.main_header_footer(s4, SHORT, "Dept. of [DEPARTMENT]", "[YEAR]")

# ---------------------------------- CHAPTER 1 ----------------------------------
r.chapter(1, "Introduction", first=True)
r.h1("1.1 Overview")
for t_ in [
    "Engineering and commerce students carry two learning loads at once. The first is fixed by the university: a "
    "syllabus divided into subjects, units and topics, an academic calendar, internal assessments and semester "
    "examinations whose dates and portions change during the term. The second is self-directed: skills such as "
    "programming, data analysis or spreadsheet modelling that students pursue for internships, placements or personal "
    "interest. Both loads depend on the same scarce resource — the student's weekly study time — and both suffer from "
    "the same problem: it is hard to know what has really been understood, what a new topic depends on, and what is "
    "the most useful thing to do next.",
    "The Smart Study Organizer is a full-stack web application built to address this problem. One account gives the "
    "student two functional sections, **College Learning** and **My Skill Development**, which are kept separate in "
    "their records (an academic topic and a skill concept never share mastery data) but are served by one shared "
    "learning engine. Every learning activity produces *evidence* (a graded answer), and only evidence can change the "
    "student's mastery state; opening a lesson, watching a video or ticking a box cannot. Plans, recommendations and "
    "rewards are computed from that evidence by rules written in Java, so that every number shown to the student comes "
    "with a plain-language reason.",
    "The application combines the following capabilities into one system:",
]:
    r.para(t_)
r.bullets([
    "syllabus organisation from uploaded documents or manual entry, always reviewed and confirmed by the student;",
    "a lesson Studio and a practice engine that grades answers on the server;",
    "an evidence-based mastery engine with a seven-state learning model and spaced review;",
    "a prerequisite dependency graph, knowledge maps and a seven-step knowledge-gap diagnosis;",
    "a deterministic exam-preparation planner and week-by-week skill roadmaps;",
    "a ranked “Must do / Should do / Explore” dashboard that balances both sections;",
    "a resource organiser with explainable recommendations, and a motivation layer of XP, streaks and badges;",
    "an optional AI companion, lesson generator and document structurer behind a single server-side gateway.",
])
r.h1("1.2 Existing System and Drawbacks")
r.h2("Existing System:")
r.para("Students today usually organise their learning with a combination of general-purpose tools: the syllabus "
       "as a PDF from the university portal, a phone calendar or paper timetable for exams, notes applications, video "
       "platforms for explanations, flash-card or quiz applications for revision, spreadsheets or to-do lists for "
       "planning, and, increasingly, general-purpose AI chatbots for explanations. Learning-management systems used by "
       "colleges focus on distributing course material and collecting assignments for a whole class rather than on the "
       "individual student's understanding. Each of these tools works in isolation, and the student is responsible for "
       "connecting them.")
r.h2("Drawbacks:")
r.para("Because the existing tools do not share a model of what the student knows, they cannot answer the questions "
       "that matter most during a semester. The main drawbacks observed are:")
r.bullets([
    "Progress is measured by activity (time spent, videos watched, pages read) instead of demonstrated understanding.",
    "Prerequisite relationships between topics are invisible, so a weak foundation is discovered only after repeated failure.",
    "Exam timetables, portions and available study time are not combined into a realistic, adjustable plan.",
    "Revision happens once, close to the exam, instead of at spaced intervals that support long-term retention.",
    "Academic study and personal skill development compete for time without any tool balancing the two.",
    "General-purpose AI chatbots may give fluent but unverified answers and have no knowledge of the student's syllabus or progress.",
    "Gamified applications often reward screen time or streaks for their own sake, which can encourage shallow use.",
    "Data about the student's learning is scattered across services with different privacy terms.",
])
r.h1("1.3 Proposed System")
r.para("The proposed system is a single web application in which every feature reads from and writes to one "
       "consistent learning record stored in PostgreSQL. All business rules — grading, mastery, planning, ranking, "
       "rewards — are implemented in the Java backend and are therefore testable and explainable; the React frontend "
       "only displays results and sends the student's actions. The main components are:")
r.bullets([
    "**Academic organiser** – college/programme/regulation catalogue, semester set-up, document upload with PDF text "
    "extraction (Apache PDFBox), a review-and-confirm screen, subjects → units → topics, academic calendar and exams.",
    "**Skill organiser** – eleven skill tracks (two with full curated content: Python Fundamentals and Excel for Finance), "
    "student-defined goals, roadmaps spread over weeks, and projects with milestones.",
    "**Learning Studio and practice engine** – curated lessons with inline check questions; practice sessions, quizzes, "
    "retention checks and mock exams; server-side evaluators for MCQ, multi-select, true/false, fill-in-the-blank, "
    "numerical, ordering, short and long answers (rubrics), code and journal entries.",
    "**Adaptive engine** – error classification, an evidence-based mastery engine, adaptation rules that step difficulty "
    "up or down, spaced review, prerequisite dependency graph and gap diagnosis.",
    "**Planning and intelligence** – exam planner with triage, skill planner, exam readiness shown separately from "
    "mastery, and a next-activity ranker that fills the dashboard lanes.",
    "**Motivation, resources and companion** – an idempotent XP ledger, streak rules with freezes, badges and missions; "
    "a resource organiser with explainable ranking; an optional AI companion that reads the student's context but never writes data.",
])
r.h1("1.4 Objectives")
r.bullets([
    "To design and implement a full-stack web application in which College Learning and My Skill Development are both "
    "functional and reachable in one tap, while their records remain separate.",
    "To model learning progress as evidence-based mastery states, so that a single quiz can never mark a topic as mastered.",
    "To represent prerequisite relationships as a directed acyclic graph and use it for ordering, knowledge maps and gap diagnosis.",
    "To generate a deterministic, explainable exam-preparation plan from exam dates, portions, mastery and the student's available time.",
    "To recommend the next most useful activity across both sections using transparent scoring rules.",
    "To keep the application fully useful without an AI key, and to integrate AI only through a budgeted, validated server-side gateway.",
    "To protect student data with session-based authentication, CSRF protection, user-scoped queries and data export/deletion.",
    "To verify the system with automated unit, integration, component, end-to-end and accessibility tests.",
], numbered=True)
r.h1("1.5 Scope of the Project")
r.para("**In scope (implemented in this release):** a responsive web application for students aged 18 or older "
       "(desktop, tablet and mobile layouts); user registration, onboarding and preferences; both learning sections; the "
       "shared learning engine described above; administrator functions (verification queue, curated-resource review, "
       "content reports, AI usage overview and password reset); data export and account deletion; optional AI and "
       "code-runner integrations configured by environment variables; a clearly labelled demonstration data set "
       "(“SAMPLE DATA — not a real curriculum”) that loads only with the `demo` profile.")
r.para("**Out of scope (documented as future enhancements and shown as “Coming later” in the interface):** native "
       "mobile applications, voice conversations, 3D avatars, reading of scanned documents (OCR), photo answer upload, "
       "study groups, college ERP integration, push and e-mail notifications, offline lessons and support for students "
       "under 18. The system has not yet been deployed for real students; a pilot validation plan is part of the project "
       "documentation.")
r.h1("1.6 Advantages of the Proposed System")
r.bullets([
    "One account and one learning record for both academic study and skill development.",
    "Mastery is based on evidence (variety of questions, unseen questions, application questions and retention after a week), not on activity.",
    "Every state change, plan item and recommendation carries a plain-language reason.",
    "Weak prerequisites are detected and repaired through a guided seven-step gap check.",
    "Exam plans are deterministic, respect a 15% time buffer and list (never silently drop) topics that do not fit.",
    "Spaced review schedules retention checks automatically at 1, 3, 7, 14, 30 and 60 days.",
    "Works completely without AI; when AI is connected its output is labelled and nothing is saved without confirmation.",
    "Strong separation of concerns: all rules in Java, all data in PostgreSQL, a thin React client.",
    "Accessible and responsive interface (keyboard navigation, AA colours, 44 px touch targets, light and dark themes).",
])

# ---------------------------------- CHAPTER 2 ----------------------------------
r.chapter(2, "Literature Survey")
r.para("The literature survey covers the learning-science foundations that the adaptive engine implements, the "
       "student-modelling approaches that informed the mastery model, the graph algorithm used for prerequisite "
       "ordering, and research on motivational design and large language models in education. Each source below was "
       "checked against its publisher or indexing record (see Report_References.md).")
LIT = [
    ("[1] B. S. Bloom, “The 2 Sigma Problem: The Search for Methods of Group Instruction as Effective as One-to-One "
     "Tutoring,” *Educational Researcher*, vol. 13, no. 6, pp. 4–16, 1984.",
     ["The paper titled *“The 2 Sigma Problem”* by B. S. Bloom addresses a central question of education: why students "
      "taught one-to-one by a tutor perform far better than students taught in a conventional classroom, and whether "
      "group instruction can be organised to achieve similar results. Bloom reports studies in which students tutored "
      "individually with mastery-learning techniques performed about two standard deviations above students taught "
      "conventionally — the average tutored student outperformed roughly 98% of the comparison group.",
      "The methodology compares conventional instruction, mastery learning (in which students must reach a criterion "
      "on formative tests before moving on, with corrective work when they do not) and one-to-one tutoring. Bloom then "
      "surveys variables that could be altered in group settings — for example improving students' prerequisite "
      "knowledge, the quality of instruction and feedback-corrective procedures — as ways to approach the tutoring effect.",
      "**Relevance to this project:** the Smart Study Organizer adopts the mastery-learning principle directly: a topic "
      "progresses only when graded evidence meets explicit criteria, and failures on a topic that depends on weak "
      "prerequisites trigger a corrective gap check. **Gap:** Bloom describes the goal and the instructional conditions, "
      "not a software system; human tutoring and manual formative testing are costly to scale."]),
    ("[2] A. T. Corbett and J. R. Anderson, “Knowledge Tracing: Modeling the Acquisition of Procedural Knowledge,” "
     "*User Modeling and User-Adapted Interaction*, vol. 4, no. 4, pp. 253–278, 1994.",
     ["This paper introduces *knowledge tracing*, the student-modelling method used in the ACT Programming Tutor to "
      "estimate whether a student has learned each rule of a skill while they practise. The problem addressed is how a "
      "tutoring system can decide, from a stream of correct and incorrect answers, when a student has mastered a skill "
      "and should move on.",
      "The method models each skill as learned or unlearned and updates the probability that it is learned after every "
      "attempt using four parameters: the initial probability of knowing the skill, the probability of learning it at "
      "each opportunity, the probability of guessing correctly and the probability of slipping. Practice continues "
      "until the estimated probability reaches a mastery criterion. The authors evaluate how well the model predicts "
      "students' test performance.",
      "**Relevance to this project:** the mastery engine follows the same idea of updating a per-concept estimate after "
      "each graded attempt and using a mastery criterion, but deliberately uses a simpler, deterministic rule (an "
      "exponential moving average plus evidence conditions) because no historical data exist yet to fit knowledge-tracing "
      "parameters. **Gap:** knowledge tracing needs parameters estimated from data and does not by itself require "
      "variety of evidence or retention over time; fitting a probabilistic model from pilot data is listed as future work."]),
    ("[3] P. Brusilovsky and E. Millán, “User Models for Adaptive Hypermedia and Adaptive Educational Systems,” in "
     "*The Adaptive Web*, LNCS vol. 4321, Springer, 2007, pp. 3–53.",
     ["This book chapter reviews the kinds of information that adaptive educational systems keep about learners — "
      "knowledge, interests, goals, background and individual traits — and the techniques used to represent and "
      "maintain it. The problem it addresses is how a system should represent what a learner knows so that content and "
      "navigation can be adapted to that learner.",
      "The chapter focuses on two families of knowledge models. *Overlay models* represent the learner's knowledge as "
      "values attached to each element of a domain model (for example each concept), while *uncertainty-based models* "
      "such as Bayesian networks represent knowledge probabilistically. It also discusses how relationships between "
      "domain concepts, such as prerequisites, are used for adaptation.",
      "**Relevance to this project:** the `concept_mastery` table is an overlay model — one score and state per student "
      "per concept — over a domain model of concepts linked by `concept_prerequisites`. Knowledge maps, the next-activity "
      "ranker and gap diagnosis all read this overlay. **Gap:** the chapter is a survey of modelling options; it leaves "
      "the choice of update rules and thresholds to the system designer."]),
    ("[4] K. VanLehn, “The Relative Effectiveness of Human Tutoring, Intelligent Tutoring Systems, and Other Tutoring "
     "Systems,” *Educational Psychologist*, vol. 46, no. 4, pp. 197–221, 2011.",
     ["VanLehn reviews experiments that compare human tutoring, computer tutoring and no tutoring. Computer tutors are "
      "classified by the granularity of their interaction: answer-based systems that respond only to final answers, "
      "step-based systems that give feedback on each step, and substep-based systems.",
      "The review found that the widely held belief that effectiveness rises steadily as granularity becomes finer was "
      "not confirmed: step-based intelligent tutoring systems were reported to be nearly as effective as human tutors "
      "(effect sizes of about 0.76 and 0.79 respectively), and both were more effective than answer-based systems.",
      "**Relevance to this project:** most of the system's practice items are answer-based, but the design adds "
      "step-like support where possible — hints, worked solutions, misconception tags on wrong options, explanations "
      "of why an answer is correct and, when AI is connected, a tutor that gives hints only during graded attempts. "
      "**Gap:** building full step-based tutoring for every subject requires detailed domain models; the project "
      "documents this as a limitation."]),
    ("[5] N. J. Cepeda, H. Pashler, E. Vul, J. T. Wixted and D. Rohrer, “Distributed Practice in Verbal Recall Tasks: "
     "A Review and Quantitative Synthesis,” *Psychological Bulletin*, vol. 132, no. 3, pp. 354–380, 2006.",
     ["This meta-analysis examines the *spacing effect*: the finding that practice distributed over time leads to better "
      "long-term retention than the same amount of massed practice. The authors analyse 839 assessments of distributed "
      "practice from 317 experiments reported in 184 articles, paying attention to the gap between study sessions and "
      "the delay until the final test.",
      "The synthesis confirms a robust benefit of spaced practice and shows that the most effective gap between "
      "sessions depends on how long the information must be retained — longer retention intervals benefit from longer gaps.",
      "**Relevance to this project:** the `SpacedReview` component schedules retention checks at expanding intervals "
      "(1, 3, 7, 14, 30 and 60 days), advancing after a passed check and resetting to one day after a failed one, and "
      "the mastery rule requires a retention check passed at least seven days after understanding was first shown. "
      "**Gap:** the paper studies verbal recall in controlled settings; the specific interval ladder used here is an "
      "engineering choice informed by, not derived from, the meta-analysis."]),
    ("[6] H. L. Roediger III and J. D. Karpicke, “Test-Enhanced Learning: Taking Memory Tests Improves Long-Term "
     "Retention,” *Psychological Science*, vol. 17, no. 3, pp. 249–255, 2006.",
     ["This paper studies the *testing effect*. In two experiments students read prose passages and then either took "
      "recall tests or restudied the passages. A final test was given after five minutes, two days or one week.",
      "Restudying gave slightly better results on the immediate test, but on the delayed tests students who had been "
      "tested retained considerably more than students who had restudied — even though restudying made students feel "
      "more confident.",
      "**Relevance to this project:** retrieval practice is the core activity of the system. Lessons contain inline check "
      "questions, practice and retention-check sessions are graded, and only graded answers change mastery; re-reading a "
      "lesson does not. **Gap:** the experiments used prose passages; the project assumes, without having measured it, "
      "that the effect carries over to the subjects and question types used in the app."]),
    ("[7] J. Dunlosky, K. A. Rawson, E. J. Marsh, M. J. Nathan and D. T. Willingham, “Improving Students' Learning With "
     "Effective Learning Techniques: Promising Directions From Cognitive and Educational Psychology,” *Psychological "
     "Science in the Public Interest*, vol. 14, no. 1, pp. 4–58, 2013.",
     ["This monograph evaluates ten learning techniques that students can use on their own: elaborative interrogation, "
      "self-explanation, summarisation, highlighting, the keyword mnemonic, imagery for text, rereading, practice testing, "
      "distributed practice and interleaved practice.",
      "Each technique is rated by whether its benefits generalise across learning conditions, student characteristics, "
      "materials and criterion tasks. Practice testing and distributed practice received the highest utility rating; "
      "rereading, highlighting and summarisation were rated low.",
      "**Relevance to this project:** the product is built around the two high-utility techniques — graded practice and "
      "spaced review — and the dashboard pushes the student towards them rather than towards passive reading. "
      "**Gap:** the review gives ratings, not a delivery mechanism; this project supplies one."]),
    ("[8] A. B. Kahn, “Topological Sorting of Large Networks,” *Communications of the ACM*, vol. 5, no. 11, "
     "pp. 558–562, 1962.",
     ["Kahn presents a general procedure for arranging the nodes of a network in *topological order*, so that every node "
      "appears after all nodes it depends on, and for detecting loops that make such an order impossible. The method "
      "repeatedly selects nodes with no remaining incoming dependencies and removes them, and handles larger networks "
      "more efficiently than earlier procedures.",
      "**Relevance to this project:** prerequisite relationships form a directed graph. `DependencyGraph.topologicalOrder()` "
      "implements Kahn's algorithm with a queue (prerequisites first, ties kept in insertion order) and the exam planner "
      "uses this order before applying priorities. New edges that would create a cycle are refused using a depth-first "
      "search with three-colour marking. **Gap:** a topological order alone says nothing about priority or time; the "
      "planner combines it with weights, readiness and capacity."]),
    ("[9] S. Deterding, D. Dixon, R. Khaled and L. Nacke, “From Game Design Elements to Gamefulness: Defining "
     "‘Gamification’,” in *Proc. 15th International Academic MindTrek Conference*, ACM, 2011, pp. 9–15.",
     ["This paper traces the origins of the term *gamification* and proposes defining it as the use of game design "
      "elements in non-game contexts, distinguishing it from serious games and from playful design.",
      "The definition clarifies that points, badges, levels and similar elements are design elements whose effect depends "
      "on how they are applied, rather than a guarantee of engagement.",
      "**Relevance to this project:** XP, streaks, badges and missions are used, but under explicit rules: XP is awarded "
      "only for meaningful learning actions through an idempotent ledger, practice XP is capped per day, streaks are "
      "protected by earned freezes and planned rest days, and the interface avoids guilt-based messages. **Gap:** the "
      "paper defines the concept; it does not prescribe which elements improve learning outcomes, which remains to be "
      "measured in a pilot."]),
    ("[10] E. Kasneci et al., “ChatGPT for Good? On Opportunities and Challenges of Large Language Models for "
     "Education,” *Learning and Individual Differences*, vol. 103, art. 102274, 2023.",
     ["This commentary discusses how large language models can support learners and teachers — for example by creating "
      "educational content, improving engagement and personalising learning — and the challenges they raise.",
      "The authors stress that learners and teachers need to understand the limitations and brittleness of these models, "
      "and highlight bias in outputs, the need for human oversight, potential misuse, and the importance of critical "
      "thinking and fact-checking strategies.",
      "**Relevance to this project:** these concerns shaped the AI design. AI is optional; every AI output is labelled; "
      "anything AI proposes that would change data (document drafts, topic tags, roadmaps) is saved only after the "
      "student confirms it; the tutor gives hints only during graded attempts; and the gateway enforces rate limits, "
      "token budgets and schema validation. **Gap:** the paper gives guidance, not an implementation; and the AI paths "
      "of this project have not yet been evaluated with a live model."]),
]
for head, paras_ in LIT:
    r.para(head, 12.5, J, bold=True, before=8, after=6, line=1.3, keep_next=True)
    for t_ in paras_:
        r.para(t_)
r.h2("Summary of the Survey and Research Gap")
r.table(["Ref.", "Key idea", "How it is used in this project"], [
    ["[1]", "Mastery learning and corrective feedback", "Topics advance only on evidence; gap checks repair weak prerequisites"],
    ["[2]", "Per-skill knowledge estimate updated per attempt", "Per-concept score updated by an EMA after each graded answer"],
    ["[3]", "Overlay learner model over a concept domain", "`concept_mastery` overlay on the concept/prerequisite graph"],
    ["[4]", "Step-level support approaches tutor effectiveness", "Hints, solutions, misconception feedback, hint-only tutor"],
    ["[5]", "Spacing effect", "Retention checks at 1–3–7–14–30–60 days"],
    ["[6]", "Testing effect", "Graded retrieval practice is the only source of mastery"],
    ["[7]", "Practice testing and distributed practice rated highest", "Dashboard prioritises practice and due reviews"],
    ["[8]", "Topological ordering and loop detection", "Prerequisite ordering in planner; cycle refusal"],
    ["[9]", "Definition of gamification", "XP/streak/badges only for meaningful learning"],
    ["[10]", "Opportunities and risks of LLMs in education", "Optional, labelled, budgeted AI with confirm-before-save"],
], [1.3, 6.0, 8.1], "Summary of the literature and its use in the project", "2", align_center_cols=(0,))
r.para("**Research gap.** The surveyed work establishes *what* helps learning (mastery criteria, retrieval practice, "
       "spacing, prerequisite-aware sequencing) and *how* learner knowledge can be modelled, but the tools students "
       "actually use rarely combine these principles, and almost never across both a university syllabus and "
       "self-chosen skills. This project addresses that gap by implementing the principles as explicit, unit-tested "
       "rules in one application, while keeping AI as an optional and controlled accelerator.")

# ---------------------------------- CHAPTER 3 ----------------------------------
r.chapter(3, "System Requirements")
r.h1("3.1 Hardware Requirements")
r.para("The application runs as three local processes during development (PostgreSQL, the Spring Boot backend and the "
       "Vite development server) and is used through a web browser. The values below are practical estimates for a "
       "comfortable developer set-up; they were not benchmarked. The automated tests were executed in a Linux cloud "
       "container, and the application was also started successfully on a Windows laptop with Java 26 and a native "
       "PostgreSQL 16.16 installation.")
r.table(["Component", "Minimum", "Recommended"], [
    ["Processor", "64-bit dual-core CPU", "Quad-core CPU (faster Maven/Vite builds)"],
    ["RAM", "8 GB", "16 GB (backend, database, browser and IDE together; Testcontainers)"],
    ["Storage", "5 GB free (JDK, Node modules, Maven cache, database)", "SSD with 10 GB or more free"],
    ["Display", "1366 × 768", "1920 × 1080; the UI also supports 360 px-wide phones"],
    ["Network", "Needed once to download dependencies", "Needed for optional AI provider and Judge0"],
    ["GPU", "Not required", "Not required (AI runs at the external provider)"],
], [3.2, 5.4, 6.8], "Hardware requirements", "3")
r.h1("3.2 Software Requirements")
r.table(["Category", "Software (version used)"], [
    ["Operating system", "Windows 10/11, macOS or Linux (tests executed on Linux)"],
    ["Programming languages", "Java 21 (backend), TypeScript (frontend), SQL (PostgreSQL dialect)"],
    ["Backend framework", "Spring Boot 4.2.0 (Spring Framework 7.1, Spring Security 7, Jackson 3)"],
    ["Data access", "Spring JDBC with NamedParameterJdbcTemplate (no JPA/Hibernate), HikariCP connection pool"],
    ["Database", "PostgreSQL 16; schema managed by Flyway (11 migrations); sessions via Spring Session JDBC"],
    ["Frontend", "React 19.3, Vite 8.4, react-router 8.5, TanStack Query 5, zustand 5, Radix UI primitives"],
    ["API documentation", "springdoc-openapi 3.2.1 (OpenAPI document with 135 paths)"],
    ["Document processing", "Apache PDFBox 3.0.8"],
    ["Testing", "JUnit 5, Spring Boot Test, Testcontainers (PostgreSQL 16), JaCoCo 0.8.13; Vitest 5, Testing Library, MSW 3; Playwright 1.63 with axe-core"],
    ["Build tools", "Maven 3.9.11 (wrapper), npm, Docker / Docker Compose (optional, for PostgreSQL)"],
    ["Development tools", "Git, any Java IDE (IntelliJ IDEA / VS Code), a Chromium-based browser"],
    ["Optional external services", "AI provider: Anthropic Messages API or an OpenAI-compatible endpoint; Judge0 code runner"],
], [4.2, 11.2], "Software requirements", "3")
r.h1("3.3 Software Description")
r.para("The Smart Study Organizer is a modular client–server application. The backend is a single Spring Boot "
       "application organised *package by feature* (`academic`, `document`, `skills`, `studio`, `practice`, `mastery`, "
       "`planner`, `intelligence`, `motivation`, `resource`, `companion`, `ai`, and others), each containing its controller, "
       "service, repository and DTO classes. The frontend is a single-page application whose routes are loaded lazily. "
       "The system performs the following major tasks:")
r.bullets([
    "**User management:** registration with an 18+ confirmation, privacy-notice version and detected (editable) time zone; "
    "sign-in with server-side sessions; preferences, onboarding, password change, export and deletion.",
    "**Academic ingestion:** catalogue search, semester set-up, curriculum matching on institution + programme + "
    "regulation + semester + academic year, document upload, PDF text extraction, draft review and confirmation.",
    "**Teaching and assessment:** curated lessons with check questions, practice sessions of several types, automatic "
    "grading, hints, solutions and mistake analysis.",
    "**Adaptive learning:** mastery updates, error classification, difficulty adaptation, spaced review, knowledge maps "
    "and gap diagnosis.",
    "**Planning:** exam plans with triage and replanning, skill roadmaps, readiness estimates.",
    "**Guidance and motivation:** the ranked dashboard, resource recommendations, XP, streaks, badges and missions.",
    "**Administration and operations:** verification queue, resource review, reports, AI usage, health and status endpoints.",
])
r.h1("3.4 Libraries and Frameworks")
r.table(["Library / framework", "What it does in this project"], [
    ["Spring Boot (webmvc, validation)", "REST controllers, request validation with Bean Validation, dependency injection, configuration profiles (dev, demo, test, prod)"],
    ["Spring Security", "Filter chain, session authentication, CSRF protection, role checks (STUDENT, ADMIN), JSON 401/403 responses"],
    ["Spring JDBC", "All SQL through NamedParameterJdbcTemplate with named parameters and RowMappers"],
    ["Spring Session JDBC", "Stores login sessions in PostgreSQL so they survive backend restarts"],
    ["Flyway", "Creates and versions the schema from V1__baseline.sql to V11__motivation_resources.sql"],
    ["PostgreSQL JDBC driver", "Connection to PostgreSQL 16; jsonb columns for flexible question specifications and drafts"],
    ["Apache PDFBox", "Extracts text page by page from uploaded PDF syllabi; detects scanned (image-only) PDFs"],
    ["springdoc-openapi", "Generates the OpenAPI description and Swagger UI in development (disabled in production)"],
    ["java.net.http.HttpClient", "Calls the AI provider and Judge0 without a vendor SDK"],
    ["React + react-router", "Component-based UI and client-side routing with lazy-loaded pages and route guards"],
    ["TanStack Query", "Server-state caching, loading/error states and cache invalidation after mutations"],
    ["axios", "HTTP client; adds the X-XSRF-TOKEN header and normalises error responses"],
    ["zustand", "Small UI-only store (theme, companion panel state)"],
    ["Radix UI primitives", "Accessible dialogs, menus, tabs, switches, popovers and tooltips"],
    ["Mermaid, KaTeX, CodeMirror 6", "Diagrams, mathematics and a Python code editor inside lessons (loaded lazily)"],
    ["JUnit 5, Testcontainers, JaCoCo", "Backend unit and integration tests against a real PostgreSQL 16 container; coverage"],
    ["Vitest, Testing Library, MSW", "Frontend component tests with a mocked API"],
    ["Playwright, axe-core", "End-to-end browser tests (desktop and Pixel 7) and accessibility scans"],
], [5.0, 10.4], "Libraries and frameworks and their purpose", "3")

# ---------------------------------- CHAPTER 4 ----------------------------------
r.chapter(4, "System Design")
r.h1("4.1 High-Level Design")
r.para("The Smart Study Organizer follows a three-tier, layered architecture. The client tier is a React single-page "
       "application that renders data and collects input but contains no business rules. The application tier is a "
       "Spring Boot backend that receives JSON requests, authenticates the user, validates input, executes business "
       "rules inside transactions and publishes domain events. The data tier is a PostgreSQL database that stores all "
       "application data, including login sessions, plus a local folder for uploaded files. Two optional external "
       "services — an AI provider and the Judge0 code runner — are reached only from the backend, so their keys never "
       "reach the browser.")
r.figure("arch", str(DIA / "fig4_1_system_architecture.png"), "System architecture of the Smart Study Organizer", 14.5)
r.para("Figure 4.1 shows the path of every request. The browser sends HTTPS/JSON requests carrying the session cookie "
       "and, for state-changing requests, an X-XSRF-TOKEN header. The Spring Security filter chain loads the session "
       "from PostgreSQL, verifies the CSRF token and the user's role, and applies the login rate limit. Controllers "
       "validate DTOs and delegate to feature services, which run the business rules in transactions and communicate "
       "through domain events. Repositories issue parameterised SQL that always includes the current user's id. "
       "Optional services are reached through the AiGateway and CodeRunner abstractions.")
r.h2("Major Components and Module Classification")
r.figure("mods", str(DIA / "fig4_2_module_classification.png"), "Module classification (backend packages)", 15.5)
r.table(["Module (package)", "Responsibility", "Key classes"], [
    ["common", "Exceptions, RFC 7807 problem responses, JDBC base classes, security configuration, time", "GlobalExceptionHandler, BaseJdbcRepository, SqlBuilder, SecurityConfig, LoginRateLimiter, UserTimeService"],
    ["auth, user, account", "Registration, sign-in, profile, preferences, onboarding, export, deletion", "AuthService, AdminBootstrap, UserService, AccountService"],
    ["catalog, academic", "Institutions, programmes, regulations, curricula, syllabus, calendar, exams, sharing", "CatalogService, CurriculumMatcher, SyllabusService, ExamService"],
    ["document", "Upload, text extraction, draft structuring, review and confirmation", "DocumentService, TextExtractor, DraftStructurer, DraftImporter"],
    ["question", "Question bank, past-paper import, pattern counting", "QuestionService, PatternCounter"],
    ["skills", "Tracks, goals, roadmaps, projects and milestones", "SkillService, SkillRoadmapService, ProjectService"],
    ["studio", "Lessons, teaching strategies, lesson validation", "LessonService, TeachingStrategy, LessonValidator"],
    ["practice", "Sessions, evaluators, mistakes, code runner", "PracticeService, EvaluatorFactory, MistakeAnalyzer, CodeRunner"],
    ["mastery", "Mastery engine, errors, adaptation, spaced review, graph, gaps, knowledge maps", "MasteryEngine, ErrorClassifier, AdaptationRules, SpacedReview, DependencyGraph, GapService"],
    ["planner", "Exam plans, skill plans, readiness, replanning", "AbstractPlanner, ExamPlanner, SkillPlanner, Readiness"],
    ["intelligence", "Dashboard and next-activity lanes", "DashboardService, NextActivityRanker"],
    ["motivation, resource", "XP, streaks, badges, missions; resources and ranking", "XpService, StreakRules, BadgeService, ResourceRanker"],
    ["companion, ai", "Companion settings, conversations, tutor; AI gateway and providers", "TutorService, ContextBuilder, AiGateway, AnthropicProvider"],
    ["admin, system, demo, seed", "Administration, status, sample data, curated content", "AdminService, SystemStatusService, DemoDataLoader, SeedLoader"],
], [3.2, 6.0, 6.2], "Backend modules, responsibilities and key classes", "4", size=9.5)
r.h2("Communication Between Components")
r.para("The frontend communicates with the backend only through the REST API. Pages use TanStack Query hooks, which "
       "call a shared axios client; the client attaches the CSRF header and converts every error into a uniform "
       "`ApiError` object containing the machine-readable `code`, the HTTP status and a friendly message. On the server, "
       "components communicate in three ways: direct method calls from controllers to services and from services to "
       "repositories; **domain events** (Observer pattern) such as `AttemptGradedEvent`, `MasteryChangedEvent`, "
       "`ExamChangedEvent` and `LearningActionEvent`; and SQL over JDBC to PostgreSQL. Mastery is updated by a synchronous "
       "listener in the same transaction as the graded attempt, so mastery can never disagree with the evidence, while "
       "XP, streaks and replanning run in after-commit listeners so that a failure there cannot roll back learning evidence.")
r.h1("4.2 Detailed Design")
r.h2("Data Flow Diagrams")
r.figure("dfd0", str(DIA / "fig4_3_dfd_level0.png"), "Data flow diagram – Level 0 (context diagram)", 12.0)
r.para("The context diagram (Figure 4.3) treats the system as a single process. Students supply registration details, "
       "syllabus documents, exams, goals and answers, and receive lessons, feedback, mastery states, plans and progress. "
       "Administrators send verification decisions and receive queues, reports and AI usage figures. The AI provider "
       "and Judge0 are optional external entities that receive only the minimum data required for a request.")
r.figure("dfd1", str(DIA / "fig4_4_dfd_level1.png"), "Data flow diagram – Level 1", 13.5)
r.para("Figure 4.4 decomposes the system into seven processes and six data stores. Process 2.0 turns uploaded or typed "
       "syllabi into curricula and concepts (D2). Process 3.0 delivers lessons and practice and records attempts (D3). "
       "Each graded attempt flows to process 4.0, which updates `concept_mastery` and its audit trail (D4), and — after "
       "the transaction commits — to process 7.0, which writes the XP ledger and streaks (D6). Processes 5.0 and 6.0 "
       "read mastery to plan exams and roadmaps (D5) and to rank the next activities shown to the student.")
r.h2("Use Case Diagram")
r.figure("uc", str(DIA / "fig4_5_use_case.png"), "Use case diagram", 11.5)
r.para("The use case diagram (Figure 4.5) shows the two human actors. The student can register and sign in, complete "
       "onboarding, set up a semester (which includes reviewing and confirming the extracted draft), add exams and "
       "obtain a study plan, choose a skill track or goal, study lessons, practise, explore knowledge maps and run gap "
       "checks, chat with the companion, organise resources, view progress and rewards, and export or delete their data. "
       "The administrator verifies shared curriculum data, reviews curated resources and content reports, monitors AI "
       "usage and can reset a student's password. The AI provider participates only in the companion and in optional "
       "draft structuring.")
r.h2("Class Diagrams")
r.figure("cls1", str(DIA / "fig4_6a_class_grading_mastery.png"), "Class diagram – grading and mastery", 15.0)
r.para("Figure 4.6 shows the grading and mastery classes. `PracticeService` obtains a `QuestionEvaluator` from the "
       "`EvaluatorFactory` (Strategy and Factory patterns); the concrete evaluators handle choice, text/numeric, rubric, "
       "code and journal questions. After saving the attempt, the service publishes an `AttemptGradedEvent`. "
       "`MasteryService` listens to it, classifies the error with `ErrorClassifier`, applies the pure `MasteryEngine` to "
       "the student's `MasteryRow` (whose state is the `MasteryState` enumeration) and asks `AdaptationRules` whether the "
       "next step should be easier, harder or a prerequisite diagnosis. `SpacedReview` provides the review intervals.")
r.figure("cls2", str(DIA / "fig4_6b_class_planning_ai.png"), "Class diagram – planning and AI gateway", 11.5)
r.para("Figure 4.7 shows the planning and AI classes. `AbstractPlanner<I>` implements the Template Method pattern: it "
       "fixes the skeleton (days, capacity with 15% slack, 25–50 minute sessions) and lets `ExamPlanner` and "
       "`SkillPlanner` decide what goes into each slot. `ExamPlanner` uses `DependencyGraph` for prerequisite order and "
       "`Readiness` for priorities. `AiGateway` depends only on the `AiProvider` interface, which has three "
       "implementations chosen at start-up by configuration.")
r.h2("Sequence Diagram")
r.figure("seq", str(DIA / "fig4_7_sequence_answer.png"), "Sequence diagram – submitting a practice answer", 15.5)
r.para("Figure 4.8 traces the most important interaction in the system. The student's answer is posted to "
       "`/api/practice/sessions/{id}/answers`. The controller passes the authenticated user's id (never an id from the "
       "request body) to `PracticeService`, which loads the session with an ownership check (a foreign session returns "
       "404), grades the answer with the matching evaluator, analyses the mistake if the answer is wrong and saves the "
       "attempt. Publishing `AttemptGradedEvent` triggers `MasteryService` synchronously in the same transaction; it "
       "writes `concept_mastery` and a `mastery_events` row with a plain-language explanation. After the transaction "
       "commits, `MotivationListener` awards XP and updates the streak. The response contains the result and feedback.")
r.h2("Activity Diagram")
r.figure("act", str(DIA / "fig4_8_activity.png"), "Activity diagram – student learning workflow", 8.8)
r.para("The activity diagram (Figure 4.9) shows a typical student journey. After registration and optional onboarding "
       "the student chooses a section. In College Learning they set up the semester, confirm the draft and generate an "
       "exam plan; in My Skill Development they choose a track or goal and receive a roadmap. Both paths lead to the "
       "dashboard, from which lessons and questions are opened. Each answer is graded and mastery is updated; if a "
       "knowledge gap is suspected the seven-step gap check runs and returns the student to the original topic. XP, "
       "streaks and replanning follow, and the loop continues until the student signs out.")
r.h2("Database Design (ER Diagram)")
r.figure("er", str(DIA / "fig4_9_er_diagram.png"), "Entity–relationship diagram of the core tables", 14.0)
r.para("Figure 4.10 shows the core relationships. `users` owns preferences, academic profiles, documents, goals, "
       "practice sessions, roadmaps, the XP ledger and mastery rows. Academic profiles follow curricula (many-to-many), "
       "which contain subjects, units and concepts. `concepts` is the shared unit of learning: it belongs to a unit "
       "(academic), a skill track or a student goal, and is linked to its prerequisites. Questions are tagged to concepts "
       "(many-to-many), attempts link a session to a question, and `concept_mastery` stores one score and state per "
       "student per concept, audited by `mastery_events`. Table 4.2 lists all tables by migration.")
r.table(["Migration", "Tables created"], [
    ["V1 baseline", "users, user_preferences, login_attempts, spring_session, spring_session_attributes, institutions, programmes, curriculum_regulations, audit_log, learning_outcome_events, content_reports"],
    ["V2 learning core", "curricula, subjects, units, skill_tracks, learning_goals, concepts, concept_prerequisites, concept_connections, concept_mastery, mastery_events"],
    ["V3 companion settings", "companion_settings"],
    ["V4 academic", "academic_profiles, academic_profile_curricula, documents, extraction_jobs, academic_events, exams, exam_portions, marks_components, curriculum_share_requests, curriculum_confirmations"],
    ["V5 questions, roadmaps, projects", "questions, question_concepts, project_templates, projects, project_milestones, roadmaps, roadmap_items, plan_changes"],
    ["V6, V8", "Column and constraint changes only (skill projects; connection subject)"],
    ["V7 AI companion", "conversations, messages, ai_usage_log, ai_daily_usage"],
    ["V9 studio and assessment", "lessons, lesson_jobs, lesson_progress, practice_sessions, attempts, answer_drafts"],
    ["V10 adaptive", "adaptation_decisions, gap_diagnoses, exam_readiness_history"],
    ["V11 motivation and resources", "resources, resource_links, resource_feedback, xp_ledger, daily_activity, streaks, badges, user_badges, missions, weekly_goals, dashboard_item_actions"],
], [4.2, 11.2], "Database tables created by each Flyway migration (64 tables in total)", "4", size=10)
r.para("Design conventions applied throughout the schema: UUID primary keys generated by `gen_random_uuid()`; "
       "enumerations stored as text with `CHECK` constraints; times stored as `timestamptz` in UTC; flexible structures "
       "(question specifications, extraction drafts) in `jsonb`; a `version` column on editable rows for optimistic "
       "locking; and a `user_id` column on every student-owned row, which every repository query filters on.")
r.h2("API and Component Interaction Diagram")
r.figure("comp", str(DIA / "fig4_10_component_interaction.png"), "Frontend–backend component interaction and API groups", 12.5)
r.para("Figure 4.11 shows how the frontend layers use the API. Feature pages call TanStack Query hooks, which use the "
       "shared axios client in `src/lib/api`; the client sends JSON requests to the REST resource groups (authentication, "
       "academic, skills, studio, practice, mastery and maps, planner and dashboard, motivation and resources, companion, "
       "administration). Each group is served by its own controller and service package in the backend, and every "
       "response or error returns to the page through the same client, so loading, empty and error states behave "
       "identically everywhere.")

# ---------------------------------- CHAPTER 5 ----------------------------------
r.chapter(5, "Implementation Methods")
r.h1("5.1 Overall Implementation Workflow")
r.para("The project was built in nine phases, each ending with a checkpoint at which the automated tests were run and "
       "the results recorded: Phase 0 (requirements, architecture and database design), Phase 1 (foundation: security, "
       "profile, design system, application shell), Phase 2 (academic organiser and skill goals), Phase 3 (AI layer and "
       "companion), Phase 4 (Studio and assessment), Phase 5 (adaptive engine, dependency graph and gap diagnosis), "
       "Phase 6 (planner, intelligence, motivation and resources), Phase 7 (testing, security review, accessibility and "
       "documentation) and Phase 8 (packaging and verification). At run time the workflow is: the student's browser loads "
       "the React application; every action becomes an API call; the backend authenticates, validates and applies the "
       "rules; PostgreSQL stores the result; and the frontend refreshes the affected queries.")
r.h1("5.2 Backend Implementation")
r.para("Each feature package follows the same layering. **Controllers** expose endpoints under `/api/...`, accept Java "
       "record DTOs annotated with Bean Validation constraints and obtain the current user from the security context. "
       "**Services** hold the business rules and transaction boundaries (`@Transactional`). **Repositories** extend a "
       "small `BaseJdbcRepository` and use `NamedParameterJdbcTemplate`; dynamic sorting goes through "
       "`SqlBuilder.orderBy`, which accepts only column names from an allow-list, so user input never becomes SQL text. "
       "Rules that do not need the database — `MasteryEngine`, `ErrorClassifier`, `AdaptationRules`, `SpacedReview`, "
       "`DependencyGraph`, the planners, `NextActivityRanker`, `ResourceRanker`, `StreakRules` — are written as pure "
       "functions so that they can be unit-tested with fixed inputs.")
r.para("Concurrency is handled with optimistic locking: editable rows carry a `version` column, updates include "
       "`WHERE version = :version`, and a lost update returns HTTP 409 with code `CONFLICT_VERSION`. \"Today\" is always "
       "computed in the student's own time zone by `UserTimeService`, while all instants are stored in UTC. Long-running "
       "work such as document extraction and AI lesson generation runs on a bounded thread pool and is tracked in job "
       "tables that the frontend polls.")
r.h1("5.3 Database Implementation")
r.para("The schema is created by eleven Flyway migrations (Table 4.2) when the backend starts, so a new installation "
       "needs only an empty database. Migrations are never edited once applied; changes are made by adding a new "
       "migration. Seed content (11 skill tracks with 18 curated concepts, 15 curated lessons, 106 curated questions and "
       "6 curated resources awaiting review) is loaded idempotently at start-up, and the demonstration curriculum is "
       "loaded only when the `demo` profile is active. Ownership is enforced inside SQL: repository methods such as "
       "`findByIdForUser(id, userId)` return nothing for another student's row, which the API reports as 404 so that "
       "the existence of other students' data is not revealed. The XP ledger has a unique key on "
       "(user, reason, source type, source id), which makes every reward idempotent.")
r.h1("5.4 Authentication and User Management")
r.bullets([
    "**Registration** requires a display name, e-mail, a password that meets the password policy, confirmation of being "
    "18 or older and acceptance of the privacy notice (whose version is stored). The browser's time zone is detected and can be edited.",
    "**Passwords** are hashed with BCrypt (strength 12) behind Spring's `DelegatingPasswordEncoder`.",
    "**Sessions** are server-side and stored in PostgreSQL with Spring Session JDBC; the cookie is HttpOnly, SameSite=Lax "
    "and Secure in production, and sessions survive a backend restart.",
    "**CSRF protection** uses a cookie token that the SPA echoes in the X-XSRF-TOKEN header.",
    "**Rate limiting**: repeated failed sign-ins for the same e-mail and IP address are blocked (the integration test "
    "verifies that the sixth wrong attempt is rate-limited).",
    "**Roles**: STUDENT (default) and ADMIN. An administrator can be created at start-up from environment variables, and "
    "can issue a temporary password that the student must change at the next sign-in.",
    "**Data rights**: “Download my data” exports the student's records as a ZIP file; “Delete my account” removes records and uploaded files.",
])
r.h1("5.5 Frontend Implementation")
r.para("The frontend is organised into `src/app` (router, shell, guards), `src/design-system` (tokens and accessible "
       "components), `src/lib/api` (client, endpoints, types) and `src/features/<area>` (pages). Routes are lazy-loaded, "
       "keeping the initial JavaScript at 181.6 KB gzipped against a 250 KB budget. Route guards send signed-out "
       "visitors to the sign-in page, users who have not finished onboarding to onboarding, and users with a temporary "
       "password to the password-change screen. Every data view implements loading, empty (with a next action) and error "
       "(with retry) states. The layout adapts to the screen: a full sidebar on desktop, an icon sidebar on tablets and, "
       "below 768 px, a bottom navigation bar with Home, College, Skills, Progress and Companion plus a “More” sheet for "
       "the remaining destinations. Light and dark themes use colour tokens chosen for WCAG AA contrast, and colour is "
       "never the only signal of a state.")
r.h1("5.6 Important Algorithms and Methodologies")
# ---- 5.6.1 mastery
r.h2("5.6.1 Evidence-Based Mastery Engine (Exponential Moving Average with a State Machine)")
r.para("**Concept.** Each student has, for each concept, a score between 0 and 1 and one of seven states: NOT_STARTED, "
       "UPCOMING, CURRENTLY_LEARNING, NEEDS_PRACTICE, DEMONSTRATED_UNDERSTANDING, MASTERED and NEEDS_REVISION. The score "
       "summarises recent performance; the state summarises the *quality* of the evidence.")
r.para("**Working principle.** After every graded answer the score moves a fraction α of the way towards the outcome o "
       "(1 for fully correct, 0 for wrong, a fraction for partial credit), so recent answers count more than old ones "
       "while one answer can never swing the score completely:")
r.equation("s_new = clamp( s_old + α · (o − s_old), 0, 1 )")
r.para("with α = 0.3 for a normal answer, α = 0.1 when the error was classified as CARELESS (a slip should not erase "
       "earlier evidence) and α = 0.4 for a retention check (evidence of long-term memory is weighted more). State changes "
       "are allowed only along the transitions of an `EnumMap` table (Figure 5.1); any other transition throws an exception.")
r.figure("sm", str(DIA / "fig5_1_mastery_state_machine.png"), "Mastery state machine with transition conditions", 14.0, chapter="5")
r.para("**Use in the project – thresholds implemented in MasteryEngine:**")
r.bullets([
    "DEMONSTRATED_UNDERSTANDING requires score ≥ 0.75, at least 4 graded answers, at least 2 question types or one "
    "correct application question, and at least one correct answer to a question never seen before.",
    "MASTERED additionally requires score ≥ 0.85, a passed retention check at least 7 days after understanding was first "
    "shown, at least one correct application question and evidence on at least 2 different days. Therefore one perfect "
    "quiz can never produce MASTERED (verified by the unit test `onePerfectQuizIsNeverMastered`).",
    "NEEDS_PRACTICE is entered when the score is below 0.60 after at least 3 answers, or when application questions are "
    "repeatedly missed; it is left when the score rises to 0.60 again.",
    "NEEDS_REVISION is entered when a retention check fails, an error is classified as FORGOTTEN, or a scheduled review "
    "becomes due; a passed retention check returns the topic to DEMONSTRATED_UNDERSTANDING.",
])
r.para("**Step-by-step workflow:** (1) receive the graded evidence; (2) choose α from the evidence type; (3) update the "
       "score and the counters (answers, question types, application successes/misses, unseen-question successes, "
       "evidence days); (4) update the spaced-review schedule; (5) evaluate the transition rules for the current state; "
       "(6) apply the transition through the allowed-transition table; (7) return the before/after state and a "
       "plain-language explanation, which is stored in `mastery_events` and shown to the student.")
r.para("**Advantages:** deterministic, explainable and testable without data; requires variety, novelty, application and "
       "retention rather than repetition. **Limitations:** α and the thresholds are fixed design choices that have not been "
       "calibrated against real student outcomes; unlike probabilistic knowledge tracing, the engine does not model "
       "guessing explicitly.")
# ---- 5.6.2 error classifier & adaptation
r.h2("5.6.2 Error Classification and Adaptation Rules")
r.para("**Concept.** A wrong answer can have different causes, and each cause calls for a different response. "
       "`ErrorClassifier` applies ordered rules and returns the first that matches:")
r.bullets([
    "**FORGOTTEN** – the topic was already understood or mastered and the previous evidence is at least 7 days old.",
    "**CARELESS** – at least 5 recent answers with ≥ 80% accuracy, and the evaluator detected a slip or near miss.",
    "**APPLICATION** – the question is at the APPLY or ANALYSE level while lower-level questions were answered correctly.",
    "**NEEDS_PRACTICE** – recent accuracy between 50% and 75%.",
    "**CONCEPTUAL** – a RECALL or UNDERSTAND question was missed; otherwise the evaluator's category, or UNKNOWN.",
])
r.para("`AdaptationRules.decide` then inspects the last six answers on the concept:")
r.bullets([
    "**DIAGNOSE_PREREQUISITE** when at least 3 of them are CONCEPTUAL or APPLICATION failures *and* a REQUIRED prerequisite "
    "is weak (score < 0.6 or no evidence) – this starts the gap check of Section 5.6.5.",
    "**STEP_DOWN** (simpler explanations, easier questions) after two wrong answers in a row, or when no more than 3 of the last 6 are correct.",
    "**STEP_UP** (harder questions, shorter explanations) when at least 85% of the last 6 are correct with at most one hint in total.",
])
r.para("The student's own pace choice can override a step: the system records the decision as *overridden* rather than "
       "ignoring the student. Estimated minutes are scaled by a pace factor of 1.5, 1.25, 1.0, 0.85 or 0.7 for pace "
       "levels −2 to +2. Response time is deliberately not used to judge ability.")
# ---- 5.6.3 spaced review
r.h2("5.6.3 Spaced Review Scheduling")
r.para("**Concept and principle.** Following the spacing effect [5], reviews are scheduled at expanding intervals. The "
       "interval ladder is I = ⟨1, 3, 7, 14, 30, 60⟩ days.")
r.equation("next_interval = min{ i ∈ I : i > current }   (60 if none);   after a failure: next_interval = 1")
r.para("**Use and workflow.** When a topic first reaches DEMONSTRATED_UNDERSTANDING the first review is set one day later. "
       "When a review date passes, `dueReview` moves the topic to NEEDS_REVISION and the dashboard offers a short "
       "retention check. A pass advances the interval and sets `next_review_at`; a failure resets it to one day. "
       "**Advantages:** simple and predictable. **Limitation:** the ladder is the same for every student and topic; an "
       "adaptive interval per student is future work.")
# ---- 5.6.4 dependency graph
r.h2("5.6.4 Prerequisite Dependency Graph: Cycle Detection and Topological Ordering")
r.para("**Concept.** Concepts and their prerequisite links form a directed graph G = (V, E), where an edge (c, p) means "
       "“concept c needs prerequisite p”. For ordering to be possible the graph must be acyclic.")
r.para("**Working principle.** Before an edge is added, `wouldCreateCycle(c, p)` checks whether c is already an "
       "ancestor of p; if so the edge is refused. `hasCycle()` runs an iterative depth-first search with white/grey/black "
       "colouring — meeting a grey node means a back edge, i.e. a cycle. `topologicalOrder()` implements Kahn's algorithm [8]:")
r.bullets([
    "compute for every concept the number of prerequisites it still waits for (its in-degree in the prerequisite direction);",
    "place all concepts with no waiting prerequisites in a queue, in insertion order;",
    "repeatedly remove a concept from the queue, append it to the output and decrement the counters of the concepts that depend on it, enqueuing those that reach zero;",
    "if the output is shorter than |V|, a cycle exists and an exception is raised.",
], numbered=True)
r.equation("Time complexity: O(|V| + |E|)      Space complexity: O(|V|)")
r.para("**Use in the project.** The order drives the exam planner (prerequisites are always planned first), the "
       "knowledge-map layout and the “next to learn” marker (a topic whose required prerequisites are already "
       "understood). Students can propose or remove prerequisite links; curated links are kept and any link that would "
       "close a cycle is refused (tests `prerequisiteCyclesAreRefused` and `graphRejectsCyclesAndOrdersTopologically`).")
# ---- 5.6.5 gap
r.h2("5.6.5 Knowledge-Gap Diagnosis")
r.para("When the adaptation rules return DIAGNOSE_PREREQUISITE, or the student presses “I'm stuck”, `GapService` runs "
       "a resumable seven-step flow saved in `gap_diagnoses` (Figure 5.2). Up to three suspected prerequisites are "
       "selected, a short diagnostic of up to eight automatically marked questions is generated, a gap is confirmed when "
       "the score on a prerequisite is below the pass mark of 0.6, the student is told why it matters, learns the "
       "prerequisite, is reassessed with new questions and is finally returned to the original topic. Only "
       "automatically markable question types are used, so the diagnosis works without AI.")
r.figure("gap", str(DIA / "fig5_3_gap_diagnosis.png"), "Seven-step knowledge-gap diagnosis", 9.0, chapter="5")
# ---- 5.6.6 planner
r.h2("5.6.6 Deterministic Exam-Preparation Planner")
r.para("**Concept.** The planner converts an exam date, its portions, the student's mastery and daily study minutes into "
       "a day-by-day plan. It is deterministic: the same input always yields the same plan, which makes it testable and "
       "lets the student understand every change.")
r.para("**Working principle.** `AbstractPlanner` (Template Method) computes the usable capacity of each day and splits "
       "work into sessions of 25–50 minutes. `ExamPlanner` then fills the days:")
r.equation("capacity(day) = minutes(day) × (1 − 0.15) − minutes already done that day")
r.equation("priority(topic) = weight × (1 − readiness)")
r.equation("readiness(topic) = 0.5 · mastery + 0.5 · examStyle,   where examStyle = 0.5 · mastery if no exam-style attempts exist")
r.figure("plan", str(DIA / "fig5_2_exam_planner_flow.png"), "Exam planner workflow", 11.0, chapter="5")
r.para("**Step-by-step workflow (Figure 5.3):** suggest a mode from the days left (≤ 5 days Sprint, > 21 days Deep "
       "learning, otherwise Exam preparation); estimate effort per topic from its mastery state; order topics with "
       "prerequisites first and then by priority; reserve the final day(s) for revision and add one mock exam when at "
       "least four days remain; compare the total work with the capacity; if it does not fit, keep the highest-priority "
       "topics together with the prerequisites they need and list the rest as DEPRIORITISED with a reason (never deleted "
       "silently); fill the days; mark the top half by priority (plus their foundations) as MUST and the rest as SHOULD; "
       "save the roadmap, its items and a `plan_changes` record. Replanning is triggered by exam changes, study-time "
       "changes, missed sessions and mastery changes (“learned faster” / “took longer”).")
r.para("**Advantages:** transparent trade-offs, a guaranteed 15% buffer and explicit options such as “Add 12 min/day” or "
       "“Switch to Exam Sprint” (see Figure 6.2). **Limitations:** it is a greedy heuristic, not an optimal scheduler; "
       "topic weights default to equal weighting when no past-paper data are linked. Readiness is a guide based on "
       "practice and is explicitly not a prediction of marks.")
# ---- 5.6.7 ranking
r.h2("5.6.7 Next-Activity Ranking for the Dashboard")
r.para("**Concept.** The dashboard answers “what should I do now?” across both sections by scoring candidate "
       "activities (due reviews, plan items, lessons, gap checks, skill tasks) and placing them in three lanes: MUST DO, "
       "SHOULD DO and EXPLORE.")
r.equation("score = max(0.05, urgency) × max(0.05, importance) × max(0.2, need) × preference")
r.para("Urgency is derived from the days remaining: 1.0 (due today or overdue), 0.9 (1 day), 0.8 (≤ 3 days), 0.6 (≤ 7), "
       "0.45 (≤ 14) and 0.3 beyond. Preference comes from the student's section-balance setting b ∈ [0, 100]: academic "
       "items are multiplied by 0.5 + b/100 and skill items by 0.5 + (100 − b)/100. Pinned items receive +1000, snoozed or "
       "skipped items are hidden until their date, each lane shows its top three, and when an exam is at most seven days "
       "away at least 70% of the MUST/SHOULD items must be academic while at least one skill item stays visible (unless "
       "the student paused skills). The first item of the first non-empty lane becomes “Next up” (Figure 5.4).")
r.figure("rank", str(DIA / "fig5_5_next_activity_ranking.png"), "Next-activity ranking workflow", 10.0, chapter="5")
# ---- 5.6.8 resources & motivation
r.h2("5.6.8 Resource Ranking and Motivation Rules")
r.para("`ResourceRanker` scores resources for a topic additively and records a reason for each contribution: relevance "
       "weight (concept 1.0, prerequisite 0.5, goal 0.4, containing unit/subject 0.3); level match (+0.3 same level, "
       "+0.1 one level apart, −0.2 two or more); language (+0.2 match, −0.3 mismatch); +0.15 per matching teaching style; "
       "the student's own rating (+0.8 helpful, −1.5 not helpful, plus 0.05 per clarity point above 3); other students' "
       "ratings 0.6 × (helpful − not helpful) / (total + 3); and +0.3 when the resource matches a confirmed gap. Views, "
       "popularity and titles are never used.")
r.equation("score = relevance + level + language + 0.15·styles + own_rating + 0.6·(h − n)/(h + n + 3) + 0.3·gap")
r.para("The motivation layer rewards only learning actions. A correct practice answer earns 5 × a difficulty factor "
       "between 1.0 and 2.0 XP; practice XP is capped at 300 per local day; re-answering the same question within 24 "
       "hours earns nothing; and every award passes through the ledger's unique key, so the same event can never pay "
       "twice. Streak rules are pure functions: a day qualifies with at least one meaningful learning action, planned rest "
       "days never break the streak, one freeze is earned for every 7 qualified days (at most 2 held) and is used "
       "automatically on a missed day, and a broken streak can be restored by a comeback mission within about 48 hours, "
       "once every 30 days.")
r.h1("5.7 AI Integration")
r.para("AI is an optional accelerator. With `AI_PROVIDER=none` (the default) `DisabledAiProvider` is active and every AI "
       "feature returns `503 AI_NOT_CONFIGURED`, which the interface shows as a calm notice next to the disabled control; "
       "curated lessons, practice, planning, maps, gap checks, resources and motivation keep working. When configured, "
       "`AnthropicProvider` (Messages API) or `OpenAiCompatibleProvider` (Chat Completions) is selected at start-up; both "
       "use `java.net.http.HttpClient` directly. Two model tiers are configured by environment variables (no model "
       "identifiers are hard-coded). Thirteen versioned prompt templates are stored as Markdown files (for example "
       "`tutor_system.md`, `lesson.md`, `extraction.md`, `written_feedback.md`, `roadmap.md`).")
r.figure("aig", str(DIA / "fig5_4_ai_gateway_flow.png"), "AI gateway request flow", 10.5, chapter="5")
r.para("Every call passes through `AiGateway` (Figure 5.5): a per-student rate limit (default 20 requests per minute), "
       "daily token budgets per student (default 60,000) and for the whole installation (default 2,000,000), a timeout, "
       "one retry after 800 ms on HTTP 429 or 5xx, and — for structured output — JSON parsing, Bean Validation, "
       "feature-specific checks (for example “no cycles in a proposed roadmap”) and a single repair request before "
       "failing with `AI_OUTPUT_INVALID`. Usage (tokens, latency, estimated cost, error code — never the prompt text) is "
       "logged in `ai_usage_log`. The companion's `ContextBuilder` sends only a small context (current page, the topic's "
       "mastery state, companion settings); `TutorPolicy` adds a hints-only instruction during graded attempts and "
       "restricts suggested navigation to known pages; student text is delimited as untrusted data. Marks proposed by AI "
       "for written answers are clamped in Java to each criterion's maximum and labelled as an estimate. **Status:** the "
       "AI paths were tested with a test-profile stub and the two provider classes were tested against a local fake HTTP "
       "server; no live AI call was made, so AI output quality is unverified.")
r.h1("5.8 Data Processing: Documents and Code")
r.para("**Document ingestion.** `UploadValidator` identifies files by their leading bytes (“magic bytes”) and accepts only "
       "PDF, PNG, JPG, UTF-8 text and DOCX, with the extension required to agree with the content and a configurable size "
       "limit (`MAX_UPLOAD_MB`, default 20); filenames are reduced to a safe display name. Files are stored outside the "
       "database under `STORAGE_DIR/{userId}/{uuid}`. `TextExtractor` reads PDF text page by page with PDFBox; fewer than "
       "40 readable characters per page marks the file as probably scanned. With AI connected, `AiDraftStructurer` "
       "proposes subjects, units and topics; without AI the student sees the source text and enters the structure "
       "manually. In both cases nothing becomes part of the curriculum until the student confirms the draft on the "
       "review screen. Curriculum reuse between students is allowed only on an exact match of institution, programme, "
       "regulation, semester and academic year (`CurriculumMatcher`).")
r.para("**Code questions.** Student code is never executed inside the application server. `CodeRunner` has two "
       "implementations: `Judge0CodeRunner`, which sends code and tests to a configured Judge0 instance, and "
       "`DisabledCodeRunner`, with which programming exercises are checked without running the code.")
r.h1("5.9 Error Handling and Validation")
r.para("Input is validated twice: in the browser for immediate feedback and authoritatively on the server with Bean "
       "Validation on DTO records and domain checks in services. `GlobalExceptionHandler` converts every exception into "
       "an RFC 7807 *problem detail* JSON object with a stable `code` (for example `VALIDATION_FAILED`, "
       "`CONFLICT_VERSION`, `NOT_FOUND`, `RATE_LIMITED`, `AI_NOT_CONFIGURED`), a list `errors[]` of field errors and a "
       "`traceId` that also appears in the server log (set by `RequestIdFilter`). Unauthenticated requests receive a JSON "
       "401 rather than a redirect, and production responses contain no stack traces. On the client, `ApiError` drives "
       "consistent messages and retry buttons.")
r.h1("5.10 Security Considerations")
r.table(["Threat", "Mitigation implemented"], [
    ["Access to another student's data", "Every owned row is filtered by `user_id` in SQL; foreign ids return 404 (cross-user test over ~40 endpoints)"],
    ["SQL injection", "Only named parameters; ORDER BY through an allow-list (`SqlBuilder.orderBy`)"],
    ["Cross-site request forgery", "Cookie CSRF token echoed in X-XSRF-TOKEN; SameSite=Lax session cookie"],
    ["Session theft", "HttpOnly cookie, Secure in production, server-side sessions that can be invalidated"],
    ["Password guessing", "BCrypt-12 hashes; login rate limit per e-mail and IP"],
    ["Malicious uploads", "Magic-byte validation, safe filenames, per-user storage folders, size limit"],
    ["Secret leakage", "Keys only in `.env` / server configuration; never sent to the browser; not logged"],
    ["Prompt injection / unsafe AI output", "Student text delimited as data; JSON schema validation; confirm-before-save; AI labelled"],
    ["Untrusted code execution", "No code runs in the JVM; optional isolated Judge0 service"],
    ["Cross-site scripting", "React escaping; Markdown rendered without raw HTML; Mermaid in strict mode"],
], [4.6, 10.8], "Security threats and implemented mitigations", "5")

# ---------------------------------- CHAPTER 6 ----------------------------------
r.chapter(6, "Testing and Conclusion")
r.h1("6.1 Introduction to Testing")
r.para("Testing was carried out to verify that every rule behaves as specified, that the layers work together against "
       "a real database, that the user interface works in a real browser on desktop and mobile layouts, and that the "
       "pages meet accessibility guidelines. All numbers in this chapter come from test runs that were actually executed "
       f"for this report on {E2E['date']} in a Linux container (OpenJDK 21, Node.js 22, PostgreSQL 16, Chromium) with "
       "`AI_PROVIDER=none` and no code runner, unless another date is stated.")
r.h1("6.2 Testing Methods Used")
r.table(["Level", "Tool", "What is tested", "Executed result"], [
    ["Unit (backend)", "JUnit 5", "Pure rules: mastery, errors, adaptation, spaced review, graph, planners, ranking, streaks, evaluators, upload validation", "Included in 252 tests"],
    ["Integration (backend)", "Spring Boot Test + Testcontainers", "Controllers → services → JDBC → real PostgreSQL 16 with all 11 migrations; security; isolation", "Included in 252 tests"],
    ["Backend total", "Maven `verify`", "46 test classes", "252 run, 0 failures, 0 errors, 1 skipped"],
    ["Component (frontend)", "Vitest + Testing Library + MSW", "Pages, guards, forms and states with a mocked API", "56 passed (18 files)"],
    ["End-to-end", "Playwright (desktop 1280×800, Pixel 7)", "Complete user journeys through React → Java → PostgreSQL", E2E["summary_long"]],
    ["Accessibility", "axe-core in Playwright", "WCAG 2.0/2.1 A and AA rules on key pages", "No serious or critical violations in passing tests"],
    ["Coverage", "JaCoCo", "Backend line / branch coverage", "86.3% lines, 65.8% branches"],
], [2.8, 3.4, 5.7, 3.5], "Testing methods and executed results", "6", size=9.5)
r.para("The skipped backend test is `Judge0CodeRunnerTest`, which runs only when a live Judge0 server is configured. "
       "Branch coverage is below the 80% aim in every package; line coverage is at or above 80% in the learning, planner, "
       "assessment, motivation and intelligence packages (mastery 87.2%, planner 93.9%, practice 82.7%, motivation "
       "93.0%, intelligence 86.5%, studio 80.3%).")
r.h1("6.3 Test Cases and Validation Results")
TC = [
    ["TC01", "Register, onboard, sign out and sign in", "New account, onboarding answers", "Dashboard reached; session restored after sign-in", "As expected (journey.spec, e2e)", E2E["journey"]],
    ["TC02", "Protected API without a session", "GET protected endpoints, no cookie", "401 JSON problem, no data", "As expected (protectedApisReturn401JsonWhenSignedOut)", "Pass"],
    ["TC03", "Login rate limiting", "Repeated wrong passwords", "401, then rate-limited on the 6th attempt", "As expected (wrongPasswordGives401AndSixthAttemptIsRateLimited)", "Pass"],
    ["TC04", "Cross-student isolation", "Student B requests Student A's resources", "404 on every endpoint; A's data unchanged", "As expected (CrossUserIsolationIntegrationTest)", "Pass"],
    ["TC05", "One perfect quiz never yields MASTERED", "All answers correct in one session", "State at most DEMONSTRATED_UNDERSTANDING", "As expected (onePerfectQuizIsNeverMastered)", "Pass"],
    ["TC06", "Failed retention check", "Mastered topic, wrong retention answer", "State NEEDS_REVISION, review in 1 day", "As expected (failedRetentionCheckSendsMasteredBackToRevision)", "Pass"],
    ["TC07", "Prerequisite cycle refused", "Add edge that closes a cycle", "Edge rejected; order lists prerequisites first", "As expected (graphRejectsCyclesAndOrdersTopologically)", "Pass"],
    ["TC08", "Exam plan when time is short", "Work > capacity", "Lowest-priority topics set aside and listed", "As expected (notEnoughTimeTriagesAndReportsWhatWasSetAside)", "Pass"],
    ["TC09", "Dashboard balance near an exam", "Exam in 3 days, academic + skill items", "≥ 70% academic, one skill item visible", "As expected (examInThreeDaysKeepsMostItemsAcademic…)", "Pass"],
    ["TC10", "Daily practice XP cap", "Many correct answers in one day", "Practice XP stops at 300", "As expected (practiceXpIsCappedAtThreeHundredPerDay)", "Pass"],
    ["TC11", "Streak freezes", "7 qualified days, then a missed day", "Freeze earned and used; max 2 held", "As expected (oneFreezeIsEarnedPerSevenQualifiedDays…)", "Pass"],
    ["TC12", "Exact curriculum matching", "Profile with a different regulation", "Curriculum not offered", "As expected (onlyAnExactMatchIsOffered…)", "Pass"],
    ["TC13", "AI disabled", "Call every AI entry point with AI_PROVIDER=none", "AI_NOT_CONFIGURED; nothing invented", "As expected (everyAiEntryPointAnswersNotConfigured…)", "Pass"],
    ["TC14", "AI provider timeout", "Local fake server that responds slowly", "Reported as AI_TIMEOUT, key not exposed", "As expected (aSlowProviderIsReportedAsATimeout)", "Pass"],
    ["TC15", "AI extraction needs confirmation", "Stubbed AI draft from a document", "Draft reviewable; nothing saved before confirm", "As expected (aiExtractionProducesAReviewableDraft…)", "Pass"],
    ["TC16", "Fake PDF upload", "Text file renamed to .pdf", "Upload rejected", "As expected (rejectsAFakePdfAndMismatchedNames)", "Pass"],
    ["TC17", "Optimistic locking", "Update exam with an old version", "409 CONFLICT_VERSION", "As expected (examCrudWithDaysLeftVersionCheck…)", "Pass"],
    ["TC18", "Lesson check question", "Choose “float” for 3.0", "Correct, with the reason shown", "As expected (phase4.spec, e2e)", E2E["phase4"]],
    ["TC19", "Mobile bottom navigation", "Render the shell", "Home, College, Skills, Progress, Companion + More", "As expected (bottomNav.test.tsx)", "Pass"],
    ["TC20", "Gap check end to end", "Repeated failures on Nested loops", "Finds Loops gap, teaches, re-checks, returns", "As expected (phase5.spec, e2e)", E2E["phase5"]],
]
import re as _re
def _wrap(v):
    return _re.sub(r"\(([A-Za-z0-9.…]+)", lambda m: "(" + _re.sub(r"(?<=[a-z0-9])(?=[A-Z])", "\u200b", m.group(1)), v)
TC = [row[:2] + [c.replace("_", "_\u200b") for c in row[2:4]] + [_wrap(row[4])] + row[5:] for row in TC]
r.table(["ID", "Test scenario", "Input", "Expected result", "Actual result", "Status"], TC,
        [1.1, 2.9, 2.7, 3.3, 4.0, 1.4], "Test cases and validation results", "6", size=8.5, align_center_cols=(0, 5))
r.para("The actual results in Table 6.2 are the outcomes of the named automated tests in the executed suites; a test "
       "name in brackets identifies the test method or specification that checks the scenario.")
r.h1("6.4 Testing Screenshots")
r.para("The following screenshots were captured from the running application (backend with the `demo` profile and its "
       "clearly labelled SAMPLE DATA, no AI provider connected) using an automated browser. They show real behaviour; "
       "the counters (for example 5 XP and a 1-day streak) result from the single check question answered while capturing them.")
SHOTS = [
    ("s03_dashboard.png", "Dashboard with Next up and the Must do / Should do / Explore lanes",
     "The dashboard of the demo student. “Next up” recommends making a study plan for the sample internal test because "
     "the exam is 20 days away and has no plan; the reason and estimated time are shown. The lanes come from "
     "`NextActivityRanker`; each item can be pinned, snoozed or skipped. The streak and XP chips show zero before any learning action."),
    ("s07_exam_plan.png", "Generated exam-preparation plan for the sample exam",
     "The exam planner's output for “Internal test 1 (SAMPLE)”. The summary reports 18 sessions needing 9 h 35 min against "
     "8 h 20 min available, so four sessions are set aside (not deleted) and listed with reasons; it states the equal-"
     "weighting assumption and the 15% buffer, and offers options (add 12 min/day, switch to Exam Sprint, keep as is). "
     "Each day lists 25-minute sessions with their reason."),
    ("s09_python_track.png", "Curated Python Fundamentals skill track", "The skill track page lists what the student "
     "will learn in prerequisite order, each topic with its state and a “Learn this” action."),
    ("s11_lesson_check_feedback.png", "Lesson with an inline check question and feedback",
     "A curated lesson on variables and data types. The check question was answered (“float” for 3.0); the server graded "
     "it as correct and returned the explanation. A second check question is tagged “Application”, which feeds the mastery rules."),
    ("s12_practice_session.png", "Practice session with hint and solution controls",
     "A practice session on the same topic: question 1 of 5, with a limited hint, a show-solution option and navigation. "
     "Answers are graded on the server by the matching evaluator."),
    ("s13_knowledge_map.png", "Skill Development knowledge map",
     "The knowledge map draws the prerequisite graph for Python Fundamentals. A legend counts topics per mastery state "
     "(colour plus icon and text, so colour is not the only signal); “Next to learn” marks topics whose required prerequisites are understood."),
    ("s14_progress.png", "Progress page – topics by mastery state",
     "Progress is computed only from the student's answers and is tracked separately for College and Skills. The sample "
     "exam plan placed seven academic topics in the UPCOMING state."),
    ("s17_help_status.png", "Help and status page showing connection status",
     "The status page reports the database and file storage as Working and, honestly, the AI provider and code runner as "
     "Not connected, while explaining that everything else works."),
    ("s15_privacy_organiser.png", "Privacy notice with the pilot organiser fields",
     "The privacy notice used at sign-up. The “Who runs this pilot” section contains clearly marked placeholders for the "
     "organiser's name and contact, which must be filled in before real students use the application."),
    ("s19_mobile_dashboard.png", "Mobile layout (Pixel 7) with the bottom navigation bar",
     "On a phone-sized screen the sidebar is replaced by a bottom bar with Home, College, Skills, Progress and Companion "
     "plus More. After the check question was answered, the streak chip shows a 1-day streak and 5 XP for today, and the "
     "next item is the first planned exam session."),
]
for fn, cap, expl in SHOTS:
    w = 7.2 if "mobile" in fn else (11.5 if "privacy" in fn else 15.0)
    path = SHOT / fn
    if "privacy" in fn:
        path = SHOT / "s15_privacy_organiser_crop.png"
    r.figure(fn, str(path), cap, w, chapter="6")
    r.para(expl)
r.h1("6.5 Results and Discussion")
r.para("The results below are limited to values that were measured. They describe the software's functional "
       "correctness and technical characteristics; they are **not** measurements of learning outcomes, which require a "
       "study with real students.")
r.table(["Measure", "Result", "Source"], [
    ["Backend tests (unit + integration, real PostgreSQL)", "252 run, 0 failures, 0 errors, 1 skipped", f"`./mvnw verify`, {E2E['date']}"],
    ["Frontend component tests", "56 passed in 18 files", f"Vitest, {E2E['date']}"],
    ["End-to-end tests (desktop + mobile)", E2E["summary_long"], f"Playwright, {E2E['date']}"],
    ["Backend coverage (lines / branches)", "86.3% / 65.8%", "JaCoCo report of the same run"],
    ["Initial JavaScript download (gzipped)", "181.6 KB (budget 250 KB)", "`npm run build && npm run size`, 2026-12-09"],
    ["Dashboard API latency, demo student, 25 warm sequential calls", "median 31 ms, p95 48 ms, max 51 ms", "TEST_REPORT.md, 2026-12-09 (same machine, no network latency)"],
    ["Database schema", "64 tables from 11 migrations", "Flyway migration files"],
    ["Documented REST API", "135 paths", "docs/api/openapi.json"],
    ["Curated content loaded at start-up", "11 skill tracks, 18 concepts, 15 lessons, 106 questions, 6 resources", "Backend start-up log"],
], [5.2, 5.0, 5.2], "Measured results", "6", size=9.5)
r.para("**Discussion.** The automated tests confirm that the central design rules hold: mastery requires varied, novel, "
       "applied and retained evidence; prerequisite cycles are impossible; plans are deterministic and never drop topics "
       "silently; rewards cannot be earned twice; and one student can never read or change another student's data. The "
       "end-to-end tests show the rules working through the real user interface on both desktop and mobile layouts, and "
       "the screenshots show the system remaining useful with no AI provider connected.")
r.table(["Not executed", "Reason"], [
    ["Calls to a real AI provider", "No API key was available during development (by agreement); provider classes were tested against a local fake server only"],
    ["Live Judge0 code execution", "No Judge0 server available; the disabled-runner path is tested"],
    ["Windows PowerShell scripts, Firefox and Safari", "Only Linux and Chromium were available for automated runs"],
    ["Production deployment, load test, penetration test", "No server environment; out of scope for this phase"],
    ["Screen-reader testing", "No screen reader available; axe scans and role-based selectors used instead"],
    ["Learning-outcome study with students", "Requires a pilot; a pilot validation plan is documented"],
], [5.6, 9.8], "Tests and evaluations not executed", "6", size=10)
r.h1("6.6 Conclusion")
r.para("The Smart Study Organizer brings a student's university syllabus and self-chosen skills into one web "
       "application served by a single, transparent learning engine. The project implements, as explicit and unit-tested "
       "rules, principles drawn from the literature: mastery learning with corrective prerequisite work, retrieval "
       "practice as the only source of mastery evidence, spaced review at expanding intervals, prerequisite-aware "
       "ordering with Kahn's algorithm, and motivation that rewards only real learning. The architecture keeps all "
       "business logic in Java with Spring Boot, all data in PostgreSQL accessed through parameterised Spring JDBC "
       "queries, and a thin, accessible React client; AI is integrated only through a controlled server-side gateway and "
       "is not required for the system to be useful.")
r.para("All automated suites executed for this report passed (with one intentionally skipped live-service test), and "
       "the application has been started and used on both a Linux environment and a Windows laptop. What remains open is "
       "evidence from real use: the quality of AI output with a live model and, most importantly, whether students using "
       "the system learn and retain more — questions that the documented pilot is designed to answer.")
r.h1("6.7 Future Enhancements")
r.bullets([
    "Evaluate the AI features with a live provider and add automated quality checks on generated lessons and feedback.",
    "Fit a probabilistic student model (for example knowledge tracing) and calibrate mastery thresholds using pilot data.",
    "Per-student adaptive review intervals instead of a fixed interval ladder.",
    "Reading of scanned syllabi and photographed answers (OCR).",
    "Advanced exam simulation and automatic quality ranking of video resources.",
    "Voice conversations with the companion, multilingual tutoring and animated avatars.",
    "Interactive simulations and experiments inside lessons.",
    "Study groups and peer learning; career guidance and skill portfolios.",
    "College ERP integration for calendars and marks.",
    "Push and e-mail notifications, offline lessons and installable mobile apps.",
    "Support for students under 18 with parental consent.",
    "A deployed, monitored production installation with a live Judge0 instance for code execution.",
])

# ---------------------------------- REFERENCES ----------------------------------
r.unnumbered_title("References")
REFS = [
    "[1] B. S. Bloom, “The 2 Sigma Problem: The Search for Methods of Group Instruction as Effective as One-to-One Tutoring,” *Educational Researcher*, vol. 13, no. 6, pp. 4–16, 1984, doi: 10.3102/0013189X013006004.",
    "[2] A. T. Corbett and J. R. Anderson, “Knowledge Tracing: Modeling the Acquisition of Procedural Knowledge,” *User Modeling and User-Adapted Interaction*, vol. 4, no. 4, pp. 253–278, 1994, doi: 10.1007/BF01099821.",
    "[3] P. Brusilovsky and E. Millán, “User Models for Adaptive Hypermedia and Adaptive Educational Systems,” in *The Adaptive Web*, LNCS vol. 4321, Berlin: Springer, 2007, pp. 3–53, doi: 10.1007/978-3-540-72079-9_1.",
    "[4] K. VanLehn, “The Relative Effectiveness of Human Tutoring, Intelligent Tutoring Systems, and Other Tutoring Systems,” *Educational Psychologist*, vol. 46, no. 4, pp. 197–221, 2011.",
    "[5] N. J. Cepeda, H. Pashler, E. Vul, J. T. Wixted and D. Rohrer, “Distributed Practice in Verbal Recall Tasks: A Review and Quantitative Synthesis,” *Psychological Bulletin*, vol. 132, no. 3, pp. 354–380, 2006, doi: 10.1037/0033-2909.132.3.354.",
    "[6] H. L. Roediger III and J. D. Karpicke, “Test-Enhanced Learning: Taking Memory Tests Improves Long-Term Retention,” *Psychological Science*, vol. 17, no. 3, pp. 249–255, 2006, doi: 10.1111/j.1467-9280.2006.01693.x.",
    "[7] J. Dunlosky, K. A. Rawson, E. J. Marsh, M. J. Nathan and D. T. Willingham, “Improving Students' Learning With Effective Learning Techniques: Promising Directions From Cognitive and Educational Psychology,” *Psychological Science in the Public Interest*, vol. 14, no. 1, pp. 4–58, 2013, doi: 10.1177/1529100612453266.",
    "[8] A. B. Kahn, “Topological Sorting of Large Networks,” *Communications of the ACM*, vol. 5, no. 11, pp. 558–562, 1962, doi: 10.1145/368996.369025.",
    "[9] S. Deterding, D. Dixon, R. Khaled and L. Nacke, “From Game Design Elements to Gamefulness: Defining ‘Gamification’,” in *Proc. 15th Int. Academic MindTrek Conf.*, ACM, 2011, pp. 9–15, doi: 10.1145/2181037.2181040.",
    "[10] E. Kasneci et al., “ChatGPT for Good? On Opportunities and Challenges of Large Language Models for Education,” *Learning and Individual Differences*, vol. 103, art. 102274, 2023, doi: 10.1016/j.lindif.2023.102274.",
    "[11] M. Nottingham and E. Wilde, “Problem Details for HTTP APIs,” IETF RFC 7807, Mar. 2016.",
    "[12] Spring Boot Reference Documentation, VMware/Broadcom. [Online]. Available: https://docs.spring.io/spring-boot/",
    "[13] Spring Security Reference Documentation. [Online]. Available: https://docs.spring.io/spring-security/reference/",
    "[14] PostgreSQL 16 Documentation, The PostgreSQL Global Development Group. [Online]. Available: https://www.postgresql.org/docs/16/",
    "[15] React Documentation. [Online]. Available: https://react.dev/",
    "[16] OWASP Cheat Sheet Series, “Cross-Site Request Forgery Prevention Cheat Sheet.” [Online]. Available: https://cheatsheetseries.owasp.org/",
    "[17] Apache PDFBox. [Online]. Available: https://pdfbox.apache.org/",
    "[18] Playwright Documentation. [Online]. Available: https://playwright.dev/",
    "[19] Testcontainers for Java. [Online]. Available: https://java.testcontainers.org/",
]
for ref in REFS:
    r.para(ref, 12, J, after=6, line=1.4)

# ---------------------------------- INSTITUTION V&M ----------------------------------
r.unnumbered_title("Institution Vision and Mission")
r.para("**Vision of the Institution:**", 12, L, after=2)
r.para("[Paste the official vision statement of the institution here, exactly as published by the institution.]", 12, J, after=16)
r.para("**Mission of the Institution:**", 12, L, after=2)
r.bullets(["[Mission statement 1]", "[Mission statement 2]", "[Mission statement 3]", "[Mission statement 4]", "[Mission statement 5]"])

doc.save(OUT / "PBL_Final_Report.docx")
json.dump({"headings": r.headings, "tabs": [[k, v] for k, v in r.tab_no.items()]}, open(pathlib.Path(__file__).parent / "build_meta.json", "w"))
print("saved", len(r.fig_no), "figures", len(r.tab_no), "tables")
