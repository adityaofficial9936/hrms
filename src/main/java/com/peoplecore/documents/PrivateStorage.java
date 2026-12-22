package com.peoplecore.documents;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.identity.Access;
import java.net.URI;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Component
class PrivateStorage implements AutoCloseable {

  final S3Client s3;
  final String bucket;
  final Access access;
  final JdbcTemplate db;

  PrivateStorage(
    Access access,
    JdbcTemplate db,
    @Value("${peoplecore.storage.bucket:}") String bucket,
    @Value("${peoplecore.storage.endpoint:}") String endpoint,
    @Value("${peoplecore.storage.region:}") String region
  ) {
    this.access = access;
    this.db = db;
    this.bucket = bucket;
    if (bucket.isBlank() && endpoint.isBlank() && region.isBlank()) {
      s3 = null;
      return;
    }
    if (bucket.isBlank() || region.isBlank()) throw new IllegalStateException(
      "Set a private bucket and region"
    );
    var builder = S3Client.builder()
      .region(Region.of(region))
      .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(20)));
    if (!endpoint.isBlank()) {
      var uri = URI.create(endpoint);
      if (
        !"https".equalsIgnoreCase(uri.getScheme()) ||
        uri.getHost() == null ||
        uri.getUserInfo() != null
      ) throw new IllegalStateException("Use an HTTPS storage endpoint");
      builder.endpointOverride(uri).forcePathStyle(true);
    }
    s3 = builder.build();
  }

  public void close() {
    if (s3 != null) s3.close();
  }

  private String key(UUID id) {
    String tenant = access.shared()
      ? db.queryForObject("select active_company()", UUID.class).toString()
      : "single";
    return "peoplecore/" + tenant + "/" + id;
  }

  String store(UUID id, byte[] data) {
    if (s3 == null) return null;
    String key = key(id);
    s3.putObject(
      r ->
        r
          .bucket(bucket)
          .key(key)
          .contentType("application/octet-stream")
          .ifNoneMatch("*"),
      RequestBody.fromBytes(data)
    );
    return key;
  }

  byte[] read(UUID id) {
    var row = db.queryForMap(
      "select object_key,payload,digest from private_documents where id=?",
      id
    );
    byte[] bytes = (byte[]) row.get("payload");
    if (bytes == null) {
      String key = key(id);
      require(
        s3 != null && key.equals(row.get("object_key")),
        "Private storage unavailable"
      );
      try (var input = s3.getObject(r -> r.bucket(bucket).key(key))) {
        bytes = input.readNBytes(FileInspection.LIMIT + 1);
      } catch (java.io.IOException ex) {
        throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
          "Storage unavailable"
        );
      }
    }
    require(
      bytes.length <= FileInspection.LIMIT &&
        digest(bytes).equals(row.get("digest")),
      "Integrity check failed"
    );
    return bytes;
  }

  static String digest(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
      );
    } catch (java.security.NoSuchAlgorithmException ex) {
      throw new IllegalStateException(ex);
    }
  }
}
