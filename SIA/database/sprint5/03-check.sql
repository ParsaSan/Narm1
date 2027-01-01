SELECT (SELECT count(*) FROM public.sia1403_catalog) AS catalog,
 count(*) AS slots,sum(units) AS total_units,
 count(*) FILTER(WHERE family IS NOT NULL) AS religion_slots,
 (SELECT count(*) FROM public.profile_enrolled_courses) AS enrollments,
 (SELECT count(*) FROM public.course_details) AS details,
 (SELECT count(*) FROM public.sia1403_dependencies WHERE kind='pre') AS prerequisites,
 (SELECT count(*) FROM public.sia1403_dependencies WHERE kind='co') AS corequisites,
 EXISTS(SELECT 1 FROM public.course_prerequisites p
 JOIN public.sia1403_catalog a ON a.course_id=p.course_id
 JOIN public.sia1403_catalog b ON b.course_id=p.prerequisite_id
 WHERE a.ref='T6-5' AND b.ref='T5-4') AS software_link
FROM public.sia1403_slots;
