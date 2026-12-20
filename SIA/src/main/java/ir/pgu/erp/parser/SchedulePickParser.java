package ir.pgu.erp.parser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static ir.pgu.erp.parser.TextNormalizer.normalize;

public class SchedulePickParser {

    private static final Pattern MODE = Pattern.compile("\\((حضوری|مجازی)\\)\\s*$");

    public List<ScheduleRow> parse(String html) {
        Document doc = Jsoup.parse(html);
        Element headerTable = doc.selectFirst("table.mxgrid_header");
        Element dataTable = doc.selectFirst("table.mxgrid");
        if (headerTable == null || dataTable == null) {
            throw new ErpParseException("ساختار جدول «انتخاب واحد» تغییر کرده است.");
        }

        List<String> headers = headerTable.select("th").stream()
                .map(e -> normalize(e.text()))
                .toList();

        int iTerm = col(headers, "ترم");
        int iName = col(headers, "نام درس");
        int iGroup = col(headers, "گروه");
        int iCode = col(headers, "کدمشخصه");
        int iInstr = col(headers, "اساتید");
        int iSched = col(headers, "برنامه زمانی");

        List<ScheduleRow> rows = new ArrayList<>();
        for (Element tr : dataTable.select("tr")) {
            Elements tds = tr.select("td");
            if (tds.size() < headers.size()) continue;

            String instrRaw = normalize(tds.get(iInstr).text());
            String mode = null;
            Matcher m = MODE.matcher(instrRaw);
            if (m.find()) {
                mode = m.group(1);
                instrRaw = instrRaw.substring(0, m.start()).trim();
            }

            rows.add(new ScheduleRow(
                    normalize(tds.get(iTerm).text()),
                    normalize(tds.get(iName).text()),
                    normalize(tds.get(iGroup).text()),
                    normalize(tds.get(iCode).text()),
                    instrRaw,
                    mode,
                    normalize(tds.get(iSched).text())));
        }
        return rows;
    }

    private static int col(List<String> headers, String name) {
        int i = headers.indexOf(name);
        if (i < 0) {
            throw new ErpParseException("ستون «" + name + "» در جدول انتخاب واحد پیدا نشد.");
        }
        return i;
    }
}