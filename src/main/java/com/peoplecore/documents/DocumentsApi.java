package com.peoplecore.documents;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/documents")
class DocumentsApi {

  private final Documents service;

  DocumentsApi(Documents service) {
    this.service = service;
  }

  @GetMapping
  List<Map<String, Object>> list() {
    return service.list();
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  UUID upload(
    @RequestPart("metadata") @Valid Documents.Metadata metadata,
    @RequestPart("file") MultipartFile file
  ) {
    return service.upload(metadata, file);
  }

  @PostMapping("/letters")
  UUID letter(@RequestBody @Valid Documents.Letter input) {
    return service.generate(input);
  }

  @GetMapping("/{id}/history")
  List<Map<String, Object>> history(@PathVariable UUID id) {
    return service.history(id);
  }

  @PostMapping("/{id}/download")
  ResponseEntity<byte[]> download(@PathVariable UUID id) {
    var file = service.download(id);
    return ResponseEntity.ok()
      .contentType(MediaType.APPLICATION_OCTET_STREAM)
      .cacheControl(CacheControl.noStore())
      .header("X-Content-Type-Options", "nosniff")
      .header(
        "Content-Disposition",
        "attachment; filename=\"document-" + id + "." + file.extension() + "\""
      )
      .body(file.data());
  }

  @PostMapping("/{id}/{action}")
  void decide(@PathVariable UUID id, @PathVariable String action) {
    service.decision(id, action);
  }
}
