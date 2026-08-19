package com.huangmin.agentscope.controller;

import com.huangmin.agentscope.dto.DocUploadResponse;
import com.huangmin.agentscope.service.DocService;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/docs")
public class DocController {

    private final DocService docService;

    public DocController(DocService docService) {
        this.docService = docService;
    }

    @PostMapping
    public ResponseEntity<DocUploadResponse> uploadDocument(
            @RequestParam("file") MultipartFile file) throws IOException {
        String path = docService.uploadDocument(file);
        return ResponseEntity.ok(new DocUploadResponse("文件上传成功", path));
    }

    @GetMapping
    public ResponseEntity<List<String>> listDocuments() throws IOException {
        List<String> documents = docService.listDocuments();
        return ResponseEntity.ok(documents);
    }

    @GetMapping("/{filename}")
    public ResponseEntity<byte[]> getDocument(@PathVariable String filename) throws IOException {
        byte[] content = docService.getDocument(filename);
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(content);
    }

    @DeleteMapping("/{filename}")
    public ResponseEntity<DocUploadResponse> deleteDocument(@PathVariable String filename)
            throws IOException {
        docService.deleteDocument(filename);
        return ResponseEntity.ok(new DocUploadResponse("文件删除成功", null));
    }
}
