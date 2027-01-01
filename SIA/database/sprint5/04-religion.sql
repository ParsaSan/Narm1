-- Each student profile is evaluated independently. Suggested semesters do not filter ERP history.
WITH quota AS (
 SELECT family,count(*) AS needed FROM public.sia1403_slots WHERE family IS NOT NULL GROUP BY family
), actual AS (
 SELECT e.student_id,c.family,e.course_id,e.term,e.academic_status
 FROM public.profile_enrolled_courses e JOIN public.sia1403_catalog c ON c.course_id=e.course_id
 WHERE c.family IS NOT NULL
), conflicts AS (
 SELECT student_id,term FROM actual WHERE term IS NOT NULL AND term<>'' AND academic_status IN ('PASSED','CURRENT','FAILED')
 GROUP BY student_id,term HAVING count(DISTINCT course_id)>1
)
SELECT s.id AS profile_id,q.family,q.needed,
 count(DISTINCT a.course_id) FILTER(WHERE a.academic_status='PASSED') AS passed,
 2*least(q.needed,count(DISTINCT a.course_id) FILTER(WHERE a.academic_status='PASSED')) AS credited_units,
 string_agg(DISTINCT x.term,', ') AS terms_to_review
FROM public.student_profiles s CROSS JOIN quota q
LEFT JOIN actual a ON a.student_id=s.id AND a.family=q.family
LEFT JOIN conflicts x ON x.student_id=s.id AND x.term=a.term
GROUP BY s.id,q.family,q.needed ORDER BY s.id,q.family;
