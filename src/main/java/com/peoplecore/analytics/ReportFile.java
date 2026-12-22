package com.peoplecore.analytics;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.springframework.web.util.HtmlUtils;

final class ReportFile {

  private ReportFile() {}

  static List<List<String>> rows(Analytics.Snapshot s) {
    var rows = new ArrayList<List<String>>();
    rows.add(
      List.of(
        "Section",
        "Metric",
        "Group",
        "Value",
        "Unit",
        "From",
        "Through",
        "Department",
        "Office",
        "Snapshot"
      )
    );
    var f = s.filter();
    for (var line : s.lines())
      rows.add(
        List.of(
          line.section(),
          line.metric(),
          line.label(),
          line.value() == null ? "" : line.value().toPlainString(),
          line.unit(),
          f.start().toString(),
          f.end().toString(),
          Objects.toString(f.department(), "All"),
          Objects.toString(f.office(), "All"),
          s.id().toString()
        )
      );
    return rows;
  }

  static byte[] csv(Analytics.Snapshot s) {
    StringBuilder out = new StringBuilder("\uFEFF");
    for (var row : rows(s)) {
      StringJoiner join = new StringJoiner(",");
      for (String item : row) {
        String text = item
          .replaceAll("[\\p{Cc}\\p{Cf}]", " ")
          .replaceFirst("(?U)^(\\s*[=+@-])", "'$1");
        join.add("\"" + text.replace("\"", "\"\"") + "\"");
      }
      out.append(join).append("\r\n");
    }
    return out.toString().getBytes(StandardCharsets.UTF_8);
  }

  private static void entry(
    ZipOutputStream zip,
    String path,
    String xml
  ) throws IOException {
    zip.putNextEntry(new ZipEntry(path));
    zip.write(xml.getBytes(StandardCharsets.UTF_8));
    zip.closeEntry();
  }

  static byte[] excel(Analytics.Snapshot s) throws IOException {
    var bytes = new ByteArrayOutputStream();
    try (var zip = new ZipOutputStream(bytes)) {
      entry(
        zip,
        "[Content_Types].xml",
        """
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
        <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
        <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
        <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
        </Types>
        """
      );
      entry(
        zip,
        "_rels/.rels",
        """
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>
        """
      );
      entry(
        zip,
        "xl/workbook.xml",
        """
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Analytics" sheetId="1" r:id="rId1"/></sheets></workbook>
        """
      );
      entry(
        zip,
        "xl/_rels/workbook.xml.rels",
        """
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>
        """
      );
      var sheet = new StringBuilder(
        """
        <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><cols><col min="1" max="10" width="24" customWidth="1"/></cols><sheetData>
        """
      );
      int index = 0;
      for (var row : rows(s)) {
        sheet.append("<row>");
        for (int i = 0; i < row.size(); i++) {
          String item = row.get(i);
          if (index > 0 && i == 3 && !item.isEmpty()) sheet
            .append("<c><v>")
            .append(item)
            .append("</v></c>");
          else sheet
            .append("<c t=\"inlineStr\"><is><t>")
            .append(
              HtmlUtils.htmlEscape(item.replaceAll("[\\p{Cc}]", " "), "UTF-8")
            )
            .append("</t></is></c>");
        }
        sheet.append("</row>");
        index++;
      }
      entry(
        zip,
        "xl/worksheets/sheet1.xml",
        sheet.append("</sheetData></worksheet>").toString()
      );
    }
    return bytes.toByteArray();
  }
}
