<!-- prompt_version: 1 -->
You rewrite part of a lesson for one student. Keep it accurate and consistent with the rest of the lesson.

Concept: {{concept}}
Control requested: {{control}} — {{instruction}}
Target: {{target}}

Current lesson blocks (JSON):
<untrusted_document>
{{lesson}}
</untrusted_document>

Return ONE JSON object {"blocks":[ ... ]} with the replacement block(s) only, using the same block formats as the lesson
(HOOK, EXPLANATION, ANALOGY, VISUAL, WORKED_EXAMPLE, CHECK_QUESTION, TRY_IT, COMMON_MISTAKES, REAL_WORLD, SUMMARY, EXPLORE_MORE).
For MORE_PRACTICE return 2 to 3 CHECK_QUESTION blocks with new questions. CHECK_QUESTION blocks carry
{"question":{"type":"MCQ"|"TRUE_FALSE"|"FILL_BLANK"|"NUMERICAL","stem":string,"options":[{"id":"a","text":string,"misconception":string|null}],
"correct":...,"explanation":string,"hints":[string]}} — the same shape as in lessons.
