package ir.pgu.erp.parser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.util.ArrayList;
import java.util.List;

import static ir.pgu.erp.parser.TextNormalizer.normalize;

public class TermCoursesParser {

    public List<TermCourseRow> parse(String html) {
        Document doc = Jsoup.parse(html);

        Element headerTable = doc.selectFirst("table.mxgrid_header");
        Element dataTable = doc.selectFirst("table.mxgrid");
        if (headerTable == null || dataTable == null) {
            throw new ErpParseException("ساختار جدول «دروس ترمی» تغییر کرده است.");
        }

        List<String> headers = headerTable.select("th").stream()
                .map(e -> normalize(e.text()))
                .toList();

        int iTerm = col(headers, "ترم");
        int iCode = col(headers, "کد درس");
        int iName = col(headers, "نام درس");
        int iStatus = col(headers, "وضعیت نمره");
        int iTheory = col(headers, "تئوری");
        int iPractical = col(headers, "عملی");
        int iWorkshop = col(headers, "کارگاهی");
        int iMethod = col(headers, "طریقه اخذ");
        int iDate = col(headers, "تاریخ اخذ");
        // ستون «نمره» عمداً خوانده نمی‌شود

        List<TermCourseRow> rows = new ArrayList<>();
        for (Element tr : dataTable.select("tr")) {
            Elements tds = tr.select("td");
            if (tds.size() < headers.size()) continue;

            rows.add(new TermCourseRow(
                    normalize(tds.get(iTerm).text()),
                    normalize(tds.get(iCode).text()),
                    normalize(tds.get(iName).text()),
                    toInt(tds.get(iTheory).text()),
                    toInt(tds.get(iPractical).text()),
                    toInt(tds.get(iWorkshop).text()),
                    normalize(tds.get(iStatus).text()),
                    normalize(tds.get(iMethod).text()),
                    normalize(tds.get(iDate).text())));
        }
        return rows;
    }

    private static int col(List<String> headers, String name) {
        int i = headers.indexOf(name);
        if (i < 0) {
            throw new ErpParseException("ستون «" + name + "» در جدول دروس ترمی پیدا نشد.");
        }
        return i;
    }

    private static int toInt(String s) {
        try {
            return Integer.parseInt(normalize(s));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}