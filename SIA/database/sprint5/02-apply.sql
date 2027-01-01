-- SIA 1403+ | Run the entire file in a dedicated pgAdmin window.
BEGIN;
SET LOCAL search_path=public,pg_temp;
SET LOCAL lock_timeout='5s';
ALTER TABLE courses ALTER COLUMN code DROP NOT NULL;
CREATE TABLE IF NOT EXISTS sia1403_catalog(
 ref text PRIMARY KEY, course_id bigint UNIQUE NOT NULL REFERENCES courses(id),
 title text NOT NULL, family text, kind text NOT NULL);
CREATE TABLE IF NOT EXISTS sia1403_slots(
 slot text PRIMARY KEY, semester int NOT NULL, title text NOT NULL, units int NOT NULL,
 ref text REFERENCES sia1403_catalog, family text, min_passed int);
CREATE TABLE IF NOT EXISTS sia1403_dependencies(
 ref text REFERENCES sia1403_catalog, required_ref text REFERENCES sia1403_catalog,
 kind text NOT NULL, PRIMARY KEY(ref,required_ref,kind));
CREATE TEMP TABLE seed5(ref text,title text,units int,code text,family text,kind text) ON COMMIT DROP;
INSERT INTO seed5 VALUES
('T1-1','مبانی کامپیوتر و برنامه‌سازی','3','1107053',NULL,'fixed'),
('T1-2','کارگاه کامپیوتر','1','1107088',NULL,'fixed'),
('T1-3','ریاضی عمومی ۱','3','442401',NULL,'fixed'),
('T1-4','فیزیک ۱','3','442407',NULL,'fixed'),
('T1-6','زبان انگلیسی','3','120015',NULL,'fixed'),
('T2-1','برنامه‌سازی پیشرفته','3','1107005',NULL,'fixed'),
('T2-2','ریاضیات گسسته','3','1107054',NULL,'fixed'),
('T2-3','آشنایی با صنعت کامپیوتر','1','711301',NULL,'fixed'),
('T2-4','ریاضی عمومی ۲','3','442402',NULL,'fixed'),
('T2-5','فیزیک ۲','3','442409',NULL,'fixed'),
('T2-6','کارگاه عمومی','1','1107094',NULL,'fixed'),
('T2-7','فارسی عمومی','3','120033',NULL,'fixed'),
('T2-9','تربیت بدنی','1','120045',NULL,'fixed'),
('T3-1','داده ساختارها و الگوریتم‌ها','3','110711302',NULL,'fixed'),
('T3-2','مدارهای منطقی','3','1107012',NULL,'fixed'),
('T3-3','معادلات دیفرانسیل','3','442403',NULL,'fixed'),
('T3-4','آمار و احتمال مهندسی','3','1107001',NULL,'fixed'),
('T3-5','آزمایشگاه فیزیک ۲','1','44240901',NULL,'fixed'),
('T3-6','زبان تخصصی','2','1107009',NULL,'fixed'),
('T3-7','مهارت نرم شغلی','2','11070301',NULL,'fixed'),
('T3-8','ورزش ۱','1','120046',NULL,'fixed'),
('T4-1','مدارهای الکتریکی و الکترونیکی','3','1107064',NULL,'fixed'),
('T4-2','نظریه زبان‌ها و ماشین‌ها','3','1107019',NULL,'fixed'),
('T4-3','آزمایشگاه مدارهای منطقی','1','1107013',NULL,'fixed'),
('T4-4','روش پژوهش و ارائه','3','110711304',NULL,'fixed'),
('T4-5','معماری کامپیوتر','3','1107016',NULL,'fixed'),
('T4-6','جبر خطی کاربردی','3','11070104',NULL,'fixed'),
('T5-1','طراحی کامپایلرها','3','110711309',NULL,'fixed'),
('T5-2','طراحی پایگاه داده‌ها','3','110711308',NULL,'fixed'),
('T5-3','سیستم‌های عامل','3','110711305',NULL,'fixed'),
('T5-4','تحلیل و طراحی نرم‌افزار','3','110711306',NULL,'fixed'),
('T5-5','آزمایشگاه مدارهای الکتریکی و الکترونیکی','1','1107096',NULL,'fixed'),
('T5-6','طراحی الگوریتم‌ها','3','1107015',NULL,'fixed'),
('T5-7','آزمایشگاه معماری کامپیوتر','1',NULL,NULL,'fixed'),
('T6-1','طراحی زبان‌های برنامه‌سازی','3',NULL,NULL,'fixed'),
('T6-2','داده‌کاوی','3',NULL,NULL,'fixed'),
('T6-3','شبکه‌های کامپیوتری','3',NULL,NULL,'fixed'),
('T6-4','طراحی سیستم‌های دیجیتال','3',NULL,NULL,'fixed'),
('T6-5','مهندسی نرم‌افزار','3',NULL,NULL,'fixed'),
('T6-6','آزمایشگاه سیستم‌های عامل','1',NULL,NULL,'fixed'),
('T6-7','کارآموزی','2',NULL,NULL,'fixed'),
('T7-1','هوش مصنوعی','3',NULL,NULL,'fixed'),
('T7-4','پروژه کارشناسی','3',NULL,NULL,'fixed'),
('T7-5','بازیابی اطلاعات','3',NULL,NULL,'fixed'),
('T7-6','آزمایشگاه شبکه‌های کامپیوتری','1',NULL,NULL,'fixed'),
('T7-7','علوم و معارف دفاع مقدس و مقاومت','2',NULL,NULL,'fixed'),
('T8-1','امنیت سیستم‌های کامپیوتری','3',NULL,NULL,'fixed'),
('T8-2','سیستم‌های نهفته و بی‌درنگ','3',NULL,NULL,'fixed'),
('T8-5','دانش خانواده و جمعیت','2','120044',NULL,'fixed'),
('T8-6','آمادگی در برابر حوادث و سوانح','1','1200055',NULL,'fixed'),
('T1-5-1','اندیشه اسلامی ۱ (مبدأ و معاد)','2','170021','مبانی نظری اسلام','choice'),
('T1-5-2','اندیشه اسلامی ۲ (نبوت و امامت)','2',NULL,'مبانی نظری اسلام','choice'),
('T1-5-3','انسان در اسلام','2',NULL,'مبانی نظری اسلام','choice'),
('T1-5-4','حقوق اجتماعی و سیاسی در اسلام','2',NULL,'مبانی نظری اسلام','choice'),
('T3-9-1','آیین زندگی (اخلاق کاربردی)','2','170032','اخلاق اسلامی','choice'),
('T3-9-2','فلسفه اخلاق (با تکیه بر مباحث تربیتی)','2',NULL,'اخلاق اسلامی','choice'),
('T3-9-3','اخلاق اسلامی (مبانی و مفاهیم)','2',NULL,'اخلاق اسلامی','choice'),
('T3-9-4','عرفان عملی اسلام','2',NULL,'اخلاق اسلامی','choice'),
('T6-8-1','انقلاب اسلامی ایران','2','170023','انقلاب اسلامی','choice'),
('T6-8-2','آشنایی با قانون اساسی جمهوری اسلامی ایران','2',NULL,'انقلاب اسلامی','choice'),
('T6-8-3','اندیشه سیاسی حضرت امام خمینی (ره)','2',NULL,'انقلاب اسلامی','choice'),
('T5-8-1','تاریخ تحلیلی صدر اسلام','2','170028','تاریخ و تمدن اسلامی','choice'),
('T5-8-2','تاریخ امامت','2',NULL,'تاریخ و تمدن اسلامی','choice'),
('T5-8-3','تاریخ فرهنگ و تمدن اسلام و ایران','2',NULL,'تاریخ و تمدن اسلامی','conditional'),
('T4-7-1','تفسیر موضوعی قرآن','2','170026','آشنایی با منابع اسلامی','choice'),
('T4-7-2','تفسیر موضوعی نهج‌البلاغه','2',NULL,'آشنایی با منابع اسلامی','choice'),
('G1','آشنایی با ارزش‌های دفاع مقدس','2',NULL,NULL,'public_optional'),
('G2','آشنایی با کلیات حقوق شهروندی','2',NULL,NULL,'public_optional'),
('G3','آیین نگارش','2',NULL,NULL,'public_optional'),
('G4','استانداردسازی','2',NULL,NULL,'public_optional'),
('G5','شناخت محیط زیست','2',NULL,NULL,'public_optional'),
('G6','کارآفرینی','2',NULL,NULL,'public_optional'),
('G7','مدیریت بحران','2',NULL,NULL,'public_optional'),
('G8','مهارت‌های زندگی دانشجویی','2',NULL,NULL,'public_optional'),
('G9','ورزش ۲','1',NULL,NULL,'public_optional'),
('G10','ورزش ۳','1',NULL,NULL,'public_optional');
DO $$
DECLARE r record; cid bigint;
BEGIN
 FOR r IN SELECT * FROM seed5 LOOP
  SELECT course_id INTO cid FROM sia1403_catalog WHERE ref=r.ref;
  IF cid IS NOT NULL THEN CONTINUE; END IF;
  IF r.code IS NOT NULL THEN
   SELECT id INTO STRICT cid FROM courses WHERE code=r.code;
  ELSE
   SELECT (SELECT id FROM courses WHERE
    translate(replace(replace(title,' ',''),'‌',''),'۰۱۲۳۴۵۶۷۸۹يك','0123456789یک') =
    translate(replace(replace(r.title,' ',''),'‌',''),'۰۱۲۳۴۵۶۷۸۹يك','0123456789یک')
    OR (r.ref='T6-5' AND translate(replace(replace(title,' ',''),'‌',''),'۲','2')='تحلیلوطراحینرمافزار2'::text)) INTO cid;
   IF cid IS NULL THEN
    INSERT INTO courses(title,units,is_enrolled) VALUES(r.title,r.units,false) RETURNING id INTO cid;
   END IF;
  END IF;
  INSERT INTO sia1403_catalog VALUES(r.ref,cid,r.title,r.family,r.kind);
 END LOOP;
END $$;
UPDATE courses SET title='تحلیل و طراحی نرم افزار', english_title='Software Analysis and Design'
 WHERE code='110711306' AND english_title='Software Engineering I';
INSERT INTO sia1403_slots VALUES
('T1-1','1','مبانی کامپیوتر و برنامه‌سازی','3','T1-1',NULL,NULL),
('T1-2','1','کارگاه کامپیوتر','1','T1-2',NULL,NULL),
('T1-3','1','ریاضی عمومی ۱','3','T1-3',NULL,NULL),
('T1-4','1','فیزیک ۱','3','T1-4',NULL,NULL),
('T1-5','1','مبانی نظری اسلام','2',NULL,'مبانی نظری اسلام',NULL),
('T1-6','1','زبان انگلیسی','3','T1-6',NULL,NULL),
('T2-1','2','برنامه‌سازی پیشرفته','3','T2-1',NULL,NULL),
('T2-2','2','ریاضیات گسسته','3','T2-2',NULL,NULL),
('T2-3','2','آشنایی با صنعت کامپیوتر','1','T2-3',NULL,NULL),
('T2-4','2','ریاضی عمومی ۲','3','T2-4',NULL,NULL),
('T2-5','2','فیزیک ۲','3','T2-5',NULL,NULL),
('T2-6','2','کارگاه عمومی','1','T2-6',NULL,NULL),
('T2-7','2','فارسی عمومی','3','T2-7',NULL,NULL),
('T2-8','2','مبانی نظری اسلام','2',NULL,'مبانی نظری اسلام',NULL),
('T2-9','2','تربیت بدنی','1','T2-9',NULL,NULL),
('T3-1','3','داده ساختارها و الگوریتم‌ها','3','T3-1',NULL,NULL),
('T3-2','3','مدارهای منطقی','3','T3-2',NULL,NULL),
('T3-3','3','معادلات دیفرانسیل','3','T3-3',NULL,NULL),
('T3-4','3','آمار و احتمال مهندسی','3','T3-4',NULL,NULL),
('T3-5','3','آزمایشگاه فیزیک ۲','1','T3-5',NULL,NULL),
('T3-6','3','زبان تخصصی','2','T3-6',NULL,NULL),
('T3-7','3','مهارت نرم شغلی','2','T3-7',NULL,NULL),
('T3-8','3','ورزش ۱','1','T3-8',NULL,NULL),
('T3-9','3','اخلاق اسلامی','2',NULL,'اخلاق اسلامی',NULL),
('T4-1','4','مدارهای الکتریکی و الکترونیکی','3','T4-1',NULL,NULL),
('T4-2','4','نظریه زبان‌ها و ماشین‌ها','3','T4-2',NULL,NULL),
('T4-3','4','آزمایشگاه مدارهای منطقی','1','T4-3',NULL,NULL),
('T4-4','4','روش پژوهش و ارائه','3','T4-4',NULL,NULL),
('T4-5','4','معماری کامپیوتر','3','T4-5',NULL,NULL),
('T4-6','4','جبر خطی کاربردی','3','T4-6',NULL,NULL),
('T4-7','4','آشنایی با منابع اسلامی','2',NULL,'آشنایی با منابع اسلامی',NULL),
('T5-1','5','طراحی کامپایلرها','3','T5-1',NULL,NULL),
('T5-2','5','طراحی پایگاه داده‌ها','3','T5-2',NULL,NULL),
('T5-3','5','سیستم‌های عامل','3','T5-3',NULL,NULL),
('T5-4','5','تحلیل و طراحی نرم‌افزار','3','T5-4',NULL,NULL),
('T5-5','5','آزمایشگاه مدارهای الکتریکی و الکترونیکی','1','T5-5',NULL,NULL),
('T5-6','5','طراحی الگوریتم‌ها','3','T5-6',NULL,NULL),
('T5-7','5','آزمایشگاه معماری کامپیوتر','1','T5-7',NULL,NULL),
('T5-8','5','تاریخ و تمدن اسلامی','2',NULL,'تاریخ و تمدن اسلامی',NULL),
('T6-1','6','طراحی زبان‌های برنامه‌سازی','3','T6-1',NULL,NULL),
('T6-2','6','داده‌کاوی','3','T6-2',NULL,NULL),
('T6-3','6','شبکه‌های کامپیوتری','3','T6-3',NULL,NULL),
('T6-4','6','طراحی سیستم‌های دیجیتال','3','T6-4',NULL,NULL),
('T6-5','6','مهندسی نرم‌افزار','3','T6-5',NULL,NULL),
('T6-6','6','آزمایشگاه سیستم‌های عامل','1','T6-6',NULL,NULL),
('T6-7','6','کارآموزی','2','T6-7',NULL,'80'),
('T6-8','6','انقلاب اسلامی','2',NULL,'انقلاب اسلامی',NULL),
('T7-1','7','هوش مصنوعی','3','T7-1',NULL,NULL),
('T7-2','7','اختیاری','3',NULL,NULL,NULL),
('T7-3','7','اختیاری','1',NULL,NULL,NULL),
('T7-4','7','پروژه کارشناسی','3','T7-4',NULL,'100'),
('T7-5','7','بازیابی اطلاعات','3','T7-5',NULL,NULL),
('T7-6','7','آزمایشگاه شبکه‌های کامپیوتری','1','T7-6',NULL,NULL),
('T7-7','7','علوم و معارف دفاع مقدس و مقاومت','2','T7-7',NULL,NULL),
('T8-1','8','امنیت سیستم‌های کامپیوتری','3','T8-1',NULL,NULL),
('T8-2','8','سیستم‌های نهفته و بی‌درنگ','3','T8-2',NULL,NULL),
('T8-3','8','اختیاری','3',NULL,NULL,NULL),
('T8-4','8','اختیاری','3',NULL,NULL,NULL),
('T8-5','8','دانش خانواده و جمعیت','2','T8-5',NULL,NULL),
('T8-6','8','آمادگی در برابر حوادث و سوانح','1','T8-6',NULL,NULL)
ON CONFLICT DO NOTHING;
INSERT INTO sia1403_dependencies VALUES
('T1-2','T1-1','co'),
('T2-1','T1-1','pre'),
('T2-2','T1-1','pre'),
('T2-2','T1-3','pre'),
('T2-3','T1-1','pre'),
('T2-3','T2-1','co'),
('T2-4','T1-3','pre'),
('T2-5','T1-4','pre'),
('T3-1','T2-1','pre'),
('T3-1','T2-2','pre'),
('T3-2','T2-2','pre'),
('T3-3','T2-4','pre'),
('T3-4','T2-4','pre'),
('T3-5','T2-5','pre'),
('T3-6','T1-6','pre'),
('T3-6','T1-2','pre'),
('T3-7','T2-1','pre'),
('T3-8','T2-9','pre'),
('T4-1','T2-5','pre'),
('T4-1','T3-3','pre'),
('T4-2','T3-1','pre'),
('T4-3','T3-2','pre'),
('T4-4','T3-6','pre'),
('T4-5','T3-2','pre'),
('T4-6','T2-4','pre'),
('T5-1','T4-2','pre'),
('T5-1','T4-5','pre'),
('T5-2','T3-1','pre'),
('T5-3','T3-1','pre'),
('T5-3','T4-5','pre'),
('T5-4','T3-1','pre'),
('T5-5','T4-1','pre'),
('T5-6','T3-1','pre'),
('T5-7','T4-5','pre'),
('T5-7','T4-3','pre'),
('T6-1','T5-1','pre'),
('T6-2','T3-4','pre'),
('T6-2','T5-6','pre'),
('T6-3','T5-3','pre'),
('T6-4','T4-5','pre'),
('T6-5','T5-4','pre'),
('T6-6','T5-3','pre'),
('T6-7','T4-4','pre'),
('T7-1','T5-6','pre'),
('T7-1','T3-4','pre'),
('T7-4','T4-4','pre'),
('T7-5','T5-6','pre'),
('T7-6','T6-3','pre'),
('T8-1','T6-3','pre'),
('T8-2','T4-5','pre'),
('T1-5-2','T1-5-1','pre')
ON CONFLICT DO NOTHING;
INSERT INTO course_prerequisites(course_id,prerequisite_id)
 SELECT a.course_id,b.course_id FROM sia1403_dependencies d
 JOIN sia1403_catalog a ON a.ref=d.ref JOIN sia1403_catalog b ON b.ref=d.required_ref
 WHERE d.kind='pre' ON CONFLICT DO NOTHING;
DO $$
BEGIN
 IF (SELECT count(*) FROM sia1403_slots)<>60 OR (SELECT sum(units) FROM sia1403_slots)<>143
 OR (SELECT count(*) FROM sia1403_catalog)<>76 THEN RAISE EXCEPTION 'Unexpected curriculum totals'; END IF;
END $$;
COMMIT;
