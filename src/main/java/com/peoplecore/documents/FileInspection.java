package com.peoplecore.documents;

import static com.peoplecore.identity.Access.require;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class FileInspection {

  public static final int LIMIT = 5 * 1024 * 1024;
  private final int port;

  public FileInspection(@Value("${peoplecore.clamd-port:0}") int port) {
    this.port = port;
  }

  record FileData(String extension, byte[] data) {}

  static FileData validate(MultipartFile upload) {
    String name = Objects.toString(
      upload.getOriginalFilename(),
      ""
    ).toLowerCase(Locale.ROOT);
    require(
      upload.getSize() > 0 && upload.getSize() <= LIMIT,
      "Choose a file up to 5 MB"
    );
    String ext = name.substring(name.lastIndexOf('.') + 1);
    require(
      name.contains(".") && Set.of("pdf", "docx", "txt").contains(ext),
      "Use PDF, DOCX or plain text"
    );
    try {
      byte[] bytes = upload.getBytes();
      boolean valid = switch (ext) {
        case "pdf" -> new String(bytes, StandardCharsets.ISO_8859_1).startsWith(
          "%PDF-"
        ) &&
          new String(
            bytes,
            Math.max(0, bytes.length - 1024),
            Math.min(1024, bytes.length),
            StandardCharsets.ISO_8859_1
          ).contains("%%EOF");
        case "docx" -> word(bytes);
        default -> validText(
          StandardCharsets.UTF_8.newDecoder()
            .decode(ByteBuffer.wrap(bytes))
            .toString()
        );
      };
      require(valid, "File content does not match an accepted format");
      return new FileData(ext, bytes);
    } catch (IOException ex) {
      throw new org.springframework.web.server.ResponseStatusException(
        org.springframework.http.HttpStatus.BAD_REQUEST,
        "Invalid file content"
      );
    }
  }

  static boolean validText(String text) {
    return (
      !text.isBlank() &&
      text
        .chars()
        .noneMatch(
          c -> Character.isISOControl(c) && c != 9 && c != 10 && c != 13
        )
    );
  }

  private static boolean word(byte[] bytes) throws IOException {
    boolean document = false,
      types = false;
    int count = 0,
      total = 0;
    try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
      ZipEntry entry;
      byte[] buf = new byte[8192];
      while ((entry = zip.getNextEntry()) != null) {
        String path = entry.getName();
        if (
          ++count > 512 ||
          path.contains("..") ||
          path.startsWith("/") ||
          path.toLowerCase(Locale.ROOT).endsWith(".bin")
        ) return false;
        int n;
        var xml = new ByteArrayOutputStream();
        while ((n = zip.read(buf)) != -1) {
          total += n;
          if (total > 20 * 1024 * 1024) return false;
          if (
            path.equals("word/document.xml") ||
            path.equals("[Content_Types].xml")
          ) xml.write(buf, 0, n);
        }
        if (path.equals("word/document.xml")) document = xml
          .toString(StandardCharsets.UTF_8)
          .contains("<w:document");
        if (path.equals("[Content_Types].xml")) types = xml
          .toString(StandardCharsets.UTF_8)
          .contains("wordprocessingml.document.main+xml");
      }
    }
    return document && types;
  }

  public String scan(byte[] data) {
    if (port <= 0) return "Quarantined";
    // A stalled local daemon must not hold the request indefinitely during socket writes.
    try (
      var executor =
        java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()
    ) {
      var operation = executor.submit(() -> inspect(data));
      try {
        return operation.get(8, java.util.concurrent.TimeUnit.SECONDS);
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        return "Quarantined";
      } catch (
        java.util.concurrent.TimeoutException
        | java.util.concurrent.ExecutionException ex
      ) {
        return "Quarantined";
      } finally {
        operation.cancel(true);
      }
    }
  }

  private String inspect(byte[] data) {
    try (Socket socket = new Socket()) {
      socket.connect(
        new InetSocketAddress(InetAddress.getLoopbackAddress(), port),
        1500
      );
      socket.setSoTimeout(5000);
      var out = new DataOutputStream(socket.getOutputStream());
      out.writeBytes("zINSTREAM");
      out.writeByte(0);
      for (int i = 0; i < data.length; i += 8192) {
        int n = Math.min(8192, data.length - i);
        out.writeInt(n);
        out.write(data, i, n);
      }
      out.writeInt(0);
      out.flush();
      var response = new ByteArrayOutputStream();
      for (int i = 0; i < 1024; i++) {
        int c = socket.getInputStream().read();
        if (c < 0) break;
        if (c == 0) {
          String verdict = response.toString(StandardCharsets.UTF_8);
          if (verdict.equals("stream: OK")) return "Review";
          if (verdict.endsWith(" FOUND")) return "Blocked";
          break;
        }
        response.write(c);
      }
    } catch (IOException ignored) {
      /* No definitive verdict. Keep in quarantine. */
    }
    return "Quarantined";
  }
}
