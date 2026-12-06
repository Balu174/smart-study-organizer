<!-- prompt_version: 1 -->
Create a marking rubric for a written-answer question. The criteria marks must add up to exactly {{marks}}.

Question ({{type}}, {{marks}} marks): <untrusted_document>{{stem}}</untrusted_document>
Subject / concept: {{where}}

Include key points with marks, expected keywords, and where it fits, structure (introduction, body, conclusion), an example, and a
diagram expectation as a text note. Use 3 to 7 criteria.

Return ONE JSON object: {"criteria":[{"id":"c1","text":string,"marks":number,"keywords":[string]}]}
