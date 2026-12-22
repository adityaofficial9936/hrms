package com.peoplecore.documents;

import static org.junit.jupiter.api.Assertions.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.zip.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class FileInspectionTest {

  @Test
  void clamdProtocol() throws Exception {
    try (
      var server = new ServerSocket(0, 4, InetAddress.getLoopbackAddress());
      var pool = Executors.newSingleThreadExecutor()
    ) {
      server.setSoTimeout(5000);
      byte[] bytes = new byte[18000];
      java.util.Arrays.fill(bytes, (byte) 49);
      var scanner = new FileInspection(server.getLocalPort());
      for (String[] row : new String[][] {
        { "stream: OK", "Review" },
        { "stream: Example FOUND", "Blocked" },
        { "stream: scanner unavailable ERROR", "Quarantined" },
        { "", "Quarantined" },
      }) {
        var accepted = pool.submit(() -> {
          try (Socket s = server.accept()) {
            s.setSoTimeout(5000);
            var in = new DataInputStream(s.getInputStream());
            assertEquals(
              "zINSTREAM\0",
              new String(in.readNBytes(10), StandardCharsets.UTF_8)
            );
            var body = new ByteArrayOutputStream();
            for (int n = in.readInt(); n != 0; n = in.readInt()) {
              assertTrue(n > 0 && n <= 8192);
              body.write(in.readNBytes(n));
            }
            assertArrayEquals(bytes, body.toByteArray());
            if (!row[0].isEmpty()) s.getOutputStream().write(
              (row[0] + "\0").getBytes(StandardCharsets.UTF_8)
            );
          }
          return true;
        });
        assertEquals(row[1], scanner.scan(bytes));
        assertTrue(accepted.get(6, TimeUnit.SECONDS));
      }
    }
  }

  @Test
  void validatesContainersAndLimits() throws Exception {
    var content = new ByteArrayOutputStream();
    try (var zip = new ZipOutputStream(content)) {
      zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
      zip.write("<Types>wordprocessingml.document.main+xml</Types>".getBytes());
      zip.putNextEntry(new ZipEntry("word/document.xml"));
      zip.write("<w:document/>".getBytes());
    }
    assertEquals(
      "docx",
      FileInspection.validate(
        new MockMultipartFile(
          "file",
          "test.docx",
          "application/octet-stream",
          content.toByteArray()
        )
      ).extension()
    );
    for (var part : new MockMultipartFile[] {
      new MockMultipartFile(
        "file",
        "bad.docx",
        "application/zip",
        "wrong format".getBytes()
      ),
      new MockMultipartFile(
        "file",
        "bad.txt",
        "text/plain",
        new byte[] { 0, 1 }
      ),
      new MockMultipartFile(
        "file",
        "large.pdf",
        "application/pdf",
        new byte[FileInspection.LIMIT + 1]
      ),
    })
      assertThrows(ResponseStatusException.class, () ->
        FileInspection.validate(part)
      );
  }
}
