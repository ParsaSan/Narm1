package ir.pgu.erp.parser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static ir.pgu.erp.parser.TextNormalizer.normalize;

public class WorkbookSummaryParser {

    public WorkbookSummary parse(String html) {
        Document doc = Jsoup.parse(html);
        Element headerTable = doc.selectFirst("table.mxgrid_header");
        Element dataTable = doc.selectFirst("table.mxgrid");
        if (headerTable == null || dataTable == null) {
            throw new ErpParseException("ساختار جدول خلاصه‌ی ترم‌ها تغییر کرده است.");
        }

        List<String> headers = headerTable.select("th").stream()
                .map(e -> normalize(e.text()))
                .toList();

        int iTerm = col(headers, "ترم");
        int iSelected = col(headers, "انتخابی");
        int iPassed = col(headers, "پاس");
        int iFailed = col(headers, "افتاده");
        int iEffective = col(headers, "موثر");
        int iGpa = col(headers, "معدل");
        int iAnnual = col(headers, "معدل سال");
        int iCumulative = col(headers, "معدل کل");

        List<TermSummaryRow> terms = new ArrayList<>();
        int totalSelected = 0;
        int totalPassed = 0;

        for (Element tr : dataTable.select("tr")) {
            Elements tds = tr.select("td");
            if (tds.size() < headers.size()) continue;

            String termText = normalize(tds.get(iTerm).text());
            boolean isTotalRow = tds.stream().anyMatch(td -> normalize(td.text()).equals("جمع"));

            if (isTotalRow) {
                totalSelected = toInt(tds.get(iSelected).text());
                totalPassed = toInt(tds.get(iPassed).text());
                continue;
            }
            if (!termText.matches("\\d{5}")) continue;

            terms.add(new TermSummaryRow(
                    termText,
                    toInt(tds.get(iSelected).text()),
                    toInt(tds.get(iPassed).text()),
                    toInt(tds.get(iFailed).text()),
                    toInt(tds.get(iEffective).text()),
                    toDecimal(tds.get(iGpa).text()),
                    toDecimal(tds.get(iAnnual).text()),
                    toDecimal(tds.get(iCumulative).text())));
        }

        if (terms.isEmpty()) {
            throw new ErpParseException("هیچ ترمی در جدول خلاصه پیدا نشد.");
        }

        // معدل کل: از آخرین ترمی که مقدار دارد
        BigDecimal cumulative = null;
        for (int i = terms.size() - 1; i >= 0 && cumulative == null; i--) {
            cumulative = terms.get(i).cumulativeGpa();
        }

        return new WorkbookSummary(terms, totalSelected, totalPassed, cumulative);
    }

    private static int col(List<String> headers, String name) {
        int i = headers.indexOf(name);
        if (i < 0) {
            throw new ErpParseException("ستون «" + name + "» در جدول خلاصه‌ی ترم پیدا نشد.");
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

    private static BigDecimal toDecimal(String s) {
        String t = normalize(s);
        if (t.isEmpty() || t.equals("--")) return null;
        try {
            return new BigDecimal(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}