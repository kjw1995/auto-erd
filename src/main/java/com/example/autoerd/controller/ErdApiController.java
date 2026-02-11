package com.example.autoerd.controller;

import com.example.autoerd.dto.DatabaseConnectionRequest;
import com.example.autoerd.dto.ErdProject;
import com.example.autoerd.dto.ErdResult;
import com.example.autoerd.service.ErdProjectService;
import com.example.autoerd.service.ErdService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/erd")
@RequiredArgsConstructor
@Tag(name = "ERD", description = "ERD 자동 생성 API")
public class ErdApiController {

    private final ErdService erdService;
    private final ErdProjectService erdProjectService;

    @PostMapping("/generate")
    @Operation(summary = "DB 연결로 ERD 생성")
    public ResponseEntity<ErdProject> generateErd(
            @Valid @RequestBody DatabaseConnectionRequest request,
            @RequestParam(defaultValue = "false") boolean compact,
            @RequestParam(required = false) String projectName) {
        ErdResult result = erdService.generateErd(request, compact);
        String name = (projectName != null && !projectName.isBlank())
                ? projectName : request.getDatabaseName();
        ErdProject project = erdProjectService.save(name, "DB", result, compact);
        return ResponseEntity.ok(project);
    }

    @PostMapping("/generate/files")
    @Operation(summary = "SQL 파일로 ERD 생성 (다중 파일 지원)")
    public ResponseEntity<ErdProject> generateErdFromFiles(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(defaultValue = "false") boolean compact,
            @RequestParam(required = false) String projectName) {
        ErdResult result = erdService.generateErdFromFiles(files, compact);
        String name = (projectName != null && !projectName.isBlank())
                ? projectName : files.get(0).getOriginalFilename();
        ErdProject project = erdProjectService.save(name, "FILE", result, compact);
        return ResponseEntity.ok(project);
    }

    @PostMapping("/generate/sql")
    @Operation(summary = "SQL 텍스트로 ERD 생성")
    public ResponseEntity<ErdProject> generateErdFromSql(
            @RequestBody String sql,
            @RequestParam(defaultValue = "false") boolean compact,
            @RequestParam(required = false) String projectName) {
        ErdResult result = erdService.generateErdFromSql(sql, compact);
        String name = (projectName != null && !projectName.isBlank())
                ? projectName : "SQL 직접입력";
        ErdProject project = erdProjectService.save(name, "SQL", result, compact);
        return ResponseEntity.ok(project);
    }

    @GetMapping("/projects")
    @Operation(summary = "프로젝트 목록 조회")
    public ResponseEntity<List<ErdProject>> getProjects() {
        return ResponseEntity.ok(erdProjectService.findAll());
    }

    @GetMapping("/projects/{id}")
    @Operation(summary = "프로젝트 상세 조회")
    public ResponseEntity<ErdProject> getProject(@PathVariable String id) {
        return ResponseEntity.ok(erdProjectService.findById(id));
    }

    @DeleteMapping("/projects/{id}")
    @Operation(summary = "프로젝트 삭제")
    public ResponseEntity<Map<String, String>> deleteProject(@PathVariable String id) {
        erdProjectService.delete(id);
        return ResponseEntity.ok(Map.of("message", "삭제되었습니다."));
    }
}
